package com.niupitang.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock

/**
 * 小组件要显示“还有多少分钟/秒”，系统默认 30 分钟才更新一次，不够用。
 * 没有“天”时显示秒，需要秒级刷新；有“天”时一分钟刷新一次即可。
 * 没有任务或已经到点就取消。
 */
object WidgetUpdateScheduler {
    private const val REQUEST_CODE = 6101

    fun schedule(context: Context, intervalMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching {
            alarmManager.setWindow(
                AlarmManager.ELAPSED_REALTIME,
                SystemClock.elapsedRealtime() + intervalMillis.coerceAtLeast(1_000L),
                0L,
                pendingIntent(context),
            )
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmManager.cancel(pendingIntent(context)) }
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, TodayWidgetProvider::class.java)
            .setAction(TodayWidgetProvider.ACTION_REFRESH)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
