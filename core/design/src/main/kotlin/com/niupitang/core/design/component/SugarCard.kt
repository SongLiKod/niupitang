package com.niupitang.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors

/** 撕角卡片：右上角斜切缺口 + 折痕，是全局卡片的统一特征。 */
@Composable
fun SugarCard(
    modifier: Modifier = Modifier,
    contentPadding: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalSugarColors.current
    val shape = RoundedCornerShape(18.dp)
    val tear = 18.dp
    Box(
        modifier
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = colors.shadow.copy(alpha = 0.08f),
                spotColor = colors.shadow.copy(alpha = 0.08f),
            )
            .clip(shape)
            .background(colors.surface)
            .drawWithContent {
                drawContent()
                val s = tear.toPx()
                val path = Path().apply {
                    moveTo(size.width - s, 0f)
                    lineTo(size.width, s)
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(path, colors.bg)
                drawLine(
                    color = colors.line,
                    start = Offset(size.width - s, 0f),
                    end = Offset(size.width, s),
                    strokeWidth = 1.dp.toPx(),
                )
            }
    ) {
        Column(Modifier.padding(contentPadding), content = content)
    }
}
