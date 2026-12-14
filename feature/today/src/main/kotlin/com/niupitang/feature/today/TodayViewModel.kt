package com.niupitang.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.HolidayData
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class TodayUiState(
    val loading: Boolean = true,
    val nextTask: Task? = null,
    val pending: List<Task> = emptyList(),
    val recent: List<Task> = emptyList(),
    val now: Instant = Instant.now(),
    val todayCompleted: Int = 0,
    val empty: Boolean = true,
    val punctualityWarning: PunctualityWarning? = null,
    val holidayStatus: HolidayStatus? = null,
    val globalSoundUri: String? = null,
)

/** 近 7 天准点率低于 95% 时的主动提示数据。 */
data class PunctualityWarning(
    val rate: Float,
    val lateCount: Int,
    val totalCount: Int,
)

/** 内置节假日数据覆盖不足或过久未更新时的提示数据。 */
data class HolidayStatus(
    val lastCoveredYear: Int?,
    val missingYears: List<Int>,
    val ageDays: Long?,
)

@HiltViewModel
class TodayViewModel @Inject constructor(
    taskRepository: TaskRepository,
    logRepository: ReminderLogRepository,
    holidayRepository: HolidayRepository,
    settingsRepository: SettingsRepository,
    private val completeTask: CompleteTaskUseCase,
    private val snoozeTask: SnoozeTaskUseCase,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(Instant.now())
            delay(1000)
        }
    }

    private val holidayData: Flow<HolidayData?> = flow {
        emit(runCatching { holidayRepository.calendar() }.getOrNull())
    }

    val state: StateFlow<TodayUiState> = combine(
        taskRepository.observeAll(),
        logRepository.observeSince(Instant.now().minus(7, ChronoUnit.DAYS)),
        ticker,
        holidayData,
        settingsRepository.settings,
    ) { tasks, logs, now, holidays, settings ->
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
        // 准点率按「一次提醒」去重：同一 expectedAt 只取最早触发，避免催办次数拉低指标。
        val activeIds = active.map { it.id }.toSet()
        val occurrences = logs
            .filter {
                it.expectedAt != null &&
                    it.taskId in activeIds &&
                    !it.firedAt.isBefore(now.minus(7, ChronoUnit.DAYS))
            }
            .groupBy { it.taskId to it.expectedAt }
            .values
            .mapNotNull { attempts -> attempts.minByOrNull { it.firedAt } }
        val lateCount = occurrences.count { it.delayed }
        val punctuality = if (occurrences.isEmpty()) {
            1f
        } else {
            (occurrences.size - lateCount).toFloat() / occurrences.size
        }
        val punctualityWarning = if (occurrences.size >= 8 && punctuality < 0.95f) {
            PunctualityWarning(rate = punctuality, lateCount = lateCount, totalCount = occurrences.size)
        } else {
            null
        }
        val lastCoveredYear = holidays?.entries
            ?.mapNotNull { it.date.take(4).toIntOrNull() }
            ?.maxOrNull()
        val missingYears = listOf(today.year, today.year + 1).filter { year ->
            holidays == null || !holidays.hasYear(year)
        }
        val ageDays = holidays?.updatedAt?.let { ChronoUnit.DAYS.between(it, now).coerceAtLeast(0) }
        val holidayStatus = if (missingYears.isNotEmpty() || (ageDays != null && ageDays > 365)) {
            HolidayStatus(lastCoveredYear = lastCoveredYear, missingYears = missingYears, ageDays = ageDays)
        } else {
            null
        }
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
            punctualityWarning = punctualityWarning,
            holidayStatus = holidayStatus,
            globalSoundUri = settings.soundUri,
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
