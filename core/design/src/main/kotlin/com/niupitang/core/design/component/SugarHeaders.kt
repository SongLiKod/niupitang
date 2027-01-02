package com.niupitang.core.design.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.StrengthLevel
import kotlin.math.min

/** iOS Large Title 手感：随列表滚动从 34sp 收缩到 20sp。 */
@Composable
fun SugarLargeTitle(
    title: String,
    scrollOffset: Int,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    val colors = LocalSugarColors.current
    val progress by animateFloatAsState(
        targetValue = (scrollOffset / 110f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 420f, dampingRatio = 1f),
        label = "large_title",
    )
    val size = 34f + (20f - 34f) * progress
    val aurora = com.niupitang.core.design.theme.LocalAuroraStyle.current
    Row(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(
                start = SugarSpacing.page,
                end = SugarSpacing.page,
                top = 6.dp + (4.dp * (1f - progress)),
                bottom = 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = colors.ink,
                style = if (aurora) {
                    SugarText.largeTitle.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        fontSize = size.sp,
                        lineHeight = (size + 8).sp,
                    )
                } else {
                    SugarText.largeTitle.copy(fontSize = size.sp, lineHeight = (size + 8).sp)
                },
            )
            if (subtitle != null && progress < 0.7f) {
                Text(
                    subtitle,
                    color = colors.ink2,
                    fontSize = if (aurora) 10.sp else 12.sp,
                    letterSpacing = if (aurora) 1.6.sp else 0.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        actions()
    }
}

@Composable
fun StrengthBadge(level: StrengthLevel, modifier: Modifier = Modifier, alertTint: Boolean = false) {
    val colors = LocalSugarColors.current
    val tint = when {
        alertTint -> colors.alert
        level == StrengthLevel.L4 -> colors.alert
        level == StrengthLevel.L3 -> colors.caramel
        level == StrengthLevel.L2 -> colors.malt
        else -> colors.ink2
    }
    Row(
        modifier
            .background(tint.copy(alpha = 0.13f), RoundedCornerShape(999.dp))
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(5.dp).background(tint, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(5.dp))
        Text(level.label, color = tint, fontSize = 11.sp)
    }
}

/** 「重要」标记：小圆点 + 文字；颜色跟随主题强调色。 */
@Composable
fun ImportantBadge(modifier: Modifier = Modifier, tint: Color = LocalSugarColors.current.caramel) {
    Row(
        modifier
            .background(tint.copy(alpha = 0.13f), RoundedCornerShape(999.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(tint, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(4.dp))
        Text("重要", color = tint, fontSize = 10.sp)
    }
}

/** 吉祥物拉伸倍率映射：L1 1.0 / L2 1.1 / L3 1.3 / L4 1.5。 */
fun mascotStretchOf(level: StrengthLevel): Float = when (level) {
    StrengthLevel.L1 -> 1.0f
    StrengthLevel.L2 -> 1.1f
    StrengthLevel.L3 -> 1.3f
    StrengthLevel.L4 -> 1.5f
}

fun clamp(value: Float, min: Float, max: Float): Float = min(maxOf(value, min), max)
