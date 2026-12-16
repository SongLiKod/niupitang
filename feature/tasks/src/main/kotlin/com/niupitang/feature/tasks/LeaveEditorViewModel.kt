package com.niupitang.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.DeleteLeavePlanUseCase
import com.niupitang.domain.usecase.SaveLeavePlanUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class LeaveEditorUiState(
    val loading: Boolean = true,
    val planId: Long = 0L,
    val isNew: Boolean = true,
    val startDate: LocalDate = LocalDate.now(),
    val endDate: LocalDate = LocalDate.now(),
    val selectedTaskIds: Set<Long> = emptySet(),
    val tasks: List<Task> = emptyList(),
    val saving: Boolean = false,
    val error: String? = null,
)

sealed interface LeaveEditorEffect {
    data object Saved : LeaveEditorEffect
    data object Deleted : LeaveEditorEffect
    data class Message(val text: String) : LeaveEditorEffect
}

@HiltViewModel
class LeaveEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val leaveRepository: LeaveRepository,
    private val taskRepository: TaskRepository,
    private val saveLeavePlan: SaveLeavePlanUseCase,
    private val deleteLeavePlan: DeleteLeavePlanUseCase,
) : ViewModel() {
    private val planId: Long = savedStateHandle.get<Long>("leaveId") ?: 0L
    private val _state = MutableStateFlow(LeaveEditorUiState(planId = planId, isNew = planId <= 0L))
    val state: StateFlow<LeaveEditorUiState> = _state.asStateFlow()

    private val _effects = Channel<LeaveEditorEffect>(Channel.BUFFERED)
    val effects: Flow<LeaveEditorEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            val plan = if (planId > 0L) leaveRepository.get(planId) else null
            val tasks = taskRepository.getAll()
                .filter {
                    (it.enabled && it.state != TaskState.DONE && it.state != TaskState.ARCHIVED) ||
                        (plan?.taskIds?.contains(it.id) == true)
                }
                .sortedWith(compareBy<Task> { it.triggerHour * 60 + it.triggerMinute }.thenBy { it.title })
            val today = LocalDate.now()
            val start = plan?.startDate ?: today
            val end = plan?.endDate ?: today
            _state.value = LeaveEditorUiState(
                loading = false,
                planId = planId,
                isNew = plan == null,
                startDate = start,
                endDate = end,
                selectedTaskIds = plan?.taskIds.orEmpty().filterTo(mutableSetOf()) { id -> tasks.any { it.id == id } },
                tasks = tasks,
            )
        }
    }

    fun setStartDate(date: LocalDate) = update {
        it.copy(startDate = date, endDate = if (it.endDate < date) date else it.endDate, error = null)
    }

    fun setEndDate(date: LocalDate) = update {
        it.copy(startDate = if (date < it.startDate) date else it.startDate, endDate = date, error = null)
    }

    fun setDuration(days: Int) = update {
        it.copy(endDate = it.startDate.plusDays((days - 1).coerceAtLeast(0).toLong()), error = null)
    }

    fun toggleTask(taskId: Long) = update {
        val next = if (taskId in it.selectedTaskIds) it.selectedTaskIds - taskId else it.selectedTaskIds + taskId
        it.copy(selectedTaskIds = next, error = null)
    }

    fun selectAll() = update { it.copy(selectedTaskIds = it.tasks.map { task -> task.id }.toSet(), error = null) }

    fun clearAll() = update { it.copy(selectedTaskIds = emptySet(), error = null) }

    fun consumeError() = update { it.copy(error = null) }

    fun save() {
        val current = _state.value
        if (current.saving) return
        if (current.selectedTaskIds.isEmpty()) {
            update { it.copy(error = "请至少选择一个要跳过的闹钟") }
            return
        }
        viewModelScope.launch {
            update { it.copy(saving = true) }
            val old = if (current.planId > 0L) leaveRepository.get(current.planId) else null
            val plan = LeavePlan(
                id = current.planId,
                startDate = current.startDate,
                endDate = current.endDate,
                taskIds = current.selectedTaskIds,
                createdAt = old?.createdAt ?: java.time.Instant.now(),
            )
            saveLeavePlan(plan)
            update { it.copy(saving = false) }
            _effects.send(LeaveEditorEffect.Saved)
        }
    }

    fun delete() {
        val id = _state.value.planId
        if (id <= 0L) return
        viewModelScope.launch {
            deleteLeavePlan(id)
            _effects.send(LeaveEditorEffect.Deleted)
        }
    }

    private fun update(transform: (LeaveEditorUiState) -> LeaveEditorUiState) {
        _state.value = transform(_state.value)
    }
}
