package com.niupitang.service.location

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.location.LocationManager
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.model.GeoReminderRepository
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.service.alarmcore.NotificationFactory
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class GeoFenceReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderRepository: GeoReminderRepository
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var logger: AppLogger

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (id <= 0L) return
        if (!intent.hasExtra(LocationManager.KEY_PROXIMITY_ENTERING)) return
        val entering = intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, false)
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val reminder = runCatching { reminderRepository.get(id) }.getOrNull() ?: return@launch
                if (!reminder.enabled) return@launch
                val expectedEnter = reminder.trigger == GeoTrigger.ENTER
                if (entering != expectedEnter) return@launch
                val now = Instant.now()
                // 应用启动/重注册 proximity alert 时，系统可能在当前位置再次触发一次；做 10 分钟冷却，
                // 避免每次打开 App 都重复弹同一条“已到达”提醒。
                val last = reminder.lastTriggeredAt
                if (last != null && kotlin.math.abs(java.time.Duration.between(last, now).seconds) < 600) {
                    return@launch
                }
                reminderRepository.markTriggered(id, now)
                notificationFactory.notify(
                    notificationFactory.geoNotificationId(id),
                    notificationFactory.geoReminderNotification(reminder),
                )
            } catch (t: Throwable) {
                logger.w(TAG, "geo fence notification failed", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "GeoFenceReceiver"
        const val EXTRA_REMINDER_ID = "geo_reminder_id"
    }
}
