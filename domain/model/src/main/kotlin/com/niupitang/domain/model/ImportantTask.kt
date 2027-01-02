package com.niupitang.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 节假日数据里某天是否休息日；缺数据时降级为仅按周末判断。 */
fun HolidayData?.isRestDay(date: LocalDate): Boolean {
    val entry = this?.byDate?.get(date.toString())
    return when (entry?.type) {
        HolidayType.HOLIDAY -> true
        HolidayType.WORKDAY -> false
        null -> date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
    }
}

/**
 * 重要任务当天是否该展示。
 * 暂停、已完成/归档、请假、节假日策略不命中时，和普通提醒一样不出现；静音不影响展示。
 */
fun Task.isImportantVisibleOn(
    date: LocalDate,
    holiday: HolidayData?,
    leaveRanges: List<ClosedRange<LocalDate>> = emptyList(),
): Boolean {
    if (!important || !enabled) return false
    if (state == TaskState.DONE || state == TaskState.ARCHIVED) return false
    if (isOnLeave(date) || leaveRanges.any { it.contains(date) }) return false
    val restDay = holiday.isRestDay(date)
    return when (holidayPolicy) {
        HolidayPolicy.IGNORE -> true
        HolidayPolicy.SKIP -> !restDay
        HolidayPolicy.ONLY -> restDay
    }
}

/** 最近一条重要任务：按下一次提醒时间排序，没有时间的排最后。 */
fun List<Task>.nearestImportant(): Task? =
    filter { it.important }.minWithOrNull(
        compareBy<Task> { it.nextFireAt == null }.thenBy { it.nextFireAt },
    )

/** 重要任务到期简述：今天 / 明天 / N 天后；没有下一次提醒时返回 null。 */
fun Task.importantDueLabel(now: Instant, zone: ZoneId = ZoneId.systemDefault()): String? {
    val target = nextFireAt ?: return null
    val days = ChronoUnit.DAYS.between(
        now.atZone(zone).toLocalDate(),
        target.atZone(zone).toLocalDate(),
    )
    return when {
        days <= 0L -> "今天"
        days == 1L -> "明天"
        else -> "${days}天后"
    }
}
