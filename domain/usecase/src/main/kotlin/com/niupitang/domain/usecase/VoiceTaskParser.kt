package com.niupitang.domain.usecase

import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.InstalledApp
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

sealed interface VoiceParseResult {
    data class Success(val draft: VoiceTaskDraft) : VoiceParseResult
    data class Failure(val message: String) : VoiceParseResult
}

data class VoiceTaskDraft(
    val task: Task,
    val transcript: String,
    val summary: String,
    val warnings: List<String> = emptyList(),
)

/**
 * 本地语音/文本解析器。
 *
 * 只负责把常见中文句式映射成 Task，不访问数据库、不直接保存。
 * 无法确定的字段会使用安全默认值，并通过 warnings 提醒用户在确认页检查。
 */
object VoiceTaskParser {

    fun parse(
        input: String,
        now: LocalDateTime,
        settings: AppSettings,
        installedApps: List<InstalledApp> = emptyList(),
    ): VoiceParseResult = Parser(input, now, settings, installedApps).parse()

    private enum class DayPeriod { DAWN, MORNING, NOON, AFTERNOON, EVENING, NIGHT }

    private data class AppAlias(
        val text: String,
        val packageName: String,
        val label: String,
    )

    private class Parser(
        private val transcript: String,
        private val now: LocalDateTime,
        private val settings: AppSettings,
        private val installedApps: List<InstalledApp>,
    ) {
        private var working = transcript.trim()
        private val warnings = mutableListOf<String>()

        private var ruleType = RuleType.ONCE
        private var weekdaysMask = 0
        private var intervalN = 1
        private var intervalUnit = IntervalUnit.DAY
        private var fixedDate: LocalDate? = null
        private var weekdayOnce: Int? = null
        private var weekdayNextWeek = false
        private var nextMonthDay: Int? = null
        private var nextMonthFromNext = false
        private var monthlyDay: Int? = null
        private var relativeTarget: LocalDateTime? = null
        private var triggerHour: Int? = null
        private var triggerMinute: Int? = null
        private var impliedPeriod: DayPeriod? = null
        private var timeDayOffset = 0
        private var timeSpecified = false
        private var dateOrRuleSpecified = false
        private var preAlertMinutes = 0
        private var strength = settings.defaultStrength
        private var appPackage: String? = null
        private var appLabel: String? = null

        fun parse(): VoiceParseResult {
            working = normalizeWeekdayPhrases(working)
            if (working.isBlank()) {
                return VoiceParseResult.Failure("没听到内容，再说一次吧")
            }

            parsePreAlert()
            parseStrength()
            parseRelativeTime()

            if (relativeTarget == null) {
                parseRecurrence()
                parseDate()
                parseTime()
                parsePeriodOnly()
            }
            parseAppLaunch()

            val task = buildTask()
                ?: return VoiceParseResult.Failure("没听清要提醒什么，再说一次吧")

            val validation = TaskValidator.validate(task, l4Count = 0)
            if (validation is ValidationResult.Invalid) {
                return VoiceParseResult.Failure(validation.message)
            }

            return VoiceParseResult.Success(
                VoiceTaskDraft(
                    task = task,
                    transcript = transcript,
                    summary = summaryOf(task),
                    warnings = warnings.distinct(),
                ),
            )
        }

        private fun parsePreAlert() {
            val match = Regex(
                """提前\s*(?:(?<num>\d+|[一二两三四五六七八九十]+)\s*个?\s*)?(?<half>半)?\s*个?\s*(?<unit>分钟|小时|天|周)""",
            ).find(working) ?: return
            val num = match.groups["num"]?.value?.let(::parseNumber) ?: 0
            val half = match.groups["half"]?.value != null
            val unit = when (match.groups["unit"]?.value) {
                "分钟" -> 1
                "小时" -> 60
                "天" -> 24 * 60
                "周" -> 7 * 24 * 60
                else -> 0
            }
            if (unit > 0) {
                preAlertMinutes = num * unit + if (half) unit / 2 else 0
                if (preAlertMinutes > 0) {
                    working = working.removeRange(match.range)
                }
            }
        }

        private fun parseStrength() {
            val labelled = Regex(
                """(?:用|按|设成|设置成|强度(?:设为|是)?)\s*(糖霜|粘手|拉丝|糊住)(?:\s*(?:强度|档))?""",
            ).find(working)
            val suffixed = Regex("""(糖霜|粘手|拉丝|糊住)\s*(?:强度|档)""").find(working)
            val match = labelled ?: suffixed ?: return
            strength = when (match.groupValues[1]) {
                "糖霜" -> StrengthLevel.L1
                "粘手" -> StrengthLevel.L2
                "拉丝" -> StrengthLevel.L3
                "糊住" -> StrengthLevel.L4
                else -> settings.defaultStrength
            }
            working = working.removeRange(match.range)
        }

        private fun parseRelativeTime() {
            val match = Regex(
                """(?:(?<num>\d+|[一二两三四五六七八九十]+)\s*个?\s*)?(?<half>半)?\s*个?\s*(?<unit>小时|钟头|分钟)\s*(?:后|之后|以后)""",
            ).find(working) ?: return
            val num = match.groups["num"]?.value?.let(::parseNumber) ?: 0
            val half = match.groups["half"]?.value != null
            val unit = if (match.groups["unit"]?.value == "分钟") 1 else 60
            val minutes = num * unit + if (half) unit / 2 else 0
            if (minutes <= 0) return

            relativeTarget = now.plusMinutes(minutes.toLong()).withSecond(0).withNano(0)
            timeSpecified = true
            dateOrRuleSpecified = true
            working = working.removeRange(match.range)
        }

        /** “每周星期三 / 每周的周三”这类重复说法，先压成“每周三”。 */
        private fun normalizeWeekdayPhrases(text: String): String = text.replace(
            Regex("""(每(?:个)?(?:周|星期|礼拜))(?:的)?(?:周|星期|礼拜)"""),
            "$1",
        )

        private fun parseRecurrence() {
            // 每周一到周五：先处理区间，避免被“每周一”截断。
            Regex(
                """每(?:个)?(?:周|星期|礼拜)\s*([一二三四五六日天1-7])\s*(?:到|至|~|-)\s*(?:周|星期|礼拜)?\s*([一二三四五六日天1-7])""",
            ).find(working)?.let { match ->
                val start = weekdayOf(match.groupValues[1])
                val end = weekdayOf(match.groupValues[2])
                if (start != null && end != null) {
                    weekdaysMask = maskOfRange(start, end)
                    ruleType = RuleType.WEEKLY
                    dateOrRuleSpecified = true
                    working = working.removeRange(match.range)
                }
            }

            // 周末 / 每周末
            Regex("""每?(?:个)?周末""").find(working)?.let { match ->
                weekdaysMask = 0b1100000
                ruleType = RuleType.WEEKLY
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            // 工作日 / 每工作日
            Regex("""每?(?:个)?工作日""").find(working)?.let { match ->
                weekdaysMask = WEEKDAYS_WORKDAYS_MASK
                ruleType = RuleType.WEEKLY
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            // 每周一三五 / 每周一、三、五
            Regex("""每(?:个)?(?:周|星期|礼拜)([一二三四五六日天0-9、,，和及\s]+)""")
                .find(working)
                ?.let { match ->
                    val mask = maskOfWeekdayText(match.groupValues[1])
                    if (mask != 0) {
                        weekdaysMask = mask
                        ruleType = RuleType.WEEKLY
                        dateOrRuleSpecified = true
                        working = working.removeRange(match.range)
                    }
                }

            // 每晚 / 每早 / 每夜：把“晚/早/夜”直接并进重复规则，避免只剩下一个“晚”字。
            Regex("""每(?:天|日)?晚(?:上)?""").find(working)?.let { match ->
                ruleType = RuleType.DAILY
                impliedPeriod = DayPeriod.EVENING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""每(?:天|日)?早(?:上|晨)?""").find(working)?.let { match ->
                ruleType = RuleType.DAILY
                impliedPeriod = DayPeriod.MORNING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""每(?:天|日)?夜(?:里|间)?""").find(working)?.let { match ->
                ruleType = RuleType.DAILY
                impliedPeriod = DayPeriod.NIGHT
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            // 每天 / 每日
            Regex("""每(?:天|日)""").find(working)?.let { match ->
                ruleType = RuleType.DAILY
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            // 每 N 天 / 每 N 周 / 每 N 个月
            Regex(
                """每(?:个)?(\d+|[一二两三四五六七八九十]+)\s*个?\s*(天|日|周|星期|月)""",
            ).find(working)?.let { match ->
                val n = parseNumber(match.groupValues[1]) ?: 1
                val unit = when (match.groupValues[2]) {
                    "天", "日" -> IntervalUnit.DAY
                    "周", "星期" -> IntervalUnit.WEEK
                    else -> IntervalUnit.MONTH
                }
                intervalN = n.coerceIn(1, 30)
                if (n > 30) warnings += "间隔超过 30，已先按 30 处理，请确认。"
                intervalUnit = unit
                ruleType = RuleType.INTERVAL
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
                if (unit == IntervalUnit.MONTH) {
                    Regex("""(\d+|[一二两三四五六七八九十]+)\s*[号日]""").find(working)?.let { dayMatch ->
                        monthlyDay = parseNumber(dayMatch.groupValues[1])?.takeIf { it in 1..31 }
                        working = working.removeRange(dayMatch.range)
                    }
                }
            }

            // 每月 15 号 / 每月十五号 / 每两个月 15 号
            Regex(
                """每(?:个)?(?:(\d+|[一二两三四五六七八九十]+)\s*个?\s*)?月(?:(\d+|[一二两三四五六七八九十]+)\s*[号日])?""",
            ).find(working)?.let { match ->
                val n = parseNumber(match.groupValues[1]) ?: 1
                val day = parseNumber(match.groupValues[2])
                intervalN = n.coerceIn(1, 30)
                if (n > 30) warnings += "间隔超过 30，已先按 30 处理，请确认。"
                intervalUnit = IntervalUnit.MONTH
                ruleType = RuleType.INTERVAL
                monthlyDay = day?.takeIf { it in 1..31 }
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            // 只说“每周”时按工作日处理
            Regex("""每(?:个)?(?:周|星期|礼拜)""").find(working)?.let { match ->
                weekdaysMask = WEEKDAYS_WORKDAYS_MASK
                ruleType = RuleType.WEEKLY
                dateOrRuleSpecified = true
                warnings += "没听清周几，先按工作日排，请确认。"
                working = working.removeRange(match.range)
            }
        }

        private fun parseDate() {
            if (ruleType != RuleType.ONCE) return

            Regex("""大后天""").find(working)?.let { match ->
                fixedDate = now.toLocalDate().plusDays(3)
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""后天""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate().plusDays(2)
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""明天|明日""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate().plusDays(1)
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""今晚|今夜""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate()
                impliedPeriod = impliedPeriod ?: DayPeriod.EVENING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""明晚""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate().plusDays(1)
                impliedPeriod = impliedPeriod ?: DayPeriod.EVENING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""明早""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate().plusDays(1)
                impliedPeriod = impliedPeriod ?: DayPeriod.MORNING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""今早""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate()
                impliedPeriod = impliedPeriod ?: DayPeriod.MORNING
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""今天|今日""").find(working)?.let { match ->
                fixedDate = fixedDate ?: now.toLocalDate()
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            Regex("""下个?(?:周|星期|礼拜)\s*([一二三四五六日天1-7])""").find(working)?.let { match ->
                weekdayOnce = weekdayOf(match.groupValues[1])
                weekdayNextWeek = true
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""(?:这|本)(?:个)?(?:周|星期|礼拜)\s*([一二三四五六日天1-7])""").find(working)?.let { match ->
                if (weekdayOnce == null) weekdayOnce = weekdayOf(match.groupValues[1])
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
            Regex("""(?:周|星期|礼拜)\s*([一二三四五六日天1-7])""").find(working)?.let { match ->
                if (weekdayOnce == null) weekdayOnce = weekdayOf(match.groupValues[1])
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }

            Regex("""下个?月(\d+|[一二两三四五六七八九十]+)\s*[号日]?""").find(working)?.let { match ->
                nextMonthDay = parseNumber(match.groupValues[1])?.coerceIn(1, 31)
                nextMonthFromNext = true
                dateOrRuleSpecified = true
                working = working.removeRange(match.range)
            }
        }

        private fun parseTime() {
            Regex("""(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|夜里|夜间)?\s*(\d{1,2})\s*[:：]\s*(\d{1,2})""")
                .find(working)
                ?.let { match ->
                    val period = parsePeriod(match.groupValues[1])
                    val hour = match.groupValues[2].toIntOrNull()
                    val minute = match.groupValues[3].toIntOrNull()
                    if (hour != null && minute != null && hour in 0..24 && minute in 0..59) {
                        applyTime(period, hour, minute)
                        working = working.removeRange(match.range)
                    }
                }

            if (timeSpecified) return

            Regex(
                """(凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|夜里|夜间)?\s*(\d{1,2}|[一二两三四五六七八九十]{1,3})\s*[点時时]\s*(半|一刻|三刻|(\d{1,2}|[一二两三四五六七八九十]{1,3})\s*分?)?""",
            ).find(working)?.let { match ->
                val period = parsePeriod(match.groupValues[1])
                val hour = parseNumber(match.groupValues[2])
                val marker = match.groupValues[3]
                val minute = when {
                    marker == "半" -> 30
                    marker == "一刻" -> 15
                    marker == "三刻" -> 45
                    match.groupValues[4].isNotBlank() -> parseNumber(match.groupValues[4].replace("分", "").trim())
                    else -> 0
                }
                if (hour != null && minute != null && hour in 0..24 && minute in 0..59) {
                    applyTime(period, hour, minute)
                    working = working.removeRange(match.range)
                }
            }
        }

        private fun parsePeriodOnly() {
            if (timeSpecified) return
            Regex("""凌晨|早上|早晨|上午|中午|下午|傍晚|晚上|夜里|夜间""").find(working)
                ?.let { match ->
                    impliedPeriod = parsePeriod(match.value)
                    working = working.removeRange(match.range)
                }
        }

        /**
         * 识别“打开/拉起某应用”。只匹配已安装应用，避免把口头禅误当成目标应用。
         * 应用名后面的内容会保留为任务标题，例如“打开微信给张总发消息” → 标题“给张总发消息”。
         */
        private fun parseAppLaunch() {
            if (installedApps.isEmpty()) return
            val aliases = appAliases()
            val launchRegex = Regex(
                """(?:打开|拉起|启动|进入|跳到|点开|唤醒)\s*(?:(?:一下|下|我的)\s*)*""",
            )
            val warningRegex = Regex(
                """(?:打开|拉起|启动|点开)\s*(?:(?:一下|下|我的)\s*)*""",
            )
            for (verb in launchRegex.findAll(working)) {
                val start = verb.range.last + 1
                if (start >= working.length) continue
                val after = working.substring(start)
                val app = aliases.firstOrNull {
                    after.startsWith(it.text, ignoreCase = true)
                } ?: continue
                val end = start + app.text.length
                val trailing = cleanCommandTail(working.substring(end))
                val prefix = working.substring(0, verb.range.first)
                val remainder = cleanCommandTail((prefix + trailing).trim())
                working = if (isCommandOnly(remainder)) {
                    "打开${app.label}"
                } else {
                    remainder
                }
                appPackage = app.packageName
                appLabel = app.label
                return
            }
            if (warningRegex.containsMatchIn(working)) {
                warnings += "如果这是要打开某个应用，没匹配到已安装应用，可在完整编辑里选择。"
            }
        }

        private fun appAliases(): List<AppAlias> = installedApps.flatMap { app ->
            val names = buildList {
                add(app.label)
                add(app.label.replace(" ", ""))
                add(app.packageName)
                addAll(KNOWN_APP_ALIASES[app.packageName].orEmpty())
            }
            names.map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { AppAlias(it, app.packageName, app.label) }
        }.distinctBy { it.text.lowercase() to it.packageName }
            .sortedByDescending { it.text.length }

        private fun cleanCommandTail(text: String): String = text
            .trimStart('，', ',', '。', '！', '!', '？', '?', '、', '：', ':', '；', ';', ' ', '\n', '\t')
            .trimEnd('，', ',', '。', '！', '!', '？', '?', '、', '：', ':', '；', ';', ' ', '\n', '\t', '吧', '呀', '啊', '哦', '呢')

        private fun isCommandOnly(text: String): Boolean {
            if (text.isBlank()) return true
            val stripped = cleanCommandTail(stripCommandPrefixes(trimLeadingDe(text)))
            return stripped.isBlank() ||
                stripped in setOf(
                    "帮我", "给我", "请", "麻烦", "记得", "别忘了", "别忘记",
                    "然后", "再", "就", "到点", "到时候", "待会", "待会儿", "等会", "等会儿",
                )
        }

        private fun applyTime(period: DayPeriod?, hourInput: Int, minuteInput: Int) {
            var hour = hourInput
            var offset = 0
            if (hour == 24) {
                hour = 0
                offset = 1
            }
            val effectivePeriod = period ?: impliedPeriod
            hour = when (effectivePeriod) {
                DayPeriod.EVENING, DayPeriod.NIGHT -> {
                    if (hour == 12) {
                        offset = 1
                        0
                    } else if (hour in 1..11) {
                        hour + 12
                    } else {
                        hour
                    }
                }
                DayPeriod.AFTERNOON -> if (hour in 1..11) hour + 12 else hour
                DayPeriod.NOON -> if (hour in 1..10) hour + 12 else hour
                DayPeriod.DAWN -> if (hour == 12) 0 else hour
                DayPeriod.MORNING, null -> hour
            }
            triggerHour = hour.coerceIn(0, 23)
            triggerMinute = minuteInput
            impliedPeriod = effectivePeriod
            timeDayOffset = offset
            timeSpecified = true
        }

        private fun buildTask(): Task? {
            val title = extractTitle() ?: return null

            val relative = relativeTarget
            if (relative != null) {
                ruleType = RuleType.ONCE
                fixedDate = relative.toLocalDate()
                triggerHour = relative.hour
                triggerMinute = relative.minute
                timeSpecified = true
                dateOrRuleSpecified = true
            }

            val hasDateOrRule = dateOrRuleSpecified ||
                fixedDate != null || weekdayOnce != null || nextMonthDay != null ||
                monthlyDay != null || ruleType != RuleType.ONCE
            val fallbackTarget = if (
                triggerHour == null && relativeTarget == null &&
                !hasDateOrRule && impliedPeriod == null
            ) {
                now.plusMinutes(1).withSecond(0).withNano(0)
            } else {
                null
            }
            val hour = triggerHour ?: fallbackTarget?.hour ?: defaultHour()
            val minute = triggerMinute ?: fallbackTarget?.minute ?: 0

            if (triggerHour == null && relativeTarget == null) {
                warnings += if (hasDateOrRule || impliedPeriod != null) {
                    "没听清具体时间，先按 ${"%02d:%02d".format(hour, minute)} 排，请确认。"
                } else {
                    "没听清时间，先按 1 分钟后排，请确认。"
                }
            }

            var startDate = now.toLocalDate()
            when (ruleType) {
                RuleType.ONCE -> {
                    val date = when {
                        fixedDate != null -> fixedDate!!.plusDays(timeDayOffset.toLong())
                        weekdayOnce != null -> if (weekdayNextWeek) {
                            nextWeekWeekday(weekdayOnce!!, hour, minute)
                        } else {
                            nextWeekday(weekdayOnce!!, hour, minute)
                        }
                        nextMonthDay != null -> nextMonthDate(
                            nextMonthDay!!,
                            hour,
                            minute,
                            if (nextMonthFromNext) {
                                now.toLocalDate().plusMonths(1).withDayOfMonth(1)
                            } else {
                                now.toLocalDate()
                            },
                        )
                        else -> {
                            val candidate = now.toLocalDate().atTime(hour, minute)
                            if (candidate.isAfter(now)) now.toLocalDate() else now.toLocalDate().plusDays(1)
                        }
                    }
                    var target = date.atTime(hour, minute)
                    if (!target.isAfter(now)) {
                        target = target.plusDays(1)
                        if (date == now.toLocalDate()) {
                            warnings += "今天这个时间已经过了，已改到明天。"
                        }
                    }
                    startDate = target.toLocalDate()
                    triggerHour = target.hour
                    triggerMinute = target.minute
                }

                RuleType.DAILY, RuleType.WEEKLY -> {
                    startDate = now.toLocalDate()
                }

                RuleType.INTERVAL -> {
                    startDate = when {
                        monthlyDay != null -> nextMonthDate(monthlyDay!!, hour, minute, now.toLocalDate())
                        nextMonthDay != null -> nextMonthDate(
                            nextMonthDay!!,
                            hour,
                            minute,
                            if (nextMonthFromNext) {
                                now.toLocalDate().plusMonths(1).withDayOfMonth(1)
                            } else {
                                now.toLocalDate()
                            },
                        )
                        else -> now.toLocalDate()
                    }
                }
            }

            var finalStrength = strength
            var maxOccurrences: Int? = null
            if (finalStrength == StrengthLevel.L4) {
                maxOccurrences = 1
                warnings += "语音暂不设置糊住的结束条件，先按只提醒一次创建，可在任务里再改。"
            }
            if (appPackage != null && appLabel != null &&
                finalStrength.ordinal < StrengthLevel.L3.ordinal
            ) {
                warnings += "已设置拉起${appLabel}；当前是${finalStrength.label}档，要真正打开应用请把强度改为拉丝或糊住。"
            }

            return Task(
                title = title,
                strengthLevel = finalStrength,
                autoEscalate = settings.autoEscalateDefault,
                nagLimitDaily = finalStrength.dailyNagLimit,
                state = TaskState.SCHEDULED,
                triggerHour = triggerHour ?: hour,
                triggerMinute = triggerMinute ?: minute,
                ruleType = ruleType,
                weekdaysMask = weekdaysMask,
                intervalN = intervalN,
                intervalUnit = intervalUnit,
                startDate = startDate,
                maxOccurrences = maxOccurrences,
                preAlertMinutes = preAlertMinutes,
                repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
                snoozeMinutes = settings.defaultSnoozeMinutes,
                appPackage = appPackage,
                appLabel = appLabel,
            )
        }

        private fun defaultHour(): Int {
            impliedPeriod?.let {
                return when (it) {
                    DayPeriod.DAWN -> 6
                    DayPeriod.MORNING -> 8
                    DayPeriod.NOON -> 12
                    DayPeriod.AFTERNOON -> 14
                    DayPeriod.EVENING -> 20
                    DayPeriod.NIGHT -> 21
                }
            }
            return if (dateOrRuleSpecified || ruleType != RuleType.ONCE) {
                9
            } else {
                now.plusMinutes(1).hour
            }
        }

        private fun extractTitle(): String? {
            var title = trimLeadingDe(working.trimStart())
            title = stripCommandPrefixes(title)
            title = trimLeadingDe(title)
            title = title.replace(Regex("""(?:的)?提醒$"""), "")
            title = title.trim()
                .trim('，', ',', '。', '！', '!', '？', '?', '、', '：', ':', '；', ';', ' ', '\n', '\t')
            title = title.replace(Regex("""\s+"""), " ")
            if (title.isBlank()) return null
            if (title.length > 60) {
                warnings += "标题有点长，已截取前 60 个字。"
                title = title.take(60)
            }
            return title
        }

        /** 去掉日期/时间词被剥离后残留的句首“的”，但保留“的士 / 的哥 / 的确”这类正常词。 */
        private fun trimLeadingDe(input: String): String {
            if (input.length > 1 &&
                input.startsWith("的") &&
                !input.startsWith("的士") &&
                !input.startsWith("的哥") &&
                !input.startsWith("的确")
            ) {
                return input.removePrefix("的").trimStart()
            }
            return input
        }

        private fun stripCommandPrefixes(input: String): String {
            var title = input.replace(
                Regex("""^(?:今天|今日|明天|明日|后天|大后天|今晚|明晚|明早|今早)\s*"""),
                "",
            )
            val prefixes = listOf(
                "请给我提醒我", "请给我提醒",
                "请提醒我", "请提醒",
                "给我提醒我", "给我提醒",
                "帮我提醒我", "帮我提醒",
                "麻烦提醒我", "麻烦提醒",
                "记得提醒我", "记得提醒",
                "别忘了提醒我", "别忘了提醒",
                "别忘记提醒我", "别忘记提醒",
                "要记得", "别忘了", "别忘记", "别忘", "切记",
                "提醒我", "提醒",
                "我要", "我想", "想要", "记得",
                "添加", "加一个", "设一个", "设置",
                "定一个", "定个", "订个", "做一个", "弄一个", "搞一个",
                "安排", "创建", "新建",
            )
            var changed = true
            while (changed) {
                changed = false
                for (prefix in prefixes) {
                    if (title.startsWith(prefix)) {
                        title = title.removePrefix(prefix).trimStart()
                        changed = true
                        break
                    }
                }
                if (!changed && title.startsWith("请") && title.length > 1 &&
                    title[1] in "帮给提记在明今后周每下要安创立新添加设定做弄搞"
                ) {
                    title = title.removePrefix("请").trimStart()
                    changed = true
                }
            }
            return title
        }

        private fun summaryOf(task: Task): String {
            val time = "%02d:%02d".format(task.triggerHour, task.triggerMinute)
            return when (task.ruleType) {
                RuleType.ONCE -> "${dateLabel(task.startDate ?: now.toLocalDate())} $time"
                RuleType.INTERVAL -> {
                    val first = if (monthlyDay != null || nextMonthDay != null) {
                        " · 首次 ${dateLabel(task.startDate ?: now.toLocalDate())}"
                    } else {
                        ""
                    }
                    task.ruleSummary() + first
                }
                else -> task.ruleSummary()
            }
        }

        private fun dateLabel(date: LocalDate): String {
            val weekday = when (date.dayOfWeek) {
                DayOfWeek.MONDAY -> "周一"
                DayOfWeek.TUESDAY -> "周二"
                DayOfWeek.WEDNESDAY -> "周三"
                DayOfWeek.THURSDAY -> "周四"
                DayOfWeek.FRIDAY -> "周五"
                DayOfWeek.SATURDAY -> "周六"
                DayOfWeek.SUNDAY -> "周日"
            }
            return "${date.monthValue}月${date.dayOfMonth}日 $weekday"
        }

        private fun nextWeekday(day: Int, hour: Int, minute: Int): LocalDate {
            var date = now.toLocalDate()
            repeat(8) {
                if (date.dayOfWeek.value == day &&
                    date.atTime(hour, minute).isAfter(now)
                ) {
                    return date
                }
                date = date.plusDays(1)
            }
            return now.toLocalDate().plusDays(1)
        }

        /** “下周三”是下一周的周三，不是最近一个周三。 */
        private fun nextWeekWeekday(day: Int, hour: Int, minute: Int): LocalDate {
            val daysUntilNextMonday = (8 - now.toLocalDate().dayOfWeek.value).toLong()
            val nextMonday = now.toLocalDate().plusDays(daysUntilNextMonday)
            val date = nextMonday.plusDays((day - 1).toLong())
            return if (date.atTime(hour, minute).isAfter(now)) date else date.plusWeeks(1)
        }

        private fun nextMonthDate(day: Int, hour: Int, minute: Int, base: LocalDate): LocalDate {
            var month = YearMonth.from(base)
            repeat(24) {
                if (day <= month.lengthOfMonth()) {
                    val candidate = month.atDay(day)
                    if (candidate.atTime(hour, minute).isAfter(now) && candidate >= base) return candidate
                }
                month = month.plusMonths(1)
            }
            return base.plusMonths(1)
        }

        private fun parsePeriod(text: String): DayPeriod? = when (text) {
            "凌晨" -> DayPeriod.DAWN
            "早上", "早晨", "上午" -> DayPeriod.MORNING
            "中午" -> DayPeriod.NOON
            "下午" -> DayPeriod.AFTERNOON
            "傍晚", "晚上" -> DayPeriod.EVENING
            "夜里", "夜间" -> DayPeriod.NIGHT
            else -> null
        }

        private fun weekdayOf(text: String): Int? {
            val value = text.trim()
            value.toIntOrNull()?.let { return it.takeIf { day -> day in 1..7 } }
            return when (value) {
                "一" -> 1
                "二" -> 2
                "三" -> 3
                "四" -> 4
                "五" -> 5
                "六" -> 6
                "日", "天" -> 7
                else -> null
            }
        }

        private fun maskOfRange(start: Int, end: Int): Int {
            var mask = 0
            var day = start
            repeat(7) {
                mask = mask or (1 shl (day - 1))
                if (day == end) return mask
                day = if (day == 7) 1 else day + 1
            }
            return mask
        }

        private fun maskOfWeekdayText(text: String): Int {
            var mask = 0
            text.forEach { char ->
                when (char) {
                    in '1'..'7' -> mask = mask or (1 shl (char.digitToInt() - 1))
                    '一' -> mask = mask or (1 shl 0)
                    '二' -> mask = mask or (1 shl 1)
                    '三' -> mask = mask or (1 shl 2)
                    '四' -> mask = mask or (1 shl 3)
                    '五' -> mask = mask or (1 shl 4)
                    '六' -> mask = mask or (1 shl 5)
                    '日', '天' -> mask = mask or (1 shl 6)
                }
            }
            return mask
        }

        private fun parseNumber(text: String): Int? {
            val value = text.trim()
            if (value.isEmpty()) return null
            value.toIntOrNull()?.let { return it }

            var total = 0
            var section = 0
            var number = 0
            for (char in value) {
                when (char) {
                    '零', '〇' -> number = 0
                    '一' -> number = 1
                    '二', '两' -> number = 2
                    '三' -> number = 3
                    '四' -> number = 4
                    '五' -> number = 5
                    '六' -> number = 6
                    '七' -> number = 7
                    '八' -> number = 8
                    '九' -> number = 9
                    '十' -> {
                        section += (if (number == 0) 1 else number) * 10
                        number = 0
                    }
                    '百' -> {
                        section += (if (number == 0) 1 else number) * 100
                        number = 0
                    }
                    '半' -> return null
                    else -> return null
                }
            }
            total += section + number
            return total.takeIf { it > 0 }
        }
    }
}

/** 常见应用的叫法；应用标签本身仍会被自动收录，这里只补简称和英文名。 */
private val KNOWN_APP_ALIASES: Map<String, List<String>> = mapOf(
    "com.tencent.mm" to listOf("微信", "威信", "维信", "V信", "WeChat"),
    "com.tencent.wework" to listOf("企业微信", "企微", "企业威信", "WeCom"),
    "com.alibaba.android.rimet" to listOf("钉钉", "丁丁", "DingTalk"),
    "com.ss.android.lark" to listOf("飞书", "飞输", "Lark", "Feishu"),
    "com.tencent.mobileqq" to listOf("QQ"),
    "com.eg.android.AlipayGphone" to listOf("支付宝", "Alipay"),
    "com.autonavi.minimap" to listOf("高德地图", "高德"),
    "com.baidu.BaiduMap" to listOf("百度地图"),
    "com.tencent.map" to listOf("腾讯地图"),
    "com.tencent.qqmusic" to listOf("QQ音乐"),
    "com.netease.cloudmusic" to listOf("网易云音乐"),
    "com.ss.android.ugc.aweme" to listOf("抖音"),
    "com.smile.gifmaker" to listOf("快手"),
    "com.xingin.xhs" to listOf("小红书"),
    "com.taobao.taobao" to listOf("淘宝"),
    "com.jingdong.app.mall" to listOf("京东"),
    "com.sankuai.meituan" to listOf("美团"),
    "me.ele" to listOf("饿了么"),
    "com.dianping.v1" to listOf("大众点评"),
)

