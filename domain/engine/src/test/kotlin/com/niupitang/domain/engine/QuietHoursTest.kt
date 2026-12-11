package com.niupitang.domain.engine

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class QuietHoursTest {
    private val zone = ZoneId.of("Asia/Shanghai")

    private fun clockAt(time: String): Clock =
        Clock.fixed(Instant.parse("2026-03-02T${time}Z").atZone(ZoneId.of("UTC")).toInstant(), zone)

    @Test
    fun `cross midnight window matches late night`() {
        assertTrue(QuietHours.isNow(clockAt("16:00:00"), 23 * 60 + 30, 7 * 60)) // 00:00 Shanghai
        assertTrue(QuietHours.isNow(clockAt("20:00:00"), 23 * 60 + 30, 7 * 60)) // 04:00
        assertFalse(QuietHours.isNow(clockAt("02:00:00"), 23 * 60 + 30, 7 * 60)) // 10:00
    }

    @Test
    fun `same start and end disables quiet hours`() {
        assertFalse(QuietHours.isNow(clockAt("18:00:00"), 0, 0))
    }

    @Test
    fun `daytime window works`() {
        assertTrue(QuietHours.isNow(clockAt("02:00:00"), 9 * 60, 18 * 60)) // 10:00
        assertFalse(QuietHours.isNow(clockAt("12:00:00"), 9 * 60, 18 * 60)) // 20:00
    }
}
