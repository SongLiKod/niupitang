package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.TaskRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * L4「每次解锁复现」。
 *
 * `ACTION_USER_PRESENT` 不在 Android 8+ 的隐式广播豁免列表里，清单静态注册收不到；
 * 因此这里在进程存活时动态注册。进程被系统杀掉后，下一次精确闹钟或守护服务
 * 会把进程拉起来并重新注册。
 */
@Singleton
class UnlockReminderCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskRepository: TaskRepository,
    private val notificationFactory: NotificationFactory,
    private val activityLauncher: AlarmActivityLauncher,
    private val logger: AppLogger,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT) onUnlock()
        }
    }

    @Volatile
    private var registered = false

    fun ensureRegistered() {
        if (registered) return
        synchronized(this) {
            if (registered) return
            registered = runCatching {
                ContextCompat.registerReceiver(
                    context,
                    receiver,
                    IntentFilter(Intent.ACTION_USER_PRESENT),
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
                true
            }.onFailure {
                logger.e(TAG, "register USER_PRESENT failed", it)
            }.getOrDefault(false)
        }
    }

    private fun onUnlock() {
        scope.launch {
            val tasks = runCatching { taskRepository.getAwaitingAck() }
                .onFailure { logger.e(TAG, "query AWAITING_ACK failed", it) }
                .getOrDefault(emptyList())
                .filter { task ->
                    task.enabled && StrengthPolicy.presentation(task, 1).showOnUnlock
                }
            tasks.forEach { task ->
                val attempt = 1
                // 服务正在催办：只重新呈现一次，保留当前催办次数与日志。
                if (ReminderService.presentIfRunning(context, task.id, attempt)) return@forEach
                // 服务已被系统回收：先尝试把页面/通知重新拉起来，再恢复催办服务。
                val plan = StrengthPolicy.presentation(task, attempt)
                runCatching {
                    if (plan.fullScreen) activityLauncher.show(task, attempt)
                    notificationFactory.notify(
                        notificationFactory.notificationId(task.id),
                        notificationFactory.ongoingNotification(task, plan, attempt),
                    )
                    ReminderService.start(context, task.id, attempt)
                }.onFailure {
                    logger.e(TAG, "unlock re-present failed for task ${task.id}", it)
                }
            }
        }
    }

    companion object {
        private const val TAG = "UnlockReminderCoordinator"
    }
}
