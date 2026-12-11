package com.niupitang.feature.tasks

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.LevelAdvisor
import com.niupitang.domain.engine.LevelAdvisor.Consequence
import com.niupitang.domain.engine.LevelAdvisor.Window
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.StrengthLevel

@Composable
fun LevelWizardScreen(
    onBack: () -> Unit,
    onConfirm: (StrengthLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    var step by remember { mutableIntStateOf(0) }
    var consequence by remember { mutableStateOf<Consequence?>(null) }
    var window by remember { mutableStateOf<Window?>(null) }
    var manualLevel by remember { mutableStateOf<StrengthLevel?>(null) }

    val advice = if (consequence != null && window != null) {
        LevelAdvisor.recommend(consequence!!, window!!)
    } else null
    val finalLevel = manualLevel ?: advice?.level

    fun next() {
        if (step == 0 && consequence != null) step = 1
        else if (step == 1 && window != null) step = 2
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar(
                title = "两问定档",
                onBack = { if (step > 0) step-- else onBack() },
                actions = {
                    TextButton(onClick = {
                        manualLevel = StrengthLevel.L2
                        step = 2
                    }) { Text("跳过问卷（默认粘手）", color = colors.ink2, fontSize = 12.sp) }
                },
            )
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = SugarSpacing.page)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    repeat(3) { index ->
                        Column(
                            Modifier
                                .weight(1f)
                                .height(4.dp)
                                .background(
                                    if (index <= step) colors.caramel else colors.surface2,
                                    RoundedCornerShape(2.dp),
                                ),
                        ) {}
                    }
                }
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    },
                    label = "wizard_step",
                ) { current ->
                    when (current) {
                        0 -> QuestionOne(consequence) { consequence = it }
                        1 -> QuestionTwo(window) { window = it }
                        else -> ResultStep(
                            advice = advice,
                            finalLevel = finalLevel,
                            manualLevel = manualLevel,
                            onManual = { manualLevel = it },
                            onConfirm = { finalLevel?.let(onConfirm) },
                        )
                    }
                }
            }
            if (step < 2) {
                SugarPrimaryButton(
                    text = if (step == 0) "下一问" else "看建议",
                    onClick = ::next,
                    enabled = if (step == 0) consequence != null else window != null,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun QuestionOne(value: Consequence?, onSelect: (Consequence) -> Unit) {
    val colors = LocalSugarColors.current
    Column {
        Spacer(Modifier.height(14.dp))
        Text("错过这件事的后果有多重？", style = SugarText.largeTitle, color = colors.ink)
        Text("只问两个问题，不让你在四个档位里猜。", color = colors.ink2, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        val options = listOf(
            Consequence.NONE to ("没影响" to "留个痕就行，糖霜档"),
            Consequence.FIXABLE to ("补一下就行" to "今天还补得回来，粘手档"),
            Consequence.MISS_TODAY to ("会误事（当天补不回来）" to "拉丝档"),
            Consequence.IRREVERSIBLE to ("不可挽回（健康、末班车）" to "糊住档候选"),
        )
        options.forEach { (item, labels) ->
            ChoiceCard(labels.first, labels.second, value == item) { onSelect(item) }
        }
    }
}

@Composable
private fun QuestionTwo(value: Window?, onSelect: (Window) -> Unit) {
    val colors = LocalSugarColors.current
    Column {
        Spacer(Modifier.height(14.dp))
        Text("有时间窗口吗？", style = SugarText.largeTitle, color = colors.ink)
        Text("取两问中较高的一档。", color = colors.ink2, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        ChoiceCard("随时可做", "保持当前建议", value == Window.ANYTIME) { onSelect(Window.ANYTIME) }
        ChoiceCard("今天内", "至少粘手档", value == Window.TODAY) { onSelect(Window.TODAY) }
        ChoiceCard("精确到点", "至少拉丝档", value == Window.EXACT) { onSelect(Window.EXACT) }
    }
}

@Composable
private fun ChoiceCard(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val colors = LocalSugarColors.current
    SugarCard(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = if (selected) colors.caramel else colors.ink, fontSize = 15.sp)
                Text(subtitle, color = colors.ink2, fontSize = 12.sp)
            }
            if (selected) {
                Text("已选", color = colors.caramel, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun ResultStep(
    advice: LevelAdvisor.Advice?,
    finalLevel: StrengthLevel?,
    manualLevel: StrengthLevel?,
    onManual: (StrengthLevel) -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val level = finalLevel ?: StrengthLevel.L2
    SugarCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("建议 ${level.label} 档", style = SugarText.largeTitle, color = colors.caramel)
                Text(
                    advice?.reason ?: "跳过问卷时默认落到粘手档——今天补得回来，但别让它飘走",
                    color = colors.ink2,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            }
            MascotSugar(
                stretch = StrengthPolicy.base(level).mascotStretch,
                modifier = Modifier.width(90.dp).height(64.dp),
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("不同意？自己改", color = colors.ink2, fontSize = 12.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StrengthLevel.entries.forEach { item ->
            SugarChip(item.label, level == item) { onManual(item) }
        }
    }
    Spacer(Modifier.height(18.dp))
    SugarPrimaryButton("就用 ${level.label}", onConfirm, Modifier.fillMaxWidth())
    if (manualLevel == null && advice != null) {
        Text(
            "理由：${advice.reason}",
            color = colors.ink2,
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}
