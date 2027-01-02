package com.niupitang.domain.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ImportantTaskTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val monday = LocalDate.of(2026, 6, 1)
    private val holidayData = HolidayData(
        entries = listOf(
            HolidayEntry("2026-06-01", "调休", HolidayType.HOLIDAY),
        ),
    )
    private val workdayOverride = HolidayData(
        entries = listOf(
            HolidayEntry("2026-06-06", "补班", HolidayType.WORKDAY),
        ),
    )

    private fun task(
        important: Boolean = true,
        enabled: Boolean = true,
        state: TaskState = TaskState.SCHEDULED,
        holidayPolicy: HolidayPolicy = HolidayPolicy.IGNORE,
        skipFromDate: LocalDate? = null,
        skipUntilDate: LocalDate? = null,
        muted: Boolean = false,
        nextFireAt: Instant? = null,
    ) = Task(
        id = 1L,
        title = "交房租",
        important = important,
        enabled = enabled,
        state = state,
        holidayPolicy = holidayPolicy,
        skipFromDate = skipFromDate,
        skipUntilDate = skipUntilDate,
        muted = muted,
        nextFireAt = nextFireAt,
    )

    @Test
    fun `important tasks are off by default`() {
        assertFalse(Task(title = "默认").important)
    }

    @Test
    fun `important task shows when active even if muted`() {
        assertTrue(task(muted = true).isImportantVisibleOn(monday, holidayData))
    }

    @Test
    fun `paused done or archived important tasks stay hidden`() {
        assertFalse(task(enabled = false).isImportantVisibleOn(monday, holidayData))
        assertFalse(task(state = TaskState.DONE).isImportantVisibleOn(monday, holidayData))
        assertFalse(task(state = TaskState.ARCHIVED).isImportantVisibleOn(monday, holidayData))
        assertFalse(task(important = false).isImportantVisibleOn(monday, holidayData))
    }

    @Test
    fun `leave ranges hide important task like normal reminders`() {
        val task = task(skipFromDate = monday, skipUntilDate = monday.plusDays(2))
        assertFalse(task.isImportantVisibleOn(monday, holidayData))
        val extraLeave = listOf(monday..monday.plusDays(1))
        assertFalse(task(important = true).isImportantVisibleOn(monday, holidayData, extraLeave))
    }

    @Test
    fun `holiday policy controls visibility on rest days`() {
        assertFalse(
            task(holidayPolicy = HolidayPolicy.SKIP).isImportantVisibleOn(monday, holidayData),
        )
        assertTrue(
            task(holidayPolicy = HolidayPolicy.SKIP).isImportantVisibleOn(monday, null),
        )
        assertTrue(
            task(holidayPolicy = HolidayPolicy.ONLY).isImportantVisibleOn(monday, holidayData),
        )
        assertFalse(
            task(holidayPolicy = HolidayPolicy.ONLY).isImportantVisibleOn(monday, null),
        )
        // 周六补班日不算休息日。
        val saturday = LocalDate.of(2026, 6, 6)
        assertTrue(
            task(holidayPolicy = HolidayPolicy.SKIP).isImportantVisibleOn(saturday, workdayOverride),
        )
    }

    @Test
    fun `due label shows today tomorrow or days later`() {
        val now = monday.atTime(8, 0).atZone(zone).toInstant()
        val todayTask = task(nextFireAt = monday.atTime(20, 0).atZone(zone).toInstant())
        val tomorrowTask = task(nextFireAt = monday.plusDays(1).atTime(9, 0).atZone(zone).toInstant())
        val laterTask = task(nextFireAt = monday.plusDays(3).atTime(9, 0).atZone(zone).toInstant())
        assertEquals("今天", todayTask.importantDueLabel(now, zone))
        assertEquals("明天", tomorrowTask.importantDueLabel(now, zone))
        assertEquals("3天后", laterTask.importantDueLabel(now, zone))
    }

    @Test
    fun `nearest important ignores ordinary tasks and picks earliest`() {
        val far = task(nextFireAt = Instant.parse("2026-06-10T00:00:00Z"))
        val near = task(nextFireAt = Instant.parse("2026-06-02T00:00:00Z"))
        val normal = task(important = false, nextFireAt = Instant.parse("2026-06-01T00:00:00Z"))
        assertEquals(near, listOf(far, normal, near).nearestImportant())
    }
}
