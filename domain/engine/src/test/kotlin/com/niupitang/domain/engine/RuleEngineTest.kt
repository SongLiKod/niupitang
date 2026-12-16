package com.niupitang.domain.engine

import com.niupitang.domain.model.HolidayData
import com.niupitang.domain.model.HolidayEntry
import com.niupitang.domain.model.HolidayPolicy
import com.niupitang.domain.model.HolidayType
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RuleEngineTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val calendar = WeekendOnlyHolidayCalendar

    private fun task(
        hour: Int = 9,
        minute: Int = 0,
        rule: RuleType = RuleType.DAILY,
        start: LocalDate? = LocalDate.of(2026, 1, 1),
        weekdays: Int = 0,
        intervalN: Int = 1,
        unit: IntervalUnit = IntervalUnit.DAY,
        holidayPolicy: HolidayPolicy = HolidayPolicy.IGNORE,
        max: Int? = null,
        done: Int = 0,
    ) = Task(
        title = "t",
        triggerHour = hour,
        triggerMinute = minute,
        ruleType = rule,
        startDate = start,
        weekdaysMask = weekdays,
        intervalN = intervalN,
        intervalUnit = unit,
        holidayPolicy = holidayPolicy,
        maxOccurrences = max,
        doneOccurrences = done,
        strengthLevel = StrengthLevel.L2,
    )

    private fun at(date: String, time: String = "00:00"): Instant =
        LocalDate.parse(date).atTime(java.time.LocalTime.parse(time)).atZone(zone).toInstant()

    private fun local(instant: Instant): String =
        instant.atZone(zone).toLocalDate().toString() + " " +
            instant.atZone(zone).toLocalTime().toString().padStart(5, '0')

    @Test
    fun `daily returns today when time is still ahead`() {
        val next = RuleEngine.next(task(), at("2026-03-02", "08:30"), zone, calendar)
        assertEquals("2026-03-02 09:00", local(next!!))
    }

    @Test
    fun `daily rolls to tomorrow when time has passed`() {
        val next = RuleEngine.next(task(), at("2026-03-02", "09:00"), zone, calendar)
        assertEquals("2026-03-03 09:00", local(next!!))
    }

    @Test
    fun `weekly uses monday based bitmask`() {
        // 2026-03-06 is Friday; workdays are Mon-Fri.
        val next = RuleEngine.next(
            task(rule = RuleType.WEEKLY, weekdays = 0b0011111),
            at("2026-03-06", "10:00"),
            zone,
            calendar,
        )
        assertEquals("2026-03-09 09:00", local(next!!))
    }

    @Test
    fun `weekly skips weekend`() {
        val next = RuleEngine.next(
            task(rule = RuleType.WEEKLY, weekdays = 0b0011111),
            at("2026-03-07", "10:00"),
            zone,
            calendar,
        )
        assertEquals("2026-03-09 09:00", local(next!!))
    }

    @Test
    fun `interval days honours anchor`() {
        val next = RuleEngine.next(
            task(rule = RuleType.INTERVAL, intervalN = 3, unit = IntervalUnit.DAY),
            at("2026-01-02", "12:00"),
            zone,
            calendar,
        )
        assertEquals("2026-01-04 09:00", local(next!!))
    }

    @Test
    fun `interval months clamps to month end`() {
        val next = RuleEngine.next(
            task(
                rule = RuleType.INTERVAL,
                intervalN = 1,
                unit = IntervalUnit.MONTH,
                start = LocalDate.of(2026, 1, 31),
            ),
            at("2026-02-01", "00:00"),
            zone,
            calendar,
        )
        assertEquals("2026-02-28 09:00", local(next!!))
    }

    @Test
    fun `interval months does not match neighbouring clamped month`() {
        // 8/31 起每 2 个月：下一次应是 10/31，而不是 9/30。
        val next = RuleEngine.next(
            task(
                rule = RuleType.INTERVAL,
                intervalN = 2,
                unit = IntervalUnit.MONTH,
                start = LocalDate.of(2026, 8, 31),
            ),
            at("2026-09-01", "00:00"),
            zone,
            calendar,
        )
        assertEquals("2026-10-31 09:00", local(next!!))
    }

    @Test
    fun `interval months looks beyond 400 days`() {
        // 每 24 个月一次：2026-01-15 之后的下一次在 2028-01-15，超过固定 400 天窗口。
        val next = RuleEngine.next(
            task(
                rule = RuleType.INTERVAL,
                intervalN = 24,
                unit = IntervalUnit.MONTH,
                start = LocalDate.of(2026, 1, 15),
            ),
            at("2026-02-01", "00:00"),
            zone,
            calendar,
        )
        assertEquals("2028-01-15 09:00", local(next!!))
    }

    @Test
    fun `once returns null after its date`() {
        val once = task(rule = RuleType.ONCE, start = LocalDate.of(2026, 3, 2))
        assertEquals("2026-03-02 09:00", local(RuleEngine.next(once, at("2026-03-02", "08:00"), zone, calendar)!!))
        assertNull(RuleEngine.next(once, at("2026-03-02", "09:00"), zone, calendar))
        assertNull(RuleEngine.next(once.copy(doneOccurrences = 1), at("2026-03-02", "08:00"), zone, calendar))
    }

    @Test
    fun `max occurrences stops scheduling`() {
        assertNull(RuleEngine.next(task(max = 3, done = 3), at("2026-03-02", "08:00"), zone, calendar))
        assertTrue(RuleEngine.next(task(max = 3, done = 2), at("2026-03-02", "08:00"), zone, calendar) != null)
    }

    @Test
    fun `end date stops scheduling`() {
        val t = task().copy(endDate = LocalDate.of(2026, 3, 2))
        assertNull(RuleEngine.next(t, at("2026-03-02", "10:00"), zone, calendar))
    }

    @Test
    fun `holiday skip uses table and workday override`() {
        val data = HolidayData(
            entries = listOf(
                HolidayEntry("2026-10-01", "国庆", HolidayType.HOLIDAY),
                HolidayEntry("2026-10-04", "调休上班", HolidayType.WORKDAY),
            )
        )
        val table = TableHolidayCalendar(data)
        val next = RuleEngine.next(
            task(start = LocalDate.of(2026, 9, 1), holidayPolicy = HolidayPolicy.SKIP),
            at("2026-09-30", "12:00"),
            zone,
            table,
        )
        assertEquals("2026-10-02 09:00", local(next!!))
        assertTrue(RuleEngine.matchesHoliday(task(holidayPolicy = HolidayPolicy.SKIP), LocalDate.parse("2026-10-04"), table))
    }

    @Test
    fun `holiday only finds next rest day`() {
        val data = HolidayData(
            entries = listOf(HolidayEntry("2026-10-01", "国庆", HolidayType.HOLIDAY))
        )
        val next = RuleEngine.next(
            task(start = LocalDate.of(2026, 9, 1), holidayPolicy = HolidayPolicy.ONLY),
            at("2026-09-30", "12:00"),
            zone,
            TableHolidayCalendar(data),
        )
        assertEquals("2026-10-01 09:00", local(next!!))
    }

    @Test
    fun `leave range skips matching days and resumes after end date`() {
        val leaveTask = task().copy(
            skipFromDate = LocalDate.of(2026, 3, 2),
            skipUntilDate = LocalDate.of(2026, 3, 4),
        )
        val next = RuleEngine.next(leaveTask, at("2026-03-02", "08:30"), zone, calendar)
        assertEquals("2026-03-05 09:00", local(next!!))
    }

    @Test
    fun `future leave keeps earlier trigger today`() {
        val leaveTask = task().copy(
            skipFromDate = LocalDate.of(2026, 3, 3),
            skipUntilDate = LocalDate.of(2026, 3, 4),
        )
        val next = RuleEngine.next(leaveTask, at("2026-03-02", "08:30"), zone, calendar)
        assertEquals("2026-03-02 09:00", local(next!!))
    }

    @Test
    fun `leave outside next occurrence does not affect schedule`() {
        val leaveTask = task().copy(
            skipFromDate = LocalDate.of(2026, 4, 1),
            skipUntilDate = LocalDate.of(2026, 4, 3),
        )
        val next = RuleEngine.next(leaveTask, at("2026-03-02", "08:30"), zone, calendar)
        assertEquals("2026-03-02 09:00", local(next!!))
    }

    @Test
    fun `long leave beyond normal lookahead still finds next trigger`() {
        val leaveTask = task().copy(
            skipFromDate = LocalDate.of(2026, 3, 2),
            skipUntilDate = LocalDate.of(2027, 4, 1),
        )
        val next = RuleEngine.next(leaveTask, at("2026-03-02", "08:30"), zone, calendar)
        assertEquals("2027-04-02 09:00", local(next!!))
    }

    @Test
    fun `leaveRanges from leave module skip associated task dates`() {
        val leaveRange = LocalDate.of(2026, 3, 2)..LocalDate.of(2026, 3, 4)
        val next = RuleEngine.next(
            task(),
            at("2026-03-02", "08:30"),
            zone,
            calendar,
            leaveRanges = listOf(leaveRange),
        )
        assertEquals("2026-03-05 09:00", local(next!!))
    }
}
