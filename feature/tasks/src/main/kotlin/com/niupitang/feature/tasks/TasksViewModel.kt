package com.niupitang.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.DeleteTaskUseCase
import com.niupitang.domain.usecase.ToggleTaskEnabledUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

enum class TaskFilter(val label: String) { ALL("全部"), ACTIVE("未完成"), DONE("已完成"), PAUSED("已暂停") }

data class TasksUiState(
    val filter: TaskFilter = TaskFilter.ALL,
    val active: List<Task> = emptyList(),
    val done: List<Task> = emptyList(),
    val paused: List<Task> = emptyList(),
    val now: Instant = Instant.now(),
) {
    fun visible(): List<Task> = when (filter) {
        TaskFilter.ALL -> active + done + paused
        TaskFilter.ACTIVE -> active
        TaskFilter.DONE -> done
        TaskFilter.PAUSED -> paused
    }
}

@HiltViewModel
class TasksViewModel @Inject constructor(
    taskRepository: TaskRepository,
    private val completeTask: CompleteTaskUseCase,
    private val toggleEnabled: ToggleTaskEnabledUseCase,
    private val deleteTask: DeleteTaskUseCase,
) : ViewModel() {

    private val filter = MutableStateFlow(TaskFilter.ALL)
    private val ticker = flow { while (true) { emit(Instant.now()); delay(1000) } }

    val state: StateFlow<TasksUiState> = combine(
        taskRepository.observeAll(),
        filter,
        ticker,
    ) { tasks, selected, now ->
        val active = tasks.filter { it.enabled && it.state != TaskState.DONE && it.state != TaskState.ARCHIVED }
        val done = tasks.filter { it.state == TaskState.DONE || it.state == TaskState.ARCHIVED }
        val paused = tasks.filter {
            !it.enabled && it.state != TaskState.DONE && it.state != TaskState.ARCHIVED
        }
        TasksUiState(
            filter = selected,
            active = active,
            done = done,
            paused = paused,
            now = now,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState())

    fun setFilter(value: TaskFilter) { filter.value = value }
    fun complete(task: Task) { viewModelScope.launch { completeTask(task.id) } }
    fun toggle(task: Task) { viewModelScope.launch { toggleEnabled(task.id) } }
    fun delete(task: Task) { viewModelScope.launch { deleteTask(task.id) } }
}
