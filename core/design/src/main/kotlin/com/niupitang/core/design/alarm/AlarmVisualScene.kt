package com.niupitang.core.design.alarm

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Typeface
import android.os.SystemClock
import android.util.LruCache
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
        AlarmVisualStyle.ZODIAC_SUGAR -> "十二生肖糖人"
        AlarmVisualStyle.ZODIAC_RAT -> "生肖糖人 · 鼠"
        AlarmVisualStyle.ZODIAC_OX -> "生肖糖人 · 牛"
        AlarmVisualStyle.ZODIAC_TIGER -> "生肖糖人 · 虎"
        AlarmVisualStyle.ZODIAC_RABBIT -> "生肖糖人 · 兔"
        AlarmVisualStyle.ZODIAC_DRAGON -> "生肖糖人 · 龙"
        AlarmVisualStyle.ZODIAC_SNAKE -> "生肖糖人 · 蛇"
        AlarmVisualStyle.ZODIAC_HORSE -> "生肖糖人 · 马"
        AlarmVisualStyle.ZODIAC_GOAT -> "生肖糖人 · 羊"
        AlarmVisualStyle.ZODIAC_MONKEY -> "生肖糖人 · 猴"
        AlarmVisualStyle.ZODIAC_ROOSTER -> "生肖糖人 · 鸡"
        AlarmVisualStyle.ZODIAC_DOG -> "生肖糖人 · 狗"
        AlarmVisualStyle.ZODIAC_PIG -> "生肖糖人 · 猪"
        AlarmVisualStyle.SUGAR_STARDUST_WORD -> "星尘聚字"
        AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD -> "全息扫描字"
        AlarmVisualStyle.SUGAR_QUANTUM_WORD -> "量子呼吸字"
        AlarmVisualStyle.SUGAR_STROKE_WORD -> "流光落笔字"
        AlarmVisualStyle.SUGAR_ORBIT_WORD -> "星轨许愿字"
        AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD -> "霓虹矩阵字"
        AlarmVisualStyle.SUGAR_MINIMAL_WORD -> "极简科幻字幕"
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
        AlarmVisualStyle.ZODIAC_SUGAR -> "十二个生肖糖人围成居中圆环，轻轻摆动陪伴你"
        AlarmVisualStyle.ZODIAC_RAT -> "机灵小鼠糖人，抱着糖晶蹦蹦跳跳"
        AlarmVisualStyle.ZODIAC_OX -> "憨厚小牛糖人，稳稳站在中央给你打气"
        AlarmVisualStyle.ZODIAC_TIGER -> "威风小虎糖人，额头王字越催越神气"
        AlarmVisualStyle.ZODIAC_RABBIT -> "长耳兔糖人，伴着弯月轻轻摇晃"
        AlarmVisualStyle.ZODIAC_DRAGON -> "小青龙糖人，龙须飘动带起云气"
        AlarmVisualStyle.ZODIAC_SNAKE -> "小蛇糖人，吐着信子盘绕在中央"
        AlarmVisualStyle.ZODIAC_HORSE -> "小马糖人，鬃毛轻扬原地小跑"
        AlarmVisualStyle.ZODIAC_GOAT -> "卷角小羊糖人，软绵绵地晃着卷角"
        AlarmVisualStyle.ZODIAC_MONKEY -> "机灵小猴糖人，大耳朵扇动东张西望"
        AlarmVisualStyle.ZODIAC_ROOSTER -> "小公鸡糖人，鸡冠抖动迎着晨光"
        AlarmVisualStyle.ZODIAC_DOG -> "忠诚小狗糖人，垂耳摇晃守着你"
        AlarmVisualStyle.ZODIAC_PIG -> "圆滚滚小猪糖人，慢悠悠呼吸吐泡泡"
        AlarmVisualStyle.SUGAR_STARDUST_WORD -> "糖晶星尘汇聚成吉利字，停留后化作糖屑散开"
        AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD -> "全息扫描线逐行点亮祝福字，再被光带擦除"
        AlarmVisualStyle.SUGAR_QUANTUM_WORD -> "模糊糖影缓慢聚焦成字，呼吸发光后留下残像"
        AlarmVisualStyle.SUGAR_STROKE_WORD -> "金色糖丝化笔逐笔写出祝福，再拉丝消散"
        AlarmVisualStyle.SUGAR_ORBIT_WORD -> "糖晶星轨环绕许愿字，流星划过慢慢隐去"
        AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD -> "透视糖网格与霓虹光柱拼出祝福字"
        AlarmVisualStyle.SUGAR_MINIMAL_WORD -> "克制的科幻字幕：细线展开、字距呼吸、缓慢淡出"
    }

private val AlarmVisualStyle.singleZodiacIndex: Int?
    get() = when (this) {
        AlarmVisualStyle.ZODIAC_RAT -> 0
        AlarmVisualStyle.ZODIAC_OX -> 1
        AlarmVisualStyle.ZODIAC_TIGER -> 2
        AlarmVisualStyle.ZODIAC_RABBIT -> 3
        AlarmVisualStyle.ZODIAC_DRAGON -> 4
        AlarmVisualStyle.ZODIAC_SNAKE -> 5
        AlarmVisualStyle.ZODIAC_HORSE -> 6
        AlarmVisualStyle.ZODIAC_GOAT -> 7
        AlarmVisualStyle.ZODIAC_MONKEY -> 8
        AlarmVisualStyle.ZODIAC_ROOSTER -> 9
        AlarmVisualStyle.ZODIAC_DOG -> 10
        AlarmVisualStyle.ZODIAC_PIG -> 11
        else -> null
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

                AlarmVisualStyle.ZODIAC_SUGAR ->
                    drawZodiacSugarScene(
                        colors = colors,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.ZODIAC_RAT,
                AlarmVisualStyle.ZODIAC_OX,
                AlarmVisualStyle.ZODIAC_TIGER,
                AlarmVisualStyle.ZODIAC_RABBIT,
                AlarmVisualStyle.ZODIAC_DRAGON,
                AlarmVisualStyle.ZODIAC_SNAKE,
                AlarmVisualStyle.ZODIAC_HORSE,
                AlarmVisualStyle.ZODIAC_GOAT,
                AlarmVisualStyle.ZODIAC_MONKEY,
                AlarmVisualStyle.ZODIAC_ROOSTER,
                AlarmVisualStyle.ZODIAC_DOG,
                AlarmVisualStyle.ZODIAC_PIG ->
                    drawZodiacCharacterScene(
                        colors = colors,
                        zodiacIndex = style.singleZodiacIndex ?: 0,
                        attempt = attempt,
                        tension = effectiveTension,
                        phase = phase,
                        breathe = breathe,
                        intense = intense,
                        compact = compact,
                    )

                AlarmVisualStyle.SUGAR_STARDUST_WORD ->
                    drawStardustWordScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD ->
                    drawHoloScanWordScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.SUGAR_QUANTUM_WORD ->
                    drawQuantumWordScene(colors, attempt, effectiveTension, phase, breathe, intense, compact)

                AlarmVisualStyle.SUGAR_STROKE_WORD ->
                    drawFlowingStrokeWordScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.SUGAR_ORBIT_WORD ->
                    drawOrbitWishWordScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD ->
                    drawNeonMatrixWordScene(colors, attempt, effectiveTension, phase, intense, compact)

                AlarmVisualStyle.SUGAR_MINIMAL_WORD ->
                    drawMinimalWordScene(colors, attempt, effectiveTension, phase, intense, compact)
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

private fun DrawScope.drawZodiacSugarScene(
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
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.42f))
    val minSide = size.minDimension
    val ringRadius = minSide * (if (compact) 0.36f else 0.31f)
    val figureRadius = minSide * (if (compact) 0.050f else 0.039f)
    val pulse = 0.85f + 0.15f * breathe

    // 居中柔光与双层环轨，保证动画在视觉中心而不是贴着边缘。
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.13f + 0.09f * tension),
                accent.copy(alpha = 0.04f + 0.03f * tension),
                Color.Transparent,
            ),
            center = center,
            radius = ringRadius * 1.18f,
        ),
        radius = ringRadius * 1.18f,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.10f + 0.07f * tension),
        radius = ringRadius,
        center = center,
        style = Stroke(width = (if (compact) 1.1f else 1.5f).dp.toPx()),
    )
    drawCircle(
        color = highlight.copy(alpha = 0.09f + 0.06f * tension),
        radius = ringRadius * 0.68f,
        center = center,
        style = Stroke(width = (if (compact) 0.9f else 1.2f).dp.toPx()),
    )
    // 环轨上的糖霜小点，增加十二等分的节奏感。
    repeat(12) { i ->
        val angle = i * TWO_PI / 12f + phase * TWO_PI * 0.08f
        drawCircle(
            color = highlight.copy(alpha = 0.20f + 0.10f * tension),
            radius = minSide * (if (compact) 0.0045f else 0.0035f),
            center = Offset(
                center.x + cos(angle) * ringRadius * 0.84f,
                center.y + sin(angle) * ringRadius * 0.84f,
            ),
        )
    }

    val rotation = sin(phase * TWO_PI).toFloat() * (PI / 12f).toFloat()
    repeat(12) { index ->
        val baseAngle = index * TWO_PI / 12f - PI.toFloat() / 2f + rotation
        val wave = 0.5f + 0.5f * sin(phase * TWO_PI * 2f + index * 0.62f).toFloat()
        val emphasis = 1f + (0.06f + 0.07f * tension) * wave
        val r = figureRadius * emphasis
        val c = Offset(
            center.x + cos(baseAngle) * ringRadius,
            center.y + sin(baseAngle) * ringRadius,
        )

        // 每个糖人背后的柔和光晕，按顺序沿圆环流动。
        drawCircle(
            color = accent.copy(alpha = 0.05f + 0.11f * wave),
            radius = r * 1.75f,
            center = c,
        )
        drawSugarZodiacFigure(
            index = index,
            center = c,
            unit = r * 0.92f,
            colors = colors,
            accent = accent,
            highlight = highlight,
            phase = phase + index * 0.08f,
            tension = tension,
        )
    }

    // 中心小糖晶，保持视觉重心稳定。
    val centerPulse = 0.9f + 0.1f * sin(phase * TWO_PI + 0.8f).toFloat()
    drawCircle(
        color = highlight.copy(alpha = 0.16f + 0.10f * tension),
        radius = figureRadius * 0.85f * centerPulse,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.32f),
        radius = figureRadius * 0.42f * centerPulse,
        center = center,
    )
    if (attempt >= 3) {
        repeat(if (compact) 4 else 8) { i ->
            val angle = phase * TWO_PI + i * TWO_PI / (if (compact) 4 else 8)
            drawCircle(
                color = accent.copy(alpha = 0.18f + 0.12f * tension),
                radius = minSide * 0.0035f,
                center = Offset(
                    center.x + cos(angle) * ringRadius * 0.30f,
                    center.y + sin(angle) * ringRadius * 0.30f,
                ),
            )
        }
    }
}

private fun DrawScope.drawZodiacCharacterScene(
    colors: SugarColors,
    zodiacIndex: Int,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.47f else 0.42f))
    val r = minSide * (if (compact) 0.205f else 0.19f)
    val wave = 0.5f + 0.5f * sin(phase * TWO_PI + zodiacIndex * 0.7f).toFloat()
    val bob = sin(phase * TWO_PI + zodiacIndex * 0.85f).toFloat() * r * (0.07f + 0.04f * tension)
    val figureCenter = Offset(center.x, center.y + bob)
    val tilt = sin(phase * TWO_PI + zodiacIndex * 1.1f).toFloat() * (2.2f + 1.8f * tension)

    // 居中柔光、呼吸圆环与环绕光点。
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                accent.copy(alpha = 0.15f + 0.09f * tension),
                accent.copy(alpha = 0.04f + 0.03f * tension),
                Color.Transparent,
            ),
            center = center,
            radius = r * 2.6f,
        ),
        radius = r * 2.6f,
        center = center,
    )
    drawCircle(
        color = accent.copy(alpha = 0.13f + 0.08f * tension),
        radius = r * (1.68f + 0.07f * wave),
        center = center,
        style = Stroke(width = (if (compact) 1.1f else 1.6f).dp.toPx()),
    )
    drawCircle(
        color = highlight.copy(alpha = 0.10f + 0.06f * tension),
        radius = r * (1.92f + 0.05f * (1f - wave)),
        center = center,
        style = Stroke(width = (if (compact) 0.8f else 1.1f).dp.toPx()),
    )
    val orbitCount = if (compact) 6 else 10
    repeat(orbitCount) { i ->
        val angle = phase * TWO_PI + i * TWO_PI / orbitCount
        val orbit = r * (1.80f + 0.12f * sin(phase * TWO_PI * 2f + i).toFloat())
        drawCircle(
            color = if (i % 2 == 0) highlight.copy(alpha = 0.26f + 0.14f * tension)
            else accent.copy(alpha = 0.20f + 0.12f * tension),
            radius = minSide * (if (compact) 0.0045f else 0.0035f),
            center = Offset(center.x + cos(angle) * orbit, center.y + sin(angle) * orbit * 0.78f),
        )
    }

    drawZodiacMotif(
        colors = colors,
        index = zodiacIndex,
        center = center,
        radius = r,
        accent = accent,
        highlight = highlight,
        phase = phase,
        tension = tension,
        compact = compact,
    )

    // 地面投影，随弹跳幅度缩放。
    val shadowScale = 1f - 0.16f * abs(bob / (r * 0.11f)).coerceAtMost(1f)
    drawOval(
        color = colors.shadow.copy(alpha = 0.10f + 0.04f * tension),
        topLeft = Offset(center.x - r * 0.62f * shadowScale, center.y + r * 1.04f),
        size = Size(r * 1.24f * shadowScale, r * 0.24f),
    )

    val figureUnit = r * 0.88f
    rotate(degrees = tilt, pivot = figureCenter) {
        drawCircle(
            color = accent.copy(alpha = 0.06f + 0.10f * wave),
            radius = r * 1.48f,
            center = figureCenter,
        )
        drawSugarZodiacFigure(
            index = zodiacIndex,
            center = figureCenter,
            unit = figureUnit,
            colors = colors,
            accent = accent,
            highlight = highlight,
            phase = phase + zodiacIndex * 0.07f,
            tension = tension,
        )
    }

    if (attempt >= 3) {
        repeat(if (compact) 4 else 8) { i ->
            val angle = phase * TWO_PI + i * TWO_PI / (if (compact) 4 else 8)
            drawCircle(
                color = accent.copy(alpha = 0.18f + 0.12f * tension),
                radius = minSide * 0.0035f,
                center = Offset(
                    center.x + cos(angle) * r * 0.62f,
                    center.y + sin(angle) * r * 0.62f,
                ),
            )
        }
    }
}

private fun DrawScope.drawZodiacMotif(
    colors: SugarColors,
    index: Int,
    center: Offset,
    radius: Float,
    accent: Color,
    highlight: Color,
    phase: Float,
    tension: Float,
    compact: Boolean,
) {
    val r = radius
    val stroke = (if (compact) 1.3f else 1.8f).dp.toPx()
    val sway = sin(phase * TWO_PI).toFloat()
    when (index) {
        0 -> { // 鼠：旋转的奶酪小块
            repeat(if (compact) 3 else 5) { i ->
                val angle = phase * TWO_PI + i * 1.26f
                val distance = r * (1.68f + 0.10f * (i % 2))
                val p = Offset(
                    center.x + cos(angle) * distance,
                    center.y + sin(angle) * distance * 0.78f,
                )
                val path = Path().apply {
                    moveTo(p.x - r * 0.12f, p.y + r * 0.10f)
                    lineTo(p.x + r * 0.12f, p.y + r * 0.10f)
                    lineTo(p.x + r * 0.02f, p.y - r * 0.12f)
                    close()
                }
                drawPath(path = path, color = highlight.copy(alpha = 0.24f + 0.12f * tension))
                drawCircle(
                    color = colors.bg.copy(alpha = 0.58f),
                    radius = r * 0.028f,
                    center = Offset(p.x - r * 0.03f, p.y + r * 0.01f),
                )
            }
        }
        1 -> { // 牛：左右摇摆的草叶
            for (side in listOf(-1f, 1f)) {
                repeat(3) { i ->
                    val baseX = center.x + side * r * (1.18f + 0.24f * i)
                    val baseY = center.y + r * 1.02f
                    val leafSway = sin(phase * TWO_PI + i * 0.8f).toFloat() * r * 0.10f
                    val path = Path().apply {
                        moveTo(baseX, baseY)
                        cubicTo(
                            baseX + leafSway,
                            baseY - r * 0.30f,
                            baseX + leafSway + side * r * 0.08f,
                            baseY - r * 0.52f,
                            baseX + side * r * 0.12f + leafSway,
                            baseY - r * 0.72f,
                        )
                    }
                    drawPath(
                        path = path,
                        color = accent.copy(alpha = 0.22f + 0.10f * tension),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
            }
        }
        2 -> { // 虎：两侧呼啸风纹
            for (side in listOf(-1f, 1f)) {
                repeat(3) { i ->
                    val y = center.y + r * (i - 1) * 0.34f +
                        sin(phase * TWO_PI + i).toFloat() * r * 0.04f
                    val startX = center.x + side * r * (1.28f + 0.10f * sway)
                    drawLine(
                        color = accent.copy(alpha = 0.18f + 0.12f * tension),
                        start = Offset(startX, y),
                        end = Offset(startX + side * r * 0.55f, y),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        3 -> { // 兔：弯月与碎星
            val moonCenter = Offset(center.x + r * 1.50f, center.y - r * 0.90f)
            drawArc(
                color = highlight.copy(alpha = 0.42f + 0.16f * tension),
                startAngle = 40f + sway * 12f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(moonCenter.x - r * 0.22f, moonCenter.y - r * 0.22f),
                size = Size(r * 0.44f, r * 0.44f),
                style = Stroke(width = stroke * 1.4f, cap = StrokeCap.Round),
            )
            repeat(if (compact) 3 else 5) { i ->
                val angle = phase * TWO_PI + i * 1.3f
                val twinkle = 0.5f + 0.5f * sin(phase * TWO_PI * 2f + i).toFloat()
                drawCircle(
                    color = highlight.copy(alpha = 0.18f + 0.30f * twinkle),
                    radius = r * 0.035f,
                    center = Offset(
                        center.x + cos(angle) * r * 1.78f,
                        center.y + sin(angle) * r * 1.20f,
                    ),
                )
            }
        }
        4 -> { // 龙：两侧云气
            for (side in listOf(-1f, 1f)) {
                val cloudY = center.y + r * 0.28f *
                    sin(phase * TWO_PI + if (side < 0f) 0f else 1.7f).toFloat()
                val cloudX = center.x + side * r * 1.45f
                drawCircle(
                    color = highlight.copy(alpha = 0.16f + 0.08f * tension),
                    radius = r * 0.24f,
                    center = Offset(cloudX, cloudY),
                )
                drawCircle(
                    color = highlight.copy(alpha = 0.12f + 0.08f * tension),
                    radius = r * 0.17f,
                    center = Offset(cloudX + side * r * 0.20f, cloudY + r * 0.05f),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.11f + 0.07f * tension),
                    radius = r * 0.14f,
                    center = Offset(cloudX - side * r * 0.18f, cloudY + r * 0.06f),
                )
            }
        }
        5 -> { // 蛇：流动波浪
            repeat(3) { row ->
                val y = center.y + r * (1.20f + row * 0.22f)
                val path = Path()
                val steps = if (compact) 10 else 16
                for (step in 0..steps) {
                    val t = step.toFloat() / steps
                    val x = center.x - r * 1.62f + r * 3.24f * t
                    val yy = y + sin(t * TWO_PI * 2f + phase * TWO_PI + row).toFloat() * r * 0.07f
                    if (step == 0) path.moveTo(x, yy) else path.lineTo(x, yy)
                }
                drawPath(
                    path = path,
                    color = accent.copy(alpha = 0.16f + 0.10f * tension),
                    style = Stroke(
                        width = (if (compact) 1.1f else 1.5f).dp.toPx(),
                        cap = StrokeCap.Round,
                    ),
                )
            }
        }
        6 -> { // 马：速度线与尘土
            for (side in listOf(-1f, 1f)) {
                repeat(3) { i ->
                    val y = center.y + r * (i - 1) * 0.28f
                    val dash = ((phase * 2f + i * 0.3f) % 1f)
                    val endX = center.x + side * (r * 1.30f + r * 0.32f * dash)
                    drawLine(
                        color = accent.copy(alpha = 0.16f + 0.10f * tension),
                        start = Offset(center.x + side * r * 1.25f, y),
                        end = Offset(endX, y),
                        strokeWidth = (if (compact) 1.2f else 1.6f).dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            repeat(3) { i ->
                val angle = phase * TWO_PI + i * 2.1f
                val puff = 0.7f + 0.3f * sin(angle).toFloat()
                drawCircle(
                    color = highlight.copy(alpha = 0.18f + 0.08f * tension),
                    radius = r * 0.10f * puff,
                    center = Offset(
                        center.x + cos(angle) * r * 1.55f,
                        center.y + r * 0.62f + sin(angle) * r * 0.15f,
                    ),
                )
            }
        }
        7 -> { // 羊：云朵与草点
            for (side in listOf(-1f, 1f)) {
                val cx = center.x + side * r * 1.48f
                val cy = center.y - r * 0.55f
                drawCircle(
                    color = highlight.copy(alpha = 0.16f + 0.08f * tension),
                    radius = r * 0.20f,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = highlight.copy(alpha = 0.12f + 0.08f * tension),
                    radius = r * 0.15f,
                    center = Offset(cx + r * 0.15f, cy + r * 0.04f),
                )
            }
            repeat(if (compact) 4 else 8) { i ->
                val angle = phase * TWO_PI + i * 0.8f
                drawCircle(
                    color = accent.copy(alpha = 0.14f + 0.10f * tension),
                    radius = r * 0.035f,
                    center = Offset(
                        center.x + cos(angle) * r * 1.62f,
                        center.y + r * 0.98f + sin(angle) * r * 0.12f,
                    ),
                )
            }
        }
        8 -> { // 猴：环绕星星
            val count = if (compact) 4 else 6
            repeat(count) { i ->
                val angle = phase * TWO_PI + i * TWO_PI / count
                drawFrostSparkle(
                    center = Offset(
                        center.x + cos(angle) * r * 1.68f,
                        center.y + sin(angle) * r * 1.14f,
                    ),
                    radius = r * 0.09f,
                    color = highlight.copy(alpha = 0.22f + 0.14f * tension),
                    strokeWidth = (if (compact) 1f else 1.3f).dp.toPx(),
                )
            }
        }
        9 -> { // 鸡：晨光射线
            val count = if (compact) 8 else 12
            repeat(count) { i ->
                val angle = i * TWO_PI / count + phase * TWO_PI * 0.05f
                val innerR = r * 1.46f
                val outerR = r * (1.78f + 0.12f * sin(phase * TWO_PI + i).toFloat())
                drawLine(
                    color = highlight.copy(alpha = 0.16f + 0.10f * tension),
                    start = Offset(center.x + cos(angle) * innerR, center.y + sin(angle) * innerR),
                    end = Offset(center.x + cos(angle) * outerR, center.y + sin(angle) * outerR),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
        }
        10 -> { // 狗：环绕爪印
            val count = if (compact) 3 else 5
            repeat(count) { i ->
                val angle = phase * TWO_PI + i * TWO_PI / count
                val p = Offset(
                    center.x + cos(angle) * r * 1.70f,
                    center.y + sin(angle) * r * 1.16f,
                )
                drawCircle(
                    color = accent.copy(alpha = 0.14f + 0.10f * tension),
                    radius = r * 0.06f,
                    center = p,
                )
                repeat(3) { toe ->
                    val toeAngle = toe * TWO_PI / 3f + i
                    drawCircle(
                        color = accent.copy(alpha = 0.12f + 0.08f * tension),
                        radius = r * 0.028f,
                        center = Offset(
                            p.x + cos(toeAngle) * r * 0.09f,
                            p.y + sin(toeAngle) * r * 0.09f,
                        ),
                    )
                }
            }
        }
        11 -> { // 猪：向上漂浮的泡泡
            val count = if (compact) 4 else 7
            repeat(count) { i ->
                val progress = (phase + i * 0.17f) % 1f
                val x = center.x +
                    sin(phase * TWO_PI * 2f + i * 1.4f).toFloat() * r * 1.35f
                val y = center.y + r * 1.20f - progress * r * 2.10f
                val bubbleRadius = r * 0.07f * (0.7f + 0.5f * (i % 2))
                drawCircle(
                    color = highlight.copy(alpha = (1f - progress) * (0.26f + 0.12f * tension)),
                    radius = bubbleRadius,
                    center = Offset(x, y),
                    style = Stroke(
                        width = (if (compact) 1.1f else 1.5f).dp.toPx(),
                    ),
                )
            }
        }
    }
}

private fun DrawScope.drawSugarZodiacFigure(
    index: Int,
    center: Offset,
    unit: Float,
    colors: SugarColors,
    accent: Color,
    highlight: Color,
    phase: Float,
    tension: Float,
) {
    val u = unit
    val amber = colors.caramel.copy(alpha = 0.78f + 0.10f * tension)
    val amberLight = colors.malt.copy(alpha = 0.86f)
    val deep = colors.caramelDeep.copy(alpha = 0.95f)
    val outlineWidth = maxOf(1.15f, u * 0.092f)
    val dark = Color(0xFF2A1A0D)
    val wobble = sin(phase * TWO_PI).toFloat()

    fun pt(x: Float, y: Float) = Offset(center.x + x * u, center.y + y * u)
    fun fillOval(
        cx: Float,
        cy: Float,
        w: Float,
        h: Float,
        color: Color = amber,
        outline: Boolean = true,
    ) {
        val topLeft = Offset(center.x + (cx - w / 2f) * u, center.y + (cy - h / 2f) * u)
        val size = Size(w * u, h * u)
        drawOval(color = color, topLeft = topLeft, size = size)
        if (outline) {
            drawOval(
                color = deep,
                topLeft = topLeft,
                size = size,
                style = Stroke(width = outlineWidth),
            )
        }
    }
    fun fillCircle(cx: Float, cy: Float, r: Float, color: Color = amber, outline: Boolean = true) {
        val c = pt(cx, cy)
        drawCircle(color = color, radius = r * u, center = c)
        if (outline) {
            drawCircle(color = deep, radius = r * u, center = c, style = Stroke(width = outlineWidth))
        }
    }
    fun gloss(cx: Float, cy: Float, w: Float, h: Float) {
        drawOval(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(center.x + (cx - w / 2f) * u, center.y + (cy - h / 2f) * u),
            size = Size(w * u, h * u),
        )
    }
    fun strokePath(path: Path, width: Float, color: Color = amber) {
        drawPath(
            path = path,
            color = deep,
            style = Stroke(
                width = width * u + outlineWidth * 2f,
                cap = StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = width * u,
                cap = StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.22f),
            style = Stroke(
                width = maxOf(1f, width * u * 0.28f),
                cap = StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
    fun curveSegment(
        path: Path,
        c1x: Float,
        c1y: Float,
        c2x: Float,
        c2y: Float,
        ex: Float,
        ey: Float,
    ) {
        val a = pt(c1x, c1y)
        val b = pt(c2x, c2y)
        val e = pt(ex, ey)
        path.cubicTo(a.x, a.y, b.x, b.y, e.x, e.y)
    }
    fun curve(
        x0: Float,
        y0: Float,
        c1x: Float,
        c1y: Float,
        c2x: Float,
        c2y: Float,
        x1: Float,
        y1: Float,
        width: Float = 0.10f,
        color: Color = amber,
    ) {
        val s = pt(x0, y0)
        val path = Path().apply {
            moveTo(s.x, s.y)
            curveSegment(this, c1x, c1y, c2x, c2y, x1, y1)
        }
        strokePath(path, width, color)
    }
    fun limb(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        width: Float = 0.13f,
        color: Color = amber,
    ) {
        val a = pt(x0, y0)
        val b = pt(x1, y1)
        drawLine(
            color = deep,
            start = a,
            end = b,
            strokeWidth = width * u + outlineWidth * 2f,
            cap = StrokeCap.Round,
        )
        drawLine(color = color, start = a, end = b, strokeWidth = width * u, cap = StrokeCap.Round)
    }
    fun tri(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        x3: Float,
        y3: Float,
        color: Color = amber,
    ) {
        val a = pt(x1, y1)
        val b = pt(x2, y2)
        val c = pt(x3, y3)
        val path = Path().apply {
            moveTo(a.x, a.y)
            lineTo(b.x, b.y)
            lineTo(c.x, c.y)
            close()
        }
        drawPath(path = path, color = color)
        drawPath(
            path = path,
            color = deep,
            style = Stroke(
                width = outlineWidth,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
            ),
        )
    }
    fun eye(x: Float, y: Float) {
        val c = pt(x, y)
        drawCircle(color = dark, radius = u * 0.052f, center = c)
        drawCircle(color = Color.White.copy(alpha = 0.85f), radius = u * 0.016f, center = pt(x - 0.016f, y - 0.018f))
    }
    fun hoof(x: Float, y: Float) {
        fillOval(x, y, 0.22f, 0.12f, deep.copy(alpha = 0.88f))
    }

    when (index) {
        0 -> { // 鼠：圆耳、尖嘴、长尾
            curve(-0.55f, 0.30f, -0.95f, 0.48f, -1.18f, 0.05f, -1.00f, -0.12f, width = 0.085f)
            fillOval(-0.28f, 0.64f, 0.34f, 0.18f)
            fillOval(0.20f, 0.64f, 0.34f, 0.18f)
            fillOval(-0.14f, 0.22f, 1.05f, 0.80f)
            fillOval(0.42f, 0.00f, 0.74f, 0.62f)
            fillOval(0.86f, 0.11f, 0.42f, 0.30f)
            fillCircle(0.26f, -0.34f, 0.25f)
            fillCircle(0.64f, -0.36f, 0.25f)
            drawCircle(color = lighten(highlight), radius = u * 0.12f, center = pt(0.24f, -0.35f))
            drawCircle(color = lighten(highlight), radius = u * 0.12f, center = pt(0.62f, -0.37f))
            eye(0.48f, -0.08f)
            fillCircle(1.02f, 0.08f, 0.05f, dark, outline = false)
            drawLine(deep, pt(0.96f, 0.12f), pt(1.18f, 0.02f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.96f, 0.15f), pt(1.17f, 0.15f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.96f, 0.18f), pt(1.15f, 0.26f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            gloss(-0.22f, 0.06f, 0.42f, 0.14f)
        }
        1 -> { // 牛：弯角、大鼻、壮实四肢
            curve(-0.78f, 0.10f, -1.02f, 0.20f, -1.10f, 0.42f, -0.98f, 0.50f, width = 0.08f)
            fillCircle(-0.96f, 0.54f, 0.08f)
            fillOval(-0.52f, 0.58f, 0.24f, 0.42f)
            fillOval(-0.26f, 0.58f, 0.24f, 0.42f)
            fillOval(0.22f, 0.58f, 0.24f, 0.42f)
            fillOval(0.47f, 0.58f, 0.24f, 0.42f)
            hoof(-0.52f, 0.79f)
            hoof(-0.26f, 0.79f)
            hoof(0.22f, 0.79f)
            hoof(0.47f, 0.79f)
            fillOval(-0.10f, 0.14f, 1.38f, 0.86f)
            fillOval(0.58f, -0.15f, 0.76f, 0.68f)
            fillOval(0.92f, 0.02f, 0.44f, 0.34f, amberLight)
            drawCircle(dark, u * 0.04f, pt(0.86f, 0.02f))
            drawCircle(dark, u * 0.04f, pt(1.00f, 0.02f))
            curve(0.47f, -0.44f, 0.38f, -0.78f, 0.60f, -0.90f, 0.80f, -0.72f, width = 0.085f, color = amberLight)
            curve(0.62f, -0.40f, 0.58f, -0.68f, 0.78f, -0.76f, 0.90f, -0.62f, width = 0.07f, color = amberLight)
            fillOval(0.27f, -0.33f, 0.26f, 0.16f)
            eye(0.72f, -0.20f)
            drawCircle(deep, u * 0.11f, pt(0.96f, 0.11f), style = Stroke(width = outlineWidth * 0.75f))
            gloss(-0.20f, 0.00f, 0.50f, 0.15f)
        }
        2 -> { // 虎：虎纹、圆耳、长尾
            curve(-0.72f, 0.14f, -1.02f, 0.08f, -1.12f, -0.20f, -0.94f, -0.40f, width = 0.09f)
            fillOval(-0.52f, 0.58f, 0.24f, 0.40f)
            fillOval(-0.24f, 0.58f, 0.24f, 0.40f)
            fillOval(0.22f, 0.58f, 0.24f, 0.40f)
            fillOval(0.45f, 0.58f, 0.24f, 0.40f)
            fillOval(-0.10f, 0.16f, 1.36f, 0.82f)
            fillCircle(0.58f, -0.12f, 0.42f)
            fillCircle(0.33f, -0.48f, 0.20f)
            fillCircle(0.80f, -0.48f, 0.20f)
            fillOval(0.84f, 0.05f, 0.38f, 0.26f, amberLight)
            fillCircle(0.98f, 0.00f, 0.055f, dark, outline = false)
            eye(0.68f, -0.18f)
            // 身体虎纹
            for (i in 0..3) {
                val x = -0.52f + i * 0.25f
                drawLine(
                    deep,
                    pt(x, -0.10f + (i % 2) * 0.06f),
                    pt(x - 0.08f, 0.30f),
                    strokeWidth = outlineWidth * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
            // 额头与脸颊虎纹
            drawLine(deep, pt(0.42f, -0.40f), pt(0.72f, -0.40f), strokeWidth = outlineWidth * 0.75f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.46f, -0.29f), pt(0.68f, -0.29f), strokeWidth = outlineWidth * 0.75f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.42f, -0.18f), pt(0.52f, -0.18f), strokeWidth = outlineWidth * 0.75f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.78f, -0.20f), pt(0.88f, -0.20f), strokeWidth = outlineWidth * 0.75f, cap = StrokeCap.Round)
            gloss(-0.16f, 0.02f, 0.46f, 0.14f)
        }
        3 -> { // 兔：长耳朵、圆尾巴、短前爪
            fillCircle(-0.78f, 0.28f, 0.20f, amberLight)
            fillOval(-0.28f, 0.66f, 0.48f, 0.20f)
            fillOval(0.28f, 0.66f, 0.30f, 0.18f)
            fillOval(-0.05f, 0.28f, 1.16f, 0.86f)
            fillCircle(0.48f, -0.10f, 0.40f)
            for (sign in listOf(-1f, 1f)) {
                fillOval(0.42f + sign * 0.24f, -0.72f, 0.23f, 0.86f)
                fillOval(0.42f + sign * 0.24f, -0.76f, 0.10f, 0.60f, highlight.copy(alpha = 0.55f), outline = false)
            }
            eye(0.58f, -0.16f)
            fillCircle(0.82f, -0.04f, 0.05f, dark, outline = false)
            drawLine(deep, pt(0.86f, 0.02f), pt(1.10f, 0.10f), strokeWidth = outlineWidth * 0.65f, cap = StrokeCap.Round)
            drawLine(deep, pt(1.06f, 0.00f), pt(1.12f, -0.08f), strokeWidth = outlineWidth * 0.65f, cap = StrokeCap.Round)
            drawLine(deep, pt(1.06f, 0.06f), pt(1.14f, 0.18f), strokeWidth = outlineWidth * 0.65f, cap = StrokeCap.Round)
            gloss(-0.18f, 0.12f, 0.42f, 0.15f)
        }
        4 -> { // 龙：S 形龙身、龙角、龙须
            val x0 = pt(-1.00f, 0.46f)
            val bodyPath = Path().apply {
                moveTo(x0.x, x0.y)
                curveSegment(this, -0.72f, -0.20f, -0.28f, -0.32f, -0.05f, 0.16f)
                curveSegment(this, 0.14f, 0.54f, 0.52f, 0.56f, 0.58f, 0.18f)
                curveSegment(this, 0.62f, -0.12f, 0.42f, -0.34f, 0.60f, -0.44f)
            }
            strokePath(bodyPath, 0.28f)
            // 背鳍
            tri(-0.62f, -0.10f, -0.48f, -0.36f, -0.38f, -0.14f, amberLight)
            tri(-0.16f, 0.12f, 0.00f, -0.12f, 0.08f, 0.20f, amberLight)
            tri(0.36f, 0.44f, 0.50f, 0.18f, 0.54f, 0.48f, amberLight)
            // 四肢与爪
            limb(-0.26f, 0.30f, -0.40f, 0.66f, width = 0.11f)
            limb(-0.40f, 0.66f, -0.54f, 0.72f, width = 0.07f)
            limb(-0.38f, 0.66f, -0.32f, 0.78f, width = 0.07f)
            limb(0.34f, 0.38f, 0.26f, 0.72f, width = 0.11f)
            limb(0.26f, 0.72f, 0.12f, 0.78f, width = 0.07f)
            limb(0.26f, 0.72f, 0.38f, 0.82f, width = 0.07f)
            // 龙头
            fillCircle(0.66f, -0.48f, 0.30f)
            fillOval(0.99f, -0.43f, 0.42f, 0.25f)
            curve(0.57f, -0.68f, 0.52f, -0.86f, 0.40f, -0.94f, 0.33f, -0.90f, width = 0.075f, color = amberLight)
            curve(0.68f, -0.66f, 0.68f, -0.86f, 0.78f, -0.94f, 0.86f, -0.88f, width = 0.075f, color = amberLight)
            curve(1.04f, -0.42f, 1.18f, -0.34f, 1.24f, -0.46f, 1.20f, -0.58f, width = 0.045f, color = amberLight)
            curve(1.04f, -0.38f, 1.18f, -0.30f, 1.24f, -0.18f, 1.16f, -0.10f, width = 0.045f, color = amberLight)
            eye(0.76f, -0.52f)
            // 龙身鳞片/高光
            repeat(4) { i ->
                val t = 0.25f + i * 0.14f
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = u * 0.055f,
                    center = Offset(
                        center.x + (-0.80f + t * 1.20f) * u,
                        center.y + (0.05f - sin(t * 4.2f) * 0.25f * wobble) * u,
                    ),
                )
            }
            gloss(-0.28f, -0.18f, 0.24f, 0.10f)
        }
        5 -> { // 蛇：盘绕蛇身、吐信
            val s0 = pt(-1.02f, 0.44f)
            val bodyPath = Path().apply {
                moveTo(s0.x, s0.y)
                curveSegment(this, -0.78f, 0.72f, -0.34f, 0.66f, -0.26f, 0.34f)
                curveSegment(this, -0.18f, 0.02f, -0.60f, -0.02f, -0.64f, 0.26f)
                curveSegment(this, -0.68f, 0.52f, -0.28f, 0.56f, -0.02f, 0.36f)
                curveSegment(this, 0.28f, 0.14f, 0.20f, -0.30f, 0.48f, -0.46f)
            }
            strokePath(bodyPath, 0.23f)
            // 背部浅色花纹
            repeat(5) { i ->
                val px = -0.78f + i * 0.24f
                val py = 0.52f - i * 0.05f
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = u * 0.05f,
                    center = pt(px, py + sin(phase * TWO_PI + i).toFloat() * 0.02f),
                )
            }
            fillOval(0.64f, -0.50f, 0.54f, 0.36f)
            eye(0.76f, -0.54f)
            fillCircle(0.84f, -0.54f, 0.032f, dark, outline = false)
            // 信子
            val tongue = Path().apply {
                val a = pt(0.90f, -0.45f)
                moveTo(a.x, a.y)
                val b = pt(1.10f, -0.38f)
                lineTo(b.x, b.y)
            }
            drawPath(
                path = tongue,
                color = accent.copy(alpha = 0.85f),
                style = Stroke(width = maxOf(1.1f, u * 0.035f), cap = StrokeCap.Round),
            )
            drawLine(
                accent.copy(alpha = 0.85f),
                pt(1.10f, -0.38f),
                pt(1.19f, -0.47f),
                strokeWidth = maxOf(1f, u * 0.03f),
                cap = StrokeCap.Round,
            )
            drawLine(
                accent.copy(alpha = 0.85f),
                pt(1.10f, -0.38f),
                pt(1.19f, -0.29f),
                strokeWidth = maxOf(1f, u * 0.03f),
                cap = StrokeCap.Round,
            )
            gloss(-0.48f, 0.08f, 0.22f, 0.10f)
        }
        6 -> { // 马：鬃毛、长腿、飘尾
            repeat(3) { i ->
                curve(
                    -0.72f, 0.06f + i * 0.05f,
                    -1.02f, 0.08f + i * 0.06f,
                    -1.16f, 0.34f + i * 0.05f,
                    -0.98f, 0.52f + i * 0.02f,
                    width = 0.075f,
                    color = if (i == 1) amberLight else amber,
                )
            }
            limb(-0.46f, 0.45f, -0.50f, 0.82f, width = 0.13f)
            limb(-0.24f, 0.45f, -0.22f, 0.80f, width = 0.13f)
            limb(0.22f, 0.45f, 0.20f, 0.82f, width = 0.13f)
            limb(0.42f, 0.45f, 0.46f, 0.80f, width = 0.13f)
            hoof(-0.50f, 0.84f)
            hoof(-0.22f, 0.82f)
            hoof(0.20f, 0.84f)
            hoof(0.46f, 0.82f)
            fillOval(-0.08f, 0.18f, 1.30f, 0.78f)
            limb(0.44f, 0.14f, 0.68f, -0.30f, width = 0.30f)
            fillOval(0.84f, -0.42f, 0.58f, 0.36f)
            fillOval(1.08f, -0.36f, 0.24f, 0.22f, amberLight)
            tri(0.68f, -0.58f, 0.72f, -0.76f, 0.80f, -0.58f, amberLight)
            tri(0.82f, -0.57f, 0.90f, -0.74f, 0.94f, -0.54f, amberLight)
            // 鬃毛
            repeat(4) { i ->
                drawLine(
                    deep,
                    pt(0.46f + i * 0.045f, -0.06f - i * 0.10f),
                    pt(0.32f + i * 0.04f, -0.30f - i * 0.08f),
                    strokeWidth = outlineWidth * 0.9f,
                    cap = StrokeCap.Round,
                )
            }
            eye(0.88f, -0.45f)
            drawCircle(dark, u * 0.032f, pt(1.14f, -0.37f))
            gloss(-0.16f, 0.02f, 0.48f, 0.15f)
        }
        7 -> { // 羊：卷角、蓬松羊毛、小胡须
            fillCircle(-0.76f, 0.20f, 0.16f, amberLight)
            limb(-0.42f, 0.55f, -0.44f, 0.78f, width = 0.11f)
            limb(-0.18f, 0.55f, -0.16f, 0.78f, width = 0.11f)
            limb(0.22f, 0.55f, 0.20f, 0.78f, width = 0.11f)
            limb(0.40f, 0.55f, 0.43f, 0.78f, width = 0.11f)
            hoof(-0.44f, 0.80f)
            hoof(-0.16f, 0.80f)
            hoof(0.20f, 0.80f)
            hoof(0.43f, 0.80f)
            fillOval(-0.08f, 0.22f, 1.25f, 0.86f)
            // 羊毛卷纹
            val curls = listOf(-0.42f to 0.06f, -0.08f to 0.02f, -0.44f to 0.38f, -0.10f to 0.42f, 0.18f to 0.22f)
            curls.forEachIndexed { i, (cx, cy) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.20f),
                    radius = u * 0.14f,
                    center = pt(cx, cy),
                    style = Stroke(width = outlineWidth * 0.55f),
                )
                drawCircle(
                    color = deep.copy(alpha = 0.35f),
                    radius = u * 0.075f,
                    center = pt(cx + 0.02f, cy + 0.01f),
                    style = Stroke(width = outlineWidth * 0.4f),
                )
            }
            fillOval(0.58f, -0.10f, 0.64f, 0.56f)
            // 卷角
            curve(0.46f, -0.34f, 0.22f, -0.64f, 0.28f, -0.92f, 0.48f, -0.78f, width = 0.09f, color = amberLight)
            curve(0.48f, -0.78f, 0.58f, -0.70f, 0.44f, -0.60f, 0.38f, -0.68f, width = 0.075f, color = amberLight)
            curve(0.72f, -0.36f, 0.72f, -0.66f, 0.86f, -0.82f, 0.90f, -0.64f, width = 0.08f, color = amberLight)
            fillOval(0.24f, -0.12f, 0.22f, 0.14f)
            eye(0.68f, -0.15f)
            fillCircle(0.82f, -0.02f, 0.04f, dark, outline = false)
            tri(0.74f, 0.18f, 0.84f, 0.18f, 0.80f, 0.36f, amberLight)
            gloss(-0.18f, 0.10f, 0.40f, 0.14f)
        }
        8 -> { // 猴：长尾、圆耳、手捧桃子
            curve(-0.48f, 0.28f, -0.82f, 0.40f, -1.12f, 0.16f, -1.02f, -0.12f, width = 0.095f)
            curve(-1.02f, -0.12f, -0.96f, -0.30f, -0.80f, -0.16f, -0.90f, 0.00f, width = 0.075f)
            fillOval(-0.22f, 0.72f, 0.30f, 0.20f)
            fillOval(0.10f, 0.72f, 0.30f, 0.20f)
            fillOval(-0.05f, 0.26f, 0.88f, 0.96f)
            limb(-0.24f, 0.08f, -0.48f, 0.30f, width = 0.11f)
            curve(0.18f, 0.08f, 0.38f, 0.02f, 0.54f, 0.14f, 0.56f, 0.26f, width = 0.10f)
            fillCircle(0.28f, -0.26f, 0.42f)
            fillCircle(-0.08f, -0.28f, 0.20f)
            fillCircle(0.65f, -0.28f, 0.20f)
            fillOval(0.34f, -0.20f, 0.52f, 0.46f, amberLight, outline = false)
            fillOval(0.34f, -0.04f, 0.34f, 0.22f, amberLight, outline = false)
            eye(0.25f, -0.26f)
            eye(0.44f, -0.26f)
            drawCircle(dark, u * 0.03f, pt(0.30f, -0.06f))
            drawCircle(dark, u * 0.03f, pt(0.39f, -0.06f))
            // 桃子
            fillCircle(0.64f, 0.30f, 0.17f, accent.copy(alpha = 0.72f))
            tri(0.60f, 0.10f, 0.70f, 0.04f, 0.70f, 0.16f, highlight.copy(alpha = 0.75f))
            gloss(-0.18f, 0.12f, 0.28f, 0.12f)
        }
        9 -> { // 鸡：鸡冠、尖喙、飘逸尾羽
            repeat(4) { i ->
                val dy = i * 0.09f
                curve(
                    -0.42f, 0.02f + dy * 0.4f,
                    -0.78f, -0.12f - dy,
                    -1.12f, -0.48f - dy * 0.3f,
                    -1.12f + i * 0.04f, 0.10f + dy,
                    width = 0.085f - i * 0.008f,
                    color = if (i % 2 == 0) amber else amberLight,
                )
            }
            limb(-0.10f, 0.56f, -0.12f, 0.82f, width = 0.085f)
            limb(0.22f, 0.56f, 0.24f, 0.82f, width = 0.085f)
            drawLine(deep, pt(-0.12f, 0.82f), pt(-0.28f, 0.88f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            drawLine(deep, pt(-0.12f, 0.82f), pt(0.02f, 0.88f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.24f, 0.82f), pt(0.10f, 0.88f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            drawLine(deep, pt(0.24f, 0.82f), pt(0.38f, 0.88f), strokeWidth = outlineWidth * 0.7f, cap = StrokeCap.Round)
            fillOval(-0.05f, 0.22f, 1.02f, 0.84f)
            fillOval(-0.12f, 0.22f, 0.58f, 0.40f, amberLight, outline = true)
            fillCircle(0.42f, -0.28f, 0.35f)
            // 鸡冠
            fillCircle(0.28f, -0.64f, 0.11f, accent.copy(alpha = 0.72f))
            fillCircle(0.42f, -0.72f, 0.12f, accent.copy(alpha = 0.72f))
            fillCircle(0.56f, -0.64f, 0.11f, accent.copy(alpha = 0.72f))
            // 喙和肉垂
            tri(0.72f, -0.34f, 0.96f, -0.27f, 0.74f, -0.20f, highlight.copy(alpha = 0.80f))
            fillOval(0.68f, -0.10f, 0.14f, 0.20f, accent.copy(alpha = 0.72f))
            eye(0.52f, -0.34f)
            gloss(-0.18f, 0.06f, 0.38f, 0.14f)
        }
        10 -> { // 狗：垂耳、卷尾、鼻吻
            curve(-0.68f, 0.12f, -0.98f, 0.04f, -1.10f, -0.24f, -0.94f, -0.40f, width = 0.095f)
            curve(-0.94f, -0.40f, -0.82f, -0.48f, -0.74f, -0.30f, -0.86f, -0.22f, width = 0.075f)
            fillOval(-0.50f, 0.58f, 0.24f, 0.38f)
            fillOval(-0.24f, 0.58f, 0.24f, 0.38f)
            fillOval(0.14f, 0.58f, 0.24f, 0.38f)
            fillOval(0.40f, 0.58f, 0.24f, 0.38f)
            fillOval(-0.12f, 0.18f, 1.24f, 0.76f)
            fillCircle(0.50f, -0.12f, 0.40f)
            fillOval(0.34f, -0.38f, 0.26f, 0.48f)
            fillOval(0.82f, 0.04f, 0.42f, 0.30f, amberLight)
            fillCircle(0.98f, -0.02f, 0.06f, dark, outline = false)
            eye(0.62f, -0.18f)
            gloss(-0.20f, 0.04f, 0.44f, 0.14f)
        }
        11 -> { // 猪：圆身、大鼻、卷尾
            curve(-0.78f, 0.06f, -1.02f, 0.02f, -1.12f, -0.22f, -0.96f, -0.30f, width = 0.09f)
            curve(-0.96f, -0.30f, -0.82f, -0.34f, -0.80f, -0.12f, -0.94f, -0.14f, width = 0.07f)
            fillOval(-0.48f, 0.62f, 0.24f, 0.30f)
            fillOval(-0.22f, 0.62f, 0.24f, 0.30f)
            fillOval(0.22f, 0.62f, 0.24f, 0.30f)
            fillOval(0.46f, 0.62f, 0.24f, 0.30f)
            fillOval(-0.10f, 0.18f, 1.40f, 0.98f)
            fillCircle(0.52f, -0.02f, 0.42f)
            tri(0.28f, -0.34f, 0.34f, -0.60f, 0.48f, -0.40f)
            tri(0.66f, -0.40f, 0.80f, -0.62f, 0.88f, -0.32f)
            fillOval(0.92f, 0.06f, 0.40f, 0.30f, amberLight)
            drawCircle(dark, u * 0.038f, pt(0.86f, 0.06f))
            drawCircle(dark, u * 0.038f, pt(0.99f, 0.06f))
            eye(0.58f, -0.14f)
            gloss(-0.20f, 0.02f, 0.50f, 0.16f)
        }
    }
}

private fun lighten(color: Color): Color =
    Color(
        red = (color.red * 0.35f + 0.65f).coerceIn(0f, 1f),
        green = (color.green * 0.35f + 0.65f).coerceIn(0f, 1f),
        blue = (color.blue * 0.35f + 0.65f).coerceIn(0f, 1f),
        alpha = 0.55f,
    )

private const val WORD_CYCLE_MS = 6800L
private const val SUGAR_DEEP_OUTLINE = 0xFF5C2E0D
private val STARDUST_WORDS = listOf("平平安安", "一帆风顺", "岁岁平安", "万事顺遂")
private val HOLO_WORDS = listOf("出入平安", "一路顺风", "好运连连", "诸事皆宜")
private val QUANTUM_WORDS = listOf("元气满满", "今天超棒", "未来可期", "心想事成")
private val STROKE_WORDS = listOf("一帆风顺", "前程似锦", "蒸蒸日上", "得偿所愿")
private val ORBIT_WORDS = listOf("心想事成", "得偿所愿", "喜乐安康", "平平安安")
private val MATRIX_WORDS = listOf("诸事皆宜", "好运连连", "顺顺利利", "一夜好眠")
private val MINIMAL_WORDS = listOf("平安顺遂", "一路平安", "好好休息", "记得开心")

private data class SugarWordBeat(
    val phrase: String,
    val t: Float,
    val enter: Float,
    val exit: Float,
    val shown: Float,
    val cycle: Int,
)

private fun sugarWordBeat(phrases: List<String>, attempt: Int): SugarWordBeat {
    val now = SystemClock.uptimeMillis()
    val cycle = (now / WORD_CYCLE_MS).toInt()
    val t = (now % WORD_CYCLE_MS).toFloat() / WORD_CYCLE_MS
    val phrase = phrases[Math.floorMod(cycle + attempt, phrases.size)]
    val enter = smooth01((t / 0.22f).coerceIn(0f, 1f))
    val exit = if (t <= 0.65f) 1f else 1f - smooth01(((t - 0.65f) / 0.25f).coerceIn(0f, 1f))
    val shown = if (t >= 0.92f) 0f else enter * exit
    return SugarWordBeat(phrase, t, enter, exit, shown, cycle)
}

private fun smooth01(value: Float): Float {
    val v = value.coerceIn(0f, 1f)
    return v * v * (3f - 2f * v)
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun wordHash01(seed: Int): Float {
    var x = seed * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    val v = (x and 0x7fffffff) % 10000
    return v / 10000f
}

private fun wordFontSize(width: Float, minSide: Float, compact: Boolean, length: Int, small: Boolean = false): Float {
    val heightFactor = when {
        small && compact -> 0.22f
        small -> 0.17f
        compact -> 0.30f
        else -> 0.24f
    }
    return minOf(width * 0.84f / length.coerceAtLeast(1), minSide * heightFactor)
}

private fun springPop(p: Float): Float {
    if (p <= 0f) return 0f
    if (p >= 1f) return 1f
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val q = p - 1f
    return (1f + c3 * q * q * q + c1 * q * q).coerceIn(0f, 1.32f)
}

private fun charEnterAt(t: Float, index: Int, stagger: Float = 0.06f, duration: Float = 0.22f): Float =
    smooth01(((t - index * stagger) / duration).coerceIn(0f, 1f))

private fun charExitAt(
    t: Float,
    index: Int,
    count: Int,
    stagger: Float = 0.045f,
    duration: Float = 0.19f,
): Float {
    val start = 0.655f + index * stagger
    return 1f - smooth01(((t - start) / duration).coerceIn(0f, 1f))
}

private class SugarGlyph(
    val path: AndroidPath,
    val width: Float,
    val height: Float,
    val contourPoints: List<Offset>,
    val totalLength: Float,
    val contourLengths: List<Float>,
) {
    /** 字形内部按糖块网格采样得到的局部坐标点，用于矩阵糖块样式。 */
    val blockPoints: List<Offset> by lazy(LazyThreadSafetyMode.NONE) {
        val out = ArrayList<Offset>()
        val halfW = width / 2f
        val halfH = height / 2f
        val shifted = AndroidPath(path)
        shifted.offset(halfW, halfH)
        val region = Region()
        val clip = Region(0, 0, (width + 4f).toInt().coerceAtLeast(1), (height + 4f).toInt().coerceAtLeast(1))
        region.setPath(shifted, clip)
        val step = (minOf(width, height) / 7f).coerceAtLeast(2f)
        var y = step / 2f
        while (y < height) {
            var x = step / 2f
            while (x < width) {
                if (region.contains(x.toInt(), y.toInt())) out.add(Offset(x - halfW, y - halfH))
                x += step
            }
            y += step
        }
        out
    }
}

private val sugarGlyphCache = LruCache<String, SugarGlyph>(128)

private fun sugarGlyph(
    char: Char,
    sizePx: Float,
    family: String,
    weight: Int,
): SugarGlyph {
    val key = "$char|${sizePx.toInt()}|$family|$weight"
    sugarGlyphCache.get(key)?.let { return it }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizePx
        typeface = Typeface.create(family, weight)
        textAlign = Paint.Align.LEFT
    }
    val raw = AndroidPath()
    paint.getTextPath(char.toString(), 0, 1, 0f, 0f, raw)
    val bounds = RectF()
    raw.computeBounds(bounds, true)
    val path = AndroidPath(raw)
    path.offset(-(bounds.left + bounds.right) / 2f, -(bounds.top + bounds.bottom) / 2f)

    val lengths = ArrayList<Float>()
    val measure = PathMeasure(path, false)
    do {
        lengths.add(measure.length)
    } while (measure.nextContour())
    val total = lengths.sum()

    val points = ArrayList<Offset>()
    if (total > 0.001f) {
        val count = 32
        val sampler = PathMeasure(path, false)
        do {
            val len = sampler.length
            if (len > 0.001f) {
                val n = maxOf(2, (count * (len / total)).toInt())
                val pos = FloatArray(2)
                for (j in 0 until n) {
                    if (sampler.getPosTan(len * (j + 0.5f) / n, pos, null)) {
                        points.add(Offset(pos[0], pos[1]))
                    }
                }
            }
        } while (sampler.nextContour())
    }
    val glyph = SugarGlyph(path, bounds.width(), bounds.height(), points, total, lengths)
    sugarGlyphCache.put(key, glyph)
    return glyph
}

private data class GlyphSlot(val glyph: SugarGlyph, val cx: Float)

private fun glyphSlots(
    phrase: String,
    centerX: Float,
    glyphSize: Float,
    family: String,
    weight: Int,
    spacing: Float = 0.07f,
): List<GlyphSlot> {
    val glyphs = phrase.map { sugarGlyph(it, glyphSize, family, weight) }
    val total = glyphs.sumOf { it.width.toDouble() }.toFloat() +
        spacing * glyphSize * (glyphs.size - 1).coerceAtLeast(0)
    var x = centerX - total / 2f
    return glyphs.map { glyph ->
        val slot = GlyphSlot(glyph, x + glyph.width / 2f)
        x += glyph.width + spacing * glyphSize
        slot
    }
}

private fun newFillPaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
}

private fun newOutlinePaint(): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeJoin = Paint.Join.ROUND
    strokeCap = Paint.Cap.ROUND
}

private fun drawSugarGlyph(
    canvas: Canvas,
    glyph: SugarGlyph,
    cx: Float,
    cy: Float,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    rotation: Float = 0f,
    skewX: Float = 0f,
    offsetX: Float = 0f,
    offsetY: Float = 0f,
    fillColor: Color?,
    fillAlpha: Float = 1f,
    fillFraction: Float = 1f,
    outlineColor: Color,
    outlineAlpha: Float = 1f,
    outlineWidth: Float,
    highlightColor: Color = Color.White,
    highlightAlpha: Float = 0f,
    glowColor: Color = Color.Transparent,
    glowAlpha: Float = 0f,
    glowWidth: Float = 0f,
    fillPaint: Paint,
    outlinePaint: Paint,
    drawOutline: Boolean = true,
    opacityScale: Float = 1f,
) {
    val scaleAlpha = opacityScale.coerceIn(0f, 1f)
    if (fillAlpha * scaleAlpha <= 0.001f && outlineAlpha * scaleAlpha <= 0.001f) return
    canvas.save()
    canvas.translate(cx + offsetX, cy + offsetY)
    if (rotation != 0f) canvas.rotate(rotation)
    if (scaleX != 1f || scaleY != 1f) canvas.scale(scaleX, scaleY)
    if (skewX != 0f) canvas.skew(skewX, 0f)
    val halfW = glyph.width / 2f
    val halfH = glyph.height / 2f

    if (glowAlpha > 0.001f && glowWidth > 0f) {
        outlinePaint.style = Paint.Style.STROKE
        outlinePaint.strokeWidth = glowWidth
        outlinePaint.color = glowColor.copy(alpha = (glowAlpha * scaleAlpha).coerceIn(0f, 1f)).toArgb()
        canvas.drawPath(glyph.path, outlinePaint)
    }

    if (fillColor != null && fillAlpha > 0.001f && fillFraction > 0.001f) {
        fillPaint.style = Paint.Style.FILL
        fillPaint.color = fillColor.copy(alpha = (fillAlpha * scaleAlpha).coerceIn(0f, 1f)).toArgb()
        val fraction = fillFraction.coerceIn(0f, 1f)
        if (fraction >= 0.999f) {
            canvas.drawPath(glyph.path, fillPaint)
        } else {
            canvas.save()
            val fillTop = halfH - glyph.height * fraction
            canvas.clipRect(-halfW - outlineWidth, fillTop, halfW + outlineWidth, halfH + outlineWidth)
            canvas.drawPath(glyph.path, fillPaint)
            canvas.restore()
            // 缓慢填充时液面高光
            fillPaint.style = Paint.Style.STROKE
            fillPaint.strokeWidth = maxOf(1.2f, outlineWidth * 0.32f)
            fillPaint.color = Color.White.copy(alpha = (0.50f * fillAlpha * scaleAlpha * fraction).coerceIn(0f, 1f)).toArgb()
            canvas.save()
            canvas.clipPath(glyph.path)
            canvas.drawLine(-halfW, fillTop, halfW, fillTop, fillPaint)
            canvas.restore()
        }
        if (highlightAlpha > 0.001f) {
            canvas.save()
            canvas.clipPath(glyph.path)
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = highlightColor.copy(alpha = (highlightAlpha * scaleAlpha).coerceIn(0f, 1f)).toArgb()
            canvas.drawOval(
                -halfW + glyph.width * 0.10f,
                -halfH + glyph.height * 0.04f,
                -halfW + glyph.width * 0.64f,
                -halfH + glyph.height * 0.34f,
                fillPaint,
            )
            canvas.drawCircle(
                -halfW + glyph.width * 0.26f,
                -halfH + glyph.height * 0.20f,
                glyph.width * 0.085f,
                fillPaint,
            )
            canvas.restore()
        }
    }

    if (drawOutline && outlineAlpha > 0.001f && outlineWidth > 0f) {
        outlinePaint.style = Paint.Style.STROKE
        outlinePaint.strokeWidth = outlineWidth
        outlinePaint.color = outlineColor.copy(alpha = (outlineAlpha * scaleAlpha).coerceIn(0f, 1f)).toArgb()
        canvas.drawPath(glyph.path, outlinePaint)
    }
    canvas.restore()
}

private fun trimmedGlyphPath(glyph: SugarGlyph, progress: Float): AndroidPath {
    val out = AndroidPath()
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.001f) return out
    if (p >= 0.999f) {
        out.set(glyph.path)
        return out
    }
    var remaining = glyph.totalLength * p
    val measure = PathMeasure(glyph.path, false)
    do {
        val len = measure.length
        if (len > 0.001f && remaining > 0.001f) {
            val take = minOf(remaining, len)
            val part = AndroidPath()
            if (measure.getSegment(0f, take, part, true)) {
                out.addPath(part)
            }
            remaining -= take
        }
    } while (remaining > 0.001f && measure.nextContour())
    return out
}

private fun glyphPointAt(glyph: SugarGlyph, progress: Float): Offset {
    val points = glyph.contourPoints
    if (points.isEmpty()) return Offset.Zero
    val idx = ((points.size - 1) * progress.coerceIn(0f, 1f)).toInt().coerceIn(0, points.size - 1)
    return points[idx]
}

private fun DrawScope.drawStardustWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(STARDUST_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val glow = if (intense) colors.caramel else colors.malt
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.96f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.05f)
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()
    val totalW = (slots.last().cx + slots.last().glyph.width / 2f) -
        (slots.first().cx - slots.first().glyph.width / 2f)

    drawCircle(
        brush = Brush.radialGradient(
            listOf(glow.copy(alpha = beat.shown * (0.12f + 0.08f * tension)), Color.Transparent),
            center = center,
            radius = totalW * 0.68f + glyphSize,
        ),
        radius = totalW * 0.68f + glyphSize,
        center = center,
    )
    drawArc(
        color = glow.copy(alpha = beat.shown * 0.20f),
        startAngle = phase * 360f,
        sweepAngle = 245f,
        useCenter = false,
        topLeft = Offset(center.x - totalW * 0.64f, center.y - glyphSize * 0.72f),
        size = Size(totalW * 1.28f, glyphSize * 1.44f),
        style = Stroke(width = (if (compact) 1f else 1.4f).dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
        color = accent.copy(alpha = beat.shown * 0.14f),
        startAngle = -phase * 280f + 120f,
        sweepAngle = 165f,
        useCenter = false,
        topLeft = Offset(center.x - totalW * 0.50f, center.y - glyphSize * 0.55f),
        size = Size(totalW * 1.00f, glyphSize * 1.10f),
        style = Stroke(width = (if (compact) 0.8f else 1.1f).dp.toPx(), cap = StrokeCap.Round),
    )

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val enterRaw = ((beat.t - idx * 0.065f) / 0.22f).coerceIn(0f, 1f)
        val enter = smooth01(enterRaw)
        val pop = springPop(enterRaw)
        val exit = charExitAt(beat.t, idx, slots.size)
        if (enter <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val visible = enter * exit
        val idle = phase * TWO_PI * 1.25f + idx * 1.37f
        val idleSin = sin(idle).toFloat()
        val bobY = idleSin * glyphSize * 0.045f
        val sx = (0.28f + 0.72f * pop) * (1f + 0.025f * idleSin)
        val sy = (0.28f + 0.72f * pop) * (1f - 0.025f * idleSin)
        val rot = (1f - enter) * (idx - (slots.size - 1) / 2f) * 18f +
            sin(phase * TWO_PI + idx * 0.9f).toFloat() * 4.5f
        val offX = (1f - enter) * (idx - (slots.size - 1) / 2f) * glyphSize * 0.08f +
            sin(idle * 0.7f).toFloat() * glyphSize * 0.02f
        val offY = (1f - enter) * (-glyphSize * 0.34f) + bobY
        val fillFraction = smooth01(((beat.t - idx * 0.065f - 0.10f) / 0.20f).coerceIn(0f, 1f))

        // 沿字形轮廓的糖晶粒子：聚拢成字、停留闪烁、消散时离开字形
        val contour = glyph.contourPoints
        if (contour.isNotEmpty()) {
            val sampleCount = if (compact) 6 else 10
            repeat(sampleCount) { p ->
                val pointIndex = ((p * contour.size / sampleCount + idx * 7 + beat.cycle * 3) % contour.size)
                val local = contour[pointIndex]
                val targetX = slot.cx + offX + local.x * sx
                val targetY = center.y + offY + local.y * sy
                val angle = wordHash01(p * 13 + idx * 31 + beat.cycle) * TWO_PI
                val spread = glyphSize * (if (compact) 0.20f else 0.30f) *
                    (1f + wordHash01(p + idx * 5) * 0.65f)
                val exitP = 1f - exit
                val px = targetX + cos(angle) * spread * ((1f - enter) + exitP * 1.45f)
                val py = targetY + sin(angle) * spread * ((1f - enter) + exitP * 1.45f) +
                    exitP * exitP * glyphSize * 0.12f
                val twinkle = 0.6f + 0.4f * sin(phase * TWO_PI * 2f + p * 1.2f + idx).toFloat()
                val alpha = visible * (0.25f + 0.55f * twinkle)
                val color = if (p % 3 == 0) glow else accent
                val radius = minSide * (if (compact) 0.0085f else 0.0042f) *
                    (0.7f + wordHash01(p * 7 + idx) * 0.8f)
                val pos = Offset(px, py)
                when (p % 4) {
                    0 -> drawFrostSparkle(
                        center = pos,
                        radius = radius * 2.5f,
                        color = color.copy(alpha = alpha),
                        strokeWidth = maxOf(1f, minSide * 0.0016f),
                    )
                    1 -> rotate(degrees = phase * 180f + idx * 32f + p * 17f, pivot = pos) {
                        drawRoundRect(
                            color = color.copy(alpha = alpha),
                            topLeft = Offset(px - radius * 1.25f, py - radius * 0.45f),
                            size = Size(radius * 2.5f, radius * 0.9f),
                            cornerRadius = CornerRadius(radius * 0.3f, radius * 0.3f),
                        )
                    }
                    else -> drawCircle(color = color.copy(alpha = alpha), radius = radius, center = pos)
                }
            }
        }

        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = sx,
            scaleY = sy,
            rotation = rot,
            offsetX = offX,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.84f * exit,
            fillFraction = fillFraction,
            outlineColor = deep,
            outlineAlpha = 0.96f * exit,
            outlineWidth = glyphSize * 0.075f,
            highlightColor = Color.White,
            highlightAlpha = 0.34f * visible,
            glowColor = glow,
            glowAlpha = 0.28f * exit,
            glowWidth = glyphSize * 0.16f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
    }
}

private fun DrawScope.drawHoloScanWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(HOLO_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val holo = Color(0xFF7DE7F0)
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.92f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.075f)
    val totalLeft = slots.first().cx - slots.first().glyph.width / 2f
    val totalRight = slots.last().cx + slots.last().glyph.width / 2f
    val totalW = totalRight - totalLeft
    val boxW = totalW + glyphSize * 0.95f
    val boxH = glyphSize * 1.72f
    val boxLeft = center.x - boxW / 2f
    val boxRight = center.x + boxW / 2f
    val boxTop = center.y - boxH / 2f
    val boxBottom = center.y + boxH / 2f
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()
    val frameAlpha = beat.shown * (if (compact) 0.46f else 0.30f)

    drawRoundRect(
        color = holo.copy(alpha = frameAlpha * 0.42f),
        topLeft = Offset(boxLeft, boxTop),
        size = Size(boxW, boxH),
        cornerRadius = CornerRadius(glyphSize * 0.12f, glyphSize * 0.12f),
        style = Stroke(width = (if (compact) 0.9f else 1.2f).dp.toPx()),
    )
    // HUD 四角支架
    val bracket = glyphSize * 0.32f
    for (x in listOf(boxLeft, boxRight)) {
        for (y in listOf(boxTop, boxBottom)) {
            val dx = if (x == boxLeft) 1f else -1f
            val dy = if (y == boxTop) 1f else -1f
            drawLine(holo.copy(alpha = frameAlpha), Offset(x, y), Offset(x + dx * bracket, y), strokeWidth = 1.8.dp.toPx())
            drawLine(holo.copy(alpha = frameAlpha), Offset(x, y), Offset(x, y + dy * bracket), strokeWidth = 1.8.dp.toPx())
        }
    }
    repeat(4) { row ->
        val y = boxTop + boxH * (row + 0.5f) / 4f
        drawLine(
            holo.copy(alpha = frameAlpha * 0.20f),
            Offset(boxLeft + glyphSize * 0.12f, y),
            Offset(boxRight - glyphSize * 0.12f, y),
            strokeWidth = 1.dp.toPx(),
        )
    }
    repeat(8) { col ->
        val x = boxLeft + boxW * (col + 0.5f) / 8f
        drawLine(
            holo.copy(alpha = frameAlpha * 0.14f + 0.02f * tension),
            Offset(x, boxTop + glyphSize * 0.12f),
            Offset(x, boxBottom - glyphSize * 0.12f),
            strokeWidth = 1.dp.toPx(),
        )
    }

    // 横向扫描光带：随逐字投影从左向右推进
    val scanP = smooth01((beat.t / 0.42f).coerceIn(0f, 1f))
    val scanX = lerpFloat(totalLeft - glyphSize * 0.25f, totalRight + glyphSize * 0.25f, scanP)
    if (beat.t < 0.68f) {
        val scanAlpha = beat.shown * 0.78f
        drawLine(
            color = holo.copy(alpha = scanAlpha * 0.28f),
            start = Offset(scanX, boxTop - glyphSize * 0.18f),
            end = Offset(scanX, boxBottom + glyphSize * 0.18f),
            strokeWidth = (if (compact) 3.2f else 5.2f).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White.copy(alpha = scanAlpha),
            start = Offset(scanX, boxTop),
            end = Offset(scanX, boxBottom),
            strokeWidth = (if (compact) 1.1f else 1.5f).dp.toPx(),
            cap = StrokeCap.Round,
        )
        repeat(if (compact) 4 else 8) { i ->
            val py = lerpFloat(boxTop, boxBottom, wordHash01(i * 9 + beat.cycle))
            drawCircle(
                color = holo.copy(alpha = scanAlpha * 0.65f),
                radius = minSide * (if (compact) 0.004f else 0.0028f) * (0.7f + (i % 3) * 0.4f),
                center = Offset(scanX + (wordHash01(i + 3) - 0.5f) * glyphSize * 0.28f, py),
            )
        }
    }

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val enterRaw = ((beat.t - idx * 0.055f) / 0.21f).coerceIn(0f, 1f)
        val enter = smooth01(enterRaw)
        val pop = springPop(smooth01(enterRaw))
        val exit = charExitAt(beat.t, idx, slots.size)
        if (enter <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val visible = enter * exit
        val flipX = maxOf(0.08f, kotlin.math.abs(cos((1f - enter) * (PI.toFloat() / 2f))))
        val scaleX = flipX * (if (enterRaw > 0.96f) pop.coerceAtMost(1.08f) else 1f)
        val scaleY = (0.88f + 0.12f * enter) * exit.coerceAtLeast(0.2f)
        val glitchBase = (1f - enter) * 0.9f + (1f - exit) * 0.65f
        val glitchIdle = 0.25f + 0.25f * sin(phase * TWO_PI * 3f + idx * 1.9f).toFloat()
        val skewX = sin(phase * TWO_PI * 3.4f + idx) * 0.07f * (glitchBase + glitchIdle * 0.35f)
        val rot = (1f - enter) * (if (idx % 2 == 0) 12f else -12f) +
            sin(phase * TWO_PI + idx * 0.8f).toFloat() * 2f
        val offX = sin(phase * TWO_PI * 4f + idx * 2.1f).toFloat() * glyphSize * 0.035f * (1f - enter + 0.25f)
        val offY = (1f - enter) * glyphSize * 0.12f +
            sin(phase * TWO_PI * 1.2f + idx * 1.3f).toFloat() * glyphSize * 0.025f
        val fillFraction = smooth01(((beat.t - idx * 0.055f - 0.08f) / 0.20f).coerceIn(0f, 1f))

        // 全息青色与焦糖色色散残影
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = scaleX,
            scaleY = scaleY,
            rotation = rot,
            offsetX = offX - glyphSize * 0.028f,
            offsetY = offY,
            fillColor = holo,
            fillAlpha = 0.22f * visible,
            fillFraction = fillFraction,
            outlineColor = holo,
            outlineAlpha = 0.30f * visible,
            outlineWidth = glyphSize * 0.05f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
            drawOutline = true,
        )
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = scaleX,
            scaleY = scaleY,
            rotation = rot,
            offsetX = offX + glyphSize * 0.028f,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.20f * visible,
            fillFraction = fillFraction,
            outlineColor = accent,
            outlineAlpha = 0.24f * visible,
            outlineWidth = glyphSize * 0.05f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
            drawOutline = true,
        )
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = scaleX,
            scaleY = scaleY,
            rotation = rot,
            skewX = skewX,
            offsetX = offX,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.72f * exit * enter,
            fillFraction = fillFraction,
            outlineColor = deep,
            outlineAlpha = 0.92f * visible,
            outlineWidth = glyphSize * 0.072f,
            highlightColor = Color.White,
            highlightAlpha = (0.24f + 0.16f * enter) * visible,
            glowColor = holo,
            glowAlpha = 0.26f * visible,
            glowWidth = glyphSize * 0.14f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
    }
}

private fun DrawScope.drawQuantumWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    breathe: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(QUANTUM_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.95f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.085f)
    val totalW = (slots.last().cx + slots.last().glyph.width / 2f) -
        (slots.first().cx - slots.first().glyph.width / 2f)
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()
    val sizeVariations = floatArrayOf(1.05f, 0.94f, 1.03f, 0.96f)
    val yVariations = floatArrayOf(-0.04f, 0.035f, -0.02f, 0.045f)

    repeat(3) { i ->
        val wave = ((phase + i * 0.31f) % 1f)
        val rx = totalW * (0.42f + 0.52f * wave)
        val ry = glyphSize * (0.42f + 0.46f * wave)
        drawOval(
            color = accent.copy(alpha = beat.shown * (1f - wave) * 0.22f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (if (compact) 1f else 1.4f).dp.toPx()),
        )
    }

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val raw = ((beat.t - idx * 0.065f) / 0.24f).coerceIn(0f, 1f)
        val focus = smooth01(raw)
        val pop = springPop(focus)
        val exit = charExitAt(beat.t, idx, slots.size)
        if (focus <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val visible = focus * exit
        val exitP = 1f - exit
        val breathWave = sin(phase * TWO_PI * 1.2f + idx * 1.25f).toFloat()
        val volume = sizeVariations[idx % sizeVariations.size]
        val enterScale = lerpFloat(1.26f, 1f, focus) * (0.72f + 0.28f * pop)
        val breathX = 1f + 0.052f * breathWave
        val breathY = 1f - 0.045f * breathWave
        val sx = volume * enterScale * breathX * (1f + exitP * 0.14f)
        val sy = volume * enterScale * breathY * (1f - exitP * 0.83f)
        val restY = yVariations[idx % yVariations.size] * glyphSize
        val offY = restY + sin(phase * TWO_PI * 0.9f + idx * 1.4f).toFloat() * glyphSize * 0.035f +
            exitP * glyphSize * 0.08f
        val rot = (1f - focus) * (if (idx % 2 == 0) -14f else 14f) +
            sin(phase * TWO_PI * 1.1f + idx * 1.1f).toFloat() * 4.5f
        val blur = (1f - focus) * glyphSize * 0.075f + exitP * glyphSize * 0.045f
        val fillFraction = smooth01(((beat.t - idx * 0.065f - 0.05f) / 0.22f).coerceIn(0f, 1f))

        // 失焦残影
        if (blur > 0.2f) {
            repeat(if (compact) 4 else 6) { g ->
                val angle = g * TWO_PI / (if (compact) 4 else 6) + phase * TWO_PI
                drawSugarGlyph(
                    canvas = canvas,
                    glyph = glyph,
                    cx = slot.cx,
                    cy = center.y,
                    scaleX = sx,
                    scaleY = sy,
                    rotation = rot,
                    offsetX = cos(angle) * blur,
                    offsetY = offY + sin(angle) * blur * 0.7f,
                    fillColor = highlight,
                    fillAlpha = 0.11f * visible,
                    fillFraction = fillFraction,
                    outlineColor = accent,
                    outlineAlpha = 0.08f * visible,
                    outlineWidth = glyphSize * 0.05f,
                    fillPaint = fillPaint,
                    outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
                )
            }
        }
        // 色散重影
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = sx,
            scaleY = sy,
            rotation = rot,
            offsetX = -glyphSize * 0.024f,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.20f * visible,
            fillFraction = fillFraction,
            outlineColor = accent,
            outlineAlpha = 0.20f * visible,
            outlineWidth = glyphSize * 0.045f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = sx,
            scaleY = sy,
            rotation = rot,
            offsetX = glyphSize * 0.026f,
            offsetY = offY - glyphSize * 0.01f,
            fillColor = Color(0xFF77D8FF),
            fillAlpha = 0.18f * visible,
            fillFraction = fillFraction,
            outlineColor = Color(0xFF77D8FF),
            outlineAlpha = 0.18f * visible,
            outlineWidth = glyphSize * 0.045f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = sx,
            scaleY = sy,
            rotation = rot,
            offsetX = 0f,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.84f * exit,
            fillFraction = fillFraction,
            outlineColor = deep,
            outlineAlpha = 0.94f * exit,
            outlineWidth = glyphSize * 0.075f,
            highlightColor = Color.White,
            highlightAlpha = (0.30f + 0.12f * breathe) * visible,
            glowColor = highlight,
            glowAlpha = 0.24f * exit,
            glowWidth = glyphSize * 0.15f,
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
    }
}

private fun DrawScope.drawFlowingStrokeWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(STROKE_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val glow = if (intense) colors.caramel else colors.malt
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val opacity = if (compact) 0.94f else 0.64f
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.96f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.095f)
    val totalW = (slots.last().cx + slots.last().glyph.width / 2f) -
        (slots.first().cx - slots.first().glyph.width / 2f)
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()

    // 背景糖丝流线
    repeat(3) { i ->
        val path = Path().apply {
            val startY = center.y + glyphSize * (0.58f + i * 0.14f)
            moveTo(center.x - totalW * 0.62f, startY)
            cubicTo(
                center.x - totalW * 0.22f,
                startY + sin(phase * TWO_PI + i * 1.2f).toFloat() * glyphSize * 0.16f,
                center.x + totalW * 0.22f,
                startY - sin(phase * TWO_PI + i * 1.5f).toFloat() * glyphSize * 0.16f,
                center.x + totalW * 0.62f,
                startY,
            )
        }
        drawPath(
            path = path,
            color = glow.copy(alpha = beat.shown * (0.10f + 0.06f * tension)),
            style = Stroke(width = (if (compact) 1f else 1.5f).dp.toPx(), cap = StrokeCap.Round),
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(glow.copy(alpha = beat.shown * (0.10f + 0.06f * tension)), Color.Transparent),
            center = center,
            radius = totalW * 0.65f + glyphSize,
        ),
        radius = totalW * 0.65f + glyphSize,
        center = center,
    )

    val restOffsets = floatArrayOf(-0.035f, 0.03f, -0.02f, 0.04f)
    val restRotations = floatArrayOf(-5f, 3.5f, -2.5f, 4.5f)

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val traceRaw = ((beat.t - idx * 0.07f) / 0.15f).coerceIn(0f, 1f)
        val traceP = smooth01(traceRaw)
        val fillFraction = smooth01(((beat.t - idx * 0.07f - 0.13f) / 0.22f).coerceIn(0f, 1f))
        val exit = charExitAt(beat.t, idx, slots.size, stagger = 0.042f, duration = 0.20f)
        if (traceRaw <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val melt = 1f - exit
        val restY = restOffsets[idx % restOffsets.size] * glyphSize
        val bob = sin(phase * TWO_PI * 1.05f + idx * 1.2f).toFloat() * glyphSize * 0.028f
        val rot = restRotations[idx % restRotations.size] +
            sin(phase * TWO_PI * 0.85f + idx * 1.1f).toFloat() * 1.9f
        val sx = 1f - melt * 0.06f + melt * melt * 0.04f
        val sy = 1f + melt * 0.28f
        val offY = restY + bob + melt * glyphSize * 0.14f
        val offX = sin(phase * TWO_PI * 0.9f + idx) * glyphSize * 0.018f
        val halfW = glyph.width / 2f
        val halfH = glyph.height / 2f

        canvas.save()
        canvas.translate(slot.cx + offX, center.y + offY)
        canvas.rotate(rot)
        canvas.scale(sx, sy)

        if (traceRaw > 0.001f && (traceRaw < 0.999f || fillFraction <= 0.001f)) {
            val trimmed = trimmedGlyphPath(glyph, traceP)
            // 外层糖浆深色描边
            outlinePaint.style = Paint.Style.STROKE
            outlinePaint.strokeWidth = glyphSize * 0.095f
            outlinePaint.color = deep.copy(alpha = 0.96f * exit * opacity).toArgb()
            canvas.drawPath(trimmed, outlinePaint)
            // 描边内侧发光
            outlinePaint.strokeWidth = glyphSize * 0.045f
            outlinePaint.color = Color.White.copy(alpha = 0.22f * exit * opacity).toArgb()
            canvas.drawPath(trimmed, outlinePaint)

            if (traceRaw < 0.999f) {
                val brush = glyphPointAt(glyph, traceP)
                fillPaint.style = Paint.Style.FILL
                fillPaint.color = Color.White.copy(alpha = 0.22f * exit * opacity).toArgb()
                canvas.drawCircle(brush.x, brush.y, glyphSize * 0.22f, fillPaint)
                fillPaint.color = Color.White.copy(alpha = 0.88f * exit * opacity).toArgb()
                canvas.drawCircle(brush.x, brush.y, glyphSize * 0.075f, fillPaint)
                fillPaint.color = glow.copy(alpha = 0.65f * exit * opacity).toArgb()
                canvas.drawCircle(brush.x, brush.y, glyphSize * 0.035f, fillPaint)
                repeat(if (compact) 3 else 5) { spark ->
                    val age = spark * 0.07f + (1f - traceP) * 0.15f
                    fillPaint.color = glow.copy(alpha = (0.48f - age * 1.2f).coerceAtLeast(0f) * exit * opacity).toArgb()
                    canvas.drawCircle(
                        brush.x - glyphSize * (0.08f + spark * 0.06f),
                        brush.y + sin(spark * 1.8f + phase * TWO_PI).toFloat() * glyphSize * 0.14f,
                        glyphSize * (0.045f - age * 0.10f).coerceAtLeast(1f),
                        fillPaint,
                    )
                }
            }
        } else if (traceRaw > 0.001f) {
            // 外框已经勾好：糖浆从底部缓慢填充
            if (fillFraction > 0.001f) {
                canvas.save()
                val fillTop = halfH - glyph.height * fillFraction
                canvas.clipRect(-halfW - glyphSize * 0.16f, fillTop, halfW + glyphSize * 0.16f, halfH + glyphSize * 0.16f)
                fillPaint.style = Paint.Style.FILL
                fillPaint.color = accent.copy(alpha = 0.90f * exit * opacity).toArgb()
                canvas.drawPath(glyph.path, fillPaint)
                fillPaint.style = Paint.Style.STROKE
                fillPaint.strokeWidth = glyphSize * 0.035f
                fillPaint.color = Color.White.copy(alpha = 0.48f * fillFraction * exit * opacity).toArgb()
                canvas.drawLine(-halfW, fillTop, halfW, fillTop, fillPaint)
                canvas.restore()
            }
            // 糖体高光
            if (fillFraction > 0.15f) {
                canvas.save()
                canvas.clipPath(glyph.path)
                fillPaint.style = Paint.Style.FILL
                fillPaint.color = Color.White.copy(alpha = 0.30f * fillFraction * exit * opacity).toArgb()
                canvas.drawOval(
                    -halfW + glyph.width * 0.10f,
                    -halfH + glyph.height * 0.04f,
                    -halfW + glyph.width * 0.62f,
                    -halfH + glyph.height * 0.34f,
                    fillPaint,
                )
                canvas.restore()
            }
            // 最后压上深色外框
            outlinePaint.style = Paint.Style.STROKE
            outlinePaint.strokeWidth = glyphSize * 0.092f
            outlinePaint.color = deep.copy(alpha = 0.96f * exit * opacity).toArgb()
            canvas.drawPath(glyph.path, outlinePaint)
        }
        canvas.restore()

        // 融化时向下滴落的糖浆
        if (melt > 0.02f) {
            val drops = if (compact) 2 else 3
            repeat(drops) { d ->
                val dx = slot.cx + offX + (d - (drops - 1) / 2f) * glyph.width * 0.32f
                val startY = center.y + offY + halfH * 0.62f
                val fall = glyphSize * (0.45f + 0.75f * wordHash01(d * 7 + idx * 13 + beat.cycle))
                val dropY = startY + melt * fall
                drawLine(
                    color = deep.copy(alpha = 0.75f * melt * opacity),
                    start = Offset(dx, startY),
                    end = Offset(dx, dropY),
                    strokeWidth = maxOf(1.4f, glyphSize * 0.035f),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = accent.copy(alpha = 0.85f * melt * opacity),
                    radius = maxOf(1.5f, glyphSize * 0.060f * (0.6f + melt * 0.4f)),
                    center = Offset(dx, dropY),
                )
            }
        }
    }
}

private fun DrawScope.drawOrbitWishWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(ORBIT_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val glow = if (intense) colors.caramel else colors.malt
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.94f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.10f)
    val totalW = (slots.last().cx + slots.last().glyph.width / 2f) -
        (slots.first().cx - slots.first().glyph.width / 2f)
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()

    // 星轨
    repeat(3) { ring ->
        val rx = totalW * (0.66f + ring * 0.16f)
        val ry = glyphSize * (0.60f + ring * 0.21f)
        drawOval(
            color = accent.copy(alpha = beat.shown * (0.14f + 0.04f * ring)),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(
                width = (if (compact) 0.9f else 1.3f).dp.toPx(),
                cap = StrokeCap.Round,
            ),
        )
        val angle = phase * TWO_PI * (if (ring % 2 == 0) 1f else -1f) + ring * 1.9f
        val dot = Offset(center.x + cos(angle) * rx, center.y + sin(angle) * ry)
        drawFrostSparkle(
            center = dot,
            radius = glyphSize * (0.11f + ring * 0.025f),
            color = glow.copy(alpha = beat.shown * 0.70f),
            strokeWidth = maxOf(1f, glyphSize * 0.018f),
        )
    }
    repeat(if (compact) 10 else 24) { i ->
        val angle = i * 2.39996f + phase * TWO_PI * 0.35f
        val dist = totalW * (0.42f + 0.42f * wordHash01(i * 5 + 1))
        val x = center.x + cos(angle) * dist
        val y = center.y + sin(angle) * dist * 0.62f
        val twinkle = 0.5f + 0.5f * sin(phase * TWO_PI * 2f + i * 1.3f).toFloat()
        drawCircle(
            color = (if (i % 3 == 0) glow else accent).copy(alpha = beat.shown * (0.16f + 0.30f * twinkle)),
            radius = minSide * (if (compact) 0.0045f else 0.0028f) * (0.7f + (i % 4) * 0.25f),
            center = Offset(x, y),
        )
    }

    // 连接糖字的糖丝
    val threadPath = Path()
    slots.forEachIndexed { idx, slot ->
        val y = center.y - glyphSize * 0.42f + sin(phase * TWO_PI + idx * 1.1f).toFloat() * glyphSize * 0.04f
        if (idx == 0) threadPath.moveTo(slot.cx, y) else {
            val prev = slots[idx - 1]
            val sag = glyphSize * (0.12f + 0.05f * sin(phase * TWO_PI + idx).toFloat())
            threadPath.cubicTo(
                (prev.cx + slot.cx) / 2f, y + sag,
                (prev.cx + slot.cx) / 2f, y + sag,
                slot.cx, y,
            )
        }
    }
    drawPath(
        path = threadPath,
        color = glow.copy(alpha = beat.shown * 0.28f),
        style = Stroke(width = (if (compact) 1f else 1.4f).dp.toPx(), cap = StrokeCap.Round),
    )

    val sizeVariations = floatArrayOf(1.03f, 0.95f, 1.04f, 0.97f)
    val restOffsets = floatArrayOf(-0.05f, 0.03f, -0.02f, 0.055f)
    val restRotations = floatArrayOf(-7f, 5f, -4f, 6f)
    val cometAngle = phase * TWO_PI * 1.4f + 0.6f

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val enterRaw = ((beat.t - idx * 0.06f) / 0.24f).coerceIn(0f, 1f)
        val enter = smooth01(enterRaw)
        val pop = springPop(enterRaw)
        val exit = charExitAt(beat.t, idx, slots.size)
        if (enter <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val visible = enter * exit
        val restY = restOffsets[idx % restOffsets.size] * glyphSize
        val bob = sin(phase * TWO_PI * 1.0f + idx * 1.45f).toFloat() * glyphSize * 0.050f
        val swing = sin(phase * TWO_PI * 1.12f + idx * 1.15f).toFloat()
        val rot = restRotations[idx % restRotations.size] + swing * 4.5f +
            (1f - enter) * (if (idx % 2 == 0) 16f else -16f)
        val volume = sizeVariations[idx % sizeVariations.size]
        val scale = (0.35f + 0.65f * pop) * volume * (0.82f + 0.18f * exit)
        val offY = restY + bob + (1f - enter) * (-glyphSize * 0.16f)
        val offX = (1f - enter) * (idx - 1.5f) * glyphSize * 0.06f
        val fillFraction = smooth01(((beat.t - idx * 0.06f - 0.05f) / 0.22f).coerceIn(0f, 1f))
        val cometDist = kotlin.math.hypot(
            (slot.cx - center.x - cos(cometAngle) * totalW * 0.72f).toDouble(),
            (center.y + offY - center.y - sin(cometAngle) * glyphSize * 0.58f).toDouble(),
        ).toFloat()
        val wake = (1f - (cometDist / (glyphSize * 1.9f)).coerceIn(0f, 1f))
        val cometBoost = if (beat.t < 0.65f) wake * wake else 0f

        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = slot.cx,
            cy = center.y,
            scaleX = scale,
            scaleY = scale,
            rotation = rot,
            offsetX = offX,
            offsetY = offY,
            fillColor = accent,
            fillAlpha = 0.84f * exit,
            fillFraction = fillFraction,
            outlineColor = deep,
            outlineAlpha = 0.96f * exit,
            outlineWidth = glyphSize * 0.075f,
            highlightColor = Color.White,
            highlightAlpha = (0.30f + 0.22f * cometBoost) * visible,
            glowColor = glow,
            glowAlpha = (0.22f + 0.18f * cometBoost) * exit,
            glowWidth = glyphSize * (0.15f + 0.06f * cometBoost),
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
        // 每个字上方的小糖晶挂点
        drawFrostSparkle(
            center = Offset(slot.cx + offX, center.y + offY - glyphSize * 0.50f),
            radius = glyphSize * 0.075f,
            color = glow.copy(alpha = visible * 0.75f),
            strokeWidth = maxOf(1f, glyphSize * 0.016f),
        )
        // 消散成星点
        val exitP = 1f - exit
        if (exitP > 0.05f) {
            val contour = glyph.contourPoints
            if (contour.isNotEmpty()) {
                repeat(if (compact) 4 else 7) { p ->
                    val local = contour[(p * 7 + idx * 5 + beat.cycle) % contour.size]
                    val starAngle = p * 1.7f + idx * 2.1f
                    val dist = glyphSize * exitP * (0.45f + wordHash01(p + idx * 9) * 0.45f)
                    val px = slot.cx + offX + local.x * scale + cos(starAngle) * dist
                    val py = center.y + offY + local.y * scale + sin(starAngle) * dist * 0.7f
                    drawFrostSparkle(
                        center = Offset(px, py),
                        radius = glyphSize * 0.055f * (0.6f + exitP * 0.5f),
                        color = (if (p % 2 == 0) glow else accent).copy(alpha = exitP * 0.78f),
                        strokeWidth = maxOf(1f, glyphSize * 0.014f),
                    )
                }
            }
        }
    }

    // 流星沿轨道绕字滑行
    val orbitX = totalW * 0.72f
    val orbitY = glyphSize * 0.60f
    val headX = center.x + cos(cometAngle) * orbitX
    val headY = center.y + sin(cometAngle) * orbitY
    for (tail in 0..7) {
        val a = cometAngle - tail * 0.055f
        val tx = center.x + cos(a) * orbitX
        val ty = center.y + sin(a) * orbitY
        val alpha = beat.shown * (1f - tail / 8f) * 0.55f
        drawLine(
            color = (if (tail < 2) Color.White else glow).copy(alpha = alpha),
            start = Offset(tx, ty),
            end = Offset(
                lerpFloat(tx, headX, 0.92f),
                lerpFloat(ty, headY, 0.92f),
            ),
            strokeWidth = (if (compact) 1f else 1.6f).dp.toPx() * (1f - tail * 0.08f),
            cap = StrokeCap.Round,
        )
    }
    drawCircle(
        color = glow.copy(alpha = beat.shown * 0.30f),
        radius = glyphSize * 0.17f,
        center = Offset(headX, headY),
    )
    drawCircle(
        color = Color.White.copy(alpha = beat.shown * 0.92f),
        radius = maxOf(2f, glyphSize * 0.052f),
        center = Offset(headX, headY),
    )
}

private fun DrawScope.drawNeonMatrixWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(MATRIX_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val glow = if (intense) colors.caramel else colors.malt
    val cyan = Color(0xFF6FE8FF)
    val magenta = Color(0xFFFF71C8)
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val opacity = if (compact) 0.94f else 0.64f
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length) * 0.90f
    val slots = glyphSlots(beat.phrase, center.x, glyphSize, "sans-serif-black", Typeface.NORMAL, 0.085f)
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()

    // 透视糖晶网格与矩阵光柱
    val horizonY = size.height * (if (compact) 0.66f else 0.62f)
    val vanishX = center.x
    val vanishY = size.height * (if (compact) 0.36f else 0.30f)
    val scroll = (SystemClock.uptimeMillis() % 2400L) / 2400f
    repeat(if (compact) 4 else 6) { i ->
        val p = ((i + scroll) / (if (compact) 4 else 6)) % 1f
        val y = horizonY + (size.height - horizonY) * p
        drawLine(
            color = accent.copy(alpha = beat.shown * (0.09f + 0.08f * p)),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = (if (compact) 0.8f else 1.1f).dp.toPx(),
        )
    }
    repeat(if (compact) 6 else 10) { i ->
        val bottomX = size.width * (i + 0.5f) / (if (compact) 6 else 10)
        drawLine(
            color = accent.copy(alpha = beat.shown * 0.075f),
            start = Offset(bottomX, size.height),
            end = Offset(vanishX, vanishY),
            strokeWidth = (if (compact) 0.7f else 1f).dp.toPx(),
        )
    }
    repeat(if (compact) 6 else 12) { i ->
        val x = size.width * ((i * 0.173f + 0.07f) % 1f)
        val fall = ((scroll * 1.3f + i * 0.21f) % 1f)
        val y0 = size.height * (0.12f + fall * 0.55f)
        val len = minSide * (if (compact) 0.10f else 0.16f)
        drawLine(
            color = (if (i % 3 == 0) glow else accent).copy(alpha = beat.shown * (0.12f + 0.10f * tension)),
            start = Offset(x, y0),
            end = Offset(x, y0 + len),
            strokeWidth = (if (compact) 1f else 1.6f).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawRoundRect(
            color = glow.copy(alpha = beat.shown * 0.22f),
            topLeft = Offset(x - glyphSize * 0.04f, y0 + len),
            size = Size(glyphSize * 0.08f, glyphSize * 0.08f),
            cornerRadius = CornerRadius(glyphSize * 0.02f, glyphSize * 0.02f),
        )
    }

    slots.forEachIndexed { idx, slot ->
        val glyph = slot.glyph
        val enterRaw = ((beat.t - idx * 0.055f) / 0.22f).coerceIn(0f, 1f)
        val enter = smooth01(enterRaw)
        val pop = springPop(enterRaw)
        val exit = charExitAt(beat.t, idx, slots.size)
        if (enter <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val idle = phase * TWO_PI * 1.1f + idx * 1.2f
        val rot = sin(phase * TWO_PI + idx * 0.8f).toFloat() * 2.5f + (1f - enter) * (idx - 1.5f) * 8f
        val bob = sin(idle).toFloat() * glyphSize * 0.028f
        val baseScale = (0.82f + 0.18f * pop) * (1f + 0.015f * sin(idle).toFloat())
        val offX = (1f - enter) * (idx - 1.5f) * glyphSize * 0.05f
        val offY = bob + (1f - enter) * (-glyphSize * 0.10f)
        val halfW = glyph.width / 2f
        val halfH = glyph.height / 2f
        val blockSize = glyphSize * (if (compact) 0.085f else 0.105f)
        val outlineAlpha = smooth01(((beat.t - idx * 0.055f) / 0.20f).coerceIn(0f, 1f)) *
            (1f - smooth01(((beat.t - (0.70f + idx * 0.03f)) / 0.20f).coerceIn(0f, 1f)))

        canvas.save()
        canvas.translate(slot.cx + offX, center.y + offY)
        canvas.rotate(rot)
        canvas.scale(baseScale, baseScale)

        // 淡淡的糖体底
        if (outlineAlpha > 0.001f) {
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = accent.copy(alpha = 0.12f * outlineAlpha * opacity).toArgb()
            canvas.drawPath(glyph.path, fillPaint)
        }

        // 糖块沿用字形内部网格采样点堆出来，逐块掉落/亮起/散开
        val blocks = glyph.blockPoints
        blocks.forEachIndexed { bIdx, bp ->
            val rowOrder = ((bp.y + halfH) / glyph.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val enterDelay = idx * 0.055f + rowOrder * 0.075f +
                wordHash01(bIdx * 7 + idx * 19 + beat.cycle) * 0.035f
            val blockEnterRaw = ((beat.t - enterDelay) / 0.15f).coerceIn(0f, 1f)
            val blockEnter = smooth01(blockEnterRaw)
            val exitDelay = 0.655f + (1f - rowOrder) * 0.055f + idx * 0.022f +
                wordHash01(bIdx * 11 + idx * 5) * 0.025f
            val blockExit = 1f - smooth01(((beat.t - exitDelay) / 0.16f).coerceIn(0f, 1f))
            val alpha = blockEnter * blockExit * opacity
            if (alpha <= 0.001f) return@forEachIndexed
            val exitP = 1f - blockExit
            val hashX = wordHash01(bIdx * 13 + idx * 3 + beat.cycle)
            val hashY = wordHash01(bIdx * 17 + idx * 7 + beat.cycle)
            val bx = bp.x + (hashX - 0.5f) * glyphSize * 0.42f * exitP
            val by = bp.y -
                (1f - blockEnter) * glyphSize * (if (compact) 0.35f else 0.48f) +
                exitP * exitP * glyphSize * 0.46f * (0.55f + hashY * 0.55f)
            val blockScale = (0.28f + 0.72f * blockEnter) * (1f - exitP * 0.32f)
            val size = blockSize * blockScale
            val color = when ((bIdx + idx) % 5) {
                0 -> cyan
                1 -> magenta
                2 -> glow
                else -> accent
            }
            fillPaint.style = Paint.Style.FILL
            fillPaint.color = color.copy(alpha = alpha * 0.90f).toArgb()
            canvas.drawRoundRect(
                bx - size * 0.5f, by - size * 0.5f,
                bx + size * 0.5f, by + size * 0.5f,
                size * 0.22f, size * 0.22f,
                fillPaint,
            )
            fillPaint.color = Color.White.copy(alpha = alpha * if ((bIdx + idx) % 3 == 0) 0.42f else 0.18f).toArgb()
            canvas.drawRoundRect(
                bx - size * 0.32f, by - size * 0.34f,
                bx + size * 0.10f, by - size * 0.10f,
                size * 0.12f, size * 0.12f,
                fillPaint,
            )
        }

        if (outlineAlpha > 0.001f) {
            outlinePaint.style = Paint.Style.STROKE
            outlinePaint.strokeWidth = glyphSize * 0.075f
            outlinePaint.color = deep.copy(alpha = 0.92f * outlineAlpha * opacity).toArgb()
            canvas.drawPath(glyph.path, outlinePaint)
            outlinePaint.strokeWidth = glyphSize * 0.025f
            outlinePaint.color = cyan.copy(alpha = 0.28f * outlineAlpha * opacity).toArgb()
            canvas.drawPath(glyph.path, outlinePaint)
        }
        canvas.restore()
    }
}

private fun DrawScope.drawMinimalWordScene(
    colors: SugarColors,
    attempt: Int,
    tension: Float,
    phase: Float,
    intense: Boolean,
    compact: Boolean,
) {
    val beat = sugarWordBeat(MINIMAL_WORDS, attempt)
    if (beat.shown <= 0.001f) return
    val accent = if (intense) colors.alert else colors.caramel
    val highlight = if (intense) colors.caramel else colors.malt
    val deep = Color(SUGAR_DEEP_OUTLINE)
    val minSide = size.minDimension
    val center = Offset(size.width * 0.5f, size.height * (if (compact) 0.46f else 0.40f))
    val glyphSize = wordFontSize(size.width, minSide, compact, beat.phrase.length, small = true) * 1.05f
    val glyphs = beat.phrase.map { sugarGlyph(it, glyphSize, "sans-serif-light", Typeface.NORMAL) }
    val enterGlobal = smooth01((beat.t / 0.30f).coerceIn(0f, 1f))
    val spacingPx = glyphSize * (lerpFloat(0.34f, 0.10f, enterGlobal) + (1f - beat.exit) * 0.05f)
    val totalW = glyphs.sumOf { it.width.toDouble() }.toFloat() + spacingPx * (glyphs.size - 1)
    val wordLeft = center.x - totalW / 2f
    val wordRight = center.x + totalW / 2f
    val canvas = drawContext.canvas.nativeCanvas
    val fillPaint = newFillPaint()
    val outlinePaint = newOutlinePaint()
    val sweepP = smooth01(((beat.t - 0.22f) / 0.34f).coerceIn(0f, 1f))
    val sweepX = lerpFloat(wordLeft - glyphSize * 0.35f, wordRight + glyphSize * 0.35f, sweepP)
    val sweepActive = beat.t in 0.20f..0.62f

    drawCircle(
        brush = Brush.radialGradient(
            listOf(highlight.copy(alpha = beat.shown * 0.07f), Color.Transparent),
            center = center,
            radius = totalW * 0.75f + glyphSize,
        ),
        radius = totalW * 0.75f + glyphSize,
        center = center,
    )

    var cursorX = wordLeft
    glyphs.forEachIndexed { idx, glyph ->
        val cx = cursorX + glyph.width / 2f
        cursorX += glyph.width + spacingPx
        val raw = ((beat.t - idx * 0.055f) / 0.20f).coerceIn(0f, 1f)
        val enter = smooth01(raw)
        val exit = charExitAt(beat.t, idx, glyphs.size, stagger = 0.04f, duration = 0.18f)
        if (enter <= 0.001f && exit <= 0.001f) return@forEachIndexed
        val visible = enter * exit
        val slideY = (1f - enter) * glyphSize * 0.32f + (1f - exit) * (idx - 1.5f) * glyphSize * 0.04f
        val bob = sin(phase * TWO_PI * 1.25f + idx * 1.15f).toFloat() * glyphSize * 0.028f
        val rot = (1f - enter) * (if (idx % 2 == 0) -4f else 4f) +
            sin(phase * TWO_PI * 1.05f + idx * 0.9f).toFloat() * 1.6f
        val scale = (0.80f + 0.20f * enter) * (1f - (1f - exit) * 0.08f)
        val fillFraction = smooth01(((beat.t - idx * 0.055f - 0.04f) / 0.19f).coerceIn(0f, 1f))
        val sweepBoost = if (sweepActive) {
            (1f - kotlin.math.abs(cx - sweepX) / (glyphSize * 0.72f)).coerceIn(0f, 1f)
        } else 0f
        drawSugarGlyph(
            canvas = canvas,
            glyph = glyph,
            cx = cx,
            cy = center.y,
            scaleX = scale,
            scaleY = scale,
            rotation = rot,
            offsetY = slideY + bob,
            fillColor = accent,
            fillAlpha = 0.84f * exit * enter,
            fillFraction = fillFraction,
            outlineColor = deep,
            outlineAlpha = 0.94f * visible,
            outlineWidth = glyphSize * 0.058f,
            highlightColor = Color.White,
            highlightAlpha = (0.28f + 0.30f * sweepBoost) * visible,
            glowColor = highlight,
            glowAlpha = (0.18f + 0.24f * sweepBoost) * exit,
            glowWidth = glyphSize * (0.10f + 0.07f * sweepBoost),
            fillPaint = fillPaint,
            outlinePaint = outlinePaint,
            opacityScale = if (compact) 0.94f else 0.64f,
        )
    }

    // 两侧展开的科幻细线、刻度与端点糖晶
    val lineY = center.y + glyphSize * 0.34f
    val gap = glyphSize * 0.52f
    val lineLen = glyphSize * (0.55f + 0.95f * enterGlobal) * beat.exit
    for (side in listOf(-1f, 1f)) {
        val startX = if (side < 0) wordLeft - gap else wordRight + gap
        val endX = startX + side * lineLen
        drawLine(
            color = accent.copy(alpha = beat.shown * 0.62f),
            start = Offset(startX, lineY),
            end = Offset(endX, lineY),
            strokeWidth = (if (compact) 1f else 1.3f).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = highlight.copy(alpha = beat.shown * 0.32f),
            start = Offset(startX, lineY - glyphSize * 0.16f),
            end = Offset(startX + side * lineLen * 0.56f, lineY - glyphSize * 0.16f),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawFrostSparkle(
            center = Offset(endX, lineY),
            radius = glyphSize * 0.11f,
            color = highlight.copy(alpha = beat.shown * 0.75f),
            strokeWidth = maxOf(1f, glyphSize * 0.018f),
        )
        repeat(3) { tick ->
            val tx = startX + side * lineLen * (tick + 1) / 4f
            drawLine(
                color = accent.copy(alpha = beat.shown * 0.28f),
                start = Offset(tx, lineY - glyphSize * 0.12f),
                end = Offset(tx, lineY + glyphSize * 0.12f),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
    drawLine(
        color = accent.copy(alpha = beat.shown * 0.15f),
        start = Offset(center.x - totalW * 0.56f, center.y - glyphSize * 0.62f),
        end = Offset(center.x + totalW * 0.56f, center.y - glyphSize * 0.62f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round,
    )
    drawLine(
        color = accent.copy(alpha = beat.shown * 0.15f),
        start = Offset(center.x - totalW * 0.42f, center.y + glyphSize * 0.62f),
        end = Offset(center.x + totalW * 0.42f, center.y + glyphSize * 0.62f),
        strokeWidth = 1.dp.toPx(),
        cap = StrokeCap.Round,
    )
    if (sweepActive) {
        val alpha = beat.shown * 0.44f * sin(sweepP * PI.toFloat()).coerceAtLeast(0f)
        drawLine(
            color = Color.White.copy(alpha = alpha),
            start = Offset(sweepX, center.y - glyphSize * 0.78f),
            end = Offset(sweepX, center.y + glyphSize * 0.78f),
            strokeWidth = (if (compact) 1.2f else 2f).dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = highlight.copy(alpha = alpha * 0.55f),
            radius = glyphSize * 0.10f,
            center = Offset(sweepX, center.y + glyphSize * 0.05f),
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
