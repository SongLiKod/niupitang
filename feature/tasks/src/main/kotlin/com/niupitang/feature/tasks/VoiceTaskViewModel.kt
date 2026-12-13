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
import com.niupitang.domain.usecase.VoiceParseResult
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
    val draft: VoiceTaskDraft? = null,
    val title: String = "",
    val error: String? = null,
    val manualText: String = "",
    val recognizerAvailable: Boolean = true,
    val permissionBlocked: Boolean = false,
    val permissionIssue: VoicePermissionIssue = VoicePermissionIssue.NONE,
)

sealed interface VoiceEffect {
    data class Saved(val title: String) : VoiceEffect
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
    private val clock: Clock,
) : ViewModel() {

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
    private var maxListenJob: Job? = null
    private var processingJob: Job? = null
    private var lastRmsUpdateAt = 0L

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() = Unit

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
            maxListenJob?.cancel()
            _state.update {
                if (it.phase == VoicePhase.LISTENING) {
                    it.copy(phase = VoicePhase.PROCESSING, rmsLevel = 0f)
                } else {
                    it
                }
            }
            if (_state.value.phase == VoicePhase.PROCESSING) beginProcessingWatchdog()
        }

        override fun onError(error: Int) {
            if (_state.value.phase !in setOf(VoicePhase.LISTENING, VoicePhase.PROCESSING)) return
            maxListenJob?.cancel()
            processingJob?.cancel()
            // 没听到完整结果，但已经识别出一部分时，先拿这部分去解析。
            if (error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            ) {
                val partial = _state.value.partialText.trim()
                if (partial.isNotBlank()) {
                    processText(partial)
                    return
                }
            }
            // 9：离线语音服务没有麦克风权限；12–14：离线模型不支持中文 /
            // 语言不可用 / 无法检查支持情况。先禁用离线识别，并自动改用系统语音服务。
            if (usingOnDevice && error in 9..14) {
                runCatching { speechRecognizer?.destroy() }
                speechRecognizer = null
                usingOnDevice = false
                disableOnDevice = true
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        rmsLevel = 0f,
                        permissionBlocked = false,
                        permissionIssue = VoicePermissionIssue.NONE,
                        error = null,
                    )
                }
                startListening()
                return
            }
            _state.update {
                val permissionBlocked = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
                it.copy(
                    phase = VoicePhase.IDLE,
                    rmsLevel = 0f,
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
            maxListenJob?.cancel()
            processingJob?.cancel()
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
                .ifBlank { _state.value.partialText.trim() }
            if (text.isBlank()) {
                _state.update {
                    it.copy(phase = VoicePhase.IDLE, rmsLevel = 0f, error = "没听清，再说一次吧")
                }
                return
            }
            processText(text)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (_state.value.phase != VoicePhase.LISTENING) return
            val text = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                .orEmpty()
            if (text.isNotBlank()) {
                _state.update { it.copy(partialText = text) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    fun startListening() {
        if (_state.value.phase in setOf(
                VoicePhase.LISTENING,
                VoicePhase.PROCESSING,
                VoicePhase.SAVING,
            )
        ) {
            return
        }
        processingJob?.cancel()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    permissionBlocked = true,
                    permissionIssue = VoicePermissionIssue.APP_PERMISSION,
                    error = "没有拿到麦克风权限。请确认给的是当前安装的牛皮糖（${context.packageName}），或去系统设置检查。",
                )
            }
            return
        }
        if (!micAppOpAllowed()) {
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    permissionBlocked = true,
                    permissionIssue = VoicePermissionIssue.APP_OP,
                    error = "系统麦克风总开关或隐私策略关掉了麦克风。打开快捷设置里的麦克风，或去系统设置允许后再试。",
                )
            }
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    recognizerAvailable = false,
                    error = "这台设备没有可用的系统语音识别，先用输入框吧",
                )
            }
            return
        }

        val recognizer = ensureRecognizer()
        if (recognizer == null) {
            _state.update {
                it.copy(
                    phase = VoicePhase.IDLE,
                    recognizerAvailable = false,
                    error = "语音识别启动失败，先用输入框吧",
                )
            }
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1_400L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 600L)
            // 只有已经创建了系统离线识别器时才要求离线；普通系统服务让它自己选在线/离线。
            if (usingOnDevice) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }

        _state.update {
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
            )
        }
        lastRmsUpdateAt = 0L
        runCatching { recognizer.startListening(intent) }
            .onSuccess {
                maxListenJob?.cancel()
                maxListenJob = viewModelScope.launch {
                    delay(MAX_LISTEN_MS)
                    if (_state.value.phase == VoicePhase.LISTENING) {
                        stopListening()
                    }
                }
            }
            .onFailure {
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        rmsLevel = 0f,
                        error = "语音识别启动失败，可以再试一次或手动输入",
                    )
                }
            }
    }

    fun stopListening() {
        if (_state.value.phase != VoicePhase.LISTENING) return
        maxListenJob?.cancel()
        runCatching { speechRecognizer?.stopListening() }
        _state.update { it.copy(phase = VoicePhase.PROCESSING, rmsLevel = 0f) }
        beginProcessingWatchdog()
    }

    fun cancelListening() {
        maxListenJob?.cancel()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        _state.update { current ->
            if (current.phase == VoicePhase.LISTENING || current.phase == VoicePhase.PROCESSING) {
                current.copy(phase = VoicePhase.IDLE, rmsLevel = 0f)
            } else {
                current
            }
        }
    }

    /**
     * App 离开前台时彻底释放麦克风，避免语音页的识别器和后台唤醒服务抢同一个麦克风。
     * 不销毁的话，用户按 Home 后识别器可能一直占着麦克风，后台唤醒会反复 ERROR_AUDIO。
     */
    fun releaseRecognizer() {
        maxListenJob?.cancel()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        usingOnDevice = false
        _state.update { current ->
            if (current.phase == VoicePhase.LISTENING || current.phase == VoicePhase.PROCESSING) {
                current.copy(phase = VoicePhase.IDLE, rmsLevel = 0f, partialText = "")
            } else {
                current.copy(rmsLevel = 0f)
            }
        }
    }

    fun onPermissionDenied() {
        maxListenJob?.cancel()
        processingJob?.cancel()
        _state.update {
            it.copy(
                phase = if (it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
                rmsLevel = 0f,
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
        processingJob?.cancel()
        _state.update {
            it.copy(phase = VoicePhase.IDLE, rmsLevel = 0f, error = message)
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
        maxListenJob?.cancel()
        processingJob?.cancel()
        cancelListening()
        _state.update {
            VoiceUiState(
                phase = VoicePhase.IDLE,
                manualText = it.manualText,
                recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(context),
            )
        }
    }

    fun confirm() {
        val draft = _state.value.draft ?: return
        if (_state.value.phase == VoicePhase.SAVING || _state.value.phase == VoicePhase.SAVED) return
        val title = _state.value.title.trim()
        if (title.isBlank()) {
            _state.update { it.copy(error = "先给这件事起个名字") }
            return
        }
        val task = draft.task.copy(title = title)
        viewModelScope.launch {
            _state.update { it.copy(phase = VoicePhase.SAVING, error = null) }
            when (val result = createTask(task)) {
                is ValidationResult.Valid -> {
                    _state.update { it.copy(phase = VoicePhase.SAVED) }
                    _effects.send(VoiceEffect.Saved(task.title))
                }
                is ValidationResult.Invalid -> {
                    _state.update {
                        it.copy(phase = VoicePhase.PREVIEW, error = result.message)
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
        maxListenJob?.cancel()
        processingJob?.cancel()
        viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = VoicePhase.PROCESSING,
                    transcript = text,
                    partialText = "",
                    rmsLevel = 0f,
                    draft = null,
                    title = "",
                    error = null,
                    permissionBlocked = false,
                    permissionIssue = VoicePermissionIssue.NONE,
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
                    _state.update {
                        it.copy(
                            phase = VoicePhase.PREVIEW,
                            transcript = text,
                            draft = result.draft,
                            title = result.draft.task.title,
                            error = null,
                        )
                    }
                }
                is VoiceParseResult.Failure -> {
                    _state.update {
                        it.copy(
                            phase = VoicePhase.IDLE,
                            transcript = text,
                            draft = null,
                            title = "",
                            error = result.message,
                        )
                    }
                }
            }
        }
    }

    private fun beginProcessingWatchdog() {
        processingJob?.cancel()
        processingJob = viewModelScope.launch {
            delay(PROCESSING_TIMEOUT_MS)
            if (_state.value.phase == VoicePhase.PROCESSING) {
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        rmsLevel = 0f,
                        error = "语音服务没有返回结果，再说一次或手动输入",
                    )
                }
            }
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
        maxListenJob?.cancel()
        processingJob?.cancel()
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        super.onCleared()
    }

    private companion object {
        const val MAX_LISTEN_MS = 15_000L
        const val PROCESSING_TIMEOUT_MS = 8_000L
        const val RMS_UPDATE_INTERVAL_MS = 80L
    }
}
