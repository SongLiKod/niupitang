package com.niupitang.core.common

import java.util.concurrent.ConcurrentHashMap

/**
 * 全屏提醒页是否已经在屏幕上。用于避免「系统已经拉起 Activity」时又叠一层悬浮窗。
 * 只记录进程内状态；进程被杀后无意义。
 *
 * 并发提醒可能同时存在多个任务，因此这里按 taskId 分别记录，而不是只记一个槽位。
 */
object AlarmDisplayState {
    private val shownTaskIds = ConcurrentHashMap.newKeySet<Long>()
    private val dismissedTaskIds = ConcurrentHashMap.newKeySet<Long>()

    fun markShown(taskId: Long) {
        if (taskId > 0L) shownTaskIds.add(taskId)
    }

    fun clear(taskId: Long) {
        if (taskId > 0L) shownTaskIds.remove(taskId)
    }

    fun isShown(taskId: Long): Boolean = taskId > 0L && shownTaskIds.contains(taskId)

    /** 已经完成/稍后/跳过/放弃的提醒，任何还在路上的 Activity 都必须立刻退出。 */
    fun markDismissed(taskId: Long) {
        if (taskId > 0L) {
            dismissedTaskIds.add(taskId)
            shownTaskIds.remove(taskId)
        }
    }

    fun clearDismissed(taskId: Long) {
        if (taskId > 0L) dismissedTaskIds.remove(taskId)
    }

    fun isDismissed(taskId: Long): Boolean = taskId > 0L && dismissedTaskIds.contains(taskId)

    /** 进程级清理：停止全部提醒或服务销毁时调用。 */
    fun reset() {
        shownTaskIds.clear()
        dismissedTaskIds.clear()
    }
}
