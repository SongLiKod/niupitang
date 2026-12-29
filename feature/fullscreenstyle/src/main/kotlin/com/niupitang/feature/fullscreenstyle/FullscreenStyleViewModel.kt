package com.niupitang.feature.fullscreenstyle

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.BackgroundScaleMode
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyle
import com.niupitang.domain.model.ReminderStyleCategory
import com.niupitang.domain.model.ReminderStyleOrigin
import com.niupitang.domain.model.ReminderStyleRepository
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.builtInReminderStyles
import com.niupitang.domain.model.builtInStyleIds
import com.niupitang.domain.model.catalogCategory
import com.niupitang.domain.model.isEnabled
import com.niupitang.domain.model.resolveSelectedReminderStyle
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.UUID
import javax.inject.Inject

data class StyleEditorDraft(
    val id: String,
    val name: String = "",
    val description: String = "",
    val backgroundType: ReminderBackgroundType = ReminderBackgroundType.IMAGE,
    val builtInStyle: AlarmVisualStyle? = null,
    val mediaPath: String? = null,
    val imagePaths: List<String> = emptyList(),
    val webUrl: String = "",
    val sourceUrl: String? = null,
    val category: ReminderStyleCategory = ReminderStyleCategory.CUSTOM_IMAGE,
    val scaleMode: BackgroundScaleMode = BackgroundScaleMode.COVER,
    val muted: Boolean = true,
    val loop: Boolean = true,
    val overlayAlpha: Float = 0.42f,
    val blurRadiusDp: Float = 0f,
    val hasBackground: Boolean = false,
    val importing: Boolean = false,
) {
    fun toPreviewStyle(): ReminderStyle = ReminderStyle(
        id = id,
        name = name.ifBlank { "自定义样式" },
        description = description,
        origin = ReminderStyleOrigin.CUSTOM,
        category = category,
        backgroundType = backgroundType,
        builtInStyle = builtInStyle,
        mediaPath = mediaPath,
        imagePaths = imagePaths,
        webUrl = webUrl.takeIf { it.isNotBlank() },
        sourceUrl = sourceUrl,
        scaleMode = scaleMode,
        muted = muted,
        loop = loop,
        overlayAlpha = overlayAlpha,
        blurRadiusDp = blurRadiusDp,
    )

    val previewImages: List<String>
        get() = imagePaths.ifEmpty { listOfNotNull(mediaPath) }

    val backgroundSummary: String
        get() = when {
            backgroundType == ReminderBackgroundType.BUILT_IN && builtInStyle != null ->
                "内置动画副本 · ${builtInStyle.catalogCategory.label}"
            backgroundType == ReminderBackgroundType.IMAGE && imagePaths.size > 1 ->
                "抖音图文 · ${imagePaths.size} 张图片轮播"
            backgroundType == ReminderBackgroundType.IMAGE && !mediaPath.isNullOrBlank() ->
                "本地图片背景"
            backgroundType == ReminderBackgroundType.VIDEO && !mediaPath.isNullOrBlank() ->
                "本地视频背景"
            backgroundType == ReminderBackgroundType.WEB && webUrl.isNotBlank() ->
                "网页背景 · $webUrl"
            else -> "还没有选择背景来源"
        }
}

data class FullscreenStyleUiState(
    val styles: List<ReminderStyle> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val selectedStyle: ReminderStyle = resolveSelectedReminderStyle(emptyList(), AppSettings()),
    val editor: StyleEditorDraft? = null,
    val busy: Boolean = false,
    val importing: Boolean = false,
)

sealed interface FullscreenStyleEffect {
    data class Toast(val text: String) : FullscreenStyleEffect
}

@HiltViewModel
class FullscreenStyleViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val styleRepository: ReminderStyleRepository,
    private val settingsRepository: SettingsRepository,
    private val douyinResolver: DouyinLinkResolver,
) : ViewModel() {

    private val editor = MutableStateFlow<StyleEditorDraft?>(null)
    private val busy = MutableStateFlow(false)
    private val importing = MutableStateFlow(false)

    private var originalDraftStyle: ReminderStyle? = null
    private val pendingFiles = mutableSetOf<String>()

    private val extraState = combine(editor, busy, importing) { draft, isBusy, isImporting ->
        Triple(draft, isBusy, isImporting)
    }

    val state: StateFlow<FullscreenStyleUiState> = combine(
        styleRepository.observeAll(),
        settingsRepository.settings,
        extraState,
    ) { styles, settings, extra ->
        val (draft, isBusy, isImporting) = extra
        FullscreenStyleUiState(
            styles = styles,
            settings = settings,
            selectedStyle = resolveSelectedReminderStyle(styles, settings),
            editor = draft,
            busy = isBusy,
            importing = isImporting || draft?.importing == true,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FullscreenStyleUiState(),
    )

    private val _effects = Channel<FullscreenStyleEffect>(Channel.BUFFERED)
    val effects: Flow<FullscreenStyleEffect> = _effects.receiveAsFlow()

    fun selectStyle(style: ReminderStyle) = viewModelScope.launch {
        if (!style.isEnabled(settingsRepository.current())) {
            sendToast("「${style.name}」已关闭，先开启再使用")
            return@launch
        }
        val builtIn = style.builtInStyle
        settingsRepository.update { settings ->
            if (style.isBuiltIn && builtIn != null) {
                settings.copy(
                    alarmVisualStyle = builtIn,
                    selectedReminderStyleId = null,
                )
            } else {
                settings.copy(
                    selectedReminderStyleId = style.id,
                    alarmVisualStyle = builtIn ?: settings.alarmVisualStyle,
                )
            }
        }
        sendToast("已切换为「${style.name}」")
    }

    fun toggleBuiltInStyle(style: ReminderStyle) = viewModelScope.launch {
        if (!style.isBuiltIn) return@launch
        val current = settingsRepository.current()
        val enable = !style.isEnabled(current)
        val disabled = if (enable) {
            current.disabledBuiltInStyleIds - style.id
        } else {
            current.disabledBuiltInStyleIds + style.id
        }
        if (disabled.size >= builtInReminderStyles().size) {
            sendToast("至少保留一个开启的内置样式")
            return@launch
        }
        applyDisabledBuiltIns(current, disabled)
        sendToast(if (enable) "已开启「${style.name}」" else "已关闭「${style.name}」")
    }

    fun toggleBuiltInCategory(category: ReminderStyleCategory) = viewModelScope.launch {
        val ids = category.builtInStyleIds()
        if (ids.isEmpty()) return@launch
        val current = settingsRepository.current()
        val allDisabled = ids.all { it in current.disabledBuiltInStyleIds }
        val disabled = if (allDisabled) {
            current.disabledBuiltInStyleIds - ids.toSet()
        } else {
            current.disabledBuiltInStyleIds + ids
        }
        if (disabled.size >= builtInReminderStyles().size) {
            sendToast("至少保留一个开启的内置样式")
            return@launch
        }
        applyDisabledBuiltIns(current, disabled)
        sendToast(if (allDisabled) "已开启「${category.label}」全部样式" else "已关闭「${category.label}」全部样式")
    }

    private suspend fun applyDisabledBuiltIns(current: AppSettings, disabled: Set<String>) {
        val styles = styleRepository.observeAll().first()
        val before = resolveSelectedReminderStyle(styles, current)
        val after = resolveSelectedReminderStyle(styles, current.copy(disabledBuiltInStyleIds = disabled))
        val needsFallback = before.isBuiltIn && before.id in disabled
        settingsRepository.update { settings ->
            var next = settings.copy(disabledBuiltInStyleIds = disabled)
            if (needsFallback) {
                next = next.copy(
                    selectedReminderStyleId = null,
                    alarmVisualStyle = after.builtInStyle ?: next.alarmVisualStyle,
                )
            }
            next
        }
    }

    fun startNewDraft() {
        cleanupDraftOnClose()
        pendingFiles.clear()
        originalDraftStyle = null
        val id = "custom_${UUID.randomUUID()}"
        editor.value = StyleEditorDraft(id = id)
    }

    fun startEdit(style: ReminderStyle) {
        if (!style.editable) return
        cleanupDraftOnClose()
        pendingFiles.clear()
        originalDraftStyle = style
        val hasBackground = when (style.backgroundType) {
            ReminderBackgroundType.BUILT_IN -> style.builtInStyle != null
            ReminderBackgroundType.IMAGE -> style.previewImages.any { File(it).exists() }
            ReminderBackgroundType.VIDEO -> style.mediaPath?.let { File(it).exists() } == true
            ReminderBackgroundType.WEB -> style.webUrl?.isNotBlank() == true
        }
        editor.value = StyleEditorDraft(
            id = style.id,
            name = style.name,
            description = style.description,
            backgroundType = style.backgroundType,
            builtInStyle = style.builtInStyle,
            mediaPath = style.mediaPath,
            imagePaths = style.imagePaths,
            webUrl = style.webUrl.orEmpty(),
            sourceUrl = style.sourceUrl,
            category = style.category,
            scaleMode = style.scaleMode,
            muted = style.muted,
            loop = style.loop,
            overlayAlpha = style.overlayAlpha,
            blurRadiusDp = style.blurRadiusDp,
            hasBackground = hasBackground,
        )
    }

    fun duplicateBuiltIn(style: ReminderStyle) {
        val builtIn = style.builtInStyle ?: return
        cleanupDraftOnClose()
        pendingFiles.clear()
        originalDraftStyle = null
        val id = "custom_${UUID.randomUUID()}"
        editor.value = StyleEditorDraft(
            id = id,
            name = "${style.name} 副本",
            description = style.description,
            backgroundType = ReminderBackgroundType.BUILT_IN,
            builtInStyle = builtIn,
            category = builtIn.catalogCategory,
            overlayAlpha = 0f,
            blurRadiusDp = 0f,
            hasBackground = true,
        )
    }

    fun closeEditor() {
        if (importing.value) {
            sendToast("正在导入背景，请稍候")
            return
        }
        cleanupDraftOnClose()
        pendingFiles.clear()
        originalDraftStyle = null
        editor.value = null
    }

    fun updateName(value: String) = updateDraft { it.copy(name = value.take(40)) }
    fun updateDescription(value: String) = updateDraft { it.copy(description = value.take(120)) }
    fun updateScaleMode(value: BackgroundScaleMode) = updateDraft { it.copy(scaleMode = value) }
    fun updateMuted(value: Boolean) = updateDraft { it.copy(muted = value) }
    fun updateLoop(value: Boolean) = updateDraft { it.copy(loop = value) }
    fun updateOverlayAlpha(value: Float) = updateDraft { it.copy(overlayAlpha = value.coerceIn(0f, 0.85f)) }
    fun updateBlurRadius(value: Float) = updateDraft { it.copy(blurRadiusDp = value.coerceIn(0f, 30f)) }

    fun importImage(uri: Uri) {
        val draft = editor.value ?: return
        if (importing.value) return
        viewModelScope.launch {
            importing.value = true
            setDraftImporting(true)
            val result = copyUriToStyleDir(
                uri = uri,
                styleId = draft.id,
                prefix = "image",
                fallbackExtension = "img",
                maxBytes = MAX_IMAGE_BYTES,
            )
            result.onSuccess { path ->
                pendingFiles += path
                updateDraftIfId(draft.id) {
                    it.copy(
                        overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                        backgroundType = ReminderBackgroundType.IMAGE,
                        builtInStyle = null,
                        mediaPath = path,
                        imagePaths = emptyList(),
                        webUrl = "",
                        sourceUrl = null,
                        category = ReminderStyleCategory.CUSTOM_IMAGE,
                        hasBackground = true,
                        name = it.name.ifBlank { "图片背景" },
                        description = it.description.ifBlank { "本地图片背景 · 可调遮罩与模糊" },
                    )
                }
                sendToast("图片已导入，保存后生效")
            }.onFailure { error ->
                sendToast("导入图片失败：${error.message ?: "无法读取文件"}")
            }
            setDraftImporting(false)
            importing.value = false
        }
    }

    fun importVideo(uri: Uri) {
        val draft = editor.value ?: return
        if (importing.value) return
        viewModelScope.launch {
            importing.value = true
            setDraftImporting(true)
            val result = copyUriToStyleDir(
                uri = uri,
                styleId = draft.id,
                prefix = "video",
                fallbackExtension = "mp4",
                maxBytes = MAX_VIDEO_BYTES,
            )
            result.onSuccess { path ->
                pendingFiles += path
                updateDraftIfId(draft.id) {
                    it.copy(
                        overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                        backgroundType = ReminderBackgroundType.VIDEO,
                        builtInStyle = null,
                        mediaPath = path,
                        imagePaths = emptyList(),
                        webUrl = "",
                        sourceUrl = null,
                        category = ReminderStyleCategory.CUSTOM_VIDEO,
                        muted = true,
                        loop = true,
                        hasBackground = true,
                        name = it.name.ifBlank { "视频背景" },
                        description = it.description.ifBlank { "本地视频背景 · 默认静音循环" },
                    )
                }
                sendToast("视频已导入，保存后生效")
            }.onFailure { error ->
                sendToast("导入视频失败：${error.message ?: "无法读取文件"}")
            }
            setDraftImporting(false)
            importing.value = false
        }
    }

    fun setWebUrl(rawUrl: String): Boolean {
        val url = rawUrl.trim()
        val host = runCatching { URI(url).host }.getOrNull()
        val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
        if (host.isNullOrBlank() || scheme !in setOf("http", "https")) {
            sendToast("请输入以 http:// 或 https:// 开头的有效网页地址")
            return false
        }
        updateDraft {
            it.copy(
                overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                webUrl = url,
                backgroundType = ReminderBackgroundType.WEB,
                builtInStyle = null,
                mediaPath = null,
                imagePaths = emptyList(),
                sourceUrl = null,
                category = ReminderStyleCategory.CUSTOM_WEB,
                hasBackground = true,
                name = it.name.ifBlank { "网页背景" },
                description = it.description.ifBlank { "网页实时背景 · 不响应点击" },
            )
        }
        return true
    }

    fun importDouyin(shareText: String, onDone: (Boolean) -> Unit = {}) {
        val draft = editor.value ?: return
        if (importing.value) return
        viewModelScope.launch {
            importing.value = true
            setDraftImporting(true)
            val draftId = draft.id
            val pendingBefore = pendingFiles.toSet()
            try {
                val media = douyinResolver.resolve(shareText)
                val dir = styleDir(draftId)
                val stamp = System.currentTimeMillis()
                if (media.isImages) {
                    val downloaded = mutableListOf<String>()
                    media.imageUrls.take(MAX_DOUYIN_IMAGES).forEachIndexed { index, url ->
                        val file = File(dir, "douyin_${stamp}_$index.img")
                        douyinResolver.download(
                            url = url,
                            destination = file,
                            maxBytes = MAX_IMAGE_BYTES,
                            referer = media.sourceUrl,
                        )
                        pendingFiles += file.absolutePath
                        downloaded += file.absolutePath
                    }
                    if (downloaded.isEmpty()) throw IOException("图文下载失败")
                    updateDraftIfId(draftId) {
                        it.copy(
                            overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                            backgroundType = ReminderBackgroundType.IMAGE,
                            builtInStyle = null,
                            mediaPath = downloaded.first(),
                            imagePaths = downloaded,
                            webUrl = "",
                            sourceUrl = media.sourceUrl,
                            category = ReminderStyleCategory.CUSTOM_DOUYIN,
                            hasBackground = true,
                            name = media.title.take(26),
                            description = "抖音图文 · ${downloaded.size} 张图片轮播",
                        )
                    }
                    sendToast("已导入抖音图文（${downloaded.size} 张图）")
                } else {
                    var imported = false
                    if (media.videoUrl != null) {
                        runCatching {
                            val file = File(dir, "douyin_${stamp}.mp4")
                            douyinResolver.download(
                                url = media.videoUrl,
                                destination = file,
                                maxBytes = MAX_VIDEO_BYTES,
                                referer = media.sourceUrl,
                            )
                            file
                        }.onSuccess { file ->
                            pendingFiles += file.absolutePath
                            updateDraftIfId(draftId) {
                                it.copy(
                                    overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                                    backgroundType = ReminderBackgroundType.VIDEO,
                                    builtInStyle = null,
                                    mediaPath = file.absolutePath,
                                    imagePaths = emptyList(),
                                    webUrl = "",
                                    sourceUrl = media.sourceUrl,
                                    category = ReminderStyleCategory.CUSTOM_DOUYIN,
                                    muted = true,
                                    loop = true,
                                    hasBackground = true,
                                    name = media.title.take(26),
                                    description = "抖音视频背景 · 默认静音循环",
                                )
                            }
                            imported = true
                            sendToast("已导入抖音视频背景")
                        }
                    }
                    if (!imported && media.coverUrls.isNotEmpty()) {
                        val file = File(dir, "douyin_${stamp}.img")
                        douyinResolver.download(
                            url = media.coverUrls.first(),
                            destination = file,
                            maxBytes = MAX_IMAGE_BYTES,
                            referer = media.sourceUrl,
                        )
                        pendingFiles += file.absolutePath
                        updateDraftIfId(draftId) {
                            it.copy(
                                overlayAlpha = if (it.backgroundType == ReminderBackgroundType.BUILT_IN && it.overlayAlpha <= 0.01f) 0.42f else it.overlayAlpha,
                                backgroundType = ReminderBackgroundType.IMAGE,
                                builtInStyle = null,
                                mediaPath = file.absolutePath,
                                imagePaths = emptyList(),
                                webUrl = "",
                                sourceUrl = media.sourceUrl,
                                category = ReminderStyleCategory.CUSTOM_DOUYIN,
                                hasBackground = true,
                                name = media.title.take(26),
                                description = "抖音封面图 · 视频下载失败时自动降级",
                            )
                        }
                        imported = true
                        sendToast("视频直链下载失败，已改用抖音封面图")
                    }
                    if (!imported) throw IOException("没有可下载的视频或图片")
                }
                onDone(true)
            } catch (error: Throwable) {
                pendingFiles.filter { it !in pendingBefore }.forEach { path ->
                    pendingFiles.remove(path)
                    runCatching { File(path).delete() }
                }
                sendToast(error.message ?: "抖音链接解析失败，请保存到相册后本地导入")
                onDone(false)
            } finally {
                setDraftImporting(false)
                importing.value = false
            }
        }
    }

    fun saveDraft(apply: Boolean) {
        val draft = editor.value ?: return
        if (busy.value) return
        val name = draft.name.trim().ifBlank { defaultName(draft) }
        val valid = when (draft.backgroundType) {
            ReminderBackgroundType.BUILT_IN -> draft.builtInStyle != null
            ReminderBackgroundType.IMAGE -> draft.previewImages.any { File(it).exists() }
            ReminderBackgroundType.VIDEO -> draft.mediaPath?.let { File(it).exists() } == true
            ReminderBackgroundType.WEB -> draft.webUrl.trim().let { url ->
                val scheme = runCatching { URI(url).scheme?.lowercase() }.getOrNull()
                val host = runCatching { URI(url).host }.getOrNull()
                scheme in setOf("http", "https") && !host.isNullOrBlank()
            }
        }
        if (!valid) {
            sendToast("请先选择有效的背景来源（图片 / 视频 / 网页 / 抖音链接）")
            return
        }
        val original = originalDraftStyle
        val style = ReminderStyle(
            id = draft.id,
            name = name,
            description = draft.description.trim(),
            origin = ReminderStyleOrigin.CUSTOM,
            category = draft.category,
            backgroundType = draft.backgroundType,
            builtInStyle = if (draft.backgroundType == ReminderBackgroundType.BUILT_IN) draft.builtInStyle else null,
            mediaPath = if (draft.backgroundType == ReminderBackgroundType.IMAGE ||
                draft.backgroundType == ReminderBackgroundType.VIDEO
            ) {
                draft.mediaPath ?: draft.imagePaths.firstOrNull()
            } else {
                null
            },
            imagePaths = if (draft.backgroundType == ReminderBackgroundType.IMAGE) draft.imagePaths else emptyList(),
            webUrl = if (draft.backgroundType == ReminderBackgroundType.WEB) draft.webUrl.trim() else null,
            sourceUrl = draft.sourceUrl?.takeIf { it.isNotBlank() },
            scaleMode = draft.scaleMode,
            muted = draft.muted,
            loop = draft.loop,
            overlayAlpha = draft.overlayAlpha.coerceIn(0f, 0.85f),
            blurRadiusDp = draft.blurRadiusDp.coerceIn(0f, 30f),
            createdAt = original?.createdAt ?: 0L,
        )
        viewModelScope.launch {
            busy.value = true
            runCatching { styleRepository.save(style) }.onSuccess { saved ->
                cleanupUnreferencedFiles(saved)
                pendingFiles.clear()
                if (apply) {
                    settingsRepository.update {
                        it.copy(
                            selectedReminderStyleId = saved.id,
                            alarmVisualStyle = saved.builtInStyle ?: it.alarmVisualStyle,
                        )
                    }
                }
                originalDraftStyle = null
                editor.value = null
                sendToast(if (apply) "已保存并使用「${saved.name}」" else "样式已保存")
            }.onFailure { error ->
                sendToast("保存失败：${error.message ?: "未知错误"}")
            }
            busy.value = false
        }
    }

    fun deleteStyle(style: ReminderStyle) {
        if (!style.deletable) return
        viewModelScope.launch {
            runCatching { styleRepository.delete(style.id) }.onSuccess {
                val current = settingsRepository.current()
                val enabledBuiltIns = builtInReminderStyles().filter { it.isEnabled(current) }
                val fallbackBuiltIn = style.builtInStyle
                    ?.takeIf { builtIn -> enabledBuiltIns.any { it.builtInStyle == builtIn } }
                    ?: enabledBuiltIns.firstOrNull()?.builtInStyle
                    ?: current.alarmVisualStyle
                settingsRepository.update { settings ->
                    if (settings.selectedReminderStyleId == style.id) {
                        settings.copy(
                            selectedReminderStyleId = null,
                            alarmVisualStyle = fallbackBuiltIn,
                        )
                    } else {
                        settings
                    }
                }
                sendToast("已删除样式「${style.name}」")
            }.onFailure { error ->
                sendToast("删除失败：${error.message ?: "未知错误"}")
            }
        }
    }

    private fun updateDraft(transform: (StyleEditorDraft) -> StyleEditorDraft) {
        editor.value = editor.value?.let(transform)
    }

    private fun updateDraftIfId(id: String, transform: (StyleEditorDraft) -> StyleEditorDraft) {
        val current = editor.value ?: return
        if (current.id == id) editor.value = transform(current)
    }

    private fun setDraftImporting(value: Boolean) {
        updateDraft { it.copy(importing = value) }
    }

    private fun sendToast(text: String) {
        viewModelScope.launch { _effects.send(FullscreenStyleEffect.Toast(text)) }
    }

    private fun cleanupDraftOnClose() {
        val draft = editor.value ?: return
        val original = originalDraftStyle
        if (original == null) {
            val dir = styleDir(draft.id)
            runCatching { if (dir.exists()) dir.deleteRecursively() }
        } else {
            pendingFiles.forEach { path ->
                if (!isReferencedByOriginal(path, original)) {
                    runCatching { File(path).delete() }
                }
            }
        }
    }

    private fun isReferencedByOriginal(path: String, original: ReminderStyle): Boolean {
        return path == original.mediaPath || path in original.imagePaths
    }

    private fun cleanupUnreferencedFiles(saved: ReminderStyle) {
        val dir = styleDir(saved.id)
        if (!dir.exists()) return
        val keep = buildSet {
            saved.mediaPath?.takeIf { it.isNotBlank() }?.let { add(File(it).absolutePath) }
            saved.imagePaths.forEach { add(File(it).absolutePath) }
        }
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (file.absolutePath !in keep) file.delete()
            }
        }
    }

    private suspend fun copyUriToStyleDir(
        uri: Uri,
        styleId: String,
        prefix: String,
        fallbackExtension: String,
        maxBytes: Long,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = styleDir(styleId).apply { mkdirs() }
            val resolver = context.contentResolver
            val mime = runCatching { resolver.getType(uri) }.getOrNull()
            val extension = extensionForMime(mime) ?: fallbackExtension
            val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.$extension")
            val part = File(dir, dest.name + ".part")
            try {
                val input = resolver.openInputStream(uri) ?: throw IOException("无法打开所选文件")
                input.use { ins ->
                    FileOutputStream(part).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = ins.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > maxBytes) {
                                throw IOException("文件过大，图片不超过 30MB、视频不超过 120MB")
                            }
                            out.write(buffer, 0, read)
                        }
                    }
                }
                if (part.length() <= 0L) throw IOException("所选文件为空")
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) {
                    part.copyTo(dest, overwrite = true)
                    part.delete()
                }
                dest.absolutePath
            } catch (error: Throwable) {
                runCatching { part.delete() }
                runCatching { dest.delete() }
                throw error
            }
        }
    }

    private fun extensionForMime(mime: String?): String? = when (mime?.lowercase()) {
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/heic", "image/heif" -> "heic"
        "video/mp4" -> "mp4"
        "video/webm" -> "webm"
        "video/3gpp" -> "3gp"
        "video/quicktime" -> "mov"
        "video/x-matroska" -> "mkv"
        else -> null
    }

    private fun styleDir(styleId: String): File {
        require(styleId.matches(Regex("[A-Za-z0-9_-]+"))) { "样式目录无效" }
        return File(File(context.filesDir, "reminder_styles"), styleId)
    }

    private fun defaultName(draft: StyleEditorDraft): String = when (draft.backgroundType) {
        ReminderBackgroundType.BUILT_IN -> draft.builtInStyle?.name ?: "自定义样式"
        ReminderBackgroundType.IMAGE -> if (draft.imagePaths.size > 1) "抖音图文背景" else "图片背景"
        ReminderBackgroundType.VIDEO -> "视频背景"
        ReminderBackgroundType.WEB -> "网页背景"
    }

    private companion object {
        const val MAX_IMAGE_BYTES = 30L * 1024L * 1024L
        const val MAX_VIDEO_BYTES = 120L * 1024L * 1024L
        const val MAX_DOUYIN_IMAGES = 9
    }
}
