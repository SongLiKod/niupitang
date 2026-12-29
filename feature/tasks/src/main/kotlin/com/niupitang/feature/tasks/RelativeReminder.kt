package com.niupitang.feature.tasks

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** 倒计时创建的时长范围：1 分钟 ~ 7 天。 */
const val MIN_RELATIVE_MINUTES = 1
const val MAX_RELATIVE_MINUTES = 7 * 24 * 60

/** 快捷时长（分钟）：5 分钟 / 15 分钟 / 30 分钟 / 1 小时 / 2 小时 / 5 小时。 */
val RELATIVE_QUICK_MINUTES = listOf(5, 15, 30, 60, 120, 300)

private val CLOCK_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

fun relativeTarget(now: ZonedDateTime, totalMinutes: Int): ZonedDateTime =
    now.plusMinutes(totalMinutes.coerceIn(MIN_RELATIVE_MINUTES, MAX_RELATIVE_MINUTES).toLong())

fun formatRelativeDuration(totalMinutes: Int): String {
    val minutes = totalMinutes.coerceIn(MIN_RELATIVE_MINUTES, MAX_RELATIVE_MINUTES)
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours > 0 && rest > 0 -> "$hours 小时 $rest 分钟"
        hours > 0 -> "$hours 小时"
        else -> "$rest 分钟"
    }
}

/** 预览文案，例如「将在 今天 18:30 提醒（5 小时后）」，跨天显示明天或具体日期。 */
fun formatRelativeTarget(now: ZonedDateTime, totalMinutes: Int): String {
    val target = relativeTarget(now, totalMinutes)
    val today = now.toLocalDate()
    val day = when (target.toLocalDate()) {
        today -> "今天"
        today.plusDays(1) -> "明天"
        else -> "${target.monthValue}月${target.dayOfMonth}日"
    }
    return "将在 $day ${target.format(CLOCK_FORMAT)} 提醒（${formatRelativeDuration(totalMinutes)}后）"
}
