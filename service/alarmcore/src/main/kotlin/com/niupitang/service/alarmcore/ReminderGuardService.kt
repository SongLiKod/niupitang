package com.niupitang.service.alarmcore

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.usecase.RescheduleAllUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 后台守护服务。
 *
 * 它不是提醒的主链路：到点唤醒仍由 [AlarmScheduler] 的精确闹钟负责，
 * 系统在进程被杀后也会保留 PendingIntent。这个服务做两件事：
 * 1. 用低优先级前台通知降低「划掉最近任务后进程被清」的概率；
 * 2. 每 15 分钟重排一次，万一某个 ROM 清理了闹钟，也能尽快补回来。
 *
 * 注意：用户在系统设置里点「强行停止」会冻结应用并清空所有闹钟，
 * 任何第三方 App 都无法绕过，这个服务也不例外。
 */
@AndroidEntryPoint
class ReminderGuardService : Service() {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var rescheduleAll: RescheduleAllUseCase
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var logger: AppLogger

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        runCatching { notificationFactory.createChannels() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val foregroundStarted = runCatching {
            startForegroundCompat()
        }.onFailure {
            logger.e(TAG, "guard startForeground failed", it)
            stopSelf()
        }.isSuccess
        if (!foregroundStarted) return START_NOT_STICKY

        if (loop?.isActive == true) return START_STICKY

        loop = scope.launch {
            if (!settingsRepository.current().guardServiceEnabled) {
                stopSelf()
                return@launch
            }
            // 服务启动时立刻补排一次，覆盖「进程刚被系统重建」的场景。
            runCatching { rescheduleAll() }
                .onFailure { logger.e(TAG, "guard initial reschedule failed", it) }

            while (isActive) {
                delay(RESCHEDULE_INTERVAL_MS)
                if (!settingsRepository.current().guardServiceEnabled) {
                    stopSelf()
                    break
                }
                runCatching { rescheduleAll() }
                    .onFailure { logger.e(TAG, "guard periodic reschedule failed", it) }
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // 用户从最近任务划掉时，尝试把守护服务再拉起来；能否成功由 ROM 决定。
        runCatching { start(applicationContext) }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        loop?.cancel()
        scope.cancel()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NotificationFactory.GUARD_NOTIFICATION_ID,
            notificationFactory.guardNotification(),
            type,
        )
    }

    companion object {
        private const val TAG = "ReminderGuardService"
        private const val RESCHEDULE_INTERVAL_MS = 15 * 60 * 1000L

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, ReminderGuardService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, ReminderGuardService::class.java))
            }
        }
    }
}
