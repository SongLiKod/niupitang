package com.niupitang.core.common

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeText {
    private val dateFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    private val fullFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)
    private val logFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss", Locale.CHINA)

    fun countdown(target: Instant, now: Instant): String {
        val seconds = Duration.between(now, target).seconds.coerceAtLeast(0)
        val days = seconds / 86_400
        val hours = (seconds % 86_400) / 3_600
        val minutes = (seconds % 3_600) / 60
        val secs = seconds % 60
        return when {
            days > 0 -> "${days}天 ${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}"
            else -> "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
        }
    }

    fun today(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

    fun date(date: LocalDate): String = date.format(dateFormatter)

    fun dateTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        instant.atZone(zone).format(fullFormatter)

    fun logTime(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        instant.atZone(zone).format(logFormatter)

    fun minutesOfDayLabel(minutes: Int): String =
        "%02d:%02d".format(minutes / 60, minutes % 60)
}
