package com.niupitang.feature.fullscreenstyle

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.alarm.ALARM_CELEBRATION_HOLD_MILLIS
import com.niupitang.core.design.alarm.AlarmFullscreenContent
import com.niupitang.core.design.alarm.AlarmVisualScene
import com.niupitang.core.design.alarm.ReminderBackgroundHost
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.BackgroundScaleMode
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleCategory
import com.niupitang.domain.model.builtInStyleIds
import com.niupitang.domain.model.catalogName
import com.niupitang.domain.model.hasBuiltInStyles
import com.niupitang.domain.model.isEnabled
import kotlinx.coroutines.delay
import android.widget.Toast

private enum class StyleFilter(val label: String) {
    ALL("全部"),
    BUILT_IN("内置"),
    CUSTOM("自定义"),
    SUGAR("糖主题动画"),
    ZODIAC("生肖糖人"),
    WORD("吉利字"),
    IMAGE("图片背景"),
    VIDEO("视频背景"),
    WEB("网页背景"),
    DOUYIN("抖音导入"),
}

private fun StyleFilter.matches(style: ReminderStyle): Boolean = when (this) {
    StyleFilter.ALL -> true
    StyleFilter.BUILT_IN -> style.isBuiltIn
    StyleFilter.CUSTOM -> !style.isBuiltIn
    StyleFilter.SUGAR -> style.category == ReminderStyleCategory.SUGAR_ANIMATION
    StyleFilter.ZODIAC -> style.category == ReminderStyleCategory.ZODIAC_SUGAR
    StyleFilter.WORD -> style.category == ReminderStyleCategory.LUCKY_WORD
    StyleFilter.IMAGE -> style.category == ReminderStyleCategory.CUSTOM_IMAGE
    StyleFilter.VIDEO -> style.category == ReminderStyleCategory.CUSTOM_VIDEO
    StyleFilter.WEB -> style.category == ReminderStyleCategory.CUSTOM_WEB
    StyleFilter.DOUYIN -> style.category == ReminderStyleCategory.CUSTOM_DOUYIN
}

@Composable
fun FullscreenStyleScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FullscreenStyleViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var previewStyle by remember { mutableStateOf<ReminderStyle?>(null) }
    var deleteTarget by remember { mutableStateOf<ReminderStyle?>(null) }
    var filter by remember { mutableStateOf(StyleFilter.ALL) }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is FullscreenStyleEffect.Toast ->
                    Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    BackHandler(enabled = state.editor != null) {
        viewModel.closeEditor()
    }

    val editor = state.editor
    if (editor != null) {
        StyleEditorScreen(
            draft = editor,
            state = state,
            fallbackBuiltIn = state.settings.alarmVisualStyle,
            onBack = viewModel::closeEditor,
            onName = viewModel::updateName,
            onDescription = viewModel::updateDescription,
            onPickImage = viewModel::importImage,
            onPickVideo = viewModel::importVideo,
            onWebUrl = viewModel::setWebUrl,
            onImportDouyin = viewModel::importDouyin,
            onScaleMode = viewModel::updateScaleMode,
            onMuted = viewModel::updateMuted,
            onLoop = viewModel::updateLoop,
            onOverlayAlpha = viewModel::updateOverlayAlpha,
            onBlurRadius = viewModel::updateBlurRadius,
            onSave = viewModel::saveDraft,
            modifier = modifier,
        )
    } else {
        val selected = state.selectedStyle
        val groups = state.styles
            .filter { filter.matches(it) }
            .groupBy { it.category }
            .toList()
            .sortedBy { it.first.ordinal }

        SugarPageBackground(modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                SugarTopBar("全屏提醒样式", onBack = onBack)
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        SugarCard(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SugarSpacing.page),
                        ) {
                            Text("样式中心", style = SugarText.topTitle.copy(fontSize = 17.sp), color = LocalSugarColors.current.ink)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "内置动画与自定义背景统一管理。自定义只改变全屏背景，" +
                                    "任务文字、静音/稍后按钮和圆形完成按钮保持固定。",
                                color = LocalSugarColors.current.ink2,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "当前使用：${selected.name}",
                                color = LocalSugarColors.current.caramel,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            SugarPrimaryButton(
                                text = "＋ 新建自定义样式",
                                onClick = viewModel::startNewDraft,
                                modifier = Modifier.fillMaxWidth(),
                                icon = SugarIcons.Add,
                            )
                        }
                    }
                    item {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = SugarSpacing.page),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StyleFilter.entries.forEach { item ->
                                SugarChip(item.label, filter == item) { filter = item }
                            }
                        }
                    }
                    if (groups.isEmpty()) {
                        item {
                            SugarCard(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = SugarSpacing.page),
                            ) {
                                Text(
                                    if (filter == StyleFilter.CUSTOM) "还没有自定义样式，点上方按钮导入图片、视频、网页或抖音链接。"
                                    else "这个分类还没有样式。",
                                    color = LocalSugarColors.current.ink2,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                )
                            }
                        }
                    }
                    groups.forEach { (category, styles) ->
                        item(key = "header_${filter.name}_${category.name}") {
                            val colors = LocalSugarColors.current
                            if (category.hasBuiltInStyles) {
                                val builtInIds = category.builtInStyleIds()
                                val enabledCount = builtInIds.count { it !in state.settings.disabledBuiltInStyleIds }
                                val allDisabled = enabledCount == 0
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = SugarSpacing.page, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            category.label,
                                            style = SugarText.topTitle.copy(fontSize = 17.sp),
                                            color = colors.ink,
                                        )
                                        Text(
                                            "已开启 $enabledCount/${builtInIds.size}",
                                            color = colors.ink2,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    Text(
                                        text = if (allDisabled) "开启本组" else "关闭本组",
                                        color = if (allDisabled) colors.caramel else colors.ink2,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable { viewModel.toggleBuiltInCategory(category) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                    )
                                }
                            } else {
                                SugarSectionTitle("${category.label} · ${styles.size}")
                            }
                        }
                        val rows = styles.chunked(2)
                        items(rows.size, key = { index ->
                            "row_${filter.name}_${category.name}_${rows[index].joinToString("_") { it.id }}"
                        }) { index ->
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
                                        FullscreenStyleCard(
                                            style = style,
                                            selected = style.id == selected.id,
                                            enabled = style.isEnabled(state.settings),
                                            fallbackBuiltIn = state.settings.alarmVisualStyle,
                                            onSelect = { viewModel.selectStyle(style) },
                                            onPreview = { previewStyle = style },
                                            onEdit = { viewModel.startEdit(style) },
                                            onDelete = { deleteTarget = style },
                                            onDuplicate = { viewModel.duplicateBuiltIn(style) },
                                            onToggleEnabled = { viewModel.toggleBuiltInStyle(style) },
                                        )
                                    }
                                }
                                if (row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewStyle?.let { style ->
        StyleFullscreenPreviewDialog(
            reminderStyle = style,
            fallbackBuiltIn = state.settings.alarmVisualStyle,
            ackMode = AckMode.TAP,
            onDismiss = { previewStyle = null },
        )
    }

    deleteTarget?.let { target ->
        SugarConfirmDialog(
            title = "删除自定义样式？",
            message = "会同时清理本机保存的背景文件；如果正在使用，会回退到内置样式「${state.settings.alarmVisualStyle.catalogName}」。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                viewModel.deleteStyle(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun FullscreenStyleCard(
    style: ReminderStyle,
    selected: Boolean,
    enabled: Boolean,
    fallbackBuiltIn: AlarmVisualStyle,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onToggleEnabled: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(2.dp, colors.caramel, RoundedCornerShape(20.dp))
                else Modifier,
            )
            .padding(if (selected) 2.dp else 0.dp),
    ) {
        SugarCard(
            Modifier.fillMaxWidth().clickable(onClick = onSelect),
            contentPadding = PaddingValues(9.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .clip(RoundedCornerShape(12.dp)),
            ) {
                val builtIn = style.builtInStyle
                if (builtIn != null && style.backgroundType == ReminderBackgroundType.BUILT_IN) {
                    AlarmVisualScene(
                        style = builtIn,
                        attempt = 3,
                        tension = 0.68f,
                        alertTint = false,
                        compact = true,
                        preview = true,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    ReminderBackgroundHost(
                        style = style,
                        compact = true,
                        fallback = {
                            AlarmVisualScene(
                                style = fallbackBuiltIn,
                                attempt = 3,
                                tension = 0.68f,
                                alertTint = false,
                                compact = true,
                                preview = true,
                                modifier = Modifier.fillMaxSize(),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    val scrim = style.overlayAlpha.coerceIn(0f, 0.85f)
                    if (scrim > 0f) {
                        Box(Modifier.fillMaxSize().background(colors.bg.copy(alpha = scrim)))
                    }
                }
                if (!enabled) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(colors.bg.copy(alpha = 0.55f)),
                    )
                }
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
                Text(
                    when {
                        !style.isBuiltIn -> "自定义"
                        !enabled -> "内置 · 已关闭"
                        else -> "内置"
                    },
                    color = if (enabled) colors.ink else colors.ink2,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .background(colors.surface.copy(alpha = 0.86f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, colors.surface.copy(alpha = 0.94f)),
                            ),
                        )
                        .padding(7.dp),
                ) {
                    Column {
                        Text(
                            style.name,
                            color = colors.ink,
                            style = SugarText.topTitle.copy(fontSize = 12.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            style.description.ifBlank { customTypeLabel(style) },
                            color = colors.ink2,
                            fontSize = 9.sp,
                            lineHeight = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selected) {
                    Text(
                        "使用中",
                        color = colors.caramel,
                        fontSize = 10.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                StyleCardAction("预览", colors.caramel, onPreview)
                if (style.editable) {
                    StyleCardAction("编辑", colors.ink2, onEdit)
                    StyleCardAction("删除", colors.alert, onDelete)
                } else {
                    StyleCardAction(
                        label = if (enabled) "关闭" else "开启",
                        color = if (enabled) colors.ink2 else colors.caramel,
                        onClick = onToggleEnabled,
                    )
                    StyleCardAction("复制", colors.ink2, onDuplicate)
                }
            }
        }
    }
}

@Composable
private fun StyleCardAction(label: String, color: Color, onClick: () -> Unit) {
    Text(
        text = label,
        color = color,
        fontSize = 10.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 7.dp),
    )
}

private fun customTypeLabel(style: ReminderStyle): String = when (style.backgroundType) {
    ReminderBackgroundType.BUILT_IN -> "内置动画副本"
    ReminderBackgroundType.IMAGE -> if (style.imagePaths.size > 1) "图文轮播背景" else "图片背景"
    ReminderBackgroundType.VIDEO -> "视频背景"
    ReminderBackgroundType.WEB -> "网页背景"
}

@Composable
internal fun StyleFullscreenPreviewDialog(
    reminderStyle: ReminderStyle,
    fallbackBuiltIn: AlarmVisualStyle,
    ackMode: AckMode,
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
            delay(ALARM_CELEBRATION_HOLD_MILLIS)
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
            AlarmFullscreenContent(
                style = fallbackBuiltIn,
                reminderStyle = reminderStyle,
                attempt = 3,
                tension = tension,
                alertTint = false,
                celebrating = celebrating,
                ackMode = ackMode,
                title = "09:30 吃药",
                note = "吃完点完成；不点我会一直催",
                nextNagText = "下一次催办 00:42",
                snoozeMinutes = 10,
                appLabel = null,
                onComplete = { if (!celebrating) celebrating = true },
                onSnooze = {},
                onSkip = {},
                onGiveUp = {},
                onLaunchApp = {},
                modifier = Modifier.fillMaxSize(),
            )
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
