package com.niupitang.feature.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.REMINDER_LOG_RETENTION_DAYS
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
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
        logRepository.observeSince(
            Instant.now().minus(REMINDER_LOG_RETENTION_DAYS, ChronoUnit.DAYS),
        ),
        taskRepository.observeAll(),
    ) { logs, tasks ->
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val taskMap = tasks.associateBy { it.id }
        // 以本周一为最后一列，向前补齐 5 个自然周，保证热力格与星期对齐。
        val lastWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val heatStart = lastWeekMonday.minusWeeks(4)
        val heatDays = (0 until 35).map { heatStart.plusDays(it.toLong()) }
        val logsByDay = logs.groupBy { it.firedAt.atZone(zone).toLocalDate() }
        // 准点率按「一次提醒」而不是「一条日志」统计：同一 expectedAt 下的多次
        // 催办/忽略日志只取最早触发的那一次，否则催得越多准点率看起来越差。
        val occurrences = logs
            .filter { it.expectedAt != null }
            .groupBy { it.taskId to it.expectedAt }
            .values
            .mapNotNull { attempts -> attempts.minByOrNull { it.firedAt } }
        val reached = occurrences.size
        val onTime = occurrences.count { !it.delayed }
        val completes = logs.count { it.action == ReminderAction.COMPLETE }
        val ignores = logs.count { it.action == ReminderAction.IGNORED }
        val giveUps = logs.count { it.action == ReminderAction.GIVE_UP }
        val skips = logs.count { it.action == ReminderAction.SKIP }
        val resolved = completes + ignores + giveUps + skips
        val heat = heatDays.map { day ->
            val dayLogs = logsByDay[day].orEmpty()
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
