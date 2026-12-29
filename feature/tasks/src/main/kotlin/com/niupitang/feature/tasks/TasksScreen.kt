package com.niupitang.feature.tasks

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.LocalNavCollapsed
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarEmptyState
import com.niupitang.core.design.component.SugarIconButton
import com.niupitang.core.design.component.SugarLargeTitle
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarTaskCard
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.locationLabel
import com.niupitang.service.alarmcore.BuiltInReminderSounds
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TasksScreen(
    onCreateTask: () -> Unit,
    onVoiceCreate: () -> Unit,
    onOpenLeaves: () -> Unit,
    onOpenAlarmStyle: () -> Unit,
    onOpenTask: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TasksViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val navCollapsed = LocalNavCollapsed.current
    var pendingDelete by remember { mutableStateOf<Task?>(null) }
    var pendingComplete by remember { mutableStateOf<Task?>(null) }
    var pendingToggle by remember { mutableStateOf<Task?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val threshold = with(LocalDensity.current) { 64.dp.roundToPx() }
    LaunchedEffect(listState, navCollapsed) {
        if (navCollapsed == null) return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > threshold
        }.distinctUntilChanged().collect { navCollapsed.value = it }
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is TasksEffect.Failure -> errorMessage = effect.text
            }
        }
    }
    SugarPageBackground(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(SugarSpacing.cardGap),
            ) {
                item {
                    SugarLargeTitle(
                        title = "全部任务",
                        scrollOffset = listState.firstVisibleItemScrollOffset,
                        subtitle = "横滑：完成 / 暂停 · 操作前会确认",
                        actions = {
                            SugarIconButton(
                                icon = SugarIcons.Leave,
                                contentDescription = "暂停计划",
                                onClick = onOpenLeaves,
                                tint = colors.caramel,
                            )
                            SugarIconButton(
                                icon = SugarIcons.Style,
                                contentDescription = "全屏提醒样式",
                                onClick = onOpenAlarmStyle,
                                tint = colors.caramel,
                            )
                            SugarIconButton(
                                icon = SugarIcons.Mic,
                                contentDescription = "语音加任务",
                                onClick = onVoiceCreate,
                                tint = colors.caramel,
                            )
                        },
                    )
                }
                item {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TaskFilter.entries.forEach { filter ->
                            SugarChip(
                                text = filter.label,
                                selected = state.filter == filter,
                                onClick = { viewModel.setFilter(filter) },
                            )
                        }
                    }
                }
                val visible = state.visible()
                if (visible.isEmpty()) {
                    item {
                        SugarEmptyState(
                            title = if (state.filter == TaskFilter.ALL) "这里比脸还干净" else "这一栏是空的",
                            subtitle = "新建任务后，到点它就会自己找上门。",
                        )
                    }
                } else {
                    items(visible.size, key = { visible[it].id }) { index ->
                        val task = visible[index]
                        val appLabel = remember(task.id, task.appPackage, task.appLabel) {
                            taskAppLabel(context, task)
                        }
                        val soundLabel = remember(task.id, task.soundUri, state.globalSoundUri) {
                            taskSoundLabel(context, task, state.globalSoundUri)
                        }
                        val locationLabel = remember(task.locationPresetId, state.locationPresets) {
                            task.locationPresetId?.let { state.locationPresets[it]?.locationLabel() }
                        }
                        SwipeableTaskRow(
                            task = task,
                            now = state.now,
                            appLabel = appLabel,
                            soundLabel = soundLabel,
                            locationLabel = locationLabel,
                            leaveRange = state.leaveRanges[task.id],
                            activeMute = state.activeMute,
                            onClick = { onOpenTask(task.id) },
                            onComplete = { pendingComplete = task },
                            onToggle = { pendingToggle = task },
                            onDelete = { pendingDelete = task },
                        )
                    }
                }
            }
            FloatingActionButton(
                onClick = onCreateTask,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 88.dp),
                containerColor = colors.caramel,
                contentColor = colors.surface,
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(SugarIcons.Add, "新建任务", modifier = Modifier.size(24.dp))
            }
        }
    }

    pendingComplete?.let { task ->
        SugarConfirmDialog(
            title = "把「${task.title}」标记完成？",
            message = "完成后会按规则进入下一次；一次性任务可以在「已完成」里重新开启。",
            confirmText = "完成",
            onConfirm = {
                pendingComplete = null
                viewModel.complete(task)
            },
            onDismiss = { pendingComplete = null },
        )
    }

    pendingToggle?.let { task ->
        val terminal = task.state == com.niupitang.domain.model.TaskState.DONE ||
            task.state == com.niupitang.domain.model.TaskState.ARCHIVED
        val title = when {
            terminal -> "重新开启「${task.title}」？"
            task.enabled -> "暂停「${task.title}」的提醒？"
            else -> "恢复「${task.title}」的提醒？"
        }
        val message = when {
            terminal -> "会按当前规则重新计算下一次提醒；如果截止日期已过，可能会失败。"
            task.enabled -> "暂停后不会再提醒，可以在「已暂停」里恢复。"
            else -> "恢复后会按当前规则继续提醒。"
        }
        val confirmText = when {
            terminal -> "重新开启"
            task.enabled -> "暂停"
            else -> "恢复"
        }
        SugarConfirmDialog(
            title = title,
            message = message,
            confirmText = confirmText,
            onConfirm = {
                pendingToggle = null
                viewModel.toggle(task)
            },
            onDismiss = { pendingToggle = null },
        )
    }

    pendingDelete?.let { task ->
        SugarConfirmDialog(
            title = "删掉「${task.title}」？",
            message = "提醒记录会一起删除。这个动作不能撤回。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(task)
            },
            onDismiss = { pendingDelete = null },
        )
    }

    errorMessage?.let { message ->
        TaskErrorDialog(message = message, onDismiss = { errorMessage = null })
    }
}

@Composable
private fun TaskErrorDialog(message: String, onDismiss: () -> Unit) {
    val colors = LocalSugarColors.current
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("操作没有完成", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(message, color = colors.ink2, fontSize = 13.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("知道了", color = colors.caramel)
                }
            }
        }
    }
}

private fun taskAppLabel(context: Context, task: Task): String? {
    task.appLabel?.takeIf { it.isNotBlank() }?.let { return it }
    val pkg = task.appPackage?.takeIf { it.isNotBlank() } ?: return null
    val pm = context.packageManager
    return runCatching {
        val info = pm.getApplicationInfo(pkg, 0)
        pm.getApplicationLabel(info).toString().takeIf { it.isNotBlank() }
    }.getOrNull() ?: pkg
}

private fun taskSoundLabel(context: Context, task: Task, globalSoundUri: String?): String? {
    val override = task.soundUri
    if (override == SoundSelection.SYSTEM_DEFAULT) return null
    val effective = if (override.isNullOrBlank()) globalSoundUri else override
    if (effective.isNullOrBlank() || effective == SoundSelection.SYSTEM_DEFAULT) return null
    val label = BuiltInReminderSounds.fromSelection(effective)?.title
        ?: ringtoneTitle(context, effective)
        ?: "自定义铃声"
    return if (override.isNullOrBlank()) "全局 · $label" else label
}

private fun ringtoneTitle(context: Context, value: String): String? = runCatching {
    RingtoneManager.getRingtone(context, Uri.parse(value))?.getTitle(context)
}.getOrNull()?.takeIf { it.isNotBlank() }

@Composable
private fun SwipeableTaskRow(
    task: Task,
    now: java.time.Instant,
    appLabel: String?,
    soundLabel: String?,
    locationLabel: String?,
    leaveRange: ClosedRange<java.time.LocalDate>?,
    activeMute: com.niupitang.domain.model.MuteWindow?,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val terminal = task.state == com.niupitang.domain.model.TaskState.DONE ||
        task.state == com.niupitang.domain.model.TaskState.ARCHIVED
    val swipeState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onComplete()
                SwipeToDismissBoxValue.EndToStart -> onToggle()
                SwipeToDismissBoxValue.Settled -> Unit
            }
            false
        },
    )
    key(task.id, task.enabled) {
        SwipeToDismissBox(
            state = swipeState,
            backgroundContent = {
                val start = swipeState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
                Row(
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (start) colors.success.copy(alpha = 0.18f) else colors.surface2)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (start) Arrangement.Start else Arrangement.End,
                ) {
                    if (start) {
                        Icon(SugarIcons.Check, "完成", tint = colors.success)
                        Spacer(Modifier.width(8.dp))
                        Text("完成", color = colors.success)
                    } else {
                        Text(if (task.enabled) "暂停" else "恢复", color = colors.ink2)
                        Spacer(Modifier.width(8.dp))
                        Icon(if (task.enabled) SugarIcons.Pause else SugarIcons.Play, null, tint = colors.ink2)
                    }
                }
            },
            modifier = Modifier.padding(horizontal = SugarSpacing.page),
            enableDismissFromStartToEnd = !terminal,
            enableDismissFromEndToStart = true,
        ) {
            SugarTaskCard(
                task = task,
                now = now,
                onClick = onClick,
                appLabel = appLabel,
                soundLabel = soundLabel,
                locationLabel = locationLabel,
                leaveRange = leaveRange,
                muteWindow = activeMute,
                trailing = {
                    TaskActionsMenu(
                        task = task,
                        onComplete = onComplete,
                        onToggle = onToggle,
                        onDelete = onDelete,
                    )
                },
            )
        }
    }
}

@Composable
private fun TaskActionsMenu(
    task: Task,
    onComplete: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val terminal = task.state == com.niupitang.domain.model.TaskState.DONE ||
        task.state == com.niupitang.domain.model.TaskState.ARCHIVED
    var expanded by remember { mutableStateOf(false) }
    Box {
        SugarIconButton(
            icon = SugarIcons.More,
            contentDescription = "更多操作",
            onClick = { expanded = true },
            tint = colors.ink2,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surface,
        ) {
            if (!terminal) {
                DropdownMenuItem(
                    text = { Text("完成", color = colors.ink) },
                    leadingIcon = { Icon(SugarIcons.Check, null, tint = colors.success) },
                    onClick = {
                        expanded = false
                        onComplete()
                    },
                )
            }
            DropdownMenuItem(
                text = {
                    Text(
                        when {
                            terminal -> "重新开启任务"
                            task.enabled -> "暂停提醒"
                            else -> "恢复提醒"
                        },
                        color = colors.ink,
                    )
                },
                leadingIcon = {
                    Icon(
                        if (task.enabled && !terminal) SugarIcons.Pause else SugarIcons.Play,
                        null,
                        tint = colors.ink2,
                    )
                },
                onClick = {
                    expanded = false
                    onToggle()
                },
            )
            DropdownMenuItem(
                text = { Text("删除任务", color = colors.alert) },
                leadingIcon = { Icon(SugarIcons.Delete, null, tint = colors.alert) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}


