package com.niupitang.feature.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.GeoReminder
import com.niupitang.domain.model.GeoReminderRepository
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.service.location.GeoFenceManager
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.resume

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
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
        // 先用缓存位置；很多设备刚开机没有 last known，再主动请求一次单次定位。
        val cached = providers
            .mapNotNull { provider -> runCatching { locationManager?.getLastKnownLocation(provider) }.getOrNull() }
            .maxByOrNull { it.time }
        val freshCached = cached?.takeIf {
            System.currentTimeMillis() - it.time < 24 * 60 * 60 * 1000L
        }
        val best = freshCached ?: currentLocation(locationManager)
        if (best == null) {
            _effects.send(GeoReminderEffect.Message("暂时拿不到当前位置；先到户外或稍后再试"))
            return@launch
        }
        presetRepository.upsert(
            LocationPreset(
                name = cleanName,
                lat = best.latitude,
                lng = best.longitude,
                updatedAt = Instant.now(),
            ),
        )
        _effects.send(GeoReminderEffect.Message("已保存地点「$cleanName」"))
    }

    private suspend fun currentLocation(manager: LocationManager?): Location? {
        if (manager == null) return null
        val provider = when {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> return null
        }
        return withTimeoutOrNull(10_000L) {
            suspendCancellableCoroutine { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val signal = CancellationSignal()
                    cont.invokeOnCancellation { signal.cancel() }
                    runCatching {
                        manager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                            if (cont.isActive) cont.resume(location)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                        override fun onProviderEnabled(provider: String) = Unit

                        override fun onProviderDisabled(provider: String) = Unit
                    }
                    runCatching {
                        @Suppress("DEPRECATION")
                        manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                    cont.invokeOnCancellation {
                        @Suppress("DEPRECATION")
                        manager.removeUpdates(listener)
                    }
                }
            }
        }
    }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
