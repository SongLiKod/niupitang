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
        leaveRanges: List<ClosedRange<LocalDate>> = emptyList(),
    ): Instant? {
        if (!task.enabled) return null
        val maxOccurrences = task.maxOccurrences
        if (maxOccurrences != null && task.doneOccurrences >= maxOccurrences) return null
        if (task.ruleType == RuleType.ONCE) return nextOnce(task, after, zone, calendar, leaveRanges)

        val endDate = task.endDate
        var date = after.atZone(zone).toLocalDate()
        val start = task.startDate
        if (start != null && date < start) date = start

        val today = after.atZone(zone).toLocalDate()
        val latestLeaveEnd = (leaveRanges.map { it.endInclusive } + listOfNotNull(task.skipUntilDate)).maxOrNull()
        val skipExtra = latestLeaveEnd?.let { end ->
            if (end.isBefore(today)) 0L else ChronoUnit.DAYS.between(today, end) + 1L
        } ?: 0L
        val lookahead = maxOf(lookaheadDays(task).toLong(), skipExtra + 7L)
            .coerceAtMost(10L * 366L)
            .toInt()
        repeat(lookahead) {
            if (endDate != null && date > endDate) return null
            if (start != null && date < start) {
                date = date.plusDays(1)
                return@repeat
            }
            val instant = ZonedDateTime.of(date, triggerTime(task), zone).toInstant()
            if (instant.isAfter(after) &&
                !isOnLeave(task, date, leaveRanges) &&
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
        leaveRanges: List<ClosedRange<LocalDate>>,
    ): Instant? {
        if (task.doneOccurrences > 0) return null
        val base = task.startDate ?: task.createdAt.atZone(zone).toLocalDate()
        if (task.endDate != null && base > task.endDate) return null
        if (isOnLeave(task, base, leaveRanges)) return null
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
                // 按「年月」计算跨月数，而不是 ChronoUnit.MONTHS.between(anchor, date)：
                // 后者在目标日被月末裁剪时会少算一个月，导致「每 2 个月」这类规则
                // 在相邻月份也误匹配。例如 8/31 锚点、每 2 个月的规则不应命中 9/30。
                val anchorMonth = YearMonth.from(anchor)
                val dateMonth = YearMonth.from(date)
                val months = ChronoUnit.MONTHS.between(anchorMonth, dateMonth)
                val targetDay = min(anchor.dayOfMonth, dateMonth.lengthOfMonth())
                months >= 0 && months % n == 0L && date.dayOfMonth == targetDay
            }
        }
    }

    /**
     * 按规则跨度动态放宽前瞻窗口。固定 400 天会让「每 24/30 个月」的规则
     * 在两次触发之间返回 null，看起来像任务被吞掉。
     */
    private fun lookaheadDays(task: Task): Int {
        if (task.ruleType != RuleType.INTERVAL) return MAX_LOOKAHEAD_DAYS
        val n = task.intervalN.coerceIn(1, 30).toLong()
        val span = when (task.intervalUnit) {
            IntervalUnit.DAY -> n + 1
            IntervalUnit.WEEK -> n * 7 + 7
            IntervalUnit.MONTH -> n * 31 + 31
        }
        return span.coerceAtMost(3L * 366L).toInt().coerceAtLeast(MAX_LOOKAHEAD_DAYS)
    }

    private fun isOnLeave(
        task: Task,
        date: LocalDate,
        leaveRanges: List<ClosedRange<LocalDate>>,
    ): Boolean = task.isOnLeave(date) || leaveRanges.any { it.contains(date) }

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
