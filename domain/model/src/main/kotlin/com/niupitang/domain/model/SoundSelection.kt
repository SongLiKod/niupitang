package com.niupitang.domain.model

/** 提醒声音选择：null / content:// 为系统声音，builtin: 前缀为 App 内置语音。 */
object SoundSelection {
    private const val BUILT_IN_PREFIX = "builtin:"

    /** 单任务显式选择系统默认音，避免被全局自定义铃声覆盖。 */
    const val SYSTEM_DEFAULT = "system-default"

    fun builtIn(id: String): String = BUILT_IN_PREFIX + id

    fun builtInId(value: String?): String? =
        value
            ?.takeIf { it.startsWith(BUILT_IN_PREFIX) }
            ?.removePrefix(BUILT_IN_PREFIX)
            ?.takeIf { it.isNotBlank() }

    fun isBuiltIn(value: String?): Boolean = builtInId(value) != null

    /** 单任务覆盖优先；null 表示跟随全局，SYSTEM_DEFAULT 最终解析为系统默认铃声。 */
    fun effective(taskSoundUri: String?, globalSoundUri: String?): String? =
        (taskSoundUri?.takeIf { it.isNotBlank() } ?: globalSoundUri)
            ?.takeIf { it.isNotBlank() && it != SYSTEM_DEFAULT }
}
