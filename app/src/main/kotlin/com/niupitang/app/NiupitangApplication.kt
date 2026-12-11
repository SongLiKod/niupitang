package com.niupitang.app

import android.app.Application
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.RescheduleAllUseCase
import com.niupitang.service.alarmcore.DailyDigestScheduler
import com.niupitang.service.alarmcore.NotificationFactory
import com.niupitang.service.alarmcore.RecoveryWorker
import com.niupitang.service.alarmcore.ReminderGuardService
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class NiupitangApplication : Application() {

    @Inject lateinit var rescheduleAll: RescheduleAllUseCase
    @Inject lateinit var digestScheduler: DailyDigestScheduler
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var taskRepository: TaskRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        runCatching { notificationFactory.createChannels() }
        scope.launch {
            runCatching { rescheduleAll() }
            runCatching { digestScheduler.scheduleNext(this@NiupitangApplication) }
            runCatching { RecoveryWorker.schedule(this@NiupitangApplication) }
        }
        // 守护开关是用户级设置：开启时尽量常驻，关闭时立即撤掉通知。
        // 进程若是由闹钟/广播在后台拉起，startForegroundService 可能被系统拒绝，
        // ReminderGuardService.start 内部已 runCatching，不会影响主提醒链路。
        scope.launch {
            combine(
                settingsRepository.settings.map { it.guardServiceEnabled },
                taskRepository.observeEnabled(),
            ) { enabled, tasks -> enabled && tasks.isNotEmpty() }
                .distinctUntilChanged()
                .collect { active ->
                    if (active) {
                        ReminderGuardService.start(this@NiupitangApplication)
                    } else {
                        ReminderGuardService.stop(this@NiupitangApplication)
                    }
                }
        }
    }
}
