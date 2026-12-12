package com.niupitang.core.design.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * 很轻的呼吸值，供边框、圆点外圈这类小面积高光使用。
 * 读取 State 时尽量放在 draw 阶段，避免整块内容每帧重组。
 */
@Composable
fun rememberSugarBreath(
    active: Boolean = true,
    durationMillis: Int = 2200,
    label: String = "sugar_breath",
): State<Float> {
    val idle = remember { mutableStateOf(0f) }
    if (!active) return idle
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "${label}_value",
    )
}

/** 单向缓慢流光，适合分隔线、卡片边缘这类长条元素。 */
@Composable
fun rememberSugarShimmer(
    durationMillis: Int = 4200,
    label: String = "sugar_shimmer",
): State<Float> {
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "${label}_value",
    )
}
