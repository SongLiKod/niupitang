package com.niupitang.domain.model

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

interface TaskRepository {
    fun observeAll(): Flow<List<Task>>
    fun observeEnabled(): Flow<List<Task>>
    suspend fun get(id: Long): Task?
    suspend fun getAll(): List<Task>
    suspend fun getEnabled(): List<Task>
    suspend fun getAwaitingAck(): List<Task>
    suspend fun insert(task: Task): Long
    suspend fun update(task: Task)
    suspend fun updateAll(tasks: List<Task>)
    suspend fun delete(id: Long)
    suspend fun countLevel(level: StrengthLevel): Int
}


interface MuteWindowRepository {
    fun observeAll(): Flow<List<MuteWindow>>
    suspend fun getAll(): List<MuteWindow>
    suspend fun get(id: Long): MuteWindow?
    suspend fun activeAt(now: Instant): List<MuteWindow>
    /** 新增或更新窗口，返回窗口 id。 */
    suspend fun save(window: MuteWindow): Long
    suspend fun delete(id: Long)
    suspend fun deleteAll()
    /** 清理已经结束的窗口，返回删除条数。 */
    suspend fun deleteEnded(now: Instant): Int
}

/** 临时静音窗口的开始/结束系统闹钟，实现位于 service:alarmcore。 */
interface ReminderMuteScheduler {
    fun schedule(window: MuteWindow)
    fun cancel(window: MuteWindow)
}

interface LeaveRepository {
    fun observeAll(): Flow<List<LeavePlan>>
    suspend fun getAll(): List<LeavePlan>
    suspend fun get(id: Long): LeavePlan?
    /** 保存计划及其关联任务；返回计划 id。 */
    suspend fun save(plan: LeavePlan): Long
    suspend fun delete(id: Long)
    suspend fun deleteAll()
    suspend fun getByTask(taskId: Long): List<LeavePlan>
    suspend fun rangesForTask(taskId: Long): List<ClosedRange<LocalDate>>
}

interface ReminderLogRepository {
    /** 只订阅指定时间之后的日志，避免首页/统计页每次全量加载。 */
    fun observeSince(since: Instant): Flow<List<ReminderLog>>

    fun observeForTask(taskId: Long): Flow<List<ReminderLog>>
    suspend fun add(log: ReminderLog): Long
    suspend fun recent(limit: Int): List<ReminderLog>
    suspend fun getAll(): List<ReminderLog>
    suspend fun updateLatestLaunchResult(taskId: Long, result: LaunchResult)

    /** 清理早于 [cutoff] 的日志，返回删除条数。 */
    suspend fun pruneBefore(cutoff: Instant): Int

    suspend fun clear()
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

interface LocationPresetRepository {
    fun observeAll(): Flow<List<LocationPreset>>
    suspend fun getAll(): List<LocationPreset>
    suspend fun upsert(preset: LocationPreset): Long
    suspend fun delete(id: Long)
}

interface HolidayRepository {
    /** 读取内置/已落库的节假日表；找不到年份时降级为仅周末。 */
    suspend fun calendar(): com.niupitang.domain.model.HolidayData
}

/** 只读系统日历，用于“会前 10 分钟”建议和会议中静默。 */
interface CalendarRepository {
    suspend fun upcoming(limit: Int = 10, lookAhead: java.time.Duration = java.time.Duration.ofDays(7)): List<CalendarEvent>
    suspend fun current(now: java.time.Instant): CalendarEvent?
}

data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: java.time.Instant,
    val end: java.time.Instant,
    val allDay: Boolean = false,
    val calendarName: String? = null,
)


interface AppLinkConfigRepository {
    suspend fun config(): AppLinkConfig
    suspend fun refresh(): Boolean
}

interface BackupRepository {
    suspend fun exportJson(): String
    suspend fun importJson(json: String): ImportSummary
    suspend fun exportDiagnostics(): String
}

data class ImportSummary(
    val tasks: Int,
    val logs: Int,
    val replaced: Int,
    val locationPresets: Int = 0,
    val geoReminders: Int = 0,
    val settingsRestored: Boolean = false,
)

data class HolidayEntry(val date: String, val name: String, val type: HolidayType)

enum class HolidayType { HOLIDAY, WORKDAY }

data class HolidayData(val entries: List<HolidayEntry>, val updatedAt: Instant? = null) {
    val byDate: Map<String, HolidayEntry> = entries.associateBy { it.date }
    fun hasYear(year: Int): Boolean = entries.any { it.date.startsWith("$year-") }
}

data class AppLinkConfig(
    val version: Int = 0,
    val updatedAt: String = "",
    val apps: List<AppLinkEntry> = emptyList(),
)

data class AppLinkEntry(
    val pkg: String,
    val label: String,
    val primary: String? = null,
    val fallbacks: List<String> = emptyList(),
    val needsParam: List<String> = emptyList(),
)

interface InstalledAppsRepository {
    suspend fun installedLaunchableApps(): List<InstalledApp>
}

/** 闹钟调度的领域抽象，实现位于 service:alarmcore。 */
interface ReminderScheduler {
    fun schedule(task: Task)
    fun cancel(task: Task)
    fun schedulePreAlert(task: Task)
    fun cancelPreAlert(task: Task)

    /** 立即终止该任务正在进行的催办循环与声音（通知由实现一并清理）。 */
    fun stopNagging(taskId: Long)

    /** 静音窗口变化后，让正在进行的提醒立刻按最新静音状态重新呈现。 */
    fun refreshActivePresentation()
}

interface ReminderStyleRepository {
    /** 内置样式在前，自定义样式按最近更新排序。 */
    fun observeAll(): Flow<List<ReminderStyle>>
    suspend fun get(id: String): ReminderStyle?
    suspend fun save(style: ReminderStyle): ReminderStyle
    /** 删除自定义样式及其私有媒体文件；内置样式会被忽略。 */
    suspend fun delete(id: String)
}
