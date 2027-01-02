package com.niupitang.service.alarmcore

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.importantDueLabel
import com.niupitang.domain.model.isImportantVisibleOn
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** 一次今日概览的快照：用于通知卡片，也用于设置页手动生成后的即时弹窗。 */
data class DailyDigestSnapshot(
    val count: Int,
    val lines: List<String>,
)

@Singleton
class DailyDigestScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val taskRepository: TaskRepository,
    private val leaveRepository: LeaveRepository,
    private val holidayRepository: HolidayRepository,
    private val notificationFactory: NotificationFactory,
) {
    /** 按设置里的每日概览时间安排下一次；关闭时取消任务。 */
    suspend fun scheduleNext() {
        val settings = settingsRepository.current()
        if (!settings.dailyDigestEnabled) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            return
        }
        scheduleNext(settings.dailyDigestHour, settings.dailyDigestMinute)
    }

    fun scheduleNext(hour: Int, minute: Int) {
        val now = LocalDateTime.now()
        var next = LocalDateTime.of(LocalDate.now(), LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis().coerceAtLeast(0)
        val request = OneTimeWorkRequestBuilder<DailyDigestWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /** 立即生成并展示今日概览通知，返回本次概览内容。 */
    suspend fun showNow(): DailyDigestSnapshot {
        val settings = settingsRepository.current()
        val tasks = taskRepository.getEnabled()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val now = Instant.now()
        val holiday = runCatching { holidayRepository.calendar() }.getOrNull()
        val leaves = runCatching { leaveRepository.getAll() }.getOrDefault(emptyList())
        val todays = tasks.filter { task ->
            task.nextFireAt?.atZone(zone)?.toLocalDate() == today
        }.sortedBy { it.nextFireAt }
        val todayIds = todays.map { it.id }.toSet()
        // 重要任务同样受暂停、请假、节假日策略约束；不在今天到点的也列进来，标出还有几天。
        val importantExtra = tasks.filter { task ->
            task.id !in todayIds && task.nextFireAt != null && task.isImportantVisibleOn(
                today,
                holiday,
                leaves.filter { task.id in it.taskIds }.map { it.startDate..it.endDate },
            )
        }.sortedBy { it.nextFireAt }
        val importantLines = importantExtra.map { task ->
            val due = task.importantDueLabel(now)?.let { " · $it" }.orEmpty()
            "重要 · ${task.title}$due"
        }
        val todayLines = todays.map { task ->
            val time = task.nextFireAt?.atZone(zone)?.toLocalTime()
            val base = if (time != null) {
                "%02d:%02d %s".format(time.hour, time.minute, task.title)
            } else {
                task.title
            }
            if (task.important) "$base · 重要" else base
        }
        val lines = importantLines + todayLines
        notificationFactory.notify(
            DIGEST_NOTIFICATION_ID,
            notificationFactory.digestNotification(lines.size, lines, settings.dailyDigestStrength),
        )
        return DailyDigestSnapshot(count = lines.size, lines = lines)
    }

    companion object {
        private const val UNIQUE_NAME = "daily_digest"
        private const val DIGEST_NOTIFICATION_ID = 8100
    }
}

class DailyDigestWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val entry = AlarmCoreEntryPoint.resolve(applicationContext)
        val settings = entry.settingsRepository().current()
        val scheduler = entry.dailyDigestScheduler()
        if (settings.dailyDigestEnabled) {
            runCatching { scheduler.showNow() }
        }
        scheduler.scheduleNext()
        return Result.success()
    }
}
