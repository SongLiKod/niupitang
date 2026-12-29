package com.niupitang.domain.model

/**
 * 任务提醒与模拟定位之间的桥接钩子；具体实现位于 service:location。
 *
 * 任务提醒触发时接管模拟定位，完成/稍后/跳过/放弃/暂停/删除后释放。
 */
interface TaskMockLocationHook {
    /** 提醒触发时使用任务绑定的常用地点开始模拟；总开关关闭或未授权时静默跳过。 */
    suspend fun startForTask(task: Task)

    /** 释放指定任务占用的模拟定位；多个任务同时催办时回落到仍有绑定的提醒。 */
    fun stopForTask(taskId: Long)
}
