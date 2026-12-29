package com.niupitang.core.design.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.contrastRatio
import com.niupitang.core.design.theme.SugarText

@Composable
fun SugarPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val colors = LocalSugarColors.current
    val onCaramel = if (colors.caramel.contrastRatio(Color.White) >= 4.5f) Color.White else colors.bg
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.caramel,
            contentColor = onCaramel,
            disabledContainerColor = colors.surface2,
            disabledContentColor = colors.ink2,
        ),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
        }
        Text(text, style = com.niupitang.core.design.theme.SugarTypography.labelLarge.copy(fontSize = 15.sp))
    }
}

@Composable
fun SugarOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = LocalSugarColors.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(16.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.line),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.ink),
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp), tint = colors.ink2)
            Spacer(Modifier.size(8.dp))
        }
        Text(text)
    }
}

@Composable
fun SugarChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val background by animateColorAsState(
        targetValue = if (selected) colors.caramel else colors.surface2,
        animationSpec = tween(durationMillis = 220),
        label = "chip_background",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.caramel else colors.line,
        animationSpec = tween(durationMillis = 220),
        label = "chip_border",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.72f),
        label = "chip_scale",
    )
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .background(background, RoundedCornerShape(999.dp))
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            color = if (selected) colors.surface else colors.ink2,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

/** 会换行的选项组，避免窄屏上最后一枚选项被挤扁。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SugarChipFlow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@Composable
fun SugarTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions =
        androidx.compose.foundation.text.KeyboardOptions.Default,
) {
    val colors = LocalSugarColors.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = colors.ink2) } },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = keyboardOptions,
        textStyle = com.niupitang.core.design.theme.SugarTypography.bodyLarge,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.caramel,
            unfocusedBorderColor = colors.line,
            focusedContainerColor = colors.surface2.copy(alpha = 0.55f),
            unfocusedContainerColor = colors.surface2.copy(alpha = 0.55f),
            focusedLabelColor = colors.caramel,
            unfocusedLabelColor = colors.ink2,
            cursorColor = colors.caramel,
            focusedTextColor = colors.ink,
            unfocusedTextColor = colors.ink,
        ),
    )
}

@Composable
fun SugarTopBar(
    title: String,
    onBack: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    val colors = LocalSugarColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(horizontal = SugarSpacing.page, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Box(
                Modifier
                    .size(40.dp)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(SugarIcons.Back, "返回", tint = colors.ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.size(4.dp))
        }
        Text(
            title,
            style = SugarText.topTitle,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).then(titleModifier),
        )
        actions()
    }
}

@Composable
fun SugarIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val colors = LocalSugarColors.current
    Box(
        modifier
            .size(42.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint ?: colors.ink2, modifier = Modifier.size(21.dp))
    }
}

@Composable
fun SugarSectionTitle(title: String, modifier: Modifier = Modifier) {
    val colors = LocalSugarColors.current
    Text(
        text = title,
        style = SugarText.topTitle.copy(fontSize = 17.sp),
        color = colors.ink,
        modifier = modifier.padding(horizontal = SugarSpacing.page, vertical = 8.dp),
    )
}

@Composable
fun SugarSettingRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null,
    danger: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalSugarColors.current
    val pressTint = if (danger) colors.alert else colors.caramel
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val activePress = pressed && onClick != null
    val press by animateFloatAsState(
        targetValue = if (activePress) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "setting_row_press",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (activePress) 1.12f else 1f,
        animationSpec = spring(stiffness = 520f, dampingRatio = 0.65f),
        label = "setting_row_icon",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .background(pressTint.copy(alpha = 0.06f * press))
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = SugarSpacing.page, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
                    .drawBehind {
                        if (press > 0.01f) {
                            drawCircle(
                                color = pressTint.copy(alpha = 0.12f * press),
                                radius = size.minDimension * 0.8f,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    null,
                    tint = if (danger) colors.alert else colors.ink2,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = com.niupitang.core.design.theme.SugarTypography.bodyLarge,
                color = if (danger) colors.alert else colors.ink,
            )
            if (subtitle != null) {
                Text(subtitle, fontSize = 12.sp, color = colors.ink2, lineHeight = 17.sp)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SugarEmptyState(title: String, subtitle: String, modifier: Modifier = Modifier) {
    val colors = LocalSugarColors.current
    Column(
        modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MascotSugar(stretch = 1.15f, modifier = Modifier.size(width = 130.dp, height = 64.dp))
        Text(title, style = SugarText.topTitle, color = colors.ink, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(
            subtitle,
            fontSize = 13.sp,
            color = colors.ink2,
            lineHeight = 20.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun SugarConfirmDialog(
    title: String,
    message: String,
    confirmText: String = "确定",
    dismissText: String = "算了",
    danger: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalSugarColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(18.dp),
        title = { Text(title, style = SugarText.topTitle, color = colors.ink) },
        text = { Text(message, color = colors.ink2, lineHeight = 21.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmText, color = if (danger) colors.alert else colors.caramel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(dismissText, color = colors.ink2)
            }
        },
    )
}

@Composable
fun SugarPageBackground(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    if (com.niupitang.core.design.theme.LocalAuroraStyle.current) {
        AuroraBackdrop(modifier = modifier.fillMaxWidth().fillMaxSize(), content = content)
        return
    }
    val colors = LocalSugarColors.current
    Box(
        modifier
            .fillMaxWidth()
            .fillMaxSize()
            .background(colors.bg)
            .sugarNoise(colors.ink),
        content = content,
    )
}

/** 当前主页面列表的悬浮导航收起状态；由页面滚动写入，App 读取。 */
val LocalNavCollapsed = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<Boolean>?> { null }
