package com.niupitang.data.repository

import androidx.room.withTransaction
import com.niupitang.core.common.TimeText
import com.niupitang.data.database.NiupitangDatabase
import com.niupitang.data.database.ReminderLogDao
import com.niupitang.data.database.ReminderLogEntity
import com.niupitang.data.database.TaskDao
import com.niupitang.domain.model.BackupRepository
import com.niupitang.domain.model.CrashReportRepository
import com.niupitang.domain.model.ImportSummary
import com.niupitang.domain.model.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val db: NiupitangDatabase,
    private val taskDao: TaskDao,
    private val logDao: ReminderLogDao,
    private val crashReportRepository: CrashReportRepository,
    private val settingsRepository: SettingsRepository,
) : BackupRepository {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val tasks = taskDao.getAll().map { e ->
            BackupTask(
                id = e.id, title = e.title, note = e.note, enabled = e.enabled,
                strengthLevel = e.strengthLevel, autoEscalate = e.autoEscalate,
                nagLimitDaily = e.nagLimitDaily, forceLoud = e.forceLoud, muted = e.muted,
                important = e.important,
                fullscreenStyleMode = e.fullscreenStyleMode,
                fullscreenStyleId = e.fullscreenStyleId,
                fullscreenRandomCategory = e.fullscreenRandomCategory,
                state = e.state,
                triggerHour = e.triggerHour, triggerMinute = e.triggerMinute,
                ruleType = e.ruleType, weekdaysMask = e.weekdaysMask, intervalN = e.intervalN,
                intervalUnit = e.intervalUnit, startDate = e.startDate, endDate = e.endDate,
                maxOccurrences = e.maxOccurrences, doneOccurrences = e.doneOccurrences,
                holidayPolicy = e.holidayPolicy, preAlertMinutes = e.preAlertMinutes,
                repeatIntervalMinutes = e.repeatIntervalMin, snoozeMinutes = e.snoozeMinutes,
                soundUri = e.soundUri,
                appPackage = e.appPackage, appDeeplink = e.appDeeplink, appLabel = e.appLabel,
                locationPresetId = e.locationPresetId, skipFromDate = e.skipFromDate,
                skipUntilDate = e.skipUntilDate, nextFireAt = e.nextFireAt,
                lastFireAt = e.lastFireAt, createdAt = e.createdAt, updatedAt = e.updatedAt,
            )
        }
        val logs = logDao.getAll().map { e ->
            BackupLog(
                id = e.id, taskId = e.taskId, firedAt = e.firedAt, expectedAt = e.expectedAt,
                channel = e.channel, strength = e.strength, action = e.action,
                attemptNo = e.attemptNo, launchResult = e.launchResult, ackAt = e.ackAt,
            )
        }
        val settings = settingsRepository.current().toBackupSettings()
        val presets = db.locationPresetDao().getAll().map { e ->
            BackupLocationPreset(
                id = e.id, name = e.name, lat = e.lat, lng = e.lng,
                address = e.address, updatedAt = e.updatedAt,
            )
        }
        val geoReminders = db.geoReminderDao().getAll().map { e ->
            BackupGeoReminder(
                id = e.id, title = e.title, note = e.note, presetId = e.presetId,
                trigger = e.triggerType, radiusMeters = e.radiusMeters, enabled = e.enabled,
                lastTriggeredAt = e.lastTriggeredAt, createdAt = e.createdAt, updatedAt = e.updatedAt,
            )
        }
        json.encodeToString(
            BackupFile.serializer(),
            BackupFile(
                version = 2,
                exportedAt = System.currentTimeMillis(),
                tasks = tasks,
                logs = logs,
                settings = settings,
                locationPresets = presets,
                geoReminders = geoReminders,
            ),
        )
    }

    override suspend fun importJson(jsonText: String): ImportSummary = withContext(Dispatchers.IO) {
        val file = json.decodeFromString(BackupFile.serializer(), jsonText)
        val existing = taskDao.getAll().map { it.id }.toSet()
        val replaced = file.tasks.count { it.id in existing }
        db.withTransaction {
            taskDao.insertAllReplace(file.tasks.map { it.toEntity() })
            file.logs.forEach { l ->
                logDao.insert(
                    ReminderLogEntity(
                        id = l.id, taskId = l.taskId, firedAt = l.firedAt,
                        expectedAt = l.expectedAt, channel = l.channel, strength = l.strength,
                        action = l.action, attemptNo = l.attemptNo,
                        launchResult = l.launchResult, ackAt = l.ackAt,
                    )
                )
            }
            file.locationPresets.forEach { preset ->
                db.locationPresetDao().upsert(preset.toEntity())
            }
            file.geoReminders.forEach { reminder ->
                db.geoReminderDao().upsert(reminder.toEntity())
            }
        }
        // 旧版备份没有 settings 字段，此时保持本机配置不变。
        file.settings?.let { backupSettings ->
            settingsRepository.update { backupSettings.toAppSettings() }
        }
        ImportSummary(
            tasks = file.tasks.size,
            logs = file.logs.size,
            replaced = replaced,
            locationPresets = file.locationPresets.size,
            geoReminders = file.geoReminders.size,
            settingsRestored = file.settings != null,
        )
    }

    override suspend fun exportDiagnostics(): String = withContext(Dispatchers.IO) {
        val logs = logDao.recent(50)
        val tasks = taskDao.getAll().associateBy { it.id }
        buildString {
            appendLine("牛皮糖诊断信息")
            appendLine("导出时间：${TimeText.dateTime(java.time.Instant.now())}")
            appendLine("任务数：${tasks.size}，最近提醒：${logs.size} 条")
            appendLine("—— 最近 50 条提醒 ——")
            logs.forEach { log ->
                val title = tasks[log.taskId]?.title ?: "已删除任务#${log.taskId}"
                appendLine(
                    "${TimeText.logTime(java.time.Instant.ofEpochMilli(log.firedAt))} | $title | " +
                        "第${log.attemptNo}次 | ${log.channel} | ${log.action ?: "待响应"} | " +
                        "延迟=${log.expectedAt?.let { (log.firedAt - it) / 1000 } ?: "-"}s"
                )
            }
            appendLine()
            appendLine("—— 最近一条崩溃记录（开启崩溃留存时才有） ——")
            val crash = crashReportRepository.latest()
            if (crash == null) {
                appendLine("无")
            } else {
                appendLine(crash.content)
            }
        }
    }

    private fun BackupTask.toEntity() = com.niupitang.data.database.TaskEntity(
        id = id, title = title, note = note, enabled = enabled, strengthLevel = strengthLevel,
        autoEscalate = autoEscalate, nagLimitDaily = nagLimitDaily, forceLoud = forceLoud,
        muted = muted, important = important,
        fullscreenStyleMode = fullscreenStyleMode,
        fullscreenStyleId = fullscreenStyleId,
        fullscreenRandomCategory = fullscreenRandomCategory,
        state = state, triggerHour = triggerHour, triggerMinute = triggerMinute, ruleType = ruleType,
        weekdaysMask = weekdaysMask, intervalN = intervalN, intervalUnit = intervalUnit,
        startDate = startDate, endDate = endDate, maxOccurrences = maxOccurrences,
        doneOccurrences = doneOccurrences, holidayPolicy = holidayPolicy,
        preAlertMinutes = preAlertMinutes, repeatIntervalMin = repeatIntervalMinutes,
        snoozeMinutes = snoozeMinutes, soundUri = soundUri, appPackage = appPackage, appDeeplink = appDeeplink,
        appLabel = appLabel, locationPresetId = locationPresetId,
        skipFromDate = skipFromDate, skipUntilDate = skipUntilDate, nextFireAt = nextFireAt,
        lastFireAt = lastFireAt, createdAt = createdAt, updatedAt = updatedAt,
    )
}
