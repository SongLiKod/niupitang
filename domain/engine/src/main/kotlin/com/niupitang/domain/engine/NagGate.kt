package com.niupitang.domain.engine

import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import java.time.Clock
import java.time.Duration
import java.time.Instant

enum class Scene { NORMAL, CALLING, CAR_BT, OTHER_FULLSCREEN, CALENDAR_MEETING }

interface SceneDetector {
    suspend fun current(): Scene
}

sealed interface GateResult {
    data class Normal(val plan: Presentation) : GateResult
    data class Silent(val plan: Presentation) : GateResult
    data class Delay(val duration: Duration, val plan: Presentation) : GateResult
}

/** 夜间豁免、场景豁免与手动投降的统一闸门。 */
class NagGate(
    private val clock: Clock,
    private val settingsRepository: SettingsRepository,
    private val muteWindowRepository: MuteWindowRepository,
    private val sceneDetector: SceneDetector,
) {
    suspend fun decide(task: Task, plan: Presentation): GateResult {
        val mutedNow = runCatching {
            muteWindowRepository.activeAt(Instant.now(clock)).isNotEmpty()
        }.getOrDefault(false)
        if (mutedNow) return GateResult.Silent(silentPlan(plan))
        val settings = settingsRepository.current()
        if (settings.quietHoursEnabled &&
            !task.forceLoud &&
            QuietHours.isNow(clock, settings.quietStartMinute, settings.quietEndMinute)
        ) {
            return GateResult.Silent(plan.copy(sound = SoundMode.NONE))
        }
        return when (sceneDetector.current()) {
            Scene.CALLING, Scene.CAR_BT, Scene.OTHER_FULLSCREEN ->
                GateResult.Delay(Duration.ofSeconds(60), plan)
            // 会议中/临时静音：保留提醒通知，但不出声、不弹全屏、不拉起目标 App、不在解锁时复现。
            Scene.CALENDAR_MEETING -> GateResult.Silent(silentPlan(plan))
            Scene.NORMAL -> GateResult.Normal(plan)
        }
    }

    private fun silentPlan(plan: Presentation): Presentation = plan.copy(
        channelId = CHANNEL_PRE,
        sound = SoundMode.NONE,
        bypassDnd = false,
        fullScreen = false,
        showOnUnlock = false,
        launchApp = false,
    )
}
