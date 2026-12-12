package com.niupitang.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import javax.inject.Inject

data class TaskDetailUiState(
    val task: Task? = null,
    val logs: List<ReminderLog> = emptyList(),
    val now: Instant = Instant.now(),
    val loading: Boolean = true,
)

sealed interface TaskDetailEffect {
    data object Deleted : TaskDetailEffect
    data class Duplicated(val newId: Long) : TaskDetailEffect
    data class Message(val text: String) : TaskDetailEffect
}

@HiltViewModel
class TaskDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    taskRepository: TaskRepository,
    logRepository: ReminderLogRepository,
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
        ticker,
    ) { tasks, logs, now ->
        TaskDetailUiState(
            task = tasks.firstOrNull { it.id == taskId },
            logs = logs,
            now = now,
            loading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TaskDetailUiState())

    private val _effects = Channel<TaskDetailEffect>(Channel.BUFFERED)
    val effects: Flow<TaskDetailEffect> = _effects.receiveAsFlow()

    fun complete() = viewModelScope.launch {
        completeTask(taskId)
        _effects.send(TaskDetailEffect.Message("算你狠，走了。"))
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
        when (toggleEnabled(taskId)) {
            ToggleTaskResult.REOPENED ->
                _effects.send(TaskDetailEffect.Message("已重新开启，等待下一次提醒"))
            ToggleTaskResult.REOPEN_FAILED ->
                _effects.send(TaskDetailEffect.Message("重新开启失败：截止日期已过或没有可用的下次时间，请先编辑任务"))
            else -> Unit
        }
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
