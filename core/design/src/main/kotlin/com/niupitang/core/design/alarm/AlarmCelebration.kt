package com.niupitang.core.design.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarColors
import kotlin.math.cos
import kotlin.math.sin

/** 完成后停留时长（毫秒）：比绽放动画（760ms）略长，避免页面立刻关闭把动画截断。 */
const val ALARM_CELEBRATION_HOLD_MILLIS = 980L

/**
 * 完成后的绽放层：独立画在所有全屏样式之上（包括自定义图片/视频/网页背景）。
 * 之前它画在 AlarmVisualScene 里，自定义背景会完全盖住它；抽成覆盖层后每种样式都能看到。
 */
@Composable
fun AlarmCelebrationOverlay(
    celebrating: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    val progress = animateFloatAsState(
        targetValue = if (celebrating) 1f else 0f,
        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        label = "alarm_celebration",
    )
    Canvas(modifier.fillMaxSize()) {
        val p = progress.value
        if (p > 0.001f) drawCelebration(colors, p)
    }
}

private fun DrawScope.drawCelebration(
    colors: SugarColors,
    progress: Float,
) {
    val p = progress.coerceIn(0f, 1f)
    val twoPi = (Math.PI * 2.0).toFloat()
    val accent = colors.caramel
    val center = Offset(size.width * 0.5f, size.height * 0.24f)
    val maxRadius = size.minDimension * 0.55f
    repeat(2) { ring ->
        val radius = maxRadius * (0.25f + 0.75f * p) * (1f - ring * 0.28f)
        drawCircle(
            color = accent.copy(alpha = (1f - p) * (0.35f - ring * 0.12f)),
            radius = radius,
            center = center,
            style = Stroke(width = (1f + (1f - p) * 4f).dp.toPx()),
        )
    }
    val dropCount = 18
    repeat(dropCount) { i ->
        val angle = i.toFloat() / dropCount * twoPi
        val distance = maxRadius * (0.08f + 0.92f * p)
        val x = center.x + cos(angle) * distance
        val y = center.y + sin(angle) * distance + p * p * size.height * 0.12f
        drawCircle(
            color = if (i % 3 == 0) {
                colors.malt.copy(alpha = 1f - p)
            } else {
                accent.copy(alpha = 1f - p)
            },
            radius = size.minDimension * (0.006f + 0.004f * (1f - p)),
            center = Offset(x, y),
        )
    }
}
