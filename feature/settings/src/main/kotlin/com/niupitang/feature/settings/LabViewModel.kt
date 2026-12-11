package com.niupitang.feature.settings

import android.content.Context
import android.location.Geocoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.service.location.MockLocationController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

data class LabUiState(
    val settings: AppSettings = AppSettings(),
    val running: Boolean = false,
    val authorized: Boolean = false,
    val lat: Double = 39.9087,
    val lng: Double = 116.3975,
    val address: String? = null,
    val presets: List<LocationPreset> = emptyList(),
    val intervalMs: Long = 1000L,
    val searching: Boolean = false,
)

sealed interface LabEffect {
    data class Message(val text: String) : LabEffect
}

@HiltViewModel
class LabViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val presetRepository: LocationPresetRepository,
    private val mockLocation: MockLocationController,
) : ViewModel() {

    private val interval = MutableStateFlow(1000L)
    private val searching = MutableStateFlow(false)

    val state: StateFlow<LabUiState> = combine(
        settingsRepository.settings,
        mockLocation.state,
        presetRepository.observeAll(),
        interval,
        searching,
    ) { settings, location, presets, intervalMs, isSearching ->
        LabUiState(
            settings = settings,
            running = location.running,
            authorized = location.authorized,
            lat = location.lat,
            lng = location.lng,
            address = location.address,
            presets = presets,
            intervalMs = intervalMs,
            searching = isSearching,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LabUiState())

    private val _effects = Channel<LabEffect>(Channel.BUFFERED)
    val effects: Flow<LabEffect> = _effects.receiveAsFlow()

    fun setEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.update { it.copy(mockLocationEnabled = enabled) }
        if (!enabled) mockLocation.stop()
    }

    fun refreshAuthorization() {
        mockLocation.refreshAuthorization()
        if (!mockLocation.isAuthorized()) {
            viewModelScope.launch { _effects.send(LabEffect.Message("还没授权模拟位置应用，去开发者选项里选中牛皮糖")) }
        }
    }

    fun setInterval(ms: Long) {
        interval.value = ms.coerceAtLeast(500L)
    }

    fun pick(lat: Double, lng: Double, address: String? = null) {
        mockLocation.stop()
        mockLocation.applyOnce(lat, lng)
        _effects.trySend(LabEffect.Message("已定位到 ${"%.4f".format(Locale.US, lat)}, ${"%.4f".format(Locale.US, lng)}"))
        if (address != null) {
            viewModelScope.launch { _effects.send(LabEffect.Message(address)) }
        }
    }

    fun start() = viewModelScope.launch {
        val current = state.value
        if (!current.settings.mockLocationEnabled) {
            _effects.send(LabEffect.Message("先在实验室里打开模拟定位总开关"))
            return@launch
        }
        if (!mockLocation.isAuthorized()) {
            mockLocation.refreshAuthorization()
            _effects.send(LabEffect.Message("请先在开发者选项「选择模拟位置信息应用」中选择牛皮糖"))
            return@launch
        }
        mockLocation.start(current.lat, current.lng, current.address, interval.value)
        _effects.send(LabEffect.Message("模拟位置已开始，退出前记得恢复真实位置"))
    }

    fun stop() {
        mockLocation.stop()
        viewModelScope.launch { _effects.send(LabEffect.Message("已停止并清理测试 Provider")) }
    }

    fun restore() {
        mockLocation.restoreReal()
        viewModelScope.launch { _effects.send(LabEffect.Message("已恢复真实位置")) }
    }

    fun searchAddress(query: String) = viewModelScope.launch {
        val q = query.trim()
        if (q.isEmpty()) return@launch
        searching.value = true
        try {
            val results = withContext(Dispatchers.IO) {
                if (!Geocoder.isPresent()) return@withContext emptyList()
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.CHINA).getFromLocationName(q, 5).orEmpty()
            }
            if (results.isEmpty()) {
                _effects.send(LabEffect.Message("没搜到这个地点，换个关键词试试"))
            } else {
                val first = results.first()
                mockLocation.stop()
                mockLocation.applyOnce(first.latitude, first.longitude)
                _effects.send(LabEffect.Message(first.getAddressLine(0) ?: "已定位"))
            }
        } catch (t: Throwable) {
            _effects.send(LabEffect.Message("搜索失败：${t.message ?: "网络或地理编码不可用"}"))
        } finally {
            searching.value = false
        }
    }

    fun savePreset(name: String) = viewModelScope.launch {
        val current = state.value
        val trimmed = name.trim().ifEmpty { "位置 ${current.presets.size + 1}" }
        presetRepository.upsert(
            LocationPreset(
                name = trimmed,
                lat = current.lat,
                lng = current.lng,
                address = current.address,
            )
        )
        _effects.send(LabEffect.Message("已保存「$trimmed」"))
    }

    fun deletePreset(id: Long) = viewModelScope.launch {
        presetRepository.delete(id)
    }

    fun usePreset(preset: LocationPreset) {
        mockLocation.stop()
        mockLocation.applyOnce(preset.lat, preset.lng)
        viewModelScope.launch { _effects.send(LabEffect.Message("已切到「${preset.name}」")) }
    }
}
