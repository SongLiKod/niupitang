package com.niupitang.data.repository

import com.niupitang.data.database.LocationPresetEntity
import com.niupitang.data.database.GeoReminderEntity
import com.niupitang.data.database.ReminderLogEntity
import com.niupitang.data.database.TaskEntity
import com.niupitang.domain.model.HolidayType
import com.niupitang.domain.model.HolidayEntry
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.HolidayPolicy
import com.niupitang.domain.model.GeoReminder
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderChannel
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskFullscreenStyleMode
import com.niupitang.domain.model.ReminderStyleCategory
import com.niupitang.domain.model.TaskState
import java.time.Instant
import java.time.LocalDate

fun TaskEntity.toDomain(): Task = Task(
    id = id,
    title = title,
    note = note,
    enabled = enabled,
    strengthLevel = enumOrDefault(strengthLevel, StrengthLevel.L2),
    autoEscalate = autoEscalate,
    nagLimitDaily = nagLimitDaily,
    forceLoud = forceLoud,
    muted = muted,
    important = important,
    fullscreenStyleMode = enumOrDefault(fullscreenStyleMode, TaskFullscreenStyleMode.DEFAULT),
    fullscreenStyleId = fullscreenStyleId,
    fullscreenRandomCategory = fullscreenRandomCategory?.let {
        runCatching { ReminderStyleCategory.valueOf(it) }.getOrNull()
    },
    state = enumOrDefault(state, TaskState.SCHEDULED),
    triggerHour = triggerHour,
    triggerMinute = triggerMinute,
    ruleType = enumOrDefault(ruleType, RuleType.DAILY),
    weekdaysMask = weekdaysMask,
    intervalN = intervalN,
    intervalUnit = enumOrDefault(intervalUnit ?: "DAY", IntervalUnit.DAY),
    startDate = startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    endDate = endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    maxOccurrences = maxOccurrences,
    doneOccurrences = doneOccurrences,
    holidayPolicy = enumOrDefault(holidayPolicy, HolidayPolicy.IGNORE),
    preAlertMinutes = preAlertMinutes,
    repeatIntervalMinutes = repeatIntervalMin,
    snoozeMinutes = snoozeMinutes,
    soundUri = soundUri,
    appPackage = appPackage,
    appDeeplink = appDeeplink,
    appLabel = appLabel,
    locationPresetId = locationPresetId,
    skipFromDate = skipFromDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    skipUntilDate = skipUntilDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    nextFireAt = nextFireAt?.let { Instant.ofEpochMilli(it) },
    lastFireAt = lastFireAt?.let { Instant.ofEpochMilli(it) },
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun Task.toEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    note = note,
    enabled = enabled,
    strengthLevel = strengthLevel.name,
    autoEscalate = autoEscalate,
    nagLimitDaily = nagLimitDaily,
    forceLoud = forceLoud,
    muted = muted,
    important = important,
    fullscreenStyleMode = fullscreenStyleMode.name,
    fullscreenStyleId = fullscreenStyleId,
    fullscreenRandomCategory = fullscreenRandomCategory?.name,
    state = state.name,
    triggerHour = triggerHour,
    triggerMinute = triggerMinute,
    ruleType = ruleType.name,
    weekdaysMask = weekdaysMask,
    intervalN = intervalN,
    intervalUnit = intervalUnit.name,
    startDate = startDate?.toString(),
    endDate = endDate?.toString(),
    maxOccurrences = maxOccurrences,
    doneOccurrences = doneOccurrences,
    holidayPolicy = holidayPolicy.name,
    preAlertMinutes = preAlertMinutes,
    repeatIntervalMin = repeatIntervalMinutes,
    snoozeMinutes = snoozeMinutes,
    soundUri = soundUri,
    appPackage = appPackage,
    appDeeplink = appDeeplink,
    appLabel = appLabel,
    locationPresetId = locationPresetId,
    skipFromDate = skipFromDate?.toString(),
    skipUntilDate = skipUntilDate?.toString(),
    nextFireAt = nextFireAt?.toEpochMilli(),
    lastFireAt = lastFireAt?.toEpochMilli(),
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)

fun ReminderLogEntity.toDomain(): ReminderLog = ReminderLog(
    id = id,
    taskId = taskId,
    firedAt = Instant.ofEpochMilli(firedAt),
    expectedAt = expectedAt?.let { Instant.ofEpochMilli(it) },
    channel = enumOrDefault(channel, ReminderChannel.NOTIFICATION),
    strength = enumOrDefault(strength, StrengthLevel.L2),
    action = action?.let { enumOrDefault(it, ReminderAction.IGNORED) },
    attemptNo = attemptNo,
    launchResult = launchResult?.let { enumOrDefault(it, LaunchResult.NONE) },
    ackAt = ackAt?.let { Instant.ofEpochMilli(it) },
)

fun ReminderLog.toEntity(): ReminderLogEntity = ReminderLogEntity(
    id = id,
    taskId = taskId,
    firedAt = firedAt.toEpochMilli(),
    expectedAt = expectedAt?.toEpochMilli(),
    channel = channel.name,
    strength = strength.name,
    action = action?.name,
    attemptNo = attemptNo,
    launchResult = launchResult?.name,
    ackAt = ackAt?.toEpochMilli(),
)

fun LocationPresetEntity.toDomain(): LocationPreset = LocationPreset(
    id = id,
    name = name,
    lat = lat,
    lng = lng,
    address = address,
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun LocationPreset.toEntity(): LocationPresetEntity = LocationPresetEntity(
    id = id,
    name = name,
    lat = lat,
    lng = lng,
    address = address,
    updatedAt = updatedAt.toEpochMilli(),
)

fun com.niupitang.data.database.HolidayEntity.toDomain(): HolidayEntry = HolidayEntry(
    date = date,
    name = name,
    type = enumOrDefault(type, HolidayType.HOLIDAY),
)

fun GeoReminderEntity.toDomain(): GeoReminder = GeoReminder(
    id = id,
    title = title,
    note = note,
    presetId = presetId,
    trigger = enumOrDefault(triggerType, GeoTrigger.ENTER),
    radiusMeters = radiusMeters,
    enabled = enabled,
    lastTriggeredAt = lastTriggeredAt?.let(Instant::ofEpochMilli),
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun GeoReminder.toEntity(): GeoReminderEntity = GeoReminderEntity(
    id = id,
    title = title,
    note = note,
    presetId = presetId,
    triggerType = trigger.name,
    radiusMeters = radiusMeters,
    enabled = enabled,
    lastTriggeredAt = lastTriggeredAt?.toEpochMilli(),
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)

inline fun <reified T : Enum<T>> enumOrDefault(value: String, default: T): T =
    runCatching { enumValueOf<T>(value) }.getOrDefault(default)
