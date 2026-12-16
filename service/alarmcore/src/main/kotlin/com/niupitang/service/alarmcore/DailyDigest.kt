package com.niupitang.service.alarmcore

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

class DailyDigestScheduler {
    fun scheduleNext(context: Context) {
        val now = LocalDateTime.now()
        var next = LocalDateTime.of(LocalDate.now(), LocalTime.of(8, 0))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<DailyDigestWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "daily_digest",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

class DailyDigestWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry = AlarmCoreEntryPoint.resolve(applicationContext)
        val settings = entry.settingsRepository().current()
        if (settings.dailyDigestEnabled) {
            val tasks = entry.taskRepository().getEnabled()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val todays = tasks.filter { task ->
                task.nextFireAt?.atZone(zone)?.toLocalDate() == today
            }.sortedBy { it.nextFireAt }
            val lines = todays.map { task ->
                val time = task.nextFireAt?.atZone(zone)?.toLocalTime()
                if (time != null) {
                    "%02d:%02d %s".format(time.hour, time.minute, task.title)
                } else {
                    task.title
                }
            }
            entry.notificationFactory().notify(
                8100,
                entry.notificationFactory().digestNotification(todays.size, lines),
            )
        }
        entry.dailyDigestScheduler().scheduleNext(applicationContext)
        return Result.success()
    }
}
