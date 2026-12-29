package com.niupitang.feature.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.CoordinateText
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
import com.niupitang.domain.model.GeoReminder
import com.niupitang.domain.model.GeoTrigger
import com.niupitang.domain.model.LocationPreset

@Composable
fun GeoReminderScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: GeoReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAdd by remember { mutableStateOf(false) }
    var showPlace by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<GeoReminder?>(null) }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()
        if (!granted) Toast.makeText(context, "没有定位权限，位置提醒无法工作", Toast.LENGTH_LONG).show()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshPermissions()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is GeoReminderEffect.Message -> Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("位置提醒", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(horizontal = SugarSpacing.page, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(SugarSpacing.cardGap),
            ) {
                item {
                    SugarCard(Modifier.fillMaxWidth()) {
                        Text("到公司、到家、离开某地时提醒", style = SugarText.topTitle, color = colors.ink)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "位置只在本机判断，不上传。后台触发需要系统允许「始终」定位；" +
                                "省电模式和厂商后台限制仍可能让它晚一点。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
                if (!state.fineLocationGranted || !state.backgroundLocationGranted) {
                    item {
                        SugarCard(Modifier.fillMaxWidth()) {
                            Text("还差定位权限", style = SugarText.topTitle, color = colors.alert)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (!state.fineLocationGranted) {
                                    "先允许定位，才能保存地点和判断到达/离开。"
                                } else {
                                    "请在系统设置里把定位改为「始终允许」，后台才能稳定触发。"
                                },
                                color = colors.ink2,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!state.fineLocationGranted) {
                                    SugarPrimaryButton(
                                        text = "允许定位",
                                        onClick = { locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                                    )
                                } else {
                                    SugarPrimaryButton(
                                        text = "去设置始终允许",
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                        Uri.parse("package:${context.packageName}"),
                                                    ),
                                                )
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                item { SugarSectionTitle("我的地点") }
                if (state.presets.isEmpty()) {
                    item {
                        Text(
                            "还没有保存地点。点下面用当前位置保存一个。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                } else {
                    items(state.presets.size) { index ->
                        val preset = state.presets[index]
                        PresetRow(preset)
                    }
                }
                item {
                    SugarOutlineButton(
                        text = "保存当前位置为地点",
                        onClick = { showPlace = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item { SugarSectionTitle("位置提醒") }
                if (state.reminders.isEmpty()) {
                    item {
                        Text(
                            "例如：到公司提醒打卡、到家提醒拿快递、离开公司提醒带伞。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                } else {
                    items(state.reminders.size) { index ->
                        val reminder = state.reminders[index]
                        val preset = state.presets.firstOrNull { it.id == reminder.presetId }
                        GeoReminderRow(
                            reminder = reminder,
                            presetName = preset?.name ?: "地点已删除",
                            onToggle = { enabled -> viewModel.toggle(reminder, enabled) },
                            onDelete = { pendingDelete = reminder },
                        )
                    }
                }
                item {
                    SugarPrimaryButton(
                        text = "新增位置提醒",
                        onClick = { showAdd = true },
                        modifier = Modifier.fillMaxWidth(),
                        icon = SugarIcons.Add,
                    )
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showAdd) {
        GeoReminderDialog(
            presets = state.presets,
            onDismiss = { showAdd = false },
            onSave = { title, presetId, trigger, radius ->
                viewModel.save(title, presetId, trigger, radius)
                showAdd = false
            },
        )
    }
    if (showPlace) {
        AddPlaceDialog(
            onDismiss = { showPlace = false },
            onSave = { name ->
                viewModel.saveCurrentPlace(name)
                showPlace = false
            },
        )
    }
    pendingDelete?.let { reminder ->
        com.niupitang.core.design.component.SugarConfirmDialog(
            title = "删除「${reminder.title}」？",
            message = "删除后不会再在这个地点提醒。",
            confirmText = "删除",
            danger = true,
            onConfirm = {
                pendingDelete = null
                viewModel.delete(reminder)
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun PresetRow(preset: LocationPreset) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(colors.caramel, CircleShape))
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(preset.name, color = colors.ink, fontSize = 14.sp)
                preset.address?.takeIf { it.isNotBlank() }?.let { address ->
                    Text(
                        address,
                        color = colors.ink,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                Text(
                    CoordinateText.pair(preset.lat, preset.lng),
                    color = colors.ink2,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun GeoReminderRow(
    reminder: GeoReminder,
    presetName: String,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    SugarCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(reminder.title, color = colors.ink, fontSize = 15.sp)
                Text(
                    "${if (reminder.trigger == GeoTrigger.ENTER) "到达" else "离开"} $presetName · ${reminder.radiusMeters} 米",
                    color = colors.ink2,
                    fontSize = 11.sp,
                )
            }
            Switch(
                checked = reminder.enabled,
                onCheckedChange = onToggle,
                colors = androidx.compose.material3.SwitchDefaults.colors(
                    checkedThumbColor = colors.surface,
                    checkedTrackColor = colors.caramel,
                    uncheckedThumbColor = colors.ink2,
                    uncheckedTrackColor = colors.surface2,
                ),
            )
            TextButton(onClick = onDelete) {
                Text("删除", color = colors.alert, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun GeoReminderDialog(
    presets: List<LocationPreset>,
    onDismiss: () -> Unit,
    onSave: (String, Long, GeoTrigger, Int) -> Unit,
) {
    val colors = LocalSugarColors.current
    var title by remember { mutableStateOf("") }
    var presetId by remember { mutableStateOf(presets.firstOrNull()?.id ?: 0L) }
    var trigger by remember { mutableStateOf(GeoTrigger.ENTER) }
    var radius by remember { mutableStateOf(200) }
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("新增位置提醒", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(8.dp))
            SugarTextField(
                value = title,
                onValueChange = { title = it },
                label = "提醒什么",
                placeholder = "例如：到公司打卡",
            )
            Spacer(Modifier.height(8.dp))
            Text("地点", color = colors.ink2, fontSize = 11.sp)
            if (presets.isEmpty()) {
                Text("还没有地点，先用下面的「保存当前位置为地点」创建一个。", color = colors.alert, fontSize = 11.sp)
            } else {
                SugarChipFlow {
                    presets.forEach { preset ->
                        SugarChip(
                            text = preset.name,
                            selected = presetId == preset.id,
                            onClick = { presetId = preset.id },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("触发", color = colors.ink2, fontSize = 11.sp)
            SugarChipFlow {
                SugarChip(
                    text = "到达",
                    selected = trigger == GeoTrigger.ENTER,
                    onClick = { trigger = GeoTrigger.ENTER },
                )
                SugarChip(
                    text = "离开",
                    selected = trigger == GeoTrigger.EXIT,
                    onClick = { trigger = GeoTrigger.EXIT },
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("范围", color = colors.ink2, fontSize = 11.sp)
            SugarChipFlow {
                listOf(100, 200, 500).forEach { value ->
                    SugarChip(
                        text = "$value 米",
                        selected = radius == value,
                        onClick = { radius = value },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(
                    onClick = { onSave(title, presetId, trigger, radius) },
                    enabled = presets.isNotEmpty() && title.isNotBlank(),
                ) {
                    Text("保存", color = colors.caramel)
                }
            }
        }
    }
}

@Composable
private fun AddPlaceDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val colors = LocalSugarColors.current
    var name by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("保存当前位置", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "给当前位置起个名字，例如「公司」「家」。位置只保存在本机。",
                color = colors.ink2,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(8.dp))
            SugarTextField(value = name, onValueChange = { name = it }, label = "地点名称")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                    Text("保存", color = colors.caramel)
                }
            }
        }
    }
}
