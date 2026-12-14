package com.niupitang.data.repository

import com.niupitang.data.database.GeoReminderDao
import com.niupitang.domain.model.GeoReminder
import com.niupitang.domain.model.GeoReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class GeoReminderRepositoryImpl @Inject constructor(
    private val dao: GeoReminderDao,
) : GeoReminderRepository {
    override fun observeAll(): Flow<List<GeoReminder>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<GeoReminder> = dao.getAll().map { it.toDomain() }

    override suspend fun get(id: Long): GeoReminder? = dao.get(id)?.toDomain()

    override suspend fun upsert(reminder: GeoReminder): Long =
        dao.upsert(reminder.toEntity())

    override suspend fun delete(id: Long) = dao.delete(id)

    override suspend fun markTriggered(id: Long, at: Instant) =
        dao.markTriggered(id, at.toEpochMilli())
}
