package com.niupitang.service.alarmcore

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
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.GateResult
import com.niupitang.domain.engine.NagGate
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.engine.SoundMode
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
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

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val jobs = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notificationFactory.createChannels()
        scope.launch {
            commandBus.stops.collect { taskId -> stopTask(taskId) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            stopEverything()
            return START_NOT_STICKY
        }
        val taskId = intent?.getLongExtra(EXTRA_TASK_ID, -1L) ?: -1L
        if (taskId <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }
        val attempt = intent?.getIntExtra(EXTRA_ATTEMPT, 1) ?: 1
        val foregroundId = notificationFactory.notificationId(taskId) + FOREGROUND_PLACEHOLDER_OFFSET
        startForegroundCompat(foregroundId, placeholder(taskId))
        if (jobs[taskId]?.isActive == true) return START_STICKY
        jobs[taskId] = scope.launch {
            try {
                runCatching { startTask(taskId, attempt) }
                    .onFailure { logger.e(TAG, "startTask failed", it) }
            } finally {
                // 完成/稍后/跳过/删除后，循环退出必须立刻收声，不能等 Service 销毁。
                ringtonePlayer.stop()
                activityLauncher.cancel(taskId)
            }
            jobs.remove(taskId)
            if (jobs.isEmpty()) {
                stopForegroundDetach()
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun stopTask(taskId: Long) {
        jobs.remove(taskId)?.cancel()
        ringtonePlayer.stop()
        activityLauncher.cancel(taskId)
        notificationFactory.cancelAll(taskId)
        if (jobs.isEmpty()) {
            stopForegroundDetach()
            stopSelf()
        }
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
        val plan = StrengthPolicy.presentation(awaiting, initialAttempt)
        val gate = nagGate.decide(awaiting, plan)
        when (gate) {
            is GateResult.Silent -> ringtonePlayer.stop()
            is GateResult.Delay -> {
                delay(60_000)
                ringtonePlayer.play(plan.sound, soundUri(awaiting), scope, forceLoud = awaiting.forceLoud)
            }
            is GateResult.Normal -> ringtonePlayer.play(plan.sound, soundUri(awaiting), scope, forceLoud = awaiting.forceLoud)
        }
        val effectivePlan = when (gate) {
            is GateResult.Silent -> gate.plan
            is GateResult.Delay -> gate.plan
            is GateResult.Normal -> gate.plan
        }
        // 用真正的提醒通知重新 startForeground（而不是向已存在的占位通知 notify 更新），
        // 先启动全屏链路，再发通知/写日志。这样即使通知或数据库某一环失败，
        // 提醒页也不会被连带吞掉。
        if (effectivePlan.fullScreen) activityLauncher.show(awaiting, initialAttempt)
        runCatching {
            val actualId = notificationFactory.notificationId(taskId)
            val actual = notificationFactory.ongoingNotification(awaiting, effectivePlan, initialAttempt)
            // 先作为普通通知投递一次，让 SystemUI 走完整的 ranking/FSI 流程；
            // 再把它挂成前台通知，避免某些 ROM 对 startForeground 更新不触发全屏。
            notificationFactory.notify(actualId, actual)
            startForegroundCompat(actualId, actual)
        }.onFailure { logger.e(TAG, "startForeground(actual) failed", it) }
        if (effectivePlan.fullScreen &&
            !notificationFactory.fullScreenAllowed() &&
            !Settings.canDrawOverlays(this)
        ) {
            runCatching {
                notificationFactory.notify(
                    9800 + (taskId % 100).toInt(),
                    notificationFactory.fullScreenPermissionNotification(),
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

    private suspend fun nagLoop(initialTask: Task, initialAttempt: Int) {
        var attempt = initialAttempt
        while (scope.isActive) {
            val task = taskRepository.get(initialTask.id) ?: break
            if (task.state != TaskState.AWAITING_ACK) break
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
            when (gate) {
                is GateResult.Silent -> {
                    ringtonePlayer.stop()
                    notificationFactory.notify(
                        notificationFactory.notificationId(task.id),
                        notificationFactory.ongoingNotification(task, gate.plan, attempt),
                    )
                }
                is GateResult.Normal -> {
                    ringtonePlayer.play(gate.plan.sound, soundUri(task), scope, forceLoud = task.forceLoud)
                    notificationFactory.notify(
                        notificationFactory.notificationId(task.id),
                        notificationFactory.ongoingNotification(task, gate.plan, attempt),
                    )
                    if (gate.plan.fullScreen) activityLauncher.show(task, attempt)
                }
                is GateResult.Delay -> Unit
            }
            logIgnored(task, attempt, if (plan.fullScreen) ReminderChannel.FULLSCREEN else ReminderChannel.NOTIFICATION)
        }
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
        ringtonePlayer.stop()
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

    private fun stopForegroundDetach() {
        // 完成/稍后/跳过/删除后通知也必须消失；DETACH 会把常驻通知留在通知栏。
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "niupitang:reminder").apply {
            setReferenceCounted(false)
            runCatching { acquire(10 * 60 * 1000L) }
        }
    }

    private fun stopEverything() {
        jobs.values.forEach { it.cancel() }
        jobs.clear()
        ringtonePlayer.stop()
        activityLauncher.cancelAll()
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
        jobs.values.forEach { it.cancel() }
        ringtonePlayer.stop()
        activityLauncher.cancelAll()
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "ReminderService"
        private const val FOREGROUND_PLACEHOLDER_OFFSET = 100_000
        const val ACTION_STOP_ALL = "com.niupitang.action.STOP_ALL"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_ATTEMPT = "attempt"

        fun intentFor(context: Context, taskId: Long, attempt: Int = 1): Intent =
            Intent(context, ReminderService::class.java).apply {
                putExtra(EXTRA_TASK_ID, taskId)
                putExtra(EXTRA_ATTEMPT, attempt)
            }

        fun start(context: Context, taskId: Long, attempt: Int = 1) {
            runCatching { ContextCompat.startForegroundService(context, intentFor(context, taskId, attempt)) }
        }

        fun stopAll(context: Context) {
            runCatching {
                context.startService(Intent(context, ReminderService::class.java).setAction(ACTION_STOP_ALL))
            }
        }
    }
}
