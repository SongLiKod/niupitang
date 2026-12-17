package com.niupitang.domain.usecase

import com.niupitang.domain.model.MuteSource
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderMuteScheduler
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class MuteWindowUseCaseTest {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val now = at(2026, 12, 17, 14, 0)
    private val clock = Clock.fixed(now, zone)

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int): Instant =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant()

    private fun window(start: Instant, end: Instant, id: Long = 1L) = MuteWindow(
        id = id,
        startAt = start,
        endAt = end,
        label = "开会",
        source = MuteSource.CUSTOM,
        createdAt = now,
        updatedAt = now,
    )

    @Test
    fun `save mute window rejects invalid ranges`() = runBlocking {
        val repository = mockk<MuteWindowRepository>(relaxed = true)
        val scheduler = mockk<ReminderMuteScheduler>(relaxed = true)
        val refresher = mockk<MuteStateRefresher>(relaxed = true)
        val save = SaveMuteWindowUseCase(repository, scheduler, refresher, clock)

        val reversed = save(window(at(2026, 12, 17, 17, 0), at(2026, 12, 17, 15, 0)))
        val past = save(window(at(2026, 12, 17, 13, 0), at(2026, 12, 17, 14, 0)))

        assertTrue(reversed is MuteSaveResult.Invalid)
        assertTrue(past is MuteSaveResult.Invalid)
        coVerify(exactly = 0) { repository.save(any()) }
        verify(exactly = 0) { scheduler.schedule(any()) }
        verify(exactly = 0) { refresher.refresh() }
    }

    @Test
    fun `save active mute window clamps past start to now and refreshes live reminders`() = runBlocking {
        val repository = mockk<MuteWindowRepository>(relaxed = true)
        coEvery { repository.get(9L) } returns null
        val scheduler = mockk<ReminderMuteScheduler>(relaxed = true)
        val refresher = mockk<MuteStateRefresher>(relaxed = true)
        val save = SaveMuteWindowUseCase(repository, scheduler, refresher, clock)
        val savedSlot = slot<MuteWindow>()
        coEvery { repository.save(capture(savedSlot)) } returns 9L
        val scheduledSlot = slot<MuteWindow>()
        every { scheduler.schedule(capture(scheduledSlot)) } just Runs

        val result = save(window(at(2026, 12, 17, 13, 0), at(2026, 12, 17, 17, 0)))

        assertTrue(result is MuteSaveResult.Valid && result.id == 9L)
        assertEquals(now, savedSlot.captured.startAt)
        assertEquals(9L, scheduledSlot.captured.id)
        verify(exactly = 1) { refresher.refresh() }
    }

    @Test
    fun `save future mute window schedules alarm without muting current reminders`() = runBlocking {
        val repository = mockk<MuteWindowRepository>(relaxed = true)
        coEvery { repository.get(9L) } returns null
        val scheduler = mockk<ReminderMuteScheduler>(relaxed = true)
        val refresher = mockk<MuteStateRefresher>(relaxed = true)
        val save = SaveMuteWindowUseCase(repository, scheduler, refresher, clock)
        coEvery { repository.save(any()) } returns 9L
        every { scheduler.schedule(any()) } just Runs

        val result = save(window(at(2026, 12, 17, 15, 0), at(2026, 12, 17, 17, 0)))

        assertTrue(result is MuteSaveResult.Valid)
        verify(exactly = 1) { scheduler.schedule(any()) }
        verify(exactly = 0) { refresher.refresh() }
    }

    @Test
    fun `cancel mute window deletes record and refreshes live reminders`() = runBlocking {
        val existing = window(at(2026, 12, 17, 13, 0), at(2026, 12, 17, 17, 0), id = 5L)
        val repository = mockk<MuteWindowRepository>(relaxed = true)
        coEvery { repository.get(5L) } returns existing
        val scheduler = mockk<ReminderMuteScheduler>(relaxed = true)
        val refresher = mockk<MuteStateRefresher>(relaxed = true)
        every { scheduler.cancel(existing) } just Runs
        val cancel = CancelMuteWindowUseCase(repository, scheduler, refresher)

        val ok = cancel(5L)

        assertTrue(ok)
        coVerify { repository.delete(5L) }
        verify { scheduler.cancel(existing) }
        verify(exactly = 1) { refresher.refresh() }
    }

    @Test
    fun `cancel unknown mute window does nothing`() = runBlocking {
        val repository = mockk<MuteWindowRepository>(relaxed = true)
        coEvery { repository.get(99L) } returns null
        val scheduler = mockk<ReminderMuteScheduler>(relaxed = true)
        val refresher = mockk<MuteStateRefresher>(relaxed = true)
        val cancel = CancelMuteWindowUseCase(repository, scheduler, refresher)

        assertFalse(cancel(99L))
        coVerify(exactly = 0) { repository.delete(any()) }
        verify(exactly = 0) { refresher.refresh() }
    }
}
