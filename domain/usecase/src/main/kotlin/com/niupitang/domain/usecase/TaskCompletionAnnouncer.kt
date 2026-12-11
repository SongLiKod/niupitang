package com.niupitang.domain.usecase

import com.niupitang.domain.model.Task

/** 完成动作的音频输出端口；由 Android 层实现，避免 domain 依赖 MediaPlayer。 */
fun interface TaskCompletionAnnouncer {
    suspend fun announce(task: Task)
}
