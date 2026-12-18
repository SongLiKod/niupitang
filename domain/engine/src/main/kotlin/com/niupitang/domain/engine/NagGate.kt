package com.niupitang.domain.engine

import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import java.time.Clock
import java.time.Duration
import java.time.Instant

enum class Scene { NORMAL, CALLING, CAR_BT, OTHER_FULLSCREEN, CALENDAR_MEETING }

/** 静音窗口内仍需要全屏/常驻提醒，但完全不出声、不振动的高重要性渠道。 */
const val CHANNEL_ONGOING_SILENT = "alarm_ongoing_silent_v1"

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
        if (task.muted) return GateResult.Silent(mutePlan(plan))
        val mutedNow = runCatching {
            muteWindowRepository.activeAt(Instant.now(clock)).isNotEmpty()
        }.getOrDefault(false)
        if (mutedNow) return GateResult.Silent(mutePlan(plan))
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

    /** 会议中静默：保留通知，但不出声、不弹全屏、不拉起目标 App、不在解锁时复现。 */
    private fun silentPlan(plan: Presentation): Presentation = plan.copy(
        channelId = CHANNEL_PRE,
        sound = SoundMode.NONE,
        bypassDnd = false,
        fullScreen = false,
        showOnUnlock = false,
        launchApp = false,
    )

    /**
     * 临时静音窗口：只禁音，不削弱提醒本身。
     * 全屏、拉起目标应用、解锁复现和完成门槛都保留；改用无声无振动的高重要性渠道。
     */
    private fun mutePlan(plan: Presentation): Presentation = plan.copy(
        channelId = if (plan.channelId == CHANNEL_PRE && !plan.fullScreen) {
            CHANNEL_PRE
        } else {
            CHANNEL_ONGOING_SILENT
        },
        sound = SoundMode.NONE,
        bypassDnd = false,
    )
}
