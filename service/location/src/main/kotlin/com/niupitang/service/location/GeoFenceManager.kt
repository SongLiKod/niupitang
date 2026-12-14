package com.niupitang.service.location

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.niupitang.core.common.AppLogger
import com.niupitang.domain.model.GeoReminderRepository
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.domain.model.LocationPresetRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 用系统 LocationManager 的 proximity alert 做本地地理围栏。
 *
 * 不依赖 Google Play Services，适合无 GMS 的国产 ROM；但后台定位仍受系统
 * 和厂商省电策略限制，需要在权限自检里允许「始终」定位。
 */
@Singleton
class GeoFenceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reminderRepository: GeoReminderRepository,
    private val presetRepository: LocationPresetRepository,
    private val logger: AppLogger,
) {
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val prefs = context.getSharedPreferences("geo_fence", Context.MODE_PRIVATE)

    suspend fun syncAll() = withContext(Dispatchers.IO) {
        val manager = locationManager ?: return@withContext
        if (!hasLocationPermission()) {
            clearRegistered(manager)
            return@withContext
        }
        clearRegistered(manager)
        val reminders = runCatching { reminderRepository.getAll() }.getOrDefault(emptyList())
        val presets = runCatching { presetRepository.getAll() }.getOrDefault(emptyList()).associateBy { it.id }
        val ids = mutableSetOf<String>()
        reminders.filter { it.enabled }.forEach { reminder ->
            val preset = presets[reminder.presetId] ?: return@forEach
            val pi = pendingIntent(reminder.id)
            runCatching {
                @Suppress("DEPRECATION")
                manager.addProximityAlert(
                    preset.lat,
                    preset.lng,
                    reminder.radiusMeters.toFloat(),
                    -1L,
                    pi,
                )
                ids += reminder.id.toString()
            }.onFailure { logger.w(TAG, "add proximity alert failed for ${reminder.id}", it) }
        }
        prefs.edit().putStringSet(KEY_REGISTERED, ids).apply()
    }

    private fun clearRegistered(manager: LocationManager) {
        val ids = prefs.getStringSet(KEY_REGISTERED, emptySet()).orEmpty()
        ids.forEach { raw ->
            raw.toLongOrNull()?.let { id ->
                runCatching {
                    @Suppress("DEPRECATION")
                    manager.removeProximityAlert(pendingIntent(id))
                }
            }
        }
        prefs.edit().remove(KEY_REGISTERED).apply()
    }

    private fun pendingIntent(id: Long): PendingIntent {
        val intent = Intent(context, GeoFenceReceiver::class.java)
            .putExtra(GeoFenceReceiver.EXTRA_REMINDER_ID, id)
        return PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
    }

    private fun hasLocationPermission(): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val TAG = "GeoFenceManager"
        private const val KEY_REGISTERED = "registered_ids"
    }
}
