package com.niupitang.core.design.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors

/** 焦糖糖丝：一条 1.5dp 贝塞尔曲线，贯穿提醒弹出与完成动效。 */
@Composable
fun SugarThread(
    modifier: Modifier = Modifier,
    progress: Float = 1f,
    thickness: Dp = 1.5.dp,
    color: Color? = null,
    animated: Boolean = false,
    alpha: Float = 1f,
) {
    val colors = LocalSugarColors.current
    val wave = if (animated) {
        val transition = rememberInfiniteTransition(label = "sugar_thread")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(3200), RepeatMode.Reverse),
            label = "wave",
        )
        value
    } else {
        0.5f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(520),
        label = "thread_progress",
    )
    val p = if (animated) (0.15f + wave * 0.85f) * progress else animatedProgress
    val baseColor = color ?: colors.caramel
    val drawColor = baseColor.copy(
        alpha = (baseColor.alpha * alpha.coerceIn(0f, 1f)).coerceIn(0f, 1f),
    )
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(
                w * 0.22f, h * (0.15f + wave * 0.12f),
                w * 0.58f, h * (0.92f - wave * 0.12f),
                w, h * 0.38f,
            )
        }
        clipRect(right = w * p.coerceIn(0f, 1f)) {
            drawPath(path, color = drawColor, style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = thickness.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ))
        }
        if (p > 0.02f) {
            drawCircle(
                color = drawColor,
                radius = thickness.toPx() * 0.9f,
                center = Offset(w * p.coerceIn(0f, 1f), h * 0.38f),
            )
        }
    }
}
