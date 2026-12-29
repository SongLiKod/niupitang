package com.niupitang.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.niupitang.domain.model.ThemeId
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.sqrt

@Immutable
data class SugarColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val caramel: Color,
    val caramelDeep: Color,
    val malt: Color,
    val ink: Color,
    val ink2: Color,
    val line: Color,
    val alert: Color,
    val success: Color,
    val shadow: Color,
)

val CaramelPaper = SugarColors(
    bg = Color(0xFFF7F2E8),
    surface = Color(0xFFFFFDF8),
    surface2 = Color(0xFFF0E8D9),
    caramel = Color(0xFFC87A33),
    caramelDeep = Color(0xFF9A521F),
    malt = Color(0xFFE9B863),
    ink = Color(0xFF241D18),
    ink2 = Color(0xFF6B5D51),
    line = Color(0xFFE7DFD2),
    alert = Color(0xFFC0452F),
    success = Color(0xFF57744F),
    shadow = Color(0xFF3A2A1A),
)

val NightSugar = SugarColors(
    bg = Color(0xFF14100D),
    surface = Color(0xFF1E1915),
    surface2 = Color(0xFF2A231D),
    caramel = Color(0xFFE0954C),
    caramelDeep = Color(0xFFF3B36E),
    malt = Color(0xFFC9944A),
    ink = Color(0xFFF3EBDF),
    ink2 = Color(0xFFA79889),
    line = Color(0xFF332B24),
    alert = Color(0xFFD9694F),
    success = Color(0xFF7E9C74),
    shadow = Color(0xFF000000),
)

val MintPaper = SugarColors(
    bg = Color(0xFFF1F4EE),
    surface = Color(0xFFFBFDF8),
    surface2 = Color(0xFFE4EBE1),
    caramel = Color(0xFF4C7A5F),
    caramelDeep = Color(0xFF315743),
    malt = Color(0xFF9CBF9F),
    ink = Color(0xFF1C241E),
    ink2 = Color(0xFF58665B),
    line = Color(0xFFDCE4D8),
    alert = Color(0xFFB24A39),
    success = Color(0xFF4C7A5F),
    shadow = Color(0xFF233127),
)

val IndigoNight = SugarColors(
    bg = Color(0xFF101418),
    surface = Color(0xFF191F26),
    surface2 = Color(0xFF232C36),
    caramel = Color(0xFF7A93B8),
    caramelDeep = Color(0xFFA7BCD9),
    malt = Color(0xFF637A9C),
    ink = Color(0xFFE9EEF4),
    ink2 = Color(0xFF98A6B6),
    line = Color(0xFF2B3540),
    alert = Color(0xFFD46A5C),
    success = Color(0xFF6F9A88),
    shadow = Color(0xFF000000),
)

/** 弥散光：烟黑底 + 虹彩强调色，配合 AuroraGlass 系列组件使用。 */
val AuroraNight = SugarColors(
    bg = AuroraColors.Canvas,
    surface = Color(0xFF14151F),
    surface2 = Color(0xFF1E202C),
    caramel = Color(0xFFB2A0F6),
    caramelDeep = Color(0xFFFF9FBE),
    malt = Color(0xFF82E6FB),
    ink = AuroraColors.Ink,
    ink2 = AuroraColors.InkDim,
    line = Color(0xFF2B2D3D),
    alert = Color(0xFFFF8E86),
    success = AuroraColors.Mint,
    shadow = Color(0xFF000000),
)

/** 自定义主题：只允许改主色与底色两个锚点，其余由 LAB 推导并强制对比度。 */
object ThemeDeriver {
    fun derive(seed: Color, bgSeed: Color, dark: Boolean): SugarColors {
        val deep = seed.shiftL(-18f)
        val light = seed.shiftL(30f).blend(bgSeed, 0.65f)
        val surface = if (dark) bgSeed.shiftL(4f) else bgSeed.blend(Color.White, 0.55f)
        val surface2 = if (dark) bgSeed.shiftL(8f) else bgSeed.blend(seed, 0.08f)
        val ink = if (dark) Color(0xFFF3EBDF) else ensureContrast(Color(0xFF241D18), bgSeed, 7.0f)
        val ink2 = ensureContrast(ink.blend(bgSeed, 0.35f), bgSeed, 4.5f)
        val caramel = if (seed.contrastRatio(bgSeed) >= 3.0f) seed else ensureContrast(seed, bgSeed, 3.0f)
        return SugarColors(
            bg = bgSeed,
            surface = surface,
            surface2 = surface2,
            caramel = caramel,
            caramelDeep = deep,
            malt = light,
            ink = ink,
            ink2 = ink2,
            line = bgSeed.blend(ink, 0.10f),
            alert = if (dark) Color(0xFFD9694F) else Color(0xFFC0452F),
            success = if (dark) Color(0xFF7E9C74) else Color(0xFF57744F),
            shadow = if (dark) Color.Black else Color(0xFF3A2A1A),
        )
    }

    fun colors(
        themeId: ThemeId,
        seedArgb: Long,
        bgArgb: Long,
        dark: Boolean,
    ): SugarColors = when (themeId) {
        ThemeId.CARAMEL_PAPER -> CaramelPaper
        ThemeId.NIGHT_SUGAR -> NightSugar
        ThemeId.MINT_PAPER -> MintPaper
        ThemeId.INDIGO_NIGHT -> IndigoNight
        ThemeId.AURORA_NIGHT -> AuroraNight
        ThemeId.CUSTOM -> derive(Color(seedArgb), Color(bgArgb), dark)
    }

    fun ensureContrast(foreground: Color, background: Color, minimum: Float): Color {
        if (foreground.contrastRatio(background) >= minimum) return foreground
        val backgroundIsLight = background.relativeLuminance() > 0.45f
        var current = foreground
        repeat(40) {
            if (current.contrastRatio(background) >= minimum) return current
            current = current.shiftL(if (backgroundIsLight) -2f else 2f)
        }
        return current
    }
}

data class Lab(val l: Float, val a: Float, val b: Float)

fun Color.toLab(): Lab {
    fun channel(v: Float): Float =
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    val r = channel(red)
    val g = channel(green)
    val b = channel(blue)
    val x = (0.4124f * r + 0.3576f * g + 0.1805f * b) / 0.95047f
    val y = 0.2126f * r + 0.7152f * g + 0.0722f * b
    val z = (0.0193f * r + 0.1192f * g + 0.9505f * b) / 1.08883f
    fun f(t: Float): Float = if (t > 0.008856f) cbrt(t.toDouble()).toFloat() else (7.787f * t + 16f / 116f)
    val fx = f(x)
    val fy = f(y)
    val fz = f(z)
    return Lab(116f * fy - 16f, 500f * (fx - fy), 200f * (fy - fz))
}

fun Lab.toColor(): Color {
    val fy = (l + 16f) / 116f
    val fx = fy + a / 500f
    val fz = fy - b / 200f
    fun inv(t: Float): Float = if (t.pow(3) > 0.008856f) t.pow(3) else (t - 16f / 116f) / 7.787f
    val x = inv(fx) * 0.95047f
    val y = inv(fy)
    val z = inv(fz) * 1.08883f
    var r = 3.2406f * x - 1.5372f * y - 0.4986f * z
    var g = -0.9689f * x + 1.8758f * y + 0.0415f * z
    var bl = 0.0557f * x - 0.2040f * y + 1.0570f * z
    fun gamma(v: Float): Float =
        if (v <= 0.0031308f) 12.92f * v else 1.055f * v.pow(1f / 2.4f) - 0.055f
    r = gamma(r.coerceIn(0f, 1f))
    g = gamma(g.coerceIn(0f, 1f))
    bl = gamma(bl.coerceIn(0f, 1f))
    return Color(r, g, bl, 1f)
}

fun Color.shiftL(delta: Float): Color {
    val lab = toLab()
    return lab.copy(l = (lab.l + delta).coerceIn(0f, 100f)).toColor()
}

fun Color.blend(other: Color, fraction: Float): Color {
    val f = fraction.coerceIn(0f, 1f)
    return Color(
        red = red + (other.red - red) * f,
        green = green + (other.green - green) * f,
        blue = blue + (other.blue - blue) * f,
        alpha = alpha + (other.alpha - alpha) * f,
    )
}

fun Color.relativeLuminance(): Float {
    fun channel(v: Float): Float = if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * channel(red) + 0.7152f * channel(green) + 0.0722f * channel(blue)
}

fun Color.contrastRatio(other: Color): Float {
    val a = relativeLuminance()
    val b = other.relativeLuminance()
    val lighter = maxOf(a, b)
    val darker = minOf(a, b)
    return (lighter + 0.05f) / (darker + 0.05f)
}

fun hexArgb(color: Color): String {
    val a = (color.alpha * 255).toInt().coerceIn(0, 255)
    val r = (color.red * 255).toInt().coerceIn(0, 255)
    val g = (color.green * 255).toInt().coerceIn(0, 255)
    val b = (color.blue * 255).toInt().coerceIn(0, 255)
    return "#%02X%02X%02X%02X".format(a, r, g, b)
}

fun parseArgbOrNull(text: String): Color? {
    val cleaned = text.trim().removePrefix("#")
    return runCatching {
        when (cleaned.length) {
            6 -> Color(0xFF000000 or cleaned.toLong(16))
            8 -> Color(cleaned.toLong(16))
            else -> null
        }
    }.getOrNull()
}

fun Color.toArgbLong(): Long = (alpha * 255).toLong().shl(24) or
    (red * 255).toLong().shl(16) or
    (green * 255).toLong().shl(8) or
    (blue * 255).toLong()

@Suppress("unused")
private fun distance(a: Color, b: Color): Float {
    val x = a.toLab()
    val y = b.toLab()
    return sqrt((x.l - y.l).pow(2) + (x.a - y.a).pow(2) + (x.b - y.b).pow(2))
}
