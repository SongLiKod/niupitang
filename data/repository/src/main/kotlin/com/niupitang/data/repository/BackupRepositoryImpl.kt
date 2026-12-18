package com.niupitang.data.repository

import androidx.room.withTransaction
import com.niupitang.core.common.TimeText
import com.niupitang.data.database.NiupitangDatabase
import com.niupitang.data.database.ReminderLogDao
import com.niupitang.data.database.TaskDao
import com.niupitang.domain.model.BackupRepository
import com.niupitang.domain.model.CrashReportRepository
import com.niupitang.domain.model.ImportSummary
import com.niupitang.domain.model.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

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

@Serializable
data class BackupFile(
    val version: Int = 1,
    val exportedAt: Long,
    val tasks: List<BackupTask> = emptyList(),
    val logs: List<BackupLog> = emptyList(),
)

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val db: NiupitangDatabase,
    private val taskDao: TaskDao,
    private val logDao: ReminderLogDao,
    private val crashReportRepository: CrashReportRepository,
) : BackupRepository {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val tasks = taskDao.getAll().map { e ->
            BackupTask(
                id = e.id, title = e.title, note = e.note, enabled = e.enabled,
                strengthLevel = e.strengthLevel, autoEscalate = e.autoEscalate,
                nagLimitDaily = e.nagLimitDaily, forceLoud = e.forceLoud, muted = e.muted,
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
        json.encodeToString(BackupFile.serializer(), BackupFile(1, System.currentTimeMillis(), tasks, logs))
    }

    override suspend fun importJson(jsonText: String): ImportSummary = withContext(Dispatchers.IO) {
        val file = json.decodeFromString(BackupFile.serializer(), jsonText)
        val existing = taskDao.getAll().map { it.id }.toSet()
        val replaced = file.tasks.count { it.id in existing }
        db.withTransaction {
            taskDao.insertAllReplace(file.tasks.map { it.toEntity() })
            file.logs.forEach { l ->
                logDao.insert(
                    com.niupitang.data.database.ReminderLogEntity(
                        id = l.id, taskId = l.taskId, firedAt = l.firedAt,
                        expectedAt = l.expectedAt, channel = l.channel, strength = l.strength,
                        action = l.action, attemptNo = l.attemptNo,
                        launchResult = l.launchResult, ackAt = l.ackAt,
                    )
                )
            }
        }
        ImportSummary(tasks = file.tasks.size, logs = file.logs.size, replaced = replaced)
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
        muted = muted,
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
