package com.niupitang.domain.model

enum class ThemeId { CARAMEL_PAPER, NIGHT_SUGAR, MINT_PAPER, INDIGO_NIGHT, CUSTOM }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** DataStore 中的全局配置。 */
data class AppSettings(
    val themeId: ThemeId = ThemeId.CARAMEL_PAPER,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val customSeedArgb: Long = 0xFFC87A33,
    val customBgArgb: Long = 0xFFF7F2E8,
    val defaultStrength: StrengthLevel = StrengthLevel.L2,
    val defaultRepeatIntervalMinutes: Int = 5,
    val defaultSnoozeMinutes: Int = 10,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 23 * 60 + 30,
    val quietEndMinute: Int = 7 * 60,
    val soundUri: String? = null,
    val dailyDigestEnabled: Boolean = true,
    val autoEscalateDefault: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val levelIntroShown: Boolean = false,
    val l4WarningAccepted: Boolean = false,
    val mockLocationEnabled: Boolean = false,
    val crashReportOptIn: Boolean = false,
    val appLinkConfigUrl: String? = null,
)
