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
import com.niupitang.service.alarmcore.DailyDigestScheduler
import com.niupitang.service.alarmcore.DailyDigestSnapshot
import com.niupitang.service.location.GeoFenceManager
import com.niupitang.service.location.MockLocationController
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
    val digestPreview: DailyDigestSnapshot? = null,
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
    private val dailyDigestScheduler: DailyDigestScheduler,
    private val geoFenceManager: GeoFenceManager,
    private val mockLocation: MockLocationController,
) : ViewModel() {

    private val crashReportCount = MutableStateFlow(0)
    private val digestPreview = MutableStateFlow<DailyDigestSnapshot?>(null)

    val state: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        crashReportCount,
        digestPreview,
    ) { settings, crashCount, preview ->
        SettingsUiState(
            settings = settings,
            crashReportCount = crashCount,
            digestPreview = preview,
        )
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

    fun setDailyDigestEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.update { it.copy(dailyDigestEnabled = enabled) }
        runCatching { dailyDigestScheduler.scheduleNext() }
        if (enabled) {
            val settings = settingsRepository.current()
            _effects.send(
                SettingsEffect.Toast(
                    "每日概览已开启：%02d:%02d".format(settings.dailyDigestHour, settings.dailyDigestMinute),
                ),
            )
        } else {
            _effects.send(SettingsEffect.Toast("已关闭每日概览"))
        }
    }

    fun setDailyDigestTime(minuteOfDay: Int) = viewModelScope.launch {
        val hour = (minuteOfDay / 60).coerceIn(0, 23)
        val minute = (minuteOfDay % 60).coerceIn(0, 59)
        settingsRepository.update {
            it.copy(dailyDigestHour = hour, dailyDigestMinute = minute)
        }
        runCatching { dailyDigestScheduler.scheduleNext() }
        _effects.send(
            SettingsEffect.Toast(
                "每日概览时间已设为 %02d:%02d".format(hour, minute),
            ),
        )
    }

    fun setDailyDigestStrength(level: StrengthLevel) = viewModelScope.launch {
        settingsRepository.update { it.copy(dailyDigestStrength = level) }
        _effects.send(SettingsEffect.Toast("每日概览提示级别：${level.label}"))
    }

    fun showDailyDigestNow() = viewModelScope.launch {
        runCatching { dailyDigestScheduler.showNow() }
            .onSuccess { snapshot ->
                // App 在前台时系统会压低横幅/全屏提示，所以同时用应用内卡片立即可见。
                digestPreview.value = snapshot
            }
            .onFailure { _effects.send(SettingsEffect.Toast("生成今日概览失败")) }
    }

    fun dismissDigestPreview() {
        digestPreview.value = null
    }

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
            runCatching { geoFenceManager.syncAll() }
            if (!settingsRepository.current().mockLocationEnabled) {
                runCatching { mockLocation.stop() }
            }
            val parts = buildList {
                add("${summary.tasks} 个任务")
                add("${summary.logs} 条记录")
                if (summary.locationPresets > 0) add("${summary.locationPresets} 个地点")
                if (summary.geoReminders > 0) add("${summary.geoReminders} 条位置提醒")
                if (summary.settingsRestored) add("配置")
            }
            _effects.send(SettingsEffect.Toast("已导入 ${parts.joinToString("、")}"))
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
