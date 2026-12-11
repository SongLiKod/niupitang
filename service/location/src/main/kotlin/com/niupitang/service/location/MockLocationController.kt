package com.niupitang.service.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class MockLocationState(
    val running: Boolean = false,
    val authorized: Boolean = false,
    val lat: Double = 39.9087,
    val lng: Double = 116.3975,
    val address: String? = null,
)

/** 仅在实验室开启时使用；不内置任何反检测逻辑，退出时必须清理测试 Provider。 */
@Singleton
class MockLocationController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val _state = MutableStateFlow(MockLocationState(authorized = isAuthorized()))
    val state: StateFlow<MockLocationState> = _state.asStateFlow()

    fun isAuthorized(): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } else {
            @Suppress("DEPRECATION")
            android.provider.Settings.Secure.getInt(
                context.contentResolver,
                android.provider.Settings.Secure.ALLOW_MOCK_LOCATION,
                0,
            ) == 1
        }
    }.getOrDefault(false)

    fun refreshAuthorization() {
        _state.value = _state.value.copy(authorized = isAuthorized())
    }

    @SuppressLint("MissingPermission")
    fun start(lat: Double, lng: Double, address: String? = null, intervalMs: Long = 1000L) {
        _state.value = _state.value.copy(running = true, lat = lat, lng = lng, address = address, authorized = isAuthorized())
        MockLocationService.start(context, lat, lng, intervalMs)
    }

    fun stop() {
        _state.value = _state.value.copy(running = false)
        MockLocationService.stop(context)
        restoreReal()
    }

    @SuppressLint("MissingPermission")
    fun applyOnce(lat: Double, lng: Double) {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        providers.forEach { provider ->
            runCatching {
                ensureProvider(provider)
                val location = Location(provider).apply {
                    latitude = lat
                    longitude = lng
                    accuracy = 5f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                }
                manager.setTestProviderLocation(provider, location)
            }
        }
        _state.value = _state.value.copy(lat = lat, lng = lng)
    }

    @SuppressLint("MissingPermission")
    fun restoreReal() {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        providers.forEach { provider ->
            runCatching {
                manager.setTestProviderEnabled(provider, false)
                manager.removeTestProvider(provider)
            }
        }
    }

    @SuppressLint("MissingPermission", "WrongConstant")
    private fun ensureProvider(provider: String) {
        val existing = runCatching { manager.getProvider(provider) }.getOrNull()
        if (existing == null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                manager.addTestProvider(
                    provider,
                    ProviderProperties.Builder()
                        .setHasAltitudeSupport(true)
                        .setHasSpeedSupport(true)
                        .setHasBearingSupport(true)
                        .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                        .setAccuracy(ProviderProperties.ACCURACY_FINE)
                        .build(),
                )
            } else {
                @Suppress("DEPRECATION")
                manager.addTestProvider(provider, false, false, false, false, true, true, true, 3, 1)
            }
        }
        manager.setTestProviderEnabled(provider, true)
    }
}
