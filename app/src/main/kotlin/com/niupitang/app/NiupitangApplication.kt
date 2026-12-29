package com.niupitang.app

import android.app.Application
import com.niupitang.domain.model.CrashReportRepository
import com.niupitang.domain.model.REMINDER_LOG_RETENTION_DAYS
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.RescheduleAllUseCase
import com.niupitang.domain.usecase.RestoreMuteWindowsUseCase
import com.niupitang.domain.usecase.VoicePrompt
import com.niupitang.service.alarmcore.BuiltInVoiceSynthesizer
import com.niupitang.service.alarmcore.DailyDigestScheduler
import com.niupitang.service.alarmcore.NotificationFactory
import com.niupitang.service.alarmcore.RecoveryWorker
import com.niupitang.service.alarmcore.ReminderGuardService
import com.niupitang.service.alarmcore.UnlockReminderCoordinator
import com.niupitang.service.location.GeoFenceManager
import com.niupitang.widget.TodayWidgetProvider
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@HiltAndroidApp
class NiupitangApplication : Application() {

    @Inject lateinit var rescheduleAll: RescheduleAllUseCase
    @Inject lateinit var restoreMuteWindows: RestoreMuteWindowsUseCase
    @Inject lateinit var digestScheduler: DailyDigestScheduler
    @Inject lateinit var notificationFactory: NotificationFactory
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var taskRepository: TaskRepository
    @Inject lateinit var logRepository: ReminderLogRepository
    @Inject lateinit var unlockCoordinator: UnlockReminderCoordinator
    @Inject lateinit var crashReportRepository: CrashReportRepository
    @Inject lateinit var voicePrompt: VoicePrompt
    @Inject lateinit var builtInVoiceSynthesizer: BuiltInVoiceSynthesizer
    @Inject lateinit var geoFenceManager: GeoFenceManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // 尽早安装，才能兜住启动阶段的崩溃；默认关闭，读取到用户设置后再开启。
        runCatching { crashReportRepository.install() }
        runCatching { notificationFactory.createChannels() }
        // ACTION_USER_PRESENT 只能动态注册；进程活着时兜住 L4「每次解锁复现」。
        runCatching { unlockCoordinator.ensureRegistered() }
        scope.launch {
            runCatching {
                logRepository.pruneBefore(
                    Instant.now().minus(REMINDER_LOG_RETENTION_DAYS, ChronoUnit.DAYS),
                )
            }
            runCatching { restoreMuteWindows() }
            runCatching { rescheduleAll() }
            runCatching { digestScheduler.scheduleNext() }
            runCatching { RecoveryWorker.schedule(this@NiupitangApplication) }
            runCatching { geoFenceManager.syncAll() }
        }
        // 崩溃日志只在本机留存；开关关闭时处理器直接透传，不写文件。
        scope.launch {
            settingsRepository.settings
                .map { it.crashReportOptIn }
                .distinctUntilChanged()
                .collect { enabled -> crashReportRepository.setEnabled(enabled) }
        }
        // 新建/修改/完成/稍后任务后立刻刷新桌面小组件，不要等系统 30 分钟周期。
        scope.launch {
            taskRepository.observeAll()
                .distinctUntilChanged()
                .collect {
                    runCatching {
                        TodayWidgetProvider.updateAll(this@NiupitangApplication)
                    }
                }
        }
        // 切换主题（含自定义色与跟随系统深浅色）后同步刷新桌面小组件。
        scope.launch {
            settingsRepository.settings
                .map {
                    listOf(
                        it.themeId,
                        it.themeMode,
                        it.customSeedArgb,
                        it.customBgArgb,
                    )
                }
                .distinctUntilChanged()
                .collect {
                    runCatching {
                        TodayWidgetProvider.updateAll(this@NiupitangApplication)
                    }
                }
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
