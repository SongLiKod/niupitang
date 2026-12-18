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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.pow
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
        AlarmVisualStyle.CARAMEL_RIPPLE -> "焦糖涟漪"
        AlarmVisualStyle.CANDY_PAPER_RAIN -> "糖纸飘落"
        AlarmVisualStyle.FROST_WINDOW -> "糖霜结窗"
        AlarmVisualStyle.CARAMEL_SWIRL -> "焦糖漩涡"
        AlarmVisualStyle.STAR_SUGAR_JAR -> "星空糖罐"
        AlarmVisualStyle.FROST_CLOCK -> "糖霜时钟"
        AlarmVisualStyle.GUMMY_TRAMPOLINE -> "软糖蹦床"
        AlarmVisualStyle.RETRO_FLIP_CLOCK -> "复古翻页钟"
    }

val AlarmVisualStyle.description: String
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD -> "糖团被糖丝黏住，越接近催办拉得越紧"
        AlarmVisualStyle.CARAMEL_MELT -> "焦糖慢慢融化，完成时像擦掉糖浆"
        AlarmVisualStyle.MASCOT_THEATER -> "糖团会眨眼、歪头，催得越久越不耐烦"
        AlarmVisualStyle.THREAD_NET -> "安静的糖丝网和粒子，轻量耐看"
        AlarmVisualStyle.CARAMEL_RIPPLE -> "从中心扩散的焦糖波纹，越催越密"
        AlarmVisualStyle.CANDY_PAPER_RAIN -> "半透明糖纸缓缓飘落，完成时聚拢散开"
        AlarmVisualStyle.FROST_WINDOW -> "屏幕边缘长出霜花，催办越久霜越深"
        AlarmVisualStyle.CARAMEL_SWIRL -> "缓慢旋转的焦糖拉花漩涡，优雅不眩晕"
        AlarmVisualStyle.STAR_SUGAR_JAR -> "深色星空里的发光糖粒，夜间更耐看"
        AlarmVisualStyle.FROST_CLOCK -> "极简糖霜表盘与外圈倒计时，信息清楚"
        AlarmVisualStyle.GUMMY_TRAMPOLINE -> "小糖团在软糖蹦床上弹跳，越催越急"
        AlarmVisualStyle.RETRO_FLIP_CLOCK -> "复古翻页数字钟，带轻微扫描线质感"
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

                AlarmVisualStyle.CARAMEL_RIPPLE ->
                    drawCaramelRippleScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.CANDY_PAPER_RAIN ->
                    drawCandyPaperScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.FROST_WINDOW ->
                    drawFrostWindowScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.CARAMEL_SWIRL ->
                    drawCaramelSwirlScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.STAR_SUGAR_JAR ->
                    drawStarSugarJarScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.FROST_CLOCK ->
                    drawFrostClockScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.GUMMY_TRAMPOLINE ->
                    drawGummyTrampolineScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        blink = blink,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.RETRO_FLIP_CLOCK ->
                    drawRetroFlipClockScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )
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

private fun DrawScope.drawCaramelRippleScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.44f else 0.21f))
    val baseRadius = size.minDimension * (if (compact) 0.055f else 0.06f)
    val maxRadius = size.minDimension * (if (compact) 0.48f else 0.45f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.15f + 0.10f * tension), Color.Transparent),
            center = center,
            radius = maxRadius * 0.95f,
        ),
        radius = maxRadius * 0.95f,
        center = center,
    )
    val ringCount = if (compact) 4 else 5 + attempt.coerceIn(0, 3)
    repeat(ringCount) { i ->
        val progress = (phase + i.toFloat() / ringCount) % 1f
        val radius = baseRadius + (maxRadius - baseRadius) * progress
        val alpha = (1f - progress) * (0.11f + 0.30f * tension)
        drawCircle(
            color = accent.copy(alpha = alpha),
            radius = radius,
            center = center,
            style = Stroke(
                width = (1.2f + 2.2f * (1f - progress)).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }
    val breathe = 0.9f + 0.1f * sin(phase * TWO_PI).toFloat()
    val coreRadius = baseRadius * (1.05f + 0.15f * tension) * breathe
    drawCircle(
        color = colors.malt.copy(alpha = 0.24f + 0.10f * tension),
        radius = coreRadius,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.42f),
        radius = coreRadius * 0.42f,
        center = center,
    )
}

private fun DrawScope.drawCandyPaperScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val palette = listOf(colors.caramel, colors.malt, colors.caramelDeep, accent)
    val base = size.minDimension
    val count = if (compact) 8 else 16 + attempt.coerceIn(0, 4) * 2
    repeat(count) { i ->
        val seed = (i * 0.6180339f + 0.17f) % 1f
        val speed = 0.55f + (i % 3) * 0.18f
        val progress = (phase * speed + i * 0.137f) % 1f
        val x = size.width * (0.04f + 0.92f * seed) +
            sin(phase * TWO_PI + i * 0.9f).toFloat() * size.width * 0.035f
        val y = -base * 0.12f + (size.height + base * 0.24f) * progress
        val pieceW = base * (if (compact) 0.035f else 0.026f) * (0.8f + 0.25f * (i % 3))
        val pieceH = pieceW * 0.62f
        val alpha = (0.16f + 0.22f * tension) * (0.7f + 0.3f * (1f - progress))
        val color = palette[i % palette.size].copy(alpha = alpha)
        val rotation = phase * 320f * (if (i % 2 == 0) 1f else -1f) + i * 47f
        rotate(degrees = rotation, pivot = Offset(x, y)) {
            drawCircle(
                color = color.copy(alpha = color.alpha * 0.78f),
                radius = pieceW * 0.17f,
                center = Offset(x - pieceW * 0.6f, y),
            )
            drawCircle(
                color = color.copy(alpha = color.alpha * 0.78f),
                radius = pieceW * 0.17f,
                center = Offset(x + pieceW * 0.6f, y),
            )
            drawRoundRect(
                color = color,
                topLeft = Offset(x - pieceW / 2f, y - pieceH / 2f),
                size = Size(pieceW, pieceH),
                cornerRadius = CornerRadius(pieceH * 0.30f, pieceH * 0.30f),
            )
            drawLine(
                color = Color.White.copy(alpha = color.alpha * 0.9f),
                start = Offset(x - pieceW * 0.22f, y - pieceH * 0.10f),
                end = Offset(x + pieceW * 0.22f, y + pieceH * 0.10f),
                strokeWidth = (if (compact) 0.8f else 1.1f).dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawFrostWindowScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val frost = colors.malt
    val edgeAlpha = 0.08f + 0.10f * tension
    drawRect(
        brush = Brush.verticalGradient(
            listOf(accent.copy(alpha = edgeAlpha), Color.Transparent),
            startY = 0f,
            endY = size.height * 0.26f,
        ),
    )
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, accent.copy(alpha = edgeAlpha * 0.85f)),
            startY = size.height * 0.74f,
            endY = size.height,
        ),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(accent.copy(alpha = edgeAlpha * 0.8f), Color.Transparent),
            startX = 0f,
            endX = size.width * 0.22f,
        ),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, accent.copy(alpha = edgeAlpha * 0.8f)),
            startX = size.width * 0.78f,
            endX = size.width,
        ),
    )
    val shimmer = 0.85f + 0.15f * breathe
    val frostColor = frost.copy(alpha = (0.30f + 0.20f * tension) * shimmer)
    val branchColor = accent.copy(alpha = (0.16f + 0.20f * tension) * shimmer)
    val maxLength = size.minDimension *
        (if (compact) 0.20f else 0.13f) *
        (0.85f + 0.65f * tension + 0.05f * attempt.coerceIn(0, 4))
    val depth = if (compact) 2 else 3
    val strokeWidth = (if (compact) 1.1f else 1.4f).dp.toPx()
    val halfPi = (PI / 2.0).toFloat()
    drawFrostBranch(
        origin = Offset(0f, 0f),
        angle = halfPi / 2f,
        length = maxLength,
        depth = depth,
        color = branchColor,
        strokeWidth = strokeWidth,
    )
    drawFrostBranch(
        origin = Offset(size.width, 0f),
        angle = halfPi * 1.5f,
        length = maxLength,
        depth = depth,
        color = branchColor,
        strokeWidth = strokeWidth,
    )
    drawFrostBranch(
        origin = Offset(0f, size.height),
        angle = -halfPi / 2f,
        length = maxLength,
        depth = depth,
        color = branchColor,
        strokeWidth = strokeWidth,
    )
    drawFrostBranch(
        origin = Offset(size.width, size.height),
        angle = -(halfPi * 1.5f),
        length = maxLength,
        depth = depth,
        color = branchColor,
        strokeWidth = strokeWidth,
    )
    val sparkleCount = if (compact) 6 else 12
    repeat(sparkleCount) { i ->
        val edge = i % 4
        val along = ((i * 0.37f) + 0.15f) % 1f
        val point = when (edge) {
            0 -> Offset(size.width * along, size.height * 0.06f)
            1 -> Offset(size.width * 0.94f, size.height * along)
            2 -> Offset(size.width * along, size.height * 0.94f)
            else -> Offset(size.width * 0.06f, size.height * along)
        }
        drawFrostSparkle(
            center = point,
            radius = size.minDimension * (if (compact) 0.016f else 0.011f) * (0.8f + 0.3f * (i % 3)),
            color = frostColor.copy(alpha = frostColor.alpha * 0.85f),
            strokeWidth = (if (compact) 0.9f else 1.1f).dp.toPx(),
        )
    }
    // 轻微旋动的霜粒，让画面保持呼吸感。
    repeat(if (compact) 4 else 8) { i ->
        val angle = phase * TWO_PI + i * 1.37f
        val orbit = size.minDimension * (0.26f + 0.06f * (i % 3))
        drawCircle(
            color = frostColor.copy(alpha = frostColor.alpha * 0.7f),
            radius = size.minDimension * 0.004f,
            center = Offset(
                size.width * 0.5f + cos(angle) * orbit * 1.4f,
                size.height * 0.30f + sin(angle) * orbit * 0.7f,
            ),
        )
    }
}

private fun DrawScope.drawFrostBranch(
    origin: Offset,
    angle: Float,
    length: Float,
    depth: Int,
    color: Color,
    strokeWidth: Float,
) {
    if (length < 1f) return
    val end = Offset(origin.x + cos(angle) * length, origin.y + sin(angle) * length)
    drawLine(color = color, start = origin, end = end, strokeWidth = strokeWidth, cap = StrokeCap.Round)
    if (depth <= 0) return
    val branchColor = color.copy(alpha = color.alpha * 0.85f)
    val branchLength = length * 0.46f
    val spread = (PI / 3.1).toFloat()
    for (sign in listOf(-1f, 1f)) {
        val pivot = Offset(
            origin.x + cos(angle) * length * 0.62f,
            origin.y + sin(angle) * length * 0.62f,
        )
        drawFrostBranch(
            origin = pivot,
            angle = angle + sign * spread,
            length = branchLength * (if (sign > 0f) 0.95f else 0.76f),
            depth = depth - 1,
            color = branchColor,
            strokeWidth = strokeWidth * 0.76f,
        )
    }
    drawCircle(
        color = color.copy(alpha = minOf(0.55f, color.alpha * 1.8f)),
        radius = strokeWidth * 1.15f,
        center = end,
    )
}

private fun DrawScope.drawFrostSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    strokeWidth: Float,
) {
    repeat(3) { i ->
        val angle = i * PI.toFloat() / 3f
        val dx = cos(angle) * radius
        val dy = sin(angle) * radius
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawCaramelSwirlScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramelDeep
    val highlight = if (intense) colors.caramel else colors.malt
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.43f else 0.21f))
    val maxRadius = size.minDimension * (if (compact) 0.42f else 0.29f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(accent.copy(alpha = 0.13f + 0.10f * tension), Color.Transparent),
            center = center,
            radius = maxRadius * 1.2f,
        ),
        radius = maxRadius * 1.2f,
        center = center,
    )
    val arms = if (compact) 3 else 4
    val turns = 1.75f + 0.22f * attempt.coerceIn(0, 4) + 0.45f * tension
    val segments = if (compact) 34 else 56
    repeat(arms) { arm ->
        val path = Path()
        for (s in 0..segments) {
            val t = s.toFloat() / segments
            val radius = maxRadius * t.pow(0.82f)
            val angle = arm * TWO_PI / arms + t * turns * TWO_PI + phase * TWO_PI
            val x = center.x + cos(angle) * radius
            val y = center.y + sin(angle) * radius * 0.78f
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val baseAlpha = 0.10f + 0.16f * tension + if (arm == 0) 0.07f else 0f
        drawPath(
            path = path,
            color = accent.copy(alpha = baseAlpha),
            style = Stroke(
                width = (if (compact) 2.2f else 3.2f).dp.toPx() * (1f + 0.22f * tension),
                cap = StrokeCap.Round,
            ),
        )
        drawPath(
            path = path,
            color = highlight.copy(alpha = baseAlpha * 0.55f),
            style = Stroke(
                width = (if (compact) 0.9f else 1.2f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
    }
    val pulse = 0.9f + 0.1f * sin(phase * TWO_PI).toFloat()
    drawCircle(
        color = highlight.copy(alpha = 0.42f + 0.16f * tension),
        radius = maxRadius * 0.075f * pulse,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.25f + 0.12f * tension),
        radius = maxRadius * 0.14f * pulse,
        center = center,
        style = Stroke(width = (if (compact) 1.3f else 1.8f).dp.toPx()),
    )
}

private fun DrawScope.drawStarSugarJarScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val base = size.minDimension
    val starColors = listOf(highlight, accent, colors.ink2)
    val count = if (compact) 12 else 30 + attempt.coerceIn(0, 4) * 2
    repeat(count) { i ->
        val seedX = (i * 0.6180339f + 0.23f) % 1f
        val seedY = (i * 0.381966f + 0.11f) % 1f
        val driftX = sin(phase * TWO_PI + i * 1.3f).toFloat() * base * 0.014f
        val driftY = cos(phase * TWO_PI + i * 0.7f).toFloat() * base * 0.010f
        val x = size.width * (0.05f + 0.90f * seedX) + driftX
        val y = size.height * (0.05f + 0.90f * seedY) + driftY
        val twinkle = 0.55f + 0.45f * sin(phase * TWO_PI * 2f + i * 1.7f).toFloat()
        val radius = base * (if (compact) 0.007f else 0.0045f) *
            (1f + (i % 4) * 0.42f) * (0.8f + 0.4f * twinkle)
        val color = starColors[i % starColors.size]
            .copy(alpha = (0.24f + 0.46f * twinkle) * (0.75f + 0.25f * tension))
        if (i % 5 == 0) {
            val r = radius * 3.2f
            val stroke = (if (compact) 0.9f else 1.2f).dp.toPx()
            drawLine(color, Offset(x - r, y), Offset(x + r, y), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(color, Offset(x, y - r), Offset(x, y + r), strokeWidth = stroke, cap = StrokeCap.Round)
            drawCircle(color = color, radius = radius * 0.7f, center = Offset(x, y))
        } else {
            drawCircle(color = color, radius = radius, center = Offset(x, y))
        }
    }
    // 顶部玻璃糖罐轮廓，让画面更有主体。
    val jarCenter = Offset(size.width * 0.5f, size.height * (if (compact) 0.36f else 0.17f))
    val jarW = base * (if (compact) 0.26f else 0.18f)
    val jarH = jarW * 1.06f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = (0.15f + 0.10f * tension) * (0.85f + 0.15f * breathe)),
                Color.Transparent,
            ),
            center = jarCenter,
            radius = jarW * 0.72f,
        ),
        radius = jarW * 0.72f,
        center = jarCenter,
    )
    drawRoundRect(
        color = colors.ink2.copy(alpha = 0.14f + 0.10f * tension),
        topLeft = Offset(jarCenter.x - jarW / 2f, jarCenter.y - jarH / 2f),
        size = Size(jarW, jarH),
        cornerRadius = CornerRadius(jarW * 0.28f, jarW * 0.28f),
        style = Stroke(width = (if (compact) 1.4f else 1.8f).dp.toPx()),
    )
    drawLine(
        color = colors.ink2.copy(alpha = 0.14f),
        start = Offset(jarCenter.x - jarW * 0.30f, jarCenter.y - jarH * 0.30f),
        end = Offset(jarCenter.x + jarW * 0.30f, jarCenter.y - jarH * 0.30f),
        strokeWidth = (if (compact) 1.2f else 1.5f).dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = Color.White.copy(alpha = 0.16f + 0.08f * breathe),
        start = Offset(jarCenter.x - jarW * 0.30f, jarCenter.y - jarH * 0.16f),
        end = Offset(jarCenter.x - jarW * 0.30f, jarCenter.y + jarH * 0.20f),
        strokeWidth = (if (compact) 1f else 1.3f).dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawFrostClockScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.42f else 0.19f))
    val radius = size.minDimension * (if (compact) 0.27f else 0.22f)
    drawCircle(
        color = colors.shadow.copy(alpha = 0.08f),
        radius = radius * 1.05f,
        center = Offset(center.x, center.y + radius * 0.04f),
    )
    drawCircle(
        color = colors.surface.copy(alpha = 0.58f),
        radius = radius,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.20f + 0.10f * breathe),
        radius = radius,
        center = center,
        style = Stroke(width = (if (compact) 1.4f else 1.9f).dp.toPx()),
    )
    repeat(12) { i ->
        val angle = i * TWO_PI / 12f - PI.toFloat() / 2f
        val outer = Offset(
            center.x + cos(angle) * radius * 0.86f,
            center.y + sin(angle) * radius * 0.86f,
        )
        val innerRadius = if (i % 3 == 0) radius * 0.70f else radius * 0.77f
        val inner = Offset(center.x + cos(angle) * innerRadius, center.y + sin(angle) * innerRadius)
        drawLine(
            color = if (i % 3 == 0) accent.copy(alpha = 0.50f) else colors.ink2.copy(alpha = 0.24f),
            start = inner,
            end = outer,
            strokeWidth = (if (i % 3 == 0) 2f else 1.1f).dp.toPx(),
            cap = StrokeCap.Round,
        )
    }
    val arcRadius = radius * 1.13f
    drawArc(
        color = colors.surface2.copy(alpha = 0.55f),
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = (if (compact) 2.8f else 3.4f).dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = accent.copy(alpha = 0.62f + 0.28f * tension),
        startAngle = -90f,
        sweepAngle = 360f * (0.08f + 0.92f * tension.coerceIn(0f, 1f)),
        useCenter = false,
        topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = (if (compact) 2.8f else 3.4f).dp.toPx(), cap = StrokeCap.Round),
    )
    val minuteAngle = -PI.toFloat() / 2f + phase * TWO_PI
    drawLine(
        color = colors.ink.copy(alpha = 0.72f),
        start = center,
        end = Offset(
            center.x + cos(minuteAngle) * radius * 0.62f,
            center.y + sin(minuteAngle) * radius * 0.62f,
        ),
        strokeWidth = (if (compact) 2.1f else 2.7f).dp.toPx(),
        cap = StrokeCap.Round,
    )
    val hourAngle = -PI.toFloat() / 2f - PI.toFloat() / 3f +
        0.10f * sin(phase * TWO_PI + 1f).toFloat()
    drawLine(
        color = accent,
        start = center,
        end = Offset(
            center.x + cos(hourAngle) * radius * 0.40f,
            center.y + sin(hourAngle) * radius * 0.40f,
        ),
        strokeWidth = (if (compact) 2.7f else 3.5f).dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawCircle(color = accent, radius = (if (compact) 3f else 3.8f).dp.toPx(), center = center)
    drawCircle(color = colors.surface, radius = (if (compact) 1.1f else 1.5f).dp.toPx(), center = center)
    val dotCount = if (compact) 8 else 14 + attempt.coerceIn(0, 3)
    repeat(dotCount) { i ->
        val angle = phase * TWO_PI + i * TWO_PI / dotCount
        val orbit = radius * (1.28f + 0.05f * sin(phase * TWO_PI + i).toFloat())
        drawCircle(
            color = highlight.copy(alpha = 0.24f + 0.12f * breathe),
            radius = size.minDimension * (if (compact) 0.006f else 0.0045f),
            center = Offset(center.x + cos(angle) * orbit, center.y + sin(angle) * orbit),
        )
    }
}

private fun DrawScope.drawGummyTrampolineScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    blink: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = colors.malt
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.34f else 0.18f))
    val unit = size.minDimension * (if (compact) 0.14f else 0.18f)
    val bouncePhase = sin(phase * TWO_PI).toFloat()
    val bounceHeight = unit * (0.48f + 0.36f * tension)
    val blobY = center.y - abs(bouncePhase) * bounceHeight
    val stretch = 1f + 0.14f * abs(cos(phase * TWO_PI)).toFloat()
    val bodyW = unit * 1.20f / stretch
    val bodyH = unit * 0.86f * stretch
    val topLeft = Offset(center.x - bodyW / 2f, blobY - bodyH / 2f)

    val padY = center.y + unit * 0.62f
    val padW = unit * 2.15f
    val shadowScale = 1f - 0.22f * abs(bouncePhase)
    drawOval(
        color = colors.shadow.copy(alpha = 0.12f),
        topLeft = Offset(center.x - bodyW * 0.34f * shadowScale, padY - unit * 0.04f),
        size = Size(bodyW * 0.68f * shadowScale, unit * 0.12f),
    )
    drawOval(
        color = accent.copy(alpha = 0.16f + 0.10f * tension),
        topLeft = Offset(center.x - padW / 2f, padY - unit * 0.09f),
        size = Size(padW, unit * 0.25f),
    )
    drawOval(
        color = accent.copy(alpha = 0.62f),
        topLeft = Offset(center.x - padW / 2f, padY - unit * 0.09f),
        size = Size(padW, unit * 0.25f),
        style = Stroke(width = (if (compact) 1.5f else 2f).dp.toPx()),
    )
    val springTopY = padY + unit * 0.11f
    val springBottomY = padY + unit * 0.38f
    val coils = 3 + attempt.coerceIn(0, 1)
    for (side in listOf(-1f, 1f)) {
        val baseX = center.x + side * padW * 0.34f
        val path = Path().apply {
            moveTo(baseX, springTopY)
            for (c in 0 until coils) {
                val startT = c.toFloat() / coils
                val midT = (c + 0.5f) / coils
                val endT = (c + 1f) / coils
                lineTo(baseX + side * unit * 0.10f, springTopY + (springBottomY - springTopY) * midT)
                lineTo(baseX - side * unit * 0.06f, springTopY + (springBottomY - springTopY) * startT + (springBottomY - springTopY) / coils * 0.8f)
                lineTo(baseX, springTopY + (springBottomY - springTopY) * endT)
            }
        }
        drawPath(
            path = path,
            color = accent.copy(alpha = 0.36f),
            style = Stroke(width = (if (compact) 1.2f else 1.5f).dp.toPx(), cap = StrokeCap.Round),
        )
    }
    drawLine(
        color = accent.copy(alpha = 0.45f),
        start = Offset(center.x - padW * 0.36f, springBottomY),
        end = Offset(center.x + padW * 0.36f, springBottomY),
        strokeWidth = (if (compact) 1.6f else 2f).dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(highlight, colors.caramel, colors.caramelDeep),
            start = topLeft,
            end = Offset(topLeft.x + bodyW, topLeft.y + bodyH),
        ),
        topLeft = topLeft,
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(bodyH * 0.45f, bodyH * 0.45f),
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.28f),
        topLeft = Offset(topLeft.x + bodyW * 0.18f, topLeft.y + bodyH * 0.14f),
        size = Size(bodyW * 0.46f, bodyH * 0.12f),
        cornerRadius = CornerRadius(bodyH * 0.06f, bodyH * 0.06f),
    )
    val eyeY = blobY - bodyH * 0.07f
    val eyeDx = bodyW * 0.16f
    val blinkCycle = (blink + 0.04f) % 1f
    val eyeHeight = if (blinkCycle < 0.05f) unit * 0.015f else unit * 0.085f
    val eyeWidth = unit * 0.07f
    for (side in listOf(-1f, 1f)) {
        val cx = center.x + side * eyeDx
        drawOval(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(cx - eyeWidth / 2f, eyeY - eyeHeight / 2f),
            size = Size(eyeWidth, eyeHeight),
        )
        if (eyeHeight > unit * 0.04f) {
            drawCircle(
                color = colors.ink,
                radius = unit * 0.022f,
                center = Offset(cx, eyeY + unit * 0.003f),
            )
        }
    }
    drawArc(
        color = colors.ink.copy(alpha = 0.68f),
        startAngle = 20f,
        sweepAngle = 140f,
        useCenter = false,
        topLeft = Offset(center.x - unit * 0.075f, eyeY + unit * 0.09f),
        size = Size(unit * 0.15f, unit * 0.09f),
        style = Stroke(width = unit * 0.028f, cap = StrokeCap.Round),
    )
    if (tension > 0.30f) {
        val boost = ((tension - 0.30f) / 0.70f).coerceIn(0f, 1f)
        repeat(2) { i ->
            val side = if (i == 0) -1f else 1f
            val x = center.x + side * bodyW * (0.68f + 0.10f * i)
            drawLine(
                color = accent.copy(alpha = 0.18f + 0.20f * boost),
                start = Offset(x, blobY - unit * 0.12f * boost),
                end = Offset(x, blobY + unit * 0.12f * boost),
                strokeWidth = (if (compact) 1.2f else 1.6f).dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun DrawScope.drawRetroFlipClockScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.43f else 0.19f))
    val panelW = minOf(size.width * 0.76f, size.height * (if (compact) 1.35f else 0.58f))
    val panelH = panelW * 0.42f
    val topLeft = Offset(center.x - panelW / 2f, center.y - panelH / 2f)
    drawRoundRect(
        color = accent.copy(alpha = 0.07f + 0.05f * tension),
        topLeft = Offset(topLeft.x - panelW * 0.04f, topLeft.y - panelH * 0.08f),
        size = Size(panelW * 1.08f, panelH * 1.18f),
        cornerRadius = CornerRadius(panelH * 0.24f, panelH * 0.24f),
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(colors.surface.copy(alpha = 0.92f), colors.surface2.copy(alpha = 0.94f)),
            startY = topLeft.y,
            endY = topLeft.y + panelH,
        ),
        topLeft = topLeft,
        size = Size(panelW, panelH),
        cornerRadius = CornerRadius(panelH * 0.18f, panelH * 0.18f),
    )
    drawRoundRect(
        color = accent.copy(alpha = 0.30f + 0.16f * tension),
        topLeft = topLeft,
        size = Size(panelW, panelH),
        cornerRadius = CornerRadius(panelH * 0.18f, panelH * 0.18f),
        style = Stroke(width = (if (compact) 1.3f else 1.8f).dp.toPx()),
    )
    drawLine(
        color = colors.ink2.copy(alpha = 0.14f),
        start = Offset(topLeft.x + panelW * 0.05f, center.y),
        end = Offset(topLeft.x + panelW * 0.95f, center.y),
        strokeWidth = (if (compact) 1f else 1.3f).dp.toPx(),
    )
    val scanCount = if (compact) 4 else 7
    repeat(scanCount) { i ->
        val y = topLeft.y + panelH * (i + 0.5f) / scanCount
        drawLine(
            color = colors.ink2.copy(alpha = 0.045f),
            start = Offset(topLeft.x + panelW * 0.04f, y),
            end = Offset(topLeft.x + panelW * 0.96f, y),
            strokeWidth = 1.dp.toPx(),
        )
    }
    val time = LocalTime.now()
    val digits = intArrayOf(time.hour / 10, time.hour % 10, time.minute / 10, time.minute % 10)
    val digitH = panelH * 0.58f
    val digitW = digitH * 0.52f
    val gap = panelW * 0.025f
    val colonGap = panelW * 0.075f
    val totalW = 4f * digitW + 2f * gap + colonGap
    var x = center.x - totalW / 2f
    val y = center.y - digitH / 2f
    val thickness = maxOf(1.7f.dp.toPx(), digitH * 0.09f)
    val digitColor = accent.copy(alpha = 0.74f + 0.20f * tension)
    val glowColor = highlight.copy(alpha = 0.10f + 0.08f * breathe)
    for (index in digits.indices) {
        drawSevenSegmentDigit(
            x = x,
            y = y,
            width = digitW,
            height = digitH,
            digit = digits[index],
            thickness = thickness,
            glowColor = glowColor,
            color = digitColor,
        )
        x += digitW
        if (index == 1) {
            val cx = x + gap + colonGap / 2f
            val dotRadius = thickness * 0.82f
            val dotAlpha = 0.72f + 0.22f * breathe
            drawCircle(
                color = digitColor.copy(alpha = dotAlpha),
                radius = dotRadius,
                center = Offset(cx, center.y - digitH * 0.22f),
            )
            drawCircle(
                color = digitColor.copy(alpha = dotAlpha),
                radius = dotRadius,
                center = Offset(cx, center.y + digitH * 0.22f),
            )
            x += gap + colonGap
        } else if (index < 3) {
            x += gap
        }
    }
    val sweepStart = topLeft.x + panelW * (0.10f + 0.80f * ((phase + 0.15f) % 1f))
    drawLine(
        color = Color.White.copy(alpha = 0.18f + 0.10f * breathe),
        start = Offset(sweepStart, center.y),
        end = Offset(minOf(topLeft.x + panelW * 0.95f, sweepStart + panelW * 0.18f), center.y),
        strokeWidth = (if (compact) 1.4f else 2f).dp.toPx(),
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawSevenSegmentDigit(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    digit: Int,
    thickness: Float,
    glowColor: Color,
    color: Color,
) {
    val mask = when (digit) {
        0 -> 63
        1 -> 6
        2 -> 91
        3 -> 79
        4 -> 102
        5 -> 109
        6 -> 125
        7 -> 7
        8 -> 127
        9 -> 111
        else -> 0
    }
    val pad = thickness * 1.35f
    val left = x + pad
    val right = x + width - pad
    val top = y + pad
    val bottom = y + height - pad
    val mid = y + height / 2f
    val jointGap = thickness * 1.15f
    fun drawSegment(start: Offset, end: Offset, enabled: Boolean) {
        if (!enabled) return
        drawLine(
            color = glowColor,
            start = start,
            end = end,
            strokeWidth = thickness * 2.1f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = start,
            end = end,
            strokeWidth = thickness,
            cap = StrokeCap.Round,
        )
    }
    drawSegment(Offset(left + jointGap, top), Offset(right - jointGap, top), mask and 1 != 0)
    drawSegment(Offset(right, top + jointGap), Offset(right, mid - jointGap), mask and 2 != 0)
    drawSegment(Offset(right, mid + jointGap), Offset(right, bottom - jointGap), mask and 4 != 0)
    drawSegment(Offset(left + jointGap, bottom), Offset(right - jointGap, bottom), mask and 8 != 0)
    drawSegment(Offset(left, mid + jointGap), Offset(left, bottom - jointGap), mask and 16 != 0)
    drawSegment(Offset(left, top + jointGap), Offset(left, mid - jointGap), mask and 32 != 0)
    drawSegment(Offset(left + jointGap, mid), Offset(right - jointGap, mid), mask and 64 != 0)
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
