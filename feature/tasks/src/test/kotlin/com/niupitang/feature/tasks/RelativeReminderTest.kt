package com.niupitang.feature.tasks

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class RelativeReminderTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    @Test
    fun `target adds minutes and crosses midnight`() {
        val now = ZonedDateTime.of(2026, 12, 29, 23, 50, 0, 0, zone)
        val target = relativeTarget(now, 30)
        assertEquals(2026, target.year)
        assertEquals(12, target.monthValue)
        assertEquals(30, target.dayOfMonth)
        assertEquals(0, target.hour)
        assertEquals(20, target.minute)
    }

    @Test
    fun `duration text formats hours and minutes`() {
        assertEquals("5 分钟", formatRelativeDuration(5))
        assertEquals("1 小时", formatRelativeDuration(60))
        assertEquals("1 小时 30 分钟", formatRelativeDuration(90))
        assertEquals("5 小时", formatRelativeDuration(300))
    }

    @Test
    fun `duration is clamped to one minute through seven days`() {
        assertEquals("1 分钟", formatRelativeDuration(0))
        assertEquals("168 小时", formatRelativeDuration(MAX_RELATIVE_MINUTES + 100))
        val now = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, zone)
        assertEquals(now.plusMinutes(1), relativeTarget(now, -10))
        assertEquals(now.plusMinutes(MAX_RELATIVE_MINUTES.toLong()), relativeTarget(now, MAX_RELATIVE_MINUTES + 10))
    }

    @Test
    fun `preview text shows today tomorrow or date`() {
        val day = ZonedDateTime.of(2026, 12, 29, 13, 30, 0, 0, zone)
        assertEquals("将在 今天 18:30 提醒（5 小时后）", formatRelativeTarget(day, 300))

        val lateNight = ZonedDateTime.of(2026, 12, 29, 23, 50, 0, 0, zone)
        assertEquals("将在 明天 00:20 提醒（30 分钟后）", formatRelativeTarget(lateNight, 30))

        val multiDay = ZonedDateTime.of(2026, 12, 29, 10, 0, 0, 0, zone)
        assertEquals("将在 1月2日 14:00 提醒（100 小时后）", formatRelativeTarget(multiDay, 6000))
    }
}
