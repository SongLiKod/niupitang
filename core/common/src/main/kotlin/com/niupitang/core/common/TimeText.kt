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

    data class CountdownParts(
        val days: Long,
        val hours: Int,
        val minutes: Int,
        val seconds: Int,
    )

    fun countdownParts(target: Instant, now: Instant): CountdownParts {
        val seconds = Duration.between(now, target).seconds.coerceAtLeast(0)
        return CountdownParts(
            days = seconds / 86_400,
            hours = ((seconds % 86_400) / 3_600).toInt(),
            minutes = ((seconds % 3_600) / 60).toInt(),
            seconds = (seconds % 60).toInt(),
        )
    }

    fun countdown(target: Instant, now: Instant): String {
        val parts = countdownParts(target, now)
        val hours = parts.hours.toString().padStart(2, '0')
        val minutes = parts.minutes.toString().padStart(2, '0')
        return when {
            parts.days > 0 -> "${parts.days}天 $hours:$minutes"
            else -> "$hours:$minutes:${parts.seconds.toString().padStart(2, '0')}"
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

    /** 统一的长按完成时长文案，例如 600 → "0.6 秒"，1000 → "1 秒"。 */
    fun holdDuration(millis: Int): String =
        if (millis % 1000 == 0) "${millis / 1000} 秒"
        else "%.1f 秒".format(Locale.US, millis / 1000f)
}
