package com.niupitang.domain.usecase

/** 语音提示用途；具体音频实现由 Android 层选择对应的音量通道。 */
enum class VoicePromptUsage { ASSISTANT, ALARM }

/**
 * 中性短语音播报接口。领域层只描述「播报什么」，不依赖 Android TTS。
 */
interface VoicePrompt {
    fun speak(
        text: String,
        usage: VoicePromptUsage = VoicePromptUsage.ASSISTANT,
        onDone: (Boolean) -> Unit = {},
    )

    fun stop()
}
