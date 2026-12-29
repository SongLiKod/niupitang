package com.niupitang.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 弥散光主题里的基础卡面：烟黑玻璃底 + 1dp 中性细边。
 * 只在 focal 组件（如蓄力胶囊）上使用强调色，卡片本身不再使用旋转虹彩边。
 */
fun Modifier.auroraCardEdge(
    shape: Shape,
    borderColor: Color = Color.White.copy(alpha = 0.09f),
    strokeWidth: androidx.compose.ui.unit.Dp = 1.dp,
): Modifier = drawWithCache {
    val outline = shape.createOutline(size, layoutDirection, this)
    val strokePx = strokeWidth.toPx()
    onDrawWithContent {
        drawContent()
        drawOutline(
            outline = outline,
            color = borderColor,
            style = Stroke(width = strokePx),
        )
    }
}

@Composable
fun AuroraGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    borderColor: Color = Color.White.copy(alpha = 0.09f),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.35f),
            )
            .auroraCardEdge(shape = shape, borderColor = borderColor)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF181A25),
                    0.55f to Color(0xFF12141C),
                    1f to Color(0xFF0E0F16),
                ),
            ),
    ) {
        // 卡面顶部一层很淡的反光，只做材质层次。
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.055f),
                        0.35f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/** 细分割线：中间略亮，两端透明。 */
@Composable
fun AuroraHairline(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.10f), Color.Transparent),
            ),
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 1f,
        )
    }
}
