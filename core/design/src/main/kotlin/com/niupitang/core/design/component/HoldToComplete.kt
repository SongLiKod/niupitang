package com.niupitang.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.theme.LocalAuroraStyle
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import kotlinx.coroutines.launch

/**
 * 点一下完成：与 [HoldToComplete] 使用同一套圆形外观，只把交互换成单击，
 * 用于低强度提醒，保证所有全屏提醒页的完成按钮都是统一的圆形。
 */
@Composable
fun TapToComplete(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "点一下完成",
    size: Dp = 132.dp,
    enabled: Boolean = true,
) {
    val colors = LocalSugarColors.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var fired by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) progress.snapTo(0f)
    }

    Box(
        modifier
            .size(size)
            .background(
                colors.caramel.copy(alpha = if (enabled) 0.10f else 0.05f),
                CircleShape,
            )
            .semantics { contentDescription = "完成" }
            .pointerInput(enabled, size) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        fired = false
                        val job = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(600, easing = LinearEasing),
                            )
                            if (!fired && progress.value >= 1f) {
                                fired = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onComplete()
                            }
                        }
                        val released = tryAwaitRelease()
                        job.cancel()
                        if (!fired && released) {
                            fired = true
                            onComplete()
                        }
                        progress.snapTo(0f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 5.dp.toPx()
            val radius = (this.size.minDimension - stroke) / 2f
            drawCircle(
                color = colors.caramel.copy(alpha = if (enabled) 0.18f else 0.10f),
                radius = radius,
                style = Stroke(width = stroke),
            )
            if (progress.value > 0.001f) {
                drawArc(
                    color = colors.caramel,
                    startAngle = -90f,
                    sweepAngle = 360f * progress.value,
                    useCenter = false,
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "完成",
                color = if (enabled) colors.ink else colors.ink2,
                style = SugarText.countdownSmall.copy(fontSize = 34.sp, lineHeight = 38.sp),
            )
            Text(
                text = label,
                color = colors.ink2,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * 长按完成环：外圈 600ms 走完触发 onComplete，中途松手回弹到 0。
 * 单击无效，适合 L3/L4 防误触。
 */
@Composable
fun HoldToComplete(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "按住完成",
    size: Dp = 132.dp,
    holdMillis: Int = 600,
    enabled: Boolean = true,
) {
    if (LocalAuroraStyle.current) {
        val capsuleHeight = (size.value * 0.46f).coerceIn(48f, 60f)
        val capsuleWidth = (size.value * 1.30f).coerceIn(126f, 176f)
        AuroraChargeCapsule(
            onComplete = onComplete,
            modifier = modifier,
            label = label,
            holdMillis = holdMillis,
            width = capsuleWidth.dp,
            height = capsuleHeight.dp,
            enabled = enabled,
        )
        return
    }
    val colors = LocalSugarColors.current
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var fired by remember { mutableStateOf(false) }
    LaunchedEffect(enabled) {
        if (!enabled) progress.snapTo(0f)
    }

    Box(
        modifier
            .size(size)
            .background(
                colors.caramel.copy(alpha = if (enabled) 0.10f else 0.05f),
                CircleShape,
            )
            .semantics { contentDescription = "长按 $label" }
            .pointerInput(holdMillis, enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        fired = false
                        val job = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(holdMillis, easing = LinearEasing),
                            )
                            if (!fired && progress.value >= 1f) {
                                fired = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onComplete()
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                        progress.snapTo(0f)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val stroke = 5.dp.toPx()
            val radius = (this.size.minDimension - stroke) / 2f
            drawCircle(
                color = colors.caramel.copy(alpha = if (enabled) 0.18f else 0.10f),
                radius = radius,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = colors.caramel,
                startAngle = -90f,
                sweepAngle = 360f * progress.value,
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "完成",
                color = if (enabled) colors.ink else colors.ink2,
                style = SugarText.countdownSmall.copy(fontSize = 34.sp, lineHeight = 38.sp),
            )
            Text(
                text = label,
                color = colors.ink2,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}
