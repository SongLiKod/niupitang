package com.niupitang.core.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.niupitang.core.design.theme.AuroraColors

/**
 * 「弥散光」主题的静态底：深墨蓝渐变 + 顶部一片很淡的冷光、右下角一点暖光。
 * 不放星点、流星或漂移光斑，避免干扰提醒信息本身。
 */
@Composable
fun AuroraBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.background(AuroraColors.Canvas)) {
        Canvas(Modifier.matchParentSize()) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color(0xFF0B0C15),
                    0.45f to Color(0xFF090A12),
                    1f to Color(0xFF07080D),
                ),
            )
            // 顶部冷光：只做背景层次，不参与动画。
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color(0x268E7DF0),
                        0.5f to Color(0x0F7A6BE0),
                        1f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.5f, -size.height * 0.04f),
                    radius = size.width * 0.95f,
                ),
                radius = size.width * 0.95f,
                center = Offset(size.width * 0.5f, -size.height * 0.04f),
            )
            // 右下角一点暖色反光，和主色形成轻微冷暖对比。
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to AuroraColors.Coral.copy(alpha = 0.05f),
                        1f to Color.Transparent,
                    ),
                    center = Offset(size.width * 0.95f, size.height * 0.92f),
                    radius = size.width * 0.7f,
                ),
                radius = size.width * 0.7f,
                center = Offset(size.width * 0.95f, size.height * 0.92f),
            )
        }
        content()
    }
}
