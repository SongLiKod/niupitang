package com.niupitang.feature.today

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.LocalNavCollapsed
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarCountdown
import com.niupitang.core.design.component.SugarEmptyState
import com.niupitang.core.design.component.SugarIconButton
import com.niupitang.core.design.component.SugarLargeTitle
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarTaskCard
import com.niupitang.core.design.component.SugarThread
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TodayScreen(
    onCreateTask: () -> Unit,
    onVoiceCreate: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenLog: () -> Unit,
    onOpenPermissions: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val navCollapsed = LocalNavCollapsed.current
    val threshold = with(LocalDensity.current) { 64.dp.roundToPx() }
    LaunchedEffect(listState, navCollapsed) {
        if (navCollapsed == null) return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > threshold
        }.distinctUntilChanged().collect { navCollapsed.value = it }
    }
    SugarPageBackground(modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(SugarSpacing.cardGap),
        ) {
            item {
                SugarLargeTitle(
                    title = "今日",
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                    subtitle = "黏上了，就甩不掉",
                    actions = {
                        SugarIconButton(
                            icon = SugarIcons.Mic,
                            contentDescription = "语音加任务",
                            onClick = onVoiceCreate,
                            tint = colors().caramel,
                        )
                        Spacer(Modifier.width(2.dp))
                        Box(
                            Modifier
                                .background(colors().caramel.copy(alpha = 0.12f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                "完成 ${state.todayCompleted}",
                                color = colors().caramel,
                                fontSize = 11.sp,
                            )
                        }
                    },
                )
            }
            item {
                HeroCountdown(state)
            }
            if (state.pending.isNotEmpty()) {
                item {
                    Text(
                        "正在催办",
                        style = SugarText.topTitle.copy(fontSize = 17.sp),
                        color = colors().ink,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    )
                }
                items(state.pending.size) { index ->
                    PendingCard(
                        task = state.pending[index],
                        now = state.now,
                        onComplete = { viewModel.complete(state.pending[index]) },
                        onSnooze = { viewModel.snooze(state.pending[index]) },
                        onOpen = { onOpenTask(state.pending[index].id) },
                    )
                }
            }
            state.punctualityWarning?.let { warning ->
                item {
                    PunctualityWarningCard(
                        warning = warning,
                        onOpenLog = onOpenLog,
                        onOpenPermissions = onOpenPermissions,
                    )
                }
            }
            state.holidayStatus?.let { status ->
                item { HolidayStatusCard(status) }
            }
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "最近任务",
                        style = SugarText.topTitle.copy(fontSize = 17.sp),
                        color = colors().ink,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCreateTask) {
                        Text("新建", color = colors().caramel)
                    }
                }
            }
            if (state.empty) {
                item {
                    SugarEmptyState(
                        title = "今天干净，糖没黏上任何事。",
                        subtitle = "新建一件事，到点我会一直催到你亲手完成。",
                    )
                }
                item {
                    SugarPrimaryButton(
                        text = "黏上第一件事",
                        onClick = onCreateTask,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        icon = SugarIcons.Add,
                    )
                }
            } else {
                items(state.recent.size) { index ->
                    val task = state.recent[index]
                    SugarTaskCard(
                        task = task,
                        now = state.now,
                        onClick = { onOpenTask(task.id) },
                        modifier = Modifier.padding(horizontal = SugarSpacing.page),
                    )
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun colors() = LocalSugarColors.current

@Composable
private fun HeroCountdown(state: TodayUiState) {
    val colors = LocalSugarColors.current
    val next = state.nextTask
    val pending = state.pending.firstOrNull()
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (pending != null) "它还在等你" else "下一次，糖丝正在收紧",
                    color = colors.ink2,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        pending != null -> pending.title
                        next != null -> "${next.title} · ${next.ruleSummary()}"
                        else -> "没有排队的提醒"
                    },
                    color = colors.ink2,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MascotSugar(
                stretch = pending?.let { StrengthPolicy.base(it.strengthLevel).mascotStretch } ?: 1.1f,
                alertTint = pending != null,
                modifier = Modifier
                    .width(96.dp)
                    .height(66.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        SugarCountdown(
            target = pending?.nextFireAt ?: next?.nextFireAt,
            now = state.now,
            alertTint = pending != null,
        )
        Spacer(Modifier.height(6.dp))
        SugarThread(
            modifier = Modifier.fillMaxWidth().height(24.dp),
            animated = pending != null,
            progress = 1f,
        )
    }
}

@Composable
private fun PunctualityWarningCard(
    warning: PunctualityWarning,
    onOpenLog: () -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
    ) {
        Text(
            "最近提醒有点晚",
            style = SugarText.topTitle.copy(fontSize = 16.sp),
            color = colors.alert,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "近 7 天准点率 ${(warning.rate * 100).toInt()}%，" +
                "${warning.totalCount} 次里有 ${warning.lateCount} 次晚于计划 10 秒以上。",
            color = colors.ink,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Text(
            "常见原因是电池优化、精确闹钟权限或通知权限被系统收走。",
            color = colors.ink2,
            fontSize = 11.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SugarPrimaryButton(
                text = "去权限自检",
                onClick = onOpenPermissions,
                modifier = Modifier.weight(1f),
                icon = SugarIcons.Shield,
            )
            SugarOutlineButton(
                text = "看记录",
                onClick = onOpenLog,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HolidayStatusCard(status: HolidayStatus) {
    val colors = LocalSugarColors.current
    val lastYearText = status.lastCoveredYear?.let { "只到 $it 年" } ?: "还没加载成功"
    val reason = when {
        status.missingYears.isNotEmpty() && status.lastCoveredYear != null ->
            "内置调休数据$lastYearText，${status.missingYears.joinToString("、") { "${it} 年" }}还没收录"
        status.missingYears.isNotEmpty() -> "调休数据还没加载成功"
        status.ageDays != null -> "调休数据已经 ${status.ageDays} 天没更新"
        else -> "建议检查调休数据"
    }
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
    ) {
        Text(
            "调休日历该更新了",
            style = SugarText.topTitle.copy(fontSize = 16.sp),
            color = colors.caramel,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "$reason。跨年任务可能把工作日当节假日，或反过来；更新版本后会继续向前补齐。",
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun PendingCard(
    task: com.niupitang.domain.model.Task,
    now: java.time.Instant,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onOpen: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val presentation = StrengthPolicy.base(task.strengthLevel)
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(task.title, style = SugarText.topTitle, color = colors.ink, modifier = Modifier.weight(1f))
                    com.niupitang.core.design.component.StrengthBadge(task.strengthLevel, alertTint = true)
                }
                Text("该${task.title}了，别装没看见", color = colors.alert, fontSize = 12.sp)
                TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
                    Text("看详情", color = colors.ink2, fontSize = 12.sp)
                }
            }
            if (presentation.ackMode == AckMode.TAP) {
                SugarPrimaryButton(text = "完成", onClick = onComplete, icon = SugarIcons.Check)
            } else {
                HoldToComplete(
                    onComplete = onComplete,
                    label = if (presentation.ackMode == AckMode.HOLD_THEN_CONFIRM) "按住再确认" else "按住完成",
                    size = 104.dp,
                )
            }
        }
        TextButton(onClick = onSnooze) {
            Text("稍后 ${task.snoozeMinutes} 分钟", color = colors.caramel)
        }
    }
}
