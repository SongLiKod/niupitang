package com.niupitang.domain.model

import java.time.Instant
import java.time.LocalDate

/** 提醒强度。四个档位由 StrengthPolicy 实时推导外部表现，避免配置爆炸。 */
enum class StrengthLevel(val label: String, val dailyNagLimit: Int) {
    L1("糖霜", 3),
    L2("粘手", 20),
    L3("拉丝", 30),
    L4("糊住", 60),
}

/** 提醒引擎状态机的状态，全部落库，进程被杀后可恢复。 */
enum class TaskState {
    SCHEDULED,
    AWAITING_ACK,
    SNOOZED,
    SKIPPED,
    DONE,
    ARCHIVED,
}

enum class RuleType { ONCE, DAILY, WEEKLY, INTERVAL }

enum class IntervalUnit { DAY, WEEK, MONTH }

enum class HolidayPolicy { IGNORE, SKIP, ONLY }

enum class ReminderChannel { NOTIFICATION, FULLSCREEN, OVERLAY }

enum class ReminderAction { COMPLETE, SNOOZE, SKIP, GIVE_UP, IGNORED }

enum class LaunchResult { NONE, DEEPLINK_OK, APP_OK, FALLBACK }

/** 单条任务的全屏提醒样式来源。 */
enum class TaskFullscreenStyleMode {
    /** 跟随设置里的全局样式。 */
    DEFAULT,
    /** 固定使用某一个内置或自定义样式。 */
    SPECIFIC,
    /** 每次提醒在全部或指定分类里随机一个。 */
    RANDOM,
}

/** 完整任务模型，字段与 Room `task` 表一一对应。 */
data class Task(
    val id: Long = 0L,
    val title: String,
    val note: String? = null,
    val enabled: Boolean = true,
    val strengthLevel: StrengthLevel = StrengthLevel.L2,
    val autoEscalate: Boolean = true,
    val nagLimitDaily: Int = strengthLevel.dailyNagLimit,
    val forceLoud: Boolean = false,
    /** 本条任务单独静音：提醒照常展示但不出声、不振动，完成也不播报。 */
    val muted: Boolean = false,
    /** 重要任务：常驻首页、每日概览与桌面组件，默认关闭。 */
    val important: Boolean = false,
    /** 本条任务的全屏样式来源；默认跟随全局。 */
    val fullscreenStyleMode: TaskFullscreenStyleMode = TaskFullscreenStyleMode.DEFAULT,
    /** 指定样式时保存的样式 ID（内置 `builtin:xxx` 或自定义 `custom_xxx`）。 */
    val fullscreenStyleId: String? = null,
    /** 随机样式时限定分类；null 表示在全部样式里随机。 */
    val fullscreenRandomCategory: ReminderStyleCategory? = null,
    val state: TaskState = TaskState.SCHEDULED,
    val triggerHour: Int = 9,
    val triggerMinute: Int = 0,
    val ruleType: RuleType = RuleType.DAILY,
    val weekdaysMask: Int = 0,
    val intervalN: Int = 1,
    val intervalUnit: IntervalUnit = IntervalUnit.DAY,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val maxOccurrences: Int? = null,
    val doneOccurrences: Int = 0,
    val holidayPolicy: HolidayPolicy = HolidayPolicy.IGNORE,
    val preAlertMinutes: Int = 0,
    val repeatIntervalMinutes: Int = 5,
    val snoozeMinutes: Int = 10,
    /** null = 跟随全局提醒铃声；system-default / content:// / builtin:xxx = 本条任务独立覆盖。 */
    val soundUri: String? = null,
    val appPackage: String? = null,
    val appDeeplink: String? = null,
    val appLabel: String? = null,
    val locationPresetId: Long? = null,
    /** 请假/暂停提醒区间（含起止日）；期间按规则命中的日期直接跳过，不改重复规则。 */
    val skipFromDate: LocalDate? = null,
    val skipUntilDate: LocalDate? = null,
    val nextFireAt: Instant? = null,
    val lastFireAt: Instant? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
) {
    /** 有效的请假区间；起止缺失或倒置时视为未设置。 */
    fun leaveRange(): ClosedRange<LocalDate>? {
        val start = skipFromDate ?: return null
        val end = skipUntilDate ?: return null
        if (end < start) return null
        return start..end
    }

    fun isOnLeave(date: LocalDate): Boolean = leaveRange()?.contains(date) == true

    /** 规则摘要，供详情页与卡片展示。 */
    fun ruleSummary(): String {
        val time = "%02d:%02d".format(triggerHour, triggerMinute)
        val base = when (ruleType) {
            RuleType.ONCE -> "单次 · $time"
            RuleType.DAILY -> "每天 · $time"
            RuleType.WEEKLY -> "每周${weekdayText()} · $time"
            RuleType.INTERVAL -> when (intervalUnit) {
                IntervalUnit.DAY -> "每 $intervalN 天 · $time"
                IntervalUnit.WEEK -> "每 $intervalN 周 · $time"
                IntervalUnit.MONTH -> "每 $intervalN 个月 · $time"
            }
        }
        val holiday = when (holidayPolicy) {
            HolidayPolicy.IGNORE -> ""
            HolidayPolicy.SKIP -> " · 跳过节假日"
            HolidayPolicy.ONLY -> " · 仅节假日"
        }
        return base + holiday
    }

    private fun weekdayText(): String {
        if (weekdaysMask == 0) return "—"
        val names = listOf("一", "二", "三", "四", "五", "六", "日")
        val picked = names.filterIndexed { index, _ -> (weekdaysMask shr index) and 1 == 1 }
        return if (picked == names.take(5)) "一至五" else picked.joinToString("、")
    }
}
