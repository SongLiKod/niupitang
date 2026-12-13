package com.niupitang.feature.tasks

import com.niupitang.domain.model.Task
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 语音页和任务编辑页之间的一次性交接。
 *
 * 不持久化：只用于「听懂了 → 去完整编辑」这一跳。进程被杀时丢弃，
 * 避免把半成品任务误当成用户草稿。
 */
@Singleton
class VoiceDraftStore @Inject constructor() {

    private var pending: Task? = null

    @Synchronized
    fun put(task: Task) {
        pending = task
    }

    @Synchronized
    fun consume(): Task? {
        val task = pending
        pending = null
        return task
    }
}
