package com.niupitang.data.repository

import com.niupitang.data.database.TaskDao
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TaskRepositoryImpl @Inject constructor(
    private val dao: TaskDao,
) : TaskRepository {
    override fun observeAll(): Flow<List<Task>> = dao.observeAll().map { list -> list.map { it.toDomain() } }
    override fun observeEnabled(): Flow<List<Task>> = dao.observeEnabled().map { list -> list.map { it.toDomain() } }
    override suspend fun get(id: Long): Task? = dao.get(id)?.toDomain()
    override suspend fun getAll(): List<Task> = dao.getAll().map { it.toDomain() }
    override suspend fun getEnabled(): List<Task> = dao.getEnabled().map { it.toDomain() }
    override suspend fun getAwaitingAck(): List<Task> = dao.getAwaitingAck().map { it.toDomain() }
    override suspend fun insert(task: Task): Long = dao.insert(task.toEntity())
    override suspend fun update(task: Task) = dao.update(task.toEntity())
    override suspend fun updateAll(tasks: List<Task>) = dao.updateAll(tasks.map { it.toEntity() })
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun countLevel(level: StrengthLevel): Int = dao.countLevel(level.name)
}
