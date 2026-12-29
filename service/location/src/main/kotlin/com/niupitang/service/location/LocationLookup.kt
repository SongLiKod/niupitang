package com.niupitang.service.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 读取设备真实位置与反向地理编码的统一入口。
 * 保存当前位置必须先请求实时定位，只有实时定位失败时才接受 2 分钟内的缓存，
 * 避免系统 last known 停留在几小时前的旧地点导致保存出相同经纬度。
 */
@Singleton
class LocationLookup @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @SuppressLint("MissingPermission")
    suspend fun currentLocation(): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return null
        return requestFreshLocation(manager) ?: recentCachedLocation(manager)
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.CHINA).getFromLocation(lat, lng, 1).orEmpty()
        }.getOrNull()?.firstOrNull()?.let(::formatAddress)
    }

    suspend fun searchPlaces(query: String, limit: Int = 5): List<Address> = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext emptyList()
        runCatching {
            @Suppress("DEPRECATION")
            Geocoder(context, Locale.CHINA).getFromLocationName(query, limit).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun formatAddress(address: Address): String? {
        address.getAddressLine(0)?.takeIf { it.isNotBlank() }?.let { return it }
        val parts = listOfNotNull(
            address.adminArea,
            address.locality,
            address.subLocality,
            address.thoroughfare,
            address.featureName,
        ).filter { it.isNotBlank() }.distinct()
        return parts.joinToString("").takeIf { it.isNotBlank() }
    }

    private suspend fun requestFreshLocation(manager: LocationManager): Location? {
        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
        ).filter { provider -> runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false) }
        if (providers.isEmpty()) return null
        return withTimeoutOrNull(12_000L) {
            val result = CompletableDeferred<Location>()
            val signals = mutableListOf<CancellationSignal>()
            val listeners = mutableListOf<Pair<String, LocationListener>>()
            var started = 0
            try {
                providers.forEach { provider ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val signal = CancellationSignal()
                        signals += signal
                        runCatching {
                            manager.getCurrentLocation(provider, signal, context.mainExecutor) { location ->
                                if (location != null) result.complete(location)
                            }
                        }.onSuccess { started += 1 }
                    } else {
                        val listener = object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                result.complete(location)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

                            override fun onProviderEnabled(provider: String) = Unit

                            override fun onProviderDisabled(provider: String) = Unit
                        }
                        listeners += provider to listener
                        runCatching {
                            @Suppress("DEPRECATION")
                            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
                        }.onSuccess { started += 1 }
                    }
                }
                if (started == 0) return@withTimeoutOrNull null
                result.await()
            } finally {
                signals.forEach { it.cancel() }
                listeners.forEach { (_, listener) ->
                    runCatching { manager.removeUpdates(listener) }
                }
            }
        }
    }

    private fun recentCachedLocation(manager: LocationManager): Location? {
        val now = System.currentTimeMillis()
        return listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
        )
            .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
            .filter { location ->
                val age = now - location.time
                age in 0..120_000L
            }
            .maxByOrNull { it.time }
    }
}
