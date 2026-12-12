package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niupitang.core.common.AlarmDisplayState
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.GiveUpTodayUseCase
import com.niupitang.domain.usecase.SkipTodayUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var completeTask: CompleteTaskUseCase
    @Inject lateinit var snoozeTask: SnoozeTaskUseCase
    @Inject lateinit var skipToday: SkipTodayUseCase
    @Inject lateinit var giveUpToday: GiveUpTodayUseCase
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var ringtonePlayer: RingtonePlayer

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FIRE -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId <= 0L) return
                val kind = intent.getIntExtra(EXTRA_KIND, AlarmScheduler.KIND_MAIN)
                if (kind == AlarmScheduler.KIND_PRE) {
                    handlePreAlert(context, taskId)
                } else {
                    ReminderService.start(context, taskId, 1)
                }
            }
            ACTION_TASK_ACTION -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                val action = intent.getStringExtra(EXTRA_ACTION) ?: return
                if (taskId <= 0L) return
                notificationFactory.cancelAll(taskId)
                // 即使提醒服务已经被系统杀掉，用户从通知点动作时也要立即收声。
                ringtonePlayer.stop(taskId)
                val pending = goAsync()
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        runCatching {
                            when (action) {
                                ReminderAction.COMPLETE.name -> completeTask(taskId, ReminderChannelCompat.of(intent))
                                ReminderAction.SNOOZE.name -> snoozeTask(taskId)
                                ReminderAction.SKIP.name -> skipToday(taskId)
                                ReminderAction.GIVE_UP.name -> giveUpToday(taskId)
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun handlePreAlert(context: Context, taskId: Long) {
        // 新的一轮提醒已经开始（预提醒），清掉上一轮完成时留下的「已处理」标记，
        // 否则用户点预提醒会看到一个刚打开就消失的空白页。
        AlarmDisplayState.clearDismissed(taskId)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = AlarmCoreEntryPoint.resolve(context).taskRepository()
                val task = repo.get(taskId) ?: return@launch
                notificationFactory.notify(
                    notificationFactory.preAlertNotificationId(taskId),
                    notificationFactory.preAlertNotification(task),
                )
            } finally {
                pending.finish()
            }
        }
    }
    companion object {
        const val ACTION_FIRE = "com.niupitang.action.FIRE"
        const val ACTION_TASK_ACTION = "com.niupitang.action.TASK_ACTION"
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_KIND = "kind"
        const val EXTRA_ACTION = "action"
    }
}

private object ReminderChannelCompat {
    fun of(intent: Intent): com.niupitang.domain.model.ReminderChannel =
        runCatching {
            com.niupitang.domain.model.ReminderChannel.valueOf(
                intent.getStringExtra("channel") ?: "NOTIFICATION"
            )
        }.getOrDefault(com.niupitang.domain.model.ReminderChannel.NOTIFICATION)
}
