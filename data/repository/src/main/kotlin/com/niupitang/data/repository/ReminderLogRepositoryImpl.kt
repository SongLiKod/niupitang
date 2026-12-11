package com.niupitang.data.repository

import com.niupitang.data.database.ReminderLogDao
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ReminderLogRepositoryImpl @Inject constructor(
    private val dao: ReminderLogDao,
) : ReminderLogRepository {
    override fun observeAll(): Flow<List<ReminderLog>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeForTask(taskId: Long): Flow<List<ReminderLog>> =
        dao.observeForTask(taskId).map { list -> list.map { it.toDomain() } }

    override suspend fun add(log: ReminderLog): Long = dao.insert(log.toEntity())
    override suspend fun recent(limit: Int): List<ReminderLog> = dao.recent(limit).map { it.toDomain() }
    override suspend fun getAll(): List<ReminderLog> = dao.getAll().map { it.toDomain() }
    override suspend fun updateLatestLaunchResult(taskId: Long, result: LaunchResult) =
        dao.updateLatestLaunchResult(taskId, result.name)
    override suspend fun clear() = dao.clear()
}
