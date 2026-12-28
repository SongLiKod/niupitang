package com.niupitang.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.LeaveStatus
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.CancelAllLeavesUseCase
import com.niupitang.domain.usecase.DeleteLeavePlanUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class LeaveListItem(
    val plan: LeavePlan,
    val taskTitles: List<String>,
    val status: LeaveStatus,
)

data class LeaveManagementUiState(
    val items: List<LeaveListItem> = emptyList(),
    val today: LocalDate = LocalDate.now(),
    val loading: Boolean = true,
)

sealed interface LeaveManagementEffect {
    data class Message(val text: String) : LeaveManagementEffect
}

@HiltViewModel
class LeaveManagementViewModel @Inject constructor(
    leaveRepository: LeaveRepository,
    taskRepository: TaskRepository,
    private val deleteLeave: DeleteLeavePlanUseCase,
    private val cancelAllLeaves: CancelAllLeavesUseCase,
    private val clock: Clock,
) : ViewModel() {
    private val deleting = MutableStateFlow(false)

    val state: StateFlow<LeaveManagementUiState> = combine(
        leaveRepository.observeAll(),
        taskRepository.observeAll(),
        deleting,
    ) { plans, tasks, _ ->
        val today = Instant.now(clock).atZone(ZoneId.systemDefault()).toLocalDate()
        val byId = tasks.associateBy { it.id }
        val items = plans
            .map { plan ->
                LeaveListItem(
                    plan = plan,
                    taskTitles = plan.taskIds.mapNotNull { byId[it]?.title }.sorted(),
                    status = plan.statusOn(today),
                )
            }
            .sortedWith(
                compareBy<LeaveListItem> {
                    when (it.status) {
                        LeaveStatus.ACTIVE -> 0
                        LeaveStatus.UPCOMING -> 1
                        LeaveStatus.ENDED -> 2
                    }
                }.thenByDescending { it.plan.startDate },
            )
        LeaveManagementUiState(items = items, today = today, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LeaveManagementUiState())

    private val _effects = Channel<LeaveManagementEffect>(Channel.BUFFERED)
    val effects: Flow<LeaveManagementEffect> = _effects.receiveAsFlow()

    fun delete(plan: LeavePlan) = viewModelScope.launch {
        deleteLeave(plan.id)
        _effects.send(LeaveManagementEffect.Message("已删除暂停计划，关联闹钟恢复按规则提醒"))
    }

    fun cancelAll() = viewModelScope.launch {
        cancelAllLeaves()
        _effects.send(LeaveManagementEffect.Message("已取消全部暂停计划，所有闹钟恢复按规则提醒"))
    }
}
