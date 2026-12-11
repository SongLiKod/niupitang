package com.niupitang.domain.usecase

import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.Task

/** 编辑器使用的默认星期掩码：周一至周五。 */
const val WEEKDAYS_WORKDAYS_MASK = 0b0011111
const val WEEKDAYS_EVERY_DAY_MASK = 0b1111111

fun Task.withRuleDefaults(): Task = when (ruleType) {
    RuleType.WEEKLY -> if (weekdaysMask == 0) copy(weekdaysMask = WEEKDAYS_WORKDAYS_MASK) else this
    RuleType.INTERVAL -> if (intervalUnit == IntervalUnit.DAY) this else this
    else -> this
}
