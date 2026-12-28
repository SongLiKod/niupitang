package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v11：任务级全屏提醒样式：跟随全局 / 指定样式 / 分类随机。 */
val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task ADD COLUMN fullscreen_style_mode TEXT NOT NULL DEFAULT 'DEFAULT'")
        db.execSQL("ALTER TABLE task ADD COLUMN fullscreen_style_id TEXT")
        db.execSQL("ALTER TABLE task ADD COLUMN fullscreen_random_category TEXT")
    }
}
