package com.niupitang.feature.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.GeoReminder
import com.niupitang.domain.model.GeoReminderRepository
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.service.location.GeoFenceManager
import com.niupitang.service.location.LocationLookup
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
import java.time.Instant
import javax.inject.Inject

data class GeoReminderUiState(
    val reminders: List<GeoReminder> = emptyList(),
    val presets: List<LocationPreset> = emptyList(),
    val fineLocationGranted: Boolean = false,
    val backgroundLocationGranted: Boolean = false,
)

sealed interface GeoReminderEffect {
    data class Message(val text: String) : GeoReminderEffect
}

@HiltViewModel
class GeoReminderViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderRepository: GeoReminderRepository,
    private val presetRepository: LocationPresetRepository,
    private val geoFenceManager: GeoFenceManager,
    private val locationLookup: LocationLookup,
) : ViewModel() {

    private val permissionTick = MutableStateFlow(0)

    val state: StateFlow<GeoReminderUiState> = combine(
        reminderRepository.observeAll(),
        presetRepository.observeAll(),
        permissionTick,
    ) { reminders, presets, _ ->
        GeoReminderUiState(
            reminders = reminders,
            presets = presets,
            fineLocationGranted = granted(Manifest.permission.ACCESS_FINE_LOCATION),
            backgroundLocationGranted = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q ||
                granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GeoReminderUiState())

    private val _effects = Channel<GeoReminderEffect>(Channel.BUFFERED)
    val effects: Flow<GeoReminderEffect> = _effects.receiveAsFlow()

    fun refreshPermissions() {
        permissionTick.value += 1
        // 用户可能刚从系统设置回来，把「始终允许」补上；重新注册一次围栏。
        if (granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            viewModelScope.launch { runCatching { geoFenceManager.syncAll() } }
        }
    }

    fun save(
        title: String,
        presetId: Long,
        trigger: GeoTrigger,
        radiusMeters: Int,
    ) = viewModelScope.launch {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            _effects.send(GeoReminderEffect.Message("先写一句要提醒什么"))
            return@launch
        }
        val preset = state.value.presets.firstOrNull { it.id == presetId } ?: run {
            _effects.send(GeoReminderEffect.Message("先选择一个地点"))
            return@launch
        }
        reminderRepository.upsert(
            GeoReminder(
                title = cleanTitle,
                presetId = preset.id,
                trigger = trigger,
                radiusMeters = radiusMeters,
                enabled = true,
                createdAt = Instant.now(),
                updatedAt = Instant.now(),
            ),
        )
        geoFenceManager.syncAll()
        _effects.send(GeoReminderEffect.Message("已保存位置提醒：${preset.name}"))
    }

    fun toggle(reminder: GeoReminder, enabled: Boolean) = viewModelScope.launch {
        reminderRepository.upsert(reminder.copy(enabled = enabled, updatedAt = Instant.now()))
        geoFenceManager.syncAll()
    }

    fun delete(reminder: GeoReminder) = viewModelScope.launch {
        reminderRepository.delete(reminder.id)
        geoFenceManager.syncAll()
        _effects.send(GeoReminderEffect.Message("已删除「${reminder.title}」"))
    }

    /** 保存当前位置为一个地点，随后就能在位置提醒里选择它。 */
    fun saveCurrentPlace(name: String) = viewModelScope.launch {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _effects.send(GeoReminderEffect.Message("先给地点起个名字"))
            return@launch
        }
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            _effects.send(GeoReminderEffect.Message("先允许定位权限"))
            return@launch
        }
        val best = locationLookup.currentLocation()
        if (best == null) {
            _effects.send(GeoReminderEffect.Message("暂时拿不到当前位置；请确认系统定位已开启，到窗边或稍后再试"))
            return@launch
        }
        val address = locationLookup.reverseGeocode(best.latitude, best.longitude)
        presetRepository.upsert(
            LocationPreset(
                name = cleanName,
                lat = best.latitude,
                lng = best.longitude,
                address = address,
                updatedAt = Instant.now(),
            ),
        )
        _effects.send(GeoReminderEffect.Message("已保存地点「$cleanName」"))
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
