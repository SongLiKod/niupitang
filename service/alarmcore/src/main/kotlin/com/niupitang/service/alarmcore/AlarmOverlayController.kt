package com.niupitang.service.alarmcore

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.niupitang.core.common.AlarmDisplayState
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.alarm.ALARM_CELEBRATION_HOLD_MILLIS
import com.niupitang.core.design.alarm.AlarmFullscreenContent
import com.niupitang.core.design.theme.SugarTheme
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.resolveTaskReminderStyle
import com.niupitang.service.launcher.AppLauncher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 最后的兜底：当 Full-Screen Intent 被系统忽略、后台 startActivity 又被拦时，
 * 直接把提醒页画成 TYPE_APPLICATION_OVERLAY 悬浮窗。需要「显示在其他应用上层」权限。
 *
 * 悬浮窗内容与设置页预览、全屏 AlarmActivity 共用 [AlarmFullscreenContent]，
 * 确保用户选中的全屏样式、主题、布局和按钮/按压动画完全一致。
 */
@Singleton
class AlarmOverlayController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLauncher: AppLauncher,
    private val settingsRepository: SettingsRepository,
    private val taskRepository: TaskRepository,
    private val reminderStyleRepository: ReminderStyleRepository,
) {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 每个任务一个独立悬浮窗，多个提醒可以同时显示，互不覆盖。 */
    private val overlays = HashMap<Long, Overlay>()
    private var screenWakeLock: PowerManager.WakeLock? = null

    fun show(task: Task, attempt: Int) {
        if (!Settings.canDrawOverlays(context)) return
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager
        // 系统会把普通应用悬浮窗压在锁屏下面，锁屏期间不要创建，避免解锁后才「诈尸」露出。
        if (keyguard?.isKeyguardLocked == true || keyguard?.isDeviceLocked == true) return
        if (AlarmDisplayState.isShown(task.id) || AlarmDisplayState.isDismissed(task.id)) return
        main.post {
            // 800ms 延迟期间用户可能已经完成/稍后/跳过，或 Activity 已经真正显示；
            // 这里必须再检查一次，否则会弹出「诈尸」提醒或多叠一层。
            if (!overlays.containsKey(task.id)) {
                scope.launch {
                    val settings = runCatching { settingsRepository.current() }
                        .getOrNull() ?: AppSettings()
                    if (AlarmDisplayState.isDismissed(task.id) ||
                        AlarmDisplayState.isShown(task.id) ||
                        overlays.containsKey(task.id)
                    ) {
                        return@launch
                    }
                    runCatching { addOverlay(task, attempt, settings) }
                        .onFailure {
                            Toast.makeText(context, "悬浮窗提醒被系统拦住了", Toast.LENGTH_SHORT).show()
                        }
                }
            }
        }
    }

    fun hide(taskId: Long? = null) {
        main.post {
            if (taskId != null) {
                removeOverlay(taskId)
            } else {
                hideAllInternal()
            }
        }
    }

    private fun addOverlay(task: Task, attempt: Int, initialSettings: AppSettings) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val host = OverlayComposeHost().apply { attach() }
        val composeView = ComposeView(context).apply {
            setViewTreeLifecycleOwner(host)
            setViewTreeViewModelStoreOwner(host)
            setViewTreeSavedStateRegistryOwner(host)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val settings by settingsRepository.settings.collectAsState(initial = initialSettings)
                val reminderStyles by reminderStyleRepository.observeAll().collectAsState(initial = emptyList())
                val currentTask by produceState(initialValue = task, task.id) {
                    value = task
                    taskRepository.observeAll().collect { list ->
                        list.firstOrNull { it.id == task.id }?.let { value = it }
                    }
                }
                val selectedReminderStyle = remember(reminderStyles, settings, currentTask, attempt) {
                    resolveTaskReminderStyle(currentTask, reminderStyles, settings, attempt)
                }
                var now by remember { mutableStateOf(Instant.now()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        delay(1_000L)
                        now = Instant.now()
                    }
                }
                var sawAwaitingAck by remember { mutableStateOf(false) }
                LaunchedEffect(currentTask.state) {
                    if (currentTask.state == TaskState.AWAITING_ACK) {
                        sawAwaitingAck = true
                    } else if (sawAwaitingAck) {
                        hide(task.id)
                    }
                }
                SugarTheme(
                    themeId = settings.themeId,
                    themeMode = settings.themeMode,
                    customSeedArgb = settings.customSeedArgb,
                    customBgArgb = settings.customBgArgb,
                    holdToCompleteMillis = settings.holdToCompleteMillis,
                ) {
                    val presentation = StrengthPolicy.presentation(currentTask, attempt)
                    val ackMode = presentation.ackMode
                    val interval = StrengthPolicy.interval(currentTask, attempt + 1)
                    val firedAt = currentTask.lastFireAt
                    val elapsed = firedAt
                        ?.let { Duration.between(it, now).seconds.coerceAtLeast(0) }
                        ?: 0
                    val intervalSeconds = interval.seconds.coerceAtLeast(1)
                    val nextNag = (intervalSeconds - elapsed % intervalSeconds).coerceAtLeast(0)
                    val tension = if (firedAt == null) {
                        0f
                    } else {
                        (elapsed % intervalSeconds).toFloat() / intervalSeconds
                    }
                    var celebrating by remember { mutableStateOf(false) }
                    val coroutineScope = rememberCoroutineScope()
                    val completeWithEffect: () -> Unit = {
                        if (!celebrating) {
                            celebrating = true
                            coroutineScope.launch {
                                delay(ALARM_CELEBRATION_HOLD_MILLIS)
                                finish(ReminderAction.COMPLETE, currentTask.id)
                            }
                        }
                    }
                    AlarmFullscreenContent(
                        style = settings.alarmVisualStyle,
                        attempt = attempt,
                        tension = tension,
                        alertTint = presentation.alertTint,
                        celebrating = celebrating,
                        ackMode = ackMode,
                        title = currentTask.title,
                        note = currentTask.note,
                        nextNagText = "下一次催办 ${TimeText.countdown(now.plusSeconds(nextNag), now)}",
                        snoozeMinutes = currentTask.snoozeMinutes,
                        appLabel = currentTask.appLabel,
                        onComplete = {
                            if (ackMode == AckMode.HOLD_THEN_CONFIRM) {
                                confirmComplete(currentTask, attempt)
                            } else {
                                completeWithEffect()
                            }
                        },
                        onSnooze = { finish(ReminderAction.SNOOZE, currentTask.id) },
                        onSkip = { finish(ReminderAction.SKIP, currentTask.id) },
                        onGiveUp = { finish(ReminderAction.GIVE_UP, currentTask.id) },
                        onLaunchApp = { openTargetApp(currentTask) },
                        modifier = Modifier,
                        reminderStyle = selectedReminderStyle,
                    )
                }
            }
        }
        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        wm.addView(composeView, params)
        val overlay = Overlay(task.id, composeView, wm, host, null)
        overlays[task.id] = overlay
        acquireScreenWakeLock()
        startPolling(task.id)
    }

    private fun removeOverlay(taskId: Long) {
        val overlay = overlays.remove(taskId) ?: return
        overlay.poll?.let { main.removeCallbacks(it) }
        runCatching { overlay.windowManager.removeView(overlay.view) }
        overlay.host.destroy()
        if (overlays.isEmpty()) releaseScreenWakeLock()
    }

    private fun hideAllInternal() {
        overlays.keys.toList().forEach(::removeOverlay)
    }

    private fun startPolling(taskId: Long) {
        val runnable = object : Runnable {
            override fun run() {
                if (!overlays.containsKey(taskId)) return
                if (AlarmDisplayState.isShown(taskId) ||
                    AlarmDisplayState.isDismissed(taskId) ||
                    !Settings.canDrawOverlays(context)
                ) {
                    removeOverlay(taskId)
                    return
                }
                main.postDelayed(this, 700L)
            }
        }
        overlays[taskId]?.let { current ->
            current.poll = runnable
            main.postDelayed(runnable, 700L)
        }
    }

    private fun confirmComplete(task: Task, attempt: Int) {
        val dialog = AlertDialog.Builder(context)
            .setTitle("真的要完成了？")
            .setMessage("糊住档需要第二次确认。完成后今天的提醒就结束。")
            .setPositiveButton("确认完成") { _, _ ->
                finish(ReminderAction.COMPLETE, task.id)
            }
            .setNegativeButton("再等等", null)
            .create()
        runCatching {
            dialog.window?.setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
            dialog.show()
        }
    }

    private fun finish(action: ReminderAction, taskId: Long) {
        // 先标记，让可能已经创建但被悬浮窗盖住的 Activity 立即退出；
        // 否则悬浮窗关掉后，会露出一张已经处理过的旧提醒页。
        AlarmDisplayState.markDismissed(taskId)
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = AlarmReceiver.ACTION_TASK_ACTION
            putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(AlarmReceiver.EXTRA_ACTION, action.name)
            putExtra("channel", "FULLSCREEN")
        }
        context.sendBroadcast(intent)
        hide(taskId)
    }

    private fun openTargetApp(task: Task) {
        scope.launch {
            val result = runCatching { appLauncher.launch(task) }.getOrNull()
            if (result == LaunchResult.FALLBACK || result == LaunchResult.NONE) {
                Toast.makeText(context, "没找到对应页面，只能帮你到主界面了", Toast.LENGTH_SHORT).show()
            } else {
                hide(task.id)
            }
        }
    }

    private fun acquireScreenWakeLock() {
        if (screenWakeLock?.isHeld == true) return
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        @Suppress("DEPRECATION")
        screenWakeLock = pm.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
            "niupitang:overlay",
        ).apply {
            setReferenceCounted(false)
            // 不设超时：提醒可能持续很久；最后一个悬浮窗关闭时统一释放。
            runCatching { acquire() }
        }
    }

    private fun releaseScreenWakeLock() {
        runCatching {
            if (screenWakeLock?.isHeld == true) screenWakeLock?.release()
        }
        screenWakeLock = null
    }

    private data class Overlay(
        val taskId: Long,
        val view: ComposeView,
        val windowManager: WindowManager,
        val host: OverlayComposeHost,
        var poll: Runnable? = null,
    )

    /** 悬浮窗不在 Activity 树里，给 ComposeView 提供最小的 Lifecycle / ViewModelStore / SavedState 宿主。 */
    private class OverlayComposeHost : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val registry = LifecycleRegistry(this)
        private val controller = SavedStateRegistryController.create(this)
        private val store = ViewModelStore()

        override val lifecycle: Lifecycle get() = registry
        override val viewModelStore: ViewModelStore get() = store
        override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

        fun attach() {
            controller.performAttach()
            controller.performRestore(null)
            registry.currentState = Lifecycle.State.RESUMED
        }

        fun destroy() {
            registry.currentState = Lifecycle.State.DESTROYED
            store.clear()
        }
    }
}
