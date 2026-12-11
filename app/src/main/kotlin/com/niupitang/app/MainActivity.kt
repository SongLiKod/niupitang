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
import com.niupitang.core.design.component.MascotSugar
import com.niupitang.core.design.theme.CaramelPaper
import com.niupitang.core.design.theme.SugarTheme
import com.niupitang.service.alarmcore.ReminderGuardService
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        runCatching { com.niupitang.widget.TodayWidgetProvider.updateAll(this) }
        // 用户回到前台时补一次启动：Application 里的启动可能因后台限制被拒。
        if (viewModel.state.value.settings.guardServiceEnabled) {
            ReminderGuardService.start(this)
        } else {
            ReminderGuardService.stop(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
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
                    NiupitangApp()
                }
            }
        }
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
