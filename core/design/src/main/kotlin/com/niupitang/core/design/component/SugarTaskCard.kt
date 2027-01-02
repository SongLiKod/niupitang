package com.niupitang.core.design.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.MuteWindow
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun leaveDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

internal fun muteUntilText(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
    instant.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))

@Composable
fun SugarTaskCard(
    task: Task,
    now: Instant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    appLabel: String? = null,
    soundLabel: String? = null,
    locationLabel: String? = null,
    leaveRange: ClosedRange<LocalDate>? = null,
    muteWindow: MuteWindow? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = LocalSugarColors.current
    val edgeTint = when {
        task.state == TaskState.AWAITING_ACK -> colors.alert
        task.state == TaskState.DONE || task.state == TaskState.ARCHIVED -> colors.success
        !task.enabled -> colors.ink2
        else -> colors.caramel
    }
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clickable(onClick = onClick),
    ) {
        StateBar(
            state = task.state,
            enabled = task.enabled,
            modifier = Modifier.fillMaxHeight(),
        )
        Spacer(Modifier.width(10.dp))
        SugarCard(
            modifier = Modifier.weight(1f).taskCardSharedBounds(task.id),
            animatedEdge = true,
            edgeTint = edgeTint,
            edgeShimmerOffset = (task.id % 8).toFloat() / 8f,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            task.title,
                            style = SugarText.topTitle.copy(fontSize = 17.sp),
                            color = if (task.enabled) colors.ink else colors.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .taskTitleSharedElement(task.id),
                        )
                        Spacer(Modifier.width(8.dp))
                        if (task.important) {
                            ImportantBadge()
                            Spacer(Modifier.width(4.dp))
                        }
                        StrengthBadge(task.strengthLevel, alertTint = task.state == TaskState.AWAITING_ACK)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        task.ruleSummary(),
                        color = colors.ink2,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val note = task.note?.trim()?.takeIf { it.isNotEmpty() }
                    if (note != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "备注：$note",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val muted = muteWindow != null && task.enabled &&
                        task.state != TaskState.DONE && task.state != TaskState.ARCHIVED
                    if (muted && muteWindow != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "静音中 · 至 ${muteUntilText(muteWindow.endAt)} 前不出声",
                            color = colors.alert,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val today = now.atZone(ZoneId.systemDefault()).toLocalDate()
                    if (task.muted && task.enabled &&
                        task.state != TaskState.DONE && task.state != TaskState.ARCHIVED
                    ) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "本任务已静音 · 不出声，完成不播报",
                            color = colors.caramel,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val leave = (leaveRange ?: task.leaveRange())?.takeIf { !it.endInclusive.isBefore(today) }
                    if (leave != null) {
                        Spacer(Modifier.height(3.dp))
                        val prefix = if (!leave.start.isAfter(today)) "暂停中" else "已安排暂停"
                        val rangeText = if (leave.start == leave.endInclusive) {
                            leaveDate(leave.start)
                        } else {
                            "${leaveDate(leave.start)}–${leaveDate(leave.endInclusive)}"
                        }
                        Text(
                            "$prefix · $rangeText · 期间不响铃",
                            color = colors.caramel,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val next = task.nextFireAt
                    if (next != null && task.enabled) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = when (task.state) {
                                TaskState.AWAITING_ACK -> "正在催办，等一个完成"
                                TaskState.SNOOZED -> "已延后，${TimeText.countdown(next, now)} 后重来"
                                else -> "还有 ${TimeText.countdown(next, now)}"
                            },
                            color = if (task.state == TaskState.AWAITING_ACK) colors.alert else colors.caramel,
                            style = SugarText.mono.copy(fontSize = 12.sp),
                        )
                    } else if (task.state == TaskState.DONE || task.state == TaskState.ARCHIVED) {
                        Spacer(Modifier.height(3.dp))
                        Text("已完成，可重新开启", color = colors.success, fontSize = 12.sp)
                    } else if (!task.enabled) {
                        Spacer(Modifier.height(3.dp))
                        Text("已暂停，不会再响", color = colors.ink2, fontSize = 12.sp)
                    }
                    if (appLabel != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "打开：$appLabel",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (soundLabel != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "铃声：$soundLabel",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (locationLabel != null) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "模拟位置：$locationLabel",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                trailing?.invoke()
            }
        }
    }
}
