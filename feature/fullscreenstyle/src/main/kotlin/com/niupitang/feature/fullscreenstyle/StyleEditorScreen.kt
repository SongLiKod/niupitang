package com.niupitang.feature.fullscreenstyle

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.alarm.AlarmVisualScene
import com.niupitang.core.design.alarm.ReminderBackgroundHost
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarTextField
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.BackgroundScaleMode
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyleCategory

@Composable
internal fun StyleEditorScreen(
    draft: StyleEditorDraft,
    state: FullscreenStyleUiState,
    fallbackBuiltIn: AlarmVisualStyle,
    onBack: () -> Unit,
    onName: (String) -> Unit,
    onDescription: (String) -> Unit,
    onPickImage: (Uri) -> Unit,
    onPickVideo: (Uri) -> Unit,
    onWebUrl: (String) -> Boolean,
    onImportDouyin: (String, (Boolean) -> Unit) -> Unit,
    onScaleMode: (BackgroundScaleMode) -> Unit,
    onMuted: (Boolean) -> Unit,
    onLoop: (Boolean) -> Unit,
    onOverlayAlpha: (Float) -> Unit,
    onBlurRadius: (Float) -> Unit,
    onSave: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    var fullPreview by remember { mutableStateOf(false) }
    var showWebDialog by remember { mutableStateOf(false) }
    var webInput by remember { mutableStateOf("") }
    var showDouyinDialog by remember { mutableStateOf(false) }
    var douyinText by remember { mutableStateOf("") }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickImage(uri)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickVideo(uri)
    }

    val previewStyle = draft.toPreviewStyle()
    val isBuiltInCopy = draft.backgroundType == ReminderBackgroundType.BUILT_IN && draft.builtInStyle != null
    val isDouyin = draft.category == ReminderStyleCategory.CUSTOM_DOUYIN

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar(
                title = if (draft.name.isBlank()) "新建自定义样式" else "编辑 · ${draft.name}",
                onBack = onBack,
            )
            LazyColumn(
                contentPadding = PaddingValues(bottom = 54.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page)
                            .height(228.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surface2),
                    ) {
                        when {
                            isBuiltInCopy -> {
                                AlarmVisualScene(
                                    style = draft.builtInStyle!!,
                                    attempt = 3,
                                    tension = 0.68f,
                                    alertTint = false,
                                    compact = true,
                                    preview = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            draft.hasBackground -> {
                                ReminderBackgroundHost(
                                    style = previewStyle,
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
                                val alpha = draft.overlayAlpha.coerceIn(0f, 0.85f)
                                if (alpha > 0f) {
                                    Box(Modifier.fillMaxSize().background(colors.bg.copy(alpha = alpha)))
                                }
                            }
                            else -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        "选择背景来源后在这里预览",
                                        color = colors.ink2,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                        if (state.importing) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.38f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("正在导入，请稍候…", color = Color.White, fontSize = 13.sp)
                            }
                        }
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, colors.surface.copy(alpha = 0.94f)),
                                    ),
                                )
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                draft.backgroundSummary,
                                color = colors.ink2,
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = { fullPreview = true },
                                enabled = draft.hasBackground && !state.importing,
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text("全屏预览", color = colors.caramel, fontSize = 12.sp)
                            }
                        }
                    }
                }

                item { SugarSectionTitle("背景来源") }
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        SugarChipFlow {
                            SugarChip(
                                "导入图片",
                                selected = draft.backgroundType == ReminderBackgroundType.IMAGE && !isDouyin,
                            ) {
                                if (!state.importing) imagePicker.launch("image/*")
                            }
                            SugarChip(
                                "导入视频",
                                selected = draft.backgroundType == ReminderBackgroundType.VIDEO && !isDouyin,
                            ) {
                                if (!state.importing) videoPicker.launch("video/*")
                            }
                            SugarChip("网页", selected = draft.backgroundType == ReminderBackgroundType.WEB) {
                                if (!state.importing) {
                                    webInput = draft.webUrl
                                    showWebDialog = true
                                }
                            }
                            SugarChip("抖音链接", selected = isDouyin) {
                                if (!state.importing) showDouyinDialog = true
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "当前：${draft.backgroundSummary}",
                            color = colors.ink,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                        if (isDouyin && !draft.sourceUrl.isNullOrBlank()) {
                            Text(
                                "来源：${draft.sourceUrl}",
                                color = colors.ink2,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "图片/视频会复制到应用私有目录，原相册文件不会被修改；网页只作为背景展示、不响应点击；" +
                                "抖音链接从公开分享页尽力解析图文或视频，失败时可以保存到相册后用本地导入。",
                            color = colors.ink2,
                            fontSize = 10.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }

                item {
                    Column(Modifier.padding(horizontal = SugarSpacing.page)) {
                        SugarTextField(
                            value = draft.name,
                            onValueChange = onName,
                            label = "样式名称",
                            placeholder = "例如：我的猫咪视频",
                        )
                        Spacer(Modifier.height(8.dp))
                        SugarTextField(
                            value = draft.description,
                            onValueChange = onDescription,
                            label = "样式描述（可选，仅卡片显示）",
                            placeholder = "记录这个背景的来源或用途",
                            singleLine = false,
                            minLines = 2,
                        )
                    }
                }

                if (draft.backgroundType == ReminderBackgroundType.IMAGE ||
                    draft.backgroundType == ReminderBackgroundType.VIDEO
                ) {
                    item { SugarSectionTitle("显示方式") }
                    item {
                        Column(Modifier.padding(horizontal = SugarSpacing.page)) {
                            SugarChipFlow {
                                BackgroundScaleMode.entries.forEach { mode ->
                                    SugarChip(mode.label, draft.scaleMode == mode) { onScaleMode(mode) }
                                }
                            }
                        }
                    }
                }

                if (draft.backgroundType == ReminderBackgroundType.VIDEO) {
                    item { SugarSectionTitle("视频背景") }
                    item {
                        SugarCard(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        ) {
                            EditorSwitchRow(
                                title = "背景静音",
                                subtitle = "推荐开启，避免和提醒铃声、语音播报互相干扰",
                                checked = draft.muted,
                                onCheckedChange = onMuted,
                            )
                            EditorSwitchRow(
                                title = "循环播放",
                                subtitle = "播放到结尾后继续从头播放",
                                checked = draft.loop,
                                onCheckedChange = onLoop,
                            )
                        }
                    }
                }

                if (isBuiltInCopy) {
                    item {
                        Text(
                            "这是内置动画副本，可以改名、分类沿用内置样式。点上面的图片、视频、网页或抖音链接可把背景换成自定义内容。",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                        )
                    }
                } else {
                    item { SugarSectionTitle("文字可读性") }
                    item {
                        Column(Modifier.padding(horizontal = SugarSpacing.page)) {
                            Text(
                                "遮罩浓度 ${(draft.overlayAlpha * 100).toInt()}%",
                                color = colors.ink2,
                                fontSize = 12.sp,
                            )
                            Slider(
                                value = draft.overlayAlpha,
                                onValueChange = onOverlayAlpha,
                                valueRange = 0f..0.85f,
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.caramel,
                                    activeTrackColor = colors.caramel,
                                    inactiveTrackColor = colors.line,
                                ),
                            )
                            if (draft.backgroundType != ReminderBackgroundType.WEB) {
                                Text(
                                    "背景模糊 ${draft.blurRadiusDp.toInt()} dp",
                                    color = colors.ink2,
                                    fontSize = 12.sp,
                                )
                                Slider(
                                    value = draft.blurRadiusDp,
                                    onValueChange = onBlurRadius,
                                    valueRange = 0f..24f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.caramel,
                                        activeTrackColor = colors.caramel,
                                        inactiveTrackColor = colors.line,
                                    ),
                                )
                            } else {
                                Text(
                                    "网页背景仅支持遮罩浓度；背景模糊对图片和视频生效。",
                                    color = colors.ink2,
                                    fontSize = 10.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                            Text(
                                "遮罩颜色跟随当前主题，只覆盖背景层；任务文字、按钮和圆形完成按钮保持固定不变。",
                                color = colors.ink2,
                                fontSize = 10.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }

                item {
                    Column(Modifier.padding(horizontal = SugarSpacing.page, vertical = 10.dp)) {
                        SugarPrimaryButton(
                            text = if (state.busy) "保存中…" else "保存并使用",
                            onClick = { onSave(true) },
                            enabled = !state.busy && !state.importing,
                            modifier = Modifier.fillMaxWidth(),
                            icon = SugarIcons.Check,
                        )
                        Spacer(Modifier.height(8.dp))
                        SugarOutlineButton(
                            text = "仅保存，暂不切换",
                            onClick = { onSave(false) },
                            enabled = !state.busy && !state.importing,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    if (showWebDialog) {
        AlertDialog(
            onDismissRequest = { showWebDialog = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("网页背景", style = SugarText.topTitle, color = colors.ink) },
            text = {
                Column {
                    Text(
                        "输入网页地址。背景只用于展示，不能点击或跳转；断网、加载失败时会自动显示内置兜底背景。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    SugarTextField(
                        value = webInput,
                        onValueChange = { webInput = it },
                        label = "网页地址",
                        placeholder = "https://example.com",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (onWebUrl(webInput)) {
                            showWebDialog = false
                        }
                    },
                ) {
                    Text("使用这个网页", color = colors.caramel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWebDialog = false }) {
                    Text("取消", color = colors.ink2)
                }
            },
        )
    }

    if (showDouyinDialog) {
        AlertDialog(
            onDismissRequest = { if (!state.importing) showDouyinDialog = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("粘贴抖音分享链接", style = SugarText.topTitle, color = colors.ink) },
            text = {
                Column {
                    Text(
                        "在抖音点分享复制链接，再粘贴到这里。图文会保存为本地轮播背景，视频会保存为默认静音的循环背景。",
                        color = colors.ink2,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row {
                        TextButton(
                            enabled = !state.importing,
                            onClick = {
                                val clipboardText = readClipboard(context)
                                if (clipboardText.isBlank()) {
                                    Toast.makeText(context, "剪贴板里没有文字", Toast.LENGTH_SHORT).show()
                                } else {
                                    douyinText = clipboardText
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("从剪贴板粘贴", color = colors.caramel, fontSize = 12.sp)
                        }
                        TextButton(
                            enabled = !state.importing && douyinText.isNotBlank(),
                            onClick = { douyinText = "" },
                            contentPadding = PaddingValues(horizontal = 4.dp),
                        ) {
                            Text("清空", color = colors.ink2, fontSize = 12.sp)
                        }
                    }
                    SugarTextField(
                        value = douyinText,
                        onValueChange = { douyinText = it },
                        label = "分享文案或链接",
                        placeholder = "https://v.douyin.com/…",
                        singleLine = false,
                        minLines = 3,
                    )
                    if (state.importing) {
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.caramel,
                            trackColor = colors.line,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("正在解析并下载视频或图片，请稍候…", color = colors.ink2, fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "仅解析公开分享内容，不绕过登录、付费或水印，也不保证所有链接都能解析；" +
                            "下载后的内容保存在本机供个人提醒背景使用，请确保你有权使用该内容。",
                        color = colors.ink2,
                        fontSize = 10.sp,
                        lineHeight = 15.sp,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !state.importing && douyinText.isNotBlank(),
                    onClick = {
                        onImportDouyin(douyinText) { success ->
                            if (success) {
                                showDouyinDialog = false
                                douyinText = ""
                            }
                        }
                    },
                ) {
                    Text(
                        if (state.importing) "解析中…" else "解析并导入",
                        color = if (state.importing) colors.ink2 else colors.caramel,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !state.importing,
                    onClick = { showDouyinDialog = false },
                ) {
                    Text("取消", color = colors.ink2)
                }
            },
        )
    }

    if (fullPreview) {
        StyleFullscreenPreviewDialog(
            reminderStyle = previewStyle,
            fallbackBuiltIn = fallbackBuiltIn,
            ackMode = AckMode.TAP,
            onDismiss = { fullPreview = false },
        )
    }
}

@Composable
private fun EditorSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalSugarColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontSize = 13.sp)
            Text(subtitle, color = colors.ink2, fontSize = 10.sp, lineHeight = 15.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.surface,
                checkedTrackColor = colors.caramel,
                uncheckedThumbColor = colors.ink2,
                uncheckedTrackColor = colors.surface2,
                uncheckedBorderColor = colors.line,
            ),
        )
    }
}

private fun readClipboard(context: Context): String {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
    val clip = manager.primaryClip ?: return ""
    if (clip.itemCount <= 0) return ""
    return clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
}
