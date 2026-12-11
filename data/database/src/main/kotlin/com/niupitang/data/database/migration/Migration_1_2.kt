package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v2：开放「强制出声」与准点率统计所需的预期触发时间。 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN force_loud INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE reminder_log ADD COLUMN expected_at INTEGER")
    }
}
