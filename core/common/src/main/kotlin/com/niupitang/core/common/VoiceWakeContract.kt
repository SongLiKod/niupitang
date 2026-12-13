package com.niupitang.core.common

/**
 * 语音唤醒的跨模块契约。
 *
 * 服务在后台用系统语音识别等待唤醒词；识别到后通过 MainActivity 的 extras
 * 把「唤醒后那句话」交给语音页。这里只放常量和纯文本规则，不依赖 Android。
 */
object VoiceWakeContract {

    /** 默认唤醒词。叠词比单词更难被日常聊天误触发。 */
    const val DEFAULT_WAKE_PHRASE = "小唐小唐"

    /** 上一版默认唤醒词；读取旧 DataStore 时自动迁移到新默认值。 */
    const val LEGACY_DEFAULT_WAKE_PHRASE = "牛皮糖牛皮糖"

    const val EXTRA_VOICE_WAKE = "com.niupitang.extra.VOICE_WAKE"
    const val EXTRA_VOICE_TEXT = "com.niupitang.extra.VOICE_TEXT"

    const val CHANNEL_ONGOING = "voice_wake"
    const val CHANNEL_ALERT = "voice_wake_alert"
    const val NOTIFICATION_ID = 7100
    const val ALERT_NOTIFICATION_ID = 7101
    const val ACTION_DISABLE = "com.niupitang.action.DISABLE_VOICE_WAKE"
}
