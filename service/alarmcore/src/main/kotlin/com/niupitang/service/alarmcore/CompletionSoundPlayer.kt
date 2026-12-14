package com.niupitang.service.alarmcore

import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.Task
import com.niupitang.domain.usecase.TaskCompletionAnnouncer
import com.niupitang.domain.usecase.VoicePrompt
import com.niupitang.domain.usecase.VoicePromptUsage
import javax.inject.Inject
import javax.inject.Singleton

/** 完成播报使用中性的系统 TTS，不再播放旧版「完成啦，糖化了」语音包。 */
@Singleton
class SugarTaskCompletionAnnouncer @Inject constructor(
    private val promptPlayer: VoicePrompt,
    private val settingsRepository: SettingsRepository,
) : TaskCompletionAnnouncer {
    override suspend fun announce(task: Task) {
        val enabled = runCatching {
            settingsRepository.current().completionSoundEnabled
        }.getOrDefault(true)
        if (enabled) {
            // 走闹钟音量；TTS 初始化期间会短暂排队，避免第一次完成静音。
            promptPlayer.speak(
                "任务已完成：${task.title}",
                VoicePromptUsage.ALARM,
            )
        }
    }
}
