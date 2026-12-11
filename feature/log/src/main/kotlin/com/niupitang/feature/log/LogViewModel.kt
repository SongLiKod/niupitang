package com.niupitang.feature.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class DayHeat(val date: LocalDate, val fires: Int, val completes: Int)

data class TaskIgnore(val title: String, val count: Int)

data class LogUiState(
    val logs: List<ReminderLog> = emptyList(),
    val tasks: Map<Long, Task> = emptyMap(),
    val heat: List<DayHeat> = emptyList(),
    val completionRate: Float = 0f,
    val punctuality: Float = 0f,
    val ignoredDistribution: List<TaskIgnore> = emptyList(),
    val totalFires: Int = 0,
    val totalCompletes: Int = 0,
    val totalIgnores: Int = 0,
    val totalGiveUps: Int = 0,
)

@HiltViewModel
class LogViewModel @Inject constructor(
    logRepository: ReminderLogRepository,
    taskRepository: TaskRepository,
) : ViewModel() {
    val state: StateFlow<LogUiState> = combine(
        logRepository.observeAll(),
        taskRepository.observeAll(),
    ) { logs, tasks ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val taskMap = tasks.associateBy { it.id }
        val last35 = (34 downTo 0).map { today.minusDays(it.toLong()) }
        val reached = logs.count { it.expectedAt != null }
        val onTime = logs.count { it.expectedAt != null && !it.delayed }
        val completes = logs.count { it.action == ReminderAction.COMPLETE }
        val ignores = logs.count { it.action == ReminderAction.IGNORED }
        val giveUps = logs.count { it.action == ReminderAction.GIVE_UP }
        val skips = logs.count { it.action == ReminderAction.SKIP }
        val resolved = completes + ignores + giveUps + skips
        val heat = last35.map { day ->
            val dayLogs = logs.filter { it.firedAt.atZone(zone).toLocalDate() == day }
            DayHeat(
                date = day,
                fires = dayLogs.size,
                completes = dayLogs.count { it.action == ReminderAction.COMPLETE },
            )
        }
        val distribution = tasks.mapNotNull { task ->
            val count = logs.count { it.taskId == task.id && (it.action == ReminderAction.IGNORED || it.action == ReminderAction.GIVE_UP) }
            if (count > 0) TaskIgnore(task.title, count) else null
        }.sortedByDescending { it.count }.take(6)
        LogUiState(
            logs = logs,
            tasks = taskMap,
            heat = heat,
            completionRate = if (resolved == 0) 1f else completes.toFloat() / resolved,
            punctuality = if (reached == 0) 1f else onTime.toFloat() / reached,
            ignoredDistribution = distribution,
            totalFires = logs.size,
            totalCompletes = completes,
            totalIgnores = ignores,
            totalGiveUps = giveUps,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LogUiState())
}
