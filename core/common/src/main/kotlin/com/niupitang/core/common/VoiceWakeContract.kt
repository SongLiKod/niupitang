package com.niupitang.core.common

/**
 * 语音唤醒的跨模块契约。
 *
 * 服务在后台用系统语音识别等待唤醒词；识别到后通过 MainActivity 的 extras
 * 把「唤醒后那句话」交给语音页。这里只放常量和纯文本规则，不依赖 Android。
 */
object VoiceWakeContract {

    /** 主唤醒词；UI 和文档统一使用这个显示名。 */
    const val WAKE_WORD = "牛皮糖"

    /** 兼容常见口误/识别结果；按长度从长到短匹配。 */
    val WAKE_WORDS = listOf("小牛皮糖", "牛皮糖", "牛皮唐", "牛批糖")

    const val EXTRA_VOICE_WAKE = "com.niupitang.extra.VOICE_WAKE"
    const val EXTRA_VOICE_TEXT = "com.niupitang.extra.VOICE_TEXT"

    const val CHANNEL_ONGOING = "voice_wake"
    const val CHANNEL_ALERT = "voice_wake_alert"
    const val NOTIFICATION_ID = 7100
    const val ALERT_NOTIFICATION_ID = 7101
    const val ACTION_DISABLE = "com.niupitang.action.DISABLE_VOICE_WAKE"
}
