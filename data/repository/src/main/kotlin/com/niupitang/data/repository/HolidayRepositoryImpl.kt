package com.niupitang.data.repository

import com.niupitang.data.database.HolidayDao
import com.niupitang.data.database.HolidayEntity
import com.niupitang.domain.model.HolidayData
import com.niupitang.domain.model.HolidayRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class HolidayFile(val updatedAt: String? = null, val days: List<HolidayDay> = emptyList())

@Serializable
private data class HolidayDay(val date: String, val name: String, val type: String)

@Singleton
class HolidayRepositoryImpl @Inject constructor(
    private val dao: HolidayDao,
) : HolidayRepository {
    private val mutex = Mutex()
    private var lastUpdatedAt: Instant? = null
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun calendar(): HolidayData = mutex.withLock {
        if (dao.count() == 0) seedBuiltIn()
        val entries = dao.getAll().map { it.toDomain() }
        HolidayData(entries = entries, updatedAt = lastUpdatedAt)
    }

    private suspend fun seedBuiltIn() {
        val stream = HolidayRepositoryImpl::class.java.getResourceAsStream("/holidays_cn.json") ?: return
        val text = stream.bufferedReader().use { it.readText() }
        val file = runCatching { json.decodeFromString<HolidayFile>(text) }.getOrNull() ?: return
        lastUpdatedAt = file.updatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        dao.insertAll(file.days.map { HolidayEntity(it.date, it.name, it.type) })
    }
}
