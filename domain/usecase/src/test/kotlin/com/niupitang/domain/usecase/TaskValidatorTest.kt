package com.niupitang.domain.usecase

import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate

class TaskValidatorTest {

    private val today = LocalDate.now()

    private fun base(level: StrengthLevel = StrengthLevel.L2) = Task(
        title = "交周报",
        strengthLevel = level,
        ruleType = RuleType.DAILY,
        startDate = today,
        endDate = today.plusYears(10),
        maxOccurrences = 30,
    )

    @Test
    fun `blank title is rejected with brand copy`() {
        val result = TaskValidator.validate(base().copy(title = "  "), 0)
        assertEquals("先写清楚要做什么", (result as ValidationResult.Invalid).message)
    }

    @Test
    fun `weekly needs at least one weekday`() {
        val result = TaskValidator.validate(base().copy(ruleType = RuleType.WEEKLY, weekdaysMask = 0), 0)
        assertTrue((result as ValidationResult.Invalid).message.contains("至少"))
    }

    @Test
    fun `interval range is enforced`() {
        val t = base().copy(ruleType = RuleType.INTERVAL, intervalN = 99, intervalUnit = IntervalUnit.DAY)
        assertTrue(TaskValidator.validate(t, 0) is ValidationResult.Invalid)
    }

    @Test
    fun `once needs a date`() {
        val t = base().copy(ruleType = RuleType.ONCE, startDate = null, endDate = null)
        assertTrue(TaskValidator.validate(t, 0) is ValidationResult.Invalid)
    }

    @Test
    fun `end date cannot be before start date`() {
        val t = base().copy(startDate = today, endDate = today.minusDays(1))
        assertEquals("结束日期不能早于开始日期", (TaskValidator.validate(t, 0) as ValidationResult.Invalid).message)
    }

    @Test
    fun `L4 requires an end condition`() {
        val t = base(StrengthLevel.L4).copy(maxOccurrences = null, endDate = null)
        assertEquals(
            "糊住档必须设置结束条件：总次数或截止日期",
            (TaskValidator.validate(t, 0) as ValidationResult.Invalid).message,
        )
    }

    @Test
    fun `at most two L4 tasks may be active`() {
        val t = base(StrengthLevel.L4)
        assertTrue(TaskValidator.validate(t, 1) is ValidationResult.Valid)
        assertEquals(
            "同时最多 2 条糊住档，先把其他任务降级",
            (TaskValidator.validate(t, 2) as ValidationResult.Invalid).message,
        )
    }

    @Test
    fun `normal task with end condition passes`() {
        assertTrue(TaskValidator.validate(base(), 0) is ValidationResult.Valid)
    }
}
