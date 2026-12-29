package com.niupitang.domain.model

import java.time.Instant
import java.util.Locale

data class LocationPreset(
    val id: Long = 0L,
    val name: String,
    val lat: Double,
    val lng: Double,
    val address: String? = null,
    val updatedAt: Instant = Instant.now(),
)

/** 地点详情优先展示地址；拿不到地理编码时退回经纬度。 */
fun LocationPreset.locationDetailText(): String =
    address?.takeIf { it.isNotBlank() }
        ?: String.format(Locale.US, "%.6f, %.6f", lat, lng)

/** 任务卡片/详情统一展示「名称 · 地址」，避免只看到“位置1”却不知道在哪。 */
fun LocationPreset.locationLabel(): String = "$name · ${locationDetailText()}"

data class InstalledApp(
    val packageName: String,
    val label: String,
    val primaryDeeplink: String? = null,
)
