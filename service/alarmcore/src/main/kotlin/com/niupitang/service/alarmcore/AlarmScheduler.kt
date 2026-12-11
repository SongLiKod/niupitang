package com.niupitang.service.alarmcore

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.Task
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** requestCode = taskId * 10 + kind（1=主提醒，2=预提醒，3=催办预留）。 */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationFactory: NotificationFactory,
    private val commandBus: ReminderCommandBus,
) : ReminderScheduler {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(task: Task) {
        val at = task.nextFireAt ?: return
        scheduleAt(task, at, KIND_MAIN)
    }

    override fun schedulePreAlert(task: Task) {
        val at = task.nextFireAt ?: return
        if (task.preAlertMinutes <= 0) return
        val preAt = at.minusSeconds(task.preAlertMinutes * 60L)
        if (preAt.isAfter(Instant.now())) scheduleAt(task, preAt, KIND_PRE)
    }

    override fun cancel(task: Task) {
        alarmManager.cancel(pendingIntent(task.id, KIND_MAIN))
    }

    override fun cancelPreAlert(task: Task) {
        alarmManager.cancel(pendingIntent(task.id, KIND_PRE))
    }

    override fun stopNagging(taskId: Long) {
        notificationFactory.cancelAll(taskId)
        commandBus.stop(taskId)
    }

    fun scheduleAt(task: Task, at: Instant, kind: Int = KIND_MAIN) {
        val pi = pendingIntent(task.id, kind)
        val showIntent = PendingIntent.getActivity(
            context,
            (task.id * 100).toInt() + kind,
            Intent().apply {
                setClassName(context.packageName, "com.niupitang.feature.alarm.AlarmActivity")
                putExtra("taskId", task.id)
                putExtra("attempt", 1)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (canScheduleExact()) {
            runCatching {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(at.toEpochMilli(), showIntent),
                    pi,
                )
            }.onFailure {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        }
    }

    fun canScheduleExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    private fun pendingIntent(taskId: Long, kind: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(AlarmReceiver.EXTRA_TASK_ID, taskId)
            putExtra(AlarmReceiver.EXTRA_KIND, kind)
        }
        return PendingIntent.getBroadcast(
            context,
            (taskId * 10 + kind).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val KIND_MAIN = 1
        const val KIND_PRE = 2
        const val KIND_NAG = 3
    }
}
