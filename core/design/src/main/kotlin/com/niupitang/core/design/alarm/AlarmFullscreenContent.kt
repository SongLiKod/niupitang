package com.niupitang.core.design.alarm

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.TapToComplete
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyle

/**
 * 全屏提醒的唯一界面实现：设置页预览、全屏 AlarmActivity、悬浮窗兜底都使用这一个组件，
 * 保证背景样式、自定义图片/视频/网页背景、文字排版、圆形完成按钮和按住动画完全一致。
 *
 * [reminderStyle] 不为空时优先按样式中心的配置渲染；内置样式及用户自定义背景都由它承载。
 * 任务文字、状态、操作按钮和完成按钮始终固定在这一前景层，不随自定义背景改变。
 */
@Composable
fun AlarmFullscreenContent(
    style: AlarmVisualStyle,
    attempt: Int,
    tension: Float,
    alertTint: Boolean,
    celebrating: Boolean,
    ackMode: AckMode,
    title: String,
    note: String?,
    nextNagText: String,
    snoozeMinutes: Int,
    appLabel: String?,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
    onGiveUp: () -> Unit,
    onLaunchApp: () -> Unit,
    modifier: Modifier = Modifier,
    reminderStyle: ReminderStyle? = null,
) {
    val colors = LocalSugarColors.current
    val builtInStyle = reminderStyle?.builtInStyle ?: style
    val customMedia = reminderStyle != null &&
        reminderStyle.backgroundType != ReminderBackgroundType.BUILT_IN &&
        reminderStyle.builtInStyle == null

    Box(modifier.fillMaxSize()) {
        if (customMedia) {
            ReminderBackgroundHost(
                style = reminderStyle,
                fallback = {
                    AlarmVisualScene(
                        style = builtInStyle,
                        attempt = attempt,
                        tension = tension,
                        alertTint = alertTint,
                        modifier = Modifier.fillMaxSize(),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
            val scrimAlpha = reminderStyle.overlayAlpha.coerceIn(0f, 0.85f)
            if (scrimAlpha > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(colors.bg.copy(alpha = scrimAlpha)),
                )
            }
        } else {
            AlarmVisualScene(
                style = builtInStyle,
                attempt = attempt,
                tension = tension,
                alertTint = alertTint,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // 绽放层固定盖在背景/自定义媒体之上，保证任何全屏样式完成时都能看到。
        AlarmCelebrationOverlay(
            celebrating = celebrating,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "我还在，第 $attempt 次了",
                color = colors.ink2,
                fontSize = 13.sp,
            )
            Spacer(Modifier.weight(0.42f))
            Text(
                text = title,
                color = colors.ink,
                style = SugarText.largeTitle.copy(fontSize = 38.sp, lineHeight = 46.sp),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = note?.trim()?.takeIf { it.isNotEmpty() } ?: "不点完成，它不走",
                color = colors.ink2,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "糖丝张力",
                    color = colors.ink2,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${(tension.coerceIn(0f, 1f) * 100).toInt()}%",
                    color = if (alertTint) colors.alert else colors.caramel,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(5.dp))
            AlarmTensionBar(
                tension = tension,
                alertTint = alertTint,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = nextNagText,
                color = colors.ink2,
                style = SugarText.mono.copy(fontSize = 13.sp),
            )
            Spacer(Modifier.weight(0.58f))
            if (!appLabel.isNullOrBlank()) {
                SugarOutlineButton(
                    text = "打开$appLabel，尝试进入相关页面",
                    onClick = onLaunchApp,
                    modifier = Modifier.fillMaxWidth(),
                    icon = SugarIcons.Apps,
                )
                Spacer(Modifier.height(18.dp))
            }
            val completingLabel = if (celebrating) "糖化了…" else when (ackMode) {
                AckMode.TAP -> "点一下完成"
                AckMode.HOLD_600 -> "按住糖块完成"
                AckMode.HOLD_THEN_CONFIRM -> "按住，再确认一次"
            }
            when (ackMode) {
                AckMode.TAP -> TapToComplete(
                    onComplete = onComplete,
                    label = completingLabel,
                    size = 132.dp,
                    enabled = !celebrating,
                )
                AckMode.HOLD_600 -> HoldToComplete(
                    onComplete = onComplete,
                    label = completingLabel,
                    size = 132.dp,
                    enabled = !celebrating,
                )
                AckMode.HOLD_THEN_CONFIRM -> HoldToComplete(
                    onComplete = onComplete,
                    label = completingLabel,
                    size = 132.dp,
                    enabled = !celebrating,
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = onSnooze) {
                    Text("稍后 $snoozeMinutes 分钟", color = colors.caramel)
                }
                TextButton(onClick = onSkip) {
                    Text("跳过今天", color = colors.ink2)
                }
                TextButton(onClick = onGiveUp) {
                    Text("今天别再响", color = colors.ink2)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
