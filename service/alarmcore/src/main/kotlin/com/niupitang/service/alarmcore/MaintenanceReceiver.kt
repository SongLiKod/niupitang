package com.niupitang.service.alarmcore

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 重启、时区/时间变更、应用更新、精确闹钟权限变化后全量重排。 */
@AndroidEntryPoint
class MaintenanceReceiver : BroadcastReceiver() {

    @Inject lateinit var rescheduleAll: com.niupitang.domain.usecase.RescheduleAllUseCase
    @Inject lateinit var restoreMuteWindows: com.niupitang.domain.usecase.RestoreMuteWindowsUseCase
    @Inject lateinit var digestScheduler: DailyDigestScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching { restoreMuteWindows() }
                runCatching { rescheduleAll() }
                runCatching { digestScheduler.scheduleNext(context) }
                runCatching { RecoveryWorker.schedule(context) }
                // 开机/更新后把守护服务也拉起来；服务内部会再次检查开关。
                ReminderGuardService.start(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
