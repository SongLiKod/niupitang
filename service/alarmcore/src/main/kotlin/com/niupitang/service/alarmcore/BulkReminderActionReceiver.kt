package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BulkReminderActionReceiver : BroadcastReceiver() {

    @Inject lateinit var taskRepository: TaskRepository
    @Inject lateinit var completeTask: CompleteTaskUseCase
    @Inject lateinit var snoozeTask: SnoozeTaskUseCase
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var ringtonePlayer: RingtonePlayer

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_SNOOZE_ALL && action != ACTION_COMPLETE_ALL) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val tasks = runCatching { taskRepository.getAwaitingAck() }.getOrDefault(emptyList())
                tasks.forEach { task ->
                    runCatching {
                        if (action == ACTION_COMPLETE_ALL) {
                            completeTask(task.id)
                        } else {
                            snoozeTask(task.id)
                        }
                    }
                }
                ringtonePlayer.stopAll()
                notificationFactory.cancelReminderGroupSummary()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE_ALL = "com.niupitang.action.SNOOZE_ALL_REMINDERS"
        const val ACTION_COMPLETE_ALL = "com.niupitang.action.COMPLETE_ALL_REMINDERS"
    }
}
