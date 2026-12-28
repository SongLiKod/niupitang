package com.niupitang.domain.engine

import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.MuteSource
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class NagGateMuteTest {

    private val zone = ZoneId.systemDefault()
    private val now = Instant.parse("2026-12-17T06:00:00Z")
    private val clock = Clock.fixed(now, zone)
    private val settingsRepository = mockk<SettingsRepository>()
    private val muteWindowRepository = mockk<MuteWindowRepository>()
    private val sceneDetector = mockk<SceneDetector>()
    private val gate = NagGate(clock, settingsRepository, muteWindowRepository, sceneDetector)
    private val task = Task(id = 1L, title = "吃药", strengthLevel = StrengthLevel.L3)
    private val plan = StrengthPolicy.presentation(task, 1)

    @Test
    fun `active mute window keeps fullscreen reminder but removes sound`() = runBlocking {
        coEvery { settingsRepository.current() } returns AppSettings(quietHoursEnabled = false)
        coEvery { muteWindowRepository.activeAt(any()) } returns listOf(
            MuteWindow(
                id = 1L,
                startAt = now.minusSeconds(600),
                endAt = now.plusSeconds(3600),
                source = MuteSource.QUICK,
            )
        )
        coEvery { sceneDetector.current() } returns Scene.NORMAL

        val result = gate.decide(task, plan)

        assertTrue(result is GateResult.Silent)
        val silent = (result as GateResult.Silent).plan
        assertEquals(SoundMode.NONE, silent.sound)
        assertTrue(silent.fullScreen)
        assertTrue(silent.launchApp)
        assertFalse(silent.bypassDnd)
        assertEquals(CHANNEL_ONGOING_SILENT, silent.channelId)
    }

    @Test
    fun `after mute window ends reminder returns to normal sound`() = runBlocking {
        coEvery { settingsRepository.current() } returns AppSettings(quietHoursEnabled = false)
        coEvery { muteWindowRepository.activeAt(any()) } returns emptyList()
        coEvery { sceneDetector.current() } returns Scene.NORMAL

        val result = gate.decide(task, plan)

        assertTrue(result is GateResult.Normal)
        assertEquals(plan.sound, (result as GateResult.Normal).plan.sound)
        assertTrue(result.plan.fullScreen)
    }
}
