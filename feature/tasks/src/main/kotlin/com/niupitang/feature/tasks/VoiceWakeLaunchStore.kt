package com.niupitang.feature.tasks

import javax.inject.Inject
import javax.inject.Singleton

/** 语音唤醒服务带到语音页的一次性请求；空文本表示「只听到唤醒词，直接开始听」。 */
data class VoiceWakeLaunch(val text: String)

/**
 * 跨 Activity/Compose 的一次性交接。
 *
 * 服务只负责把唤醒词后面的文本塞进 Intent；真正消费在语音页 ViewModel 创建时。
 * 这样避免把长文本编码进导航路由，也不会在重组时重复解析。
 */
@Singleton
class VoiceWakeLaunchStore @Inject constructor() {

    private var pending: String? = null

    @Synchronized
    fun offer(text: String) {
        pending = text
    }

    @Synchronized
    fun consume(): VoiceWakeLaunch? {
        val text = pending ?: return null
        pending = null
        return VoiceWakeLaunch(text)
    }
}
