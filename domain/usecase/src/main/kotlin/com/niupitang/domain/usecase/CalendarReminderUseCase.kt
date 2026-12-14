package com.niupitang.domain.usecase

import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskState
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** 把日历事件转换成一个「会前 10 分钟」的一次性提醒，仍然走 CreateTaskUseCase。 */
class CalendarReminderUseCase @Inject constructor(
    private val createTask: CreateTaskUseCase,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(event: CalendarEvent): ValidationResult {
        val now = Instant.now(clock)
        val remindAt = event.begin.minusSeconds(PRE_ALERT_SECONDS)
        if (!remindAt.isAfter(now.plusSeconds(30))) {
            return ValidationResult.Invalid("会议已经开始了，来不及创建会前提醒")
        }
        val settings = settingsRepository.current()
        val strength = if (settings.defaultStrength == StrengthLevel.L4) {
            // 日历建议不适合默认生成一条糊住档；避免用户被强提醒锁住。
            StrengthLevel.L2
        } else {
            settings.defaultStrength
        }
        val zone = ZoneId.systemDefault()
        val local = remindAt.atZone(zone)
        val date = local.toLocalDate()
        val task = Task(
            title = "开会：${event.title}",
            note = "日历联动 · 会前 10 分钟提醒",
            strengthLevel = strength,
            autoEscalate = settings.autoEscalateDefault,
            repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
            snoozeMinutes = settings.defaultSnoozeMinutes,
            ruleType = RuleType.ONCE,
            triggerHour = local.hour,
            triggerMinute = local.minute,
            startDate = date,
            maxOccurrences = 1,
            preAlertMinutes = 0,
            state = TaskState.SCHEDULED,
            enabled = true,
        )
        return createTask(task)
    }

    private companion object {
        const val PRE_ALERT_SECONDS = 10 * 60L
    }
}
