package com.niupitang.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.HolidayData
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.CalendarRepository
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.isImportantVisibleOn
import com.niupitang.domain.model.nearestImportant
import com.niupitang.domain.usecase.CalendarReminderUseCase
import com.niupitang.domain.usecase.CancelMuteWindowUseCase
import com.niupitang.domain.usecase.CompleteTaskUseCase
import com.niupitang.domain.usecase.SnoozeTaskUseCase
import com.niupitang.domain.usecase.ValidationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class TodayUiState(
    val loading: Boolean = true,
    val nextTask: Task? = null,
    val nextImportant: Task? = null,
    val importantIds: Set<Long> = emptySet(),
    val pending: List<Task> = emptyList(),
    val recent: List<Task> = emptyList(),
    val now: Instant = Instant.now(),
    val todayCompleted: Int = 0,
    val empty: Boolean = true,
    val punctualityWarning: PunctualityWarning? = null,
    val holidayStatus: HolidayStatus? = null,
    val globalSoundUri: String? = null,
    val activeMute: MuteWindow? = null,
    val leaveRanges: Map<Long, ClosedRange<LocalDate>> = emptyMap(),
    val locationPresets: Map<Long, LocationPreset> = emptyMap(),
)

private data class TodaySettingsContext(
    val settings: AppSettings,
    val muteWindows: List<MuteWindow>,
    val leaves: List<LeavePlan>,
    val locationPresets: List<LocationPreset>,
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

/** 今日页的日历建议：只建议，不自动创建。 */
data class CalendarSuggestion(
    val event: CalendarEvent,
    val remindAt: Instant,
)

sealed interface TodayEffect {
    data class Message(val text: String) : TodayEffect
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    taskRepository: TaskRepository,
    logRepository: ReminderLogRepository,
    holidayRepository: HolidayRepository,
    private val settingsRepository: SettingsRepository,
    private val muteWindowRepository: MuteWindowRepository,
    leaveRepository: LeaveRepository,
    locationPresetRepository: LocationPresetRepository,
    private val calendarRepository: CalendarRepository,
    private val calendarReminder: CalendarReminderUseCase,
    private val completeTask: CompleteTaskUseCase,
    private val snoozeTask: SnoozeTaskUseCase,
    private val cancelMuteWindow: CancelMuteWindowUseCase,
    private val clock: Clock,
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
        combine(
            settingsRepository.settings,
            muteWindowRepository.observeAll(),
            leaveRepository.observeAll(),
            locationPresetRepository.observeAll(),
        ) { settings, windows, leaves, presets ->
            TodaySettingsContext(settings, windows, leaves, presets)
        },
    ) { tasks, logs, now, holidays, settingsContext ->
        val settings = settingsContext.settings
        val muteWindows = settingsContext.muteWindows
        val leaves = settingsContext.leaves
        val zone = ZoneId.systemDefault()
        val today = now.atZone(zone).toLocalDate()
        val leaveRanges = leaves
            .filter { !it.endDate.isBefore(today) }
            .flatMap { plan -> plan.taskIds.map { it to plan } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, plans) ->
                val chosen = plans.firstOrNull { it.contains(today) } ?: plans.minByOrNull { it.startDate }!!
                chosen.startDate..chosen.endDate
            }
        val pending = tasks.filter { it.state == TaskState.AWAITING_ACK && it.enabled }
            .sortedBy { it.nextFireAt }
        val active = tasks.filter { it.enabled && it.state != TaskState.ARCHIVED }
        val next = active
            .filter { it.state == TaskState.SCHEDULED || it.state == TaskState.SNOOZED }
            .mapNotNull { task -> task.nextFireAt?.let { task to it } }
            .filter { it.second.isAfter(now) }
            .minByOrNull { it.second }
            ?.first
        // 重要任务与普通任务共用暂停、请假、节假日规则：不提醒的日子这里也不展示。
        val importantVisible = active.filter { task ->
            val ranges = leaves.filter { task.id in it.taskIds }.map { it.startDate..it.endDate }
            task.isImportantVisibleOn(today, holidays, ranges)
        }
        val importantIds = importantVisible.map { it.id }.toSet()
        val nextImportant = importantVisible.nearestImportant()
        val recent = active
            .sortedWith(
                compareBy<Task> { it.id !in importantIds }
                    .thenBy { if (it.state == TaskState.AWAITING_ACK) 0 else 1 }
                    .thenBy { it.nextFireAt ?: Instant.MAX },
            )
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
            nextImportant = nextImportant,
            importantIds = importantIds,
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
            activeMute = muteWindows.filter { it.isActiveAt(now) }.maxByOrNull { it.endAt },
            leaveRanges = leaveRanges,
            locationPresets = settingsContext.locationPresets.associateBy { it.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TodayUiState())

    private val _calendarSuggestion = MutableStateFlow<CalendarSuggestion?>(null)
    val calendarSuggestion: StateFlow<CalendarSuggestion?> = _calendarSuggestion.asStateFlow()
    private val _activeMeeting = MutableStateFlow<CalendarEvent?>(null)
    val activeMeeting: StateFlow<CalendarEvent?> = _activeMeeting.asStateFlow()
    private val dismissedCalendarEvents = mutableSetOf<Long>()

    private val _effects = Channel<TodayEffect>(Channel.BUFFERED)
    val effects: Flow<TodayEffect> = _effects.receiveAsFlow()
    private var calendarCreating = false

    init {
        viewModelScope.launch {
            settingsRepository.settings
                .map { it.calendarLinkedEnabled }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    if (!enabled) {
                        _calendarSuggestion.value = null
                        _activeMeeting.value = null
                        return@collectLatest
                    }
                    while (true) {
                        refreshCalendarSuggestion()
                        delay(60_000L)
                    }
                }
        }
    }

    private suspend fun refreshCalendarSuggestion() {
        val now = Instant.now(clock)
        _activeMeeting.value = runCatching { calendarRepository.current(now) }.getOrNull()
            ?.takeIf { !it.allDay && it.end.isAfter(now) }
        // 只提前 24 小时显示建议；太远会让今日页被未来会议占满。
        val event = runCatching {
            calendarRepository.upcoming(8, Duration.ofHours(24))
        }.getOrDefault(emptyList())
            .firstOrNull {
                !it.allDay &&
                    it.id !in dismissedCalendarEvents &&
                    it.begin.isAfter(now.plusSeconds(11 * 60L))
            }
        _calendarSuggestion.value = event?.let {
            CalendarSuggestion(it, it.begin.minusSeconds(10 * 60L))
        }
    }

    fun createCalendarReminder() {
        val suggestion = _calendarSuggestion.value ?: return
        if (calendarCreating) return
        calendarCreating = true
        viewModelScope.launch {
            try {
                when (val result = calendarReminder(suggestion.event)) {
                    is ValidationResult.Valid -> {
                        dismissedCalendarEvents += suggestion.event.id
                        _calendarSuggestion.value = null
                        _effects.send(TodayEffect.Message("已创建会前提醒：${suggestion.event.title}"))
                    }
                    is ValidationResult.Invalid -> {
                        _effects.send(TodayEffect.Message(result.message))
                    }
                }
            } finally {
                calendarCreating = false
            }
        }
    }

    fun dismissCalendarSuggestion() {
        _calendarSuggestion.value?.event?.id?.let(dismissedCalendarEvents::add)
        _calendarSuggestion.value = null
    }

    fun complete(task: Task) {
        viewModelScope.launch { completeTask(task.id) }
    }

    fun snooze(task: Task) {
        viewModelScope.launch { snoozeTask(task.id, task.snoozeMinutes) }
    }

    fun cancelMute(window: MuteWindow) {
        viewModelScope.launch {
            val ok = runCatching { cancelMuteWindow(window.id) }.getOrDefault(false)
            _effects.send(
                TodayEffect.Message(if (ok) "已结束静音，提醒按原规则恢复" else "这个静音已经结束")
            )
        }
    }

    fun nagInterval(task: Task): Long = StrengthPolicy.interval(task, 2).toMillis()
}
