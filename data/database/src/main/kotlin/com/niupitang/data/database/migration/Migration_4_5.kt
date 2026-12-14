package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v5：位置提醒（Geofencing）。 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS geo_reminder (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "title TEXT NOT NULL, " +
                "note TEXT, " +
                "preset_id INTEGER NOT NULL, " +
                "trigger_type TEXT NOT NULL, " +
                "radius_meters INTEGER NOT NULL, " +
                "enabled INTEGER NOT NULL, " +
                "last_triggered_at INTEGER, " +
                "created_at INTEGER NOT NULL, " +
                "updated_at INTEGER NOT NULL)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_geo_preset ON geo_reminder(preset_id)")
    }
}
