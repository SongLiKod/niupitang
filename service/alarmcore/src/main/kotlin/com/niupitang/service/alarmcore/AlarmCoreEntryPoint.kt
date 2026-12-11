package com.niupitang.service.alarmcore

import android.content.Context
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.TaskRepository
import com.niupitang.domain.usecase.RescheduleAllUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AlarmCoreEntryPoint {
    fun taskRepository(): TaskRepository
    fun reminderLogRepository(): ReminderLogRepository
    fun settingsRepository(): SettingsRepository
    fun notificationFactory(): NotificationFactory
    fun rescheduleAllUseCase(): RescheduleAllUseCase
    fun dailyDigestScheduler(): DailyDigestScheduler

    companion object {
        fun resolve(context: Context): AlarmCoreEntryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                AlarmCoreEntryPoint::class.java,
            )
    }
}
