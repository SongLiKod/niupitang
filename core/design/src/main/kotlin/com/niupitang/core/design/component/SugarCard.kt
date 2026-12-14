package com.niupitang.core.design.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors
import kotlin.math.PI
import kotlin.math.sin

/** 撕角卡片：右上角斜切缺口 + 折痕，是全局卡片的统一特征。 */
@Composable
fun SugarCard(
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(16.dp),
    animatedEdge: Boolean = false,
    edgeTint: Color = Color.Unspecified,
    edgeShimmerOffset: Float = 0f,
    /** 今日页「下一次」卡片的环绕高亮。 */
    ambientEdge: Boolean = false,
    /** 省电/减少动态/页面不可见时传 false，动画会停在静态状态。 */
    ambientMotionEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSugarColors.current
    val tint = if (edgeTint == Color.Unspecified) colors.caramel else edgeTint
    val shape = RoundedCornerShape(18.dp)
    val tear = 18.dp
    val ambientTransition = if (ambientEdge && ambientMotionEnabled) {
        rememberInfiniteTransition(label = "sugar_card_ambient")
    } else {
        null
    }
    val ambientEdgePhase: State<Float>
    if (ambientTransition != null) {
        ambientEdgePhase = ambientTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "card_ambient_edge",
        )
    } else {
        ambientEdgePhase = remember { mutableStateOf(0f) }
    }
    val edgePulse: State<Float>
    val edgeShimmer: State<Float>
    if (animatedEdge) {
        val transition = rememberInfiniteTransition(label = "sugar_card_edge")
        edgePulse = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "card_edge_pulse",
        )
        edgeShimmer = transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "card_edge_shimmer",
        )
    } else {
        val idle = remember { mutableStateOf(0f) }
        edgePulse = idle
        edgeShimmer = idle
    }
    Box(
        modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = colors.shadow.copy(alpha = 0.08f),
                spotColor = colors.shadow.copy(alpha = 0.08f),
            )
            .clip(shape)
            .background(colors.surface)
            .drawWithContent {
                drawContent()
                if (animatedEdge) {
                    val pulse = edgePulse.value
                    val shimmer = (edgeShimmer.value + edgeShimmerOffset) % 1f
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        color = tint.copy(alpha = 0.12f + pulse * 0.16f),
                        topLeft = Offset(stroke / 2f, stroke / 2f),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(18.dp.toPx() - stroke / 2f),
                        style = Stroke(width = stroke),
                    )
                    val band = size.width * 0.42f
                    val startX = -band + (size.width + band * 2f) * shimmer
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                tint.copy(alpha = 0.09f),
                                Color.Transparent,
                            ),
                            start = Offset(startX, 0f),
                            end = Offset(startX + band, size.height),
                        ),
                    )
                    drawLine(
                        color = tint.copy(alpha = 0.24f + pulse * 0.18f),
                        start = Offset(size.width * 0.12f, stroke),
                        end = Offset(size.width * 0.52f, stroke),
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
                if (ambientEdge) {
                    drawAmbientBorder(
                        tint = tint,
                        baseColor = colors.line,
                        motionEnabled = ambientMotionEnabled,
                        edgePhase = ambientEdgePhase.value,
                    )
                }
                val s = tear.toPx()
                val path = Path().apply {
                    moveTo(size.width - s, 0f)
                    lineTo(size.width, s)
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(path, colors.bg)
                drawLine(
                    color = colors.line,
                    start = Offset(size.width - s, 0f),
                    end = Offset(size.width, s),
                    strokeWidth = 1.dp.toPx(),
                )
            }
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/**
 * 「下一次」卡片的边框高亮：细底线 + 类似设置页分割线的柔和渐变流光。
 * 流光沿完整卡片边框绕行，不再绘制粗光晕或底部直线。
 */
private fun DrawScope.drawAmbientBorder(
    tint: Color,
    baseColor: Color,
    motionEnabled: Boolean,
    edgePhase: Float,
) {
    val stroke = 1.dp.toPx()
    val inset = stroke / 2f
    val radius = (18.dp.toPx() - inset).coerceAtLeast(0f)
    val tear = 18.dp.toPx()
    val left = inset
    val top = inset
    val right = size.width - inset
    val bottom = size.height - inset

    val border = Path().apply {
        moveTo(left + radius, top)
        lineTo(right - tear, top)
        lineTo(right, top + tear)
        lineTo(right, bottom - radius)
        arcTo(
            Rect(right - radius * 2f, bottom - radius * 2f, right, bottom),
            0f,
            90f,
            false,
        )
        lineTo(left + radius, bottom)
        arcTo(
            Rect(left, bottom - radius * 2f, left + radius * 2f, bottom),
            90f,
            90f,
            false,
        )
        lineTo(left, top + radius)
        arcTo(
            Rect(left, top, left + radius * 2f, top + radius * 2f),
            180f,
            90f,
            false,
        )
        close()
    }

    // 基础边框始终保留，和设置页分割线的底线一致。
    drawPath(border, baseColor, style = Stroke(width = stroke))
    if (!motionEnabled) return

    val measure = PathMeasure()
    measure.setPath(border, false)
    val length = measure.length
    if (length <= 0f) return

    // 约 22% 边框长度的柔和渐变带，两端透明、中间约 0.5 透明度。
    val bandLength = length * 0.22f
    val start = length * edgePhase
    val samples = 48
    for (i in 0 until samples) {
        val t0 = i.toFloat() / samples
        val t1 = (i + 1f) / samples
        val d0 = (start + bandLength * t0) % length
        val d1 = (start + bandLength * t1) % length
        val p0 = measure.getPosition(d0)
        val p1 = measure.getPosition(d1)
        val centerT = (t0 + t1) / 2f
        val alpha = (sin(PI * centerT).toFloat() * 0.5f).coerceIn(0f, 1f)
        if (alpha <= 0.01f) continue
        drawLine(
            color = tint.copy(alpha = alpha),
            start = p0,
            end = p1,
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
}
