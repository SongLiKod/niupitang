package com.niupitang.feature.today

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val clockFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val dateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 HH:mm")
private val dateFormatter = DateTimeFormatter.ofPattern("M月d日")

internal fun formatMuteClock(
    instant: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String = instant.atZone(zone).format(clockFormatter)

internal fun formatMuteDateTime(
    instant: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String = instant.atZone(zone).format(dateTimeFormatter)

internal fun formatMuteRange(
    startAt: Instant,
    endAt: Instant,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val start = startAt.atZone(zone)
    val end = endAt.atZone(zone)
    return if (start.toLocalDate() == end.toLocalDate()) {
        "${start.format(dateFormatter)} ${start.format(clockFormatter)} – ${end.format(clockFormatter)}"
    } else {
        "${start.format(dateTimeFormatter)} – ${end.format(dateTimeFormatter)}"
    }
}

internal fun formatMuteRemaining(now: Instant, endAt: Instant): String {
    val total = Duration.between(now, endAt).seconds.coerceAtLeast(0L)
    val days = total / 86_400L
    val hours = (total % 86_400L) / 3_600L
    val minutes = (total % 3_600L) / 60L
    val seconds = total % 60L
    return when {
        days > 0 -> "${days}天 ${hours}小时"
        hours > 0 -> "${hours}小时 ${minutes}分"
        minutes > 0 -> "${minutes}分 ${seconds}秒"
        else -> "${seconds}秒"
    }
}
