package com.niupitang.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.DeleteTaskUseCase
import com.niupitang.domain.usecase.ToggleTaskEnabledUseCase
import com.niupitang.domain.usecase.ToggleTaskResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class TaskFilter(val label: String) { ALL("全部"), ACTIVE("未完成"), DONE("已完成"), PAUSED("已暂停") }

data class TasksUiState(
    val filter: TaskFilter = TaskFilter.ALL,
    val active: List<Task> = emptyList(),
    val done: List<Task> = emptyList(),
    val paused: List<Task> = emptyList(),
    val now: Instant = Instant.now(),
    val globalSoundUri: String? = null,
    val leaveRanges: Map<Long, ClosedRange<LocalDate>> = emptyMap(),
    val activeMute: MuteWindow? = null,
    val locationPresets: Map<Long, LocationPreset> = emptyMap(),
) {
    fun visible(): List<Task> = when (filter) {
        TaskFilter.ALL -> active + done + paused
        TaskFilter.ACTIVE -> active
        TaskFilter.DONE -> done
        TaskFilter.PAUSED -> paused
    }
}

sealed interface TasksEffect {
    data class Failure(val text: String) : TasksEffect
}

@HiltViewModel
class TasksViewModel @Inject constructor(
    taskRepository: TaskRepository,
    settingsRepository: SettingsRepository,
    private val completeTask: CompleteTaskUseCase,
    private val toggleEnabled: ToggleTaskEnabledUseCase,
    private val deleteTask: DeleteTaskUseCase,
    leaveRepository: LeaveRepository,
    muteWindowRepository: MuteWindowRepository,
    locationPresetRepository: LocationPresetRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val ticker = flow { while (true) { emit(Instant.now()); delay(1000) } }

    val state: StateFlow<TasksUiState> = combine(
        taskRepository.observeAll(),
        leaveRepository.observeAll(),
        filter,
        ticker,
        combine(
            settingsRepository.settings,
            muteWindowRepository.observeAll(),
            locationPresetRepository.observeAll(),
        ) { settings, mutes, presets ->
            Triple(settings, mutes, presets)
        },
    ) { tasks, leaves, selected, now, settingsMutesPresets ->
        val settings = settingsMutesPresets.first
        val muteWindows = settingsMutesPresets.second
        val locationPresets = settingsMutesPresets.third
        val active = tasks.filter { it.enabled && it.state != TaskState.DONE && it.state != TaskState.ARCHIVED }
        val done = tasks.filter { it.state == TaskState.DONE || it.state == TaskState.ARCHIVED }
        val paused = tasks.filter {
            !it.enabled && it.state != TaskState.DONE && it.state != TaskState.ARCHIVED
        }
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
        val leaveRanges = leaves
            .filter { !it.endDate.isBefore(today) }
            .flatMap { plan -> plan.taskIds.map { it to plan } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, plans) ->
                val chosen = plans.firstOrNull { it.contains(today) } ?: plans.minByOrNull { it.startDate }!!
                chosen.startDate..chosen.endDate
            }
        TasksUiState(
            filter = selected,
            active = active,
            done = done,
            paused = paused,
            now = now,
            globalSoundUri = settings.soundUri,
            leaveRanges = leaveRanges,
            activeMute = muteWindows.filter { it.isActiveAt(now) }.maxByOrNull { it.endAt },
            locationPresets = locationPresets.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState())

    private val _effects = Channel<TasksEffect>(Channel.BUFFERED)
    val effects: Flow<TasksEffect> = _effects.receiveAsFlow()

    fun setFilter(value: TaskFilter) { filter.value = value }
    fun complete(task: Task) = viewModelScope.launch {
        completeTask(task.id)
    }
    fun toggle(task: Task) {
        viewModelScope.launch {
            when (toggleEnabled(task.id)) {
                ToggleTaskResult.REOPEN_FAILED ->
                    _effects.send(
                        TasksEffect.Failure(
                            "「${task.title}」重新开启失败：截止日期已过或没有可用的下次时间，请编辑任务",
                        ),
                    )
                ToggleTaskResult.NOT_FOUND ->
                    _effects.send(TasksEffect.Failure("任务不存在，可能已被删除"))
                ToggleTaskResult.PAUSED,
                ToggleTaskResult.RESUMED,
                ToggleTaskResult.REOPENED,
                -> Unit
            }
        }
    }
    fun delete(task: Task) = viewModelScope.launch {
        deleteTask(task.id)
    }
}
