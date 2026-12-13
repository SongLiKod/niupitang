package com.niupitang.feature.tasks

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Process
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
import kotlinx.coroutines.channels.Channel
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

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) = Unit

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update {
                if (it.phase == VoicePhase.LISTENING) {
                    it.copy(phase = VoicePhase.PROCESSING)
                } else {
                    it
                }
            }
        }

        override fun onError(error: Int) {
            if (_state.value.phase !in setOf(VoicePhase.LISTENING, VoicePhase.PROCESSING)) return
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
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                .orEmpty()
            if (text.isBlank()) {
                _state.update {
                    it.copy(phase = VoicePhase.IDLE, error = "没听清，再说一次吧")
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
                draft = null,
                title = "",
                error = null,
                permissionBlocked = false,
                permissionIssue = VoicePermissionIssue.NONE,
            )
        }
        runCatching { recognizer.startListening(intent) }
            .onFailure {
                _state.update {
                    it.copy(
                        phase = VoicePhase.IDLE,
                        error = "语音识别启动失败，可以再试一次或手动输入",
                    )
                }
            }
    }

    fun stopListening() {
        if (_state.value.phase != VoicePhase.LISTENING) return
        runCatching { speechRecognizer?.stopListening() }
        _state.update { it.copy(phase = VoicePhase.PROCESSING) }
    }

    fun cancelListening() {
        runCatching { speechRecognizer?.cancel() }
        _state.update { current ->
            if (current.phase == VoicePhase.LISTENING || current.phase == VoicePhase.PROCESSING) {
                current.copy(phase = VoicePhase.IDLE)
            } else {
                current
            }
        }
    }

    fun onPermissionDenied() {
        _state.update {
            it.copy(
                phase = if (it.draft != null) VoicePhase.PREVIEW else VoicePhase.IDLE,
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

    fun consumeWakeLaunch(): VoiceWakeLaunch? = voiceWakeLaunchStore.consume()

    fun onExternalSpeechResult(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            _state.update {
                it.copy(phase = VoicePhase.IDLE, error = "系统语音没有返回内容，可以手动输入")
            }
            return
        }
        processText(trimmed)
    }

    fun onExternalSpeechError(message: String) {
        _state.update {
            it.copy(phase = VoicePhase.IDLE, error = message)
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
        viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = VoicePhase.PROCESSING,
                    transcript = text,
                    partialText = "",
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
        runCatching { speechRecognizer?.cancel() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        super.onCleared()
    }
}
