package com.niupitang.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.theme.CaramelPaper
import com.niupitang.core.design.theme.SugarTheme
import com.niupitang.feature.tasks.VoiceWakeLaunchStore
import com.niupitang.service.alarmcore.ReminderGuardService
import com.niupitang.service.alarmcore.VoiceWakeService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var voiceWakeLaunchStore: VoiceWakeLaunchStore

    private val viewModel: MainViewModel by viewModels()
    private val voiceWakeRequestId = MutableStateFlow(0L)

    override fun onResume() {
        super.onResume()
        runCatching { com.niupitang.widget.TodayWidgetProvider.updateAll(this) }
        // 用户回到前台时补一次启动：Application 里的启动可能因后台限制被拒。
        if (viewModel.state.value.settings.guardServiceEnabled) {
            ReminderGuardService.start(this)
        } else {
            ReminderGuardService.stop(this)
        }
        // 唤醒只在离开 App 后监听；回到前台立即暂停并释放麦克风。
        if (viewModel.state.value.settings.voiceWakeEnabled) {
            VoiceWakeService.pause(this)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleVoiceWakeIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleVoiceWakeIntent(intent)
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val wakeRequestId by voiceWakeRequestId.collectAsStateWithLifecycle()
            LaunchedEffect(
                state.ready,
                state.settings.onboardingCompleted,
                state.settings.voiceWakeEnabled,
            ) {
                if (!state.ready) return@LaunchedEffect
                if (state.settings.onboardingCompleted && state.settings.voiceWakeEnabled) {
                    VoiceWakeService.start(this@MainActivity)
                } else {
                    VoiceWakeService.stop(this@MainActivity)
                }
            }
            LaunchedEffect(viewModel) {
                viewModel.effects.collect { effect ->
                    when (effect) {
                        is MainEffect.Message -> Toast.makeText(this@MainActivity, effect.text, Toast.LENGTH_SHORT).show()
                    }
                }
            }
            SugarTheme(
                themeId = state.settings.themeId,
                themeMode = state.settings.themeMode,
                customSeedArgb = state.settings.customSeedArgb,
                customBgArgb = state.settings.customBgArgb,
            ) {
                if (!state.ready) {
                    SplashPlaceholder()
                } else if (!state.settings.onboardingCompleted) {
                    OnboardingScreen(
                        onCreateTemplate = viewModel::createTemplate,
                        onSendTest = viewModel::sendTestReminder,
                        onFinish = viewModel::finishOnboarding,
                    )
                } else {
                    ReminderPermissionGate(hasStrongTask = state.hasStrongTask)
                    NiupitangApp(voiceWakeRequestId = wakeRequestId)
                }
            }
        }
    }

    private fun handleVoiceWakeIntent(intent: android.content.Intent?) {
        if (intent == null || !intent.getBooleanExtra(VoiceWakeContract.EXTRA_VOICE_WAKE, false)) return
        val text = intent.getStringExtra(VoiceWakeContract.EXTRA_VOICE_TEXT).orEmpty()
        voiceWakeLaunchStore.offer(text)
        voiceWakeRequestId.value += 1L
        // 同一个 Intent 在配置变化时可能再次进来；处理完就清掉，避免重复打开语音页。
        intent.removeExtra(VoiceWakeContract.EXTRA_VOICE_WAKE)
        intent.removeExtra(VoiceWakeContract.EXTRA_VOICE_TEXT)
    }
}

@Composable
private fun SplashPlaceholder() {
    Box(
        Modifier.fillMaxSize().background(CaramelPaper.bg),
        contentAlignment = Alignment.Center,
    ) {
        MascotSugar(stretch = 1.5f, modifier = Modifier.fillMaxSize(0.45f))
    }
}
