package com.niupitang.feature.tasks

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.theme.LocalHoldToCompleteMillis
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.StrengthLevel
import kotlin.math.abs

@Composable
fun LevelInfoScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalSugarColors.current
    val transition = rememberInfiniteTransition(label = "level_demo")
    val tick by transition.animateFloat(
        initialValue = 0f,
        targetValue = 5.99f,
        animationSpec = infiniteRepeatable(tween(6000), RepeatMode.Restart),
        label = "attempt",
    )
    val attempt = (tick.toInt() + 1).coerceIn(1, 6)
    val stretch = when (attempt) {
        1 -> 1.0f
        2 -> 1.1f
        3 -> 1.3f
        4 -> 1.5f
        5 -> 1.8f
        else -> 2.0f
    }
    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("它会怎么烦你", onBack = onBack)
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SugarSpacing.page),
            ) {
                SugarCard(Modifier.fillMaxWidth()) {
                    Text(
                        text = if (attempt < 6) "第 $attempt 次：还在等你" else "超过每日上限：转常驻通知，静默等待",
                        style = SugarText.topTitle,
                        color = if (attempt >= 5) colors.alert else colors.ink,
                    )
                    Spacer(Modifier.height(8.dp))
                    MascotSugar(
                        stretch = stretch,
                        alertTint = attempt >= 5,
                        modifier = Modifier.fillMaxWidth().height(110.dp),
                    )
                    Text(
                        "糖被拉得越长，催办强度越高。完成、稍后、跳过今天，才能让它走。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                StrengthLevel.entries.forEach { level ->
                    LevelCard(level)
                    Spacer(Modifier.height(10.dp))
                }
                Text(
                    "硬约束：单个任务每日催办到顶后只保留常驻通知，绝不自动完成；夜间 23:30–07:00 默认只更新通知不出声。",
                    color = colors.ink2,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun LevelCard(level: StrengthLevel) {
    val colors = LocalSugarColors.current
    val holdText = TimeText.holdDuration(LocalHoldToCompleteMillis.current)
    val rows = when (level) {
        StrengthLevel.L1 -> listOf("呈现" to "静音通知，顶部留痕", "声音" to "无", "完成" to "点一下", "撤除" to "可划掉")
        StrengthLevel.L2 -> listOf("呈现" to "常驻通知 + 每 5 分钟复现", "声音" to "震动", "完成" to "点一下", "撤除" to "不可划掉")
        StrengthLevel.L3 -> listOf("呈现" to "全屏页 + 拉起目标 App", "声音" to "闹钟音渐强", "完成" to "长按 $holdText", "撤除" to "不可划掉")
        StrengthLevel.L4 -> listOf("呈现" to "不可撤销全屏 + 每次解锁复现", "声音" to "穿透勿扰（需授权）", "完成" to "长按 $holdText + 二次确认", "撤除" to "不可划掉")
    }
    SugarCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${level.name} · ${level.label}", style = SugarText.topTitle, color = colors.caramel)
                Text("每日催办上限 ${level.dailyNagLimit} 次", color = colors.ink2, fontSize = 11.sp)
            }
            MascotSugar(
                stretch = when (level) {
                    StrengthLevel.L1 -> 1f
                    StrengthLevel.L2 -> 1.1f
                    StrengthLevel.L3 -> 1.3f
                    StrengthLevel.L4 -> 1.5f
                },
                modifier = Modifier.width(74.dp).height(42.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        rows.forEach { (key, value) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                Text(key, color = colors.ink2, fontSize = 12.sp, modifier = Modifier.width(38.dp))
                Text(value, color = colors.ink, fontSize = 12.sp)
            }
        }
    }
}
