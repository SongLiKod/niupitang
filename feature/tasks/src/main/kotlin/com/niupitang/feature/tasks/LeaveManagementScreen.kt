package com.niupitang.feature.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarEmptyState
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.LeavePlan
import com.niupitang.domain.model.LeaveStatus
import java.time.LocalDate

@Composable
fun LeaveManagementScreen(
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onEdit: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LeaveManagementViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDelete by remember { mutableStateOf<LeavePlan?>(null) }
    var confirmAll by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LeaveManagementEffect.Message -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(effect.text, duration = SnackbarDuration.Short)
                }
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                SugarTopBar(
                    title = "暂停计划",
                    onBack = onBack,
                    actions = {
                        if (state.items.isNotEmpty()) {
                            TextButton(onClick = { confirmAll = true }) {
                                Text("全部取消", color = colors.alert)
                            }
                        }
                    },
                )
                LazyColumn(
                    contentPadding = PaddingValues(start = SugarSpacing.page, end = SugarSpacing.page, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            "暂停期间，关联的闹钟会跳过所选日期；暂停结束后自动按原规则恢复。一个暂停计划可以同时关联多个闹钟。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                    item {
                        SugarPrimaryButton(
                            text = "新建暂停计划",
                            onClick = onCreate,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (state.items.isEmpty()) {
                        item {
                            SugarEmptyState(
                                title = "还没有暂停计划",
                                subtitle = "新建一个暂停计划，选择日期和要跳过的闹钟，不用逐个任务设置。",
                            )
                        }
                    } else {
                        items(state.items.size, key = { state.items[it].plan.id }) { index ->
                            LeaveCard(
                                item = state.items[index],
                                onEdit = { onEdit(state.items[index].plan.id) },
                                onDelete = { pendingDelete = state.items[index].plan },
                            )
                        }
                    }
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }

    pendingDelete?.let { plan ->
        SugarConfirmDialog(
            title = "删除这个暂停计划？",
            message = "${formatLeaveRange(plan.startDate, plan.endDate)} 的暂停计划会删除，关联闹钟恢复按规则提醒。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(plan)
            },
            onDismiss = { pendingDelete = null },
        )
    }
    if (confirmAll) {
        SugarConfirmDialog(
            title = "取消全部暂停计划？",
            message = "所有暂停计划都会被删除，关联闹钟恢复按原规则提醒。此操作不能撤回。",
            confirmText = "全部取消",
            danger = true,
            onConfirm = {
                confirmAll = false
                viewModel.cancelAll()
            },
            onDismiss = { confirmAll = false },
        )
    }
}

@Composable
private fun LeaveCard(
    item: LeaveListItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val plan = item.plan
    val statusColor = when (item.status) {
        LeaveStatus.ACTIVE -> colors.caramel
        LeaveStatus.UPCOMING -> colors.ink2
        LeaveStatus.ENDED -> colors.ink2
    }
    SugarCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatLeaveRange(plan.startDate, plan.endDate),
                    style = SugarText.topTitle.copy(fontSize = 16.sp),
                    color = if (item.status == LeaveStatus.ENDED) colors.ink2 else colors.ink,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "共 ${plan.days} 天 · ${item.status.label}",
                    color = statusColor,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (item.taskTitles.isEmpty()) {
            Text("未关联任何闹钟", color = colors.alert, fontSize = 12.sp)
        } else {
            Text(
                "关联 ${plan.taskIds.size} 个闹钟：${item.taskTitles.joinToString("、")}",
                color = colors.ink2,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDelete) {
                Text("删除", color = colors.alert)
            }
            TextButton(onClick = onEdit) {
                Text("编辑", color = colors.caramel)
            }
        }
    }
}

fun formatLeaveRange(start: LocalDate, end: LocalDate): String =
    if (start == end) {
        "${start.year}年${start.monthValue}月${start.dayOfMonth}日"
    } else {
        "${start.year}年${start.monthValue}月${start.dayOfMonth}日 – ${end.monthValue}月${end.dayOfMonth}日"
    }
