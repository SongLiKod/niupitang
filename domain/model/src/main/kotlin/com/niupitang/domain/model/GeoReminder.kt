package com.niupitang.domain.model

import kotlinx.coroutines.flow.Flow
import java.time.Instant

enum class GeoTrigger { ENTER, EXIT }

data class GeoReminder(
    val id: Long = 0L,
    val title: String,
    val note: String? = null,
    val presetId: Long,
    val trigger: GeoTrigger = GeoTrigger.ENTER,
    val radiusMeters: Int = 200,
    val enabled: Boolean = true,
    val lastTriggeredAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

interface GeoReminderRepository {
    fun observeAll(): Flow<List<GeoReminder>>
    suspend fun getAll(): List<GeoReminder>
    suspend fun get(id: Long): GeoReminder?
    suspend fun upsert(reminder: GeoReminder): Long
    suspend fun delete(id: Long)
    suspend fun markTriggered(id: Long, at: Instant)
}
