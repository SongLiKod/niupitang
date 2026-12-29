package com.niupitang.domain.usecase

import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskMockLocationHook
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

class SnoozeTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val logRepository: ReminderLogRepository,
    private val scheduler: ReminderScheduler,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long, minutes: Int? = null) {
        val task = taskRepository.get(taskId) ?: return
        val now = Instant.now(clock)
        val snooze = minutes ?: task.snoozeMinutes
        scheduler.stopNagging(task.id)
        scheduler.cancel(task)
        mockLocationHook.stopForTask(task.id)
        logRepository.add(
            ReminderLog(
                taskId = task.id,
                firedAt = now,
                expectedAt = task.nextFireAt,
                channel = ReminderChannel.NOTIFICATION,
                strength = task.strengthLevel,
                action = ReminderAction.SNOOZE,
                ackAt = now,
            )
        )
        val updated = task.copy(
            state = TaskState.SNOOZED,
            nextFireAt = now.plusSeconds(snooze.coerceAtLeast(1) * 60L),
            updatedAt = now,
        )
        taskRepository.update(updated)
        scheduler.schedule(updated)
    }
}

class SkipTodayUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val logRepository: ReminderLogRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val scheduler: ReminderScheduler,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long) {
        val task = taskRepository.get(taskId) ?: return
        val now = Instant.now(clock)
        scheduler.stopNagging(task.id)
        scheduler.cancel(task)
        mockLocationHook.stopForTask(task.id)
        logRepository.add(
            ReminderLog(
                taskId = task.id,
                firedAt = now,
                expectedAt = task.nextFireAt,
                channel = ReminderChannel.NOTIFICATION,
                strength = task.strengthLevel,
                action = ReminderAction.SKIP,
                ackAt = now,
            )
        )
        val afterToday = now.atZone(ZoneId.systemDefault()).toLocalDate()
            .plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().minusMillis(1)
        val next = coordinator.computeNext(task.copy(state = TaskState.SCHEDULED), afterToday)
        val updated = task.copy(
            state = if (next == null) TaskState.ARCHIVED else TaskState.SCHEDULED,
            enabled = next != null,
            nextFireAt = next,
            updatedAt = now,
        )
        taskRepository.update(updated)
        coordinator.schedule(updated)
    }
}

/** 「今天别再响」：记一次投降，不标记完成，次日恢复。 */
class GiveUpTodayUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val logRepository: ReminderLogRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val scheduler: ReminderScheduler,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long) {
        val task = taskRepository.get(taskId) ?: return
        val now = Instant.now(clock)
        scheduler.stopNagging(task.id)
        scheduler.cancel(task)
        mockLocationHook.stopForTask(task.id)
        logRepository.add(
            ReminderLog(
                taskId = task.id,
                firedAt = now,
                expectedAt = task.nextFireAt,
                channel = ReminderChannel.NOTIFICATION,
                strength = task.strengthLevel,
                action = ReminderAction.GIVE_UP,
                ackAt = now,
            )
        )
        val afterToday = now.atZone(ZoneId.systemDefault()).toLocalDate()
            .plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().minusMillis(1)
        val next = coordinator.computeNext(task.copy(state = TaskState.SCHEDULED), afterToday)
        val updated = task.copy(
            state = if (next == null) TaskState.ARCHIVED else TaskState.SCHEDULED,
            enabled = next != null,
            nextFireAt = next,
            updatedAt = now,
        )
        taskRepository.update(updated)
        coordinator.schedule(updated)
    }
}

class LogIgnoredUseCase @Inject constructor(
    private val logRepository: ReminderLogRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(task: Task, attempt: Int, channel: ReminderChannel) {
        logRepository.add(
            ReminderLog(
                taskId = task.id,
                firedAt = Instant.now(clock),
                expectedAt = task.nextFireAt,
                channel = channel,
                strength = task.strengthLevel,
                action = ReminderAction.IGNORED,
                attemptNo = attempt,
            )
        )
    }
}

enum class ToggleTaskResult {
    PAUSED,
    RESUMED,
    REOPENED,
    REOPEN_FAILED,
    NOT_FOUND,
}

class ToggleTaskEnabledUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val scheduler: ReminderScheduler,
    private val reopenTask: ReopenTaskUseCase,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long): ToggleTaskResult {
        val task = taskRepository.get(taskId) ?: return ToggleTaskResult.NOT_FOUND
        if (task.state == TaskState.DONE || task.state == TaskState.ARCHIVED) {
            return if (reopenTask.reopen(task)) {
                ToggleTaskResult.REOPENED
            } else {
                ToggleTaskResult.REOPEN_FAILED
            }
        }
        if (task.enabled) {
            scheduler.stopNagging(task.id)
            scheduler.cancel(task)
            scheduler.cancelPreAlert(task)
            mockLocationHook.stopForTask(task.id)
            taskRepository.update(task.copy(enabled = false, updatedAt = Instant.now(clock)))
            return ToggleTaskResult.PAUSED
        }
        taskRepository.update(task.copy(enabled = true, updatedAt = Instant.now(clock)))
        coordinator.persistAndSchedule(task.copy(enabled = true))
        return ToggleTaskResult.RESUMED
    }
}

class DeleteTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val scheduler: ReminderScheduler,
    private val mockLocationHook: TaskMockLocationHook,
) {
    suspend operator fun invoke(taskId: Long) {
        val task = taskRepository.get(taskId) ?: return
        scheduler.stopNagging(task.id)
        scheduler.cancel(task)
        scheduler.cancelPreAlert(task)
        mockLocationHook.stopForTask(task.id)
        taskRepository.delete(taskId)
    }
}

class DuplicateTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long): Long? {
        val task = taskRepository.get(taskId) ?: return null
        val copy = task.copy(
            id = 0L,
            title = "${task.title} · 副本",
            state = TaskState.SCHEDULED,
            doneOccurrences = 0,
            nextFireAt = null,
            lastFireAt = null,
            createdAt = Instant.now(clock),
            updatedAt = Instant.now(clock),
        )
        return coordinator.persistAndSchedule(copy).id
    }
}

class RescheduleAllUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        val now = Instant.now(clock)
        val tasks = taskRepository.getEnabled()
        tasks.forEach { task ->
            val oldNext = task.nextFireAt
            // 未确认提醒是唯一必须无条件恢复的状态：无论进程死了多久，重启后都要补弹。
            val shouldFireNow = task.state == TaskState.AWAITING_ACK
            val missed = oldNext != null && oldNext <= now &&
                now.toEpochMilli() - oldNext.toEpochMilli() <= 2 * 60 * 60 * 1000
            // 「稍后」不是重复规则的一部分：它的 nextFireAt 是用户明确推迟的时间。
            // 后台守护每 15 分钟会调用本用例，不能把 snooze 时间重算成下一次常规触发。
            val snoozePending = task.state == TaskState.SNOOZED &&
                oldNext != null && oldNext.isAfter(now)
            val onLeaveToday = coordinator.isOnLeave(task, now.atZone(ZoneId.systemDefault()).toLocalDate())
            val updated = when {
                onLeaveToday -> task.copy(nextFireAt = coordinator.computeNext(task, now), updatedAt = now)
                shouldFireNow || missed -> task.copy(nextFireAt = now, updatedAt = now)
                snoozePending -> task.copy(nextFireAt = oldNext, updatedAt = now)
                else -> task.copy(nextFireAt = coordinator.computeNext(task, now), updatedAt = now)
            }.let {
                if (it.nextFireAt == null) it.copy(state = TaskState.ARCHIVED, enabled = false) else it
            }
            taskRepository.update(updated)
            coordinator.schedule(updated)
        }
    }
}

class DowngradeAllUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val clock: Clock,
) {
    suspend operator fun invoke() {
        taskRepository.getAll().forEach { task ->
            if (task.strengthLevel > com.niupitang.domain.model.StrengthLevel.L2) {
                val updated = task.copy(
                    strengthLevel = com.niupitang.domain.model.StrengthLevel.L2,
                    nagLimitDaily = 20,
                    autoEscalate = true,
                    updatedAt = Instant.now(clock),
                )
                taskRepository.update(updated)
                coordinator.schedule(updated)
            }
        }
    }
}
