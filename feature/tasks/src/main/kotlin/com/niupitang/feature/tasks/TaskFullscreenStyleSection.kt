package com.niupitang.feature.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarIconButton
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleCategory
import com.niupitang.domain.model.Task
import com.niupitang.domain.model.TaskFullscreenStyleMode
import com.niupitang.domain.model.isEnabled
import com.niupitang.domain.model.resolveSelectedReminderStyle

@Composable
fun FullscreenStyleSection(
    task: Task,
    styles: List<ReminderStyle>,
    settings: AppSettings,
    update: ((Task) -> Task) -> Unit,
) {
    val colors = LocalSugarColors.current
    var showPicker by remember { mutableStateOf(false) }
    val enabledStyles = remember(styles, settings) { styles.filter { it.isEnabled(settings) } }
    val globalStyle = remember(styles, settings) { resolveSelectedReminderStyle(styles, settings) }
    val specificStyle = task.fullscreenStyleId?.let { id -> styles.firstOrNull { it.id == id } }
    val specificAvailable = specificStyle?.takeIf { it.isEnabled(settings) }
    val categories = ReminderStyleCategory.entries.filter { category ->
        enabledStyles.any { it.category == category } || task.fullscreenRandomCategory == category
    }

    EditorCard(number = 6, title = "全屏提醒样式") {
        Text(
            "这条任务可以单独选全屏提示样式；不设置时跟随设置里的全局样式。",
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Spacer(Modifier.height(8.dp))
        SugarChipFlow {
            SugarChip(
                text = "跟随全局",
                selected = task.fullscreenStyleMode == TaskFullscreenStyleMode.DEFAULT,
            ) {
                update { it.copy(fullscreenStyleMode = TaskFullscreenStyleMode.DEFAULT) }
            }
            SugarChip(
                text = "指定样式",
                selected = task.fullscreenStyleMode == TaskFullscreenStyleMode.SPECIFIC,
            ) {
                update { it.copy(fullscreenStyleMode = TaskFullscreenStyleMode.SPECIFIC) }
                if (task.fullscreenStyleId.isNullOrBlank()) showPicker = true
            }
            SugarChip(
                text = "随机样式",
                selected = task.fullscreenStyleMode == TaskFullscreenStyleMode.RANDOM,
            ) {
                update { it.copy(fullscreenStyleMode = TaskFullscreenStyleMode.RANDOM) }
            }
        }
        Spacer(Modifier.height(8.dp))
        when (task.fullscreenStyleMode) {
            TaskFullscreenStyleMode.DEFAULT -> {
                Text(
                    "当前跟随全局：${globalStyle.name}（可在全部任务右上角或设置里管理全局样式）",
                    color = colors.ink,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            TaskFullscreenStyleMode.SPECIFIC -> {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surface2.copy(alpha = 0.65f))
                        .clickable { showPicker = true }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text("指定的样式", color = colors.ink2, fontSize = 11.sp)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    specificAvailable != null -> specificAvailable.name
                                    specificStyle != null -> "${specificStyle.name}（已关闭）"
                                    else -> "还没有选择样式"
                                },
                                color = if (specificAvailable == null) colors.alert else colors.ink,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (specificAvailable != null) {
                                    "${specificAvailable.category.label} · ${if (specificAvailable.isBuiltIn) "内置" else "自定义"}"
                                } else {
                                    "点这里选择内置或自定义样式"
                                },
                                color = colors.ink2,
                                fontSize = 10.sp,
                            )
                        }
                        Icon(
                            SugarIcons.ChevronRight,
                            contentDescription = "选择样式",
                            tint = colors.caramel,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                if (!task.fullscreenStyleId.isNullOrBlank() && specificAvailable == null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "原来指定的样式已被删除或关闭，提醒时会自动回退到全局样式。",
                        color = colors.alert,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                    )
                }
            }

            TaskFullscreenStyleMode.RANDOM -> {
                Text("随机范围", color = colors.ink2, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                SugarChipFlow {
                    SugarChip(
                        text = "全部样式 (${enabledStyles.size})",
                        selected = task.fullscreenRandomCategory == null,
                    ) {
                        update { it.copy(fullscreenRandomCategory = null) }
                    }
                    categories.forEach { category ->
                        val count = enabledStyles.count { it.category == category }
                        SugarChip(
                            text = "${category.label} ($count)",
                            selected = task.fullscreenRandomCategory == category,
                        ) {
                            update { it.copy(fullscreenRandomCategory = category) }
                        }
                    }
                }
                val selectedCategory = task.fullscreenRandomCategory
                if (selectedCategory != null && enabledStyles.none { it.category == selectedCategory }) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "这个分类暂时没有样式，届时会从全部样式里随机。",
                        color = colors.alert,
                        fontSize = 11.sp,
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    "每次全屏提醒会按这个范围随机选一个；不选分类就在全部可用样式（含自定义）里随机。",
                    color = colors.ink2,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }

    if (showPicker) {
        TaskStylePickerDialog(
            styles = enabledStyles,
            selectedId = task.fullscreenStyleId,
            onDismiss = { showPicker = false },
            onSelect = { style ->
                update {
                    it.copy(
                        fullscreenStyleMode = TaskFullscreenStyleMode.SPECIFIC,
                        fullscreenStyleId = style.id,
                    )
                }
                showPicker = false
            },
        )
    }
}

@Composable
private fun TaskStylePickerDialog(
    styles: List<ReminderStyle>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (ReminderStyle) -> Unit,
) {
    val colors = LocalSugarColors.current
    var filter by remember { mutableStateOf<ReminderStyleCategory?>(null) }
    val categories = remember(styles) {
        ReminderStyleCategory.entries.filter { category -> styles.any { it.category == category } }
    }
    val filtered = remember(styles, filter) {
        if (filter == null) styles else styles.filter { it.category == filter }
    }
    Dialog(onDismissRequest = onDismiss) {
        SugarCard(Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "选择指定样式",
                    style = SugarText.topTitle.copy(fontSize = 17.sp),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                SugarIconButton(SugarIcons.Close, "关闭", onDismiss)
            }
            Text(
                "内置和自定义样式都可以指定；任务会记住样式 ID。",
                color = colors.ink2,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SugarChip("全部 ${styles.size}", filter == null) { filter = null }
                categories.forEach { category ->
                    SugarChip(
                        text = "${category.label} ${styles.count { it.category == category }}",
                        selected = filter == category,
                    ) { filter = category }
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered.size, key = { filtered[it].id }) { index ->
                    val style = filtered[index]
                    val selected = style.id == selectedId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(
                                if (selected) colors.caramel.copy(alpha = 0.12f)
                                else colors.surface2.copy(alpha = 0.55f),
                                RoundedCornerShape(12.dp),
                            )
                            .clickable { onSelect(style) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                style.name,
                                color = if (selected) colors.caramel else colors.ink,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val type = if (style.isBuiltIn) "内置" else "自定义"
                            val desc = style.description.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                            Text(
                                "${style.category.label} · $type$desc",
                                color = colors.ink2,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            Icon(
                                SugarIcons.Check,
                                contentDescription = "已选择",
                                tint = colors.caramel,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) {
                    Text("取消", color = colors.ink2)
                }
            }
        }
    }
}
