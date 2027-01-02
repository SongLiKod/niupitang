package com.niupitang.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.DeleteTaskUseCase
import com.niupitang.domain.usecase.DuplicateTaskUseCase
import com.niupitang.domain.usecase.GiveUpTodayUseCase
import com.niupitang.domain.usecase.SkipTodayUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import com.niupitang.domain.usecase.ToggleTaskEnabledUseCase
import com.niupitang.domain.usecase.ToggleTaskResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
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

data class TaskDetailUiState(
    val task: Task? = null,
    val logs: List<ReminderLog> = emptyList(),
    val now: Instant = Instant.now(),
    val loading: Boolean = true,
    val leaveRange: ClosedRange<LocalDate>? = null,
    val activeMute: MuteWindow? = null,
    val locationPreset: LocationPreset? = null,
)

sealed interface TaskDetailEffect {
    data object Deleted : TaskDetailEffect
    data class Duplicated(val newId: Long) : TaskDetailEffect
    data class Message(val text: String) : TaskDetailEffect
}

@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    logRepository: ReminderLogRepository,
    leaveRepository: LeaveRepository,
    muteWindowRepository: MuteWindowRepository,
    locationPresetRepository: LocationPresetRepository,
    private val completeTask: CompleteTaskUseCase,
    private val snoozeTask: SnoozeTaskUseCase,
    private val skipToday: SkipTodayUseCase,
    private val giveUpToday: GiveUpTodayUseCase,
    private val toggleEnabled: ToggleTaskEnabledUseCase,
    private val deleteTask: DeleteTaskUseCase,
    private val duplicateTask: DuplicateTaskUseCase,
) : ViewModel() {
    private val taskId: Long = savedStateHandle.get<Long>("taskId") ?: -1L
    private val ticker = flow { while (true) { emit(Instant.now()); delay(1000) } }

    val state: StateFlow<TaskDetailUiState> = combine(
        taskRepository.observeAll(),
        logRepository.observeForTask(taskId),
        leaveRepository.observeAll(),
        ticker,
        combine(muteWindowRepository.observeAll(), locationPresetRepository.observeAll()) { mutes, presets ->
            mutes to presets
        },
    ) { tasks, logs, leaves, now, mutesAndPresets ->
        val (mutes, presets) = mutesAndPresets
        val task = tasks.firstOrNull { it.id == taskId }
        val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
        val plans = leaves.filter { taskId in it.taskIds && !it.endDate.isBefore(today) }
        val chosen = plans.firstOrNull { it.contains(today) } ?: plans.minByOrNull { it.startDate }
        TaskDetailUiState(
            task = task,
            logs = logs,
            now = now,
            loading = false,
            leaveRange = chosen?.let { it.startDate..it.endDate },
            activeMute = mutes.filter { it.isActiveAt(now) }.maxByOrNull { it.endAt },
            locationPreset = task?.locationPresetId?.let { id -> presets.firstOrNull { it.id == id } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TaskDetailUiState())

    private val _effects = Channel<TaskDetailEffect>(Channel.BUFFERED)
    val effects: Flow<TaskDetailEffect> = _effects.receiveAsFlow()

    fun complete() = viewModelScope.launch {
        val title = state.value.task?.title ?: "任务"
        completeTask(taskId)
        _effects.send(
            TaskDetailEffect.Message(
                "已完成「$title」本次提醒；一次性任务可在「已完成」里重新开启，重复任务会进入下一次",
            ),
        )
    }

    fun snooze() = viewModelScope.launch {
        snoozeTask(taskId)
        _effects.send(TaskDetailEffect.Message("好，晚点再来。"))
    }

    fun skip() = viewModelScope.launch {
        skipToday(taskId)
        _effects.send(TaskDetailEffect.Message("今天放过你，明天继续。"))
    }

    fun giveUp() = viewModelScope.launch {
        giveUpToday(taskId)
        _effects.send(TaskDetailEffect.Message("记一次投降，不算完成。"))
    }

    fun toggle() = viewModelScope.launch {
        val title = state.value.task?.title ?: "任务"
        val message = when (toggleEnabled(taskId)) {
            ToggleTaskResult.PAUSED ->
                "已暂停「$title」；不会再提醒"
            ToggleTaskResult.RESUMED ->
                "已恢复「$title」；会按规则继续提醒"
            ToggleTaskResult.REOPENED ->
                "已重新开启「$title」，等待下一次提醒"
            ToggleTaskResult.REOPEN_FAILED ->
                "「$title」重新开启失败：截止日期已过或没有可用的下次时间，请先编辑任务"
            ToggleTaskResult.NOT_FOUND ->
                "任务不存在，可能已被删除"
        }
        _effects.send(TaskDetailEffect.Message(message))
    }

    fun setImportant(important: Boolean) = viewModelScope.launch {
        val task = taskRepository.get(taskId) ?: return@launch
        taskRepository.update(task.copy(important = important, updatedAt = Instant.now()))
        _effects.send(
            TaskDetailEffect.Message(if (important) "已设为重要任务，会常驻首页、每日概览和桌面组件" else "已取消重要任务"),
        )
    }

    fun delete() = viewModelScope.launch {
        deleteTask(taskId)
        _effects.send(TaskDetailEffect.Deleted)
    }

    fun duplicate() = viewModelScope.launch {
        val id = duplicateTask(taskId)
        if (id != null) _effects.send(TaskDetailEffect.Duplicated(id))
    }
}
