package com.niupitang.feature.tasks

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import android.view.HapticFeedbackConstants
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.component.SugarCard
import com.niupitang.core.design.component.SugarChip
import com.niupitang.core.design.component.SugarChipFlow
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPageBackground
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.component.SugarTextField
import com.niupitang.core.design.component.SugarTopBar
import com.niupitang.core.design.component.rememberSugarBreath
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarSpacing
import com.niupitang.core.design.theme.SugarText
import com.niupitang.domain.model.RuleType
import com.niupitang.domain.model.StrengthLevel
import kotlinx.coroutines.delay

@Composable
fun VoiceTaskScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VoiceTaskViewModel = hiltViewModel(),
) {
    val colors = LocalSugarColors.current
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val localView = LocalView.current
    LaunchedEffect(state.phase) {
        if (state.phase == VoicePhase.LISTENING) {
            localView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
    val previewBringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(state.phase == VoicePhase.PREVIEW) {
        if (state.phase == VoicePhase.PREVIEW) {
            delay(120)
            previewBringIntoView.bringIntoView()
        }
    }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val grantedNow = granted ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        micGranted = grantedNow
        if (grantedNow) {
            viewModel.onPermissionGranted()
            viewModel.startListening()
        } else {
            viewModel.onPermissionDenied()
        }
    }

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
            if (text.isNullOrBlank()) {
                viewModel.onExternalSpeechError("系统语音没有返回内容，可以手动输入")
            } else {
                viewModel.onExternalSpeechResult(text)
            }
        }
    }

    val speechServicePackage = remember(context) { findSpeechServicePackage(context) }

    // 每次都重新查一遍：避免用户刚在系统设置里授权，页面里的旧状态还没刷新。
    val requestMic: () -> Unit = {
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        micGranted = grantedNow
        if (grantedNow) {
            viewModel.onPermissionGranted()
            viewModel.startListening()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val openAppSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }

    // 语音唤醒服务带来的「唤醒词后面那句话」只消费一次；空文本表示只说了唤醒词。
    val wakeLaunch = remember(viewModel) { viewModel.consumeWakeLaunch() }
    LaunchedEffect(wakeLaunch) {
        val launch = wakeLaunch ?: return@LaunchedEffect
        viewModel.startConversation()
        if (launch.text.isNotBlank()) {
            viewModel.onExternalSpeechResult(launch.text)
        } else {
            requestMic()
        }
    }

    val startSystemSpeech: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "zh-CN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "说一句，例如：明天早上八点提醒我交房租")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        }
        runCatching { systemSpeechLauncher.launch(intent) }
            .onFailure {
                viewModel.onExternalSpeechError("没有可用的系统语音输入，先用输入框吧")
            }
    }

    val openSpeechServiceSettings: () -> Unit = {
        val pkg = speechServicePackage
        if (pkg.isNullOrBlank()) {
            openAppSettings()
        } else {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:$pkg"),
                    ),
                )
            }.onFailure { openAppSettings() }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val grantedNow = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                ) == PackageManager.PERMISSION_GRANTED
                micGranted = grantedNow
                if (grantedNow) viewModel.onPermissionGranted()
                viewModel.refreshRecognizerAvailability()
            } else if (event == Lifecycle.Event.ON_STOP) {
                // 离开 App 时释放麦克风，后台语音唤醒才能重新拿到它。
                viewModel.releaseRecognizer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.releaseRecognizer()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is VoiceEffect.Saved -> {
                    Toast.makeText(
                        context,
                        effect.message ?: "已创建：${effect.title}",
                        if (effect.message != null) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
                    ).show()
                    onSaved()
                }
                VoiceEffect.OpenEditor -> onOpenEditor()
            }
        }
    }

    SugarPageBackground(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            SugarTopBar("语音加任务", onBack = onBack)
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = SugarSpacing.page)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(SugarSpacing.cardGap),
            ) {
                ListenCard(
                    state = state,
                    micGranted = micGranted,
                    onMic = {
                        if (state.phase == VoicePhase.LISTENING) {
                            viewModel.stopListening()
                        } else if (state.recognizerAvailable) {
                            requestMic()
                        }
                    },
                    onRetryPermission = requestMic,
                    onOpenSettings = openAppSettings,
                    onSystemSpeech = startSystemSpeech,
                    onOpenSpeechServiceSettings = openSpeechServiceSettings,
                    onExitConversation = viewModel::cancelConversation,
                )

                state.draft?.let { draft ->
                    PreviewCard(
                        state = state,
                        draft = draft,
                        onTitleChange = viewModel::updateTitle,
                        onConfirm = viewModel::confirm,
                        onEdit = viewModel::openEditor,
                        onRetry = {
                            viewModel.reset()
                            if (state.recognizerAvailable) requestMic()
                        },
                        onVoiceConfirm = viewModel::requestVoiceConfirmation,
                        onExitConversation = viewModel::cancelConversation,
                        modifier = Modifier.bringIntoViewRequester(previewBringIntoView),
                    )
                }

                ManualCard(
                    value = state.manualText,
                    onValueChange = viewModel::updateManualText,
                    onParse = viewModel::parseManualText,
                    onExample = viewModel::parseExample,
                    enabled = state.phase != VoicePhase.SAVING,
                )

                Text(
                    "语音识别由系统服务完成；设备支持时会优先使用离线识别。没听清或不想说，直接打字也能用。" +
                        "语音唤醒只在离开 App 后生效；在这个页面直接说要提醒什么就好。",
                    color = colors.ink2,
                    fontSize = 11.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ListenCard(
    state: VoiceUiState,
    micGranted: Boolean,
    onMic: () -> Unit,
    onRetryPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onSystemSpeech: () -> Unit,
    onOpenSpeechServiceSettings: () -> Unit,
    onExitConversation: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val listening = state.phase == VoicePhase.LISTENING
    val micEnabled = state.recognizerAvailable &&
        state.phase != VoicePhase.PROCESSING &&
        state.phase != VoicePhase.SAVING &&
        state.phase != VoicePhase.SAVED
    val breath by rememberSugarBreath(active = listening, durationMillis = 1100, label = "voice_mic")
    val scale by animateFloatAsState(if (listening) 1.08f else 1f, label = "voice_mic_scale")

    SugarCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(20.dp),
        animatedEdge = listening,
    ) {
        Box(
            Modifier.fillMaxWidth().height(92.dp),
            contentAlignment = Alignment.Center,
        ) {
            MascotSugar(
                stretch = if (listening) 1.32f else 1.1f,
                alertTint = state.error != null,
                modifier = Modifier.fillMaxWidth().height(64.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = statusTitle(state),
            style = SugarText.topTitle,
            color = if (state.error != null) colors.alert else colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = statusSubtitle(state, micGranted),
            color = colors.ink2,
            fontSize = 12.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (listening) {
            Spacer(Modifier.height(10.dp))
            VoiceBars(level = state.rmsLevel)
        }
        Spacer(Modifier.height(16.dp))
        Box(
            Modifier
                .align(Alignment.CenterHorizontally)
                .size(100.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .drawBehind {
                    if (listening) {
                        drawCircle(
                            color = colors.caramel.copy(alpha = 0.10f + breath * 0.14f),
                            radius = size.minDimension / 2f + 10.dp.toPx(),
                        )
                    }
                }
                .clip(CircleShape)
                .background(if (micEnabled) colors.caramel else colors.surface2)
                .clickable(enabled = micEnabled, onClick = onMic),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                SugarIcons.Mic,
                contentDescription = if (listening) "停止录音" else "开始语音输入",
                tint = if (micEnabled) colors.surface else colors.ink2,
                modifier = Modifier.size(38.dp),
            )
        }
        Spacer(Modifier.height(12.dp))

        val liveText = state.partialText.ifBlank { state.transcript }
        if (liveText.isNotBlank()) {
            Text(
                text = if (listening) "“$liveText”" else "你说：$liveText",
                color = colors.ink,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        if (state.draft == null) {
            state.error?.let { message ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(SugarTextShape)
                        .background(colors.alert.copy(alpha = 0.10f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    Text(message, color = colors.alert, fontSize = 12.sp, lineHeight = 18.sp)
                }
                if (state.phase == VoicePhase.IDLE &&
                    !state.permissionBlocked &&
                    micGranted &&
                    state.recognizerAvailable
                ) {
                    TextButton(onClick = onMic) {
                        Text("再说一次", color = colors.caramel, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        if (state.permissionBlocked) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRetryPermission) {
                    Text("重新检查权限", color = colors.caramel, fontSize = 12.sp)
                }
                TextButton(onClick = onOpenSettings) {
                    Text("去系统设置", color = colors.ink2, fontSize = 12.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSystemSpeech) {
                    Text("系统语音输入", color = colors.caramel, fontSize = 12.sp)
                }
                TextButton(onClick = onOpenSpeechServiceSettings) {
                    Text("语音服务设置", color = colors.ink2, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
        } else if (!micGranted) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRetryPermission) {
                    Text("重新检查权限", color = colors.caramel, fontSize = 12.sp)
                }
                TextButton(onClick = onOpenSettings) {
                    Text("去系统设置", color = colors.ink2, fontSize = 12.sp)
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSystemSpeech) {
                    Text("系统语音输入", color = colors.caramel, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
        } else if (!state.recognizerAvailable) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSystemSpeech) {
                    Text("系统语音输入", color = colors.caramel, fontSize = 12.sp)
                }
                TextButton(onClick = onOpenSpeechServiceSettings) {
                    Text("语音服务设置", color = colors.ink2, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        if (state.conversation) {
            TextButton(
                onClick = onExitConversation,
                enabled = state.phase != VoicePhase.SAVING && state.phase != VoicePhase.SAVED,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("退出语音", color = colors.ink2, fontSize = 12.sp)
            }
        }

        Text(
            text = if (listening) {
                if (state.awaitingConfirmation) {
                    if (state.countdownSeconds > 0) {
                        "说「确定」设置，或者说「重新说」· ${state.countdownSeconds} 秒后我再问"
                    } else {
                        "说「确定」设置，或者说「重新说」"
                    }
                } else {
                    "也可以点麦克风提前结束"
                }
            } else {
                when {
                    state.recognizerAvailable && micGranted ->
                        "点麦克风开始 · 说完会自动结束，也可以点一下停止"
                    state.recognizerAvailable ->
                        "第一次使用需要允许麦克风"
                    else ->
                        "系统语音识别不可用，可用下面的输入框或系统语音输入"
                }
            },
            color = colors.ink2,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun VoiceBars(level: Float) {
    val colors = LocalSugarColors.current
    val animated by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        label = "voice_rms",
    )
    val pattern = listOf(0.42f, 0.68f, 0.95f, 0.58f, 0.82f, 0.5f, 0.34f)
    Row(
        Modifier.fillMaxWidth().height(28.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pattern.forEach { weight ->
            val barHeight = (6f + 22f * weight * (0.35f + 0.65f * animated)).dp
            Box(
                Modifier
                    .width(4.dp)
                    .height(barHeight)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.caramel.copy(alpha = 0.45f + 0.45f * animated)),
            )
        }
    }
}

@Composable
private fun PreviewCard(
    state: VoiceUiState,
    draft: com.niupitang.domain.usecase.VoiceTaskDraft,
    onTitleChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onEdit: () -> Unit,
    onRetry: () -> Unit,
    onVoiceConfirm: () -> Unit,
    onExitConversation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalSugarColors.current
    SugarCard(
        modifier = modifier.fillMaxWidth(),
        animatedEdge = true,
    ) {
        Text("听懂了，确认一下", style = SugarText.topTitle, color = colors.ink)
        Spacer(Modifier.height(10.dp))
        SugarTextField(
            value = state.title,
            onValueChange = onTitleChange,
            label = "任务标题",
            placeholder = "要提醒你做什么",
        )
        Spacer(Modifier.height(10.dp))
        PreviewRow("时间", draft.summary)
        PreviewRow("强度", strengthText(draft.task.strengthLevel))
        draft.task.appLabel?.let { PreviewRow("拉起", it) }
        if (draft.task.preAlertMinutes > 0) {
            PreviewRow("提前", "${draft.task.preAlertMinutes} 分钟")
        }
        if (draft.task.ruleType == RuleType.WEEKLY && draft.task.weekdaysMask != 0) {
            PreviewRow("重复", weekdayText(draft.task.weekdaysMask))
        }
        draft.warnings.forEach { warning ->
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(SugarTextShape)
                    .background(colors.caramel.copy(alpha = 0.10f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(warning, color = colors.caramel, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        state.error?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(message, color = colors.alert, fontSize = 12.sp, lineHeight = 18.sp)
        }
        if (state.conversation) {
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.awaitingConfirmation) {
                    if (state.countdownSeconds > 0) {
                        "正在听确认：说「确定」设置，或者说「重新说」· ${state.countdownSeconds} 秒后我再问"
                    } else {
                        "正在听确认：说「确定」设置，或者说「重新说」"
                    }
                } else {
                    "语音确认：说「确定」设置，或者说「重新说」"
                },
                color = colors.caramel,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
        if (state.phase == VoicePhase.SAVED) {
            state.assistantPrompt?.let { prompt ->
                Spacer(Modifier.height(8.dp))
                Text(prompt, color = colors.caramel, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        SugarPrimaryButton(
            text = if (state.phase == VoicePhase.SAVING) "正在黏上去…" else "确认创建",
            onClick = onConfirm,
            enabled = state.phase != VoicePhase.SAVING && state.phase != VoicePhase.SAVED,
            icon = SugarIcons.Check,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.conversation) {
            Spacer(Modifier.height(8.dp))
            SugarOutlineButton(
                text = if (state.awaitingConfirmation) "正在听确认…" else "语音确认",
                onClick = onVoiceConfirm,
                enabled = state.phase != VoicePhase.SAVING &&
                    state.phase != VoicePhase.SAVED &&
                    !state.awaitingConfirmation,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
        SugarOutlineButton(
            text = "去完整编辑",
            onClick = onEdit,
            enabled = state.phase != VoicePhase.SAVING && state.phase != VoicePhase.SAVED,
            modifier = Modifier.fillMaxWidth(),
        )
        TextButton(
            onClick = onRetry,
            enabled = state.phase != VoicePhase.SAVING && state.phase != VoicePhase.SAVED,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            Text("重新说", color = colors.ink2, fontSize = 12.sp)
        }
        if (state.conversation) {
            TextButton(
                onClick = onExitConversation,
                enabled = state.phase != VoicePhase.SAVING && state.phase != VoicePhase.SAVED,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("退出语音", color = colors.ink2, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ManualCard(
    value: String,
    onValueChange: (String) -> Unit,
    onParse: () -> Unit,
    onExample: (String) -> Unit,
    enabled: Boolean,
) {
    val colors = LocalSugarColors.current
    SugarCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("也可以直接打字", style = SugarText.topTitle, color = colors.ink, modifier = Modifier.weight(1f))
            Text("同样会先确认", color = colors.ink2, fontSize = 11.sp)
        }
        Spacer(Modifier.height(8.dp))
        SugarTextField(
            value = value,
            onValueChange = onValueChange,
            label = "一句话描述",
            placeholder = "例如：明天早上八点提醒我交房租",
            singleLine = false,
            minLines = 2,
        )
        Spacer(Modifier.height(8.dp))
        SugarOutlineButton(
            text = "解析这段文字",
            onClick = onParse,
            enabled = value.isNotBlank() && enabled,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text("不知道怎么说？点一个试试", color = colors.ink2, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        SugarChipFlow {
            listOf(
                "明天早上八点提醒我交房租",
                "每天下午三点提醒我喝水",
                "每周三晚上八点提醒我开会",
            ).forEach { example ->
                SugarChip(
                    text = example,
                    selected = false,
                    onClick = { if (enabled) onExample(example) },
                )
            }
        }
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    val colors = LocalSugarColors.current
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            color = colors.ink2,
            fontSize = 12.sp,
            modifier = Modifier.width(42.dp),
        )
        Text(value, color = colors.ink, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Suppress("DEPRECATION")
private fun findSpeechServicePackage(context: android.content.Context): String? {
    return runCatching {
        context.packageManager.queryIntentServices(
            Intent("android.speech.RecognitionService"),
            0,
        ).firstOrNull()?.serviceInfo?.packageName
    }.getOrNull()
}

private fun statusTitle(state: VoiceUiState): String = when (state.phase) {
    VoicePhase.LISTENING -> if (state.awaitingConfirmation) "正在听确认…" else "正在听…"
    VoicePhase.PROCESSING -> "正在理清糖丝…"
    VoicePhase.PREVIEW -> "听懂了，检查一下"
    VoicePhase.SAVING -> "正在黏上去…"
    VoicePhase.SAVED -> "已经黏上了"
    VoicePhase.IDLE -> if (state.error != null) "差一点" else "点一下，说一句"
}

private fun statusSubtitle(state: VoiceUiState, micGranted: Boolean): String = when (state.phase) {
    VoicePhase.LISTENING ->
        if (state.awaitingConfirmation) {
            if (state.countdownSeconds > 0) {
                "说「确定」或「重新说」· ${state.countdownSeconds} 秒后我再问一次"
            } else {
                "说「确定」设置，或者说「重新说」"
            }
        } else if (state.countdownSeconds > 0) {
            "我在听 · ${state.countdownSeconds} 秒内没有声音会结束"
        } else {
            "我在听，说完会自动结束"
        }
    VoicePhase.PROCESSING -> "马上就好"
    VoicePhase.PREVIEW ->
        if (state.conversation) "说「确定」设置，或者点下面的语音确认" else "时间、重复和标题都可以再改"
    VoicePhase.SAVING -> "马上就好"
    VoicePhase.SAVED -> "到点它会自己找上门"
    VoicePhase.IDLE -> when {
        state.permissionBlocked -> "检查系统麦克风总开关、系统语音服务权限，或改用系统语音输入"
        state.error != null -> "再说一次，或者直接打字"
        !state.recognizerAvailable -> "先用键盘输入，或点系统语音输入"
        !micGranted -> "允许麦克风后，点一下就能说"
        else -> "比如：明天早上八点提醒我交房租"
    }
}

private fun strengthText(level: StrengthLevel): String = "${level.name} · ${level.label}"

private fun weekdayText(mask: Int): String {
    val names = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    return names.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.joinToString("、")
}

private val SugarTextShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
