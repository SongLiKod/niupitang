package com.niupitang.core.design.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.domain.model.TaskState

/** 列表左侧 3dp 状态竖条：焦糖待触发、朱砂催办中、竹青完成、灰色暂停。 */
@Composable
fun StateBar(state: TaskState, enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalSugarColors.current
    val color = stateColor(state, enabled, colors.caramel, colors.alert, colors.success, colors.line)
    Box(
        modifier
            .width(3.dp)
            .fillMaxHeight()
            .background(color, RoundedCornerShape(2.dp)),
    )
}

fun stateColor(
    state: TaskState,
    enabled: Boolean,
    caramel: Color,
    alert: Color,
    success: Color,
    line: Color,
): Color = when {
    !enabled -> line
    state == TaskState.AWAITING_ACK -> alert
    state == TaskState.DONE || state == TaskState.ARCHIVED -> success
    else -> caramel
}
