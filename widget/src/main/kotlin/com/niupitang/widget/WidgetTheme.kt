package com.niupitang.widget

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import com.niupitang.core.design.theme.ThemeDeriver
import com.niupitang.core.design.theme.contrastRatio
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.model.ThemeMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * 桌面小组件的一套配色：背景/胶囊/倒计时糖块用独立 drawable，
 * 避免系统深色模式覆盖 App 里选定的固定主题。
 */
data class WidgetPalette(
    val background: Int,
    val timePill: Int,
    val countdownBlock: Int,
    val thread: Int,
    val ink: Int,
    val ink2: Int,
    val caramel: Int,
    val caramelDeep: Int,
    val onCaramel: Int,
    /** 自定义主题无法预置 drawable 时，API 31+ 用背景 tint 上色。 */
    val tintBackground: Int? = null,
    val tintTimePill: Int? = null,
    val tintCountdownBlock: Int? = null,
    val tintThread: Int? = null,
)

object WidgetTheme {

    private val caramel = WidgetPalette(
        background = R.drawable.widget_bg_caramel,
        timePill = R.drawable.widget_time_pill_caramel,
        countdownBlock = R.drawable.widget_countdown_block_caramel,
        thread = R.drawable.widget_countdown_thread_caramel,
        ink = 0xFF241D18.toInt(),
        ink2 = 0xFF6B5D51.toInt(),
        caramel = 0xFFC87A33.toInt(),
        caramelDeep = 0xFF9A521F.toInt(),
        onCaramel = 0xFFFFFDF8.toInt(),
    )

    private val night = WidgetPalette(
        background = R.drawable.widget_bg_night,
        timePill = R.drawable.widget_time_pill_night,
        countdownBlock = R.drawable.widget_countdown_block_night,
        thread = R.drawable.widget_countdown_thread_night,
        ink = 0xFFF3EBDF.toInt(),
        ink2 = 0xFFA79889.toInt(),
        caramel = 0xFFE0954C.toInt(),
        caramelDeep = 0xFFF3B36E.toInt(),
        onCaramel = 0xFF1E1915.toInt(),
    )

    private val mint = WidgetPalette(
        background = R.drawable.widget_bg_mint,
        timePill = R.drawable.widget_time_pill_mint,
        countdownBlock = R.drawable.widget_countdown_block_mint,
        thread = R.drawable.widget_countdown_thread_mint,
        ink = 0xFF1C241E.toInt(),
        ink2 = 0xFF58665B.toInt(),
        caramel = 0xFF4C7A5F.toInt(),
        caramelDeep = 0xFF315743.toInt(),
        onCaramel = 0xFFFBFDF8.toInt(),
    )

    private val indigo = WidgetPalette(
        background = R.drawable.widget_bg_indigo,
        timePill = R.drawable.widget_time_pill_indigo,
        countdownBlock = R.drawable.widget_countdown_block_indigo,
        thread = R.drawable.widget_countdown_thread_indigo,
        ink = 0xFFE9EEF4.toInt(),
        ink2 = 0xFF98A6B6.toInt(),
        caramel = 0xFF7A93B8.toInt(),
        caramelDeep = 0xFFA7BCD9.toInt(),
        onCaramel = 0xFF191F26.toInt(),
    )

    private val aurora = WidgetPalette(
        background = R.drawable.widget_bg_aurora,
        timePill = R.drawable.widget_time_pill_aurora,
        countdownBlock = R.drawable.widget_countdown_block_aurora,
        thread = R.drawable.widget_countdown_thread_aurora,
        ink = 0xFFF1F1F3.toInt(),
        ink2 = 0xFFAEABB6.toInt(),
        caramel = 0xFFB2A0F6.toInt(),
        caramelDeep = 0xFFFF9FBE.toInt(),
        onCaramel = 0xFF0F1017.toInt(),
    )

    fun resolve(context: Context, settings: AppSettings): WidgetPalette = when (settings.themeId) {
        ThemeId.CARAMEL_PAPER -> caramel
        ThemeId.NIGHT_SUGAR -> night
        ThemeId.MINT_PAPER -> mint
        ThemeId.INDIGO_NIGHT -> indigo
        ThemeId.AURORA_NIGHT -> aurora
        ThemeId.CUSTOM -> resolveCustom(context, settings)
    }

    private fun resolveCustom(context: Context, settings: AppSettings): WidgetPalette {
        val dark = when (settings.themeMode) {
            ThemeMode.SYSTEM -> (context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        // API 31 以下无法给 RemoteViews 背景动态上色，回落到最接近的固定主题。
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return if (dark) night else caramel
        }
        val colors = ThemeDeriver.derive(
            seed = Color(settings.customSeedArgb),
            bgSeed = Color(settings.customBgArgb),
            dark = dark,
        )
        val onCaramel = if (colors.caramel.contrastRatio(Color.White) >= 4.5f) Color.White else colors.bg
        return WidgetPalette(
            background = R.drawable.widget_bg_neutral,
            timePill = R.drawable.widget_time_pill_neutral,
            countdownBlock = R.drawable.widget_countdown_block_neutral,
            thread = R.drawable.widget_countdown_thread_neutral,
            ink = colors.ink.toArgb(),
            ink2 = colors.ink2.toArgb(),
            caramel = colors.caramel.toArgb(),
            caramelDeep = colors.caramelDeep.toArgb(),
            onCaramel = onCaramel.toArgb(),
            tintBackground = colors.surface.toArgb(),
            tintTimePill = colors.surface2.toArgb(),
            tintCountdownBlock = colors.caramel.toArgb(),
            tintThread = colors.caramel.copy(alpha = 0.42f).toArgb(),
        )
    }
}
