package com.niupitang.data.repository

import com.niupitang.data.database.GeoReminderEntity
import com.niupitang.data.database.LocationPresetEntity
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.model.ThemeMode
import kotlinx.serialization.Serializable

@Serializable
data class BackupTask(
    val id: Long,
    val title: String,
    val note: String? = null,
    val enabled: Boolean = true,
    val strengthLevel: String = "L2",
    val autoEscalate: Boolean = true,
    val nagLimitDaily: Int = 20,
    val forceLoud: Boolean = false,
    val muted: Boolean = false,
    val important: Boolean = false,
    val fullscreenStyleMode: String = "DEFAULT",
    val fullscreenStyleId: String? = null,
    val fullscreenRandomCategory: String? = null,
    val state: String = "SCHEDULED",
    val triggerHour: Int,
    val triggerMinute: Int,
    val ruleType: String,
    val weekdaysMask: Int = 0,
    val intervalN: Int = 1,
    val intervalUnit: String? = "DAY",
    val startDate: String? = null,
    val endDate: String? = null,
    val maxOccurrences: Int? = null,
    val doneOccurrences: Int = 0,
    val holidayPolicy: String = "IGNORE",
    val preAlertMinutes: Int = 0,
    val repeatIntervalMinutes: Int = 5,
    val snoozeMinutes: Int = 10,
    val soundUri: String? = null,
    val appPackage: String? = null,
    val appDeeplink: String? = null,
    val appLabel: String? = null,
    val locationPresetId: Long? = null,
    val skipFromDate: String? = null,
    val skipUntilDate: String? = null,
    val nextFireAt: Long? = null,
    val lastFireAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupLog(
    val id: Long,
    val taskId: Long,
    val firedAt: Long,
    val expectedAt: Long? = null,
    val channel: String,
    val strength: String,
    val action: String? = null,
    val attemptNo: Int = 1,
    val launchResult: String? = null,
    val ackAt: Long? = null,
)

/** JSON 备份里的全局配置，字段与 DataStore 中的 AppSettings 一一对应。 */
@Serializable
data class BackupSettings(
    val themeId: String = ThemeId.CARAMEL_PAPER.name,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val alarmVisualStyle: String = AlarmVisualStyle.STICKY_THREAD.name,
    val selectedReminderStyleId: String? = null,
    val disabledBuiltInStyleIds: List<String> = emptyList(),
    val customSeedArgb: Long = 0xFFC87A33,
    val customBgArgb: Long = 0xFFF7F2E8,
    val defaultStrength: String = StrengthLevel.L2.name,
    val defaultRepeatIntervalMinutes: Int = 5,
    val defaultSnoozeMinutes: Int = 10,
    val holdToCompleteMillis: Int = 600,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 23 * 60 + 30,
    val quietEndMinute: Int = 7 * 60,
    val soundUri: String? = null,
    val completionSoundEnabled: Boolean = true,
    val dailyDigestEnabled: Boolean = true,
    val dailyDigestHour: Int = 8,
    val dailyDigestMinute: Int = 0,
    val dailyDigestStrength: String = StrengthLevel.L1.name,
    val autoEscalateDefault: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val levelIntroShown: Boolean = false,
    val l4WarningAccepted: Boolean = false,
    val mockLocationEnabled: Boolean = false,
    val guardServiceEnabled: Boolean = true,
    val crashReportOptIn: Boolean = false,
    val appLinkConfigUrl: String? = null,
    val voiceWakeEnabled: Boolean = false,
    val voiceWakePhrase: String = "小唐小唐",
    val voiceInputWaitSeconds: Int = 10,
    val voiceConfirmWaitSeconds: Int = 10,
    val calendarLinkedEnabled: Boolean = false,
)

@Serializable
data class BackupLocationPreset(
    val id: Long,
    val name: String,
    val lat: Double,
    val lng: Double,
    val address: String? = null,
    val updatedAt: Long,
)

@Serializable
data class BackupGeoReminder(
    val id: Long,
    val title: String,
    val note: String? = null,
    val presetId: Long,
    val trigger: String = "ENTER",
    val radiusMeters: Int = 200,
    val enabled: Boolean = true,
    val lastTriggeredAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupFile(
    val version: Int = 2,
    val exportedAt: Long,
    val tasks: List<BackupTask> = emptyList(),
    val logs: List<BackupLog> = emptyList(),
    val settings: BackupSettings? = null,
    val locationPresets: List<BackupLocationPreset> = emptyList(),
    val geoReminders: List<BackupGeoReminder> = emptyList(),
)

fun AppSettings.toBackupSettings(): BackupSettings = BackupSettings(
    themeId = themeId.name,
    themeMode = themeMode.name,
    alarmVisualStyle = alarmVisualStyle.name,
    selectedReminderStyleId = selectedReminderStyleId,
    disabledBuiltInStyleIds = disabledBuiltInStyleIds.sorted(),
    customSeedArgb = customSeedArgb,
    customBgArgb = customBgArgb,
    defaultStrength = defaultStrength.name,
    defaultRepeatIntervalMinutes = defaultRepeatIntervalMinutes,
    defaultSnoozeMinutes = defaultSnoozeMinutes,
    holdToCompleteMillis = holdToCompleteMillis,
    quietHoursEnabled = quietHoursEnabled,
    quietStartMinute = quietStartMinute,
    quietEndMinute = quietEndMinute,
    soundUri = soundUri,
    completionSoundEnabled = completionSoundEnabled,
    dailyDigestEnabled = dailyDigestEnabled,
    dailyDigestHour = dailyDigestHour,
    dailyDigestMinute = dailyDigestMinute,
    dailyDigestStrength = dailyDigestStrength.name,
    autoEscalateDefault = autoEscalateDefault,
    onboardingCompleted = onboardingCompleted,
    levelIntroShown = levelIntroShown,
    l4WarningAccepted = l4WarningAccepted,
    mockLocationEnabled = mockLocationEnabled,
    guardServiceEnabled = guardServiceEnabled,
    crashReportOptIn = crashReportOptIn,
    appLinkConfigUrl = appLinkConfigUrl,
    voiceWakeEnabled = voiceWakeEnabled,
    voiceWakePhrase = voiceWakePhrase,
    voiceInputWaitSeconds = voiceInputWaitSeconds,
    voiceConfirmWaitSeconds = voiceConfirmWaitSeconds,
    calendarLinkedEnabled = calendarLinkedEnabled,
)

fun BackupSettings.toAppSettings(): AppSettings {
    val defaults = AppSettings()
    return AppSettings(
        themeId = runCatching { ThemeId.valueOf(themeId) }.getOrNull() ?: defaults.themeId,
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrNull() ?: defaults.themeMode,
        alarmVisualStyle = runCatching { AlarmVisualStyle.valueOf(alarmVisualStyle) }.getOrNull()
            ?: defaults.alarmVisualStyle,
        selectedReminderStyleId = selectedReminderStyleId,
        disabledBuiltInStyleIds = disabledBuiltInStyleIds.toSet(),
        customSeedArgb = customSeedArgb,
        customBgArgb = customBgArgb,
        defaultStrength = runCatching { StrengthLevel.valueOf(defaultStrength) }.getOrNull()
            ?: defaults.defaultStrength,
        defaultRepeatIntervalMinutes = defaultRepeatIntervalMinutes,
        defaultSnoozeMinutes = defaultSnoozeMinutes,
        holdToCompleteMillis = holdToCompleteMillis.coerceIn(300, 5000),
        quietHoursEnabled = quietHoursEnabled,
        quietStartMinute = quietStartMinute,
        quietEndMinute = quietEndMinute,
        soundUri = soundUri,
        completionSoundEnabled = completionSoundEnabled,
        dailyDigestEnabled = dailyDigestEnabled,
        dailyDigestHour = dailyDigestHour.coerceIn(0, 23),
        dailyDigestMinute = dailyDigestMinute.coerceIn(0, 59),
        dailyDigestStrength = runCatching { StrengthLevel.valueOf(dailyDigestStrength) }.getOrNull()
            ?: defaults.dailyDigestStrength,
        autoEscalateDefault = autoEscalateDefault,
        onboardingCompleted = onboardingCompleted,
        levelIntroShown = levelIntroShown,
        l4WarningAccepted = l4WarningAccepted,
        mockLocationEnabled = mockLocationEnabled,
        guardServiceEnabled = guardServiceEnabled,
        crashReportOptIn = crashReportOptIn,
        appLinkConfigUrl = appLinkConfigUrl,
        voiceWakeEnabled = voiceWakeEnabled,
        voiceWakePhrase = voiceWakePhrase,
        voiceInputWaitSeconds = voiceInputWaitSeconds,
        voiceConfirmWaitSeconds = voiceConfirmWaitSeconds,
        calendarLinkedEnabled = calendarLinkedEnabled,
    )
}

fun BackupLocationPreset.toEntity(): LocationPresetEntity = LocationPresetEntity(
    id = id,
    name = name,
    lat = lat,
    lng = lng,
    address = address,
    updatedAt = updatedAt,
)

fun BackupGeoReminder.toEntity(): GeoReminderEntity = GeoReminderEntity(
    id = id,
    title = title,
    note = note,
    presetId = presetId,
    triggerType = trigger,
    radiusMeters = radiusMeters,
    enabled = enabled,
    lastTriggeredAt = lastTriggeredAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
