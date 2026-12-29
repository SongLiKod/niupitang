package com.niupitang.domain.usecase

import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskMockLocationHook
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** 新增/编辑请假安排：保存日期区间与关联闹钟，并重排受影响任务。 */
class SaveLeavePlanUseCase @Inject constructor(
    private val leaveRepository: LeaveRepository,
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val scheduler: ReminderScheduler,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(plan: LeavePlan): Long {
        val now = Instant.now(clock)
        val old = plan.id.takeIf { it > 0L }?.let { leaveRepository.get(it) }
        val normalized = plan.copy(
            startDate = minOf(plan.startDate, plan.endDate),
            endDate = maxOf(plan.startDate, plan.endDate),
            createdAt = old?.createdAt ?: now,
            updatedAt = now,
        )
        val id = leaveRepository.save(normalized)
        val affected = (old?.taskIds.orEmpty() + normalized.taskIds).distinct()
        rescheduleTasks(affected, now)
        return id
    }

    suspend fun rescheduleTasks(taskIds: Collection<Long>, now: Instant = Instant.now(clock)) {
        taskIds.forEach { id ->
            val task = taskRepository.get(id) ?: return@forEach
            val terminal = task.state == TaskState.DONE || task.state == TaskState.ARCHIVED
            if (terminal) return@forEach
            scheduler.stopNagging(task.id)
            scheduler.cancel(task)
            scheduler.cancelPreAlert(task)
            mockLocationHook.stopForTask(task.id)
            val base = task.copy(
                state = if (task.state == TaskState.AWAITING_ACK || task.state == TaskState.SNOOZED) {
                    TaskState.SCHEDULED
                } else {
                    task.state
                },
                updatedAt = now,
            )
            val next = if (base.enabled) coordinator.computeNext(base, now) else null
            val updated = base.copy(
                nextFireAt = next,
                state = if (next == null && base.enabled) TaskState.ARCHIVED else base.state,
                enabled = if (next == null && base.enabled) false else base.enabled,
            )
            taskRepository.update(updated)
            coordinator.schedule(updated)
        }
    }
}

/** 删除一个请假安排，并让关联任务恢复按规则提醒。 */
class DeleteLeavePlanUseCase @Inject constructor(
    private val leaveRepository: LeaveRepository,
    private val saveLeavePlan: SaveLeavePlanUseCase,
    private val clock: Clock,
) {
    suspend operator fun invoke(id: Long) {
        val plan = leaveRepository.get(id) ?: return
        leaveRepository.delete(id)
        saveLeavePlan.rescheduleTasks(plan.taskIds, Instant.now(clock))
    }
}

/** 取消全部请假：清空所有请假计划，关联任务重新排期。 */
class CancelAllLeavesUseCase @Inject constructor(
    private val leaveRepository: LeaveRepository,
    private val saveLeavePlan: SaveLeavePlanUseCase,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val plans = leaveRepository.getAll()
        val taskIds = plans.flatMap { it.taskIds }.distinct()
        leaveRepository.deleteAll()
        saveLeavePlan.rescheduleTasks(taskIds, Instant.now(clock))
    }
}
