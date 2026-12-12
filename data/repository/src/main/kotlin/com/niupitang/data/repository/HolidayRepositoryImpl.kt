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
    private var builtIn: HolidayFile? = null
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun calendar(): HolidayData = mutex.withLock {
        ensureBuiltInData()
        val entries = dao.getAll().map { it.toDomain() }
        HolidayData(entries = entries, updatedAt = lastUpdatedAt)
    }

    /**
     * 内置数据每年会追加下一年；旧安装的库里只有往年数据。这里按日期补齐缺失项，
     * 既不会删除用户已有数据，也能让升级后的调休表自动向前延伸。
     */
    private suspend fun ensureBuiltInData() {
        val file = loadBuiltIn() ?: return
        lastUpdatedAt = file.updatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        val existing = dao.getAll().map { it.date }.toSet()
        val missing = file.days.filter { it.date !in existing }
        if (missing.isNotEmpty()) {
            dao.insertAll(missing.map { HolidayEntity(it.date, it.name, it.type) })
        }
    }

    private fun loadBuiltIn(): HolidayFile? {
        builtIn?.let { return it }
        val stream = HolidayRepositoryImpl::class.java.getResourceAsStream("/holidays_cn.json")
            ?: return null
        val text = stream.bufferedReader().use { it.readText() }
        return runCatching { json.decodeFromString<HolidayFile>(text) }
            .getOrNull()
            ?.also { builtIn = it }
    }
}
