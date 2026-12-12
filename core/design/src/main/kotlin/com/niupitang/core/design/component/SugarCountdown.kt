package com.niupitang.core.design.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import java.time.Instant

/**
 * 牛皮糖倒计时：把天/时/分/秒拆成一颗颗糖块，中间用短糖丝连接。
 * 相比一整行大字，它不会在窄屏或吉祥物旁边被拆成多行。
 */
@Composable
fun SugarCountdown(
    target: Instant?,
    now: Instant,
    modifier: Modifier = Modifier,
    alertTint: Boolean = false,
) {
    val colors = LocalSugarColors.current
    val accent = if (alertTint) colors.alert else colors.caramel
    val parts = target?.let { TimeText.countdownParts(it, now) }
    val transition = rememberInfiniteTransition(label = "sugar_countdown")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "countdown_shimmer",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "countdown_pulse",
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (parts == null) {
            CountdownBlock(
                value = "--:--",
                unit = "待排期",
                accent = accent,
                pulse = pulse,
                shimmerPhase = shimmer,
            )
        } else {
            if (parts.days > 0) {
                CountdownBlock(
                    value = parts.days.toString(),
                    unit = "天",
                    accent = accent,
                    pulse = pulse,
                    shimmerPhase = shimmer,
                )
                CountdownThread(accent, pulse)
            }
            CountdownBlock(
                value = parts.hours.pad(),
                unit = if (parts.days > 0) "时" else "小时",
                accent = accent,
                pulse = pulse,
                shimmerPhase = (shimmer + 0.18f) % 1f,
            )
            CountdownThread(accent, pulse)
            CountdownBlock(
                value = parts.minutes.pad(),
                unit = "分",
                accent = accent,
                pulse = pulse,
                shimmerPhase = (shimmer + 0.36f) % 1f,
            )
            if (parts.days == 0L) {
                CountdownThread(accent, pulse)
                CountdownBlock(
                    value = parts.seconds.pad(),
                    unit = "秒",
                    accent = accent,
                    pulse = pulse,
                    shimmerPhase = (shimmer + 0.54f) % 1f,
                )
            }
        }
    }
}

@Composable
private fun RowScope.CountdownBlock(
    value: String,
    unit: String,
    accent: Color,
    pulse: Float,
    shimmerPhase: Float,
) {
    val colors = LocalSugarColors.current
    val shape = RoundedCornerShape(16.dp)
    val valueSize = when {
        value.length >= 4 -> 22.sp
        value.length == 3 -> 26.sp
        else -> 30.sp
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .height(58.dp)
            .shadow(3.dp, shape)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(colors.malt, accent, colors.caramelDeep),
                ),
            )
            .drawWithContent {
                drawContent()
                val stroke = 1.dp.toPx()
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f + pulse * 0.2f),
                    topLeft = Offset(stroke / 2f, stroke / 2f),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(16.dp.toPx() - stroke / 2f),
                    style = Stroke(width = stroke),
                )
                val band = size.width * 0.52f
                val startX = -band + (size.width + band * 2f) * shimmerPhase
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, size.height),
                    ),
                )
            },
    ) {
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = 5.dp)
                .fillMaxWidth(0.38f + pulse * 0.12f)
                .height(3.dp)
                .background(
                    Color.White.copy(alpha = 0.16f + pulse * 0.16f),
                    RoundedCornerShape(999.dp),
                ),
        )
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = value,
                color = colors.surface,
                style = SugarText.countdownSmall.copy(
                    fontSize = valueSize,
                    lineHeight = (valueSize.value + 2).sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.5).sp,
                ),
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = unit,
                color = colors.surface.copy(alpha = 0.72f),
                fontSize = 9.sp,
                lineHeight = 11.sp,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CountdownThread(accent: Color, pulse: Float) {
    Box(
        Modifier
            .width(3.dp)
            .height(28.dp)
            .background(
                accent.copy(alpha = 0.24f + pulse * 0.16f),
                RoundedCornerShape(999.dp),
            ),
    )
}

private fun Int.pad(): String = toString().padStart(2, '0')
