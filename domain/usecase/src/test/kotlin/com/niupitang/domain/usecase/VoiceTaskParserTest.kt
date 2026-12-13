package com.niupitang.domain.usecase

import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.InstalledApp
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalDateTime

class VoiceTaskParserTest {

    private val now = LocalDateTime.of(2026, 12, 12, 10, 0)
    private val settings = AppSettings()
    private val installedApps = listOf(
        InstalledApp("com.tencent.mm", "微信"),
        InstalledApp("com.tencent.wework", "企业微信"),
        InstalledApp("com.alibaba.android.rimet", "钉钉"),
    )

    private fun parse(
        text: String,
        apps: List<InstalledApp> = emptyList(),
    ): VoiceTaskDraft {
        val result = VoiceTaskParser.parse(text, now, settings, apps)
        assertTrue(result is VoiceParseResult.Success, "解析失败：$result")
        return (result as VoiceParseResult.Success).draft
    }

    @Test
    fun `parses tomorrow morning once task`() {
        val draft = parse("明天早上八点提醒我交房租")

        assertEquals("交房租", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 13), draft.task.startDate)
        assertEquals(8, draft.task.triggerHour)
        assertEquals(0, draft.task.triggerMinute)
        assertTrue(draft.summary.contains("12月13日"))
    }

    @Test
    fun `parses nightly shorthand`() {
        val draft = parse("每晚十点吃药")

        assertEquals("吃药", draft.task.title)
        assertEquals(RuleType.DAILY, draft.task.ruleType)
        assertEquals(22, draft.task.triggerHour)
    }

    @Test
    fun `parses morning shorthand with clock time`() {
        val draft = parse("每早八点跑步")

        assertEquals("跑步", draft.task.title)
        assertEquals(RuleType.DAILY, draft.task.ruleType)
        assertEquals(8, draft.task.triggerHour)
    }

    @Test
    fun `parses daily task`() {
        val draft = parse("每天九点喝水")

        assertEquals("喝水", draft.task.title)
        assertEquals(RuleType.DAILY, draft.task.ruleType)
        assertEquals(9, draft.task.triggerHour)
        assertEquals(0, draft.task.triggerMinute)
    }

    @Test
    fun `parses weekly multiple weekdays`() {
        val draft = parse("每周一三五晚上十点背单词")

        assertEquals("背单词", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(0b0010101, draft.task.weekdaysMask)
        assertEquals(22, draft.task.triggerHour)
    }

    @Test
    fun `parses weekday once with xingqi`() {
        val draft = parse("星期三下午两点开会")

        assertEquals("开会", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 16), draft.task.startDate)
        assertEquals(14, draft.task.triggerHour)
    }

    @Test
    fun `parses weekly weekday with xingqi`() {
        val draft = parse("每星期三晚上八点背单词")

        assertEquals("背单词", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(1 shl 2, draft.task.weekdaysMask)
        assertEquals(20, draft.task.triggerHour)
    }

    @Test
    fun `normalizes redundant weekly xingqi phrase`() {
        val draft = parse("每周星期三晚上八点背单词")

        assertEquals("背单词", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(1 shl 2, draft.task.weekdaysMask)
        assertEquals(20, draft.task.triggerHour)
    }

    @Test
    fun `parses next week weekday with xingqi`() {
        val draft = parse("下个星期三早上八点开会")

        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 16), draft.task.startDate)
        assertEquals(8, draft.task.triggerHour)
    }

    @Test
    fun `parses xingqi with arabic day`() {
        val draft = parse("星期3下午两点开会")

        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 16), draft.task.startDate)
        assertEquals(14, draft.task.triggerHour)
    }

    @Test
    fun `parses xingqi separated by a space`() {
        val draft = parse("星期 三下午两点开会")

        assertEquals("开会", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 16), draft.task.startDate)
        assertEquals(14, draft.task.triggerHour)
    }

    @Test
    fun `parses this week xingqi without leftover prefix`() {
        val draft = parse("这个星期三下午两点开会")

        assertEquals("开会", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 16), draft.task.startDate)
        assertEquals(14, draft.task.triggerHour)
    }

    @Test
    fun `parses relative minutes`() {
        val draft = parse("三十分钟后提醒我关火")

        assertEquals("关火", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDateTime.of(2026, 12, 12, 10, 30), draft.task.startDate!!.atTime(draft.task.triggerHour, draft.task.triggerMinute))
    }

    @Test
    fun `parses half hour and one and a half hours`() {
        val half = parse("半小时后提醒我关火")
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 10, 30),
            half.task.startDate!!.atTime(half.task.triggerHour, half.task.triggerMinute),
        )

        val oneAndHalf = parse("一个半小时后提醒我关火")
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 11, 30),
            oneAndHalf.task.startDate!!.atTime(oneAndHalf.task.triggerHour, oneAndHalf.task.triggerMinute),
        )

        val colloquialHalf = parse("半个小时后提醒我关火")
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 10, 30),
            colloquialHalf.task.startDate!!.atTime(colloquialHalf.task.triggerHour, colloquialHalf.task.triggerMinute),
        )
    }

    @Test
    fun `parses pre alert and afternoon time`() {
        val draft = parse("提前10分钟提醒我明天下午三点开会")

        assertEquals("开会", draft.task.title)
        assertEquals(10, draft.task.preAlertMinutes)
        assertEquals(LocalDate.of(2026, 12, 13), draft.task.startDate)
        assertEquals(15, draft.task.triggerHour)
    }

    @Test
    fun `next week weekday means following week even on monday`() {
        val mondayNow = LocalDateTime.of(2026, 12, 14, 10, 0)
        val result = VoiceTaskParser.parse("下周三早上八点开会", mondayNow, settings)
        assertTrue(result is VoiceParseResult.Success, "解析失败：$result")
        val draft = (result as VoiceParseResult.Success).draft

        assertEquals(LocalDate.of(2026, 12, 23), draft.task.startDate)
        assertEquals(8, draft.task.triggerHour)
    }

    @Test
    fun `next month day means following month`() {
        val draft = parse("下个月15号交房租")

        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertEquals(LocalDate.of(2027, 1, 15), draft.task.startDate)
        assertEquals(9, draft.task.triggerHour)
    }

    @Test
    fun `parses monthly day`() {
        val draft = parse("每月15号还信用卡")

        assertEquals("还信用卡", draft.task.title)
        assertEquals(RuleType.INTERVAL, draft.task.ruleType)
        assertEquals(IntervalUnit.MONTH, draft.task.intervalUnit)
        assertEquals(1, draft.task.intervalN)
        assertEquals(LocalDate.of(2026, 12, 15), draft.task.startDate)
        assertEquals(9, draft.task.triggerHour)
        assertTrue(draft.warnings.any { it.contains("时间") })
    }

    @Test
    fun `parses interval days`() {
        val draft = parse("每两天早上七点跑步")

        assertEquals("跑步", draft.task.title)
        assertEquals(RuleType.INTERVAL, draft.task.ruleType)
        assertEquals(IntervalUnit.DAY, draft.task.intervalUnit)
        assertEquals(2, draft.task.intervalN)
        assertEquals(7, draft.task.triggerHour)
    }

    @Test
    fun `parses weekly days separated by spaces`() {
        val draft = parse("每周一 三 五 早上八点开会")

        assertEquals("开会", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(21, draft.task.weekdaysMask)
    }

    @Test
    fun `bare weekly falls back to workdays`() {
        val draft = parse("每个星期提醒我喝水")

        assertEquals("喝水", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(WEEKDAYS_WORKDAYS_MASK, draft.task.weekdaysMask)
        assertTrue(draft.warnings.any { it.contains("周几") })
    }

    @Test
    fun `parses weekly weekday range`() {
        val draft = parse("每周一到周五早上九点打卡")

        assertEquals("打卡", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(WEEKDAYS_WORKDAYS_MASK, draft.task.weekdaysMask)
    }

    @Test
    fun `parses workdays`() {
        val draft = parse("工作日早上九点打卡")

        assertEquals("打卡", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(WEEKDAYS_WORKDAYS_MASK, draft.task.weekdaysMask)
    }

    @Test
    fun `parses weekend`() {
        val draft = parse("周末晚上八点看电影")

        assertEquals("看电影", draft.task.title)
        assertEquals(RuleType.WEEKLY, draft.task.ruleType)
        assertEquals(0b1100000, draft.task.weekdaysMask)
        assertEquals(20, draft.task.triggerHour)
    }

    @Test
    fun `parses weekday once and next week`() {
        val monday = parse("下周一早上八点开会")
        assertEquals(RuleType.ONCE, monday.task.ruleType)
        assertEquals(LocalDate.of(2026, 12, 14), monday.task.startDate)
        assertEquals(8, monday.task.triggerHour)
    }

    @Test
    fun `parses period without date or clock time`() {
        val draft = parse("晚上提醒我喝水")

        assertEquals("喝水", draft.task.title)
        assertEquals(LocalDate.of(2026, 12, 12), draft.task.startDate)
        assertEquals(20, draft.task.triggerHour)
        assertTrue(draft.warnings.any { it.contains("20:00") })
    }

    @Test
    fun `parses date with period but no clock time`() {
        val draft = parse("明天晚上提醒我吃药")

        assertEquals("吃药", draft.task.title)
        assertEquals(LocalDate.of(2026, 12, 13), draft.task.startDate)
        assertEquals(20, draft.task.triggerHour)
        assertTrue(draft.warnings.any { it.contains("时间") })
    }

    @Test
    fun `parses tonight using implied evening period`() {
        val draft = parse("今晚八点吃饭")

        assertEquals("吃饭", draft.task.title)
        assertEquals(LocalDate.of(2026, 12, 12), draft.task.startDate)
        assertEquals(20, draft.task.triggerHour)
    }

    @Test
    fun `parses strength and pre alert half hour`() {
        val draft = parse("用拉丝强度提前半小时提醒我明天九点吃药")

        assertEquals("吃药", draft.task.title)
        assertEquals(StrengthLevel.L3, draft.task.strengthLevel)
        assertEquals(30, draft.task.preAlertMinutes)
        assertEquals(9, draft.task.triggerHour)
    }

    @Test
    fun `parses one and a half hour pre alert`() {
        val draft = parse("提前一个半小时提醒我明天九点吃药")

        assertEquals("吃药", draft.task.title)
        assertEquals(90, draft.task.preAlertMinutes)
    }

    @Test
    fun `does not strip qing from qingjia title`() {
        val draft = parse("明天早上八点请假")

        assertEquals("请假", draft.task.title)
    }

    @Test
    fun `keeps gei wo ma when it is part of the task`() {
        val draft = parse("明天早上八点帮我妈买药")

        assertEquals("帮我妈买药", draft.task.title)
    }

    @Test
    fun `strips leftover de after date and time words`() {
        val meeting = parse("明天早上的会议")
        assertEquals("会议", meeting.task.title)

        val alarm = parse("每天早上的闹钟")
        assertEquals("闹钟", alarm.task.title)

        val weekly = parse("每周一的例会")
        assertEquals("例会", weekly.task.title)
    }

    @Test
    fun `strips leftover de after command prefix`() {
        val draft = parse("别忘了明天早上的会议")

        assertEquals("会议", draft.task.title)
    }

    @Test
    fun `does not strip de from taxi title`() {
        val draft = parse("明天早上的士费")
        assertEquals("的士费", draft.task.title)
    }

    @Test
    fun `strips polite command prefix`() {
        val draft = parse("请提醒我明天早上八点交房租")

        assertEquals("交房租", draft.task.title)
    }

    @Test
    fun `missing time falls back to next minute with warning`() {
        val draft = parse("提醒我交房租")

        assertEquals("交房租", draft.task.title)
        assertEquals(RuleType.ONCE, draft.task.ruleType)
        assertTrue(draft.warnings.isNotEmpty())
        assertEquals(
            LocalDateTime.of(2026, 12, 12, 10, 1),
            draft.task.startDate!!.atTime(draft.task.triggerHour, draft.task.triggerMinute),
        )
    }

    @Test
    fun `empty title is rejected`() {
        val result = VoiceTaskParser.parse("明天八点提醒我", now, settings)
        assertTrue(result is VoiceParseResult.Failure)
    }

    @Test
    fun `parses app launch target`() {
        val draft = parse("今天下午两点打开微信", installedApps)

        assertEquals("打开微信", draft.task.title)
        assertEquals("com.tencent.mm", draft.task.appPackage)
        assertEquals("微信", draft.task.appLabel)
        assertEquals(14, draft.task.triggerHour)
    }

    @Test
    fun `keeps text after app launch as title`() {
        val draft = parse("今天下午两点打开微信给张总发消息", installedApps)

        assertEquals("给张总发消息", draft.task.title)
        assertEquals("com.tencent.mm", draft.task.appPackage)
        assertEquals("微信", draft.task.appLabel)
    }

    @Test
    fun `prefers the longest installed app name`() {
        val draft = parse("下午三点打开企业微信", installedApps)

        assertEquals("打开企业微信", draft.task.title)
        assertEquals("com.tencent.wework", draft.task.appPackage)
        assertEquals("企业微信", draft.task.appLabel)
    }

    @Test
    fun `parses launch verb with polite prefix`() {
        val draft = parse("下午三点提醒我打开钉钉打卡", installedApps)

        assertEquals("打卡", draft.task.title)
        assertEquals("com.alibaba.android.rimet", draft.task.appPackage)
        assertEquals("钉钉", draft.task.appLabel)
    }

    @Test
    fun `unknown app stays in title and warns`() {
        val draft = parse("下午三点打开不存在的应用", installedApps)

        assertEquals("打开不存在的应用", draft.task.title)
        assertEquals(null, draft.task.appPackage)
        assertTrue(draft.warnings.any { it.contains("应用") })
    }

    @Test
    fun `parses monthly interval with day`() {
        val draft = parse("每两个月15号交房租")

        assertEquals(RuleType.INTERVAL, draft.task.ruleType)
        assertEquals(IntervalUnit.MONTH, draft.task.intervalUnit)
        assertEquals(2, draft.task.intervalN)
        assertEquals(LocalDate.of(2026, 12, 15), draft.task.startDate)
    }
}
