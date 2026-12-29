package com.niupitang.domain.model

enum class ReminderStyleOrigin { BUILT_IN, CUSTOM }

enum class ReminderStyleCategory(val label: String) {
    SUGAR_ANIMATION("糖主题动画"),
    ZODIAC_SUGAR("生肖糖人"),
    LUCKY_WORD("吉利字"),
    CUSTOM_IMAGE("图片背景"),
    CUSTOM_VIDEO("视频背景"),
    CUSTOM_WEB("网页背景"),
    CUSTOM_DOUYIN("抖音导入"),
}

enum class ReminderBackgroundType { BUILT_IN, IMAGE, VIDEO, WEB }

enum class BackgroundScaleMode(val label: String) {
    COVER("铺满裁剪"),
    FIT("适应留边"),
}

/**
 * 统一的全屏提醒样式：内置动画与用户自定义背景都使用同一模型。
 * 自定义样式只改变背景层，任务文字、操作按钮和圆形完成按钮始终由固定前景层绘制。
 */
data class ReminderStyle(
    val id: String,
    val name: String,
    val description: String = "",
    val origin: ReminderStyleOrigin,
    val category: ReminderStyleCategory,
    val backgroundType: ReminderBackgroundType,
    val builtInStyle: AlarmVisualStyle? = null,
    /** 单图或视频背景的本地文件路径。 */
    val mediaPath: String? = null,
    /** 抖音图文导入后的多图轮播；为空时使用 [mediaPath]。 */
    val imagePaths: List<String> = emptyList(),
    val webUrl: String? = null,
    val sourceUrl: String? = null,
    val scaleMode: BackgroundScaleMode = BackgroundScaleMode.COVER,
    val muted: Boolean = true,
    val loop: Boolean = true,
    val overlayAlpha: Float = 0.42f,
    val blurRadiusDp: Float = 0f,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    val editable: Boolean get() = origin == ReminderStyleOrigin.CUSTOM
    val deletable: Boolean get() = origin == ReminderStyleOrigin.CUSTOM
    val isBuiltIn: Boolean get() = origin == ReminderStyleOrigin.BUILT_IN
    val isSlideshow: Boolean get() = backgroundType == ReminderBackgroundType.IMAGE && imagePaths.size > 1
    val previewImages: List<String> get() = imagePaths.ifEmpty { listOfNotNull(mediaPath) }
    val builtInId: String get() = builtInStyle?.builtInReminderStyleId().orEmpty()
}

fun AlarmVisualStyle.builtInReminderStyleId(): String = "builtin:${name}"

val AlarmVisualStyle.catalogCategory: ReminderStyleCategory
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD,
        AlarmVisualStyle.CARAMEL_MELT,
        AlarmVisualStyle.MASCOT_THEATER,
        AlarmVisualStyle.THREAD_NET,
        AlarmVisualStyle.CARAMEL_RIPPLE,
        AlarmVisualStyle.CANDY_PAPER_RAIN,
        AlarmVisualStyle.FROST_WINDOW,
        AlarmVisualStyle.CARAMEL_SWIRL,
        AlarmVisualStyle.STAR_SUGAR_JAR,
        AlarmVisualStyle.FROST_CLOCK,
        AlarmVisualStyle.GUMMY_TRAMPOLINE,
        AlarmVisualStyle.RETRO_FLIP_CLOCK -> ReminderStyleCategory.SUGAR_ANIMATION

        AlarmVisualStyle.ZODIAC_SUGAR,
        AlarmVisualStyle.ZODIAC_RAT,
        AlarmVisualStyle.ZODIAC_OX,
        AlarmVisualStyle.ZODIAC_TIGER,
        AlarmVisualStyle.ZODIAC_RABBIT,
        AlarmVisualStyle.ZODIAC_DRAGON,
        AlarmVisualStyle.ZODIAC_SNAKE,
        AlarmVisualStyle.ZODIAC_HORSE,
        AlarmVisualStyle.ZODIAC_GOAT,
        AlarmVisualStyle.ZODIAC_MONKEY,
        AlarmVisualStyle.ZODIAC_ROOSTER,
        AlarmVisualStyle.ZODIAC_DOG,
        AlarmVisualStyle.ZODIAC_PIG -> ReminderStyleCategory.ZODIAC_SUGAR

        AlarmVisualStyle.SUGAR_STARDUST_WORD,
        AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD,
        AlarmVisualStyle.SUGAR_QUANTUM_WORD,
        AlarmVisualStyle.SUGAR_STROKE_WORD,
        AlarmVisualStyle.SUGAR_ORBIT_WORD,
        AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD,
        AlarmVisualStyle.SUGAR_MINIMAL_WORD -> ReminderStyleCategory.LUCKY_WORD
    }

val AlarmVisualStyle.catalogName: String
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD -> "糖丝拉扯"
        AlarmVisualStyle.CARAMEL_MELT -> "焦糖融化"
        AlarmVisualStyle.MASCOT_THEATER -> "牛皮糖小剧场"
        AlarmVisualStyle.THREAD_NET -> "轻量糖丝网"
        AlarmVisualStyle.CARAMEL_RIPPLE -> "焦糖涟漪"
        AlarmVisualStyle.CANDY_PAPER_RAIN -> "糖纸飘落"
        AlarmVisualStyle.FROST_WINDOW -> "糖霜结窗"
        AlarmVisualStyle.CARAMEL_SWIRL -> "焦糖漩涡"
        AlarmVisualStyle.STAR_SUGAR_JAR -> "星空糖罐"
        AlarmVisualStyle.FROST_CLOCK -> "糖霜时钟"
        AlarmVisualStyle.GUMMY_TRAMPOLINE -> "软糖蹦床"
        AlarmVisualStyle.RETRO_FLIP_CLOCK -> "复古翻页钟"
        AlarmVisualStyle.ZODIAC_SUGAR -> "十二生肖糖人"
        AlarmVisualStyle.ZODIAC_RAT -> "生肖糖人 · 鼠"
        AlarmVisualStyle.ZODIAC_OX -> "生肖糖人 · 牛"
        AlarmVisualStyle.ZODIAC_TIGER -> "生肖糖人 · 虎"
        AlarmVisualStyle.ZODIAC_RABBIT -> "生肖糖人 · 兔"
        AlarmVisualStyle.ZODIAC_DRAGON -> "生肖糖人 · 龙"
        AlarmVisualStyle.ZODIAC_SNAKE -> "生肖糖人 · 蛇"
        AlarmVisualStyle.ZODIAC_HORSE -> "生肖糖人 · 马"
        AlarmVisualStyle.ZODIAC_GOAT -> "生肖糖人 · 羊"
        AlarmVisualStyle.ZODIAC_MONKEY -> "生肖糖人 · 猴"
        AlarmVisualStyle.ZODIAC_ROOSTER -> "生肖糖人 · 鸡"
        AlarmVisualStyle.ZODIAC_DOG -> "生肖糖人 · 狗"
        AlarmVisualStyle.ZODIAC_PIG -> "生肖糖人 · 猪"
        AlarmVisualStyle.SUGAR_STARDUST_WORD -> "星尘聚字"
        AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD -> "全息扫描字"
        AlarmVisualStyle.SUGAR_QUANTUM_WORD -> "量子呼吸字"
        AlarmVisualStyle.SUGAR_STROKE_WORD -> "流光落笔字"
        AlarmVisualStyle.SUGAR_ORBIT_WORD -> "星轨许愿字"
        AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD -> "霓虹矩阵字"
        AlarmVisualStyle.SUGAR_MINIMAL_WORD -> "极简科幻字幕"
    }

val AlarmVisualStyle.catalogDescription: String
    get() = when (this) {
        AlarmVisualStyle.STICKY_THREAD -> "糖团被糖丝黏住，越接近催办拉得越紧"
        AlarmVisualStyle.CARAMEL_MELT -> "焦糖慢慢融化，完成时像擦掉糖浆"
        AlarmVisualStyle.MASCOT_THEATER -> "糖团会眨眼、歪头，催得越久越不耐烦"
        AlarmVisualStyle.THREAD_NET -> "安静的糖丝网和粒子，轻量耐看"
        AlarmVisualStyle.CARAMEL_RIPPLE -> "从中心扩散的焦糖波纹，越催越密"
        AlarmVisualStyle.CANDY_PAPER_RAIN -> "半透明糖纸缓缓飘落，完成时聚拢散开"
        AlarmVisualStyle.FROST_WINDOW -> "屏幕边缘长出霜花，催办越久霜越深"
        AlarmVisualStyle.CARAMEL_SWIRL -> "缓慢旋转的焦糖拉花漩涡，优雅不眩晕"
        AlarmVisualStyle.STAR_SUGAR_JAR -> "深色星空里的发光糖粒，夜间更耐看"
        AlarmVisualStyle.FROST_CLOCK -> "极简糖霜表盘与外圈倒计时，信息清楚"
        AlarmVisualStyle.GUMMY_TRAMPOLINE -> "小糖团在软糖蹦床上弹跳，越催越急"
        AlarmVisualStyle.RETRO_FLIP_CLOCK -> "复古翻页数字钟，带轻微扫描线质感"
        AlarmVisualStyle.ZODIAC_SUGAR -> "十二个生肖糖人围成居中圆环，轻轻摆动陪伴你"
        AlarmVisualStyle.ZODIAC_RAT -> "机灵小鼠糖人，抱着糖晶蹦蹦跳跳"
        AlarmVisualStyle.ZODIAC_OX -> "憨厚小牛糖人，稳稳站在中央给你打气"
        AlarmVisualStyle.ZODIAC_TIGER -> "威风小虎糖人，额头王字越催越神气"
        AlarmVisualStyle.ZODIAC_RABBIT -> "长耳兔糖人，伴着弯月轻轻摇晃"
        AlarmVisualStyle.ZODIAC_DRAGON -> "小青龙糖人，龙须飘动带起云气"
        AlarmVisualStyle.ZODIAC_SNAKE -> "小蛇糖人，吐着信子盘绕在中央"
        AlarmVisualStyle.ZODIAC_HORSE -> "小马糖人，鬃毛轻扬原地小跑"
        AlarmVisualStyle.ZODIAC_GOAT -> "卷角小羊糖人，软绵绵地晃着卷角"
        AlarmVisualStyle.ZODIAC_MONKEY -> "机灵小猴糖人，大耳朵扇动东张西望"
        AlarmVisualStyle.ZODIAC_ROOSTER -> "小公鸡糖人，鸡冠抖动迎着晨光"
        AlarmVisualStyle.ZODIAC_DOG -> "忠诚小狗糖人，垂耳摇晃守着你"
        AlarmVisualStyle.ZODIAC_PIG -> "圆滚滚小猪糖人，慢悠悠呼吸吐泡泡"
        AlarmVisualStyle.SUGAR_STARDUST_WORD -> "糖晶星尘汇聚成吉利字，停留后化作糖屑散开"
        AlarmVisualStyle.SUGAR_HOLO_SCAN_WORD -> "全息扫描线逐行点亮祝福字，再被光带擦除"
        AlarmVisualStyle.SUGAR_QUANTUM_WORD -> "模糊糖影缓慢聚焦成字，呼吸发光后留下残像"
        AlarmVisualStyle.SUGAR_STROKE_WORD -> "金色糖丝化笔逐笔写出祝福，再拉丝消散"
        AlarmVisualStyle.SUGAR_ORBIT_WORD -> "糖晶星轨环绕许愿字，流星划过慢慢隐去"
        AlarmVisualStyle.SUGAR_NEON_MATRIX_WORD -> "透视糖网格与霓虹光柱拼出祝福字"
        AlarmVisualStyle.SUGAR_MINIMAL_WORD -> "克制的科幻字幕：细线展开、字距呼吸、缓慢淡出"
    }

/** 自定义样式始终可用；内置样式受设置里的关闭列表控制。 */
fun ReminderStyle.isEnabled(settings: AppSettings): Boolean =
    !isBuiltIn || id !in settings.disabledBuiltInStyleIds

/** 某个分类下内置样式的枚举列表（自定义分类为空）。 */
fun ReminderStyleCategory.builtInVisualStyles(): List<AlarmVisualStyle> =
    AlarmVisualStyle.entries.filter { it.catalogCategory == this }

val ReminderStyleCategory.hasBuiltInStyles: Boolean
    get() = builtInVisualStyles().isNotEmpty()

fun ReminderStyleCategory.builtInStyleIds(): List<String> =
    builtInVisualStyles().map { it.builtInReminderStyleId() }

fun builtInReminderStyles(): List<ReminderStyle> =
    AlarmVisualStyle.entries.map { style ->
        ReminderStyle(
            id = style.builtInReminderStyleId(),
            name = style.catalogName,
            description = style.catalogDescription,
            origin = ReminderStyleOrigin.BUILT_IN,
            category = style.catalogCategory,
            backgroundType = ReminderBackgroundType.BUILT_IN,
            builtInStyle = style,
        )
    }

/** 根据已保存设置解析当前使用的样式；自定义样式丢失时自动回退到内置样式。 */
fun resolveSelectedReminderStyle(styles: List<ReminderStyle>, settings: AppSettings): ReminderStyle {
    val selectedId = settings.selectedReminderStyleId
    if (!selectedId.isNullOrBlank()) {
        styles.firstOrNull { it.id == selectedId && it.isEnabled(settings) }?.let { return it }
    }
    styles.firstOrNull {
        it.origin == ReminderStyleOrigin.BUILT_IN &&
            it.builtInStyle == settings.alarmVisualStyle &&
            it.isEnabled(settings)
    }?.let { return it }
    styles.firstOrNull { it.isBuiltIn && it.isEnabled(settings) }?.let { return it }
    styles.firstOrNull { it.isEnabled(settings) }?.let { return it }
    // 所有内置样式都被关闭时兜底到原来的全局样式，保证提醒页始终有画面。
    return builtInReminderStyles().first { it.builtInStyle == settings.alarmVisualStyle }
}

/**
 * 解析某条任务本次提醒使用的全屏样式：
 * - DEFAULT：跟随设置里的全局样式
 * - SPECIFIC：使用指定样式；指定样式已被删除时回退全局
 * - RANDOM：在指定分类（未选分类则全部）内随机；分类为空时回退全部，仍然为空则回退全局
 *
 * 随机种子由任务 id、本次触发时间与 attempt 决定：同一次提醒在 Activity、悬浮窗和重试预览中
 * 保持同一个随机样式，不会因重组闪烁；下一次提醒或下一次催办会重新抽取。
 */
fun resolveTaskReminderStyle(
    task: Task?,
    styles: List<ReminderStyle>,
    settings: AppSettings,
    attempt: Int = 1,
): ReminderStyle {
    if (task == null) return resolveSelectedReminderStyle(styles, settings)
    val enabledStyles = styles.filter { it.isEnabled(settings) }
    val global by lazy { resolveSelectedReminderStyle(styles, settings) }
    return when (task.fullscreenStyleMode) {
        TaskFullscreenStyleMode.DEFAULT -> global
        TaskFullscreenStyleMode.SPECIFIC ->
            styles.firstOrNull { it.id == task.fullscreenStyleId && it.isEnabled(settings) } ?: global

        TaskFullscreenStyleMode.RANDOM -> {
            val category = task.fullscreenRandomCategory
            val scoped = if (category != null) enabledStyles.filter { it.category == category } else enabledStyles
            val pool = scoped.ifEmpty { enabledStyles }
            if (pool.isEmpty()) {
                global
            } else {
                val seed = task.id * 1_000_003L +
                    (task.lastFireAt?.toEpochMilli() ?: 0L) * 31L +
                    attempt * 7919L
                pool[kotlin.random.Random(seed).nextInt(pool.size)]
            }
        }
    }
}
