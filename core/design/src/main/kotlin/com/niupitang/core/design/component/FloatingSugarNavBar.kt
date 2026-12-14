package com.niupitang.core.design.component

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.theme.LocalSugarColors

data class NavItem(val icon: ImageVector, val label: String)

/** 胶囊悬浮导航：62dp、圆角 31dp、糖滴选中态、下滚收起为 48dp。 */
@Composable
fun FloatingSugarNavBar(
    items: List<NavItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    collapsed: Boolean = false,
) {
    val colors = LocalSugarColors.current
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val height by animateFloatAsState(
        targetValue = if (collapsed) 48f else 62f,
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.8f),
        label = "nav_height",
    )
    AnimatedVisibility(
        visible = !hidden,
        enter = slideInVertically(
            animationSpec = tween(200, easing = FastOutSlowInEasing),
        ) { it / 6 } + fadeIn(tween(200, easing = FastOutSlowInEasing)),
        exit = slideOutVertically(
            animationSpec = tween(180, easing = FastOutSlowInEasing),
        ) { it / 6 } + fadeOut(tween(160, easing = FastOutSlowInEasing)),
        modifier = modifier,
    ) {
        val alpha = if (Build.VERSION.SDK_INT < 31) 0.92f else 0.80f
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp + navBottom)
                .height(height.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = RoundedCornerShape(31.dp),
                    ambientColor = colors.shadow.copy(alpha = 0.12f),
                    spotColor = colors.shadow.copy(alpha = 0.12f),
                )
                .clip(RoundedCornerShape(31.dp))
                .background(colors.surface.copy(alpha = alpha))
                .border(1.dp, Color.White.copy(alpha = 0.40f), RoundedCornerShape(31.dp))
                .animateContentSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                NavSlot(
                    item = item,
                    selected = index == selected,
                    onClick = { onSelect(index) },
                    modifier = Modifier.weight(1f),
                    collapsed = collapsed,
                )
            }
        }
    }
}

@Composable
private fun NavSlot(
    item: NavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    collapsed: Boolean,
) {
    val colors = LocalSugarColors.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.35f else 1f,
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.55f),
        label = "nav_drop",
    )
    val lift by animateFloatAsState(
        targetValue = if (selected) -2f else 0f,
        animationSpec = spring(stiffness = 320f, dampingRatio = 0.7f),
        label = "nav_lift",
    )
    Column(
        modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = item.label,
            tint = if (selected) colors.caramel else colors.ink2,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = lift
                },
        )
        Box(
            Modifier
                .padding(top = 3.dp)
                .size(4.dp)
                .background(
                    if (selected) colors.caramel else Color.Transparent,
                    RoundedCornerShape(2.dp),
                ),
        )
        if (!collapsed) {
            Text(
                text = item.label,
                color = if (selected) colors.caramel else colors.ink2,
                fontSize = 9.sp,
                lineHeight = 10.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
