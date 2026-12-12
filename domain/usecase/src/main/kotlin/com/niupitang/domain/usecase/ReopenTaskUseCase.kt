package com.niupitang.domain.usecase

import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * 重新开启已经完成/归档的任务。
 *
 * 完成一次单次任务后，任务会进入 ARCHIVED 且 doneOccurrences 增加。
 * RuleEngine 看到 doneOccurrences > 0 就不会再排期，所以只把 enabled 改回 true
 * 是不够的。这里会清理阻断排期的计数，并为单次任务选择一个未来的日期。
 */
class ReopenTaskUseCase @Inject constructor(
    private val taskRepository: TaskRepository,
    private val coordinator: TaskScheduleCoordinator,
    private val clock: Clock,
) {
    suspend operator fun invoke(taskId: Long): Boolean {
        val task = taskRepository.get(taskId) ?: return false
        return reopen(task)
    }

    suspend fun reopen(task: Task): Boolean {
        val reopened = prepare(task) ?: return false
        taskRepository.update(reopened)
        coordinator.schedule(reopened)
        return true
    }

    /**
     * 生成一个可直接保存/排期的重新开启版本；没有下一次触发时间时返回 null。
     * 任务编辑器保存已完成任务时也复用它，避免“编辑并保存”后仍然是归档状态。
     */
    suspend fun prepare(task: Task): Task? {
        val now = Instant.now(clock)
        val normalized = normalize(task, now)
        val next = coordinator.computeNext(normalized, now) ?: return null
        return normalized.copy(
            enabled = true,
            state = TaskState.SCHEDULED,
            nextFireAt = next,
        )
    }

    fun normalize(task: Task, now: Instant = Instant.now(clock)): Task {
        val zone = clock.zone
        var candidate = task.copy(
            enabled = true,
            state = TaskState.SCHEDULED,
            nextFireAt = null,
            updatedAt = now,
        )

        candidate = when {
            candidate.ruleType == RuleType.ONCE -> {
                // 单次任务完成后 doneOccurrences 会变成 1；重置后才有机会重新排期。
                candidate.copy(
                    doneOccurrences = 0,
                    startDate = nextOnceDate(candidate, now, zone),
                )
            }

            candidate.maxOccurrences?.let { max -> candidate.doneOccurrences >= max } == true -> {
                // 用户明确点「重新开启」，视为进入新的一轮次数周期。
                candidate.copy(doneOccurrences = 0)
            }

            else -> candidate
        }
        return candidate
    }

    private fun nextOnceDate(task: Task, now: Instant, zone: ZoneId): LocalDate {
        val time = LocalTime.of(
            task.triggerHour.coerceIn(0, 23),
            task.triggerMinute.coerceIn(0, 59),
        )
        val today = now.atZone(zone).toLocalDate()
        val originalDate = task.startDate ?: task.createdAt.atZone(zone).toLocalDate()
        val originalInstant = ZonedDateTime.of(originalDate, time, zone).toInstant()
        if (originalInstant.isAfter(now)) return originalDate

        val todayInstant = ZonedDateTime.of(today, time, zone).toInstant()
        return if (todayInstant.isAfter(now)) today else today.plusDays(1)
    }
}
