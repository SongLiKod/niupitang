package com.niupitang.core.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.AuroraColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * 今日页倒计时环：静态细光轨 + 一段随进度推进的冷色弧线，末端一颗小光球。
 * 颜色只在「冷色（紫→青）」和「催办（珊瑚→金）」两套之间切换，不做旋转流光。
 */
@Composable
fun AuroraSyncRing(
    progress: Float,
    modifier: Modifier = Modifier,
    alert: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokePx = 4.dp.toPx()
            val inset = 7.dp.toPx()
            val radius = size.minDimension / 2f - inset
            val startAngle = -122f
            val sweep = 360f * clamped
            val topLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // 内盘：比卡面略深的圆形底，让数字有落点。
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0xFF151722),
                    1f to Color(0xFF0D0E15),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
            // 底轨
            drawArc(
                color = Color.White.copy(alpha = 0.08f),
                startAngle = startAngle,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            if (clamped > 0.002f) {
                // 进度弧：静态 sweep 渐变，起点对齐左上。
                drawArc(
                    brush = Brush.sweepGradient(
                        *if (alert) {
                            arrayOf(
                                0.00f to AuroraColors.Coral,
                                0.55f to AuroraColors.Pink,
                                1.00f to AuroraColors.Gold,
                            )
                        } else {
                            arrayOf(
                                0.00f to AuroraColors.Violet,
                                0.60f to Color(0xFF8FA8FF),
                                1.00f to AuroraColors.Cyan,
                            )
                        },
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }

            // 光球：弧线末端，一点柔光 + 白色核心。
            val headAngle = startAngle + sweep
            val rad = Math.toRadians(headAngle.toDouble())
            val ballCenter = Offset(
                center.x + radius * cos(rad).toFloat(),
                center.y + radius * sin(rad).toFloat(),
            )
            val ballColor = if (alert) AuroraColors.Coral else AuroraColors.Cyan
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ballColor.copy(alpha = 0.45f), Color.Transparent),
                    center = ballCenter,
                    radius = 12.dp.toPx(),
                ),
                radius = 12.dp.toPx(),
                center = ballCenter,
            )
            drawCircle(Color.White, radius = 2.8.dp.toPx(), center = ballCenter)
        }
        content()
    }
}
