package com.niupitang.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.service.location.LocationLookup
import com.niupitang.service.location.MockLocationController
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.Locale
import javax.inject.Inject

data class LabUiState(
    val settings: AppSettings = AppSettings(),
    val running: Boolean = false,
    val authorized: Boolean = false,
    val lat: Double = 39.9087,
    val lng: Double = 116.3975,
    val address: String? = null,
    val located: Boolean = false,
    val selectedPresetId: Long? = null,
    val presets: List<LocationPreset> = emptyList(),
    val intervalMs: Long = 1000L,
    val searching: Boolean = false,
)

sealed interface LabEffect {
    data class Message(val text: String) : LabEffect
}

data class PlaceCandidate(
    val name: String?,
    val address: String,
    val lat: Double,
    val lng: Double,
)

data class PlaceSearchState(
    val searching: Boolean = false,
    val results: List<PlaceCandidate> = emptyList(),
    val message: String? = null,
)

@HiltViewModel
class LabViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val presetRepository: LocationPresetRepository,
    private val mockLocation: MockLocationController,
    private val locationLookup: LocationLookup,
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
            located = location.located,
            selectedPresetId = location.selectedPresetId,
            presets = presets,
            intervalMs = intervalMs,
            searching = isSearching,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LabUiState())

    private val _effects = Channel<LabEffect>(Channel.BUFFERED)
    val effects: Flow<LabEffect> = _effects.receiveAsFlow()

    private val _placeSearch = MutableStateFlow(PlaceSearchState())
    val placeSearch: StateFlow<PlaceSearchState> = _placeSearch.asStateFlow()

    private val _locating = MutableStateFlow(false)
    val locating: StateFlow<Boolean> = _locating.asStateFlow()

    init {
        // 旧版保存的地点只有经纬度，进入实验室时补一次位置名称。
        viewModelScope.launch {
            val missing = runCatching { presetRepository.observeAll().first() }
                .getOrDefault(emptyList())
                .filter { it.address.isNullOrBlank() }
            missing.forEach { preset ->
                val address = locationLookup.reverseGeocode(preset.lat, preset.lng) ?: return@forEach
                runCatching {
                    presetRepository.upsert(preset.copy(address = address, updatedAt = Instant.now()))
                }
            }
        }
    }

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
        mockLocation.setPickedLocation(lat, lng, address)
        _effects.trySend(LabEffect.Message("已定位到 ${"%.4f".format(Locale.US, lat)}, ${"%.4f".format(Locale.US, lng)}"))
        if (address != null) {
            viewModelScope.launch { _effects.send(LabEffect.Message(address)) }
        } else {
            viewModelScope.launch {
                val resolved = locationLookup.reverseGeocode(lat, lng) ?: return@launch
                val current = mockLocation.state.value
                if (current.lat == lat && current.lng == lng) {
                    mockLocation.setAddress(resolved)
                }
            }
        }
    }

    /** 获取手机真实当前位置，作为模拟定位的起点；默认的占位坐标不会被当作用户位置。 */
    fun locateReal() = viewModelScope.launch {
        if (_locating.value) return@launch
        _locating.value = true
        try {
            val location = locationLookup.currentLocation()
            if (location == null) {
                _effects.send(LabEffect.Message("暂时拿不到当前位置；请确认系统定位已开启，到窗边或稍后再试"))
                return@launch
            }
            val address = locationLookup.reverseGeocode(location.latitude, location.longitude)
            mockLocation.stop()
            mockLocation.setPickedLocation(location.latitude, location.longitude, address)
            _effects.send(LabEffect.Message("已获取当前位置"))
        } finally {
            _locating.value = false
        }
    }

    fun start() = viewModelScope.launch {
        val current = state.value
        if (!current.located) {
            _effects.send(LabEffect.Message("先在地图上选点、搜索地点，或点「获取真实当前位置」"))
            return@launch
        }
        if (!current.settings.mockLocationEnabled) {
            _effects.send(LabEffect.Message("先在实验室里打开模拟定位总开关"))
            return@launch
        }
        if (!mockLocation.isAuthorized()) {
            mockLocation.refreshAuthorization()
            _effects.send(LabEffect.Message("请先在开发者选项「选择模拟位置信息应用」中选择牛皮糖"))
            return@launch
        }
        mockLocation.refreshAuthorization()
        mockLocation.start(current.lat, current.lng, current.address, interval.value)
            .onSuccess { _effects.send(LabEffect.Message("模拟位置已开始，退出前记得恢复真实位置")) }
            .onFailure { error ->
                _effects.send(LabEffect.Message(error.message ?: "开启模拟位置失败"))
            }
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
            val results = locationLookup.searchPlaces(q, 5)
            if (results.isEmpty()) {
                _effects.send(LabEffect.Message("没搜到这个地点，换个关键词试试"))
            } else {
                val first = results.first()
                val address = locationLookup.formatAddress(first)
                mockLocation.stop()
                mockLocation.setPickedLocation(first.latitude, first.longitude, address)
                _effects.send(LabEffect.Message(address ?: "已定位"))
            }
        } catch (t: Throwable) {
            _effects.send(LabEffect.Message("搜索失败：${t.message ?: "网络或地理编码不可用"}"))
        } finally {
            searching.value = false
        }
    }

    fun searchPlace(query: String) = viewModelScope.launch {
        val q = query.trim()
        if (q.isEmpty()) {
            _placeSearch.value = PlaceSearchState(message = "先输入要搜索的地点")
            return@launch
        }
        _placeSearch.value = PlaceSearchState(searching = true)
        try {
            val results = locationLookup.searchPlaces(q, 5)
            val candidates = results.mapNotNull { item ->
                val address = locationLookup.formatAddress(item) ?: return@mapNotNull null
                PlaceCandidate(
                    name = listOfNotNull(item.featureName, item.thoroughfare, item.locality, item.subLocality)
                        .firstOrNull { it.isNotBlank() },
                    address = address,
                    lat = item.latitude,
                    lng = item.longitude,
                )
            }
            _placeSearch.value = if (candidates.isEmpty()) {
                PlaceSearchState(message = "没搜到这个地点，换个关键词试试")
            } else {
                PlaceSearchState(results = candidates)
            }
        } catch (t: Throwable) {
            _placeSearch.value = PlaceSearchState(message = "搜索失败：${t.message ?: "网络或地理编码不可用"}")
        }
    }

    fun clearPlaceSearch() {
        _placeSearch.value = PlaceSearchState()
    }

    /** 直接添加一个搜索选中或手输经纬度的地点，不改变当前模拟位置。 */
    fun addPreset(name: String, address: String?, lat: Double, lng: Double) = viewModelScope.launch {
        val trimmed = name.trim().ifEmpty {
            address?.take(16)?.takeIf { it.isNotBlank() } ?: "位置 ${state.value.presets.size + 1}"
        }
        val preset = LocationPreset(
            name = trimmed,
            lat = lat,
            lng = lng,
            address = address?.takeIf { it.isNotBlank() },
        )
        val savedId = presetRepository.upsert(preset)
        _effects.send(LabEffect.Message("已保存「$trimmed」"))
        if (preset.address == null) {
            val resolved = locationLookup.reverseGeocode(lat, lng) ?: return@launch
            val stillExists = runCatching { presetRepository.getAll().any { it.id == savedId } }
                .getOrDefault(false)
            if (stillExists) {
                runCatching {
                    presetRepository.upsert(
                        preset.copy(id = savedId, address = resolved, updatedAt = Instant.now()),
                    )
                }
            }
        }
    }

    fun savePreset(name: String) = viewModelScope.launch {
        val location = mockLocation.state.value
        if (!location.located) {
            _effects.send(LabEffect.Message("当前还没有位置：先在地图上选点、搜索地点，或点「获取真实当前位置」"))
            return@launch
        }
        val trimmed = name.trim().ifEmpty { "位置 ${state.value.presets.size + 1}" }
        val address = location.address?.takeIf { it.isNotBlank() }
            ?: locationLookup.reverseGeocode(location.lat, location.lng)
        if (address != location.address && !address.isNullOrBlank()) {
            mockLocation.setAddress(address)
        }
        presetRepository.upsert(
            LocationPreset(
                name = trimmed,
                lat = location.lat,
                lng = location.lng,
                address = address,
            )
        )
        _effects.send(LabEffect.Message("已保存「$trimmed」"))
    }

    fun deletePreset(id: Long) = viewModelScope.launch {
        presetRepository.delete(id)
    }

    fun usePreset(preset: LocationPreset) {
        val wasRunning = mockLocation.state.value.running
        mockLocation.stop()
        mockLocation.setPickedLocation(preset.lat, preset.lng, preset.address, presetId = preset.id)
        if (wasRunning) {
            mockLocation.start(preset.lat, preset.lng, preset.address, interval.value)
                .onFailure { error ->
                    _effects.trySend(LabEffect.Message("已切到「${preset.name}」，但重新开始模拟失败：${error.message ?: "未知错误"}"))
                }
        }
        _effects.trySend(
            LabEffect.Message(
                if (wasRunning && mockLocation.state.value.running) {
                    "已切到「${preset.name}」并继续模拟"
                } else if (!mockLocation.state.value.running) {
                    "已切到「${preset.name}」，点「开始模拟」生效"
                } else {
                    "已切到「${preset.name}」"
                },
            ),
        )
        viewModelScope.launch {
            if (preset.address.isNullOrBlank()) {
                val resolved = locationLookup.reverseGeocode(preset.lat, preset.lng)
                if (resolved != null) {
                    val current = mockLocation.state.value
                    if (current.lat == preset.lat && current.lng == preset.lng) {
                        mockLocation.setAddress(resolved)
                    }
                    runCatching {
                        presetRepository.upsert(preset.copy(address = resolved, updatedAt = Instant.now()))
                    }
                }
            }
        }
    }
}