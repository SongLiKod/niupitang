package com.niupitang.domain.engine

import com.niupitang.domain.model.StrengthLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Test

class LevelAdvisorTest {

    @Test
    fun `recommendation takes the higher of two answers`() {
        assertEquals(
            StrengthLevel.L3,
            LevelAdvisor.recommend(LevelAdvisor.Consequence.FIXABLE, LevelAdvisor.Window.EXACT).level,
        )
        assertEquals(
            StrengthLevel.L4,
            LevelAdvisor.recommend(LevelAdvisor.Consequence.IRREVERSIBLE, LevelAdvisor.Window.ANYTIME).level,
        )
        assertEquals(
            StrengthLevel.L2,
            LevelAdvisor.recommend(LevelAdvisor.Consequence.NONE, LevelAdvisor.Window.TODAY).level,
        )
    }

    @Test
    fun `every recommendation carries a reason`() {
        LevelAdvisor.Consequence.entries.forEach { consequence ->
            LevelAdvisor.Window.entries.forEach { window ->
                val advice = LevelAdvisor.recommend(consequence, window)
                assertTrueReason(advice.reason.isNotBlank())
            }
        }
    }

    @Test
    fun `skipped questionnaire defaults to sticky level`() {
        assertSame(StrengthLevel.L2, LevelAdvisor.defaultWhenSkipped())
    }

    private fun assertTrueReason(condition: Boolean) = org.junit.jupiter.api.Assertions.assertTrue(condition)
}
