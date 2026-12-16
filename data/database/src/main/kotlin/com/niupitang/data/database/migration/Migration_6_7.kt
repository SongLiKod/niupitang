package com.niupitang.data.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v7：独立请假管理模块，一个请假区间可关联多个任务；并把旧的任务级请假迁移进来。 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS leave_plan (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "start_date TEXT NOT NULL, " +
                "end_date TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL, " +
                "updated_at INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS leave_task (" +
                "leave_id INTEGER NOT NULL, " +
                "task_id INTEGER NOT NULL, " +
                "PRIMARY KEY(leave_id, task_id), " +
                "FOREIGN KEY(leave_id) REFERENCES leave_plan(id) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(task_id) REFERENCES task(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_leave_task_task ON leave_task(task_id)")
        val now = System.currentTimeMillis()
        db.execSQL(
            "INSERT INTO leave_plan(start_date, end_date, created_at, updated_at) " +
                "SELECT DISTINCT skip_from_date, skip_until_date, $now, $now FROM task " +
                "WHERE skip_from_date IS NOT NULL AND skip_until_date IS NOT NULL " +
                "AND skip_from_date <= skip_until_date",
        )
        db.execSQL(
            "INSERT OR IGNORE INTO leave_task(leave_id, task_id) " +
                "SELECT p.id, t.id FROM task t INNER JOIN leave_plan p " +
                "ON p.start_date = t.skip_from_date AND p.end_date = t.skip_until_date " +
                "WHERE t.skip_from_date IS NOT NULL AND t.skip_until_date IS NOT NULL",
        )
        db.execSQL("UPDATE task SET skip_from_date = NULL, skip_until_date = NULL")
    }
}
