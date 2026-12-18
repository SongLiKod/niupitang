package com.niupitang.feature.settings

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.alarm.AlarmTensionBar
import com.niupitang.core.design.alarm.AlarmVisualScene
import com.niupitang.core.design.alarm.description
import com.niupitang.core.design.alarm.displayName
import com.niupitang.core.design.alarm.recommended
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.AlarmVisualStyle
import kotlinx.coroutines.delay

@Composable
fun AlarmStyleScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AlarmStyleViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selected = settings.alarmVisualStyle
    val colors = LocalSugarColors.current
    var previewStyle by remember { mutableStateOf<AlarmVisualStyle?>(null) }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("全屏提醒动画", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    SugarCard(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page),
                    ) {
                        Text(
                            "选一种提醒页",
                            style = SugarText.topTitle.copy(fontSize = 17.sp),
                            color = colors.ink,
                        )
                        Text(
                            "动画只影响全屏提醒页，不改变闹钟、声音和后台唤醒。" +
                                "点卡片立即生效；「全屏预览」可以看完整效果。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                item { SugarSectionTitle("方案") }
                val rows = AlarmVisualStyle.entries.chunked(2)
                items(rows.size) { index ->
                    val row = rows[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page)
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { style ->
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                AlarmStyleCard(
                                    style = style,
                                    selected = selected == style,
                                    onSelect = { viewModel.select(style) },
                                    onPreview = { previewStyle = style },
                                )
                            }
                        }
                        if (row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                item {
                    Text(
                        "当前选择：${selected.displayName}。设置只保存在本机，下一次提醒直接使用。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    )
                }
            }
        }
    }

    previewStyle?.let { style ->
        AlarmStylePreviewDialog(style = style, onDismiss = { previewStyle = null })
    }
}

@Composable
private fun AlarmStyleCard(
    style: AlarmVisualStyle,
    selected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (selected) {
                    Modifier.border(2.dp, colors.caramel, RoundedCornerShape(20.dp))
                } else {
                    Modifier
                },
            )
            .padding(if (selected) 2.dp else 0.dp),
    ) {
        SugarCard(
            Modifier.fillMaxWidth().clickable(onClick = onSelect),
            contentPadding = PaddingValues(10.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(126.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                AlarmVisualScene(
                    style = style,
                    attempt = 3,
                    tension = 0.68f,
                    alertTint = false,
                    compact = true,
                    preview = true,
                    modifier = Modifier.fillMaxSize(),
                )
                if (selected) {
                    Text(
                        "使用中",
                        color = colors.surface,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .background(colors.caramel, RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (style.recommended) {
                    Text(
                        "推荐",
                        color = colors.caramel,
                        fontSize = 9.sp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .background(colors.surface.copy(alpha = 0.82f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, colors.surface.copy(alpha = 0.94f)),
                            ),
                        )
                        .padding(8.dp),
                ) {
                    Column {
                        Text(
                            style.displayName,
                            color = colors.ink,
                            style = SugarText.topTitle.copy(fontSize = 13.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            style.description,
                            color = colors.ink2,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (selected) "使用中" else "点卡片使用",
                    color = if (selected) colors.caramel else colors.ink2,
                    fontSize = 11.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onPreview,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                ) {
                    Text("预览", color = colors.caramel, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun AlarmStylePreviewDialog(
    style: AlarmVisualStyle,
    onDismiss: () -> Unit,
) {
    val colors = LocalSugarColors.current
    var celebrating by remember { mutableStateOf(false) }
    val transition = rememberInfiniteTransition(label = "style_preview_tension")
    val tension by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(4800, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "tension",
    )
    LaunchedEffect(celebrating) {
        if (celebrating) {
            delay(1000)
            celebrating = false
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().background(colors.bg)) {
            AlarmVisualScene(
                style = style,
                attempt = 3,
                tension = tension,
                alertTint = false,
                celebrating = celebrating,
                modifier = Modifier.fillMaxSize(),
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text("第 3 次 · 我还在", color = colors.ink2, fontSize = 13.sp)
                    Spacer(Modifier.weight(0.42f))
                    Text(
                        "09:30 吃药",
                        color = colors.ink,
                        style = SugarText.largeTitle.copy(fontSize = 36.sp, lineHeight = 44.sp),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "吃完点完成；不点我会一直催",
                        color = colors.ink2,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "糖丝张力",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "${(tension * 100).toInt()}%",
                            color = colors.caramel,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    AlarmTensionBar(
                        tension = tension,
                        alertTint = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "下一次催办 00:42",
                        color = colors.ink2,
                        style = SugarText.mono.copy(fontSize = 13.sp),
                    )
                    Spacer(Modifier.weight(0.58f))
                    HoldToComplete(
                        onComplete = { if (!celebrating) celebrating = true },
                        label = if (celebrating) "糖化了…" else "按住糖块完成",
                        size = 132.dp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        TextButton(onClick = {}) {
                            Text("稍后 10 分钟", color = colors.caramel)
                        }
                        TextButton(onClick = {}) {
                            Text("跳过今天", color = colors.ink2)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "预览页按钮仅演示，不会真的操作任务",
                        color = colors.ink2,
                        fontSize = 10.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 8.dp, end = 8.dp),
                ) {
                    Text("关闭预览", color = colors.ink2, fontSize = 12.sp)
                }
            }
        }
    }
}
