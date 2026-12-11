package com.niupitang.domain.engine

import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StrengthPolicyTest {

    private fun task(level: StrengthLevel, auto: Boolean = true, repeat: Int = 5) = Task(
        title = "t",
        strengthLevel = level,
        autoEscalate = auto,
        repeatIntervalMinutes = repeat,
    )

    @Test
    fun `base matrix matches PRD`() {
        assertEquals(SoundMode.NONE, StrengthPolicy.base(StrengthLevel.L1).sound)
        assertEquals(SoundMode.VIBRATE, StrengthPolicy.base(StrengthLevel.L2).sound)
        assertEquals(SoundMode.ALARM_GRADUAL, StrengthPolicy.base(StrengthLevel.L3).sound)
        assertEquals(SoundMode.ALARM_FULL, StrengthPolicy.base(StrengthLevel.L4).sound)
        assertEquals(AckMode.HOLD_THEN_CONFIRM, StrengthPolicy.base(StrengthLevel.L4).ackMode)
        assertTrue(StrengthPolicy.base(StrengthLevel.L4).bypassDnd)
    }

    @Test
    fun `L1 never auto escalates`() {
        val plan = StrengthPolicy.presentation(task(StrengthLevel.L1), 12)
        assertEquals(StrengthPolicy.base(StrengthLevel.L1), plan)
    }

    @Test
    fun `auto escalation reaches full screen at third attempt`() {
        val third = StrengthPolicy.presentation(task(StrengthLevel.L2), 3)
        assertTrue(third.fullScreen)
        assertEquals(SoundMode.VIBRATE, third.sound)
        val fifth = StrengthPolicy.presentation(task(StrengthLevel.L2), 5)
        assertEquals(SoundMode.ALARM_GRADUAL, fifth.sound)
        assertTrue(fifth.alertTint)
    }

    @Test
    fun `fixed strength ignores attempts`() {
        val fixed = StrengthPolicy.presentation(task(StrengthLevel.L2, auto = false), 9)
        assertEquals(StrengthPolicy.base(StrengthLevel.L2), fixed)
    }

    @Test
    fun `intervals tighten with a floor of one minute`() {
        assertEquals(5L, StrengthPolicy.interval(task(StrengthLevel.L2, repeat = 5), 1).toMinutes())
        assertEquals(3L, StrengthPolicy.interval(task(StrengthLevel.L2, repeat = 5), 2).toMinutes())
        assertEquals(1L, StrengthPolicy.interval(task(StrengthLevel.L2, repeat = 5), 3).toMinutes())
        assertEquals(1L, StrengthPolicy.interval(task(StrengthLevel.L2, repeat = 1), 3).toMinutes())
    }

    @Test
    fun `daily limits match levels`() {
        assertEquals(3, StrengthPolicy.dailyLimit(StrengthLevel.L1))
        assertEquals(20, StrengthPolicy.dailyLimit(StrengthLevel.L2))
        assertEquals(30, StrengthPolicy.dailyLimit(StrengthLevel.L3))
        assertEquals(60, StrengthPolicy.dailyLimit(StrengthLevel.L4))
    }
}
