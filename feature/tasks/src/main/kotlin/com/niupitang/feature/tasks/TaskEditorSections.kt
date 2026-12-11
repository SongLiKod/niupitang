package com.niupitang.feature.tasks

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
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
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.Task
import com.niupitang.domain.usecase.WEEKDAYS_EVERY_DAY_MASK
import com.niupitang.domain.usecase.WEEKDAYS_WORKDAYS_MASK

enum class DateTarget { START, END }

@Composable
fun GoalSection(task: Task, update: ((Task) -> Task) -> Unit) {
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
    }
}

@Composable
fun WhenSection(
    task: Task,
    update: ((Task) -> Task) -> Unit,
    onPickTime: () -> Unit,
    onPickDate: (DateTarget) -> Unit,
    onRuleType: (RuleType) -> Unit,
) {
    EditorCard(number = 2, title = "什么时候") {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onPickTime)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("触发时间", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
                Text(
                    "%02d:%02d".format(task.triggerHour, task.triggerMinute),
                    style = SugarText.countdownSmall.copy(fontSize = 40.sp),
                    color = LocalSugarColors.current.ink,
                )
            }
            Icon(SugarIcons.Clock, "选择时间", tint = LocalSugarColors.current.caramel, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("重复", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SugarTextField(
                        value = task.intervalN.toString(),
                        onValueChange = { value ->
                            value.toIntOrNull()?.let { n -> update { it.copy(intervalN = n.coerceIn(1, 30)) } }
                        },
                        label = "每 N",
                        modifier = Modifier.width(110.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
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
            Text("日期范围（可选）", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
            DateRow("开始", task.startDate?.toString() ?: "不限") { onPickDate(DateTarget.START) }
            if (task.strengthLevel != StrengthLevel.L4) {
                DateRow("结束", task.endDate?.toString() ?: "不限") { onPickDate(DateTarget.END) }
                if (task.endDate != null) {
                    TextButton(onClick = { update { it.copy(endDate = null) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                        Text("清除结束日期", color = LocalSugarColors.current.ink2, fontSize = 12.sp)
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
    val desc = when (level) {
        StrengthLevel.L1 -> "静音通知，可划掉，点一下完成"
        StrengthLevel.L2 -> "常驻通知，每 5 分钟复现，震动"
        StrengthLevel.L3 -> "全屏页 + 拉起目标应用，长按 600ms"
        StrengthLevel.L4 -> "不可撤销全屏 + 穿透勿扰，长按再确认"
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
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1, 3, 5, 10, 15, 30).forEach { minutes ->
                SugarChip("${minutes}分", task.repeatIntervalMinutes == minutes) {
                    update { it.copy(repeatIntervalMinutes = minutes) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("「稍后」默认时长", color = colors.ink2, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
fun LaunchSection(
    task: Task,
    installedApps: List<InstalledApp>,
    presets: List<LocationPreset>,
    update: ((Task) -> Task) -> Unit,
    onPickApp: () -> Unit,
) {
    val colors = LocalSugarColors.current
    EditorCard(number = 5, title = "拉起谁") {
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
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SugarChip("不绑定", task.locationPresetId == null) {
                    update { it.copy(locationPresetId = null) }
                }
                presets.take(4).forEach { preset ->
                    SugarChip(preset.name, task.locationPresetId == preset.id) {
                        update { it.copy(locationPresetId = preset.id) }
                    }
                }
            }
        }
        if (installedApps.isEmpty()) {
            Text("没有读取到应用列表，可手动填写深链。", color = colors.ink2, fontSize = 11.sp)
        }
    }
}

@Composable
private fun EditorCard(number: Int, title: String, content: @Composable () -> Unit) {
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
                            if (selected) colors.caramel.copy(alpha = 0.16f) else colors.surface2,
                            CircleShape,
                        )
                        .clickable { onChange(mask xor (1 shl index)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(name, color = if (selected) colors.caramel else colors.ink2, fontSize = 12.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onChange(WEEKDAYS_WORKDAYS_MASK) }) {
                Text("仅工作日", color = colors.caramel, fontSize = 12.sp)
            }
            TextButton(onClick = { onChange(WEEKDAYS_EVERY_DAY_MASK) }) {
                Text("每天", color = colors.ink2, fontSize = 12.sp)
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialog(
    initial: java.time.LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (java.time.LocalDate) -> Unit,
) {
    val colors = LocalSugarColors.current
    val state = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("选择日期", style = SugarText.topTitle, color = colors.ink)
            androidx.compose.material3.DatePicker(
                state = state,
                colors = androidx.compose.material3.DatePickerDefaults.colors(
                    containerColor = colors.surface,
                    selectedDayContainerColor = colors.caramel,
                    selectedDayContentColor = colors.surface,
                    todayContentColor = colors.caramel,
                    todayDateBorderColor = colors.caramel,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = {
                    state.selectedDateMillis?.let { millis ->
                        onConfirm(java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneOffset.UTC).toLocalDate())
                    }
                }) { Text("确定", color = colors.caramel) }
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
