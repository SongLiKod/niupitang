package com.niupitang.feature.tasks

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.InstalledApp
import com.niupitang.domain.model.InstalledAppsRepository
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.usecase.CreateTaskUseCase
import com.niupitang.domain.usecase.UpdateTaskUseCase
import com.niupitang.domain.usecase.ValidationResult
import com.niupitang.domain.usecase.WEEKDAYS_WORKDAYS_MASK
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
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class EditorUiState(
    val task: Task = Task(
        title = "",
        startDate = LocalDate.now(),
        triggerHour = LocalTime.now().hour,
        triggerMinute = LocalTime.now().minute,
    ),
    val settings: AppSettings = AppSettings(),
    val installedApps: List<InstalledApp> = emptyList(),
    val presets: List<LocationPreset> = emptyList(),
    val reminderStyles: List<ReminderStyle> = emptyList(),
    val isNew: Boolean = true,
    val relativeMode: Boolean = false,
    val relativeTotalMinutes: Int = 60,
    val saving: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
)

sealed interface EditorEffect {
    data object Saved : EditorEffect
    data class Message(val text: String) : EditorEffect
}

@HiltViewModel
class TaskEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val taskRepository: TaskRepository,
    private val settingsRepository: SettingsRepository,
    installedAppsRepository: InstalledAppsRepository,
    private val locationPresetRepository: LocationPresetRepository,
    private val createTask: CreateTaskUseCase,
    private val updateTask: UpdateTaskUseCase,
    private val voiceDraftStore: VoiceDraftStore,
    private val reminderStyleRepository: ReminderStyleRepository,
) : ViewModel() {

    private val taskId: Long = savedStateHandle.get<Long>("taskId") ?: -1L
    private val isNew = taskId <= 0L

    private val form = MutableStateFlow(Task(title = "", startDate = LocalDate.now()))
    private val apps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val presets = MutableStateFlow<List<LocationPreset>>(emptyList())
    private val saving = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private val loaded = MutableStateFlow(false)
    private val relativeMode = MutableStateFlow(false)
    private val relativeTotalMinutes = MutableStateFlow(60)

    val state: StateFlow<EditorUiState> = combine(
        combine(form, settingsRepository.settings, apps) { task, settings, installed ->
            Triple(task, settings, installed)
        },
        presets,
        combine(saving, error, loaded) { s, e, l -> Triple(s, e, l) },
        reminderStyleRepository.observeAll(),
        combine(relativeMode, relativeTotalMinutes) { mode, minutes -> mode to minutes },
    ) { (task, settings, installed), presetList, (isSaving, err, isLoaded), reminderStyles, (isRelative, minutes) ->
        EditorUiState(
            task = task,
            settings = settings,
            installedApps = installed,
            presets = presetList,
            reminderStyles = reminderStyles,
            isNew = isNew,
            relativeMode = isRelative,
            relativeTotalMinutes = minutes,
            saving = isSaving,
            error = err,
            loaded = isLoaded,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), EditorUiState())

    private val _effects = Channel<EditorEffect>(Channel.BUFFERED)
    val effects: Flow<EditorEffect> = _effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            val settings = settingsRepository.current()
            if (!isNew) {
                taskRepository.get(taskId)?.let { form.value = it }
            } else {
                val voiceDraft = voiceDraftStore.consume()
                if (voiceDraft != null) {
                    form.value = voiceDraft.copy(
                        id = 0L,
                        state = TaskState.SCHEDULED,
                        nextFireAt = null,
                    )
                } else {
                    val shared = QuickCaptureStore.consume()
                    val now = LocalTime.now()
                    // 默认顺延到下一分钟，避免保存时当前分钟已经过去，导致任务直接排到明天。
                    val target = now.plusMinutes(1).withSecond(0).withNano(0)
                    val startDate = if (target.isBefore(now)) LocalDate.now().plusDays(1) else LocalDate.now()
                    val firstLine = shared?.lineSequence()?.firstOrNull()?.trim().orEmpty()
                    form.value = Task(
                        title = firstLine.take(48),
                        note = shared?.takeIf { it.isNotBlank() },
                        strengthLevel = settings.defaultStrength,
                        autoEscalate = settings.autoEscalateDefault,
                        repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
                        snoozeMinutes = settings.defaultSnoozeMinutes,
                        triggerHour = target.hour,
                        triggerMinute = target.minute,
                        startDate = startDate,
                        state = TaskState.SCHEDULED,
                    )
                }
            }
            apps.value = runCatching { installedAppsRepository.installedLaunchableApps() }.getOrDefault(emptyList())
            presets.value = runCatching { locationPresetRepository.getAll() }.getOrDefault(emptyList())
            loaded.value = true
        }
    }

    fun update(transform: (Task) -> Task) {
        form.value = transform(form.value)
        error.value = null
    }

    fun setRelativeMode(enabled: Boolean) {
        relativeMode.value = enabled
        if (enabled) {
            // 倒计时创建的目标固定为一次性提醒，保存时再换算成具体日期和时刻。
            update { it.copy(ruleType = RuleType.ONCE) }
        }
    }

    fun setRelativeTotalMinutes(minutes: Int) {
        relativeTotalMinutes.value = minutes.coerceIn(MIN_RELATIVE_MINUTES, MAX_RELATIVE_MINUTES)
    }

    fun setRuleType(type: RuleType) = update {
        val mask = when (type) {
            RuleType.WEEKLY -> if (it.weekdaysMask == 0) WEEKDAYS_WORKDAYS_MASK else it.weekdaysMask
            else -> it.weekdaysMask
        }
        it.copy(ruleType = type, weekdaysMask = mask)
    }

    fun setStrength(level: StrengthLevel) = update { it.copy(strengthLevel = level, nagLimitDaily = level.dailyNagLimit) }

    fun selectApp(app: InstalledApp?) = update {
        if (app == null) it.copy(appPackage = null, appLabel = null, appDeeplink = null)
        else it.copy(appPackage = app.packageName, appLabel = app.label)
    }

    fun markLevelIntroShown() = viewModelScope.launch {
        settingsRepository.update { it.copy(levelIntroShown = true) }
    }

    fun acceptL4Warning() = viewModelScope.launch {
        settingsRepository.update { it.copy(l4WarningAccepted = true, levelIntroShown = true) }
    }

    fun save() {
        if (saving.value) return
        viewModelScope.launch {
            saving.value = true
            val source = if (relativeMode.value) {
                val target = relativeTarget(java.time.ZonedDateTime.now(), relativeTotalMinutes.value)
                val targetDate = target.toLocalDate()
                form.value.copy(
                    ruleType = RuleType.ONCE,
                    triggerHour = target.hour,
                    triggerMinute = target.minute,
                    startDate = targetDate,
                    endDate = form.value.endDate?.takeIf { !it.isBefore(targetDate) },
                )
            } else {
                form.value
            }
            val task = source.copy(
                title = source.title.trim(),
                state = if (isNew) TaskState.SCHEDULED else source.state,
            )
            val result = if (isNew) createTask(task) else updateTask(task)
            saving.value = false
            when (result) {
                is ValidationResult.Valid -> _effects.send(EditorEffect.Saved)
                is ValidationResult.Invalid -> {
                    error.value = result.message
                    _effects.send(EditorEffect.Message(result.message))
                }
            }
        }
    }

    fun consumeError() { error.value = null }
}
