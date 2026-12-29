package com.niupitang.feature.tasks

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarSoundOption
import com.niupitang.core.design.component.SugarSoundPickerDialog
import com.niupitang.core.design.component.SugarSoundPickerKeys
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.domain.model.SoundSelection
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.service.alarmcore.BuiltInReminderSounds
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorScreen(
    wizardLevelName: String?,
    onWizardConsumed: () -> Unit,
    onOpenWizard: () -> Unit,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = LocalSugarColors.current
    val task = state.task
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showTimePicker by remember { mutableStateOf(false) }
    var dateTarget by remember { mutableStateOf<DateTarget?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }
    var pendingLevel by remember { mutableStateOf<StrengthLevel?>(null) }
    var showLevelIntro by remember { mutableStateOf(false) }
    var showL4Warning by remember { mutableStateOf(false) }
    var showFullScreenGate by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf(false) }
    var showSoundPicker by remember { mutableStateOf(false) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        @Suppress("DEPRECATION")
        val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        viewModel.update {
            it.copy(
                soundUri = when {
                    uri == null || uri == defaultUri -> SoundSelection.SYSTEM_DEFAULT
                    else -> uri.toString()
                },
            )
        }
    }

    fun attemptSave() {
        if (task.strengthLevel >= StrengthLevel.L3 && !fullScreenAllowed(context)) {
            pendingSave = true
            showFullScreenGate = true
        } else {
            viewModel.save()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && pendingSave && fullScreenAllowed(context)) {
                pendingSave = false
                showFullScreenGate = false
                viewModel.save()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditorEffect.Saved -> onSaved()
                is EditorEffect.Message -> Unit
            }
        }
    }
    LaunchedEffect(wizardLevelName) {
        if (wizardLevelName != null) {
            runCatching { StrengthLevel.valueOf(wizardLevelName) }.getOrNull()?.let { viewModel.setStrength(it) }
            onWizardConsumed()
        }
    }

    fun requestLevel(level: StrengthLevel) {
        val needsIntro = (level == StrengthLevel.L3 || level == StrengthLevel.L4) && !state.settings.levelIntroShown
        when {
            needsIntro -> {
                pendingLevel = level
                showLevelIntro = true
            }
            level == StrengthLevel.L4 && !state.settings.l4WarningAccepted -> {
                pendingLevel = level
                showL4Warning = true
            }
            else -> viewModel.setStrength(level)
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar(
                title = if (state.isNew) "新建任务" else "编辑任务",
                onBack = onBack,
                actions = {
                    TextButton(onClick = ::attemptSave, enabled = !state.saving) {
                        Text(if (state.saving) "保存中" else "保存", color = colors.caramel)
                    }
                },
            )
            LazyColumn(
                contentPadding = PaddingValues(start = SugarSpacing.page, end = SugarSpacing.page, bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { GoalSection(task, viewModel::update) }
                item {
                    WhenSection(
                        task = task,
                        update = viewModel::update,
                        relativeMode = state.relativeMode,
                        relativeTotalMinutes = state.relativeTotalMinutes,
                        onRelativeMode = viewModel::setRelativeMode,
                        onRelativeTotalMinutes = viewModel::setRelativeTotalMinutes,
                        onPickTime = { showTimePicker = true },
                        onPickDate = { dateTarget = it },
                        onRuleType = viewModel::setRuleType,
                    )
                }
                item {
                    StrengthSection(
                        task = task,
                        update = viewModel::update,
                        onRequestLevel = ::requestLevel,
                        onOpenWizard = onOpenWizard,
                        onAutoEscalate = { checked -> viewModel.update { it.copy(autoEscalate = checked) } },
                        onPickEndDate = { dateTarget = DateTarget.END },
                    )
                }
                item { ReminderReliabilityCard(task.strengthLevel) }
                item { NagSection(task, viewModel::update) }
                item {
                    SoundSection(
                        taskSound = task.soundUri,
                        globalSound = state.settings.soundUri,
                        muted = task.muted,
                        onMutedChange = { checked -> viewModel.update { it.copy(muted = checked) } },
                        onPick = { showSoundPicker = true },
                        onReset = { viewModel.update { it.copy(soundUri = null) } },
                    )
                }
                item {
                    FullscreenStyleSection(
                        task = task,
                        styles = state.reminderStyles,
                        settings = state.settings,
                        update = viewModel::update,
                    )
                }
                item {
                    LaunchSection(
                        task = task,
                        installedApps = state.installedApps,
                        presets = state.presets,
                        update = viewModel::update,
                        onPickApp = { showAppPicker = true },
                    )
                }
                if (state.error != null) {
                    item {
                        Text(state.error ?: "", color = colors.alert, modifier = Modifier.padding(4.dp))
                    }
                }
                item {
                    SugarPrimaryButton(
                        text = if (state.isNew) "保存并开始黏" else "保存修改",
                        onClick = ::attemptSave,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.saving,
                    )
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialHour = task.triggerHour,
            initialMinute = task.triggerMinute,
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                viewModel.update { it.copy(triggerHour = hour, triggerMinute = minute) }
                showTimePicker = false
            },
        )
    }
    dateTarget?.let { target ->
        DatePickerDialog(
            initial = when (target) {
                DateTarget.START -> task.startDate
                DateTarget.END -> task.endDate
            } ?: LocalDate.now(),
            onDismiss = { dateTarget = null },
            onConfirm = { date ->
                viewModel.update {
                    when (target) {
                        DateTarget.START -> it.copy(startDate = date)
                        DateTarget.END -> it.copy(endDate = date)
                    }
                }
                dateTarget = null
            },
        )
    }
    if (showAppPicker) {
        AppPickerDialog(
            apps = state.installedApps,
            selected = task.appPackage,
            onDismiss = { showAppPicker = false },
            onSelect = { app ->
                viewModel.selectApp(app)
                showAppPicker = false
            },
        )
    }
    if (showLevelIntro) {
        AlertDialog(
            onDismissRequest = { showLevelIntro = false },
            containerColor = colors.surface,
            title = { Text("它会怎么烦你", color = colors.ink) },
            text = {
                Text(
                    "拉丝档会弹全屏页、渐强闹钟音并尝试拉起目标应用；糊住档还会穿透勿扰、每次解锁复现，且必须长按 + 二次确认。只有完成、稍后、跳过今天能让它停。",
                    color = colors.ink2,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLevelIntro = false
                    viewModel.markLevelIntroShown()
                    val level = pendingLevel
                    if (level == StrengthLevel.L4 && !state.settings.l4WarningAccepted) {
                        showL4Warning = true
                    } else if (level != null) {
                        viewModel.setStrength(level)
                    }
                }) { Text("知道了，继续", color = colors.caramel) }
            },
            dismissButton = {
                TextButton(onClick = { showLevelIntro = false; pendingLevel = null }) {
                    Text("算了", color = colors.ink2)
                }
            },
        )
    }
    if (showL4Warning) {
        AlertDialog(
            onDismissRequest = { showL4Warning = false },
            containerColor = colors.surface,
            title = { Text("糊住档会穿透勿扰", color = colors.alert) },
            text = {
                Text(
                    "这一档无法划掉，锁屏也会弹，必须长按后再二次确认才能结束。必须设置总次数或截止日期；同一时间最多 2 条。\n\n同意后，请在下方「怎么催」卡片的「结束条件」里填写，至少填一项，否则保存会被拦下。",
                    color = colors.ink2,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showL4Warning = false
                    viewModel.acceptL4Warning()
                    pendingLevel?.let { viewModel.setStrength(it) }
                }) { Text("我明确同意", color = colors.alert) }
            },
            dismissButton = {
                TextButton(onClick = { showL4Warning = false; pendingLevel = null }) {
                    Text("不开了", color = colors.ink2)
                }
            },
        )
    }
    if (showFullScreenGate) {
        AlertDialog(
            onDismissRequest = { showFullScreenGate = false; pendingSave = false },
            containerColor = colors.surface,
            title = { Text("先放行全屏提醒？", color = colors.ink) },
            text = {
                Text(
                    "拉丝、糊住档需要「全屏通知」权限才能自动弹出提醒页。Android 14 起默认关闭；不开也能保存，但后台到点只会响铃和留常驻通知。",
                    color = colors.ink2,
                    lineHeight = 21.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showFullScreenGate = false
                    openFullScreenSettings(context)
                }) { Text("去开启全屏", color = colors.caramel) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showFullScreenGate = false
                    pendingSave = false
                    viewModel.save()
                }) { Text("先保存，只响铃", color = colors.ink2) }
            },
        )
    }
    if (showSoundPicker) {
        SugarSoundPickerDialog(
            title = "这条任务的声音",
            subtitle = "默认跟随全局；也可以只给这条任务换一个声音。",
            selectedKey = when {
                task.soundUri == null -> SugarSoundPickerKeys.INHERIT
                task.soundUri == SoundSelection.SYSTEM_DEFAULT -> SoundSelection.SYSTEM_DEFAULT
                SoundSelection.isBuiltIn(task.soundUri) &&
                    BuiltInReminderSounds.fromSelection(task.soundUri) != null -> task.soundUri
                SoundSelection.isBuiltIn(task.soundUri) -> SoundSelection.SYSTEM_DEFAULT
                else -> SugarSoundPickerKeys.SYSTEM_PICKER
            },
            options = taskSoundOptions(
                context = context,
                globalSound = state.settings.soundUri,
                defaultPreviewUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString(),
            ),
            onSelect = { option ->
                when (option.key) {
                    SugarSoundPickerKeys.INHERIT ->
                        viewModel.update { it.copy(soundUri = null) }
                    SoundSelection.SYSTEM_DEFAULT ->
                        viewModel.update { it.copy(soundUri = SoundSelection.SYSTEM_DEFAULT) }
                    SugarSoundPickerKeys.SYSTEM_PICKER -> {
                        val existing = task.soundUri
                            ?.takeIf {
                                !SoundSelection.isBuiltIn(it) &&
                                    it != SoundSelection.SYSTEM_DEFAULT
                            }
                            ?.let(Uri::parse)
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existing)
                        }
                        ringtoneLauncher.launch(intent)
                    }
                    else -> viewModel.update { it.copy(soundUri = option.key) }
                }
                showSoundPicker = false
            },
            onDismiss = { showSoundPicker = false },
            note = "只覆盖这条任务的提醒音；内置语音由系统 TTS 本地生成，还没生成好时先用系统默认闹钟音。",
        )
    }
}

private fun taskSoundOptions(
    context: Context,
    globalSound: String?,
    defaultPreviewUri: String?,
): List<SugarSoundOption> = buildList {
    add(
        SugarSoundOption(
            key = SugarSoundPickerKeys.INHERIT,
            title = "跟随全局",
            subtitle = "当前全局：${selectionLabel(globalSound)}",
            previewUri = globalPreviewUri(context, globalSound, defaultPreviewUri),
        ),
    )
    add(
        SugarSoundOption(
            key = SoundSelection.SYSTEM_DEFAULT,
            title = "系统默认闹钟音",
            subtitle = "这条任务固定使用系统默认，不受全局影响",
            previewUri = defaultPreviewUri,
            section = "系统声音",
        ),
    )
    add(
        SugarSoundOption(
            key = SugarSoundPickerKeys.SYSTEM_PICKER,
            title = "选择系统铃声",
            subtitle = "打开手机铃声库挑选",
            section = "系统声音",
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

private fun globalPreviewUri(
    context: Context,
    globalSound: String?,
    defaultPreviewUri: String?,
): String? =
    BuiltInReminderSounds.fromSelection(globalSound)?.let {
        BuiltInReminderSounds.uri(context, it)?.toString()
    } ?: globalSound
        ?.takeIf { !SoundSelection.isBuiltIn(it) && it != SoundSelection.SYSTEM_DEFAULT }
        ?: defaultPreviewUri
