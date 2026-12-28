package com.niupitang.domain.usecase

import com.niupitang.domain.engine.HolidayCalendar
import com.niupitang.domain.engine.RuleEngine
import com.niupitang.domain.engine.WeekendOnlyHolidayCalendar
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.ReminderScheduler
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 统一写路径：重算 next_fire_at、取消旧闹钟、注册新闹钟，三者保持一致。 */
class TaskScheduleCoordinator @Inject constructor(
    private val taskRepository: TaskRepository,
    private val scheduler: ReminderScheduler,
    private val holidayRepository: HolidayRepository,
    private val leaveRepository: LeaveRepository,
    private val clock: Clock,
) {
    suspend fun calendar(): HolidayCalendar = runCatching {
        com.niupitang.domain.engine.TableHolidayCalendar(holidayRepository.calendar())
    }.getOrElse { WeekendOnlyHolidayCalendar }

    suspend fun computeNext(task: Task, after: Instant = Instant.now(clock)): Instant? {
        val calendar = calendar()
        val zone: ZoneId = ZoneId.systemDefault()
        val leaveRanges = if (task.id > 0L) leaveRepository.rangesForTask(task.id) else emptyList()
        return RuleEngine.next(task, after, zone, calendar, leaveRanges)
    }

    suspend fun isOnLeave(task: Task, date: LocalDate): Boolean {
        if (task.isOnLeave(date)) return true
        if (task.id <= 0L) return false
        return leaveRepository.rangesForTask(task.id).any { it.contains(date) }
    }

    suspend fun persistAndSchedule(task: Task): Task {
        val now = Instant.now(clock)
        val normalized = task.copy(
            nagLimitDaily = task.strengthLevel.dailyNagLimit,
            updatedAt = now,
        )
        val next = if (normalized.enabled && normalized.state != com.niupitang.domain.model.TaskState.ARCHIVED) {
            computeNext(normalized, now)
        } else {
            null
        }
        val finalTask = normalized.copy(nextFireAt = next)
        if (task.id == 0L) {
            val id = taskRepository.insert(finalTask)
            val inserted = finalTask.copy(id = id)
            schedule(inserted)
            return inserted
        }
        scheduler.cancel(task)
        scheduler.cancelPreAlert(task)
        taskRepository.update(finalTask)
        schedule(finalTask)
        return finalTask
    }

    fun schedule(task: Task) {
        scheduler.cancel(task)
        scheduler.cancelPreAlert(task)
        if (!task.enabled || task.state == com.niupitang.domain.model.TaskState.ARCHIVED) return
        scheduler.schedule(task)
        if (task.preAlertMinutes > 0) scheduler.schedulePreAlert(task)
    }
}
