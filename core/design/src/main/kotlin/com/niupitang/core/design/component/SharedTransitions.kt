package com.niupitang.core.design.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * 任务卡片 -> 详情页的共享元素。
 *
 * 这层只放作用域和两个修饰符，页面仍然可以单独使用。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

val LocalNavAnimatedVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.taskCardSharedBounds(taskId: Long): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    val state = with(shared) {
        rememberSharedContentState("task-card-$taskId")
    }
    val base = this
    return with(shared) {
        base.sharedBounds(
            sharedContentState = state,
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ ->
                tween(durationMillis = 280, easing = FastOutSlowInEasing)
            },
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.taskTitleSharedElement(taskId: Long): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return this
    val visibility = LocalNavAnimatedVisibilityScope.current ?: return this
    val state = with(shared) {
        rememberSharedContentState("task-title-$taskId")
    }
    val base = this
    return with(shared) {
        base.sharedElement(
            sharedContentState = state,
            animatedVisibilityScope = visibility,
            boundsTransform = { _, _ ->
                tween(durationMillis = 280, easing = FastOutSlowInEasing)
            },
        )
    }
}
