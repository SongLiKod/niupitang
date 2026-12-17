package com.niupitang.service.alarmcore

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.ReminderMuteScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** 静音窗口的开始/结束系统闹钟；任务重排本身不依赖它们。 */
@Singleton
class MuteAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notificationFactory: NotificationFactory,
) : ReminderMuteScheduler {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(window: MuteWindow) {
        val now = Instant.now()
        if (window.startAt.isAfter(now)) {
            setAlarm(window.startAt, pendingIntent(window.id, kind = KIND_START))
        }
        if (window.endAt.isAfter(now)) {
            setAlarm(window.endAt, pendingIntent(window.id, kind = KIND_END))
        }
    }

    override fun cancel(window: MuteWindow) {
        alarmManager.cancel(pendingIntent(window.id, kind = KIND_START))
        alarmManager.cancel(pendingIntent(window.id, kind = KIND_END))
    }

    private fun setAlarm(at: Instant, pi: PendingIntent) {
        val triggerAt = at.toEpochMilli()
        if (canScheduleExact()) {
            runCatching {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }.onFailure {
                runCatching {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }
        } else {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }
    }

    private fun canScheduleExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    private fun pendingIntent(windowId: Long, kind: Int): PendingIntent {
        val action = if (kind == KIND_START) {
            MuteWindowReceiver.ACTION_START
        } else {
            MuteWindowReceiver.ACTION_END
        }
        val intent = Intent(context, MuteWindowReceiver::class.java).apply {
            this.action = action
            putExtra(MuteWindowReceiver.EXTRA_WINDOW_ID, windowId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationFactory.requestCode(windowId, 300 + kind),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val KIND_START = 1
        const val KIND_END = 2
    }
}
