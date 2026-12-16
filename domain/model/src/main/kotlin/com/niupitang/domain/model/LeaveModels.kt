package com.niupitang.domain.model

import java.time.Instant
import java.time.LocalDate

/** 一次请假安排：日期区间 + 关联的多个任务（闹钟）。 */
data class LeavePlan(
    val id: Long = 0L,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val taskIds: Set<Long> = emptySet(),
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
) {
    val days: Int get() = (endDate.toEpochDay() - startDate.toEpochDay()).toInt() + 1

    fun contains(date: LocalDate): Boolean = !date.isBefore(startDate) && !date.isAfter(endDate)

    fun statusOn(today: LocalDate): LeaveStatus = when {
        today.isBefore(startDate) -> LeaveStatus.UPCOMING
        today.isAfter(endDate) -> LeaveStatus.ENDED
        else -> LeaveStatus.ACTIVE
    }
}

enum class LeaveStatus(val label: String) {
    UPCOMING("即将开始"),
    ACTIVE("进行中"),
    ENDED("已结束"),
}
