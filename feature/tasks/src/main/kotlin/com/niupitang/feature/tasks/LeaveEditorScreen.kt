package com.niupitang.feature.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import java.time.LocalDate

@Composable
fun LeaveEditorScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LeaveEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                LeaveEditorEffect.Saved, LeaveEditorEffect.Deleted -> onDone()
                is LeaveEditorEffect.Message -> Unit
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar(
                title = if (state.isNew) "新建暂停计划" else "编辑暂停计划",
                onBack = onBack,
                actions = {
                    if (!state.loading) {
                        TextButton(onClick = viewModel::save, enabled = !state.saving) {
                            Text(if (state.saving) "保存中" else "保存", color = colors.caramel)
                        }
                    }
                },
            )
            if (state.loading) {
                Spacer(Modifier.height(24.dp))
                Text(
                    "正在加载…",
                    color = colors.ink2,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = SugarSpacing.page),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = SugarSpacing.page, end = SugarSpacing.page, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        SugarCard(Modifier.fillMaxWidth()) {
                            Text("暂停时间", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
                            Spacer(Modifier.height(6.dp))
                            Row(Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    Text("开始日期", color = colors.ink2, fontSize = 11.sp)
                                    TextButton(onClick = { pickingStart = true }) {
                                        Text(formatDate(state.startDate), color = colors.caramel)
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("结束日期（含当天）", color = colors.ink2, fontSize = 11.sp)
                                    TextButton(onClick = { pickingEnd = true }) {
                                        Text(formatDate(state.endDate), color = colors.caramel)
                                    }
                                }
                            }
                            val days = (state.endDate.toEpochDay() - state.startDate.toEpochDay() + 1).toInt().coerceAtLeast(1)
                            Text("连续天数", color = colors.ink2, fontSize = 11.sp)
                            Spacer(Modifier.height(4.dp))
                            SugarChipFlow(Modifier.fillMaxWidth()) {
                                listOf(1, 2, 3, 5, 7).forEach { count ->
                                    SugarChip(
                                        text = "${count}天",
                                        selected = days == count,
                                        onClick = { viewModel.setDuration(count) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            val summary = if (days == 1) {
                                "只有当天不响铃，次日恢复提醒。"
                            } else {
                                "共 $days 天不响铃，${formatDate(state.endDate.plusDays(1))} 自动恢复。"
                            }
                            Text(summary, color = colors.ink2, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                    item {
                        SugarCard(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "关联闹钟（已选 ${state.selectedTaskIds.size}）",
                                    style = SugarText.topTitle.copy(fontSize = 16.sp),
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::selectAll) {
                                    Text("全选", color = colors.caramel, fontSize = 12.sp)
                                }
                                TextButton(onClick = viewModel::clearAll) {
                                    Text("取消全部", color = colors.ink2, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            if (state.tasks.isEmpty()) {
                                Text("没有可关联的任务，请先到任务页创建任务。", color = colors.ink2, fontSize = 12.sp)
                            } else {
                                state.tasks.forEach { task ->
                                    val checked = task.id in state.selectedTaskIds
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { viewModel.toggleTask(task.id) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { viewModel.toggleTask(task.id) },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = colors.caramel,
                                                checkmarkColor = colors.surface,
                                                uncheckedColor = colors.ink2,
                                            ),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                task.title,
                                                color = if (task.enabled) colors.ink else colors.ink2,
                                                fontSize = 14.sp,
                                            )
                                            Text(
                                                task.ruleSummary() + if (!task.enabled) " · 已暂停" else "",
                                                color = colors.ink2,
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.error?.let { error ->
                        item {
                            SugarCard(Modifier.fillMaxWidth()) {
                                Text(error, color = colors.alert, fontSize = 13.sp)
                            }
                        }
                    }
                    if (!state.isNew) {
                        item {
                            SugarCard(Modifier.fillMaxWidth()) {
                                Text(
                                    "管理这个暂停计划",
                                    style = SugarText.topTitle.copy(fontSize = 16.sp),
                                    color = colors.ink,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "可以直接在上方修改日期或取消/更换关联闹钟后保存；也可以删除整个暂停计划。",
                                    color = colors.ink2,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                )
                                Spacer(Modifier.height(6.dp))
                                TextButton(
                                    onClick = { confirmDelete = true },
                                    modifier = Modifier.align(Alignment.Start),
                                ) {
                                    Text("删除这个暂停计划", color = colors.alert)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickingStart) {
        DatePickerDialog(
            initial = state.startDate,
            onDismiss = { pickingStart = false },
            onConfirm = { selected ->
                viewModel.setStartDate(selected)
                pickingStart = false
            },
        )
    }
    if (pickingEnd) {
        DatePickerDialog(
            initial = state.endDate,
            onDismiss = { pickingEnd = false },
            onConfirm = { selected ->
                viewModel.setEndDate(selected)
                pickingEnd = false
            },
        )
    }
    if (confirmDelete) {
        SugarConfirmDialog(
            title = "删除这个暂停计划？",
            message = "删除后关联闹钟会恢复按规则提醒，此操作不能撤回。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

private fun formatDate(date: LocalDate): String =
    "${date.year}年${date.monthValue}月${date.dayOfMonth}日"
