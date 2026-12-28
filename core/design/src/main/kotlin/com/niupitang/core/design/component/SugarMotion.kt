package com.niupitang.core.design.component

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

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

/**
 * 省电模式、系统「减少动态」或页面不在前台时返回 false，氛围动画应停在静态状态。
 * 用于背景星云、虹彩描边等全局无限动画。
 */
@Composable
fun rememberSugarMotionEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun currentEnabled(): Boolean {
        if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            return false
        }
        if (context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true) {
            return false
        }
        val resolver = context.contentResolver
        val scales = listOf(
            Settings.Global.ANIMATOR_DURATION_SCALE,
            Settings.Global.TRANSITION_ANIMATION_SCALE,
            Settings.Global.WINDOW_ANIMATION_SCALE,
        )
        if (scales.any { Settings.Global.getFloat(resolver, it, 1f) == 0f }) {
            return false
        }
        return true
    }

    var enabled by remember { mutableStateOf(currentEnabled()) }
    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ -> enabled = currentEnabled() }
        lifecycleOwner.lifecycle.addObserver(observer)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                enabled = currentEnabled()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    return enabled
}
