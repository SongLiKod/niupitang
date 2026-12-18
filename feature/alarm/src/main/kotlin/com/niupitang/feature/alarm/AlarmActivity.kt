package com.niupitang.feature.alarm

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.AlarmDisplayState
import com.niupitang.core.common.TimeText
import com.niupitang.core.design.alarm.AlarmTensionBar
import com.niupitang.core.design.alarm.AlarmVisualScene
import com.niupitang.core.design.component.HoldToComplete
import com.niupitang.core.design.component.TapToComplete
import com.niupitang.core.design.component.SugarConfirmDialog
import com.niupitang.core.design.component.SugarOutlineButton
import com.niupitang.core.design.component.SugarPrimaryButton
import com.niupitang.core.design.icon.SugarIcons
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.core.design.theme.SugarText
import com.niupitang.core.design.theme.SugarTheme
import com.niupitang.domain.engine.AckMode
import com.niupitang.domain.engine.StrengthPolicy
import com.niupitang.domain.model.TaskState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration

@AndroidEntryPoint
class AlarmActivity : ComponentActivity() {

    private val viewModel: AlarmViewModel by viewModels()
    private var displayTaskId: Long = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        displayTaskId = intent.getLongExtra("taskId", -1L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            SugarTheme(
                themeId = state.settings.themeId,
                themeMode = state.settings.themeMode,
                customSeedArgb = state.settings.customSeedArgb,
                customBgArgb = state.settings.customBgArgb,
            ) {
                LaunchedEffect(viewModel) {
                    viewModel.effects.collect { effect ->
                        when (effect) {
                            is AlarmEffect.Finish -> finish()
                            is AlarmEffect.Message -> Unit
                        }
                    }
                }
                // 如果用户从通知或悬浮窗完成/稍后/跳过，后台页面也必须立刻消失，
                // 不能留下一个已经过期的提醒页。
                var sawAwaitingAck by remember { mutableStateOf(false) }
                LaunchedEffect(state.task?.state) {
                    when (val taskState = state.task?.state) {
                        TaskState.AWAITING_ACK -> sawAwaitingAck = true
                        null -> Unit
                        else -> if (sawAwaitingAck) finish()
                    }
                }
                // 悬浮窗/通知完成时，可能这个 Activity 还藏在后面没拿到焦点；
                // 每秒检查一次全局「已处理」标记，保证它不会在悬浮窗关闭后露出来。
                LaunchedEffect(state.now) {
                    if (AlarmDisplayState.isDismissed(displayTaskId)) finish()
                }
                AlarmScreen(
                    state = state,
                    onComplete = viewModel::complete,
                    onSnooze = viewModel::snooze,
                    onSkip = viewModel::skipToday,
                    onGiveUp = viewModel::giveUp,
                    onLaunchApp = viewModel::launchApp,
                    onFinish = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val next = intent.getLongExtra("taskId", -1L)
        if (next > 0L && next != displayTaskId) {
            AlarmDisplayState.clear(displayTaskId)
            val restart = Intent(this, AlarmActivity::class.java).apply {
                putExtras(intent)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            finish()
            Handler(Looper.getMainLooper()).postDelayed({
                runCatching { startActivity(restart) }
            }, 180L)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        // 只有真正拿到窗口焦点才认为全屏页可见。锁屏被系统挡住时，Activity 也可能
        // 走到 onResume，但仍然看不见；这时必须让悬浮窗兜底继续显示。
        if (hasFocus) {
            AlarmDisplayState.markShown(displayTaskId)
        } else {
            AlarmDisplayState.clear(displayTaskId)
        }
        super.onWindowFocusChanged(hasFocus)
    }

    override fun onUserLeaveHint() {
        // 用户主动回桌面/切走：下一次催办需要重新尝试全屏，不能一直认为还在前台。
        AlarmDisplayState.clear(displayTaskId)
        super.onUserLeaveHint()
    }

    override fun onDestroy() {
        AlarmDisplayState.clear(displayTaskId)
        super.onDestroy()
    }
}

@Composable
private fun AlarmScreen(
    state: AlarmUiState,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit,
    onGiveUp: () -> Unit,
    onLaunchApp: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = LocalSugarColors.current
    val task = state.task
    BackHandler { }
    var confirmSecond by remember { mutableStateOf(false) }
    var confirmGiveUp by remember { mutableStateOf(false) }
    var celebrating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val presentation = state.presentation
    val ackMode = presentation?.ackMode ?: AckMode.TAP
    val interval = task?.let { StrengthPolicy.interval(it, state.attempt + 1) } ?: Duration.ofMinutes(1)
    val firedAt = task?.lastFireAt
    val elapsed = firedAt?.let { Duration.between(it, state.now).seconds.coerceAtLeast(0) } ?: 0
    val intervalSeconds = interval.seconds.coerceAtLeast(1)
    val nextNag = (intervalSeconds - elapsed % intervalSeconds).coerceAtLeast(0)
    val tension = if (firedAt == null) {
        0f
    } else {
        (elapsed % intervalSeconds).toFloat() / intervalSeconds
    }
    val completeWithEffect: () -> Unit = {
        if (!celebrating) {
            celebrating = true
            scope.launch {
                delay(760)
                onComplete()
            }
        }
    }

    AlarmVisualScene(
        style = state.settings.alarmVisualStyle,
        attempt = state.attempt,
        tension = tension,
        alertTint = presentation?.alertTint == true,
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
            Spacer(Modifier.height(18.dp))
            Text(
                text = "我还在，第 ${state.attempt} 次了",
                color = colors.ink2,
                fontSize = 13.sp,
            )
            Spacer(Modifier.weight(0.42f))
            Text(
                text = task?.title ?: "提醒",
                color = colors.ink,
                style = SugarText.largeTitle.copy(fontSize = 38.sp, lineHeight = 46.sp),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = task?.note?.takeIf { it.isNotBlank() } ?: "不点完成，它不走",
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
                    color = if (presentation?.alertTint == true) colors.alert else colors.caramel,
                    fontSize = 11.sp,
                )
            }
            Spacer(Modifier.height(5.dp))
            AlarmTensionBar(
                tension = tension,
                alertTint = presentation?.alertTint == true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "下一次催办 ${TimeText.countdown(state.now.plusSeconds(nextNag), state.now)}",
                color = colors.ink2,
                style = SugarText.mono.copy(fontSize = 13.sp),
            )
            Spacer(Modifier.weight(0.58f))
            if (task?.appLabel != null) {
                SugarOutlineButton(
                    text = "打开${task.appLabel}，尝试进入相关页面",
                    onClick = onLaunchApp,
                    modifier = Modifier.fillMaxWidth(),
                    icon = SugarIcons.Apps,
                )
                Spacer(Modifier.height(18.dp))
            }
            when (ackMode) {
                AckMode.TAP -> TapToComplete(
                    onComplete = completeWithEffect,
                    label = "点一下完成",
                    size = 132.dp,
                    enabled = !celebrating,
                )
                AckMode.HOLD_600 -> HoldToComplete(
                    onComplete = completeWithEffect,
                    label = "按住糖块完成",
                    size = 132.dp,
                )
                AckMode.HOLD_THEN_CONFIRM -> HoldToComplete(
                    onComplete = { confirmSecond = true },
                    label = "按住，再确认一次",
                    size = 132.dp,
                )
            }
            Spacer(Modifier.height(18.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = onSnooze) {
                    Text("稍后 ${task?.snoozeMinutes ?: 10} 分钟", color = colors.caramel)
                }
                TextButton(onClick = onSkip) {
                    Text("跳过今天", color = colors.ink2)
                }
                TextButton(onClick = { confirmGiveUp = true }) {
                    Text("今天别再响", color = colors.ink2)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (confirmSecond) {
        SugarConfirmDialog(
            title = "真的要完成了？",
            message = "糊住档需要第二次确认。完成后今天的提醒就结束。",
            confirmText = "确认完成",
            onConfirm = {
                confirmSecond = false
                completeWithEffect()
            },
            onDismiss = { confirmSecond = false },
        )
    }
    if (confirmGiveUp) {
        SugarConfirmDialog(
            title = "今天别再响？",
            message = "会记一次投降，不算完成。明天照常提醒。",
            confirmText = "今天算了",
            danger = true,
            onConfirm = {
                confirmGiveUp = false
                onGiveUp()
            },
            onDismiss = { confirmGiveUp = false },
        )
    }
}
