package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v4：提醒日志按触发时间查询与清理，补 fired_at 索引。 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_log_fired_at ON reminder_log(fired_at)")
    }
}
