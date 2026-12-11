package com.niupitang.service.launcher

import com.niupitang.domain.model.Task
import kotlinx.coroutines.delay
import javax.inject.Inject

/** 提醒后延迟 1.2s 拉起目标应用，避免与本应用全屏页抢占前台。 */
class LaunchCoordinator @Inject constructor(
    private val appLauncher: AppLauncher,
) {
    suspend fun launchIfNeeded(task: Task): com.niupitang.domain.model.LaunchResult {
        if (task.appPackage == null) return com.niupitang.domain.model.LaunchResult.NONE
        delay(1200)
        return appLauncher.launch(task)
    }
}
