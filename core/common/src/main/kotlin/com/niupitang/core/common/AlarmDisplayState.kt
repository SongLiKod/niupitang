package com.niupitang.core.common

/**
 * 全屏提醒页是否已经在屏幕上。用于避免「系统已经拉起 Activity」时又叠一层悬浮窗。
 * 只记录进程内状态；进程被杀后无意义。
 */
object AlarmDisplayState {
    @Volatile
    private var shownTaskId: Long = -1L

    /** 已经完成/稍后/跳过/放弃的提醒，任何还在路上的 Activity 都必须立刻退出。 */
    @Volatile
    private var dismissedTaskId: Long = -1L

    fun markShown(taskId: Long) {
        if (taskId > 0L) shownTaskId = taskId
    }

    fun clear(taskId: Long) {
        if (shownTaskId == taskId) shownTaskId = -1L
    }

    fun isShown(taskId: Long): Boolean = taskId > 0L && shownTaskId == taskId

    fun markDismissed(taskId: Long) {
        if (taskId > 0L) {
            dismissedTaskId = taskId
            clear(taskId)
        }
    }

    fun clearDismissed(taskId: Long) {
        if (dismissedTaskId == taskId) dismissedTaskId = -1L
    }

    fun isDismissed(taskId: Long): Boolean = taskId > 0L && dismissedTaskId == taskId
}
