package com.niupitang.app

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CreateTaskUseCase
import com.niupitang.domain.usecase.ValidationResult
import com.niupitang.domain.usecase.WEEKDAYS_WORKDAYS_MASK
import com.niupitang.domain.model.AppSettings
import com.niupitang.service.alarmcore.ReminderService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

enum class OnboardingTemplate(val title: String, val subtitle: String) {
    CHECK_IN("上下班打卡", "工作日提醒，节假日自动跳过"),
    MEDICINE("按时吃药", "每天固定时间，必须亲手确认"),
    BILL("缴费 / 房租", "每月一次，提前留出处理时间"),
}

data class MainUiState(
    val ready: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val hasStrongTask: Boolean = false,
)

sealed interface MainEffect {
    data class Message(val text: String) : MainEffect
}

@HiltViewModel
class MainViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val taskRepository: TaskRepository,
    private val createTask: CreateTaskUseCase,
) : ViewModel() {

    val state: StateFlow<MainUiState> = combine(
        settingsRepository.settings,
        taskRepository.observeEnabled(),
    ) { settings, tasks ->
        MainUiState(
            ready = true,
            settings = settings,
            hasStrongTask = tasks.any { it.strengthLevel >= StrengthLevel.L3 },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState())

    private val _effects = Channel<MainEffect>(Channel.BUFFERED)
    val effects: Flow<MainEffect> = _effects.receiveAsFlow()

    fun finishOnboarding() = viewModelScope.launch {
        settingsRepository.update { it.copy(onboardingCompleted = true) }
    }

    fun createTemplate(template: OnboardingTemplate) = viewModelScope.launch {
        val settings = settingsRepository.current()
        val now = LocalTime.now()
        val task = when (template) {
            OnboardingTemplate.CHECK_IN -> Task(
                title = "上下班打卡",
                note = "到点打开考勤 App，打完卡再完成",
                strengthLevel = StrengthLevel.L2,
                triggerHour = if (now.hour < 9) 9 else 18,
                triggerMinute = 0,
                ruleType = RuleType.WEEKLY,
                weekdaysMask = WEEKDAYS_WORKDAYS_MASK,
                holidayPolicy = com.niupitang.domain.model.HolidayPolicy.SKIP,
                repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
                snoozeMinutes = settings.defaultSnoozeMinutes,
                startDate = LocalDate.now(),
                preAlertMinutes = 5,
            )
            OnboardingTemplate.MEDICINE -> Task(
                title = "吃药",
                note = "吃完点完成；不点我会一直催",
                strengthLevel = StrengthLevel.L3,
                triggerHour = 8,
                triggerMinute = 0,
                ruleType = RuleType.DAILY,
                repeatIntervalMinutes = 3,
                snoozeMinutes = 10,
                startDate = LocalDate.now(),
            )
            OnboardingTemplate.BILL -> Task(
                title = "缴费 / 房租",
                note = "每月 15 日，提前一天轻提醒",
                strengthLevel = StrengthLevel.L3,
                triggerHour = 10,
                triggerMinute = 0,
                ruleType = RuleType.INTERVAL,
                intervalN = 1,
                intervalUnit = com.niupitang.domain.model.IntervalUnit.MONTH,
                startDate = LocalDate.now().plusMonths(1).withDayOfMonth(15),
                preAlertMinutes = 24 * 60,
                repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
                snoozeMinutes = settings.defaultSnoozeMinutes,
            )
        }
        val result = createTask(task)
        _effects.send(
            MainEffect.Message(
                if (result is ValidationResult.Valid) "「${task.title}」已经黏上了" else "没创建成功：${(result as ValidationResult.Invalid).message}"
            )
        )
    }

    fun sendTestReminder() = viewModelScope.launch {
        val now = LocalTime.now()
        val trigger = now.plusMinutes(1)
        val task = Task(
            title = "测试提醒",
            note = "这是链路自检；完成或跳过它即可",
            strengthLevel = StrengthLevel.L2,
            triggerHour = trigger.hour,
            triggerMinute = trigger.minute,
            ruleType = RuleType.ONCE,
            startDate = LocalDate.now(),
            repeatIntervalMinutes = 1,
            snoozeMinutes = 1,
            state = TaskState.SCHEDULED,
        )
        val result = createTask(task)
        if (result is ValidationResult.Invalid) {
            _effects.send(MainEffect.Message(result.message))
            return@launch
        }
        val created = taskRepository.getAll().maxByOrNull { it.id }
        if (created != null) {
            ReminderService.start(context, created.id, 1)
            _effects.send(MainEffect.Message("测试提醒马上到；如果没弹，去权限自检页逐项检查"))
        }
    }

    fun markOnboardingSeen() = viewModelScope.launch {
        settingsRepository.update { it.copy(levelIntroShown = true) }
    }
}
