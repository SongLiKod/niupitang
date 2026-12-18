package com.niupitang.feature.alarm

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.engine.Presentation
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.resolveSelectedReminderStyle
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.GiveUpTodayUseCase
import com.niupitang.domain.usecase.SkipTodayUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import com.niupitang.service.launcher.AppLauncher
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

data class AlarmUiState(
    val task: Task? = null,
    val settings: AppSettings = AppSettings(),
    val now: Instant = Instant.now(),
    val attempt: Int = 1,
    val presentation: Presentation? = null,
    val reminderStyle: ReminderStyle? = null,
)

sealed interface AlarmEffect {
    data object Finish : AlarmEffect
    data class Message(val text: String) : AlarmEffect
}

@HiltViewModel
class AlarmViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    settingsRepository: SettingsRepository,
    private val logRepository: ReminderLogRepository,
    private val completeTask: CompleteTaskUseCase,
    private val snoozeTask: SnoozeTaskUseCase,
    private val skipToday: SkipTodayUseCase,
    private val giveUpToday: GiveUpTodayUseCase,
    private val appLauncher: AppLauncher,
    private val reminderStyleRepository: ReminderStyleRepository,
) : ViewModel() {

    private val taskId: Long = savedStateHandle.get<Long>("taskId") ?: -1L
    private val attempt: Int = (savedStateHandle.get<Int>("attempt") ?: 1).coerceAtLeast(1)

    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(1000)
        }
    }

    private val taskFlow = taskRepository.observeAll().map { list -> list.firstOrNull { it.id == taskId } }
    private val selectedStyleFlow = combine(
        reminderStyleRepository.observeAll(),
        settingsRepository.settings,
    ) { styles, settings -> resolveSelectedReminderStyle(styles, settings) }

    val state: StateFlow<AlarmUiState> = combine(
        taskFlow,
        settingsRepository.settings,
        ticker,
        selectedStyleFlow,
    ) { task, settings, now, reminderStyle ->
        AlarmUiState(
            task = task,
            settings = settings,
            now = now,
            attempt = attempt,
            presentation = task?.let { StrengthPolicy.presentation(it, attempt) },
            reminderStyle = reminderStyle,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AlarmUiState(attempt = attempt))

    private val _effects = Channel<AlarmEffect>(Channel.BUFFERED)
    val effects: Flow<AlarmEffect> = _effects.receiveAsFlow()

    fun complete() {
        viewModelScope.launch {
            completeTask(taskId, ReminderChannel.FULLSCREEN)
            _effects.send(AlarmEffect.Message("算你狠，走了。"))
            _effects.send(AlarmEffect.Finish)
        }
    }

    fun snooze() {
        viewModelScope.launch {
            snoozeTask(taskId)
            _effects.send(AlarmEffect.Finish)
        }
    }

    fun skipToday() {
        viewModelScope.launch {
            skipToday(taskId)
            _effects.send(AlarmEffect.Finish)
        }
    }

    fun giveUp() {
        viewModelScope.launch {
            giveUpToday(taskId)
            _effects.send(AlarmEffect.Finish)
        }
    }

    fun launchApp() {
        val task = state.value.task ?: return
        viewModelScope.launch {
            val result = appLauncher.launch(task)
            runCatching { logRepository.updateLatestLaunchResult(task.id, result) }
            if (result == com.niupitang.domain.model.LaunchResult.FALLBACK) {
                _effects.send(AlarmEffect.Message("没找到对应页面，只能帮你到主界面了"))
            }
        }
    }
}
