package com.niupitang.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.AuroraColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 「蓄力发送」胶囊键：按住时键身下沉，青蓝→紫→暖金从左向右灌入，中央显示百分比；
 * 到 100% 时回缩并触发完成，提前松手回弹取消。静止时只是一枚普通的深色胶囊。
 */
@Composable
fun AuroraChargeCapsule(
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "按住完成",
    holdMillis: Int = 600,
    width: Dp = 148.dp,
    height: Dp = 54.dp,
    enabled: Boolean = true,
) {
    val progress = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val sent = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var completed by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)

    Box(
        modifier
            .size(width, height)
            .graphicsLayer {
                val sink = 1f - 0.05f * press.value - 0.035f * sent.value
                scaleX = sink
                scaleY = sink
                translationY = 1.6.dp.toPx() * press.value
            }
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.5f),
                spotColor = Color.Black.copy(alpha = 0.5f),
            )
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1D29), Color(0xFF12131C))))
            .border(
                width = 1.dp,
                brush = if (progress.value > 0.01f) {
                    Brush.horizontalGradient(*AuroraColors.ChargeStopsArray)
                } else {
                    SolidColor(Color.White.copy(alpha = 0.12f))
                },
                shape = shape,
            )
            .semantics { contentDescription = "长按 $label" }
            .pointerInput(holdMillis, enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        var fired = false
                        completed = false
                        scope.launch { sent.snapTo(0f) }
                        scope.launch { press.animateTo(1f, tween(140)) }
                        val job = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(holdMillis, easing = LinearEasing),
                            )
                            if (!fired && progress.value >= 1f) {
                                fired = true
                                completed = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                launch {
                                    sent.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 560f))
                                }
                                onComplete()
                            }
                        }
                        tryAwaitRelease()
                        if (!fired) {
                            job.cancel()
                            scope.launch { press.animateTo(0f, tween(180)) }
                            scope.launch { progress.animateTo(0f, tween(160)) }
                        } else {
                            scope.launch { press.animateTo(0f, tween(160)) }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val p = progress.value
            if (p > 0.001f) {
                val path = Path().apply {
                    addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2f)))
                }
                clipPath(path) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            *AuroraColors.ChargeStopsArray,
                            startX = 0f,
                            endX = size.width,
                        ),
                        size = Size(size.width * p, size.height),
                    )
                    // 顶部一层玻璃高光
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                            endY = size.height * 0.5f,
                        ),
                    )
                }
                // 灌入前沿的一抹亮光
                val edgeX = size.width * p
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(edgeX, size.height / 2f),
                        radius = 20.dp.toPx(),
                    ),
                    radius = 20.dp.toPx(),
                    center = Offset(edgeX, size.height / 2f),
                )
            }
        }
        val p = progress.value
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (completed) {
                Icon(
                    imageVector = SugarIcons.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .size(17.dp)
                        .graphicsLayer {
                            val s = 0.7f + 0.3f * sent.value
                            scaleX = s
                            scaleY = s
                        },
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "已完成",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )
            } else if (p > 0.04f) {
                Text(
                    text = "${(p * 100).roundToInt()}%",
                    color = Color.White,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    letterSpacing = 0.5.sp,
                )
            } else {
                Text(
                    text = label,
                    color = if (enabled) AuroraColors.Ink else AuroraColors.InkDim.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                )
            }
        }
    }
}
