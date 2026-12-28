package com.niupitang.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task ORDER BY enabled DESC, next_fire_at ASC, created_at DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM task WHERE enabled = 1 ORDER BY next_fire_at ASC")
    fun observeEnabled(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM task WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT * FROM task")
    suspend fun getAll(): List<TaskEntity>

    @Query("SELECT * FROM task WHERE enabled = 1")
    suspend fun getEnabled(): List<TaskEntity>

    @Query("SELECT * FROM task WHERE state = 'AWAITING_ACK'")
    suspend fun getAwaitingAck(): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM task WHERE strength_level = :level")
    suspend fun countLevel(level: String): Int

    @Insert
    suspend fun insert(entity: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(entities: List<TaskEntity>)

    @Update
    suspend fun update(entity: TaskEntity)

    @Update
    suspend fun updateAll(entities: List<TaskEntity>)

    @Query("DELETE FROM task WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ReminderLogDao {
    @Query("SELECT * FROM reminder_log WHERE fired_at >= :since ORDER BY fired_at DESC")
    fun observeSince(since: Long): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_log WHERE task_id = :taskId ORDER BY fired_at DESC LIMIT :limit")
    fun observeForTask(taskId: Long, limit: Int): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_log ORDER BY fired_at DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ReminderLogEntity>

    @Query("SELECT * FROM reminder_log ORDER BY fired_at ASC")
    suspend fun getAll(): List<ReminderLogEntity>

    @Insert
    suspend fun insert(entity: ReminderLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ReminderLogEntity>)

    @Query(
        "UPDATE reminder_log SET launch_result = :result WHERE id = " +
            "(SELECT id FROM reminder_log WHERE task_id = :taskId ORDER BY fired_at DESC LIMIT 1)"
    )
    suspend fun updateLatestLaunchResult(taskId: Long, result: String)

    @Query("DELETE FROM reminder_log WHERE fired_at < :cutoff")
    suspend fun deleteBefore(cutoff: Long): Int

    @Query("DELETE FROM reminder_log")
    suspend fun clear()
}

@Dao
interface LocationPresetDao {
    @Query("SELECT * FROM location_preset ORDER BY updated_at DESC")
    fun observeAll(): Flow<List<LocationPresetEntity>>

    @Query("SELECT * FROM location_preset ORDER BY updated_at DESC")
    suspend fun getAll(): List<LocationPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LocationPresetEntity): Long

    @Query("DELETE FROM location_preset WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holiday ORDER BY date ASC")
    suspend fun getAll(): List<HolidayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<HolidayEntity>)

    @Query("SELECT COUNT(*) FROM holiday")
    suspend fun count(): Int
}

@Dao
interface GeoReminderDao {
    @Query("SELECT * FROM geo_reminder ORDER BY enabled DESC, updated_at DESC")
    fun observeAll(): Flow<List<GeoReminderEntity>>

    @Query("SELECT * FROM geo_reminder")
    suspend fun getAll(): List<GeoReminderEntity>

    @Query("SELECT * FROM geo_reminder WHERE id = :id")
    suspend fun get(id: Long): GeoReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: GeoReminderEntity): Long

    @Query("DELETE FROM geo_reminder WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE geo_reminder SET last_triggered_at = :at, updated_at = :at WHERE id = :id")
    suspend fun markTriggered(id: Long, at: Long)
}


@Dao
interface MuteWindowDao {
    @Query("SELECT * FROM mute_window ORDER BY start_at ASC, id ASC")
    fun observeAll(): Flow<List<MuteWindowEntity>>

    @Query("SELECT * FROM mute_window ORDER BY start_at ASC, id ASC")
    suspend fun getAll(): List<MuteWindowEntity>

    @Query("SELECT * FROM mute_window WHERE id = :id")
    suspend fun get(id: Long): MuteWindowEntity?

    @Query("SELECT * FROM mute_window WHERE start_at <= :now AND end_at > :now ORDER BY end_at ASC")
    suspend fun activeAt(now: Long): List<MuteWindowEntity>

    @Insert
    suspend fun insert(entity: MuteWindowEntity): Long

    @Update
    suspend fun update(entity: MuteWindowEntity)

    @Query("DELETE FROM mute_window WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM mute_window")
    suspend fun deleteAll()

    @Query("DELETE FROM mute_window WHERE end_at <= :now")
    suspend fun deleteEnded(now: Long): Int
}

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leave_plan ORDER BY start_date DESC, id DESC")
    fun observePlans(): Flow<List<LeavePlanEntity>>

    @Query("SELECT * FROM leave_task")
    fun observeLinks(): Flow<List<LeaveTaskEntity>>

    @Query("SELECT * FROM leave_plan ORDER BY start_date DESC, id DESC")
    suspend fun getAll(): List<LeavePlanEntity>

    @Query("SELECT * FROM leave_plan WHERE id = :id")
    suspend fun get(id: Long): LeavePlanEntity?

    @Query("SELECT * FROM leave_task WHERE leave_id = :leaveId")
    suspend fun linksForPlan(leaveId: Long): List<LeaveTaskEntity>

    @Query(
        "SELECT p.* FROM leave_plan p INNER JOIN leave_task l ON p.id = l.leave_id " +
            "WHERE l.task_id = :taskId ORDER BY p.start_date ASC"
    )
    suspend fun plansForTask(taskId: Long): List<LeavePlanEntity>

    @Insert
    suspend fun insertPlan(entity: LeavePlanEntity): Long

    @Update
    suspend fun updatePlan(entity: LeavePlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLinks(links: List<LeaveTaskEntity>)

    @Query("DELETE FROM leave_task WHERE leave_id = :leaveId")
    suspend fun deleteLinks(leaveId: Long)

    @Query("DELETE FROM leave_plan WHERE id = :id")
    suspend fun deletePlan(id: Long)

    @Query("DELETE FROM leave_task")
    suspend fun deleteAllLinks()

    @Query("DELETE FROM leave_plan")
    suspend fun deleteAllPlans()
}

@Dao
interface ReminderStyleDao {
    @Query("SELECT * FROM reminder_style ORDER BY updated_at DESC, id DESC")
    fun observeAll(): Flow<List<ReminderStyleEntity>>

    @Query("SELECT * FROM reminder_style ORDER BY updated_at DESC, id DESC")
    suspend fun getAll(): List<ReminderStyleEntity>

    @Query("SELECT * FROM reminder_style WHERE id = :id")
    suspend fun get(id: String): ReminderStyleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ReminderStyleEntity)

    @Query("DELETE FROM reminder_style WHERE id = :id")
    suspend fun delete(id: String)
}
