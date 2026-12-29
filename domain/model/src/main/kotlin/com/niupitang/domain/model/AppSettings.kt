package com.niupitang.domain.model

enum class ThemeId { CARAMEL_PAPER, NIGHT_SUGAR, MINT_PAPER, INDIGO_NIGHT, AURORA_NIGHT, CUSTOM }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** 长按完成时长的默认值、可调范围与设置页可选项（毫秒）。 */
const val DEFAULT_HOLD_COMPLETE_MILLIS = 600
const val MIN_HOLD_COMPLETE_MILLIS = 300
const val MAX_HOLD_COMPLETE_MILLIS = 5000
val HOLD_COMPLETE_OPTIONS_MILLIS = listOf(500, 600, 800, 1000, 1500, 2000, 3000)

/** 全屏提醒页的视觉方案；动画实现位于 core:design 的 AlarmVisualScene。 */
enum class AlarmVisualStyle {
    STICKY_THREAD,
    CARAMEL_MELT,
    MASCOT_THEATER,
    THREAD_NET,
    CARAMEL_RIPPLE,
    CANDY_PAPER_RAIN,
    FROST_WINDOW,
    CARAMEL_SWIRL,
    STAR_SUGAR_JAR,
    FROST_CLOCK,
    GUMMY_TRAMPOLINE,
    RETRO_FLIP_CLOCK,
    ZODIAC_SUGAR,
    ZODIAC_RAT,
    ZODIAC_OX,
    ZODIAC_TIGER,
    ZODIAC_RABBIT,
    ZODIAC_DRAGON,
    ZODIAC_SNAKE,
    ZODIAC_HORSE,
    ZODIAC_GOAT,
    ZODIAC_MONKEY,
    ZODIAC_ROOSTER,
    ZODIAC_DOG,
    ZODIAC_PIG,
    SUGAR_STARDUST_WORD,
    SUGAR_HOLO_SCAN_WORD,
    SUGAR_QUANTUM_WORD,
    SUGAR_STROKE_WORD,
    SUGAR_ORBIT_WORD,
    SUGAR_NEON_MATRIX_WORD,
    SUGAR_MINIMAL_WORD,
}

/** DataStore 中的全局配置。 */
data class AppSettings(
    val themeId: ThemeId = ThemeId.CARAMEL_PAPER,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val alarmVisualStyle: AlarmVisualStyle = AlarmVisualStyle.STICKY_THREAD,
    /** 选中的自定义全屏样式；为 null 时使用 alarmVisualStyle 对应的内置样式。 */
    val selectedReminderStyleId: String? = null,
    /** 被关闭的内置全屏样式 ID（ReminderStyle.id，形如 builtin:STICKY_THREAD）。 */
    val disabledBuiltInStyleIds: Set<String> = emptySet(),
    val customSeedArgb: Long = 0xFFC87A33,
    val customBgArgb: Long = 0xFFF7F2E8,
    val defaultStrength: StrengthLevel = StrengthLevel.L2,
    val defaultRepeatIntervalMinutes: Int = 5,
    val defaultSnoozeMinutes: Int = 10,
    /** 长按完成需要按住的时长（毫秒），所有页面与文案统一读取这里。 */
    val holdToCompleteMillis: Int = DEFAULT_HOLD_COMPLETE_MILLIS,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinute: Int = 23 * 60 + 30,
    val quietEndMinute: Int = 7 * 60,
    val soundUri: String? = null,
    /** 任务完成时用中性 TTS 播报「任务已完成：任务名」。 */
    val completionSoundEnabled: Boolean = true,
    val dailyDigestEnabled: Boolean = true,
    /** 每日概览通知时间（24 小时制）。 */
    val dailyDigestHour: Int = 8,
    val dailyDigestMinute: Int = 0,
    /** 每日概览的提醒强度：糖霜/粘手/拉丝/糊住。默认保持原来的低优先级静默通知。 */
    val dailyDigestStrength: StrengthLevel = StrengthLevel.L1,
    val autoEscalateDefault: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val levelIntroShown: Boolean = false,
    val l4WarningAccepted: Boolean = false,
    val mockLocationEnabled: Boolean = false,
    /** 后台守护前台服务：普通划掉后台后仍尽量保活并定期重排。强行停止仍无法绕过。 */
    val guardServiceEnabled: Boolean = true,
    val crashReportOptIn: Boolean = false,
    val appLinkConfigUrl: String? = null,
    /** 可选的常驻语音唤醒；默认关闭，开启后离开 App 会显示麦克风前台服务通知。 */
    val voiceWakeEnabled: Boolean = false,
    /** 自定义唤醒词；默认叠词，减少日常聊天误唤醒。与 VoiceWakeContract.DEFAULT_WAKE_PHRASE 保持一致。 */
    val voiceWakePhrase: String = "小唐小唐",
    /** 唤醒后等待开口的秒数；到时间仍没有语音输入才结束。 */
    val voiceInputWaitSeconds: Int = 10,
    /** 确认阶段没听到回答时，每隔多少秒重复询问。 */
    val voiceConfirmWaitSeconds: Int = 10,
    /** 读取系统日历，会前 10 分钟建议提醒，会议中静默。 */
    val calendarLinkedEnabled: Boolean = false,
)
