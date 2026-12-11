package com.niupitang.service.alarmcore

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 进程内催办停止指令。完成/稍后/跳过/删除等动作写库后立刻广播给正在运行的
 * [ReminderService]，不必等它下一次轮询，避免声音与通知多响一拍。
 */
@Singleton
class ReminderCommandBus @Inject constructor() {
    private val _stops = MutableSharedFlow<Long>(extraBufferCapacity = 32)
    val stops: SharedFlow<Long> = _stops.asSharedFlow()

    fun stop(taskId: Long) {
        _stops.tryEmit(taskId)
    }
}
