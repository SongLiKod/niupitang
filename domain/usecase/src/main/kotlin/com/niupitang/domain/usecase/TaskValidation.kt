package com.niupitang.domain.usecase

import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.TaskFullscreenStyleMode
import com.niupitang.domain.model.Task
import java.time.LocalDate

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

object TaskValidator {
    fun validate(task: Task, l4Count: Int): ValidationResult {
        if (task.title.isBlank()) return ValidationResult.Invalid("先写清楚要做什么")
        if (task.triggerHour !in 0..23 || task.triggerMinute !in 0..59) {
            return ValidationResult.Invalid("时间不对，重新选一下")
        }
        if (task.ruleType == RuleType.WEEKLY && task.weekdaysMask == 0) {
            return ValidationResult.Invalid("每周重复至少要选一天")
        }
        if (task.fullscreenStyleMode == TaskFullscreenStyleMode.SPECIFIC &&
            task.fullscreenStyleId.isNullOrBlank()
        ) {
            return ValidationResult.Invalid("先选择这条任务要指定的全屏提醒样式，或改回跟随全局")
        }
        if (task.ruleType == RuleType.INTERVAL && task.intervalN !in 1..30) {
            return ValidationResult.Invalid("间隔需在 1–30 之间")
        }
        if (task.ruleType == RuleType.ONCE && task.startDate == null) {
            return ValidationResult.Invalid("单次任务需要选择日期")
        }
        if (task.maxOccurrences != null && task.maxOccurrences !in 1..999) {
            return ValidationResult.Invalid("总次数需在 1–999 之间")
        }
        val endDate = task.endDate
        if (task.startDate != null && endDate != null && endDate < task.startDate) {
            return ValidationResult.Invalid("结束日期不能早于开始日期")
        }
        if (task.strengthLevel == StrengthLevel.L4) {
            if (task.maxOccurrences == null && endDate == null) {
                return ValidationResult.Invalid("糊住档必须设置结束条件：总次数或截止日期")
            }
            if (l4Count >= 2) {
                return ValidationResult.Invalid("同时最多 2 条糊住档，先把其他任务降级")
            }
        }
        if (endDate != null && endDate < LocalDate.now()) {
            return ValidationResult.Invalid("结束日期已经过去了")
        }
        return ValidationResult.Valid
    }
}
