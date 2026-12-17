package com.niupitang.service.alarmcore

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.niupitang.core.common.AlarmDisplayState
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.Task
import com.niupitang.service.launcher.AppLauncher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 最后的兜底：当 Full-Screen Intent 被系统忽略、后台 startActivity 又被拦时，
 * 直接把提醒页画成 TYPE_APPLICATION_OVERLAY 悬浮窗。需要「显示在其他应用上层」权限。
 *
 * 这不是 1×1 的跳板窗口：窗口本身就是完整提醒页，所以系统不让 Activity 起来时，
 * 用户仍然能看到大标题、完成/稍后/跳过和拉起目标应用。
 */
@Singleton
class AlarmOverlayController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appLauncher: AppLauncher,
) {
    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** 每个任务一个独立悬浮窗，多个提醒可以同时显示，互不覆盖。 */
    private val overlays = HashMap<Long, Overlay>()
    private var screenWakeLock: PowerManager.WakeLock? = null

    fun show(task: Task, attempt: Int) {
        if (!Settings.canDrawOverlays(context)) return
        if (AlarmDisplayState.isShown(task.id) || AlarmDisplayState.isDismissed(task.id)) return
        main.post {
            // 800ms 延迟期间用户可能已经完成/稍后/跳过，或 Activity 已经真正显示；
            // 这里必须再检查一次，否则会弹出「诈尸」提醒或多叠一层。
            if (AlarmDisplayState.isDismissed(task.id) || AlarmDisplayState.isShown(task.id)) return@post
            if (overlays.containsKey(task.id)) return@post
            runCatching { addOverlay(task, attempt) }
                .onFailure { Toast.makeText(context, "悬浮窗提醒被系统拦住了", Toast.LENGTH_SHORT).show() }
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

    private fun addOverlay(task: Task, attempt: Int) {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val root = buildView(task, attempt)
        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        wm.addView(root, params)
        val overlay = Overlay(task.id, root, wm, null)
        overlays[task.id] = overlay
        acquireScreenWakeLock()
        startPolling(task.id)
    }

    private fun removeOverlay(taskId: Long) {
        val overlay = overlays.remove(taskId) ?: return
        overlay.poll?.let { main.removeCallbacks(it) }
        runCatching { overlay.windowManager.removeView(overlay.view) }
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

    private fun buildView(task: Task, attempt: Int): View {
        val presentation = StrengthPolicy.presentation(task, attempt)
        val root = FrameLayout(context).apply {
            setBackgroundColor(PAPER)
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(72), dp(24), dp(36))
        }
        root.addView(
            column,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )

        column.addView(text("我还在，第 $attempt 次了", 13f, INK2, Typeface.NORMAL))
        column.addView(space(18))
        column.addView(
            text(task.title, 36f, INK, Typeface.BOLD).apply {
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                gravity = Gravity.CENTER
            },
        )
        column.addView(space(8))
        column.addView(
            text(
                task.note?.takeIf { it.isNotBlank() } ?: "不点完成，它不走",
                15f,
                INK2,
                Typeface.NORMAL,
            ).apply { gravity = Gravity.CENTER },
        )
        column.addView(space(20))
        column.addView(
            View(context).apply {
                setBackgroundColor(if (presentation.alertTint) ALERT else CARAMEL)
            },
            LinearLayout.LayoutParams(dp(54), dp(2)).apply { gravity = Gravity.CENTER_HORIZONTAL },
        )
        column.addView(space(10))
        column.addView(
            text(
                "第 $attempt 次催办 · 完成、稍后或跳过才会停",
                12f,
                INK2,
                Typeface.NORMAL,
            ).apply { gravity = Gravity.CENTER },
        )

        column.addView(View(context), LinearLayout.LayoutParams(1, 0, 1f))

        val completeHint = when (presentation.ackMode) {
            AckMode.HOLD_THEN_CONFIRM -> "按住，再确认一次"
            AckMode.HOLD_600 -> "按住完成"
            AckMode.TAP -> "点一下完成"
        }
        val complete = completeCircle(completeHint).apply {
            when (presentation.ackMode) {
                AckMode.HOLD_THEN_CONFIRM -> {
                    setOnLongClickListener {
                        confirmComplete(task, attempt)
                        true
                    }
                    setOnClickListener { toast("糊住档要按住才能完成") }
                }
                AckMode.HOLD_600 -> {
                    setOnLongClickListener {
                        finish(ReminderAction.COMPLETE, task.id)
                        true
                    }
                    setOnClickListener { toast("按住 0.6 秒才算完成") }
                }
                AckMode.TAP -> setOnClickListener {
                    finish(ReminderAction.COMPLETE, task.id)
                }
            }
        }
        column.addView(complete, completeButtonParams())

        if (!task.appLabel.isNullOrBlank()) {
            column.addView(space(14))
            column.addView(
                secondaryButton("打开${task.appLabel}，尝试进入相关页面").apply {
                    setOnClickListener { openTargetApp(task) }
                },
                buttonParams(),
            )
        }

        column.addView(space(22))
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actions.addView(
            actionText("稍后 ${task.snoozeMinutes} 分钟") {
                finish(ReminderAction.SNOOZE, task.id)
            },
        )
        actions.addView(
            actionText("跳过今天") {
                finish(ReminderAction.SKIP, task.id)
            },
        )
        actions.addView(
            actionText("今天别再响") {
                finish(ReminderAction.GIVE_UP, task.id)
            },
        )
        column.addView(actions)
        return root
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
                toast("没找到对应页面，只能帮你到主界面了")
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

    private fun completeCircle(hint: String): FrameLayout = FrameLayout(context).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(26, 200, 122, 51))
            setStroke(dp(4), Color.argb(140, 200, 122, 51))
        }
        isClickable = true
        contentDescription = if (hint.contains("按住")) "完成，$hint" else "完成"
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        column.addView(text("完成", 34f, INK, Typeface.NORMAL).apply { gravity = Gravity.CENTER })
        column.addView(space(2))
        column.addView(text(hint, 11f, INK2, Typeface.NORMAL).apply { gravity = Gravity.CENTER })
        addView(
            column,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
    }

    private fun completeButtonParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(dp(140), dp(140)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        }

    private fun secondaryButton(label: String): Button = Button(context).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(CARAMEL_DEEP)
        stateListAnimator = null
        backgroundTintList = null
        background = outline(CARAMEL, 14)
        minHeight = dp(48)
    }

    private fun actionText(label: String, onClick: () -> Unit): TextView =
        text(label, 13f, INK2, Typeface.NORMAL).apply {
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(14), dp(12), dp(14))
            setOnClickListener { onClick() }
        }

    private fun text(label: String, size: Float, color: Int, style: Int): TextView =
        TextView(context).apply {
            text = label
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(Typeface.SANS_SERIF, style)
            includeFontPadding = false
        }

    private fun space(heightDp: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(heightDp))
    }

    private fun buttonParams(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        )

    private fun rounded(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun outline(color: Int, radiusDp: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke(dp(1), color)
            cornerRadius = dp(radiusDp).toFloat()
        }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        context.resources.displayMetrics,
    ).toInt()

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private data class Overlay(
        val taskId: Long,
        val view: View,
        val windowManager: WindowManager,
        var poll: Runnable? = null,
    )

    companion object {
        private const val PAPER = 0xFFF7F2E8.toInt()
        private const val INK = 0xFF241D18.toInt()
        private const val INK2 = 0xFF6B5D51.toInt()
        private const val CARAMEL = 0xFFC87A33.toInt()
        private const val CARAMEL_DEEP = 0xFF9A521F.toInt()
        private const val ALERT = 0xFFC0452F.toInt()
    }
}
