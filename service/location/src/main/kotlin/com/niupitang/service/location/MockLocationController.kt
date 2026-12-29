package com.niupitang.service.location

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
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
    /** 是否已经选过模拟点或获取过真实位置；默认的北京坐标只是占位，不当作当前位置。 */
    val located: Boolean = false,
    /** 当前选中的常用地点 id；手动选点/搜索/获取真实位置时清空。 */
    val selectedPresetId: Long? = null,
)

/** 仅在实验室开启时使用；不内置任何反检测逻辑，退出时必须清理测试 Provider。 */
@Singleton
class MockLocationController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val mockedProviders = mutableSetOf<String>()
    private val _state = MutableStateFlow(MockLocationState(authorized = isAuthorized()))
    val state: StateFlow<MockLocationState> = _state.asStateFlow()

    /**
     * 是否真的被系统选为「模拟位置信息应用」。
     * 之前判断 GPS 开关是否打开是错的：任何手机 GPS 开着都会显示已授权，
     * 但真正写入测试位置时会被系统静默拒绝，导致配置看似成功、实际位置不变。
     */
    fun isAuthorized(): Boolean = runCatching {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_MOCK_LOCATION,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)

    fun refreshAuthorization() {
        _state.value = _state.value.copy(authorized = isAuthorized())
    }

    @SuppressLint("MissingPermission")
    fun start(lat: Double, lng: Double, address: String? = null, intervalMs: Long = 1000L): Result<Unit> {
        if (!isAuthorized()) {
            refreshAuthorization()
            return Result.failure(IllegalStateException("请先在开发者选项「选择模拟位置信息应用」中选择牛皮糖"))
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return Result.failure(IllegalStateException("先允许定位权限，模拟位置服务才能运行"))
        }
        // 先同步写入一次，立刻验证系统是否真的接受模拟位置；失败就明确报错，不再假装已开始。
        val applyError = applyLocation(lat, lng)
        if (applyError != null) {
            restoreReal()
            refreshAuthorization()
            return Result.failure(
                IllegalStateException(
                    "系统拒绝写入模拟位置：${applyError.message ?: "请确认已选中牛皮糖作为模拟位置应用"}",
                ),
            )
        }
        _state.value = _state.value.copy(
            running = true,
            lat = lat,
            lng = lng,
            address = address,
            located = true,
            authorized = true,
        )
        if (!MockLocationService.start(context, lat, lng, intervalMs)) {
            restoreReal()
            _state.value = _state.value.copy(running = false)
            return Result.failure(IllegalStateException("无法启动模拟位置服务，请检查通知权限与系统限制"))
        }
        return Result.success(Unit)
    }

    fun stop() {
        _state.value = _state.value.copy(running = false)
        MockLocationService.stop(context)
        restoreReal()
    }

    /** 手动选点/搜索地点后只更新界面坐标与地址；真正写入系统定位要等点「开始模拟」。 */
    fun setPickedLocation(lat: Double, lng: Double, address: String?, presetId: Long? = null) {
        _state.value = _state.value.copy(
            lat = lat,
            lng = lng,
            address = address,
            located = true,
            selectedPresetId = presetId,
        )
    }

    fun setAddress(address: String?) {
        _state.value = _state.value.copy(address = address)
    }

    fun applyOnce(lat: Double, lng: Double): Boolean {
        val error = applyLocation(lat, lng)
        _state.value = _state.value.copy(lat = lat, lng = lng)
        return error == null
    }

    private fun applyLocation(lat: Double, lng: Double): Throwable? {
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        var firstError: Throwable? = null
        var successCount = 0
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
            }.onSuccess {
                successCount += 1
            }.onFailure { error ->
                if (firstError == null) firstError = error
            }
        }
        return if (successCount > 0) null else firstError ?: IllegalStateException("没有可用的定位 Provider")
    }

    /** 后台循环写入失败时停止服务，避免界面一直显示运行中但实际位置没变。 */
    fun markServiceStopped() {
        _state.value = _state.value.copy(running = false)
    }

    @SuppressLint("MissingPermission")
    fun restoreReal() {
        val providers = mockedProviders.toList().ifEmpty {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        }
        providers.forEach { provider ->
            runCatching { manager.setTestProviderEnabled(provider, false) }
            runCatching { manager.removeTestProvider(provider) }
        }
        mockedProviders.clear()
    }

    @SuppressLint("MissingPermission", "WrongConstant")
    private fun ensureProvider(provider: String) {
        // addTestProvider 会把已有 Provider 替换成 MockProvider；不调用它的话
        // setTestProviderEnabled 会抛 "provider is not a test provider"。
        if (provider !in mockedProviders) {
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
            mockedProviders += provider
        }
        manager.setTestProviderEnabled(provider, true)
    }
}
