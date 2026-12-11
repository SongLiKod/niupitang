package com.niupitang.domain.engine

import com.niupitang.domain.model.HolidayPolicy
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.Task
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.min

/**
 * 纯 Kotlin 规则引擎：计算严格晚于 [after] 的下一次触发时间。
 * 无 Android 依赖，可直接 JVM 单测。
 */
object RuleEngine {

    const val MAX_LOOKAHEAD_DAYS = 400

    fun next(
        task: Task,
        after: Instant,
        zone: ZoneId,
        calendar: HolidayCalendar,
    ): Instant? {
        if (!task.enabled) return null
        val maxOccurrences = task.maxOccurrences
        if (maxOccurrences != null && task.doneOccurrences >= maxOccurrences) return null
        if (task.ruleType == RuleType.ONCE) return nextOnce(task, after, zone, calendar)

        val endDate = task.endDate
        var date = after.atZone(zone).toLocalDate()
        val start = task.startDate
        if (start != null && date < start) date = start

        repeat(MAX_LOOKAHEAD_DAYS) {
            if (endDate != null && date > endDate) return null
            if (start != null && date < start) {
                date = date.plusDays(1)
                return@repeat
            }
            val instant = ZonedDateTime.of(date, triggerTime(task), zone).toInstant()
            if (instant.isAfter(after) &&
                matchesRule(task, date) &&
                matchesHoliday(task, date, calendar)
            ) {
                return instant
            }
            date = date.plusDays(1)
        }
        return null
    }

    private fun nextOnce(
        task: Task,
        after: Instant,
        zone: ZoneId,
        calendar: HolidayCalendar,
    ): Instant? {
        if (task.doneOccurrences > 0) return null
        val base = task.startDate ?: task.createdAt.atZone(zone).toLocalDate()
        if (task.endDate != null && base > task.endDate) return null
        if (!matchesHoliday(task, base, calendar)) return null
        val instant = ZonedDateTime.of(base, triggerTime(task), zone).toInstant()
        return if (instant.isAfter(after)) instant else null
    }

    fun matchesRule(task: Task, date: LocalDate): Boolean = when (task.ruleType) {
        RuleType.ONCE, RuleType.DAILY -> true
        RuleType.WEEKLY -> (task.weekdaysMask shr (date.dayOfWeek.value - 1)) and 1 == 1
        RuleType.INTERVAL -> matchesInterval(task, date)
    }

    private fun matchesInterval(task: Task, date: LocalDate): Boolean {
        val anchor = task.startDate ?: return true
        if (date < anchor) return false
        val n = task.intervalN.coerceAtLeast(1).toLong()
        return when (task.intervalUnit) {
            IntervalUnit.DAY -> ChronoUnit.DAYS.between(anchor, date) % n == 0L
            IntervalUnit.WEEK -> ChronoUnit.DAYS.between(anchor, date) % (7L * n) == 0L
            IntervalUnit.MONTH -> {
                val months = ChronoUnit.MONTHS.between(anchor, date)
                val targetDay = min(anchor.dayOfMonth, YearMonth.from(date).lengthOfMonth())
                months % n == 0L && date.dayOfMonth == targetDay
            }
        }
    }

    fun matchesHoliday(task: Task, date: LocalDate, calendar: HolidayCalendar): Boolean {
        val rest = calendar.isRestDay(date)
        return when (task.holidayPolicy) {
            HolidayPolicy.IGNORE -> true
            HolidayPolicy.SKIP -> !rest
            HolidayPolicy.ONLY -> rest
        }
    }

    private fun triggerTime(task: Task): LocalTime =
        LocalTime.of(task.triggerHour.coerceIn(0, 23), task.triggerMinute.coerceIn(0, 59))
}
