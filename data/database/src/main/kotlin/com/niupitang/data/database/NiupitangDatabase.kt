package com.niupitang.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.niupitang.data.database.migration.MIGRATION_1_2
import com.niupitang.data.database.migration.MIGRATION_2_3
import com.niupitang.data.database.migration.MIGRATION_3_4

@Database(
    entities = [TaskEntity::class, ReminderLogEntity::class, LocationPresetEntity::class, HolidayEntity::class],
    version = 4,
    exportSchema = true,
)
abstract class NiupitangDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun reminderLogDao(): ReminderLogDao
    abstract fun locationPresetDao(): LocationPresetDao
    abstract fun holidayDao(): HolidayDao

    companion object {
        fun build(context: Context): NiupitangDatabase =
            Room.databaseBuilder(context, NiupitangDatabase::class.java, "niupitang.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
