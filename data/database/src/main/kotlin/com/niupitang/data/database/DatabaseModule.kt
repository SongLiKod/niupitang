package com.niupitang.data.database

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): NiupitangDatabase =
        NiupitangDatabase.build(context)

    @Provides fun provideTaskDao(db: NiupitangDatabase): TaskDao = db.taskDao()
    @Provides fun provideLogDao(db: NiupitangDatabase): ReminderLogDao = db.reminderLogDao()
    @Provides fun provideLocationDao(db: NiupitangDatabase): LocationPresetDao = db.locationPresetDao()
    @Provides fun provideHolidayDao(db: NiupitangDatabase): HolidayDao = db.holidayDao()
    @Provides fun provideGeoReminderDao(db: NiupitangDatabase): GeoReminderDao = db.geoReminderDao()
    @Provides fun provideLeaveDao(db: NiupitangDatabase): LeaveDao = db.leaveDao()
    @Provides fun provideMuteWindowDao(db: NiupitangDatabase): MuteWindowDao = db.muteWindowDao()
    @Provides fun provideReminderStyleDao(db: NiupitangDatabase): ReminderStyleDao = db.reminderStyleDao()
}
