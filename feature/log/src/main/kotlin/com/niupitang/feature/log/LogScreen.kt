package com.niupitang.feature.log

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.component.LocalNavCollapsed
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarLargeTitle
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.ReminderAction
import com.niupitang.domain.model.ReminderLog
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun LogScreen(
    modifier: Modifier = Modifier,
    viewModel: LogViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SugarLargeTitle(
                    title = "记录",
                    scrollOffset = listState.firstVisibleItemScrollOffset,
                    subtitle = "每一次催办都留痕",
                )
            }
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Metric("完成率", "${(state.completionRate * 100).toInt()}%", colors.success, Modifier.weight(1f))
                    Metric("准点率", "${(state.punctuality * 100).toInt()}%", colors.caramel, Modifier.weight(1f))
                    Metric("总触发", "${state.totalFires}", colors.ink2, Modifier.weight(1f))
                }
            }
            item { HeatmapCard(state.heat) }
            item { DistributionCard(state.ignoredDistribution, state.totalIgnores, state.totalGiveUps) }
            item {
                Text(
                    "最近提醒",
                    style = SugarText.topTitle.copy(fontSize = 17.sp),
                    color = colors.ink,
                    modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 2.dp),
                )
            }
            if (state.logs.isEmpty()) {
                item {
                    Text(
                        "今天干净，糖没黏上任何事。",
                        color = colors.ink2,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 16.dp),
                    )
                }
            } else {
                items(state.logs.size) { index ->
                    val log = state.logs[index]
                    LogHistoryRow(log, state.tasks[log.taskId]?.title ?: "已删除任务")
                }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val colors = LocalSugarColors.current
    SugarCard(modifier, contentPadding = PaddingValues(12.dp)) {
        Text(value, style = SugarText.mono.copy(fontSize = 22.sp), color = color)
        Text(label, color = colors.ink2, fontSize = 11.sp)
    }
}

@Composable
private fun HeatmapCard(heat: List<DayHeat>) {
    val colors = LocalSugarColors.current
    val formatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
    SugarCard(Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page)) {
        Text("日历热力 · 最近 5 周", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
        Spacer(Modifier.height(10.dp))
        val weeks = heat.chunked(7)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            weeks.forEach { week ->
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    week.forEach { day -> HeatCell(day) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "颜色越深，触发越多；竹青点表示当天至少完成过一次。",
            color = colors.ink2,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun HeatCell(day: DayHeat) {
    val colors = LocalSugarColors.current
    val intensity = (day.fires / 6f).coerceIn(0f, 1f)
    val base = if (day.completes > 0) colors.success else colors.caramel
    Box(
        Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(
                if (day.fires == 0) colors.surface2 else base.copy(alpha = 0.20f + intensity * 0.75f)
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            day.date.dayOfMonth.toString(),
            color = if (intensity > 0.55f) colors.surface else colors.ink2,
            fontSize = 10.sp,
        )
    }
}

@Composable
private fun DistributionCard(distribution: List<TaskIgnore>, ignores: Int, giveUps: Int) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page)) {
        Text("忽略与投降分布", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
        Text("忽略 $ignores 次 · 投降 $giveUps 次（投降不算完成）", color = colors.ink2, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        if (distribution.isEmpty()) {
            Text("还没有忽略记录，糖黏得挺牢。", color = colors.ink2, fontSize = 12.sp)
        } else {
            val max = distribution.maxOf { it.count }.coerceAtLeast(1)
            distribution.forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(item.title, color = colors.ink, fontSize = 12.sp, modifier = Modifier.width(96.dp), maxLines = 1)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(9.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.surface2),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(item.count.toFloat() / max)
                                .height(9.dp)
                                .background(colors.alert.copy(alpha = 0.75f), RoundedCornerShape(5.dp)),
                        )
                    }
                    Text(" ${item.count}", color = colors.ink2, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun LogHistoryRow(log: ReminderLog, title: String) {
    val colors = LocalSugarColors.current
    val action = when (log.action) {
        ReminderAction.COMPLETE -> "完成" to colors.success
        ReminderAction.SNOOZE -> "稍后" to colors.caramel
        ReminderAction.SKIP -> "跳过今天" to colors.ink2
        ReminderAction.GIVE_UP -> "投降" to colors.alert
        ReminderAction.IGNORED -> "被忽略" to colors.alert
        null -> "待响应" to colors.ink2
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(action.second, RoundedCornerShape(4.dp)))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontSize = 13.sp, maxLines = 1)
            Text(
                "${TimeText.logTime(log.firedAt)} · 第 ${log.attemptNo} 次 · ${log.strength.label}",
                color = colors.ink2,
                fontSize = 10.sp,
            )
        }
        Text(action.first, color = action.second, fontSize = 12.sp)
    }
}
