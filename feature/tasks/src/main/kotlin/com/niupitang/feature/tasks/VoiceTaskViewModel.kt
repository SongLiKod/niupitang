package com.niupitang.feature.tasks

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.InstalledApp
import com.niupitang.domain.model.InstalledAppsRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.usecase.CreateTaskUseCase
import com.niupitang.domain.usecase.ValidationResult
import com.niupitang.domain.usecase.VoiceConfirmation
import com.niupitang.domain.usecase.VoiceConfirmationParser
import com.niupitang.domain.usecase.VoiceParseResult
import com.niupitang.domain.usecase.VoicePrompt
import com.niupitang.domain.usecase.VoicePromptUsage
import com.niupitang.domain.usecase.VoiceTaskDraft
import com.niupitang.domain.usecase.VoiceTaskParser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDateTime
import javax.inject.Inject

enum class VoicePhase { IDLE, LISTENING, PROCESSING, PREVIEW, SAVING, SAVED }

enum class VoicePermissionIssue { NONE, APP_PERMISSION, APP_OP, SERVICE }

data class VoiceUiState(
    val phase: VoicePhase = VoicePhase.IDLE,
    val transcript: String = "",
    val partialText: String = "",
    val rmsLevel: Float = 0f,
    val countdownSeconds: Int = 0,
    val draft: VoiceTaskDraft? = null,
    val title: String = "",
    val error: String? = null,
    val manualText: String = "",
    val recognizerAvailable: Boolean = true,
    val permissionBlocked: Boolean = false,
    val permissionIssue: VoicePermissionIssue = VoicePermissionIssue.NONE,
    /** 从唤醒词进入的连续对话模式。 */
    val conversation: Boolean = false,
    /** 正在等用户说「确定 / 重新说」。 */
    val awaitingConfirmation: Boolean = false,
    /** 最近一次语音助手要说的提示，用于屏幕上同步展示。 */
    val assistantPrompt: String? = null,
)

sealed interface VoiceEffect {
    data class Saved(val title: String, val message: String? = null) : VoiceEffect
    data object OpenEditor : VoiceEffect
}

@HiltViewModel
class VoiceTaskViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val installedAppsRepository: InstalledAppsRepository,
    private val createTask: CreateTaskUseCase,
    private val voiceDraftStore: VoiceDraftStore,
    private val voiceWakeLaunchStore: VoiceWakeLaunchStore,
    private val promptPlayer: VoicePrompt,
    private val clock: Clock,
) : ViewModel() {

    private enum class ListenMode { TASK, CONFIRM }

    private val _state = MutableStateFlow(
        VoiceUiState(recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context)),
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    private val _effects = Channel<VoiceEffect>(Channel.BUFFERED)
    val effects: Flow<VoiceEffect> = _effects.receiveAsFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var disableOnDevice = false
    private var cachedLaunchableApps: List<InstalledApp>? = null
    private var noInputJob: Job? = null
    private var totalListenJob: Job? = null
    private var processingJob: Job? = null
    private var lastRmsUpdateAt = 0L
    private var listenMode = ListenMode.TASK
    private var conversationMode = false
    private var promptToken = 0
    private var confirmationRepeats = 0
    private var taskAttempts = 0
    private var taskHasSpeech = false
    private var inputWaitMs = 10_000L
    private var confirmWaitMs = 10_000L

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                inputWaitMs = settings.voiceInputWaitSeconds.coerceIn(5, 60) * 1000L
                confirmWaitMs = settings.voiceConfirmWaitSeconds.coerceIn(5, 60) * 1000L
            }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() {
            markSpeechStarted()
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (_state.value.phase != VoicePhase.LISTENING) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastRmsUpdateAt < RMS_UPDATE_INTERVAL_MS) return
            lastRmsUpdateAt = now
            // rmsdB 大约在 -2..10 之间；压到 0..1 给 UI 画音量条。
            val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _state.update { it.copy(rmsLevel = level) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            cancelListenTimers()
            _state.update {
                if (it.phase == VoicePhase.LISTENING) {
                    it.copy(phase = VoicePhase.PROCESSING, rmsLevel = 0f, countdownSeconds = 0)
                } else {
                    it
                }
            }
            if (_state.value.phase == VoicePhase.PROCESSING) beginProcessingWatchdog()
        }

        override fun onError(error: Int) {
            if (_state.value.phase !in setOf(VoicePhase.LISTENING, VoicePhase.PROCESSING)) return
            processingJob?.cancel()
            val partial = _state.value.partialText.trim()

            if (listenMode == ListenMode.CONFIRM) {
                if (partial.isNotBlank()) {
                    cancelListenTimers()
                    processConfirmation(partial)
                    return
                }
                if (usingOnDevice && error in 9..14) {
                    cancelListenTimers()
                    disableOnDeviceAndReset()
                    startListening(ListenMode.CONFIRM)
                    return
                }
                if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                ) {
                    cancelListenTimers()
                    handleConfirmationUnknown()
                    return
                }
                cancelListenTimers()
                _state.update {
                    val permissionBlocked = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                    it.copy(
                        phase = VoicePhase.PREVIEW,
                        awaitingConfirmation = false,
                        rmsLevel = 0f,
                        countdownSeconds = 0,
                        error = if (permissionBlocked) {
                            "系统语音服务没有拿到麦克风权限，可以点确认创建或手动修改。"
                        } else {
                            errorText(error)
                        },
                        permissionBlocked = permissionBlocked,
                        permissionIssue = if (permissionBlocked) {
                            VoicePermissionIssue.SERVICE
                        } else {
                            VoicePermissionIssue.NONE
                        },
                    )
                }
                return
            }

            // 任务输入：系统可能比我们设置的等待时间更早超时。
            // 在「用户还没开口」且自定义等待时间没到之前，静默重启识别器。
            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            ) {
                if (partial.isNotBlank()) {
                    cancelListenTimers()
                    processText(partial)
                    return
                }
                if (!taskHasSpeech && noInputJob?.isActive == true) {
                    viewModelScope.launch {
                        delay(200L)
                        startListening(ListenMode.TASK, preserveTimers = true)
                    }
                    return
                }
                if (conversationMode && taskAttempts < 1) {
                    cancelListenTimers()
                    taskAttempts++
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            transcript = partial,
                            partialText = "",
                            rmsLevel = 0f,
                            countdownSeconds = 0,
                            manualText = partial.ifBlank { it.manualText },
                            error = null,
                        )
                    }
                    speakPrompt("没听清，请再说一次任务。") { success ->
                        viewModelScope.launch {
                            delay(if (success) TTS_GAP_MS else 600L)
                            startListening(ListenMode.TASK)
                        }
                    }
                    return
                }
            }
            if (usingOnDevice && error in 9..14) {
                cancelListenTimers()
                disableOnDeviceAndReset()
                startListening(ListenMode.TASK)
                return
            }
            cancelListenTimers()
            _state.update {
                val permissionBlocked = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                it.copy(
                    phase = VoicePhase.IDLE,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    manualText = partial.ifBlank { it.manualText },
                    partialText = "",
                    error = if (permissionBlocked) {
                        "系统语音服务没有拿到麦克风权限。检查系统语音服务（如 Google 或厂商语音）的权限，或改用系统语音输入。"
                    } else {
                        errorText(error)
                    },
                    permissionBlocked = permissionBlocked,
                    permissionIssue = if (permissionBlocked) {
                        VoicePermissionIssue.SERVICE
                    } else {
                        VoicePermissionIssue.NONE
                    },
                )
            }
        }

        override fun onResults(results: Bundle?) {
            if (_state.value.phase !in setOf(VoicePhase.LISTENING, VoicePhase.PROCESSING)) return
            cancelListenTimers()
            processingJob?.cancel()
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
                .ifBlank { _state.value.partialText.trim() }
            if (text.isBlank()) {
                if (listenMode == ListenMode.CONFIRM) {
                    handleConfirmationUnknown()
                } else {
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            rmsLevel = 0f,
                            countdownSeconds = 0,
                            error = "没听清，再说一次吧",
                        )
                    }
                }
                return
            }
            if (listenMode == ListenMode.CONFIRM) {
                processConfirmation(text)
            } else {
                if (conversationMode && VoiceConfirmationParser.isCancelCommand(text)) {
                    cancelConversation()
                } else {
                    processText(text)
                }
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (_state.value.phase != VoicePhase.LISTENING) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                .orEmpty()
            if (text.isNotBlank()) {
                markSpeechStarted()
                _state.update { it.copy(partialText = text) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** 由唤醒页调用：进入连续对话模式，解析后自动语音确认。 */
    fun startConversation() {
        conversationMode = true
        taskAttempts = 0
        confirmationRepeats = 0
        _state.update { it.copy(conversation = true) }
    }

    fun startListening() = startListening(ListenMode.TASK)

    /** 从确认卡重新发起语音确认，例如确认录音被系统打断。 */
    fun requestVoiceConfirmation() {
        val draft = _state.value.draft ?: return
        if (_state.value.phase == VoicePhase.SAVING || _state.value.phase == VoicePhase.SAVED) return
        if (_state.value.awaitingConfirmation) return
        conversationMode = true
        _state.update { it.copy(conversation = true) }
        cancelListening()
        announceDraftAndConfirm(draft, _state.value.title)
    }

    /** 主动退出语音对话，不创建任务。 */
    fun cancelConversation() {
        cancelPrompt()
        cancelListenTimers()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        conversationMode = false
        confirmationRepeats = 0
        taskAttempts = 0
        taskHasSpeech = false
        listenMode = ListenMode.TASK
        _state.update {
            VoiceUiState(
                phase = VoicePhase.IDLE,
                manualText = it.manualText,
                recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context),
                conversation = false,
            )
        }
        speakPrompt("已取消。") {}
    }

    private fun startListening(
        mode: ListenMode,
        waitOverrideMs: Long? = null,
        preserveTimers: Boolean = false,
    ) {
        if (preserveTimers) {
            if (_state.value.phase != VoicePhase.LISTENING) return
        } else if (_state.value.phase in setOf(
                VoicePhase.LISTENING,
                VoicePhase.PROCESSING,
                VoicePhase.SAVING,
                VoicePhase.SAVED,
            )
        ) {
            return
        }
        if (mode == ListenMode.CONFIRM && _state.value.draft == null) return
        cancelPrompt()
        processingJob?.cancel()
        if (!preserveTimers) {
            cancelListenTimers()
            taskHasSpeech = false
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            cancelListenTimers()
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    awaitingConfirmation = false,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    permissionBlocked = true,
                    permissionIssue = VoicePermissionIssue.APP_PERMISSION,
                    error = "没有拿到麦克风权限。请确认给的是当前安装的牛皮糖（${context.packageName}），或去系统设置检查。",
                )
            }
            return
        }
        if (!micAppOpAllowed()) {
            cancelListenTimers()
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    awaitingConfirmation = false,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    permissionBlocked = true,
                    permissionIssue = VoicePermissionIssue.APP_OP,
                    error = "系统麦克风总开关或隐私策略关掉了麦克风。打开快捷设置里的麦克风，或去系统设置允许后再试。",
                )
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            cancelListenTimers()
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    awaitingConfirmation = false,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    recognizerAvailable = false,
                    error = "这台设备没有可用的系统语音识别，先用输入框吧",
                )
            }
            return
        }

        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            cancelListenTimers()
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    awaitingConfirmation = false,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    recognizerAvailable = false,
                    error = "语音识别启动失败，先用输入框吧",
                )
            }
            return
        }

        val confirm = mode == ListenMode.CONFIRM
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (confirm) 1_200L else 2_500L,
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                if (confirm) 900L else 2_000L,
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                if (confirm) 300L else 500L,
            )
            // 只有已经创建了系统离线识别器时才要求离线；普通系统服务让它自己选在线/离线。
            if (usingOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }

        listenMode = mode
        if (!preserveTimers) {
            _state.update { it.copy(countdownSeconds = 0) }
        }
        _state.update {
            if (confirm) {
                it.copy(
                    phase = VoicePhase.LISTENING,
                    transcript = "",
                    partialText = "",
                    rmsLevel = 0f,
                    error = null,
                    permissionBlocked = false,
                    permissionIssue = VoicePermissionIssue.NONE,
                    awaitingConfirmation = true,
                )
            } else {
                it.copy(
                    phase = VoicePhase.LISTENING,
                    transcript = "",
                    partialText = "",
                    rmsLevel = 0f,
                    draft = null,
                    title = "",
                    error = null,
                    permissionBlocked = false,
                    permissionIssue = VoicePermissionIssue.NONE,
                    awaitingConfirmation = false,
                    assistantPrompt = null,
                )
            }
        }
        lastRmsUpdateAt = 0L
        runCatching { recognizer.startListening(intent) }
            .onSuccess {
                if (!preserveTimers) {
                    startNoInputCountdown(mode, waitOverrideMs ?: if (confirm) confirmWaitMs else inputWaitMs)
                }
            }
            .onFailure {
                cancelListenTimers()
                _state.update {
                    it.copy(
                        phase = if (confirm && it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
                        awaitingConfirmation = false,
                        rmsLevel = 0f,
                        countdownSeconds = 0,
                        error = "语音识别启动失败，可以再试一次或手动输入",
                    )
                }
            }
    }

    private fun startNoInputCountdown(mode: ListenMode, waitMs: Long) {
        noInputJob?.cancel()
        noInputJob = viewModelScope.launch {
            var remaining = ((waitMs + 999) / 1000).toInt()
            _state.update { it.copy(countdownSeconds = remaining) }
            while (remaining > 0) {
                delay(1_000L)
                if (_state.value.phase != VoicePhase.LISTENING || listenMode != mode) return@launch
                remaining -= 1
                _state.update { it.copy(countdownSeconds = remaining) }
            }
            if (_state.value.phase != VoicePhase.LISTENING || listenMode != mode) return@launch
            if (mode == ListenMode.TASK) {
                if (!taskHasSpeech) endTaskInputNoSpeech()
            } else {
                handleConfirmationUnknown()
            }
        }
    }

    private fun startTotalTaskTimer() {
        totalListenJob?.cancel()
        totalListenJob = viewModelScope.launch {
            delay(TASK_TOTAL_MAX_MS)
            if (_state.value.phase == VoicePhase.LISTENING && listenMode == ListenMode.TASK) {
                if (_state.value.partialText.isNotBlank()) {
                    stopListening()
                } else {
                    endTaskInputTimeout("说得太久了，先停下；可以点麦克风重新说，或者直接打字")
                }
            }
        }
    }

    /** 用户开始说话后，取消“没开口”倒计时，并开始计算整段任务的最长时间。 */
    private fun markSpeechStarted() {
        taskHasSpeech = true
        noInputJob?.cancel()
        noInputJob = null
        if (listenMode == ListenMode.TASK && totalListenJob?.isActive != true) {
            startTotalTaskTimer()
        }
        if (_state.value.countdownSeconds != 0) {
            _state.update { it.copy(countdownSeconds = 0) }
        }
    }

    private fun endTaskInputNoSpeech() {
        cancelListenTimers()
        runCatching { speechRecognizer?.cancel() }
        listenMode = ListenMode.TASK
        _state.update {
            it.copy(
                phase = VoicePhase.IDLE,
                rmsLevel = 0f,
                countdownSeconds = 0,
                awaitingConfirmation = false,
                manualText = it.partialText.ifBlank { it.manualText },
                partialText = "",
                error = "没有听到任务，点麦克风重新说，或者直接打字",
            )
        }
        speakPrompt("没有听到任务，请点麦克风重新说。") {}
    }

    private fun endTaskInputTimeout(message: String) {
        cancelListenTimers()
        runCatching { speechRecognizer?.cancel() }
        listenMode = ListenMode.TASK
        _state.update {
            it.copy(
                phase = VoicePhase.IDLE,
                rmsLevel = 0f,
                countdownSeconds = 0,
                awaitingConfirmation = false,
                manualText = it.partialText.ifBlank { it.manualText },
                partialText = "",
                error = message,
            )
        }
    }

    fun stopListening() {
        if (_state.value.phase != VoicePhase.LISTENING) return
        cancelListenTimers()
        runCatching { speechRecognizer?.stopListening() }
        _state.update {
            it.copy(phase = VoicePhase.PROCESSING, rmsLevel = 0f, countdownSeconds = 0)
        }
        beginProcessingWatchdog()
    }

    fun cancelListening() {
        cancelListenTimers()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        listenMode = ListenMode.TASK
        _state.update { current ->
            if (current.phase == VoicePhase.LISTENING || current.phase == VoicePhase.PROCESSING) {
                current.copy(
                    phase = VoicePhase.IDLE,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    partialText = "",
                    awaitingConfirmation = false,
                )
            } else {
                current.copy(awaitingConfirmation = false, countdownSeconds = 0)
            }
        }
    }

    /**
     * App 离开前台时彻底释放麦克风，避免语音页的识别器和后台唤醒服务抢同一个麦克风。
     * 不销毁的话，用户按 Home 后识别器可能一直占着麦克风，后台唤醒会反复 ERROR_AUDIO。
     */
    fun releaseRecognizer() {
        cancelPrompt()
        cancelListenTimers()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        usingOnDevice = false
        listenMode = ListenMode.TASK
        _state.update { current ->
            if (current.phase == VoicePhase.LISTENING || current.phase == VoicePhase.PROCESSING) {
                current.copy(
                    phase = VoicePhase.IDLE,
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    partialText = "",
                    awaitingConfirmation = false,
                )
            } else {
                current.copy(rmsLevel = 0f, countdownSeconds = 0, awaitingConfirmation = false)
            }
        }
    }

    fun onPermissionDenied() {
        cancelListenTimers()
        processingJob?.cancel()
        _state.update {
            it.copy(
                phase = if (it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
                rmsLevel = 0f,
                countdownSeconds = 0,
                awaitingConfirmation = false,
                permissionBlocked = true,
                permissionIssue = VoicePermissionIssue.APP_PERMISSION,
                error = "没有拿到麦克风权限。请确认给的是当前安装的牛皮糖（${context.packageName}），或去系统设置检查。",
            )
        }
    }

    fun onPermissionGranted() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED ||
            !micAppOpAllowed()
        ) {
            return
        }
        _state.update {
            if (it.permissionBlocked && it.permissionIssue != VoicePermissionIssue.SERVICE) {
                it.copy(
                    permissionBlocked = false,
                    permissionIssue = VoicePermissionIssue.NONE,
                    error = null,
                )
            } else {
                it
            }
        }
    }

    /** 从系统语音服务设置返回后，重新检查一次，别让麦克风按钮一直灰着。 */
    fun refreshRecognizerAvailability() {
        val available = SpeechRecognizer.isRecognitionAvailable(context)
        if (_state.value.recognizerAvailable != available) {
            _state.update { it.copy(recognizerAvailable = available) }
        }
    }

    fun consumeWakeLaunch(): VoiceWakeLaunch? = voiceWakeLaunchStore.consume()

    fun onExternalSpeechResult(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            _state.update {
                it.copy(phase = VoicePhase.IDLE, error = "系统语音没有返回内容，可以手动输入")
            }
            return
        }
        cancelListening()
        processText(trimmed)
    }

    fun onExternalSpeechError(message: String) {
        cancelListenTimers()
        processingJob?.cancel()
        _state.update {
            it.copy(
                phase = if (it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
                rmsLevel = 0f,
                countdownSeconds = 0,
                awaitingConfirmation = false,
                error = message,
            )
        }
    }

    fun updateManualText(value: String) {
        _state.update { it.copy(manualText = value, error = null) }
    }

    fun parseManualText() {
        val text = _state.value.manualText.trim()
        if (text.isBlank()) {
            _state.update { it.copy(error = "先写一句要提醒什么") }
            return
        }
        cancelListening()
        processText(text)
    }

    /** 点示例时直接填进输入框并解析，减少“先点输入框再打字”的步骤。 */
    fun parseExample(text: String) {
        cancelListening()
        _state.update { it.copy(manualText = text) }
        processText(text)
    }

    fun updateTitle(value: String) {
        _state.update { current ->
            val draft = current.draft
            if (draft == null) {
                current.copy(title = value)
            } else {
                current.copy(
                    title = value,
                    draft = draft.copy(task = draft.task.copy(title = value)),
                    error = null,
                )
            }
        }
    }

    fun reset() {
        cancelPrompt()
        cancelListenTimers()
        processingJob?.cancel()
        cancelListening()
        taskAttempts = 0
        confirmationRepeats = 0
        taskHasSpeech = false
        _state.update {
            VoiceUiState(
                phase = VoicePhase.IDLE,
                manualText = it.manualText,
                recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context),
                conversation = conversationMode,
            )
        }
    }

    fun confirm() {
        saveDraft(acknowledge = conversationMode)
    }

    private fun saveDraft(acknowledge: Boolean) {
        val draft = _state.value.draft ?: return
        if (_state.value.phase == VoicePhase.SAVING || _state.value.phase == VoicePhase.SAVED) return
        val title = _state.value.title.trim()
        if (title.isBlank()) {
            _state.update { it.copy(error = "先给这件事起个名字") }
            if (acknowledge) speakPrompt("请先给任务起个名字。") {}
            return
        }
        cancelPrompt()
        cancelListenTimers()
        cancelListening()
        val task = draft.task.copy(title = title)
        viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = VoicePhase.SAVING,
                    awaitingConfirmation = false,
                    countdownSeconds = 0,
                    error = null,
                )
            }
            when (val result = createTask(task)) {
                is ValidationResult.Valid -> {
                    val doneText = "已设置闹钟。${spokenSummary(draft)}，提醒你${task.title}。"
                    _state.update {
                        it.copy(
                            phase = VoicePhase.SAVED,
                            awaitingConfirmation = false,
                            countdownSeconds = 0,
                            assistantPrompt = if (acknowledge) doneText else it.assistantPrompt,
                        )
                    }
                    if (acknowledge) {
                        speakPrompt(doneText, VoicePromptUsage.ALARM) { success ->
                            viewModelScope.launch {
                                if (!success) delay(600)
                                _effects.send(VoiceEffect.Saved(task.title, doneText))
                            }
                        }
                    } else {
                        _effects.send(VoiceEffect.Saved(task.title))
                    }
                }
                is ValidationResult.Invalid -> {
                    _state.update {
                        it.copy(phase = VoicePhase.PREVIEW, error = result.message)
                    }
                    if (acknowledge) {
                        speakPrompt("设置失败：${result.message}") {}
                    }
                }
            }
        }
    }

    fun openEditor() {
        if (_state.value.phase == VoicePhase.SAVING || _state.value.phase == VoicePhase.SAVED) return
        val draft = _state.value.draft ?: return
        val title = _state.value.title.trim().ifBlank { draft.task.title }
        if (title.isBlank()) {
            _state.update { it.copy(error = "先给这件事起个名字") }
            return
        }
        cancelPrompt()
        cancelListenTimers()
        cancelListening()
        voiceDraftStore.put(draft.task.copy(title = title))
        viewModelScope.launch { _effects.send(VoiceEffect.OpenEditor) }
    }

    private suspend fun launchableApps(): List<InstalledApp> {
        cachedLaunchableApps?.let { return it }
        val apps = runCatching {
            installedAppsRepository.installedLaunchableApps()
        }.getOrDefault(emptyList())
        if (apps.isNotEmpty()) cachedLaunchableApps = apps
        return apps
    }

    private fun processText(text: String) {
        cancelPrompt()
        cancelListenTimers()
        processingJob?.cancel()
        listenMode = ListenMode.TASK
        viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = VoicePhase.PROCESSING,
                    transcript = text,
                    partialText = "",
                    rmsLevel = 0f,
                    countdownSeconds = 0,
                    draft = null,
                    title = "",
                    error = null,
                    permissionBlocked = false,
                    permissionIssue = VoicePermissionIssue.NONE,
                    awaitingConfirmation = false,
                    assistantPrompt = null,
                )
            }
            val settings = settingsRepository.current()
            val installedApps = launchableApps()
            when (val result = VoiceTaskParser.parse(
                text,
                LocalDateTime.now(clock),
                settings,
                installedApps,
            )) {
                is VoiceParseResult.Success -> {
                    taskAttempts = 0
                    _state.update {
                        it.copy(
                            phase = VoicePhase.PREVIEW,
                            transcript = text,
                            draft = result.draft,
                            title = result.draft.task.title,
                            error = null,
                        )
                    }
                    if (conversationMode) {
                        announceDraftAndConfirm(result.draft, result.draft.task.title)
                    }
                }
                is VoiceParseResult.Failure -> {
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            transcript = text,
                            manualText = text,
                            draft = null,
                            title = "",
                            error = result.message,
                        )
                    }
                    if (conversationMode) {
                        if (taskAttempts < 1) {
                            taskAttempts++
                            speakPrompt("没听清，请再说一次任务。") { success ->
                                viewModelScope.launch {
                                    delay(if (success) TTS_GAP_MS else 600L)
                                    startListening(ListenMode.TASK)
                                }
                            }
                        } else {
                            taskAttempts = 0
                            speakPrompt("还是没听清，请手动输入，或者点麦克风再说一次。") {}
                        }
                    }
                }
            }
        }
    }

    private fun announceDraftAndConfirm(draft: VoiceTaskDraft, title: String) {
        confirmationRepeats = 0
        val summary = spokenSummary(draft)
        val prompt = "$summary，提醒你$title。确认设置这个闹钟吗？说确定，或者说重新说。"
        speakPrompt(prompt) { success ->
            viewModelScope.launch {
                delay(if (success) TTS_GAP_MS else 600L)
                if (conversationMode && _state.value.draft != null) {
                    startListening(ListenMode.CONFIRM)
                }
            }
        }
    }

    private fun spokenSummary(draft: VoiceTaskDraft): String {
        val task = draft.task
        val spokenTime = buildString {
            append(task.triggerHour)
            append("点")
            if (task.triggerMinute > 0) {
                append(task.triggerMinute)
                append("分")
            }
        }
        return draft.summary.replace(Regex("""\d{1,2}:\d{2}"""), spokenTime)
    }

    private fun processConfirmation(text: String) {
        cancelListenTimers()
        processingJob?.cancel()
        listenMode = ListenMode.TASK
        when (VoiceConfirmationParser.parse(text)) {
            VoiceConfirmation.CONFIRM -> {
                _state.update {
                    it.copy(
                        transcript = text,
                        awaitingConfirmation = false,
                        rmsLevel = 0f,
                        countdownSeconds = 0,
                        error = null,
                    )
                }
                saveDraft(acknowledge = true)
            }

            VoiceConfirmation.RETRY -> {
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        transcript = text,
                        partialText = "",
                        rmsLevel = 0f,
                        countdownSeconds = 0,
                        draft = null,
                        title = "",
                        error = null,
                        awaitingConfirmation = false,
                        assistantPrompt = null,
                    )
                }
                taskAttempts = 0
                confirmationRepeats = 0
                speakPrompt("请重新说任务。") { success ->
                    viewModelScope.launch {
                        delay(if (success) TTS_GAP_MS else 600L)
                        startListening(ListenMode.TASK)
                    }
                }
            }

            VoiceConfirmation.CANCEL -> cancelConversation()

            VoiceConfirmation.EDIT -> openEditor()

            VoiceConfirmation.UNKNOWN -> handleConfirmationUnknown()
        }
    }

    private fun handleConfirmationUnknown() {
        cancelListenTimers()
        processingJob?.cancel()
        _state.update {
            it.copy(
                phase = VoicePhase.PREVIEW,
                awaitingConfirmation = false,
                rmsLevel = 0f,
                countdownSeconds = 0,
                error = null,
            )
        }
        confirmationRepeats += 1
        val slow = confirmationRepeats > CONFIRM_REPEAT_BEFORE_SLOW
        val waitMs = if (slow) maxOf(CONFIRM_SLOW_WAIT_MS, confirmWaitMs) else confirmWaitMs
        val prompt = if (slow) {
            "要设置这个闹钟，还是重新说任务？"
        } else {
            "还没有确认。要设置这个闹钟，还是重新说任务？"
        }
        speakPrompt(prompt) { success ->
            viewModelScope.launch {
                delay(if (success) TTS_GAP_MS else 600L)
                if (conversationMode && _state.value.draft != null) {
                    startListening(ListenMode.CONFIRM, waitOverrideMs = waitMs)
                }
            }
        }
    }

    private fun speakPrompt(
        text: String,
        usage: VoicePromptUsage = VoicePromptUsage.ASSISTANT,
        onDone: (Boolean) -> Unit,
    ) {
        val token = ++promptToken
        _state.update { it.copy(assistantPrompt = text) }
        promptPlayer.speak(text, usage) { success ->
            if (token == promptToken) onDone(success)
        }
    }

    private fun cancelPrompt() {
        promptToken++
        promptPlayer.stop()
    }

    private fun cancelListenTimers() {
        noInputJob?.cancel()
        noInputJob = null
        totalListenJob?.cancel()
        totalListenJob = null
    }

    private fun beginProcessingWatchdog() {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            delay(PROCESSING_TIMEOUT_MS)
            if (_state.value.phase == VoicePhase.PROCESSING) {
                if (listenMode == ListenMode.CONFIRM) {
                    handleConfirmationUnknown()
                } else {
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            rmsLevel = 0f,
                            countdownSeconds = 0,
                            manualText = it.transcript.ifBlank { it.manualText },
                            error = "语音服务没有返回结果，再说一次或手动输入",
                        )
                    }
                }
            }
        }
    }

    private fun disableOnDeviceAndReset() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        usingOnDevice = false
        disableOnDevice = true
        _state.update {
            it.copy(
                phase = if (it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
                rmsLevel = 0f,
                countdownSeconds = 0,
                awaitingConfirmation = false,
                permissionBlocked = false,
                permissionIssue = VoicePermissionIssue.NONE,
                error = null,
            )
        }
    }

    private fun micAppOpAllowed(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return true
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_RECORD_AUDIO,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_RECORD_AUDIO,
                Process.myUid(),
                context.packageName,
            )
        }
        // MODE_DEFAULT 也可能出现在部分厂商系统上；只把明确禁止的状态视为拦截。
        return mode != AppOpsManager.MODE_IGNORED && mode != AppOpsManager.MODE_ERRORED
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        speechRecognizer?.let { return it }
        val onDeviceAvailable = !disableOnDevice &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        val recognizer = runCatching {
            if (onDeviceAvailable) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also { usingOnDevice = true }
            } else {
                SpeechRecognizer.createSpeechRecognizer(context).also { usingOnDevice = false }
            }
        }.getOrElse {
            usingOnDevice = false
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } ?: return null
        recognizer.setRecognitionListener(listener)
        speechRecognizer = recognizer
        return recognizer
    }

    private fun errorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "麦克风被占用，或系统麦克风开关关着；检查后重试"
        SpeechRecognizer.ERROR_CLIENT -> "语音识别被取消了"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "没有麦克风权限"
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "语音服务网络不可用，可以手动输入"
        SpeechRecognizer.ERROR_NO_MATCH -> "没听清，再说一次吧"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "语音识别正忙，稍后再试"
        SpeechRecognizer.ERROR_SERVER -> "语音服务暂时不可用，可以手动输入"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有听到声音，再点一下试试"
        else -> "语音识别失败，可以再试一次或手动输入"
    }

    override fun onCleared() {
        cancelPrompt()
        cancelListenTimers()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        super.onCleared()
    }

    private companion object {
        const val TASK_TOTAL_MAX_MS = 45_000L
        const val CONFIRM_SLOW_WAIT_MS = 15_000L
        const val CONFIRM_REPEAT_BEFORE_SLOW = 3
        const val PROCESSING_TIMEOUT_MS = 8_000L
        const val RMS_UPDATE_INTERVAL_MS = 80L
        const val TTS_GAP_MS = 450L
    }
}
