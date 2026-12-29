package com.niupitang.domain.usecase

import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskMockLocationHook
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.ReminderScheduler
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

class CompleteTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val logRepository: ReminderLogRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val scheduler: ReminderScheduler,
    private val completionAnnouncer: TaskCompletionAnnouncer,
    private val muteWindowRepository: MuteWindowRepository,
    private val mockLocationHook: TaskMockLocationHook,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long, channel: ReminderChannel = ReminderChannel.NOTIFICATION) {
        val task = taskRepository.get(taskId) ?: return
        val now = Instant.now(clock)
        scheduler.stopNagging(task.id)
        scheduler.cancel(task)
        scheduler.cancelPreAlert(task)
        mockLocationHook.stopForTask(task.id)
        logRepository.add(
            ReminderLog(
                taskId = task.id,
                firedAt = now,
                expectedAt = task.nextFireAt,
                channel = channel,
                strength = task.strengthLevel,
                action = ReminderAction.COMPLETE,
                attemptNo = 1,
                ackAt = now,
            )
        )
        val done = task.doneOccurrences + 1
        val updated = task.copy(
            doneOccurrences = done,
            lastFireAt = task.lastFireAt,
            state = TaskState.SCHEDULED,
            nextFireAt = null,
            updatedAt = now,
        )
        val next = coordinator.computeNext(updated, now)
        val finalTask = if (next == null) {
            updated.copy(state = TaskState.ARCHIVED, enabled = false, nextFireAt = null)
        } else {
            updated.copy(state = TaskState.SCHEDULED, nextFireAt = next)
        }
        taskRepository.update(finalTask)
        coordinator.schedule(finalTask)
        val mutedNow = task.muted || runCatching {
            muteWindowRepository.activeAt(now).isNotEmpty()
        }.getOrDefault(false)
        if (!mutedNow) {
            runCatching { completionAnnouncer.announce(finalTask) }
        }
    }
}
