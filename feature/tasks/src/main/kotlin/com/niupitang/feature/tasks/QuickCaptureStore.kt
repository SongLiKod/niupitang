package com.niupitang.feature.tasks

/** MainActivity 到任务编辑页的一次性快捷捕获草稿（分享文本 / 磁贴 / 小组件）。 */
object QuickCaptureStore {
    private var pending: String? = null

    fun offer(text: String) {
        pending = text.trim()
    }

    fun consume(): String? {
        val value = pending
        pending = null
        return value
    }
}
