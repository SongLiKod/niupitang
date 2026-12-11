package com.niupitang.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class TodayUiState(
    val loading: Boolean = true,
    val nextTask: Task? = null,
    val pending: List<Task> = emptyList(),
    val recent: List<Task> = emptyList(),
    val now: Instant = Instant.now(),
    val todayCompleted: Int = 0,
    val empty: Boolean = true,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    taskRepository: TaskRepository,
    logRepository: ReminderLogRepository,
    private val completeTask: CompleteTaskUseCase,
    private val snoozeTask: SnoozeTaskUseCase,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(1000)
        }
    }

    val state: StateFlow<TodayUiState> = combine(
        taskRepository.observeAll(),
        logRepository.observeAll(),
        ticker,
    ) { tasks, logs, now ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val pending = tasks.filter { it.state == TaskState.AWAITING_ACK && it.enabled }
            .sortedBy { it.nextFireAt }
        val active = tasks.filter { it.enabled && it.state != TaskState.ARCHIVED }
        val next = active
            .filter { it.state == TaskState.SCHEDULED || it.state == TaskState.SNOOZED }
            .mapNotNull { task -> task.nextFireAt?.let { task to it } }
            .filter { it.second.isAfter(now) }
            .minByOrNull { it.second }
            ?.first
        val recent = active
            .sortedWith(compareBy<Task> { it.state == TaskState.AWAITING_ACK }.reversed().thenBy { it.nextFireAt })
            .take(5)
        TodayUiState(
            loading = false,
            nextTask = next,
            pending = pending,
            recent = recent,
            now = now,
            todayCompleted = logs.count {
                it.action == com.niupitang.domain.model.ReminderAction.COMPLETE &&
                    it.firedAt.atZone(zone).toLocalDate() == today
            },
            empty = active.isEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    fun complete(task: Task) {
        viewModelScope.launch { completeTask(task.id) }
    }

    fun snooze(task: Task) {
        viewModelScope.launch { snoozeTask(task.id, task.snoozeMinutes) }
    }

    fun nagInterval(task: Task): Long = StrengthPolicy.interval(task, 2).toMillis()
}
