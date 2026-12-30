package com.niupitang.feature.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.CoordinateText
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarSettingRow
import com.niupitang.core.design.component.SugarTextField
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.LocationPreset
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LabScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LabViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val placeSearch by viewModel.placeSearch.collectAsStateWithLifecycle()
    val locating by viewModel.locating.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    var confirmEnable by remember { mutableStateOf(false) }
    var confirmStart by remember { mutableStateOf(false) }
    var showPresetDialog by remember { mutableStateOf(false) }
    var showAddPlaceDialog by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var presetName by remember { mutableStateOf("") }
    var addPlaceQuery by remember { mutableStateOf("") }
    var addPlaceName by remember { mutableStateOf("") }
    var addPlaceSelected by remember { mutableStateOf<PlaceCandidate?>(null) }
    var addPlaceByCoord by remember { mutableStateOf(false) }
    var addPlaceLat by remember { mutableStateOf("") }
    var addPlaceLng by remember { mutableStateOf("") }
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) confirmStart = true
        else Toast.makeText(context, "没有定位权限，模拟位置服务无法启动", Toast.LENGTH_SHORT).show()
    }
    val locatePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.locateReal()
        else Toast.makeText(context, "没有定位权限，无法获取当前位置", Toast.LENGTH_SHORT).show()
    }

    fun requestLocate() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.locateReal()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            locatePermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    LaunchedEffect(state.settings.mockLocationEnabled) {
        if (!state.settings.mockLocationEnabled || state.located) return@LaunchedEffect
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) viewModel.locateReal()
    }

    fun applyCoordinateInput(value: String, isLatField: Boolean) {
        val pair = parseCoordinatePair(value)
        if (pair != null) {
            addPlaceLat = pair.latText
            addPlaceLng = pair.lngText
        } else if (isLatField) {
            addPlaceLat = value
        } else {
            addPlaceLng = value
        }
    }

    fun requestStart() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            confirmStart = true
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is LabEffect.Message -> Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("实验室", onBack = onBack)
            LazyColumn(
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text("⚠ 仅供开发测试", color = colors.alert, fontSize = 15.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "模拟定位只用于调试自己的 App 与地理围栏，不提供绕过检测、不引导考勤作弊。开启后可能违反第三方服务条款，风险自担。安卓系统可能随时回收授权，出现异常先「恢复真实位置」。",
                            color = colors.ink2,
                            fontSize = 12.sp,
                            lineHeight = 19.sp,
                        )
                    }
                }
                item {
                    SugarSettingRow(
                        title = "模拟定位总开关",
                        subtitle = "默认关闭；关闭时整个模块不申请定位权限、不启动服务",
                        icon = SugarIcons.Location,
                        trailing = {
                            Switch(
                                checked = state.settings.mockLocationEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) confirmEnable = true else viewModel.setEnabled(false)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.surface,
                                    checkedTrackColor = colors.caramel,
                                ),
                            )
                        },
                    )
                }
                if (state.settings.mockLocationEnabled) {
                    item { SugarSectionTitle("授权状态") }
                    item {
                        SugarCard(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(10.dp).background(
                                        if (state.authorized) colors.success else colors.alert,
                                        CircleShape,
                                    )
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    if (state.authorized) "已设为模拟位置信息应用" else "未完成「选择模拟位置信息应用」",
                                    color = if (state.authorized) colors.success else colors.alert,
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::refreshAuthorization) {
                                    Text("重新检测", color = colors.caramel, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "路径：开发者选项 → 选择模拟位置信息应用 → 牛皮糖。若系统不允许，模块会直接失败，不会静默伪装。",
                                color = colors.ink2,
                                fontSize = 11.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                    item { SugarSectionTitle("选点") }
                    item {
                        SugarCard(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(
                                "点一下地图选点（等距圆柱投影，仅示意，不加载地图 SDK）。",
                                color = colors.ink2,
                                fontSize = 11.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            LabMap(
                                lat = state.lat,
                                lng = state.lng,
                                located = state.located,
                                onPick = { lat, lng -> viewModel.pick(lat, lng) },
                            )
                            Spacer(Modifier.height(8.dp))
                            if (state.located) {
                                Text(
                                    "当前模拟位置：${CoordinateText.pair(state.lat, state.lng)}",
                                    color = colors.ink,
                                    fontSize = 12.sp,
                                )
                                state.address?.takeIf { it.isNotBlank() }?.let {
                                    Text(it, color = colors.ink2, fontSize = 11.sp, lineHeight = 16.sp)
                                }
                            } else {
                                Text(
                                    "尚未选择位置，点地图、搜索地点，或获取真实当前位置。",
                                    color = colors.ink2,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            GisKitLink()
                            Spacer(Modifier.height(2.dp))
                            SugarOutlineButton(
                                text = if (locating) "正在获取当前位置…" else "获取真实当前位置",
                                onClick = ::requestLocate,
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !locating,
                                icon = SugarIcons.Location,
                            )
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SugarTextField(
                                value = search,
                                onValueChange = { search = it },
                                label = "搜索地点",
                                modifier = Modifier.weight(1f),
                                placeholder = "例：上海虹桥站",
                            )
                            SugarOutlineButton(
                                text = if (state.searching) "搜索中" else "搜索",
                                onClick = { viewModel.searchAddress(search) },
                                enabled = !state.searching,
                            )
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("刷新间隔", color = colors.ink2, fontSize = 12.sp)
                            SugarChip("1 秒", state.intervalMs == 1000L) { viewModel.setInterval(1000L) }
                            SugarChip("5 秒（省电）", state.intervalMs == 5000L) { viewModel.setInterval(5000L) }
                        }
                    }
                    item {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (state.running) {
                                SugarOutlineButton("停止并清理", viewModel::stop, Modifier.weight(1f))
                            } else {
                                SugarPrimaryButton("开始模拟", { requestStart() }, Modifier.weight(1f))
                            }
                            SugarOutlineButton("恢复真实位置", viewModel::restore, Modifier.weight(1f))
                        }
                    }
                    item { SugarSectionTitle("常用地点") }
                    item {
                        Column(Modifier.padding(horizontal = SugarSpacing.page), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.presets.isEmpty()) {
                                Text("还没有保存的地点。选好点后点下面按钮存一个。", color = colors.ink2, fontSize = 12.sp)
                            }
                            state.presets.forEach { preset ->
                                PresetRow(
                                    preset = preset,
                                    selected = preset.id == state.selectedPresetId,
                                    onUse = { viewModel.usePreset(preset) },
                                    onDelete = { viewModel.deletePreset(preset.id) },
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SugarOutlineButton(
                                    text = "保存当前点",
                                    onClick = { presetName = ""; showPresetDialog = true },
                                    modifier = Modifier.weight(1f),
                                )
                                SugarPrimaryButton(
                                    text = "添加地点",
                                    onClick = {
                                        addPlaceQuery = ""
                                        addPlaceName = ""
                                        addPlaceSelected = null
                                        addPlaceByCoord = false
                                        addPlaceLat = ""
                                        addPlaceLng = ""
                                        viewModel.clearPlaceSearch()
                                        showAddPlaceDialog = true
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            "退出实验室或杀掉进程时，服务会清理 test provider。若系统状态异常，点「恢复真实位置」；仍异常则重启手机。牛皮糖不会伪造基站/WiFi，也不做任何反检测。",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }

    if (confirmEnable) {
        SugarConfirmDialog(
            title = "打开模拟定位？",
            message = "这意味着允许牛皮糖在系统中覆盖位置信息。仅用于开发测试；开启后需要你手动在开发者选项里选中牛皮糖作为模拟位置应用。",
            confirmText = "明白，打开",
            danger = true,
            onConfirm = {
                confirmEnable = false
                viewModel.setEnabled(true)
            },
            onDismiss = { confirmEnable = false },
        )
    }
    if (confirmStart) {
        SugarConfirmDialog(
            title = "开始模拟位置？",
            message = "前台服务会持续写入测试位置，并在通知栏显示「模拟位置运行中」。停止后自动恢复真实位置。请勿用于考勤作弊。",
            confirmText = "开始",
            danger = true,
            onConfirm = {
                confirmStart = false
                viewModel.start()
            },
            onDismiss = { confirmStart = false },
        )
    }
    if (showAddPlaceDialog) {
        val latParsed = addPlaceLat.trim().toDoubleOrNull()
        val lngParsed = addPlaceLng.trim().toDoubleOrNull()
        val latValid = latParsed != null && latParsed.isFinite() && latParsed in -90.0..90.0
        val lngValid = lngParsed != null && lngParsed.isFinite() && lngParsed in -180.0..180.0
        val coordInputInvalid = addPlaceLat.isNotBlank() && !latValid ||
            addPlaceLng.isNotBlank() && !lngValid ||
            (addPlaceLat.isNotBlank() && addPlaceLng.isBlank()) ||
            (addPlaceLat.isBlank() && addPlaceLng.isNotBlank())
        val canAdd = if (addPlaceByCoord) latValid && lngValid else addPlaceSelected != null
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                showAddPlaceDialog = false
                viewModel.clearPlaceSearch()
            },
            containerColor = colors.surface,
            title = { Text("添加常用地点", color = colors.ink, style = SugarText.topTitle) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SugarChipFlow {
                        SugarChip("搜索地点", !addPlaceByCoord) { addPlaceByCoord = false }
                        SugarChip("输入经纬度", addPlaceByCoord) { addPlaceByCoord = true }
                    }
                    if (!addPlaceByCoord) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SugarTextField(
                                value = addPlaceQuery,
                                onValueChange = { addPlaceQuery = it },
                                label = "搜索地点",
                                placeholder = "例：上海虹桥站",
                                modifier = Modifier.weight(1f),
                            )
                            SugarOutlineButton(
                                text = if (placeSearch.searching) "搜索中" else "搜索",
                                onClick = { viewModel.searchPlace(addPlaceQuery) },
                                enabled = !placeSearch.searching,
                            )
                        }
                        placeSearch.message?.let {
                            Text(it, color = colors.ink2, fontSize = 11.sp, lineHeight = 16.sp)
                        }
                        placeSearch.results.forEach { candidate ->
                            val selected = addPlaceSelected == candidate
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) colors.caramel.copy(alpha = 0.14f)
                                        else colors.surface2.copy(alpha = 0.6f),
                                    )
                                    .clickable {
                                        addPlaceSelected = candidate
                                        if (addPlaceName.isBlank()) addPlaceName = candidate.name.orEmpty()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                Text(
                                    candidate.address,
                                    color = if (selected) colors.caramel else colors.ink,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    CoordinateText.pair(candidate.lat, candidate.lng),
                                    color = colors.ink2,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SugarTextField(
                                value = addPlaceLat,
                                onValueChange = { applyCoordinateInput(it, isLatField = true) },
                                label = "纬度",
                                placeholder = "例：31.2304",
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            SugarTextField(
                                value = addPlaceLng,
                                onValueChange = { applyCoordinateInput(it, isLatField = false) },
                                label = "经度",
                                placeholder = "例：121.4737",
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                        }
                        Text(
                            "支持粘贴「经度, 纬度」自动拆分；单独复制一个数值填对应格也可以。",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                        GisKitLink()
                        if (coordInputInvalid) {
                            Text(
                                "纬度范围 -90 ~ 90，经度范围 -180 ~ 180",
                                color = colors.alert,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                            )
                        } else if (latValid && lngValid) {
                            Text(
                                "将添加：${CoordinateText.pair(latParsed!!, lngParsed!!)}",
                                color = colors.caramel,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    SugarTextField(
                        value = addPlaceName,
                        onValueChange = { addPlaceName = it },
                        label = "地点名称（可选）",
                        placeholder = "例：公司 / 家",
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (addPlaceByCoord) {
                            if (!latValid || !lngValid) return@TextButton
                            viewModel.addPreset(addPlaceName, null, latParsed!!, lngParsed!!)
                        } else {
                            val selected = addPlaceSelected ?: return@TextButton
                            viewModel.addPreset(addPlaceName, selected.address, selected.lat, selected.lng)
                        }
                        showAddPlaceDialog = false
                        viewModel.clearPlaceSearch()
                    },
                    enabled = canAdd,
                ) {
                    Text("添加", color = colors.caramel)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddPlaceDialog = false
                    viewModel.clearPlaceSearch()
                }) {
                    Text("取消", color = colors.ink2)
                }
            },
        )
    }
    if (showPresetDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showPresetDialog = false },
            containerColor = colors.surface,
            title = { Text("保存地点", color = colors.ink, style = SugarText.topTitle) },
            text = {
                SugarTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = "名称",
                    placeholder = "例：公司 / 家",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showPresetDialog = false
                    viewModel.savePreset(presetName)
                }) { Text("保存", color = colors.caramel) }
            },
            dismissButton = {
                TextButton(onClick = { showPresetDialog = false }) { Text("取消", color = colors.ink2) }
            },
        )
    }
}

private const val GISKIT_URL = "https://giskit.online/"

@Composable
private fun GisKitLink(modifier: Modifier = Modifier) {
    val colors = LocalSugarColors.current
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    TextButton(
        onClick = {
            runCatching { uriHandler.openUri(GISKIT_URL) }
                .onFailure { Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show() }
        },
        contentPadding = PaddingValues(0.dp),
        modifier = modifier,
    ) {
        Text("打开 giskit.online 查经纬度", color = colors.caramel, fontSize = 12.sp)
    }
}

@Composable
private fun LabMap(lat: Double, lng: Double, located: Boolean, onPick: (Double, Double) -> Unit) {
    val colors = LocalSugarColors.current
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(180.dp)
            .background(colors.surface2, RoundedCornerShape(12.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val x = (offset.x / size.width).coerceIn(0f, 1f)
                    val y = (offset.y / size.height).coerceIn(0f, 1f)
                    val lon = -180.0 + x * 360.0
                    val latPick = 85.0 - y * 170.0
                    onPick((latPick * 100000).roundToInt() / 100000.0, (lon * 100000).roundToInt() / 100000.0)
                }
            },
    ) {
        val stepX = size.width / 6f
        val stepY = size.height / 4f
        for (i in 1..5) {
            drawLine(colors.line.copy(alpha = 0.7f), Offset(stepX * i, 0f), Offset(stepX * i, size.height), 1f)
        }
        for (i in 1..3) {
            drawLine(colors.line.copy(alpha = 0.7f), Offset(0f, stepY * i), Offset(size.width, stepY * i), 1f)
        }
        drawLine(colors.malt.copy(alpha = 0.5f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2f)
        if (located) {
            val px = ((lng + 180.0) / 360.0 * size.width).toFloat()
            val py = ((85.0 - lat) / 170.0 * size.height).toFloat()
            drawCircle(colors.caramel.copy(alpha = 0.18f), radius = 22f, center = Offset(px, py))
            drawCircle(colors.caramel, radius = 7f, center = Offset(px, py))
            drawCircle(Color.White, radius = 2.5f, center = Offset(px, py))
        }
    }
}

@Composable
private fun PresetRow(
    preset: LocationPreset,
    selected: Boolean,
    onUse: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (selected) Modifier.border(1.5.dp, colors.caramel, shape).padding(2.dp)
                else Modifier,
            ),
    ) {
        SugarCard(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            preset.name,
                            color = if (selected) colors.caramel else colors.ink,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (selected) {
                            Spacer(Modifier.size(6.dp))
                            Text(
                                "已选中",
                                color = colors.surface,
                                fontSize = 9.sp,
                                modifier = Modifier
                                    .background(colors.caramel, RoundedCornerShape(999.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    preset.address?.takeIf { it.isNotBlank() }?.let { address ->
                        Text(
                            address,
                            color = colors.ink,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        CoordinateText.pair(preset.lat, preset.lng),
                        color = colors.ink2,
                        fontSize = 11.sp,
                    )
                }
                TextButton(onClick = onUse) {
                    Text(if (selected) "使用中" else "使用", color = colors.caramel, fontSize = 12.sp)
                }
                TextButton(onClick = onDelete) { Text("删除", color = colors.alert, fontSize = 12.sp) }
            }
        }
    }
}
