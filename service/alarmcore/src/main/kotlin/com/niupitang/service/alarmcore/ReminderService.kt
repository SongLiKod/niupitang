package com.niupitang.service.alarmcore

import android.app.KeyguardManager
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.engine.GateResult
import com.niupitang.domain.engine.NagGate
import com.niupitang.domain.engine.SoundMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskMockLocationHook
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.LogIgnoredUseCase
import com.niupitang.service.launcher.LaunchCoordinator
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@AndroidEntryPoint
class ReminderService : Service() {

    @Inject lateinit var taskRepository: TaskRepository
    @Inject lateinit var logRepository: ReminderLogRepository
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var nagGate: NagGate
    @Inject lateinit var ringtonePlayer: RingtonePlayer
    @Inject lateinit var launchCoordinator: LaunchCoordinator
    @Inject lateinit var activityLauncher: AlarmActivityLauncher
    @Inject lateinit var logIgnored: LogIgnoredUseCase
    @Inject lateinit var logger: AppLogger
    @Inject lateinit var commandBus: ReminderCommandBus
    @Inject lateinit var unlockCoordinator: UnlockReminderCoordinator
    @Inject lateinit var mockLocationHook: TaskMockLocationHook

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = ConcurrentHashMap<Long, Job>()

    /** 每个任务当前的模型与催办次数；解锁复现时按任务恢复，不串台。 */
    private val activeTasks = ConcurrentHashMap<Long, Task>()
    private val activeAttempts = ConcurrentHashMap<Long, Int>()

    /** 前台服务只能挂一条通知；这里缓存每个任务的通知，任务切换时重新提升。 */
    private val activeNotifications = ConcurrentHashMap<Int, Notification>()

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        notificationFactory.createChannels()
        runCatching { unlockCoordinator.ensureRegistered() }
        scope.launch {
            commandBus.stops.collect { taskId -> stopTask(taskId) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                stopEverything()
                return START_NOT_STICKY
            }
            ACTION_REPRESENT -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId <= 0L) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                // 用 startForegroundService 拉起时必须尽快 startForeground。
                startForegroundCompat(placeholderId(taskId), placeholder(taskId))
                if (jobs[taskId]?.isActive == true) {
                    scope.launch {
                        runCatching { present(taskId) }
                            .onFailure { logger.e(TAG, "represent failed", it) }
                    }
                } else {
                    startJob(taskId, 1)
                }
                return START_STICKY
            }
        }

        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        if (taskId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }
        val attempt = intent?.getIntExtra(EXTRA_ATTEMPT, 1) ?: 1
        if (jobs[taskId]?.isActive == true) {
            // 同一任务重复启动：保留已有催办循环，只确保前台通知还在。
            val id = notificationFactory.notificationId(taskId)
            val notification = activeNotifications[id] ?: placeholder(taskId)
            activeNotifications.putIfAbsent(id, notification)
            startForegroundCompat(id, notification)
            return START_STICKY
        }
        startForegroundCompat(placeholderId(taskId), placeholder(taskId))
        startJob(taskId, attempt)
        return START_STICKY
    }

    private fun startJob(taskId: Long, attempt: Int) {
        jobs[taskId] = scope.launch {
            try {
                runCatching { startTask(taskId, attempt) }
                    .onFailure { logger.e(TAG, "startTask failed", it) }
            } finally {
                // 完成/稍后/跳过/删除后，循环退出必须立刻收声，不能等 Service 销毁。
                activeTasks.remove(taskId)
                activeAttempts.remove(taskId)
                ringtonePlayer.stop(taskId)
                activityLauncher.cancel(taskId)
                activeNotifications.remove(notificationFactory.notificationId(taskId))
                jobs.remove(taskId)
                syncForeground()
                updateGroupSummary()
            }
        }
    }

    private fun stopTask(taskId: Long) {
        jobs.remove(taskId)?.cancel()
        activeTasks.remove(taskId)
        activeAttempts.remove(taskId)
        ringtonePlayer.stop(taskId)
        activityLauncher.cancel(taskId)
        notificationFactory.cancelAll(taskId)
        activeNotifications.remove(notificationFactory.notificationId(taskId))
        syncForeground()
        updateGroupSummary()
    }

    private suspend fun startTask(taskId: Long, initialAttempt: Int) {
        val task = taskRepository.get(taskId) ?: return
        val now = Instant.now()
        if (!task.enabled || task.state == TaskState.ARCHIVED) return
        // 闹钟与服务启动之间可能隔了几秒；若任务已被完成/稍后并排到更远的未来，
        // 说明这是一次过期启动，不能再把它拉回「未确认」并重新响。
        val scheduledAt = task.nextFireAt
        if (task.state != TaskState.AWAITING_ACK &&
            scheduledAt != null &&
            scheduledAt.isAfter(now.plusSeconds(5 * 60))
        ) {
            return
        }
        acquireWakeLock()
        val awaiting = task.copy(state = TaskState.AWAITING_ACK, lastFireAt = now, updatedAt = now)
        taskRepository.update(awaiting)
        activeTasks[taskId] = awaiting
        activeAttempts[taskId] = initialAttempt
        runCatching { mockLocationHook.startForTask(awaiting) }
            .onFailure { logger.w(TAG, "start task mock location failed", it) }
        updateGroupSummary()
        val plan = StrengthPolicy.presentation(awaiting, initialAttempt)
        val gate = nagGate.decide(awaiting, plan)
        when (gate) {
            is GateResult.Silent -> ringtonePlayer.stop(taskId)
            is GateResult.Delay -> {
                delay(60_000)
                ringtonePlayer.play(taskId, plan.sound, soundUri(awaiting), scope, forceLoud = awaiting.forceLoud)
            }
            is GateResult.Normal -> ringtonePlayer.play(
                taskId, plan.sound, soundUri(awaiting), scope, forceLoud = awaiting.forceLoud,
            )
        }
        val effectivePlan = when (gate) {
            is GateResult.Silent -> gate.plan
            is GateResult.Delay -> gate.plan
            is GateResult.Normal -> gate.plan
        }
        // 先发真正的提醒通知并挂成前台通知，让系统先按通知链路处理全屏 Intent；
        // 再决定是否直接启动 Activity。锁屏时由系统 fullScreenIntent 拉起，
        // 应用自己 startActivity 会被后台启动限制拦截，或把页面压到锁屏下面。
        runCatching {
            val actualId = notificationFactory.notificationId(taskId)
            val actual = notificationFactory.ongoingNotification(awaiting, effectivePlan, initialAttempt)
            // 先作为普通通知投递一次，让 SystemUI 走完整的 ranking/FSI 流程；
            // 再把它挂成前台通知，避免某些 ROM 对 startForeground 更新不触发全屏。
            notificationFactory.notify(actualId, actual)
            activeNotifications[actualId] = actual
            startForegroundCompat(actualId, actual)
        }.onFailure { logger.e(TAG, "startForeground(actual) failed", it) }
        if (effectivePlan.fullScreen) launchFullScreen(awaiting, effectivePlan, initialAttempt)
        if (effectivePlan.fullScreen &&
            !notificationFactory.fullScreenAllowed() &&
            !Settings.canDrawOverlays(this)
        ) {
            runCatching {
                notificationFactory.notify(
                    notificationFactory.permissionNotificationId(taskId),
                    notificationFactory.fullScreenPermissionNotification(),
                )
            }
        }
        if (effectivePlan.bypassDnd && !notificationFactory.dndAccessGranted()) {
            runCatching {
                notificationFactory.notify(
                    notificationFactory.dndPermissionNotificationId(taskId),
                    notificationFactory.dndPermissionNotification(),
                )
            }
        }
        runCatching {
            logRepository.add(
                ReminderLog(
                    taskId = taskId,
                    firedAt = now,
                    expectedAt = awaiting.nextFireAt,
                    channel = if (effectivePlan.fullScreen) ReminderChannel.FULLSCREEN else ReminderChannel.NOTIFICATION,
                    strength = awaiting.strengthLevel,
                    attemptNo = initialAttempt,
                )
            )
        }.onFailure { logger.e(TAG, "log reminder failed", it) }
        if (effectivePlan.launchApp) {
            scope.launch {
                val result = runCatching { launchCoordinator.launchIfNeeded(awaiting) }.getOrNull()
                if (result != null) {
                    logger.d(TAG, "launch result=$result")
                    runCatching { logRepository.updateLatestLaunchResult(taskId, result) }
                }
            }
        }
        nagLoop(awaiting, initialAttempt)
    }

    /**
     * 锁屏时额外投递一条独立的 fullScreenIntent 通知：前台服务通知只负责常驻，
     * 独立的告警通知才能稳定触发系统全屏拉起；解锁时直接启动 Activity 即可。
     */
    private fun launchFullScreen(task: Task, plan: com.niupitang.domain.engine.Presentation, attempt: Int) {
        val keyguard = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val power = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val locked = keyguard?.isKeyguardLocked == true || keyguard?.isDeviceLocked == true
        val screenOff = power?.isInteractive == false
        if (locked || screenOff) {
            notificationFactory.postFullScreenAlert(task.id, task, attempt)
        }
        activityLauncher.show(task, attempt)
    }

    /**
     * 静音窗口开始/结束或提前取消后，让正在进行的提醒立即按最新闸门重呈现：
     * 静音中立即停声并保留提醒通知；恢复后立即恢复声音/全屏。
     */
    fun reapplyActivePresentation() {
        val ids = activeTasks.keys.toList()
        if (ids.isEmpty()) return
        scope.launch {
            ids.forEach { taskId ->
                runCatching { present(taskId) }
                    .onFailure { logger.e(TAG, "reapply presentation failed", it) }
            }
        }
    }

    private suspend fun nagLoop(initialTask: Task, initialAttempt: Int) {
        var attempt = initialAttempt
        while (scope.isActive) {
            val task = taskRepository.get(initialTask.id) ?: break
            if (task.state != TaskState.AWAITING_ACK) break
            activeTasks[task.id] = task
            activeAttempts[task.id] = attempt
            val wait = StrengthPolicy.interval(task, attempt)
            if (!awaitStateOrTimeout(task.id, wait.toMillis())) break
            attempt++
            if (attempt > task.nagLimitDaily) {
                downgradeToSticky(task, attempt)
                break
            }
            val plan = StrengthPolicy.presentation(task, attempt)
            var gate = nagGate.decide(task, plan)
            if (gate is GateResult.Delay) {
                if (!awaitStateOrTimeout(task.id, 60_000L)) break
                val refreshed = taskRepository.get(task.id) ?: break
                gate = nagGate.decide(refreshed, plan)
            }
            activeAttempts[task.id] = attempt
            when (gate) {
                is GateResult.Silent -> {
                    ringtonePlayer.stop(task.id)
                    val notification = notificationFactory.ongoingNotification(task, gate.plan, attempt)
                    val notificationId = notificationFactory.notificationId(task.id)
                    activeNotifications[notificationId] = notification
                    notificationFactory.notify(notificationId, notification)
                    if (gate.plan.fullScreen) launchFullScreen(task, gate.plan, attempt)
                }
                is GateResult.Normal -> {
                    ringtonePlayer.play(task.id, gate.plan.sound, soundUri(task), scope, forceLoud = task.forceLoud)
                    val notification = notificationFactory.ongoingNotification(task, gate.plan, attempt)
                    activeNotifications[notificationFactory.notificationId(task.id)] = notification
                    notificationFactory.notify(notificationFactory.notificationId(task.id), notification)
                    if (gate.plan.fullScreen) launchFullScreen(task, gate.plan, attempt)
                }
                is GateResult.Delay -> Unit
            }
            if (plan.bypassDnd && !notificationFactory.dndAccessGranted()) {
                runCatching {
                    notificationFactory.notify(
                        notificationFactory.dndPermissionNotificationId(task.id),
                        notificationFactory.dndPermissionNotification(),
                    )
                }
            }
            logIgnored(task, attempt, if (plan.fullScreen) ReminderChannel.FULLSCREEN else ReminderChannel.NOTIFICATION)
        }
    }

    /**
     * 每次解锁复现：不新建日志、不重置数据库，只把当前任务的呈现重新拉起来。
     * 由 [UnlockReminderCoordinator] 在 ACTION_USER_PRESENT 时触发。
     */
    private suspend fun present(taskId: Long) {
        val task = activeTasks[taskId] ?: taskRepository.get(taskId) ?: return
        if (!task.enabled || task.state != TaskState.AWAITING_ACK) return
        val attempt = activeAttempts[taskId] ?: 1
        val plan = when (val gate = nagGate.decide(task, StrengthPolicy.presentation(task, attempt))) {
            is GateResult.Silent -> gate.plan
            is GateResult.Delay -> gate.plan
            is GateResult.Normal -> gate.plan
        }
        if (plan.sound == SoundMode.NONE) {
            ringtonePlayer.stop(taskId)
        } else {
            ringtonePlayer.play(taskId, plan.sound, soundUri(task), scope, forceLoud = task.forceLoud)
        }
        val id = notificationFactory.notificationId(taskId)
        val notification = notificationFactory.ongoingNotification(task, plan, attempt)
        activeNotifications[id] = notification
        notificationFactory.notify(id, notification)
        startForegroundCompat(id, notification)
        if (plan.fullScreen) launchFullScreen(task, plan, attempt)
    }

    private suspend fun awaitStateOrTimeout(taskId: Long, millis: Long): Boolean {
        var remaining = millis
        while (remaining > 0) {
            val step = remaining.coerceAtMost(1000L)
            delay(step)
            remaining -= step
            val current = taskRepository.get(taskId) ?: return false
            if (current.state != TaskState.AWAITING_ACK) return false
        }
        return true
    }

    private suspend fun downgradeToSticky(task: Task, attempt: Int) {
        ringtonePlayer.stop(task.id)
        val plan = StrengthPolicy.base(task.strengthLevel)
        notificationFactory.notify(
            notificationFactory.notificationId(task.id),
            notificationFactory.ongoingNotification(task, plan, attempt),
        )
        logIgnored(task, attempt, ReminderChannel.NOTIFICATION)
    }

    private fun placeholder(taskId: Long): Notification {
        val fake = Task(id = taskId, title = "提醒")
        return notificationFactory.ongoingNotification(fake, StrengthPolicy.base(fake.strengthLevel), 1)
    }

    private fun placeholderId(taskId: Long): Int = notificationFactory.notificationId(taskId) + FOREGROUND_PLACEHOLDER_OFFSET

    private suspend fun soundUri(task: Task): String? {
        val global = runCatching { settingsRepository.current().soundUri }.getOrNull()
        return SoundSelection.effective(task.soundUri, global)
    }

    private fun startForegroundCompat(id: Int, notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, id, notification, type)
    }

    /**
     * 前台服务只有一条通知。某个任务结束后，把剩余任务中的任意一条重新提升为
     * 前台通知；全部结束后再停掉前台并关闭服务。
     */
    private fun syncForeground() {
        if (jobs.isEmpty()) {
            activeNotifications.clear()
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        acquireWakeLock()
        val entry = activeNotifications.entries.firstOrNull() ?: return
        startForegroundCompat(entry.key, entry.value)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "niupitang:reminder").apply {
            setReferenceCounted(false)
            // 不设 10 分钟超时：L4 催办可能持续更久，超时会让 CPU 在提醒中途睡回去。
            // 最后一个任务结束时由 [releaseWakeLock] 统一释放。
            runCatching { acquire() }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun stopEverything() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        activeTasks.clear()
        activeAttempts.clear()
        activeNotifications.clear()
        ringtonePlayer.stopAll()
        activityLauncher.cancelAll()
        notificationFactory.cancelReminderGroupSummary()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (jobs.isNotEmpty()) {
            val id = jobs.keys.first()
            runCatching { ContextCompat.startForegroundService(this, intentFor(this, id, 1)) }
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        instance = null
        jobs.values.forEach { it.cancel() }
        activeTasks.clear()
        activeAttempts.clear()
        activeNotifications.clear()
        ringtonePlayer.stopAll()
        activityLauncher.cancelAll()
        notificationFactory.cancelReminderGroupSummary()
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    private fun updateGroupSummary() {
        runCatching {
            notificationFactory.updateReminderGroupSummary(activeTasks.values.toList())
        }
    }

    companion object {
        private const val TAG = "ReminderService"
        private const val FOREGROUND_PLACEHOLDER_OFFSET = 100_000
        const val ACTION_STOP_ALL = "com.niupitang.action.STOP_ALL"
        const val ACTION_REPRESENT = "com.niupitang.action.REPRESENT"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_ATTEMPT = "attempt"

        @Volatile
        private var instance: ReminderService? = null

        fun intentFor(context: Context, taskId: Long, attempt: Int = 1): Intent =
            Intent(context, ReminderService::class.java).apply {
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_ATTEMPT, attempt)
            }

        fun start(context: Context, taskId: Long, attempt: Int = 1) {
            runCatching { ContextCompat.startForegroundService(context, intentFor(context, taskId, attempt)) }
        }

        /**
         * 提醒服务正在为这个任务催办时，只触发一次「重新呈现」，不新建日志、
         * 不重置催办次数。返回 false 表示服务不在，由调用方走正常恢复链路。
         */
        fun presentIfRunning(context: Context, taskId: Long, attempt: Int? = null): Boolean {
            val service = instance ?: return false
            if (!service.activeTasks.containsKey(taskId)) return false
            return runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ReminderService::class.java).apply {
                        action = ACTION_REPRESENT
                        putExtra(EXTRA_TASK_ID, taskId)
                        if (attempt != null) putExtra(EXTRA_ATTEMPT, attempt)
                    },
                )
                true
            }.getOrDefault(false)
        }

        fun stopAll(context: Context) {
            runCatching {
                context.startService(Intent(context, ReminderService::class.java).setAction(ACTION_STOP_ALL))
            }
        }

        fun refreshActiveReminders() {
            instance?.reapplyActivePresentation()
        }
    }
}
