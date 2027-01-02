package com.niupitang.feature.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.LocalDate
import java.time.YearMonth
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.theme.LocalHoldToCompleteMillis
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarIconButton
import com.niupitang.core.design.component.SugarTextField
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.HolidayPolicy
import com.niupitang.domain.model.InstalledApp
import com.niupitang.domain.model.IntervalUnit
import com.niupitang.domain.model.LocationPreset
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.locationDetailText
import com.niupitang.domain.usecase.WEEKDAYS_EVERY_DAY_MASK
import com.niupitang.domain.usecase.WEEKDAYS_WORKDAYS_MASK
import com.niupitang.service.alarmcore.BuiltInReminderSounds

enum class DateTarget { START, END }

@Composable
fun GoalSection(task: Task, update: ((Task) -> Task) -> Unit) {
    val colors = LocalSugarColors.current
    EditorCard(number = 1, title = "做什么") {
        SugarTextField(
            value = task.title,
            onValueChange = { value -> update { it.copy(title = value) } },
            label = "标题",
            placeholder = "比如：下班打卡",
        )
        Spacer(Modifier.height(10.dp))
        SugarTextField(
            value = task.note ?: "",
            onValueChange = { value -> update { it.copy(note = value.ifBlank { null }) } },
            label = "备注（可选）",
            placeholder = "给张总发周报",
            singleLine = false,
            minLines = 2,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("重要任务", color = colors.ink, fontSize = 15.sp)
                Text("常驻首页、每日概览和桌面组件", color = colors.ink2, fontSize = 11.sp)
            }
            Switch(
                checked = task.important,
                onCheckedChange = { checked -> update { it.copy(important = checked) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.surface,
                    checkedTrackColor = colors.caramel,
                    uncheckedThumbColor = colors.ink2,
                    uncheckedTrackColor = colors.surface2,
                ),
            )
        }
    }
}

@Composable
fun WhenSection(
    task: Task,
    update: ((Task) -> Task) -> Unit,
    relativeMode: Boolean,
    relativeTotalMinutes: Int,
    onRelativeMode: (Boolean) -> Unit,
    onRelativeTotalMinutes: (Int) -> Unit,
    onPickTime: () -> Unit,
    onPickDate: (DateTarget) -> Unit,
    onRuleType: (RuleType) -> Unit,
) {
    val colors = LocalSugarColors.current
    EditorCard(number = 2, title = "什么时候") {
        SugarChipFlow {
            SugarChip("指定时刻", !relativeMode) { onRelativeMode(false) }
            SugarChip("多久之后", relativeMode) { onRelativeMode(true) }
        }
        Spacer(Modifier.height(8.dp))
        if (relativeMode) {
            Text("快捷时长", color = colors.ink2, fontSize = 12.sp)
            SugarChipFlow {
                RELATIVE_QUICK_MINUTES.forEach { minutes ->
                    SugarChip(formatRelativeDuration(minutes), relativeTotalMinutes == minutes) {
                        onRelativeTotalMinutes(minutes)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SugarTextField(
                    value = (relativeTotalMinutes / 60).toString(),
                    onValueChange = { value ->
                        value.toIntOrNull()?.let { hours ->
                            onRelativeTotalMinutes(hours.coerceIn(0, 168) * 60 + (relativeTotalMinutes % 60))
                        }
                    },
                    label = "小时",
                    modifier = Modifier.width(110.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                SugarTextField(
                    value = (relativeTotalMinutes % 60).toString(),
                    onValueChange = { value ->
                        value.toIntOrNull()?.let { minutes ->
                            onRelativeTotalMinutes((relativeTotalMinutes / 60) * 60 + minutes.coerceIn(0, 59))
                        }
                    },
                    label = "分钟",
                    modifier = Modifier.width(110.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            Spacer(Modifier.height(6.dp))
            val now = remember(relativeTotalMinutes) { java.time.ZonedDateTime.now() }
            Text(
                formatRelativeTarget(now, relativeTotalMinutes) + " · 保存时起算",
                color = colors.caramel,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "按单次任务保存，到点后自动换成具体日期和时刻。",
                color = colors.ink2,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickTime)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("触发时间", color = colors.ink2, fontSize = 12.sp)
                    Text(
                        "%02d:%02d".format(task.triggerHour, task.triggerMinute),
                        style = SugarText.countdownSmall.copy(fontSize = 40.sp),
                        color = colors.ink,
                    )
                }
                Icon(SugarIcons.Clock, "选择时间", tint = colors.caramel, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text("重复", color = colors.ink2, fontSize = 12.sp)
            SugarChipFlow {
                RuleType.entries.forEach { type ->
                    SugarChip(
                        text = when (type) {
                            RuleType.ONCE -> "单次"
                            RuleType.DAILY -> "每天"
                            RuleType.WEEKLY -> "每周"
                            RuleType.INTERVAL -> "间隔"
                        },
                        selected = task.ruleType == type,
                        onClick = { onRuleType(type) },
                    )
                }
            }
            when (task.ruleType) {
                RuleType.ONCE -> {
                    Spacer(Modifier.height(8.dp))
                    DateRow("日期", task.startDate?.toString() ?: "未选择") { onPickDate(DateTarget.START) }
                }
                RuleType.WEEKLY -> {
                    Spacer(Modifier.height(8.dp))
                    WeekdayRow(task.weekdaysMask) { mask -> update { it.copy(weekdaysMask = mask) } }
                }
                RuleType.INTERVAL -> {
                    Spacer(Modifier.height(8.dp))
                    SugarTextField(
                        value = task.intervalN.toString(),
                        onValueChange = { value ->
                            value.toIntOrNull()?.let { n -> update { it.copy(intervalN = n.coerceIn(1, 30)) } }
                        },
                        label = "每 N",
                        modifier = Modifier.width(110.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.height(6.dp))
                    SugarChipFlow {
                        IntervalUnit.entries.forEach { unit ->
                            SugarChip(
                                text = when (unit) {
                                    IntervalUnit.DAY -> "天"
                                    IntervalUnit.WEEK -> "周"
                                    IntervalUnit.MONTH -> "月"
                                },
                                selected = task.intervalUnit == unit,
                                onClick = { update { it.copy(intervalUnit = unit) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    DateRow("起始日", task.startDate?.toString() ?: "未选择") { onPickDate(DateTarget.START) }
                }
                RuleType.DAILY -> Unit
            }
            if (task.ruleType != RuleType.ONCE) {
                Spacer(Modifier.height(8.dp))
                Text("日期范围（可选）", color = colors.ink2, fontSize = 12.sp)
                DateRow("开始", task.startDate?.toString() ?: "不限") { onPickDate(DateTarget.START) }
                if (task.strengthLevel != StrengthLevel.L4) {
                    DateRow("结束", task.endDate?.toString() ?: "不限") { onPickDate(DateTarget.END) }
                    if (task.endDate != null) {
                        TextButton(onClick = { update { it.copy(endDate = null) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                            Text("清除结束日期", color = colors.ink2, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (task.strengthLevel == StrengthLevel.L4) {
            Spacer(Modifier.height(8.dp))
            Text(
                "糊住档的结束条件在「怎么催」卡片里填写。",
                color = LocalSugarColors.current.ink2,
                fontSize = 11.sp,
            )
        } else {
            Spacer(Modifier.height(8.dp))
            SugarTextField(
                value = task.maxOccurrences?.toString() ?: "",
                onValueChange = { value ->
                    update { it.copy(maxOccurrences = value.toIntOrNull()?.coerceIn(1, 999)) }
                },
                label = "总次数（留空不限）",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("节假日策略", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
        SugarChipFlow {
            listOf(
                HolidayPolicy.IGNORE to "不区分",
                HolidayPolicy.SKIP to "跳过节假日",
                HolidayPolicy.ONLY to "仅节假日",
            ).forEach { (policy, label) ->
                SugarChip(label, task.holidayPolicy == policy) { update { it.copy(holidayPolicy = policy) } }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("预提醒", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
        SugarChipFlow {
            listOf(0, 5, 10, 15, 30, 60).forEach { minutes ->
                SugarChip(
                    if (minutes == 0) "不提醒" else "提前${minutes}分",
                    task.preAlertMinutes == minutes,
                ) { update { it.copy(preAlertMinutes = minutes) } }
            }
        }
    }
}

@Composable
fun StrengthSection(
    task: Task,
    update: ((Task) -> Task) -> Unit,
    onRequestLevel: (StrengthLevel) -> Unit,
    onOpenWizard: () -> Unit,
    onAutoEscalate: (Boolean) -> Unit,
    onPickEndDate: () -> Unit,
) {
    val colors = LocalSugarColors.current
    EditorCard(number = 3, title = "怎么催") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("提醒等级", color = colors.ink2, fontSize = 12.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenWizard, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("两问定档", color = colors.caramel, fontSize = 12.sp)
            }
        }
        StrengthLevel.entries.forEach { level ->
            LevelOption(level, task.strengthLevel == level) { onRequestLevel(level) }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("被忽略后自动加码", color = colors.ink, fontSize = 15.sp)
                Text("第 2 次缩短间隔，第 3 次升级呈现，第 5 次更响", color = colors.ink2, fontSize = 11.sp)
            }
            Switch(
                checked = task.autoEscalate,
                onCheckedChange = onAutoEscalate,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.surface,
                    checkedTrackColor = colors.caramel,
                    uncheckedThumbColor = colors.ink2,
                    uncheckedTrackColor = colors.surface2,
                ),
            )
        }
        if (task.strengthLevel == StrengthLevel.L4) {
            Spacer(Modifier.height(10.dp))
            Text("结束条件（糊住档必填）", style = SugarText.topTitle.copy(fontSize = 14.sp), color = colors.alert)
            Text(
                "不允许无限期。总次数和截止日期至少填一项；两项都填时，先到哪个就按哪个结束。",
                color = colors.ink2,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(8.dp))
            SugarTextField(
                value = task.maxOccurrences?.toString() ?: "",
                onValueChange = { value ->
                    update { it.copy(maxOccurrences = value.toIntOrNull()?.coerceIn(1, 999)) }
                },
                label = "总次数上限（1–999）",
                placeholder = "比如：7",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Spacer(Modifier.height(2.dp))
            DateRow("截止日期", task.endDate?.toString() ?: "未设置") { onPickEndDate() }
            if (task.endDate != null) {
                TextButton(
                    onClick = { update { it.copy(endDate = null) } },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    Text("清除截止日期", color = colors.ink2, fontSize = 12.sp)
                }
            }
            if (task.maxOccurrences == null && task.endDate == null) {
                Text("两项都空着，保存会被拦下。", color = colors.alert, fontSize = 12.sp)
            } else {
                Text(
                    buildString {
                        append("当前结束条件：")
                        val parts = buildList {
                            task.maxOccurrences?.let { add("总次数 $it 次") }
                            task.endDate?.let { add("截止 $it") }
                        }
                        append(parts.joinToString(" / "))
                    },
                    color = colors.success,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun LevelOption(level: StrengthLevel, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalSugarColors.current
    val holdText = TimeText.holdDuration(LocalHoldToCompleteMillis.current)
    val desc = when (level) {
        StrengthLevel.L1 -> "静音通知，可划掉，点一下完成"
        StrengthLevel.L2 -> "常驻通知，每 5 分钟复现，震动"
        StrengthLevel.L3 -> "全屏页 + 拉起目标应用，长按 $holdText"
        StrengthLevel.L4 -> "不可撤销全屏 + 穿透勿扰，长按 $holdText 再确认"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .background(
                if (selected) colors.caramel.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent,
                androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(15.dp)
                .background(
                    if (selected) colors.caramel else colors.surface2,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(5.dp).background(colors.surface, CircleShape))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(level.label, color = if (selected) colors.caramel else colors.ink, fontSize = 14.sp)
            Text(desc, color = colors.ink2, fontSize = 11.sp)
        }
    }
}

@Composable
fun NagSection(task: Task, update: ((Task) -> Task) -> Unit) {
    val colors = LocalSugarColors.current
    EditorCard(number = 4, title = "催多久") {
        Text("催办间隔", color = colors.ink2, fontSize = 12.sp)
        SugarChipFlow {
            listOf(1, 3, 5, 10, 15, 30).forEach { minutes ->
                SugarChip("${minutes}分", task.repeatIntervalMinutes == minutes) {
                    update { it.copy(repeatIntervalMinutes = minutes) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("「稍后」默认时长", color = colors.ink2, fontSize = 12.sp)
        SugarChipFlow {
            listOf(5, 10, 15, 30).forEach { minutes ->
                SugarChip("${minutes}分", task.snoozeMinutes == minutes) {
                    update { it.copy(snoozeMinutes = minutes) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "每日催办上限：${task.strengthLevel.dailyNagLimit} 次（由等级决定，到顶转常驻通知，绝不自动完成）",
            color = colors.ink2,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun SoundSection(
    taskSound: String?,
    globalSound: String?,
    muted: Boolean,
    onMutedChange: (Boolean) -> Unit,
    onPick: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalSugarColors.current
    EditorCard(number = 5, title = "提醒声音") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("此任务静音", color = colors.ink, fontSize = 15.sp)
                Text(
                    "提醒照常弹出但不出声、不振动；完成任务也不播报",
                    color = colors.ink2,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                )
            }
            Switch(
                checked = muted,
                onCheckedChange = onMutedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.surface,
                    checkedTrackColor = colors.caramel,
                    uncheckedThumbColor = colors.ink2,
                    uncheckedTrackColor = colors.surface2,
                ),
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onPick)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (taskSound == null) "跟随全局" else "本条任务独立设置",
                    color = colors.ink2,
                    fontSize = 12.sp,
                )
                Text(taskSoundLabel(taskSound, globalSound), color = colors.ink, fontSize = 15.sp)
            }
            Icon(SugarIcons.Bell, "选择声音", tint = colors.caramel, modifier = Modifier.size(22.dp))
        }
        if (taskSound != null) {
            TextButton(
                onClick = onReset,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                Text("恢复跟随全局", color = colors.ink2, fontSize = 12.sp)
            }
        }
        Text(
            "不单独设置时，跟随「设置 → 提醒铃声」。完成播报在设置里单独开关。",
            color = colors.ink2,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun taskSoundLabel(taskSound: String?, globalSound: String?): String =
    if (taskSound == null) {
        "跟随全局 · ${selectionLabel(globalSound)}"
    } else {
        selectionLabel(taskSound)
    }

internal fun selectionLabel(value: String?): String = when {
    value == null || value == SoundSelection.SYSTEM_DEFAULT -> "系统默认闹钟音"
    SoundSelection.isBuiltIn(value) && BuiltInReminderSounds.fromSelection(value) != null ->
        "牛皮糖语音 · ${BuiltInReminderSounds.fromSelection(value)?.title ?: "已选择"}"
    SoundSelection.isBuiltIn(value) -> "内置语音 · 音频还没生成好，先用系统默认闹钟音"
    else -> "系统铃声 · 已自定义"
}

@Composable
fun LaunchSection(
    task: Task,
    installedApps: List<InstalledApp>,
    presets: List<LocationPreset>,
    update: ((Task) -> Task) -> Unit,
    onPickApp: () -> Unit,
) {
    val colors = LocalSugarColors.current
    EditorCard(number = 7, title = "拉起谁") {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onPickApp)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("目标应用", color = colors.ink2, fontSize = 12.sp)
                Text(task.appLabel ?: "不拉起应用", color = colors.ink, fontSize = 15.sp)
            }
            Icon(SugarIcons.Apps, "选择应用", tint = colors.ink2)
        }
        if (task.appPackage != null) {
            TextButton(
                onClick = { update { it.copy(appPackage = null, appLabel = null, appDeeplink = null) } },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) { Text("清除目标应用", color = colors.ink2, fontSize = 12.sp) }
            Spacer(Modifier.height(4.dp))
            SugarTextField(
                value = task.appDeeplink ?: "",
                onValueChange = { value -> update { it.copy(appDeeplink = value.ifBlank { null }) } },
                label = "深链（可选）",
                placeholder = "dingtalk://…",
            )
        }
        Text(
            "自动打开应用并尝试进入相关页面，不承诺一定落到打卡按钮。",
            color = colors.ink2,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (presets.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("绑定模拟位置（实验室）", color = colors.ink2, fontSize = 12.sp)
            SugarChipFlow {
                SugarChip("不绑定", task.locationPresetId == null) {
                    update { it.copy(locationPresetId = null) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presets.take(4).forEach { preset ->
                    PresetBindingOption(
                        preset = preset,
                        selected = task.locationPresetId == preset.id,
                        onClick = { update { it.copy(locationPresetId = preset.id) } },
                    )
                }
            }
        }
        if (installedApps.isEmpty()) {
            Text("没有读取到应用列表，可手动填写深链。", color = colors.ink2, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PresetBindingOption(
    preset: LocationPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val shape = RoundedCornerShape(14.dp)
    val detail = preset.locationDetailText()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.caramel.copy(alpha = 0.12f) else colors.surface2.copy(alpha = 0.55f))
            .border(1.dp, if (selected) colors.caramel else colors.line, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                preset.name,
                color = if (selected) colors.caramel else colors.ink,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Spacer(Modifier.width(6.dp))
                Text(
                    "已绑定",
                    color = colors.surface,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .background(colors.caramel, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
        Text(
            detail,
            color = colors.ink2,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun EditorCard(number: Int, title: String, content: @Composable () -> Unit) {
    val colors = LocalSugarColors.current
    SugarCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(colors.caramel, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("$number", color = colors.surface, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text(title, style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun DateRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = LocalSugarColors.current.ink2, fontSize = 12.sp, modifier = Modifier.width(48.dp))
        Text(value, color = LocalSugarColors.current.ink, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Icon(SugarIcons.ChevronRight, null, tint = LocalSugarColors.current.ink2, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun WeekdayRow(mask: Int, onChange: (Int) -> Unit) {
    val colors = LocalSugarColors.current
    val names = listOf("一", "二", "三", "四", "五", "六", "日")
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            names.forEachIndexed { index, name ->
                val selected = (mask shr index) and 1 == 1
                Box(
                    Modifier
                        .size(32.dp)
                        .background(
                            if (selected) colors.caramel else colors.surface2,
                            CircleShape,
                        )
                        .border(
                            1.dp,
                            if (selected) colors.caramel else colors.line,
                            CircleShape,
                        )
                        .clickable { onChange(mask xor (1 shl index)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        color = if (selected) colors.surface else colors.ink2,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SugarChip(
                text = "仅工作日",
                selected = mask == WEEKDAYS_WORKDAYS_MASK,
                onClick = { onChange(WEEKDAYS_WORKDAYS_MASK) },
            )
            SugarChip(
                text = "每天",
                selected = mask == WEEKDAYS_EVERY_DAY_MASK,
                onClick = { onChange(WEEKDAYS_EVERY_DAY_MASK) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    val colors = LocalSugarColors.current
    val state = androidx.compose.material3.rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = true,
    )
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("选择时间", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TimePicker(state = state, colors = androidx.compose.material3.TimePickerDefaults.colors(
                clockDialColor = colors.surface2,
                selectorColor = colors.caramel,
                containerColor = colors.surface,
                timeSelectorSelectedContainerColor = colors.caramel.copy(alpha = 0.18f),
                timeSelectorSelectedContentColor = colors.caramel,
                timeSelectorUnselectedContainerColor = colors.surface2,
                timeSelectorUnselectedContentColor = colors.ink,
                clockDialSelectedContentColor = colors.surface,
                clockDialUnselectedContentColor = colors.ink,
            ))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = { onConfirm(state.hour, state.minute) }) {
                    Text("确定", color = colors.caramel)
                }
            }
        }
    }
}

@Composable
fun DatePickerDialog(
    initial: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
) {
    val colors = LocalSugarColors.current
    var selected by remember(initial) { mutableStateOf(initial) }
    var visibleMonth by remember(initial) { mutableStateOf(YearMonth.from(initial)) }
    val today = LocalDate.now()
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        SugarCard(
            Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 380.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${visibleMonth.year}年${visibleMonth.monthValue}月",
                    style = SugarText.topTitle.copy(fontSize = 16.sp),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                SugarIconButton(
                    icon = SugarIcons.Back,
                    contentDescription = "上个月",
                    onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                )
                SugarIconButton(
                    icon = SugarIcons.ChevronRight,
                    contentDescription = "下个月",
                    onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth()) {
                weekLabels.forEach { label ->
                    Text(
                        label,
                        color = if (label == "六" || label == "日") colors.caramel else colors.ink2,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            CalendarMonthGrid(
                month = visibleMonth,
                selected = selected,
                today = today,
                onSelect = { selected = it },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = { onConfirm(selected) }) {
                    Text("确定", color = colors.caramel)
                }
            }
        }
    }
}

@Composable
private fun CalendarMonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val colors = LocalSugarColors.current
    val firstDay = month.atDay(1)
    val leadingBlanks = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()
    val weekCount = (leadingBlanks + daysInMonth + 6) / 7

    Column(Modifier.fillMaxWidth()) {
        repeat(weekCount) { week ->
            Row(Modifier.fillMaxWidth()) {
                repeat(7) { weekday ->
                    val cellIndex = week * 7 + weekday
                    val day = cellIndex - leadingBlanks + 1
                    Box(
                        Modifier
                            .weight(1f)
                            .height(38.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (day in 1..daysInMonth) {
                            val date = month.atDay(day)
                            val isSelected = date == selected
                            val isToday = date == today
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) colors.caramel else Color.Transparent)
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.dp, colors.caramel, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { onSelect(date) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$day",
                                    color = when {
                                        isSelected -> colors.surface
                                        isToday -> colors.caramel
                                        weekday >= 5 -> colors.caramel
                                        else -> colors.ink
                                    },
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppPickerDialog(
    apps: List<InstalledApp>,
    selected: String?,
    onDismiss: () -> Unit,
    onSelect: (InstalledApp?) -> Unit,
) {
    val colors = LocalSugarColors.current
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        if (query.isBlank()) apps else apps.filter {
            it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        SugarCard(Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            Text("选择目标应用", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            SugarTextField(query, { query = it }, "搜索应用")
            Spacer(Modifier.height(8.dp))
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                TextButton(onClick = { onSelect(null) }) {
                    Text("不拉起应用", color = colors.ink2)
                }
                filtered.forEach { app ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(app) }
                            .padding(vertical = 9.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(app.label, color = if (app.packageName == selected) colors.caramel else colors.ink, modifier = Modifier.weight(1f))
                        Text(app.packageName, color = colors.ink2, fontSize = 10.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
            }
        }
    }
}
