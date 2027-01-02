package com.niupitang.feature.today

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.AuroraGlassCard
import com.niupitang.core.design.component.AuroraSyncRing
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.ImportantBadge
import com.niupitang.core.design.component.TapToComplete
import com.niupitang.core.design.component.LocalNavCollapsed
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.StrengthBadge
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
import com.niupitang.core.design.theme.AuroraColors
import com.niupitang.core.design.theme.LocalAuroraStyle
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.core.common.TimeText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.importantDueLabel
import com.niupitang.domain.model.locationLabel
import com.niupitang.service.alarmcore.BuiltInReminderSounds
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
    onCreateTask: () -> Unit,
    onVoiceCreate: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenLog: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenMute: () -> Unit,
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val calendarSuggestion by viewModel.calendarSuggestion.collectAsStateWithLifecycle()
    val activeMeeting by viewModel.activeMeeting.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val navCollapsed = LocalNavCollapsed.current
    val context = LocalContext.current
    val aurora = LocalAuroraStyle.current
    val ambientMotionEnabled = rememberAmbientMotionEnabled()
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
                is TodayEffect.Message -> Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
            }
        }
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
                            icon = SugarIcons.Location,
                            contentDescription = "模拟定位",
                            onClick = onOpenLab,
                            tint = colors().caramel,
                        )
                        Spacer(Modifier.width(2.dp))
                        SugarIconButton(
                            icon = SugarIcons.Mute,
                            contentDescription = "临时静音",
                            onClick = onOpenMute,
                            tint = if (state.activeMute != null) colors().alert else colors().caramel,
                        )
                        Spacer(Modifier.width(2.dp))
                        SugarIconButton(
                            icon = SugarIcons.Mic,
                            contentDescription = "语音加任务",
                            onClick = onVoiceCreate,
                            tint = colors().caramel,
                        )
                        Spacer(Modifier.width(2.dp))
                        if (aurora) {
                            Row(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF171925))
                                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .background(AuroraColors.Mint, RoundedCornerShape(999.dp)),
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "完成 ${state.todayCompleted}",
                                    color = AuroraColors.Ink,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                )
                            }
                        } else {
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
                        }
                    },
                )
            }
            if (state.activeMute != null || activeMeeting != null) {
                item {
                    MuteStatusCard(
                        activeMute = state.activeMute,
                        activeMeeting = activeMeeting,
                        now = state.now,
                        onCancelMute = { state.activeMute?.let(viewModel::cancelMute) },
                        onOpenMute = onOpenMute,
                    )
                }
            }
            if (state.pending.isNotEmpty() || state.nextTask != null) {
                item {
                    if (aurora) {
                        AuroraHeroCard(state)
                    } else {
                        HeroCountdown(state, ambientMotionEnabled)
                    }
                }
            }
            calendarSuggestion?.let { suggestion ->
                item {
                    CalendarSuggestionCard(
                        suggestion = suggestion,
                        onCreate = viewModel::createCalendarReminder,
                        onDismiss = viewModel::dismissCalendarSuggestion,
                    )
                }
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
                    val task = state.pending[index]
                    val appLabel = remember(task.id, task.appPackage, task.appLabel) {
                        taskAppLabel(context, task)
                    }
                    val soundLabel = remember(task.id, task.soundUri, state.globalSoundUri) {
                        taskSoundLabel(context, task, state.globalSoundUri)
                    }
                    val locationLabel = remember(task.locationPresetId, state.locationPresets) {
                        task.locationPresetId?.let { state.locationPresets[it]?.locationLabel() }
                    }
                    if (aurora) {
                        AuroraPendingCard(
                            task = task,
                            now = state.now,
                            appLabel = appLabel,
                            soundLabel = soundLabel,
                            locationLabel = locationLabel,
                            leaveRange = state.leaveRanges[task.id],
                            muteWindow = state.activeMute,
                            onComplete = { viewModel.complete(task) },
                            onSnooze = { viewModel.snooze(task) },
                            onOpen = { onOpenTask(task.id) },
                        )
                    } else {
                        PendingCard(
                            task = task,
                            now = state.now,
                            appLabel = appLabel,
                            soundLabel = soundLabel,
                            locationLabel = locationLabel,
                            leaveRange = state.leaveRanges[task.id],
                            muteWindow = state.activeMute,
                            onComplete = { viewModel.complete(task) },
                            onSnooze = { viewModel.snooze(task) },
                            onOpen = { onOpenTask(task.id) },
                        )
                    }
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
                        style = if (aurora) {
                            SugarText.topTitle.copy(
                                fontSize = 18.sp,
                                fontFamily = FontFamily.SansSerif,
                                fontWeight = FontWeight.Bold,
                            )
                        } else {
                            SugarText.topTitle.copy(fontSize = 17.sp)
                        },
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
                    val appLabel = remember(task.id, task.appPackage, task.appLabel) {
                        taskAppLabel(context, task)
                    }
                    val soundLabel = remember(task.id, task.soundUri, state.globalSoundUri) {
                        taskSoundLabel(context, task, state.globalSoundUri)
                    }
                    val locationLabel = remember(task.locationPresetId, state.locationPresets) {
                        task.locationPresetId?.let { state.locationPresets[it]?.locationLabel() }
                    }
                    SugarTaskCard(
                        task = task,
                        now = state.now,
                        onClick = { onOpenTask(task.id) },
                        appLabel = appLabel,
                        soundLabel = soundLabel,
                        locationLabel = locationLabel,
                        leaveRange = state.leaveRanges[task.id],
                        muteWindow = state.activeMute,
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

/**
 * 省电模式、系统减少动态、页面不可见时停掉「下一次」卡片的氛围动画。
 * 动画本身仍保留静态边框/底线，模块内容不变。
 */
@Composable
private fun rememberAmbientMotionEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun currentEnabled(): Boolean {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return false
        }
        if (context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true) {
            return false
        }
        val resolver = context.contentResolver
        val scales = listOf(
            Settings.Global.ANIMATOR_DURATION_SCALE,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            Settings.Global.WINDOW_ANIMATION_SCALE,
        )
        if (scales.any { Settings.Global.getFloat(resolver, it, 1f) == 0f }) {
            return false
        }
        return true
    }

    var enabled by remember { mutableStateOf(currentEnabled()) }
    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ -> enabled = currentEnabled() }
        lifecycleOwner.lifecycle.addObserver(observer)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                enabled = currentEnabled()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return enabled
}

@Composable
private fun HeroCountdown(state: TodayUiState, ambientMotionEnabled: Boolean) {
    val colors = LocalSugarColors.current
    val next = state.nextTask
    val pending = state.pending.firstOrNull()
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
        contentPadding = PaddingValues(20.dp),
        ambientEdge = true,
        ambientMotionEnabled = ambientMotionEnabled,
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
        state.nextImportant?.let { important ->
            Text(
                "重要 · ${important.title} · ${important.importantDueLabel(state.now) ?: "待定"}",
                color = colors.caramel,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        SugarCountdown(
            target = pending?.nextFireAt ?: next?.nextFireAt,
            now = state.now,
            alertTint = pending != null,
        )
        Spacer(Modifier.height(6.dp))
        val threadCycle = if (ambientMotionEnabled) {
            val transition = rememberInfiniteTransition(label = "next_thread")
            val value by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 7000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "next_thread_cycle",
            )
            value
        } else {
            1f
        }
        val threadProgress = when {
            !ambientMotionEnabled -> 1f
            threadCycle < 0.45f -> (threadCycle / 0.45f).coerceIn(0f, 1f)
            else -> 1f
        }
        val threadAlpha = when {
            !ambientMotionEnabled -> 1f
            threadCycle < 0.60f -> 1f
            else -> (1f - (threadCycle - 0.60f) / 0.40f).coerceIn(0f, 1f)
        }
        SugarThread(
            modifier = Modifier.fillMaxWidth().height(24.dp),
            animated = pending != null && ambientMotionEnabled,
            progress = threadProgress,
            alpha = threadAlpha,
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
private fun CalendarSuggestionCard(
    suggestion: CalendarSuggestion,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val time = suggestion.event.begin
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("M月d日 HH:mm"))
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
    ) {
        Text("日历建议", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.caramel)
        Spacer(Modifier.height(4.dp))
        Text(suggestion.event.title, color = colors.ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            "$time 开始 · 会前 10 分钟提醒",
            color = colors.ink2,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SugarPrimaryButton(
                text = "创建会前提醒",
                onClick = onCreate,
                modifier = Modifier.weight(1f),
                icon = SugarIcons.Clock,
            )
            SugarOutlineButton(
                text = "忽略",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MuteStatusCard(
    activeMute: MuteWindow?,
    activeMeeting: CalendarEvent?,
    now: java.time.Instant,
    onCancelMute: () -> Unit,
    onOpenMute: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page)) {
        if (activeMute != null) {
            Text(
                "已静音 · ${formatMuteClock(activeMute.endAt)} 自动恢复",
                style = SugarText.topTitle.copy(fontSize = 16.sp),
                color = colors.alert,
            )
            activeMute.label?.let {
                Spacer(Modifier.height(3.dp))
                Text(it, color = colors.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                "还剩 ${formatMuteRemaining(now, activeMute.endAt)}，期间照常提醒但不出声",
                color = colors.ink2,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SugarOutlineButton(
                    text = "结束静音",
                    onClick = onCancelMute,
                    modifier = Modifier.weight(1f),
                )
                SugarOutlineButton(
                    text = "静音设置",
                    onClick = onOpenMute,
                    modifier = Modifier.weight(1f),
                )
            }
        } else if (activeMeeting != null) {
            Text(
                "会议中 · 自动静音",
                style = SugarText.topTitle.copy(fontSize = 16.sp),
                color = colors.caramel,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${activeMeeting.title} · ${formatMuteClock(activeMeeting.end)} 结束前不出声",
                color = colors.ink,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(8.dp))
            SugarOutlineButton(
                text = "静音到散会",
                onClick = onOpenMute,
                modifier = Modifier.fillMaxWidth(),
                icon = SugarIcons.Mute,
            )
        }
    }
}

@Composable
private fun PendingCard(
    task: com.niupitang.domain.model.Task,
    now: java.time.Instant,
    appLabel: String?,
    soundLabel: String?,
    locationLabel: String?,
    leaveRange: ClosedRange<LocalDate>?,
    muteWindow: com.niupitang.domain.model.MuteWindow?,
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
                    if (task.important) {
                        ImportantBadge()
                        Spacer(Modifier.width(4.dp))
                    }
                    com.niupitang.core.design.component.StrengthBadge(task.strengthLevel, alertTint = true)
                }
                Text("该${task.title}了，别装没看见", color = colors.alert, fontSize = 12.sp)
                if (task.muted) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "本任务已静音 · 不出声，完成不播报",
                        color = colors.caramel,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
                val leave = (leaveRange ?: task.leaveRange())?.takeIf { !it.endInclusive.isBefore(today) }
                if (leave != null) {
                    Spacer(Modifier.height(3.dp))
                    val prefix = if (!leave.start.isAfter(today)) "暂停中" else "已安排暂停"
                    val rangeText = if (leave.start == leave.endInclusive) {
                        "${leave.start.monthValue}月${leave.start.dayOfMonth}日"
                    } else {
                        "${leave.start.monthValue}月${leave.start.dayOfMonth}日–" +
                            "${leave.endInclusive.monthValue}月${leave.endInclusive.dayOfMonth}日"
                    }
                    Text(
                        "$prefix · $rangeText · 期间不响铃",
                        color = colors.caramel,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                if (muteWindow != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "静音中 · 至 ${formatMuteClock(muteWindow.endAt)} 前不出声",
                        color = colors.alert,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                task.note?.trim()?.takeIf { it.isNotEmpty() }?.let { note ->
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "备注：$note",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                appLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "打开：$it",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                soundLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "铃声：$it",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                locationLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "模拟位置：$it",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
                    Text("看详情", color = colors.ink2, fontSize = 12.sp)
                }
            }
            if (presentation.ackMode == AckMode.TAP) {
                TapToComplete(
                    onComplete = onComplete,
                    label = "点一下完成",
                    size = 104.dp,
                )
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

// ---------------------------------------------------------------------------
// 弥散光（Aurora）主题下的今日页
// 只保留两处有意义的动效：倒计时环（同步光环）与长按完成（蓄力发送）。
// ---------------------------------------------------------------------------

private fun clockLabel(instant: java.time.Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))

@Composable
private fun AuroraStatusPill(text: String, dotColor: Color, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF171925))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(dotColor, RoundedCornerShape(999.dp)))
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            color = AuroraColors.Ink,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 1.0.sp,
            maxLines = 1,
        )
    }
}

/**
 * 今日页主卡：烟黑玻璃卡 + 左侧倒计时环。
 * 环的进度跟随当前分钟，弧线从左上顺时针扫亮；催办中切换为暖色并走满。
 */
@Composable
private fun AuroraHeroCard(state: TodayUiState) {
    val pending = state.pending.firstOrNull()
    val next = state.nextTask
    val target = pending?.nextFireAt ?: next?.nextFireAt
    val alert = pending != null

    val minuteProgress = ((state.now.toEpochMilli() % 60_000L) / 60_000f).toFloat()
    val arc by animateFloatAsState(
        targetValue = if (alert) 1f else minuteProgress,
        animationSpec = tween(durationMillis = if (alert) 500 else 950, easing = LinearEasing),
        label = "aurora_hero_arc",
    )

    val parts = target?.let { TimeText.countdownParts(it, state.now) }
    val mainText = when {
        parts == null -> "--:--"
        parts.days > 0 -> "${parts.days}天"
        else -> "%02d:%02d".format(parts.hours, parts.minutes)
    }
    val subText = when {
        parts == null -> "待排期"
        parts.days > 0 -> "%02d:%02d:%02d 后".format(parts.hours, parts.minutes, parts.seconds)
        else -> "%02d 秒后".format(parts.seconds)
    }
    val title = pending?.title ?: next?.title ?: "没有排队的提醒"
    val subtitle = when {
        pending != null -> "它还在等你 · 需要亲手确认"
        next != null -> next.ruleSummary()
        else -> "新建一件事，到点我会一直催"
    }
    val mutedNow = state.activeMute != null

    AuroraGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
        shape = RoundedCornerShape(26.dp),
        borderColor = if (alert) AuroraColors.Coral.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.09f),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        alert -> "正在催办"
                        mutedNow -> "已静音 · 下一次提醒"
                        else -> "下一次提醒"
                    },
                    color = AuroraColors.InkDim,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f),
                )
                AuroraStatusPill(
                    text = when {
                        alert -> "需要确认"
                        mutedNow -> "静音中"
                        else -> "等待中"
                    },
                    dotColor = when {
                        alert -> AuroraColors.Coral
                        mutedNow -> AuroraColors.Gold
                        else -> AuroraColors.Cyan
                    },
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuroraSyncRing(
                    progress = arc,
                    alert = alert,
                    modifier = Modifier.size(138.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (alert) "ALERT" else "NEXT",
                            color = AuroraColors.InkDim,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 8.sp,
                            letterSpacing = 1.6.sp,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = mainText,
                            color = AuroraColors.Ink,
                            style = androidx.compose.ui.text.TextStyle(
                                fontSize = 28.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Light,
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                        Text(
                            text = subText,
                            color = if (alert) AuroraColors.Coral else AuroraColors.InkDim,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = AuroraColors.Ink,
                        fontSize = 19.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subtitle,
                        color = if (alert) AuroraColors.Coral else AuroraColors.InkDim,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(12.dp))
                    if (target != null) {
                        Text(
                            text = "提醒时间 ${clockLabel(target)}",
                            color = AuroraColors.InkDim,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                    }
                    Text(
                        text = "今日已完成 ${state.todayCompleted} 件",
                        color = AuroraColors.InkDim,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                    )
                    state.nextImportant?.let { important ->
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "重要 · ${important.title} · ${important.importantDueLabel(state.now) ?: "待定"}",
                            color = AuroraColors.Gold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 催办中的任务卡：烟黑玻璃 + 蓄力发送长按胶囊，保留静音/暂停/备注信息。 */
@Composable
private fun AuroraPendingCard(
    task: Task,
    now: java.time.Instant,
    appLabel: String?,
    soundLabel: String?,
    locationLabel: String?,
    leaveRange: ClosedRange<LocalDate>?,
    muteWindow: MuteWindow?,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onOpen: () -> Unit,
) {
    val presentation = StrengthPolicy.base(task.strengthLevel)
    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
    val leave = (leaveRange ?: task.leaveRange())?.takeIf { !it.endInclusive.isBefore(today) }

    AuroraGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page),
        shape = RoundedCornerShape(24.dp),
        borderColor = AuroraColors.Coral.copy(alpha = 0.26f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = task.title,
                        color = AuroraColors.Ink,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (task.important) {
                        ImportantBadge(tint = AuroraColors.Gold)
                        Spacer(Modifier.width(4.dp))
                    }
                    StrengthBadge(task.strengthLevel, alertTint = true)
                }
                Text("该${task.title}了，别装没看见", color = AuroraColors.Coral, fontSize = 11.sp)
                if (task.muted) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "本任务已静音 · 不出声，完成不播报",
                        color = AuroraColors.Violet,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                if (leave != null) {
                    Spacer(Modifier.height(3.dp))
                    val prefix = if (!leave.start.isAfter(today)) "暂停中" else "已安排暂停"
                    val rangeText = if (leave.start == leave.endInclusive) {
                        "${leave.start.monthValue}月${leave.start.dayOfMonth}日"
                    } else {
                        "${leave.start.monthValue}月${leave.start.dayOfMonth}日–" +
                            "${leave.endInclusive.monthValue}月${leave.endInclusive.dayOfMonth}日"
                    }
                    Text(
                        "$prefix · $rangeText · 期间不响铃",
                        color = AuroraColors.Violet,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                if (muteWindow != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "静音中 · 至 ${formatMuteClock(muteWindow.endAt)} 前不出声",
                        color = AuroraColors.Coral,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
                task.note?.trim()?.takeIf { it.isNotEmpty() }?.let { note ->
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "备注：$note",
                        color = AuroraColors.InkDim,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                appLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "打开：$it",
                        color = AuroraColors.InkDim,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                soundLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "铃声：$it",
                        color = AuroraColors.InkDim,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                locationLabel?.let {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "模拟位置：$it",
                        color = AuroraColors.InkDim,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "看详情",
                        color = AuroraColors.Ink,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable(onClick = onOpen)
                            .padding(vertical = 4.dp),
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "稍后 ${task.snoozeMinutes} 分钟",
                        color = AuroraColors.Violet,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable(onClick = onSnooze)
                            .padding(vertical = 4.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            if (presentation.ackMode == AckMode.TAP) {
                TapToComplete(
                    onComplete = onComplete,
                    label = "点一下完成",
                    size = 104.dp,
                )
            } else {
                HoldToComplete(
                    onComplete = onComplete,
                    label = if (presentation.ackMode == AckMode.HOLD_THEN_CONFIRM) "按住再确认" else "按住完成",
                    size = 104.dp,
                )
            }
        }
    }
}
