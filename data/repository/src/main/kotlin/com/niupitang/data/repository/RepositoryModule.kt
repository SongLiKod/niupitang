package com.niupitang.data.repository

import com.niupitang.domain.model.BackupRepository
import com.niupitang.domain.model.CalendarRepository
import com.niupitang.domain.model.CrashReportRepository
import com.niupitang.domain.model.GeoReminderRepository
import com.niupitang.domain.model.HolidayRepository
import com.niupitang.domain.model.LeaveRepository
import com.niupitang.domain.model.LocationPresetRepository
import com.niupitang.domain.model.MuteWindowRepository
import com.niupitang.domain.model.ReminderLogRepository
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.TaskRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindTaskRepository(impl: TaskRepositoryImpl): TaskRepository

    @Binds @Singleton
    abstract fun bindLogRepository(impl: ReminderLogRepositoryImpl): ReminderLogRepository

    @Binds @Singleton
    abstract fun bindHolidayRepository(impl: HolidayRepositoryImpl): HolidayRepository

    @Binds @Singleton
    abstract fun bindCalendarRepository(impl: CalendarRepositoryImpl): CalendarRepository

    @Binds @Singleton
    abstract fun bindGeoReminderRepository(impl: GeoReminderRepositoryImpl): GeoReminderRepository

    @Binds @Singleton
    abstract fun bindLocationPresetRepository(impl: LocationPresetRepositoryImpl): LocationPresetRepository

    @Binds @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds @Singleton
    abstract fun bindCrashReportRepository(impl: CrashReportRepositoryImpl): CrashReportRepository

    @Binds @Singleton
    abstract fun bindLeaveRepository(impl: LeaveRepositoryImpl): LeaveRepository

    @Binds @Singleton
    abstract fun bindMuteWindowRepository(impl: MuteWindowRepositoryImpl): MuteWindowRepository

    @Binds @Singleton
    abstract fun bindReminderStyleRepository(impl: ReminderStyleRepositoryImpl): ReminderStyleRepository
}
