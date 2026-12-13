package com.niupitang.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.core.common.VoiceWakePhrase
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.AppLinkConfigRepository
import com.niupitang.domain.model.BackupRepository
import com.niupitang.domain.model.CrashReportRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.usecase.DowngradeAllUseCase
import com.niupitang.domain.usecase.RescheduleAllUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val appLinkVersion: Int = 0,
    val busy: Boolean = false,
    val crashReportCount: Int = 0,
)

sealed interface SettingsEffect {
    data class Toast(val text: String) : SettingsEffect
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val backupRepository: BackupRepository,
    private val appLinkConfigRepository: AppLinkConfigRepository,
    private val crashReportRepository: CrashReportRepository,
    private val downgradeAll: DowngradeAllUseCase,
    private val rescheduleAll: RescheduleAllUseCase,
) : ViewModel() {

    private val crashReportCount = MutableStateFlow(0)

    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        crashReportCount,
    ) { settings, crashCount ->
        SettingsUiState(settings = settings, crashReportCount = crashCount)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    init {
        refreshCrashReports()
    }

    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects: Flow<SettingsEffect> = _effects.receiveAsFlow()

    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        settingsRepository.update(transform)
    }

    fun setTheme(themeId: ThemeId) = update { it.copy(themeId = themeId) }

    fun setVoiceWakeEnabled(enabled: Boolean) = update { it.copy(voiceWakeEnabled = enabled) }

    fun setVoiceWakePhrase(value: String) = viewModelScope.launch {
        val normalized = VoiceWakePhrase.normalizePhrase(value)
        if (!VoiceWakePhrase.isValidPhrase(normalized)) {
            _effects.send(
                SettingsEffect.Toast(
                    "唤醒词需要 ${VoiceWakePhrase.MIN_PHRASE_LENGTH}–" +
                        "${VoiceWakePhrase.MAX_PHRASE_LENGTH} 个字",
                ),
            )
            return@launch
        }
        settingsRepository.update { it.copy(voiceWakePhrase = normalized) }
        _effects.send(SettingsEffect.Toast("唤醒词已改为「$normalized」"))
    }

    fun downgradeAllTasks() = viewModelScope.launch {
        downgradeAll()
        _effects.send(SettingsEffect.Toast("都降为粘手了，世界安静一点。"))
    }

    fun exportJson(uri: Uri) = viewModelScope.launch {
        runCatching {
            val text = backupRepository.exportJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            _effects.send(SettingsEffect.Toast("已导出 JSON 备份"))
        }.onFailure { _effects.send(SettingsEffect.Toast("导出失败：${it.message ?: "无法写入"}")) }
    }

    fun importJson(uri: Uri) = viewModelScope.launch {
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("读不到文件")
            val summary = backupRepository.importJson(text)
            rescheduleAll()
            _effects.send(SettingsEffect.Toast("导入 ${summary.tasks} 个任务、${summary.logs} 条记录"))
        }.onFailure { _effects.send(SettingsEffect.Toast("导入失败：${it.message ?: "格式不对"}")) }
    }

    fun exportDiagnostics(uri: Uri) = viewModelScope.launch {
        runCatching {
            val text = backupRepository.exportDiagnostics()
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
            _effects.send(SettingsEffect.Toast("诊断信息已导出，可直接发给开发者"))
        }.onFailure { _effects.send(SettingsEffect.Toast("导出失败：${it.message ?: "无法写入"}")) }
    }

    fun refreshAppLinks() = viewModelScope.launch {
        val ok = appLinkConfigRepository.refresh()
        _effects.send(SettingsEffect.Toast(if (ok) "应用配置包已更新" else "没有更新，或没填配置地址"))
    }

    fun refreshCrashReports() = viewModelScope.launch {
        crashReportCount.value = runCatching { crashReportRepository.reports().size }.getOrDefault(0)
    }

    fun clearCrashReports() = viewModelScope.launch {
        runCatching { crashReportRepository.clear() }
        crashReportCount.value = 0
        _effects.send(SettingsEffect.Toast("本地崩溃记录已清除"))
    }

    fun setDefaultStrength(level: StrengthLevel) = update { it.copy(defaultStrength = level) }
}
