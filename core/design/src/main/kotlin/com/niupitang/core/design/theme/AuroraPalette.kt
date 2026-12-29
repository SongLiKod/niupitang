package com.niupitang.core.design.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * 「弥散光」视觉的固定色板：烟黑底 + 虹彩描边 + 少量暖色高光。
 * 源自 9 种弥散光 UI 组件（阻尼刻度 / 蓄力发送 / 同步光环等）的统一材质。
 */
object AuroraColors {
    val Canvas = Color(0xFF07080D)
    val Ink = Color(0xFFF1F1F3)
    val InkDim = Color(0xFFAEABB6)

    val Coral = Color(0xFFFFA486)
    val Pink = Color(0xFFFA83A9)
    val Violet = Color(0xFFB2A0F6)
    val Cyan = Color(0xFF82E6FB)
    val Gold = Color(0xFFFFD78A)
    val Mint = Color(0xFF7EE0B8)

    /** 烟黑玻璃卡面：半透明，让背景的星云透出来。 */
    val GlassTop = Color(0xD91D1F2D)
    val GlassBottom = Color(0xD9101119)
    val GlassStroke = Color(0x1FFFFFFF)

    val Rainbow = listOf(Coral, Pink, Violet, Cyan, Gold)

    /** 蓄力胶囊灌入色：青蓝 → 紫 → 粉 → 暖金。 */
    val ChargeStops = listOf(
        Color(0xFF6FE3F7),
        Color(0xFF8FA8FF),
        Color(0xFFB090FF),
        Color(0xFFFF7FB4),
        Color(0xFFFFA46F),
        Color(0xFFFFD98A),
    )

    val RainbowStops: Array<Pair<Float, Color>> = arrayOf(
        0.00f to Coral,
        0.20f to Pink,
        0.42f to Violet,
        0.62f to Cyan,
        0.82f to Gold,
        1.00f to Coral,
    )

    val AlertStops: Array<Pair<Float, Color>> = arrayOf(
        0.00f to Gold,
        0.28f to Coral,
        0.55f to Color(0xFFFF6F91),
        0.82f to Pink,
        1.00f to Gold,
    )

    val ChargeStopsArray: Array<Pair<Float, Color>> = arrayOf(
        0.00f to Color(0xFF6FE3F7),
        0.24f to Color(0xFF8FA8FF),
        0.46f to Color(0xFFB090FF),
        0.64f to Color(0xFFFF7FB4),
        0.82f to Color(0xFFFFA46F),
        1.00f to Color(0xFFFFD98A),
    )

    fun sweep(alert: Boolean = false, alpha: Float = 1f): Brush = Brush.sweepGradient(
        *(if (alert) AlertStops else RainbowStops).map { it.first to it.second.copy(alpha = alpha) }.toTypedArray(),
    )

    fun linear(alpha: Float = 1f): Brush = Brush.linearGradient(
        colors = Rainbow.map { it.copy(alpha = alpha) },
    )
}
