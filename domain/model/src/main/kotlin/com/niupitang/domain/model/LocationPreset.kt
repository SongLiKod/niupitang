package com.niupitang.domain.model

import java.time.Instant

data class LocationPreset(
    val id: Long = 0L,
    val name: String,
    val lat: Double,
    val lng: Double,
    val address: String? = null,
    val updatedAt: Instant = Instant.now(),
)

data class InstalledApp(
    val packageName: String,
    val label: String,
    val primaryDeeplink: String? = null,
)
