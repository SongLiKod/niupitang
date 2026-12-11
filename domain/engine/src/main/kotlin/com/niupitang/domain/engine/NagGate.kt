package com.niupitang.domain.engine

import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import java.time.Clock
import java.time.Duration

enum class Scene { NORMAL, CALLING, CAR_BT, OTHER_FULLSCREEN }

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
    private val sceneDetector: SceneDetector,
) {
    suspend fun decide(task: Task, plan: Presentation): GateResult {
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
            Scene.NORMAL -> GateResult.Normal(plan)
        }
    }
}
