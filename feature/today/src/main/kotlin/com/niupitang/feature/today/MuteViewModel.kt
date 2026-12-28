package com.niupitang.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.CalendarRepository
import com.niupitang.domain.model.MuteSource
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.usecase.CancelAllMuteWindowsUseCase
import com.niupitang.domain.usecase.CancelMuteWindowUseCase
import com.niupitang.domain.usecase.MuteSaveResult
import com.niupitang.domain.usecase.SaveMuteWindowUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class MuteCalendarState(
    val active: CalendarEvent? = null,
    val upcoming: CalendarEvent? = null,
)

data class MuteUiState(
    val now: Instant = Instant.now(),
    val active: List<MuteWindow> = emptyList(),
    val upcoming: List<MuteWindow> = emptyList(),
    val activeMeeting: CalendarEvent? = null,
    val upcomingMeeting: CalendarEvent? = null,
    val calendarLinked: Boolean = false,
    val loading: Boolean = true,
    val saving: Boolean = false,
)

sealed interface MuteEffect {
    data class Message(val text: String) : MuteEffect
}

@HiltViewModel
class MuteViewModel @Inject constructor(
    private val muteWindowRepository: MuteWindowRepository,
    private val settingsRepository: SettingsRepository,
    private val calendarRepository: CalendarRepository,
    private val saveMuteWindow: SaveMuteWindowUseCase,
    private val cancelMuteWindow: CancelMuteWindowUseCase,
    private val cancelAllMuteWindows: CancelAllMuteWindowsUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val ticker = flow {
        while (true) {
            emit(Instant.now(clock))
            delay(1000L)
        }
    }
    private val calendarState = MutableStateFlow(MuteCalendarState())
    private val saving = MutableStateFlow(false)

    val state: StateFlow<MuteUiState> = combine(
        muteWindowRepository.observeAll(),
        settingsRepository.settings,
        ticker,
        calendarState,
        saving,
    ) { windows, settings, now, meetings, isSaving ->
        MuteUiState(
            now = now,
            active = windows.filter { it.isActiveAt(now) }.sortedBy { it.endAt },
            upcoming = windows.filter { it.startAt.isAfter(now) }.sortedBy { it.startAt },
            activeMeeting = meetings.active.takeIf { settings.calendarLinkedEnabled },
            upcomingMeeting = meetings.upcoming.takeIf { settings.calendarLinkedEnabled },
            calendarLinked = settings.calendarLinkedEnabled,
            loading = false,
            saving = isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MuteUiState())

    private val _effects = Channel<MuteEffect>(Channel.BUFFERED)
    val effects: Flow<MuteEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            while (true) {
                refreshCalendar()
                delay(20_000L)
            }
        }
    }

    private suspend fun refreshCalendar() {
        val now = Instant.now(clock)
        val linked = runCatching { settingsRepository.current().calendarLinkedEnabled }.getOrDefault(false)
        if (!linked) {
            calendarState.value = MuteCalendarState()
            return
        }
        val active = runCatching { calendarRepository.current(now) }.getOrNull()
            ?.takeIf { !it.allDay && it.end.isAfter(now) }
        val upcoming = runCatching { calendarRepository.upcoming(10, Duration.ofHours(24)) }
            .getOrDefault(emptyList())
            .filter { !it.allDay && it.id != active?.id && it.begin.isAfter(now) }
            .minByOrNull { it.begin }
        calendarState.value = MuteCalendarState(active = active, upcoming = upcoming)
    }

    fun muteFor(minutes: Long) {
        val now = Instant.now(clock)
        val hours = minutes / 60
        val label = when {
            minutes % 60 == 0L -> "快捷静音 $hours 小时"
            else -> "快捷静音 $minutes 分钟"
        }
        save(
            MuteWindow(
                startAt = now,
                endAt = now.plusSeconds(minutes * 60L),
                label = label,
                source = MuteSource.QUICK,
            )
        )
    }

    fun muteMeeting(event: CalendarEvent, activeNow: Boolean) {
        val now = Instant.now(clock)
        val start = if (activeNow) maxOf(event.begin, now) else event.begin
        save(
            MuteWindow(
                startAt = start,
                endAt = event.end,
                label = "会议：${event.title}",
                source = MuteSource.CALENDAR,
            )
        )
    }

    fun saveCustom(startAt: Instant, endAt: Instant) {
        save(
            MuteWindow(
                startAt = startAt,
                endAt = endAt,
                label = "自定义静音",
                source = MuteSource.CUSTOM,
            )
        )
    }

    private fun save(window: MuteWindow) {
        if (saving.value) return
        saving.value = true
        viewModelScope.launch {
            try {
                when (val result = saveMuteWindow(window)) {
                    is MuteSaveResult.Valid -> {
                        val saved = muteWindowRepository.get(result.id)
                        val message = if (saved != null) {
                            "已设置静音：${formatMuteRange(saved.startAt, saved.endAt)}"
                        } else {
                            "已设置静音"
                        }
                        _effects.send(MuteEffect.Message(message))
                        refreshCalendar()
                    }
                    is MuteSaveResult.Invalid -> _effects.send(MuteEffect.Message(result.message))
                }
            } finally {
                saving.value = false
            }
        }
    }

    fun cancel(window: MuteWindow) {
        viewModelScope.launch {
            val ok = runCatching { cancelMuteWindow(window.id) }.getOrDefault(false)
            _effects.send(
                MuteEffect.Message(if (ok) "已结束静音，提醒按原规则恢复" else "这个静音已经结束")
            )
            refreshCalendar()
        }
    }

    fun cancelAll() {
        viewModelScope.launch {
            runCatching { cancelAllMuteWindows() }
            _effects.send(MuteEffect.Message("已结束全部静音，提醒按原规则恢复"))
            refreshCalendar()
        }
    }
}
