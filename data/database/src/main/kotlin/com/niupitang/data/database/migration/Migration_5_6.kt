package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v6：任务级请假区间；期间跳过提醒，过期后自动按原规则恢复。 */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN skip_from_date TEXT")
        db.execSQL("ALTER TABLE task ADD COLUMN skip_until_date TEXT")
    }
}
