package com.niupitang.data.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "task",
    indices = [Index(value = ["next_fire_at"], name = "idx_task_next_fire")],
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "note") val note: String? = null,
    @ColumnInfo(name = "enabled") val enabled: Boolean = true,
    @ColumnInfo(name = "strength_level") val strengthLevel: String = "L2",
    @ColumnInfo(name = "auto_escalate") val autoEscalate: Boolean = true,
    @ColumnInfo(name = "nag_limit_daily") val nagLimitDaily: Int = 20,
    @ColumnInfo(name = "force_loud") val forceLoud: Boolean = false,
    @ColumnInfo(name = "muted") val muted: Boolean = false,
    @ColumnInfo(name = "important") val important: Boolean = false,
    @ColumnInfo(name = "fullscreen_style_mode") val fullscreenStyleMode: String = "DEFAULT",
    @ColumnInfo(name = "fullscreen_style_id") val fullscreenStyleId: String? = null,
    @ColumnInfo(name = "fullscreen_random_category") val fullscreenRandomCategory: String? = null,
    @ColumnInfo(name = "state") val state: String = "SCHEDULED",
    @ColumnInfo(name = "trigger_hour") val triggerHour: Int,
    @ColumnInfo(name = "trigger_minute") val triggerMinute: Int,
    @ColumnInfo(name = "rule_type") val ruleType: String,
    @ColumnInfo(name = "weekdays_mask") val weekdaysMask: Int = 0,
    @ColumnInfo(name = "interval_n") val intervalN: Int = 1,
    @ColumnInfo(name = "interval_unit") val intervalUnit: String? = "DAY",
    @ColumnInfo(name = "start_date") val startDate: String? = null,
    @ColumnInfo(name = "end_date") val endDate: String? = null,
    @ColumnInfo(name = "max_occurrences") val maxOccurrences: Int? = null,
    @ColumnInfo(name = "done_occurrences") val doneOccurrences: Int = 0,
    @ColumnInfo(name = "holiday_policy") val holidayPolicy: String = "IGNORE",
    @ColumnInfo(name = "pre_alert_minutes") val preAlertMinutes: Int = 0,
    @ColumnInfo(name = "repeat_interval_min") val repeatIntervalMin: Int = 5,
    @ColumnInfo(name = "snooze_minutes") val snoozeMinutes: Int = 10,
    @ColumnInfo(name = "sound_uri") val soundUri: String? = null,
    @ColumnInfo(name = "app_package") val appPackage: String? = null,
    @ColumnInfo(name = "app_deeplink") val appDeeplink: String? = null,
    @ColumnInfo(name = "app_label") val appLabel: String? = null,
    @ColumnInfo(name = "location_preset_id") val locationPresetId: Long? = null,
    @ColumnInfo(name = "skip_from_date") val skipFromDate: String? = null,
    @ColumnInfo(name = "skip_until_date") val skipUntilDate: String? = null,
    @ColumnInfo(name = "next_fire_at") val nextFireAt: Long? = null,
    @ColumnInfo(name = "last_fire_at") val lastFireAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "reminder_log",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [
        Index(value = ["task_id"]),
        Index(value = ["fired_at"], name = "idx_log_fired_at"),
    ],
)
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "task_id") val taskId: Long,
    @ColumnInfo(name = "fired_at") val firedAt: Long,
    @ColumnInfo(name = "expected_at") val expectedAt: Long? = null,
    @ColumnInfo(name = "channel") val channel: String,
    @ColumnInfo(name = "strength") val strength: String,
    @ColumnInfo(name = "action") val action: String? = null,
    @ColumnInfo(name = "attempt_no") val attemptNo: Int = 1,
    @ColumnInfo(name = "launch_result") val launchResult: String? = null,
    @ColumnInfo(name = "ack_at") val ackAt: Long? = null,
)

@Entity(tableName = "location_preset")
data class LocationPresetEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "lat") val lat: Double,
    @ColumnInfo(name = "lng") val lng: Double,
    @ColumnInfo(name = "address") val address: String? = null,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "holiday")
data class HolidayEntity(
    @PrimaryKey @ColumnInfo(name = "date") val date: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "type") val type: String,
)

@Entity(
    tableName = "geo_reminder",
    indices = [Index(value = ["preset_id"], name = "idx_geo_preset")],
)
data class GeoReminderEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0L,
    @ColumnInfo(name = "title") val title: String,
    @ColumnInfo(name = "note") val note: String? = null,
    @ColumnInfo(name = "preset_id") val presetId: Long,
    @ColumnInfo(name = "trigger_type") val triggerType: String = "ENTER",
    @ColumnInfo(name = "radius_meters") val radiusMeters: Int = 200,
    @ColumnInfo(name = "enabled") val enabled: Boolean = true,
    @ColumnInfo(name = "last_triggered_at") val lastTriggeredAt: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)


@Entity(tableName = "mute_window")
data class MuteWindowEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "start_at") val startAt: Long,
    @ColumnInfo(name = "end_at") val endAt: Long,
    @ColumnInfo(name = "label") val label: String? = null,
    @ColumnInfo(name = "source") val source: String = "CUSTOM",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(tableName = "leave_plan")
data class LeavePlanEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "id") val id: Long = 0,
    @ColumnInfo(name = "start_date") val startDate: String,
    @ColumnInfo(name = "end_date") val endDate: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "leave_task",
    primaryKeys = ["leave_id", "task_id"],
    foreignKeys = [
        ForeignKey(
            entity = LeavePlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["leave_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["task_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["task_id"], name = "idx_leave_task_task")],
)
data class LeaveTaskEntity(
    @ColumnInfo(name = "leave_id") val leaveId: Long,
    @ColumnInfo(name = "task_id") val taskId: Long,
)

@Entity(tableName = "reminder_style")
data class ReminderStyleEntity(
    @PrimaryKey @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "description") val description: String = "",
    @ColumnInfo(name = "category") val category: String,
    @ColumnInfo(name = "background_type") val backgroundType: String,
    @ColumnInfo(name = "built_in_style") val builtInStyle: String? = null,
    @ColumnInfo(name = "media_path") val mediaPath: String? = null,
    @ColumnInfo(name = "image_paths") val imagePaths: String = "",
    @ColumnInfo(name = "web_url") val webUrl: String? = null,
    @ColumnInfo(name = "source_url") val sourceUrl: String? = null,
    @ColumnInfo(name = "scale_mode") val scaleMode: String = "COVER",
    @ColumnInfo(name = "muted") val muted: Boolean = true,
    @ColumnInfo(name = "loop") val loop: Boolean = true,
    @ColumnInfo(name = "overlay_alpha") val overlayAlpha: Float = 0.42f,
    @ColumnInfo(name = "blur_radius_dp") val blurRadiusDp: Float = 0f,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)
