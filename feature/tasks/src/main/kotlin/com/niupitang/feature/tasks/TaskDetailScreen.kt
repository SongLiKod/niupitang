package com.niupitang.feature.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.ImportantBadge
import com.niupitang.core.design.component.TapToComplete
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarCountdown
import com.niupitang.core.design.component.SugarIconButton
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarSettingRow
import com.niupitang.core.design.component.SugarThread
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.component.StrengthBadge
import com.niupitang.core.design.component.taskCardSharedBounds
import com.niupitang.core.design.component.taskTitleSharedElement
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalHoldToCompleteMillis
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.LaunchResult
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderLog
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskState
import com.niupitang.domain.model.locationLabel
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun TaskDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmGiveUp by remember { mutableStateOf(false) }
    var confirmSecond by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val task = state.task
    val titleSharedModifier = if (task != null) {
        Modifier.taskTitleSharedElement(task.id)
    } else {
        Modifier
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                TaskDetailEffect.Deleted -> onBack()
                is TaskDetailEffect.Duplicated -> onOpenTask(effect.newId)
                is TaskDetailEffect.Message -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = effect.text,
                        duration = SnackbarDuration.Long,
                    )
                }
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar(
                title = task?.title ?: "任务详情",
                onBack = onBack,
                titleModifier = titleSharedModifier,
                actions = {
                    if (task != null) {
                        SugarIconButton(SugarIcons.Copy, "复制任务", viewModel::duplicate)
                        SugarIconButton(SugarIcons.Edit, "编辑任务", { onEdit(task.id) })
                    }
                },
            )
            if (task == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (state.loading) "正在找…" else "这个任务不见了", color = colors.ink2)
                }
                return@Column
            }
            LazyColumn(
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { DetailHero(task, state.now, state.leaveRange, state.activeMute) }
                item {
                    SugarCard(Modifier.padding(horizontal = SugarSpacing.page)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("重要任务", color = colors.ink, fontSize = 15.sp)
                                Text("常驻首页、每日概览和桌面组件", color = colors.ink2, fontSize = 11.sp)
                            }
                            Switch(
                                checked = task.important,
                                onCheckedChange = viewModel::setImportant,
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
                item {
                    ReminderReliabilityCard(
                        task.strengthLevel,
                        Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
                item {
                    SugarCard(Modifier.padding(horizontal = SugarSpacing.page)) {
                        Text("规则", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
                        Spacer(Modifier.height(6.dp))
                        Text(task.ruleSummary(), color = colors.ink2, fontSize = 13.sp)
                        task.note?.trim()?.takeIf { it.isNotEmpty() }?.let { note ->
                            Text("备注：$note", color = colors.ink2, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                        if (task.maxOccurrences != null) {
                            Text("总次数 ${task.doneOccurrences}/${task.maxOccurrences}", color = colors.ink2, fontSize = 13.sp)
                        }
                        if (task.endDate != null) {
                            Text("截止日期 ${task.endDate}", color = colors.ink2, fontSize = 13.sp)
                        }
                        val today = state.now.atZone(ZoneId.systemDefault()).toLocalDate()
                        state.leaveRange?.let { leave ->
                            val prefix = if (!leave.start.isAfter(today)) "暂停中" else "已安排暂停"
                            Text("$prefix：${leave.start} 至 ${leave.endInclusive}（期间不响铃）", color = colors.caramel, fontSize = 13.sp)
                        }
                        if (task.preAlertMinutes > 0) {
                            Text("提前 ${task.preAlertMinutes} 分钟轻提醒", color = colors.ink2, fontSize = 13.sp)
                        }
                        Text(
                            "催办间隔 ${task.repeatIntervalMinutes} 分钟 · 稍后 ${task.snoozeMinutes} 分钟",
                            color = colors.ink2,
                            fontSize = 13.sp,
                        )
                        Text(
                            if (task.soundUri == null) "提醒声音：跟随全局" else "提醒声音：${selectionLabel(task.soundUri)}",
                            color = colors.ink2,
                            fontSize = 13.sp,
                        )
                        val styleSummary = when (task.fullscreenStyleMode) {
                            com.niupitang.domain.model.TaskFullscreenStyleMode.DEFAULT -> "全屏样式：跟随全局"
                            com.niupitang.domain.model.TaskFullscreenStyleMode.SPECIFIC -> "全屏样式：指定样式"
                            com.niupitang.domain.model.TaskFullscreenStyleMode.RANDOM ->
                                "全屏样式：随机（${task.fullscreenRandomCategory?.label ?: "全部样式"}）"
                        }
                        Text(styleSummary, color = colors.ink2, fontSize = 13.sp)
                        if (task.appLabel != null) {
                            Text("目标应用：${task.appLabel}（打开应用并尝试进入相关页面）", color = colors.ink2, fontSize = 13.sp)
                        }
                        state.locationPreset?.let { preset ->
                            Text("模拟位置：${preset.locationLabel()}", color = colors.ink2, fontSize = 13.sp)
                        }
                    }
                }
                item {
                    DetailActions(
                        task = task,
                        onComplete = {
                            if (StrengthPolicy.base(task.strengthLevel).ackMode == AckMode.HOLD_THEN_CONFIRM) {
                                confirmSecond = true
                            } else viewModel.complete()
                        },
                        onSnooze = viewModel::snooze,
                        onSkip = viewModel::skip,
                        onGiveUp = { confirmGiveUp = true },
                        onToggle = viewModel::toggle,
                        onDelete = { confirmDelete = true },
                    )
                }
                item { StatsCard(state.logs) }
                item { SugarSectionTitle("提醒历史") }
                if (state.logs.isEmpty()) {
                    item {
                        Text(
                            "还没有记录。第一次触发后，这里会留下每一次催办。",
                            color = colors.ink2,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 8.dp),
                        )
                    }
                } else {
                    items(state.logs.size) { index -> LogRow(state.logs[index]) }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
        )
    }

    if (confirmDelete) {
        SugarConfirmDialog(
            title = "删掉「${task?.title}」？",
            message = "提醒记录会一起删除。这个动作不能撤回。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    if (confirmGiveUp) {
        SugarConfirmDialog(
            title = "今天别再响？",
            message = "会记一次投降，不标记完成，明天恢复。",
            confirmText = "今天算了",
            danger = true,
            onConfirm = {
                confirmGiveUp = false
                viewModel.giveUp()
            },
            onDismiss = { confirmGiveUp = false },
        )
    }
    if (confirmSecond) {
        SugarConfirmDialog(
            title = "确认完成？",
            message = "糊住档需要第二次确认。",
            confirmText = "确认完成",
            onConfirm = {
                confirmSecond = false
                viewModel.complete()
            },
            onDismiss = { confirmSecond = false },
        )
    }
}

@Composable
private fun DetailHero(
    task: Task,
    now: java.time.Instant,
    leaveRange: ClosedRange<LocalDate>?,
    activeMute: com.niupitang.domain.model.MuteWindow?,
) {
    val colors = LocalSugarColors.current
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page)
            .taskCardSharedBounds(task.id),
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (task.important) {
                        ImportantBadge()
                        Spacer(Modifier.width(6.dp))
                    }
                    StrengthBadge(task.strengthLevel, alertTint = task.state == TaskState.AWAITING_ACK)
                    Spacer(Modifier.width(8.dp))
                    val today = LocalDate.now()
                    Text(
                        when {
                            leaveRange?.contains(today) == true -> "暂停中"
                            task.state == TaskState.AWAITING_ACK -> "催办中"
                            task.state == TaskState.SNOOZED -> "已延后"
                            task.state == TaskState.SKIPPED -> "今天跳过"
                            task.state == TaskState.ARCHIVED -> "已归档"
                            task.state == TaskState.DONE -> "已完成"
                            else -> if (task.enabled) "待触发" else "已暂停"
                        },
                        color = if (task.state == TaskState.AWAITING_ACK) colors.alert else colors.ink2,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    task.nextFireAt?.let { TimeText.dateTime(it) } ?: "没有下一次",
                    color = colors.ink2,
                    fontSize = 12.sp,
                )
                if (task.muted && task.enabled &&
                    task.state != TaskState.DONE && task.state != TaskState.ARCHIVED
                ) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "本任务已静音 · 不出声，完成不播报",
                        color = colors.caramel,
                        fontSize = 12.sp,
                    )
                }
                if (activeMute != null && task.enabled &&
                    task.state != TaskState.DONE && task.state != TaskState.ARCHIVED
                ) {
                    Spacer(Modifier.height(3.dp))
                    val endTime = activeMute.endAt.atZone(ZoneId.systemDefault())
                        .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
                    Text(
                        "静音中 · 至 $endTime 前不出声",
                        color = colors.alert,
                        fontSize = 12.sp,
                    )
                }
            }
            MascotSugar(
                stretch = StrengthPolicy.base(task.strengthLevel).mascotStretch,
                alertTint = task.state == TaskState.AWAITING_ACK,
                modifier = Modifier.width(96.dp).height(66.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        SugarCountdown(
            target = task.nextFireAt,
            now = now,
            alertTint = task.state == TaskState.AWAITING_ACK,
        )
        Spacer(Modifier.height(4.dp))
        SugarThread(Modifier.fillMaxWidth().height(24.dp), progress = 1f, animated = task.state == TaskState.AWAITING_ACK)
    }
}

@Composable
private fun DetailActions(
    task: Task,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
    onGiveUp: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val holdText = TimeText.holdDuration(LocalHoldToCompleteMillis.current)
    val ackMode = StrengthPolicy.base(task.strengthLevel).ackMode
    val terminal = task.state == TaskState.DONE || task.state == TaskState.ARCHIVED
    SugarCard(Modifier.padding(horizontal = SugarSpacing.page)) {
        if (terminal) {
            Text("这个任务已经结束", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
            Spacer(Modifier.height(4.dp))
            Text(
                "重新开启后会按当前规则重新计算下一次提醒，不会被误完成永久锁死。",
                color = colors.ink2,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(10.dp))
            SugarPrimaryButton(
                text = "重新开启任务",
                onClick = onToggle,
                modifier = Modifier.fillMaxWidth(),
                icon = SugarIcons.Play,
            )
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("删除任务", color = colors.alert)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (ackMode == AckMode.TAP) {
                    TapToComplete(
                        onComplete = onComplete,
                        label = "点一下完成",
                        size = 106.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        "点一下就能完成；完成后按规则排下一次",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    HoldToComplete(
                        onComplete = onComplete,
                        label = if (ackMode == AckMode.HOLD_THEN_CONFIRM) "按住再确认" else "按住完成",
                        size = 106.dp,
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        if (ackMode == AckMode.HOLD_THEN_CONFIRM) "糊住档：长按 $holdText + 二次确认" else "拉丝档：长按 $holdText 才算完成",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SugarOutlineButton("稍后 ${task.snoozeMinutes} 分", onSnooze, Modifier.weight(1f))
                SugarOutlineButton("跳过今天", onSkip, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SugarOutlineButton(if (task.enabled) "暂停任务" else "恢复任务", onToggle, Modifier.weight(1f))
                SugarOutlineButton("今天别再响", onGiveUp, Modifier.weight(1f))
            }
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("删除任务", color = colors.alert)
            }
        }
    }
}

@Composable
private fun StatsCard(logs: List<ReminderLog>) {
    val colors = LocalSugarColors.current
    val completed = logs.count { it.action == ReminderAction.COMPLETE }
    val ignored = logs.count { it.action == ReminderAction.IGNORED }
    val snoozed = logs.count { it.action == ReminderAction.SNOOZE }
    val givenUp = logs.count { it.action == ReminderAction.GIVE_UP }
    val delayed = logs.count { it.delayed }
    SugarCard(Modifier.padding(horizontal = SugarSpacing.page)) {
        Text("到达率与交手记录", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Stat("完成", completed, colors.success)
            Stat("忽略", ignored, colors.alert)
            Stat("延后", snoozed, colors.caramel)
            Stat("投降", givenUp, colors.ink2)
        }
        if (delayed > 0) {
            Spacer(Modifier.height(6.dp))
            Text("有 $delayed 次触发延迟超过 10 秒，建议检查电池白名单。", color = colors.alert, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Stat(label: String, value: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = SugarText.mono.copy(fontSize = 22.sp), color = color)
        Text(label, color = LocalSugarColors.current.ink2, fontSize = 11.sp)
    }
}

@Composable
private fun LogRow(log: ReminderLog) {
    val colors = LocalSugarColors.current
    val actionText = when (log.action) {
        ReminderAction.COMPLETE -> "完成"
        ReminderAction.SNOOZE -> "稍后"
        ReminderAction.SKIP -> "跳过今天"
        ReminderAction.GIVE_UP -> "投降"
        ReminderAction.IGNORED -> "被忽略"
        null -> "待响应"
    }
    val tint = when (log.action) {
        ReminderAction.COMPLETE -> colors.success
        ReminderAction.GIVE_UP, ReminderAction.IGNORED -> colors.alert
        else -> colors.caramel
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page, vertical = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 5.dp).size(7.dp).background(tint, CircleShape))
            Box(Modifier.width(1.dp).height(30.dp).background(colors.line))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(actionText, color = tint, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(TimeText.logTime(log.firedAt), color = colors.ink2, style = SugarText.mono.copy(fontSize = 11.sp))
            }
            Text(
                "第 ${log.attemptNo} 次 · ${log.channel.name.lowercase()} · ${log.strength.label}" +
                    (log.launchResult?.takeIf { it != LaunchResult.NONE }?.let { " · 拉起 ${it.name}" } ?: ""),
                color = colors.ink2,
                fontSize = 11.sp,
            )
        }
    }
}
