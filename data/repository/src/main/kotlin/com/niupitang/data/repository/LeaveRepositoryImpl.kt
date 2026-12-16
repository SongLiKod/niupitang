package com.niupitang.data.repository

import androidx.room.withTransaction
import com.niupitang.data.database.LeaveDao
import com.niupitang.data.database.LeavePlanEntity
import com.niupitang.data.database.LeaveTaskEntity
import com.niupitang.data.database.NiupitangDatabase
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

class LeaveRepositoryImpl @Inject constructor(
    private val db: NiupitangDatabase,
    private val dao: LeaveDao,
) : LeaveRepository {
    override fun observeAll(): Flow<List<LeavePlan>> = combine(
        dao.observePlans(),
        dao.observeLinks(),
    ) { plans, links ->
        val byPlan = links.groupBy { it.leaveId }
        plans.map { entity ->
            entity.toDomain(byPlan[entity.id].orEmpty().map { it.taskId }.toSet())
        }
    }

    override suspend fun getAll(): List<LeavePlan> = dao.getAll().map { entity ->
        entity.toDomain(dao.linksForPlan(entity.id).map { it.taskId }.toSet())
    }

    override suspend fun get(id: Long): LeavePlan? {
        val entity = dao.get(id) ?: return null
        val taskIds = dao.linksForPlan(id).map { it.taskId }.toSet()
        return entity.toDomain(taskIds)
    }

    override suspend fun save(plan: LeavePlan): Long = db.withTransaction {
        val entity = LeavePlanEntity(
            id = plan.id,
            startDate = plan.startDate.toString(),
            endDate = plan.endDate.toString(),
            createdAt = plan.createdAt.toEpochMilli(),
            updatedAt = plan.updatedAt.toEpochMilli(),
        )
        val id = if (plan.id > 0L) {
            dao.updatePlan(entity)
            plan.id
        } else {
            dao.insertPlan(entity)
        }
        dao.deleteLinks(id)
        if (plan.taskIds.isNotEmpty()) {
            dao.insertLinks(plan.taskIds.map { LeaveTaskEntity(leaveId = id, taskId = it) })
        }
        id
    }

    override suspend fun delete(id: Long) {
        dao.deletePlan(id)
    }

    override suspend fun deleteAll() {
        db.withTransaction {
            dao.deleteAllLinks()
            dao.deleteAllPlans()
        }
    }

    override suspend fun getByTask(taskId: Long): List<LeavePlan> =
        dao.plansForTask(taskId).map { entity ->
            entity.toDomain(dao.linksForPlan(entity.id).map { it.taskId }.toSet())
        }

    override suspend fun rangesForTask(taskId: Long): List<ClosedRange<LocalDate>> =
        dao.plansForTask(taskId).mapNotNull { entity ->
            val start = runCatching { LocalDate.parse(entity.startDate) }.getOrNull() ?: return@mapNotNull null
            val end = runCatching { LocalDate.parse(entity.endDate) }.getOrNull() ?: return@mapNotNull null
            if (end < start) null else start..end
        }

    private fun LeavePlanEntity.toDomain(taskIds: Set<Long>): LeavePlan = LeavePlan(
        id = id,
        startDate = LocalDate.parse(startDate),
        endDate = LocalDate.parse(endDate),
        taskIds = taskIds,
        createdAt = Instant.ofEpochMilli(createdAt),
        updatedAt = Instant.ofEpochMilli(updatedAt),
    )
}
