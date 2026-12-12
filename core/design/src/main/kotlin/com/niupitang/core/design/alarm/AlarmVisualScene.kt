package com.niupitang.core.design.alarm

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarColors
import com.niupitang.domain.model.AlarmVisualStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val TWO_PI: Float = (PI * 2.0).toFloat()

val AlarmVisualStyle.displayName: String
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD -> "糖丝拉扯"
        AlarmVisualStyle.CARAMEL_MELT -> "焦糖融化"
        AlarmVisualStyle.MASCOT_THEATER -> "牛皮糖小剧场"
        AlarmVisualStyle.THREAD_NET -> "轻量糖丝网"
    }

val AlarmVisualStyle.description: String
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD -> "糖团被糖丝黏住，越接近催办拉得越紧"
        AlarmVisualStyle.CARAMEL_MELT -> "焦糖慢慢融化，完成时像擦掉糖浆"
        AlarmVisualStyle.MASCOT_THEATER -> "糖团会眨眼、歪头，催得越久越不耐烦"
        AlarmVisualStyle.THREAD_NET -> "安静的糖丝网和粒子，轻量耐看"
    }

val AlarmVisualStyle.recommended: Boolean
    get() = this == AlarmVisualStyle.STICKY_THREAD

/**
 * 全屏提醒页的动画舞台。背景和主视觉都画在 Canvas 里，内容通过 [content] 覆盖在上层。
 * [preview] 为 true 时会把张力做成循环动画，方便设置页持续预览。
 */
@Composable
fun AlarmVisualScene(
    style: AlarmVisualStyle,
    attempt: Int,
    tension: Float,
    alertTint: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    celebrating: Boolean = false,
    preview: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val colors = LocalSugarColors.current
    val transition = rememberInfiniteTransition(label = "alarm_visual")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6800, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val blink by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "blink",
    )
    val celebration by animateFloatAsState(
        targetValue = if (celebrating) 1f else 0f,
        animationSpec = tween(760, easing = FastOutSlowInEasing),
        label = "celebration",
    )
    val loopTension = 0.25f + 0.75f * (0.5f + 0.5f * sin(phase * TWO_PI - PI.toFloat() / 2f))
    val effectiveTension = if (preview) loopTension else tension.coerceIn(0f, 1f)
    val intense = alertTint || effectiveTension > 0.72f

    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            drawAlarmBackdrop(colors, intense, effectiveTension, phase, compact)
            when (style) {
                AlarmVisualStyle.STICKY_THREAD ->
                    drawStickyThreadScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.CARAMEL_MELT ->
                    drawCaramelMeltScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.MASCOT_THEATER ->
                    drawMascotTheaterScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        blink = blink,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.THREAD_NET ->
                    drawThreadNetScene(colors, attempt, effectiveTension, phase, intense, compact)
            }
            if (celebration > 0.001f) drawCelebration(colors, celebration, compact)
        }
        content()
    }
}

/** 提醒页的张力条：越接近下一次催办，焦糖色越满、越偏警示色。 */
@Composable
fun AlarmTensionBar(
    tension: Float,
    alertTint: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    val accent = if (alertTint) colors.alert else colors.caramel
    Box(
        modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.surface2),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(tension.coerceIn(0.03f, 1f))
                .background(
                    Brush.horizontalGradient(listOf(colors.malt, accent, colors.caramelDeep)),
                    RoundedCornerShape(999.dp),
                ),
        )
    }
}

private fun DrawScope.drawAlarmBackdrop(
    colors: SugarColors,
    intense: Boolean,
    tension: Float,
    phase: Float,
    compact: Boolean,
) {
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                colors.bg,
                colors.surface2.copy(alpha = 0.78f),
                colors.bg,
            ),
            startY = 0f,
            endY = size.height,
        ),
    )
    val accent = if (intense) colors.alert else colors.caramel
    val glowRadius = size.minDimension * 0.85f
    val center = Offset(size.width * 0.5f, size.height * 0.30f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.14f + 0.12f * tension), Color.Transparent),
            center = center,
            radius = glowRadius,
        ),
        radius = glowRadius,
        center = center,
    )
    drawSugarGrains(colors, accent, phase, tension, compact)
}

private fun DrawScope.drawSugarGrains(
    colors: SugarColors,
    accent: Color,
    phase: Float,
    tension: Float,
    compact: Boolean,
) {
    val count = if (compact) 10 else 22
    val unit = size.minDimension * 0.0035f
    repeat(count) { i ->
        val seed = (i * 0.6180339f) % 1f
        val drift = sin(phase * TWO_PI + i * 1.7f) * size.width * 0.02f
        val x = size.width * seed + drift
        val progress = (phase + i * 0.11f) % 1f
        val y = size.height * (1f - progress)
        val radius = unit * (1.2f + (i % 3) * 0.6f)
        drawCircle(
            color = if (i % 4 == 0) {
                colors.malt.copy(alpha = 0.20f)
            } else {
                accent.copy(alpha = 0.10f + 0.10f * tension)
            },
            radius = radius,
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawStickyThreadScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.32f else 0.21f))
    val strandCount = if (compact) 6 else (6 + attempt.coerceIn(0, 4))
    val reachX = size.width * (if (compact) 0.72f else 0.92f)
    val reachY = size.height * (if (compact) 0.48f else 0.62f)
    repeat(strandCount) { i ->
        val angle = (i.toFloat() / strandCount) * TWO_PI + phase * 0.35f
        val anchor = Offset(
            center.x + cos(angle) * reachX,
            center.y + sin(angle) * reachY,
        )
        val dx = anchor.x - center.x
        val dy = anchor.y - center.y
        val wave = sin(phase * TWO_PI + i * 1.7f) *
            (10f + 22f * tension) * if (compact) 0.6f else 1f
        val path = Path().apply {
            moveTo(center.x, center.y)
            cubicTo(
                center.x + dx * 0.32f + wave,
                center.y + dy * 0.18f - wave * 0.4f,
                center.x + dx * 0.68f - wave,
                center.y + dy * 0.82f + wave * 0.4f,
                anchor.x,
                anchor.y,
            )
        }
        drawPath(
            path = path,
            color = accent.copy(alpha = 0.12f + 0.22f * tension),
            style = Stroke(
                width = (if (compact) 1.4f else 2.2f).dp.toPx() * (1f + 0.5f * tension),
                cap = StrokeCap.Round,
            ),
        )
    }
    val blobWidth = size.minDimension * (if (compact) 0.24f else 0.34f)
    val blobHeight = blobWidth * 0.62f
    val topLeft = Offset(center.x - blobWidth / 2f, center.y - blobHeight / 2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.22f + 0.12f * tension), Color.Transparent),
            center = center,
            radius = blobWidth * 0.9f,
        ),
        radius = blobWidth * 0.9f,
        center = center,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.malt, colors.caramel, colors.caramelDeep),
            start = topLeft,
            end = Offset(topLeft.x + blobWidth, topLeft.y + blobHeight),
        ),
        topLeft = topLeft,
        size = Size(blobWidth, blobHeight),
        cornerRadius = CornerRadius(blobHeight * 0.48f, blobHeight * 0.48f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.30f),
        topLeft = Offset(topLeft.x + blobWidth * 0.16f, topLeft.y + blobHeight * 0.18f),
        size = Size(blobWidth * 0.52f, blobHeight * 0.15f),
        cornerRadius = CornerRadius(blobHeight * 0.08f, blobHeight * 0.08f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.22f),
        topLeft = topLeft,
        size = Size(blobWidth, blobHeight),
        cornerRadius = CornerRadius(blobHeight * 0.48f, blobHeight * 0.48f),
        style = Stroke(width = 1.dp.toPx()),
    )
    if (tension > 0.02f) {
        drawCircle(
            color = accent.copy(alpha = 0.10f + 0.28f * tension),
            radius = blobWidth * (0.72f + 0.16f * tension),
            center = center,
            style = Stroke(width = (1.2f + 2f * tension).dp.toPx()),
        )
    }
    repeat(if (compact) 4 else 7) { i ->
        val angle = phase * TWO_PI + i * 1.3f
        val orbit = blobWidth * (0.72f + 0.22f * sin(phase * TWO_PI + i).toFloat())
        drawCircle(
            color = accent.copy(alpha = 0.30f),
            radius = size.minDimension * (0.004f + 0.002f * (i % 2)),
            center = Offset(
                center.x + cos(angle) * orbit,
                center.y + sin(angle) * orbit * 0.72f,
            ),
        )
    }
}

private fun DrawScope.drawCaramelMeltScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramelDeep
    val slabHeight = size.height * (if (compact) 0.22f else 0.17f)
    val wave = (4f + 10f * tension) * if (compact) 0.6f else 1f
    val slab = Path().apply {
        moveTo(0f, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, slabHeight)
        val steps = if (compact) 5 else 8
        for (step in steps downTo 0) {
            val x = size.width * step / steps
            val y = slabHeight + sin(x / size.width * TWO_PI * 2f + phase * TWO_PI) * wave
            lineTo(x, y)
        }
        close()
    }
    drawPath(
        path = slab,
        brush = Brush.verticalGradient(
            colors = listOf(colors.caramelDeep, colors.caramel, colors.malt.copy(alpha = 0.9f)),
            startY = 0f,
            endY = slabHeight + 60f,
        ),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.18f),
        topLeft = Offset(size.width * 0.08f, slabHeight * 0.22f),
        size = Size(size.width * 0.55f, slabHeight * 0.11f),
        cornerRadius = CornerRadius(slabHeight * 0.06f, slabHeight * 0.06f),
    )
    val dripCount = if (compact) 4 else 7
    repeat(dripCount) { i ->
        val x = size.width * (0.07f + 0.86f * (i + 0.5f) / dripCount)
        val wobble = 0.5f + 0.5f * sin(phase * TWO_PI + i * 1.4f).toFloat()
        val length = slabHeight * (0.30f + 0.45f * tension + 0.35f * wobble)
        val width = size.minDimension * (if (compact) 0.014f else 0.022f)
        drawLine(
            color = accent.copy(alpha = 0.72f),
            start = Offset(x, slabHeight * 0.75f),
            end = Offset(x, slabHeight + length),
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = colors.caramel.copy(alpha = 0.85f),
            radius = width * 0.82f,
            center = Offset(x, slabHeight + length),
        )
    }
    repeat(if (compact) 3 else 7) { i ->
        val seed = (i * 0.37f) % 1f
        val progress = (phase + i * 0.17f) % 1f
        val x = size.width * (0.1f + 0.8f * seed) + sin(phase * TWO_PI + i).toFloat() * 8f
        val y = slabHeight + (size.height - slabHeight) * progress
        drawCircle(
            color = colors.caramel.copy(alpha = 0.35f * (1f - progress)),
            radius = size.minDimension * 0.005f * (1.2f + (i % 3) * 0.4f),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawMascotTheaterScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    blink: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val unit = size.minDimension * (if (compact) 0.16f else 0.23f)
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.29f else 0.21f))
    val squash = 1f + 0.06f * (breathe * 2f - 1f) + 0.02f * tension
    val bodyW = unit * 1.55f / squash
    val bodyH = unit * squash
    val topLeft = Offset(center.x - bodyW / 2f, center.y - bodyH / 2f)

    drawOval(
        color = colors.shadow.copy(alpha = 0.12f),
        topLeft = Offset(center.x - bodyW * 0.46f, center.y + bodyH * 0.56f),
        size = Size(bodyW * 0.92f, bodyH * 0.18f),
    )
    val armSwing = sin(phase * TWO_PI + 1.2f) * unit * 0.24f
    val armY = center.y + bodyH * 0.05f
    drawLine(
        color = accent,
        start = Offset(center.x - bodyW * 0.46f, armY),
        end = Offset(center.x - bodyW * 0.92f, armY + armSwing),
        strokeWidth = unit * 0.14f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = accent,
        start = Offset(center.x + bodyW * 0.46f, armY),
        end = Offset(center.x + bodyW * 0.92f, armY - armSwing),
        strokeWidth = unit * 0.14f,
        cap = StrokeCap.Round,
    )
    drawOval(
        color = colors.caramelDeep.copy(alpha = 0.8f),
        topLeft = Offset(center.x - bodyW * 0.36f, center.y + bodyH * 0.45f),
        size = Size(unit * 0.42f, unit * 0.18f),
    )
    drawOval(
        color = colors.caramelDeep.copy(alpha = 0.8f),
        topLeft = Offset(center.x + bodyW * 0.36f - unit * 0.42f, center.y + bodyH * 0.45f),
        size = Size(unit * 0.42f, unit * 0.18f),
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.malt, colors.caramel, colors.caramelDeep),
            start = topLeft,
            end = Offset(topLeft.x + bodyW, topLeft.y + bodyH),
        ),
        topLeft = topLeft,
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(bodyH * 0.44f, bodyH * 0.44f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(topLeft.x + bodyW * 0.15f, topLeft.y + bodyH * 0.15f),
        size = Size(bodyW * 0.55f, bodyH * 0.13f),
        cornerRadius = CornerRadius(bodyH * 0.06f, bodyH * 0.06f),
    )

    val eyeY = center.y - bodyH * 0.04f
    val eyeDx = bodyW * 0.18f
    val blinkCycle = (blink + 0.04f) % 1f
    val eyeHeight = if (blinkCycle < 0.05f) unit * 0.015f else unit * 0.12f
    val eyeWidth = unit * 0.10f
    drawOval(
        color = Color.White.copy(alpha = 0.92f),
        topLeft = Offset(center.x - eyeDx - eyeWidth / 2f, eyeY - eyeHeight / 2f),
        size = Size(eyeWidth, eyeHeight),
    )
    drawOval(
        color = Color.White.copy(alpha = 0.92f),
        topLeft = Offset(center.x + eyeDx - eyeWidth / 2f, eyeY - eyeHeight / 2f),
        size = Size(eyeWidth, eyeHeight),
    )
    if (eyeHeight > unit * 0.04f) {
        drawCircle(
            color = colors.ink,
            radius = unit * 0.035f,
            center = Offset(center.x - eyeDx, eyeY + unit * 0.005f),
        )
        drawCircle(
            color = colors.ink,
            radius = unit * 0.035f,
            center = Offset(center.x + eyeDx, eyeY + unit * 0.005f),
        )
    }
    val browY = eyeY - unit * 0.13f
    val browTilt = if (attempt >= 3 || intense) unit * 0.05f else 0f
    drawLine(
        color = colors.ink.copy(alpha = 0.55f),
        start = Offset(center.x - eyeDx - unit * 0.08f, browY + browTilt),
        end = Offset(center.x - eyeDx + unit * 0.08f, browY - browTilt * 0.4f),
        strokeWidth = unit * 0.035f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = colors.ink.copy(alpha = 0.55f),
        start = Offset(center.x + eyeDx - unit * 0.08f, browY - browTilt * 0.4f),
        end = Offset(center.x + eyeDx + unit * 0.08f, browY + browTilt),
        strokeWidth = unit * 0.035f,
        cap = StrokeCap.Round,
    )
    val mouthY = center.y + bodyH * 0.20f
    if (attempt >= 3 || intense) {
        drawLine(
            color = colors.ink.copy(alpha = 0.7f),
            start = Offset(center.x - unit * 0.09f, mouthY),
            end = Offset(center.x + unit * 0.09f, mouthY),
            strokeWidth = unit * 0.035f,
            cap = StrokeCap.Round,
        )
    } else {
        drawArc(
            color = colors.ink.copy(alpha = 0.7f),
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(center.x - unit * 0.10f, mouthY - unit * 0.05f),
            size = Size(unit * 0.20f, unit * 0.12f),
            style = Stroke(width = unit * 0.035f, cap = StrokeCap.Round),
        )
    }
    repeat(if (compact) 3 else 6) { i ->
        val angle = phase * TWO_PI + i * 1.1f
        val orbit = unit * (1.1f + 0.25f * sin(phase * TWO_PI + i).toFloat())
        drawCircle(
            color = if (i % 2 == 0) colors.malt.copy(alpha = 0.55f) else accent.copy(alpha = 0.45f),
            radius = unit * (0.025f + 0.012f * (i % 3)),
            center = Offset(
                center.x + cos(angle) * orbit,
                center.y - bodyH * 0.15f + sin(angle) * orbit * 0.7f,
            ),
        )
    }
}

private fun DrawScope.drawThreadNetScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val horizontalCount = if (compact) 5 else 9
    val verticalCount = if (compact) 4 else 7
    val amplitude = (10f + 26f * tension) * if (compact) 0.6f else 1f
    repeat(horizontalCount) { i ->
        val y = size.height * (i + 0.5f) / horizontalCount
        val path = Path().apply {
            moveTo(0f, y)
            cubicTo(
                size.width * 0.32f,
                y + sin(phase * TWO_PI + i * 0.8f).toFloat() * amplitude,
                size.width * 0.68f,
                y - sin(phase * TWO_PI + i * 1.1f).toFloat() * amplitude,
                size.width,
                y,
            )
        }
        drawPath(
            path = path,
            color = accent.copy(alpha = 0.10f + 0.10f * tension),
            style = Stroke(
                width = (if (compact) 1f else 1.5f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }
    repeat(verticalCount) { i ->
        val x = size.width * (i + 0.5f) / verticalCount
        val path = Path().apply {
            moveTo(x, size.height * 0.08f)
            cubicTo(
                x + sin(phase * TWO_PI + i * 1.3f).toFloat() * amplitude,
                size.height * 0.38f,
                x - sin(phase * TWO_PI + i * 0.9f).toFloat() * amplitude,
                size.height * 0.62f,
                x,
                size.height * 0.92f,
            )
        }
        drawPath(
            path = path,
            color = accent.copy(alpha = 0.08f + 0.10f * tension),
            style = Stroke(
                width = (if (compact) 1f else 1.5f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }
    repeat(if (compact) 5 else 10) { i ->
        val x = size.width * ((i * 0.37f) % 1f)
        val y = size.height * ((i * 0.61f + 0.13f) % 1f)
        val pulse = 0.5f + 0.5f * sin(phase * TWO_PI + i).toFloat()
        drawCircle(
            color = accent.copy(alpha = 0.12f + 0.20f * pulse),
            radius = size.minDimension * (0.004f + 0.004f * pulse),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawCelebration(
    colors: SugarColors,
    progress: Float,
    compact: Boolean,
) {
    val p = progress.coerceIn(0f, 1f)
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
    val dropCount = if (compact) 10 else 18
    repeat(dropCount) { i ->
        val angle = i.toFloat() / dropCount * TWO_PI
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
