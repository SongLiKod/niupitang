package com.niupitang.core.design.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.niupitang.domain.model.DEFAULT_HOLD_COMPLETE_MILLIS
import com.niupitang.domain.model.MAX_HOLD_COMPLETE_MILLIS
import com.niupitang.domain.model.MIN_HOLD_COMPLETE_MILLIS
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.model.ThemeMode

val LocalSugarColors = staticCompositionLocalOf { CaramelPaper }

/** 当前是否启用「弥散光」皮肤（烟黑玻璃 + 虹彩描边 + 独立背景与组件形态）。 */
val LocalAuroraStyle = staticCompositionLocalOf { false }

/** 长按完成时长（毫秒），由主题从 AppSettings 注入，避免各页面各写一份 600ms。 */
val LocalHoldToCompleteMillis = staticCompositionLocalOf { DEFAULT_HOLD_COMPLETE_MILLIS }

@Composable
fun SugarTheme(
    themeId: ThemeId = ThemeId.CARAMEL_PAPER,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    customSeedArgb: Long = 0xFFC87A33,
    customBgArgb: Long = 0xFFF7F2E8,
    holdToCompleteMillis: Int = DEFAULT_HOLD_COMPLETE_MILLIS,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeId) {
        ThemeId.NIGHT_SUGAR, ThemeId.INDIGO_NIGHT, ThemeId.AURORA_NIGHT -> true
        ThemeId.CUSTOM -> when (themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        else -> false
    }
    val colors = remember(themeId, themeMode, customSeedArgb, customBgArgb, systemDark) {
        ThemeDeriver.colors(themeId, customSeedArgb, customBgArgb, dark)
    }
    val scheme = remember(colors, dark) {
        if (dark) {
            darkColorScheme(
                primary = colors.caramel,
                onPrimary = colors.bg,
                secondary = colors.malt,
                onSecondary = colors.ink,
                background = colors.bg,
                onBackground = colors.ink,
                surface = colors.surface,
                onSurface = colors.ink,
                surfaceVariant = colors.surface2,
                onSurfaceVariant = colors.ink2,
                outline = colors.line,
                error = colors.alert,
            )
        } else {
            lightColorScheme(
                primary = colors.caramel,
                onPrimary = Color.White,
                secondary = colors.malt,
                onSecondary = colors.ink,
                background = colors.bg,
                onBackground = colors.ink,
                surface = colors.surface,
                onSurface = colors.ink,
                surfaceVariant = colors.surface2,
                onSurfaceVariant = colors.ink2,
                outline = colors.line,
                error = colors.alert,
            )
        }
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
        }
    }
    CompositionLocalProvider(
        LocalSugarColors provides colors,
        LocalAuroraStyle provides (themeId == ThemeId.AURORA_NIGHT),
        LocalHoldToCompleteMillis provides holdToCompleteMillis.coerceIn(
            MIN_HOLD_COMPLETE_MILLIS,
            MAX_HOLD_COMPLETE_MILLIS,
        ),
    ) {
        MaterialTheme(colorScheme = scheme, typography = SugarTypography, content = content)
    }
}
