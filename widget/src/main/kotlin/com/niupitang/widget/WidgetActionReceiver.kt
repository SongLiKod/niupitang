package com.niupitang.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.niupitang.domain.model.ReminderChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_COMPLETE) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId <= 0L) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching {
                    WidgetEntryPoint.resolve(context).completeTask()(taskId, ReminderChannel.NOTIFICATION)
                }
                TodayWidgetProvider.updateAll(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE = "com.niupitang.widget.COMPLETE"
        const val EXTRA_TASK_ID = "task_id"
    }
}
