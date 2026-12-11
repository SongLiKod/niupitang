package com.niupitang.core.design.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors

/** 品牌吉祥物「小牛」：一块被拉长的糖。stretch 越大，催办强度越高。 */
@Composable
fun MascotSugar(
    stretch: Float = 1f,
    alertTint: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    val animated by animateFloatAsState(
        targetValue = stretch,
        animationSpec = spring(stiffness = 260f, dampingRatio = 0.6f),
        label = "mascot_stretch",
    )
    val body = if (alertTint) colors.alert else colors.caramel
    Canvas(modifier) {
        val unit = size.minDimension
        val width = (unit * 0.62f * animated).coerceAtMost(size.width)
        val height = unit * 0.42f
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        val corner = CornerRadius(height * 0.42f, height * 0.42f)
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(body.shift(), body, body.darken()),
                start = Offset(left, top),
                end = Offset(left + width, top + height),
            ),
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(left + height * 0.25f, top + height * 0.18f),
            size = Size(width - height * 0.5f, height * 0.16f),
            cornerRadius = CornerRadius(height * 0.08f, height * 0.08f),
        )
        drawLine(
            color = body.darken().copy(alpha = 0.45f),
            start = Offset(left + height * 0.4f, top + height * 0.55f),
            end = Offset(left + width - height * 0.4f, top + height * 0.55f),
            strokeWidth = 1.dp.toPx(),
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.20f),
            topLeft = Offset(left, top),
            size = Size(width, height),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx()),
        )
    }
}

private fun Color.shift(): Color = copy(alpha = alpha)
private fun Color.darken(): Color = copy(red = red * 0.82f, green = green * 0.82f, blue = blue * 0.82f)
