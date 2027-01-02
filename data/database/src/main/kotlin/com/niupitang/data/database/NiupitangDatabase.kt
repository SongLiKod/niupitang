package com.niupitang.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.niupitang.data.database.migration.MIGRATION_1_2
import com.niupitang.data.database.migration.MIGRATION_2_3
import com.niupitang.data.database.migration.MIGRATION_3_4
import com.niupitang.data.database.migration.MIGRATION_4_5
import com.niupitang.data.database.migration.MIGRATION_5_6
import com.niupitang.data.database.migration.MIGRATION_6_7
import com.niupitang.data.database.migration.MIGRATION_7_8
import com.niupitang.data.database.migration.MIGRATION_8_9
import com.niupitang.data.database.migration.MIGRATION_9_10
import com.niupitang.data.database.migration.MIGRATION_10_11
import com.niupitang.data.database.migration.MIGRATION_11_12

@Database(
    entities = [
        TaskEntity::class,
        ReminderLogEntity::class,
        LocationPresetEntity::class,
        HolidayEntity::class,
        GeoReminderEntity::class,
        LeavePlanEntity::class,
        LeaveTaskEntity::class,
        MuteWindowEntity::class,
        ReminderStyleEntity::class,
    ],
    version = 12,
    exportSchema = true,
)
abstract class NiupitangDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun locationPresetDao(): LocationPresetDao
    abstract fun holidayDao(): HolidayDao
    abstract fun geoReminderDao(): GeoReminderDao
    abstract fun leaveDao(): LeaveDao
    abstract fun muteWindowDao(): MuteWindowDao
    abstract fun reminderStyleDao(): ReminderStyleDao

    companion object {
        fun build(context: Context): NiupitangDatabase =
            Room.databaseBuilder(context, NiupitangDatabase::class.java, "niupitang.db")
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                )
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
