package com.niupitang.feature.settings

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.AppVersion
import com.niupitang.core.common.QuickCaptureContract
import com.niupitang.core.common.TimeText
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.core.common.VoiceWakePhrase
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarSectionTitle
import com.niupitang.core.design.component.SugarSettingRow
import com.niupitang.core.design.component.SugarSoundOption
import com.niupitang.core.design.component.SugarSoundPickerDialog
import com.niupitang.core.design.component.SugarSoundPickerKeys
import com.niupitang.core.design.component.SugarTextField
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.component.rememberSugarBreath
import com.niupitang.core.design.component.rememberSugarShimmer
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.AuroraNight
import com.niupitang.core.design.theme.CaramelPaper
import com.niupitang.core.design.theme.IndigoNight
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.MintPaper
import com.niupitang.core.design.theme.NightSugar
import com.niupitang.core.design.theme.SugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.core.design.theme.ThemeDeriver
import com.niupitang.core.design.theme.contrastRatio
import com.niupitang.core.design.theme.parseArgbOrNull
import com.niupitang.core.design.theme.toArgbLong
import com.niupitang.domain.model.HOLD_COMPLETE_OPTIONS_MILLIS
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.model.ThemeMode
import com.niupitang.service.alarmcore.BuiltInReminderSounds
import com.niupitang.service.alarmcore.DailyDigestSnapshot
import com.niupitang.service.alarmcore.VoiceWakeService

@Composable
fun SettingsScreen(
    onPermissions: () -> Unit,
    onLevelInfo: () -> Unit,
    onLab: () -> Unit,
    onGeoReminders: () -> Unit,
    onAbout: () -> Unit,
    onAlarmStyle: () -> Unit,
    onLeaves: () -> Unit,
    onMute: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings = state.settings
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    var quietTarget by remember { mutableStateOf<Int?>(null) }
    var digestTimeDialogOpen by remember { mutableStateOf(false) }
    var confirmDowngrade by remember { mutableStateOf(false) }
    var soundPickerOpen by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let(viewModel::exportJson) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::importJson) }
    val diagnosticLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> uri?.let(viewModel::exportDiagnostics) }
    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        @Suppress("DEPRECATION")
        val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        viewModel.update {
            it.copy(soundUri = uri?.takeIf { picked -> picked != defaultUri }?.toString())
        }
    }

    var confirmVoiceWake by remember { mutableStateOf(false) }
    var wakePhraseDialogOpen by remember { mutableStateOf(false) }
    var wakePhraseDraft by remember { mutableStateOf("") }
    var voiceWaitDialogTarget by remember { mutableStateOf<Int?>(null) }
    var permissionTick by remember { mutableStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micGranted = remember(permissionTick, context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val calendarGranted = remember(permissionTick, context) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }
    val widgetRegistered = remember(context) {
        runCatching {
            AppWidgetManager.getInstance(context).getInstalledProviders()
                .any {
                    it.provider == ComponentName(
                        context.packageName,
                        "com.niupitang.widget.TodayWidgetProvider",
                    )
                }
        }.getOrDefault(false)
    }
    val notificationsEnabled = remember(permissionTick, context) {
        VoiceWakeService.notificationsEnabled(context)
    }
    val speechAvailable = remember(permissionTick, context) {
        SpeechRecognizer.isRecognitionAvailable(context)
    }
    val wakeBlockedReason = when {
        !micGranted -> "缺少麦克风权限"
        !notificationsEnabled -> "通知或「语音唤醒」渠道被关闭，无法显示常驻提示"
        !speechAvailable -> "系统语音识别不可用"
        else -> null
    }

    fun enableVoiceWake() {
        viewModel.setVoiceWakeEnabled(true)
        VoiceWakeService.start(context)
        Toast.makeText(
            context,
            "语音唤醒已开启：离开 App 后说「${settings.voiceWakePhrase}」",
            Toast.LENGTH_SHORT,
        ).show()
    }

    val voiceWakePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permissionTick++
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        val notificationsNow = VoiceWakeService.notificationsEnabled(context)
        val speechNow = SpeechRecognizer.isRecognitionAvailable(context)
        if (grantedNow && notificationsNow && speechNow) {
            enableVoiceWake()
        } else {
            viewModel.setVoiceWakeEnabled(false)
            val reason = when {
                !grantedNow -> "没有麦克风权限，语音唤醒没有开启"
                !notificationsNow -> "通知或「语音唤醒」渠道被关闭；常驻提示不可见时不会开启语音唤醒"
                else -> "系统语音识别不可用，语音唤醒没有开启"
            }
            Toast.makeText(context, reason, Toast.LENGTH_LONG).show()
        }
    }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionTick++
        val grantedNow = granted || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR,
        ) == PackageManager.PERMISSION_GRANTED
        viewModel.update { it.copy(calendarLinkedEnabled = grantedNow) }
        if (!grantedNow) {
            Toast.makeText(context, "没有日历权限，日历联动没有开启", Toast.LENGTH_LONG).show()
        }
    }

    fun requestVoiceWakeEnable() {
        if (!speechAvailable) {
            Toast.makeText(context, "系统语音识别不可用，先检查语音服务", Toast.LENGTH_LONG).show()
            return
        }
        val needed = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isEmpty()) {
            if (notificationsEnabled) {
                enableVoiceWake()
            } else {
                Toast.makeText(
                    context,
                    "通知或「语音唤醒」渠道被系统关闭，请先在权限自检里打开",
                    Toast.LENGTH_LONG,
                ).show()
            }
        } else {
            voiceWakePermissionLauncher.launch(needed.toTypedArray())
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.Toast -> Toast.makeText(context, effect.text, Toast.LENGTH_SHORT).show()
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("设置")
            LazyColumn(
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item {
                    SugarCard(
                        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
                        contentPadding = PaddingValues(16.dp),
                        animatedEdge = true,
                        edgeTint = colors.caramel,
                        edgeShimmerOffset = 0.12f,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("牛皮糖", style = SugarText.largeTitle, color = colors.ink)
                                Text("黏住了，就甩不掉", color = colors.ink2, fontSize = 12.sp)
                            }
                            MascotSugar(
                                stretch = 1.35f,
                                modifier = Modifier.width(110.dp).height(60.dp),
                            )
                        }
                    }
                }
                item { SugarSectionTitle("主题") }
                item { ThemeRow(settings.themeId, settings, viewModel) }
                item {
                    SugarChipFlow(Modifier.padding(horizontal = SugarSpacing.page)) {
                        ThemeMode.entries.forEach { mode ->
                            SugarChip(
                                when (mode) {
                                    ThemeMode.SYSTEM -> "跟随系统"
                                    ThemeMode.LIGHT -> "固定浅色"
                                    ThemeMode.DARK -> "固定深色"
                                },
                                settings.themeMode == mode,
                            ) { viewModel.update { it.copy(themeMode = mode) } }
                        }
                    }
                }
                if (settings.themeId == ThemeId.CUSTOM) {
                    item { CustomColorCard(settings, viewModel) }
                }
                item { DividerLine() }
                item { SugarSectionTitle("默认提醒") }
                item {
                    Column(Modifier.padding(horizontal = SugarSpacing.page)) {
                        Text("新建任务默认等级", color = colors.ink2, fontSize = 12.sp)
                        SugarChipFlow {
                            StrengthLevel.entries.forEach { level ->
                                SugarChip(level.label, settings.defaultStrength == level) {
                                    viewModel.setDefaultStrength(level)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("默认催办间隔", color = colors.ink2, fontSize = 12.sp)
                        SugarChipFlow {
                            listOf(1, 3, 5, 10, 15, 30).forEach { minutes ->
                                SugarChip("$minutes 分", settings.defaultRepeatIntervalMinutes == minutes) {
                                    viewModel.update { it.copy(defaultRepeatIntervalMinutes = minutes) }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("长按完成时长", color = colors.ink2, fontSize = 12.sp)
                        SugarChipFlow {
                            HOLD_COMPLETE_OPTIONS_MILLIS.forEach { millis ->
                                SugarChip(TimeText.holdDuration(millis), settings.holdToCompleteMillis == millis) {
                                    viewModel.update { it.copy(holdToCompleteMillis = millis) }
                                }
                            }
                        }
                    }
                }
                item { DividerLine() }
                item { SugarSectionTitle("语音") }
                item {
                    SugarSettingRow(
                        title = "语音唤醒",
                        subtitle = when {
                            settings.voiceWakeEnabled && wakeBlockedReason != null ->
                                "已开启，但$wakeBlockedReason；点这里重试"
                            settings.voiceWakeEnabled ->
                                "已开启 · 离开 App 后说「${settings.voiceWakePhrase}」叫出语音加任务"
                            else ->
                                "关闭 · 开启后说「${settings.voiceWakePhrase}」就能免手点；默认关闭"
                        },
                        icon = SugarIcons.Mic,
                        onClick = {
                            if (!settings.voiceWakeEnabled) {
                                confirmVoiceWake = true
                            } else if (wakeBlockedReason != null) {
                                requestVoiceWakeEnable()
                            }
                        },
                        trailing = {
                            Switch(
                                checked = settings.voiceWakeEnabled,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        confirmVoiceWake = true
                                    } else {
                                        viewModel.setVoiceWakeEnabled(false)
                                        VoiceWakeService.stop(context)
                                    }
                                },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "唤醒词",
                        subtitle = "「${settings.voiceWakePhrase}」 · 点这里自定义",
                        icon = SugarIcons.Edit,
                        onClick = {
                            wakePhraseDraft = settings.voiceWakePhrase
                            wakePhraseDialogOpen = true
                        },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "语音输入等待",
                        subtitle = "${settings.voiceInputWaitSeconds} 秒 · 没开口才结束",
                        icon = SugarIcons.Clock,
                        onClick = { voiceWaitDialogTarget = 0 },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "确认重问间隔",
                        subtitle = "${settings.voiceConfirmWaitSeconds} 秒 · 没确认时重复问",
                        icon = SugarIcons.Mic,
                        onClick = { voiceWaitDialogTarget = 1 },
                    )
                }
                item {
                    Text(
                        "唤醒后牛皮糖会先回应「我在」，再打开语音页。默认等你 ${settings.voiceInputWaitSeconds} 秒开口；" +
                            "确认没听到会每 ${settings.voiceConfirmWaitSeconds} 秒重复问一次，直到你回答或退出。" +
                            "唤醒词只在离开 App 后监听，回到 App 自动暂停；建议用两个词叠起来（例如「${VoiceWakeContract.DEFAULT_WAKE_PHRASE}」）" +
                            "减少误唤醒。麦克风、通知和系统语音识别缺一不可。持续监听会增加耗电，" +
                            "部分机型的系统识别可能有提示音；系统语音服务可能联网，牛皮糖不保存音频。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    )
                }
                item { DividerLine() }
                item { SugarSectionTitle("智能联动") }
                item {
                    SugarSettingRow(
                        title = "日历联动",
                        subtitle = when {
                            !settings.calendarLinkedEnabled -> "读取系统日历，会前 10 分钟建议提醒；默认关闭"
                            !calendarGranted -> "已开启，但缺少日历权限；点开关重新授权"
                            else -> "已开启 · 会前 10 分钟建议提醒；会议中保留通知但不出声"
                        },
                        icon = SugarIcons.Clock,
                        trailing = {
                            Switch(
                                checked = settings.calendarLinkedEnabled,
                                onCheckedChange = { checked ->
                                    if (!checked) {
                                        viewModel.update { it.copy(calendarLinkedEnabled = false) }
                                    } else {
                                        val grantedNow = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.READ_CALENDAR,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (grantedNow) {
                                            viewModel.update { it.copy(calendarLinkedEnabled = true) }
                                        } else {
                                            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                                        }
                                    }
                                },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                if (settings.calendarLinkedEnabled) {
                    item {
                        Text(
                            "只读取事件标题和起止时间，用于生成会前提醒和会议中静默；" +
                                "建议不会自动创建，需要你点确认。随时可关闭。",
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                        )
                    }
                }
                item {
                    SugarSettingRow(
                        title = "临时静音",
                        subtitle = "按时间段禁音全部闹钟，结束后自动恢复",
                        icon = SugarIcons.Mute,
                        onClick = onMute,
                    )
                }
                item {
                    SugarSettingRow(
                        title = "暂停计划",
                        subtitle = "按日期统一暂停多个闹钟，可编辑、取消或删除",
                        icon = SugarIcons.Leave,
                        onClick = onLeaves,
                    )
                }
                item {
                    SugarSettingRow(
                        title = "位置提醒",
                        subtitle = "到公司 / 到家 / 离开某地触发本地提醒",
                        icon = SugarIcons.Location,
                        onClick = onGeoReminders,
                    )
                }
                item { DividerLine() }
                item { SugarSectionTitle("快捷入口") }
                item {
                    SugarSettingRow(
                        title = "添加快捷设置磁贴",
                        subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            "一键把「牛皮糖」加到下拉快捷开关"
                        } else {
                            "Android 13 以下请手动编辑快捷开关"
                        },
                        icon = SugarIcons.Add,
                        onClick = { requestQuickTile(context) },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "添加桌面小组件",
                        subtitle = if (widgetRegistered) {
                            "系统已识别「牛皮糖 · 今日」· 点此请求添加"
                        } else {
                            "系统暂未识别小组件 · 请覆盖安装或重启手机"
                        },
                        icon = SugarIcons.Today,
                        onClick = { requestPinWidget(context) },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "测试分享入口",
                        subtitle = "打开系统分享面板，选择「牛皮糖」试一次",
                        icon = SugarIcons.Edit,
                        onClick = { testShare(context) },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "直接打开快捷新建页",
                        subtitle = "先确认新建任务页本身可以打开",
                        icon = SugarIcons.Edit,
                        onClick = { openQuickCapture(context) },
                    )
                }
                item {
                    Text(
                        "分享面板不在 App 内：请在浏览器或备忘录里选中文字/链接，点系统分享，再选「牛皮糖」。" +
                            "快捷磁贴和桌面小组件也都在系统桌面/通知栏里，添加后才会出现。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    )
                }
                item { DividerLine() }
                item { SugarSectionTitle("夜间与防滥用") }
                item {
                    SugarSettingRow(
                        title = "夜间豁免",
                        subtitle = "23:30–07:00 默认只更新通知不出声",
                        icon = SugarIcons.Moon,
                        trailing = {
                            Switch(
                                checked = settings.quietHoursEnabled,
                                onCheckedChange = { checked -> viewModel.update { it.copy(quietHoursEnabled = checked) } },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "静默开始",
                        subtitle = TimeText.minutesOfDayLabel(settings.quietStartMinute),
                        icon = SugarIcons.Clock,
                        onClick = { quietTarget = 0 },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "静默结束",
                        subtitle = TimeText.minutesOfDayLabel(settings.quietEndMinute),
                        icon = SugarIcons.Sun,
                        onClick = { quietTarget = 1 },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "一键全部降为粘手",
                        subtitle = "被烦到时的逃生口；批量降级并重排",
                        icon = SugarIcons.Shield,
                        danger = true,
                        onClick = { confirmDowngrade = true },
                    )
                }
                item { DividerLine() }
                item { SugarSectionTitle("铃声与到达") }
                item {
                    SugarSettingRow(
                        title = "提醒铃声",
                        subtitle = soundSubtitle(settings.soundUri),
                        icon = SugarIcons.Bell,
                        onClick = { soundPickerOpen = true },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "全屏提醒样式",
                        subtitle = "内置分类、自定义图片/视频/网页、抖音链接背景 · 点进去管理",
                        icon = SugarIcons.Bell,
                        onClick = onAlarmStyle,
                    )
                }
                item {
                    SugarSettingRow(
                        title = "完成播报",
                        subtitle = if (settings.completionSoundEnabled) {
                            "完成时播报「任务已完成：任务名」"
                        } else {
                            "已关闭；完成时不出声"
                        },
                        icon = SugarIcons.Check,
                        trailing = {
                            Switch(
                                checked = settings.completionSoundEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.update { it.copy(completionSoundEnabled = checked) }
                                },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "权限自检",
                        subtitle = "通知、精确闹钟、全屏页、电池白名单逐项检查",
                        icon = SugarIcons.Shield,
                        onClick = onPermissions,
                    )
                }
                item {
                    SugarSettingRow(
                        title = "后台守护服务",
                        subtitle = if (settings.guardServiceEnabled) {
                            "常驻低优先级通知；普通划掉后台后仍尽量守着"
                        } else {
                            "已关闭；只靠系统精确闹钟，省电但不耐 ROM 清理"
                        },
                        icon = SugarIcons.Shield,
                        trailing = {
                            Switch(
                                checked = settings.guardServiceEnabled,
                                onCheckedChange = { checked ->
                                    viewModel.update { it.copy(guardServiceEnabled = checked) }
                                },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                item {
                    Text(
                        "注意：在系统设置里「强行停止」会冻结应用并清空所有闹钟，任何 App 都无法绕过；" +
                            "从最近任务普通划掉则通常仍会按精确闹钟触发。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 4.dp),
                    )
                }
                item {
                    SugarSettingRow(
                        title = "每日 %02d:%02d 概览".format(settings.dailyDigestHour, settings.dailyDigestMinute),
                        subtitle = if (settings.dailyDigestEnabled) {
                            "一条低优先级今日汇总，可关"
                        } else {
                            "已关闭；仍可点下面按钮手动生成"
                        },
                        icon = SugarIcons.Today,
                        trailing = {
                            Switch(
                                checked = settings.dailyDigestEnabled,
                                onCheckedChange = viewModel::setDailyDigestEnabled,
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                item {
                    SugarSettingRow(
                        title = "每日概览时间",
                        subtitle = TimeText.minutesOfDayLabel(
                            settings.dailyDigestHour * 60 + settings.dailyDigestMinute,
                        ) + " · 点击修改",
                        icon = SugarIcons.Clock,
                        onClick = { digestTimeDialogOpen = true },
                    )
                }
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page, vertical = 6.dp),
                    ) {
                        Text(
                            "每日概览提示级别",
                            color = colors.ink,
                            fontSize = 13.sp,
                        )
                        Spacer(Modifier.height(6.dp))
                        SugarChipFlow {
                            StrengthLevel.entries.forEach { level ->
                                SugarChip(
                                    text = level.label,
                                    selected = settings.dailyDigestStrength == level,
                                    onClick = { viewModel.setDailyDigestStrength(level) },
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            digestLevelDescription(settings.dailyDigestStrength),
                            color = colors.ink2,
                            fontSize = 11.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
                item {
                    SugarOutlineButton(
                        text = "立即生成今日概览",
                        onClick = viewModel::showDailyDigestNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SugarSpacing.page),
                        icon = SugarIcons.Today,
                    )
                }
                item {
                    SugarSettingRow(
                        title = "它会怎么烦你",
                        subtitle = "四档对照表与动效演示",
                        icon = SugarIcons.Info,
                        onClick = onLevelInfo,
                    )
                }
                item { DividerLine() }
                item { SugarSectionTitle("数据") }
                item {
                    SugarSettingRow("导出 JSON 备份", "任务、记录、配置与模拟位置完整导出", SugarIcons.Download) {
                        exportLauncher.launch("niupitang-backup.json")
                    }
                }
                item {
                    SugarSettingRow("导入 JSON", "覆盖同 id 数据，恢复配置与地点后重排", SugarIcons.Upload) {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    }
                }
                item {
                    SugarSettingRow("导出诊断信息", "最近 50 条提醒 + 最近崩溃记录，txt", SugarIcons.Info) {
                        diagnosticLauncher.launch("niupitang-diagnostics.txt")
                    }
                }
                item {
                    SugarSettingRow(
                        "应用配置包",
                        "内置钉钉/企微/飞书/微信；可填配置 URL 在线更新",
                        SugarIcons.Apps,
                        trailing = {
                            TextButton(onClick = viewModel::refreshAppLinks) {
                                Text("检查更新", color = colors.caramel, fontSize = 12.sp)
                            }
                        },
                    )
                }
                item {
                    Box(Modifier.padding(horizontal = SugarSpacing.page)) {
                        SugarTextField(
                            value = settings.appLinkConfigUrl ?: "",
                            onValueChange = { value -> viewModel.update { it.copy(appLinkConfigUrl = value.ifBlank { null }) } },
                            label = "配置包 URL（可选）",
                            placeholder = "https://…/applink.json",
                        )
                    }
                }
                item { DividerLine() }
                item { SugarSectionTitle("实验室与关于") }
                item {
                    SugarSettingRow(
                        "模拟定位",
                        "P2 可选模块，默认关闭，含风险声明",
                        SugarIcons.Location,
                        onClick = onLab,
                    )
                }
                item {
                    SugarSettingRow(
                        "发送诊断信息（需手动）",
                        if (settings.crashReportOptIn) {
                            "已开启：崩溃只存本地；导出诊断时再手动发送"
                        } else {
                            "已关闭：不保存崩溃日志；开启后才在本地留存"
                        },
                        SugarIcons.Info,
                        trailing = {
                            Switch(
                                checked = settings.crashReportOptIn,
                                onCheckedChange = { checked -> viewModel.update { it.copy(crashReportOptIn = checked) } },
                                colors = sugarSwitchColors(colors.caramel, colors.ink2, colors.surface2),
                            )
                        },
                    )
                }
                if (state.crashReportCount > 0) {
                    item {
                        SugarSettingRow(
                            "本地崩溃记录",
                            "已保存 ${state.crashReportCount} 条，导出诊断信息时附带最近一条",
                            SugarIcons.Info,
                            trailing = {
                                TextButton(onClick = viewModel::clearCrashReports) {
                                    Text("清除", color = colors.alert, fontSize = 12.sp)
                                }
                            },
                        )
                    }
                }
                item { SugarSettingRow("关于牛皮糖", "版本 ${AppVersion.NAME} · 隐私优先 · 数据在本机", SugarIcons.Info, onClick = onAbout) }
                item {
                    Text(
                        "本应用不会替你打卡、不会绕过风控；只负责提醒。开机重排、精确闹钟、电池白名单决定实际到达率。",
                        color = colors.ink2,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = SugarSpacing.page, vertical = 16.dp),
                    )
                }
            }
        }
    }

    quietTarget?.let { target ->
        val initial = if (target == 0) settings.quietStartMinute else settings.quietEndMinute
        QuietTimeDialog(
            initialMinute = initial,
            onDismiss = { quietTarget = null },
            onConfirm = { minute ->
                viewModel.update {
                    if (target == 0) it.copy(quietStartMinute = minute) else it.copy(quietEndMinute = minute)
                }
                quietTarget = null
            },
        )
    }
    state.digestPreview?.let { snapshot ->
        DailyDigestCardDialog(
            snapshot = snapshot,
            level = settings.dailyDigestStrength,
            onDismiss = viewModel::dismissDigestPreview,
        )
    }
    if (digestTimeDialogOpen) {
        QuietTimeDialog(
            initialMinute = settings.dailyDigestHour * 60 + settings.dailyDigestMinute,
            title = "设置每日概览时间",
            onDismiss = { digestTimeDialogOpen = false },
            onConfirm = { minute ->
                digestTimeDialogOpen = false
                viewModel.setDailyDigestTime(minute)
            },
        )
    }
    if (confirmDowngrade) {
        SugarConfirmDialog(
            title = "全部降为粘手？",
            message = "所有拉丝/糊住任务会降级并重排，之后仍可手动改回。",
            confirmText = "都降级",
            danger = true,
            onConfirm = {
                confirmDowngrade = false
                viewModel.downgradeAllTasks()
            },
            onDismiss = { confirmDowngrade = false },
        )
    }
    if (confirmVoiceWake) {
        SugarConfirmDialog(
            title = "开启语音唤醒？",
            message = "开启后，离开牛皮糖会显示一条常驻通知，并持续用系统语音服务听唤醒词" +
                "「${settings.voiceWakePhrase}」。唤醒后会先说「我在」再打开语音页。可能增加耗电；" +
                "系统语音服务可能联网，但牛皮糖不上传、不保存音频。只在需要时开启，随时可关。",
            confirmText = "开启",
            onConfirm = {
                confirmVoiceWake = false
                requestVoiceWakeEnable()
            },
            onDismiss = { confirmVoiceWake = false },
        )
    }
    if (wakePhraseDialogOpen) {
        WakePhraseDialog(
            value = wakePhraseDraft,
            onValueChange = { wakePhraseDraft = it },
            onDismiss = { wakePhraseDialogOpen = false },
            onConfirm = {
                viewModel.setVoiceWakePhrase(wakePhraseDraft)
                wakePhraseDialogOpen = false
            },
        )
    }
    voiceWaitDialogTarget?.let { target ->
        VoiceWaitDialog(
            title = if (target == 0) "语音输入等待" else "确认重问间隔",
            subtitle = if (target == 0) {
                "唤醒后多久没开口就结束这次语音输入。"
            } else {
                "没听到确认或重新说时，隔多久再问一次。"
            },
            options = if (target == 0) listOf(5, 10, 15, 20, 30) else listOf(5, 10, 15, 20),
            selected = if (target == 0) {
                settings.voiceInputWaitSeconds
            } else {
                settings.voiceConfirmWaitSeconds
            },
            onSelect = { seconds ->
                viewModel.update {
                    if (target == 0) {
                        it.copy(voiceInputWaitSeconds = seconds)
                    } else {
                        it.copy(voiceConfirmWaitSeconds = seconds)
                    }
                }
                voiceWaitDialogTarget = null
            },
            onDismiss = { voiceWaitDialogTarget = null },
        )
    }
    if (soundPickerOpen) {
        SugarSoundPickerDialog(
            title = "提醒声音",
            subtitle = "系统默认、系统铃声，或 17 条中性内置语音。",
            selectedKey = when {
                settings.soundUri == null -> SoundSelection.SYSTEM_DEFAULT
                BuiltInReminderSounds.fromSelection(settings.soundUri) != null -> settings.soundUri
                SoundSelection.isBuiltIn(settings.soundUri) -> SoundSelection.SYSTEM_DEFAULT
                else -> SugarSoundPickerKeys.SYSTEM_PICKER
            },
            options = settingsSoundOptions(
                context = context,
                defaultPreviewUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString(),
            ),
            onSelect = { option ->
                when (option.key) {
                    SoundSelection.SYSTEM_DEFAULT -> {
                        viewModel.update { it.copy(soundUri = null) }
                        soundPickerOpen = false
                    }
                    SugarSoundPickerKeys.SYSTEM_PICKER -> {
                        soundPickerOpen = false
                        val existing = settings.soundUri
                            ?.takeIf { !SoundSelection.isBuiltIn(it) }
                            ?.let(Uri::parse)
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                        }
                        ringtoneLauncher.launch(intent)
                    }
                    else -> {
                        viewModel.update { it.copy(soundUri = option.key) }
                        soundPickerOpen = false
                    }
                }
            },
            onDismiss = { soundPickerOpen = false },
            note = "内置语音用系统 TTS 在本地生成；首次启动或还没生成好时，提醒会先用系统默认闹钟音。",
        )
    }
}

private fun settingsSoundOptions(
    context: Context,
    defaultPreviewUri: String?,
): List<SugarSoundOption> = buildList {
    add(
        SugarSoundOption(
            key = SoundSelection.SYSTEM_DEFAULT,
            title = "系统默认闹钟音",
            subtitle = "跟随系统闹钟设置，不额外占空间",
            previewUri = defaultPreviewUri,
        ),
    )
    add(
        SugarSoundOption(
            key = SugarSoundPickerKeys.SYSTEM_PICKER,
            title = "选择系统铃声",
            subtitle = "打开手机铃声库挑选",
        ),
    )
    BuiltInReminderSounds.all.forEach { sound ->
        add(
            SugarSoundOption(
                key = SoundSelection.builtIn(sound.id),
                title = sound.title,
                subtitle = sound.line,
                previewUri = BuiltInReminderSounds.uri(context, sound)?.toString(),
                section = "牛皮糖语音",
            ),
        )
    }
}

private fun soundSubtitle(value: String?): String = when {
    value == null -> "系统默认闹钟音"
    SoundSelection.isBuiltIn(value) && BuiltInReminderSounds.fromSelection(value) != null ->
        "牛皮糖语音 · ${BuiltInReminderSounds.fromSelection(value)?.title ?: "已选择"}"
    SoundSelection.isBuiltIn(value) -> "内置语音 · 音频还没生成好，先用系统默认闹钟音"
    else -> "系统铃声 · 已自定义"
}

@Composable
private fun ThemeRow(selected: ThemeId, settings: com.niupitang.domain.model.AppSettings, viewModel: SettingsViewModel) {
    val themes = listOf(
        ThemeId.CARAMEL_PAPER to CaramelPaper,
        ThemeId.NIGHT_SUGAR to NightSugar,
        ThemeId.MINT_PAPER to MintPaper,
        ThemeId.INDIGO_NIGHT to IndigoNight,
        ThemeId.AURORA_NIGHT to AuroraNight,
        ThemeId.CUSTOM to ThemeDeriver.derive(
            Color(settings.customSeedArgb),
            Color(settings.customBgArgb),
            false,
        ),
    )
    val selectedPulse = rememberSugarBreath(
        durationMillis = 2200,
        label = "theme_selected",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SugarSpacing.page),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        themes.forEach { (id, palette) ->
            ThemeSwatch(
                id = id,
                palette = palette,
                selected = selected == id,
                pulse = selectedPulse,
                onClick = { viewModel.setTheme(id) },
            )
        }
    }
}

@Composable
private fun ThemeSwatch(
    id: ThemeId,
    palette: SugarColors,
    selected: Boolean,
    pulse: State<Float>,
    onClick: () -> Unit,
) {
    val current = LocalSugarColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .width(92.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(72.dp)
                .background(palette.bg, shape)
                .drawWithContent {
                    drawContent()
                    if (selected) {
                        val glow = pulse.value
                        val stroke = 2.dp.toPx()
                        drawRoundRect(
                            color = palette.caramel.copy(alpha = 0.62f + glow * 0.34f),
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(16.dp.toPx() - stroke / 2f),
                            style = Stroke(width = stroke),
                        )
                        drawLine(
                            color = palette.caramel.copy(alpha = 0.34f + glow * 0.34f),
                            start = Offset(size.width * 0.18f, stroke),
                            end = Offset(size.width * 0.52f, stroke),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                .padding(10.dp),
        ) {
            Box(
                Modifier
                    .size(22.dp)
                    .background(palette.caramel, RoundedCornerShape(7.dp)),
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .background(palette.malt, CircleShape),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            when (id) {
                ThemeId.CARAMEL_PAPER -> "焦糖纸"
                ThemeId.NIGHT_SUGAR -> "夜糖"
                ThemeId.MINT_PAPER -> "薄荷纸"
                ThemeId.INDIGO_NIGHT -> "靛蓝夜"
                ThemeId.AURORA_NIGHT -> "弥散光"
                ThemeId.CUSTOM -> "自定义"
            },
            color = if (selected) current.caramel else current.ink2,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun CustomColorCard(settings: com.niupitang.domain.model.AppSettings, viewModel: SettingsViewModel) {
    val colors = LocalSugarColors.current
    var seedText by remember(settings.customSeedArgb) { mutableStateOf(argbHex(settings.customSeedArgb)) }
    var bgText by remember(settings.customBgArgb) { mutableStateOf(argbHex(settings.customBgArgb)) }
    val seed = Color(settings.customSeedArgb)
    val bg = Color(settings.customBgArgb)
    val derived = ThemeDeriver.derive(seed, bg, false)
    val adjusted = derived.caramel.toArgbLong() != settings.customSeedArgb
    SugarCard(
        Modifier.fillMaxWidth().padding(horizontal = SugarSpacing.page),
        animatedEdge = true,
        edgeTint = derived.caramel,
        edgeShimmerOffset = 0.33f,
    ) {
        Text("自定义主题", style = SugarText.topTitle.copy(fontSize = 16.sp), color = colors.ink)
        Text("只改主色与底色两个锚点，其余由 LAB 推导并校验对比度。", color = colors.ink2, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        SugarTextField(
            value = seedText,
            onValueChange = { text ->
                seedText = text
                parseArgbOrNull(text)?.let { c -> viewModel.update { it.copy(customSeedArgb = c.toArgbLong()) } }
            },
            label = "主色 #AARRGGBB",
        )
        Spacer(Modifier.height(8.dp))
        SugarTextField(
            value = bgText,
            onValueChange = { text ->
                bgText = text
                parseArgbOrNull(text)?.let { c -> viewModel.update { it.copy(customBgArgb = c.toArgbLong()) } }
            },
            label = "底色 #AARRGGBB",
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0xFFC87A33, 0xFF4C7A5F, 0xFF7A93B8, 0xFF9B5B7A, 0xFFB07A2A, 0xFFC0452F).forEach { argb ->
                Box(
                    Modifier
                        .size(28.dp)
                        .background(Color(argb), CircleShape)
                        .clickable { viewModel.update { it.copy(customSeedArgb = argb) } }
                        .border(1.dp, colors.line, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Swatch("bg", derived.bg)
            Swatch("surface", derived.surface)
            Swatch("caramel", derived.caramel)
            Swatch("ink", derived.ink)
            Swatch("alert", derived.alert)
        }
        Text(
            "主色/底色对比度 ${"%.1f".format(derived.caramel.contrastRatio(bg))}:1" +
                if (adjusted) " · 已为可读性微调" else "",
            color = if (adjusted) colors.caramel else colors.ink2,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun Swatch(label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(26.dp).background(color, RoundedCornerShape(7.dp)).border(1.dp, LocalSugarColors.current.line, RoundedCornerShape(7.dp)))
        Text(label, color = LocalSugarColors.current.ink2, fontSize = 8.sp)
    }
}

private fun argbHex(value: Long): String = "#%08X".format(value)

private fun requestQuickTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(
            context,
            "当前系统不支持一键添加：下拉快捷设置 → 编辑 → 手动添加「牛皮糖」",
            Toast.LENGTH_LONG,
        ).show()
        return
    }
    val statusBar = context.getSystemService(Context.STATUS_BAR_SERVICE) as? StatusBarManager
    if (statusBar == null) {
        Toast.makeText(context, "系统没有快捷设置服务，请手动添加", Toast.LENGTH_LONG).show()
        return
    }
    val component = ComponentName(context.packageName, "com.niupitang.widget.SugarTileService")
    val iconRes = context.applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_menu_add
    runCatching {
        statusBar.requestAddTileService(
            component,
            "牛皮糖",
            Icon.createWithResource(context, iconRes),
            context.mainExecutor,
        ) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "磁贴已添加"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "磁贴已经在快捷设置里"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> "没有添加，请下拉快捷设置手动添加"
                else -> "系统返回结果：$result"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }.onFailure {
        Toast.makeText(context, "无法请求添加磁贴，请手动编辑快捷设置", Toast.LENGTH_LONG).show()
    }
}

private fun requestPinWidget(context: Context) {
    val manager = AppWidgetManager.getInstance(context)
    val component = ComponentName(context.packageName, "com.niupitang.widget.TodayWidgetProvider")
    val installed = runCatching {
        manager.getInstalledProviders().any { it.provider == component }
    }.getOrDefault(false)
    val requested = runCatching { manager.requestPinAppWidget(component, null, null) }
        .getOrDefault(false)
    val message = when {
        requested -> "系统会弹出添加小组件确认"
        !installed ->
            "系统还没识别到「牛皮糖 · 今日」小组件。请覆盖安装最新 APK 后重启手机，再长按桌面 → 小组件 里查看。"
        else ->
            "当前桌面不支持一键添加，请长按桌面空白处 → 小组件 → 找到「牛皮糖 · 今日」拖出来。"
    }
    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
}

private fun testShare(context: Context) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "这是牛皮糖快捷捕获测试：选我之后应该进入新建任务页")
    }
    runCatching {
        context.startActivity(
            Intent.createChooser(send, "选择「牛皮糖」测试快捷捕获")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }.onFailure {
        Toast.makeText(context, "系统没有可用的分享面板", Toast.LENGTH_LONG).show()
    }
}

private fun openQuickCapture(context: Context) {
    val intent = Intent().apply {
        setClassName(context.packageName, "com.niupitang.app.MainActivity")
        putExtra(QuickCaptureContract.EXTRA_QUICK_CAPTURE, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
        .onFailure {
            Toast.makeText(context, "打不开快捷新建页：${it.message}", Toast.LENGTH_LONG).show()
        }
}

@Composable
private fun DividerLine() {
    val colors = LocalSugarColors.current
    val shimmer = rememberSugarShimmer(durationMillis = 4800, label = "settings_divider")
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = SugarSpacing.page, vertical = 4.dp)
            .height(1.dp)
            .drawBehind {
                drawRect(colors.line)
                val band = size.width * 0.22f
                val startX = -band + (size.width + band * 2f) * shimmer.value
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            colors.caramel.copy(alpha = 0.5f),
                            Color.Transparent,
                        ),
                        start = Offset(startX, 0f),
                        end = Offset(startX + band, 0f),
                    ),
                )
            },
    )
}

@Composable
private fun sugarSwitchColors(checked: Color, uncheckedThumb: Color, uncheckedTrack: Color) =
    SwitchDefaults.colors(
        checkedThumbColor = LocalSugarColors.current.surface,
        checkedTrackColor = checked,
        uncheckedThumbColor = uncheckedThumb,
        uncheckedTrackColor = uncheckedTrack,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceWaitDialog(
    title: String,
    subtitle: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text(title, style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, color = colors.ink2, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            SugarChipFlow {
                options.forEach { seconds ->
                    SugarChip(
                        text = "$seconds 秒",
                        selected = selected == seconds,
                        onClick = { onSelect(seconds) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("关闭", color = colors.ink2) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WakePhraseDialog(
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val normalized = VoiceWakePhrase.normalizePhrase(value)
    val valid = VoiceWakePhrase.isValidPhrase(value)
    val repeated = VoiceWakePhrase.looksRepeated(value)
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text("设置唤醒词", style = SugarText.topTitle, color = colors.ink)
            Spacer(Modifier.height(6.dp))
            Text(
                "默认「${VoiceWakeContract.DEFAULT_WAKE_PHRASE}」。建议用两个词叠起来，越短越容易被日常聊天误触发。",
                color = colors.ink2,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            SugarTextField(
                value = value,
                onValueChange = onValueChange,
                label = "唤醒词",
                placeholder = VoiceWakeContract.DEFAULT_WAKE_PHRASE,
                singleLine = true,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    !valid -> "需要 ${VoiceWakePhrase.MIN_PHRASE_LENGTH}–${VoiceWakePhrase.MAX_PHRASE_LENGTH} 个字；只保留文字和数字，空格和标点会自动去掉"
                    repeated -> "将使用「$normalized」· 叠词更稳"
                    normalized.length <= VoiceWakePhrase.MAX_PHRASE_LENGTH / 2 ->
                        "将使用「$normalized」· 建议再叠一个词，例如「$normalized$normalized」"
                    else -> "将使用「$normalized」· 这个长度可以，但更建议用短叠词"
                },
                color = if (valid) colors.ink2 else colors.alert,
                fontSize = 11.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { onValueChange(VoiceWakeContract.DEFAULT_WAKE_PHRASE) },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Text("恢复默认", color = colors.caramel, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = onConfirm, enabled = valid) {
                    Text("保存", color = if (valid) colors.caramel else colors.ink2)
                }
            }
        }
    }
}

@Composable
private fun DailyDigestCardDialog(
    snapshot: DailyDigestSnapshot,
    level: StrengthLevel,
    onDismiss: () -> Unit,
) {
    val colors = LocalSugarColors.current
    Dialog(onDismissRequest = onDismiss) {
        SugarCard(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text(
                    "今日概览",
                    style = SugarText.topTitle.copy(fontSize = 18.sp),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    level.label,
                    color = colors.caramel,
                    fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (snapshot.count == 0) "今天没有待办，轻松一下" else "今天糖没黏上 ${snapshot.count} 件事",
                color = colors.ink,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(8.dp))
            if (snapshot.count == 0) {
                Text("今天干净，糖没黏上任何事。", color = colors.ink2, fontSize = 13.sp)
            } else {
                snapshot.lines.take(8).forEach { line ->
                    Row(Modifier.padding(vertical = 2.dp)) {
                        Text("·", color = colors.caramel, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(line, color = colors.ink2, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                if (snapshot.lines.size > 8) {
                    Text(
                        "…还有 ${snapshot.lines.size - 8} 件",
                        color = colors.ink2,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "提示级别：${level.label} · 系统通知已同时按该级别发送",
                color = colors.ink2,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            Spacer(Modifier.height(12.dp))
            SugarOutlineButton(
                text = "知道了",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun digestLevelDescription(level: StrengthLevel): String = when (level) {
    StrengthLevel.L1 -> "糖霜：只发一条低优先级静默通知，不打扰。"
    StrengthLevel.L2 -> "粘手：高优先级顶部弹出并振动，但不出声。"
    StrengthLevel.L3 -> "拉丝：全屏唤起并响系统闹钟音；没有全屏权限时会降级为高优先级通知。"
    StrengthLevel.L4 -> "糊住：全屏唤起 + 闹钟音，并尝试穿透勿扰（需授予勿扰访问权限）。"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietTimeDialog(
    initialMinute: Int,
    title: String = "设置静默时间",
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val colors = LocalSugarColors.current
    val state = androidx.compose.material3.rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = true,
    )
    Dialog(onDismissRequest = onDismiss) {
        SugarCard {
            Text(title, style = SugarText.topTitle, color = colors.ink)
            androidx.compose.material3.TimePicker(
                state = state,
                colors = androidx.compose.material3.TimePickerDefaults.colors(
                    clockDialColor = colors.surface2,
                    selectorColor = colors.caramel,
                    containerColor = colors.surface,
                    timeSelectorSelectedContainerColor = colors.caramel.copy(alpha = 0.18f),
                    timeSelectorSelectedContentColor = colors.caramel,
                    timeSelectorUnselectedContainerColor = colors.surface2,
                    timeSelectorUnselectedContentColor = colors.ink,
                ),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消", color = colors.ink2) }
                TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                    Text("确定", color = colors.caramel)
                }
            }
        }
    }
}
