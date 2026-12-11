package com.niupitang.core.design.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.drawWithCache
import kotlin.random.Random

/** 全局 2% 纸感颗粒，静态生成一次，不参与重组。 */
fun Modifier.sugarNoise(color: Color, alpha: Float = 0.02f): Modifier = drawWithCache {
    val random = Random(20261211)
    val path = Path()
    val count = (size.width * size.height / 2400f).toInt().coerceIn(80, 1200)
    repeat(count) {
        val x = random.nextFloat() * size.width
        val y = random.nextFloat() * size.height
        path.addOval(Rect(Offset(x, y), 0.7f))
    }
    onDrawBehind {
        drawPath(path, color = color.copy(alpha = alpha))
    }
}
