package com.niupitang.domain.usecase

import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.model.TaskState
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class ReopenTaskUseCaseTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val now = ZonedDateTime.of(2026, 1, 10, 10, 0, 0, 0, zone).toInstant()
    private val clock = Clock.fixed(now, zone)
    private val repository = mockk<TaskRepository>(relaxed = true)
    private val coordinator = mockk<TaskScheduleCoordinator>(relaxed = true)
    private val useCase = ReopenTaskUseCase(repository, coordinator, clock)

    @Test
    fun `completed once task is reopened at the next available trigger time`() = runBlocking {
        val archived = Task(
            id = 7L,
            title = "吃药",
            enabled = false,
            state = TaskState.ARCHIVED,
            ruleType = RuleType.ONCE,
            triggerHour = 9,
            triggerMinute = 0,
            startDate = LocalDate.of(2026, 1, 1),
            maxOccurrences = 1,
            doneOccurrences = 1,
        )
        val next = ZonedDateTime.of(2026, 1, 11, 9, 0, 0, 0, zone).toInstant()
        val candidate = slot<Task>()
        coEvery { repository.get(7L) } returns archived
        coEvery { coordinator.computeNext(capture(candidate), any()) } returns next
        coEvery { repository.update(any()) } just Runs
        every { coordinator.schedule(any()) } just Runs

        assertTrue(useCase(7L))

        val reopened = candidate.captured
        assertEquals(TaskState.SCHEDULED, reopened.state)
        assertTrue(reopened.enabled)
        assertEquals(0, reopened.doneOccurrences)
        assertEquals(LocalDate.of(2026, 1, 11), reopened.startDate)
        coVerify {
            repository.update(
                match {
                    it.state == TaskState.SCHEDULED &&
                        it.enabled &&
                        it.nextFireAt == next
                },
            )
        }
        verify {
            coordinator.schedule(
                match {
                    it.state == TaskState.SCHEDULED &&
                        it.enabled &&
                        it.nextFireAt == next
                },
            )
        }
    }

    @Test
    fun `reopen fails without writing a half-open task when no next time exists`() = runBlocking {
        val archived = Task(
            id = 8L,
            title = "过期任务",
            enabled = false,
            state = TaskState.ARCHIVED,
            ruleType = RuleType.ONCE,
            startDate = LocalDate.of(2026, 1, 1),
            endDate = LocalDate.of(2026, 1, 2),
            doneOccurrences = 1,
        )
        coEvery { repository.get(8L) } returns archived
        coEvery { coordinator.computeNext(any(), any()) } returns null

        assertTrue(!useCase(8L))
        coVerify(exactly = 0) { repository.update(any()) }
        verify(exactly = 0) { coordinator.schedule(any()) }
    }
}
