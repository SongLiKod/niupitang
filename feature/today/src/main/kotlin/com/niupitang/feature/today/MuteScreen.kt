package com.niupitang.feature.today

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.CalendarEvent
import com.niupitang.domain.model.MuteWindow
import java.time.Instant
import java.time.ZonedDateTime

@Composable
fun MuteScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MuteViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var customStart by remember {
        mutableStateOf(ZonedDateTime.now().withSecond(0).withNano(0))
    }
    var customEnd by remember {
        mutableStateOf(ZonedDateTime.now().withSecond(0).withNano(0).plusHours(1))
    }
    var cancelTarget by remember { mutableStateOf<MuteWindow?>(null) }
    var confirmCancelAll by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is MuteEffect.Message -> {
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
                    title = "临时静音",
                    onBack = onBack,
                    actions = {
                        if (state.active.isNotEmpty() || state.upcoming.isNotEmpty()) {
                            TextButton(onClick = { confirmCancelAll = true }) {
                                Text("全部结束", color = colors.alert)
                            }
                        }
                    },
                )
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = SugarSpacing.page,
                        end = SugarSpacing.page,
                        bottom = 48.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            "静音期间闹钟照常按原时间提醒，只是不出声、不振动、不弹全屏；" +
                                "通知仍会保留，静音结束后自动恢复声音。只影响牛皮糖自己的提醒，不改系统勿扰。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }

                    items(state.active, key = { "active-${it.id}" }) { window ->
                        ActiveMuteCard(
                            window = window,
                            now = state.now,
                            onCancel = { cancelTarget = window },
                        )
                    }

                    state.activeMeeting?.let { event ->
                        item(key = "active-meeting-${event.id}") {
                            ActiveMeetingCard(
                                event = event,
                                hasWindow = state.active.isNotEmpty(),
                                saving = state.saving,
                                onMute = { viewModel.muteMeeting(event, activeNow = true) },
                            )
                        }
                    }

                    item {
                        Text(
                            "立即静音",
                            style = SugarText.topTitle.copy(fontSize = 16.sp),
                            color = colors.ink,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30L to "30 分钟", 60L to "1 小时", 120L to "2 小时").forEach { (minutes, label) ->
                                SugarOutlineButton(
                                    text = label,
                                    onClick = { viewModel.muteFor(minutes) },
                                    enabled = !state.saving,
                                    modifier = Modifier.weight(1f),
                                    icon = SugarIcons.Mute,
                                )
                            }
                        }
                    }

                    state.upcomingMeeting?.let { event ->
                        item(key = "upcoming-meeting-title") {
                            Text(
                                "接下来的会议",
                                style = SugarText.topTitle.copy(fontSize = 16.sp),
                                color = colors.ink,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        item(key = "upcoming-meeting-${event.id}") {
                            UpcomingMeetingCard(
                                event = event,
                                saving = state.saving,
                                onMute = { viewModel.muteMeeting(event, activeNow = false) },
                            )
                        }
                    }

                    item {
                        Text(
                            "自定义时间段",
                            style = SugarText.topTitle.copy(fontSize = 16.sp),
                            color = colors.ink,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    item {
                        SugarCard(Modifier.fillMaxWidth()) {
                            DateTimeRow(
                                label = "开始",
                                value = formatMuteDateTime(customStart.toInstant()),
                                onClick = {
                                    pickDateTime(context, customStart) { picked ->
                                        customStart = picked
                                        if (!customEnd.isAfter(picked)) {
                                            customEnd = picked.plusHours(1)
                                        }
                                    }
                                },
                            )
                            Spacer(Modifier.height(8.dp))
                            DateTimeRow(
                                label = "结束",
                                value = formatMuteDateTime(customEnd.toInstant()),
                                onClick = {
                                    pickDateTime(context, customEnd) { picked -> customEnd = picked }
                                },
                            )
                            Spacer(Modifier.height(12.dp))
                            SugarPrimaryButton(
                                text = "按这个时间段静音",
                                onClick = {
                                    viewModel.saveCustom(customStart.toInstant(), customEnd.toInstant())
                                },
                                enabled = !state.saving,
                                modifier = Modifier.fillMaxWidth(),
                                icon = SugarIcons.Mute,
                            )
                        }
                    }

                    if (state.upcoming.isNotEmpty()) {
                        item {
                            Text(
                                "已设置的静音",
                                style = SugarText.topTitle.copy(fontSize = 16.sp),
                                color = colors.ink,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                        items(state.upcoming, key = { "upcoming-${it.id}" }) { window ->
                            UpcomingWindowCard(
                                window = window,
                                onCancel = { cancelTarget = window },
                            )
                        }
                    }

                    if (!state.calendarLinked) {
                        item {
                            Text(
                                "开启「设置 → 日历联动」后，会自动识别日历里的会议，并在这里提供" +
                                    "「静音到散会」和提前设置会议时段静音的入口。",
                                color = colors.ink2,
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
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

    cancelTarget?.let { window ->
        SugarConfirmDialog(
            title = "结束这次静音？",
            message = "${formatMuteRange(window.startAt, window.endAt)} 的静音会提前结束，提醒按原规则恢复。",
            confirmText = "结束静音",
            danger = true,
            onConfirm = {
                cancelTarget = null
                viewModel.cancel(window)
            },
            onDismiss = { cancelTarget = null },
        )
    }
    if (confirmCancelAll) {
        SugarConfirmDialog(
            title = "结束全部静音？",
            message = "正在生效和已设置的静音窗口都会被取消，提醒按原规则恢复。",
            confirmText = "全部结束",
            danger = true,
            onConfirm = {
                confirmCancelAll = false
                viewModel.cancelAll()
            },
            onDismiss = { confirmCancelAll = false },
        )
    }
}

@Composable
private fun ActiveMuteCard(
    window: MuteWindow,
    now: Instant,
    onCancel: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth()) {
        Text(
            "已静音 · ${formatMuteClock(window.endAt)} 恢复",
            style = SugarText.topTitle.copy(fontSize = 17.sp),
            color = colors.caramel,
        )
        window.label?.let { label ->
            Spacer(Modifier.height(4.dp))
            Text(
                label,
                color = colors.ink,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "还剩 ${formatMuteRemaining(now, window.endAt)} · 期间照常提醒但不出声",
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(10.dp))
        SugarOutlineButton(
            text = "提前结束静音",
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth(),
            icon = SugarIcons.Close,
        )
    }
}

@Composable
private fun ActiveMeetingCard(
    event: CalendarEvent,
    hasWindow: Boolean,
    saving: Boolean,
    onMute: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth()) {
        Text(
            "会议进行中 · 自动静音",
            style = SugarText.topTitle.copy(fontSize = 16.sp),
            color = colors.alert,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            event.title,
            color = colors.ink,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${formatMuteClock(event.begin)} – ${formatMuteClock(event.end)} · 提醒会保留，但不出声、不弹全屏",
            color = colors.ink2,
            fontSize = 12.sp,
        )
        if (!hasWindow) {
            Spacer(Modifier.height(10.dp))
            SugarPrimaryButton(
                text = "静音到散会",
                onClick = onMute,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
                icon = SugarIcons.Mute,
            )
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                "当前已有静音窗口生效；再点下方按钮可把静音延长到散会。",
                color = colors.ink2,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(10.dp))
            SugarOutlineButton(
                text = "延长到散会",
                onClick = onMute,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
                icon = SugarIcons.Mute,
            )
        }
    }
}

@Composable
private fun UpcomingMeetingCard(
    event: CalendarEvent,
    saving: Boolean,
    onMute: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth()) {
        Text(
            event.title,
            style = SugarText.topTitle.copy(fontSize = 15.sp),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            formatMuteRange(event.begin, event.end),
            color = colors.ink2,
            fontSize = 12.sp,
        )
        Spacer(Modifier.height(10.dp))
        SugarPrimaryButton(
            text = "提前设置静音",
            onClick = onMute,
            enabled = !saving,
            modifier = Modifier.fillMaxWidth(),
            icon = SugarIcons.Mute,
        )
    }
}

@Composable
private fun UpcomingWindowCard(
    window: MuteWindow,
    onCancel: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    formatMuteRange(window.startAt, window.endAt),
                    style = SugarText.topTitle.copy(fontSize = 15.sp),
                    color = colors.ink,
                )
                window.label?.let {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        it,
                        color = colors.ink2,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    "${formatMuteClock(window.startAt)} 开始，${formatMuteClock(window.endAt)} 自动恢复",
                    color = colors.ink2,
                    fontSize = 11.sp,
                )
            }
            TextButton(onClick = onCancel) {
                Text("取消", color = colors.alert)
            }
        }
    }
}

@Composable
private fun DateTimeRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = colors.ink2,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            color = colors.caramel,
            fontSize = 14.sp,
        )
    }
}

private fun pickDateTime(
    context: Context,
    initial: ZonedDateTime,
    onPicked: (ZonedDateTime) -> Unit,
) {
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    onPicked(
                        ZonedDateTime.of(
                            year,
                            month + 1,
                            dayOfMonth,
                            hour,
                            minute,
                            0,
                            0,
                            initial.zone,
                        )
                    )
                },
                initial.hour,
                initial.minute,
                true,
            ).show()
        },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}
