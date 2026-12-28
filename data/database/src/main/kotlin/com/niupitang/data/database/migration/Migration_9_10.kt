package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v10：全屏提醒样式中心；自定义样式存本地，内置样式仍由枚举提供。 */
val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminder_style` (
                `id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `description` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `background_type` TEXT NOT NULL,
                `built_in_style` TEXT,
                `media_path` TEXT,
                `image_paths` TEXT NOT NULL,
                `web_url` TEXT,
                `source_url` TEXT,
                `scale_mode` TEXT NOT NULL,
                `muted` INTEGER NOT NULL,
                `loop` INTEGER NOT NULL,
                `overlay_alpha` REAL NOT NULL,
                `blur_radius_dp` REAL NOT NULL,
                `created_at` INTEGER NOT NULL,
                `updated_at` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
    }
}
