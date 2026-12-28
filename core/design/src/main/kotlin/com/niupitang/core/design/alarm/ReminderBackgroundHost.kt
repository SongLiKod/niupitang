package com.niupitang.core.design.alarm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.niupitang.core.design.theme.LocalSugarColors
import com.niupitang.domain.model.BackgroundScaleMode
import com.niupitang.domain.model.ReminderBackgroundType
import com.niupitang.domain.model.ReminderStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 自定义全屏提醒的背景层：图片（含图文轮播）、视频、网页。
 * 前景文字和按钮由 AlarmFullscreenContent 固定绘制在它上方，自定义背景不会拦截点击。
 */
@Composable
fun ReminderBackgroundHost(
    style: ReminderStyle,
    fallback: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    if (style.backgroundType == ReminderBackgroundType.BUILT_IN || style.builtInStyle != null && style.mediaPath == null && style.webUrl == null) {
        fallback()
        return
    }
    val blurModifier = if (style.blurRadiusDp > 0f && !compact &&
        (style.backgroundType == ReminderBackgroundType.IMAGE || style.backgroundType == ReminderBackgroundType.VIDEO)
    ) {
        Modifier.blur(style.blurRadiusDp.dp)
    } else {
        Modifier
    }
    Box(modifier.fillMaxSize().clipToBounds().then(blurModifier)) {
        fallback()
        when (style.backgroundType) {
            ReminderBackgroundType.IMAGE -> ImageBackgroundLayer(style, compact)
            ReminderBackgroundType.VIDEO -> VideoBackgroundLayer(style, compact)
            ReminderBackgroundType.WEB -> WebBackgroundLayer(style, compact)
            ReminderBackgroundType.BUILT_IN -> Unit
        }
    }
}

@Composable
private fun ImageBackgroundLayer(style: ReminderStyle, compact: Boolean) {
    val paths = style.previewImages.filter { File(it).exists() }
    if (paths.isEmpty()) return
    var index by remember(paths) { mutableIntStateOf(0) }
    if (paths.size > 1 && !compact) {
        LaunchedEffect(paths) {
            while (isActive) {
                delay(4600L)
                index = (index + 1) % paths.size
            }
        }
    }
    val currentPath = paths.getOrElse(index % paths.size) { paths.first() }
    val bitmap by produceState<Bitmap?>(initialValue = null, currentPath) {
        value = withContext(Dispatchers.IO) { decodeSampledBitmap(currentPath) }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = null,
            contentScale = if (style.scaleMode == BackgroundScaleMode.COVER) ContentScale.Crop else ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun VideoBackgroundLayer(style: ReminderStyle, compact: Boolean) {
    if (compact) {
        CustomBackgroundPlaceholder("视频背景")
        return
    }
    val path = style.mediaPath?.takeIf { File(it).exists() } ?: return
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            BackgroundVideoView(context).apply {
                bind(path, style.loop, style.muted, style.scaleMode)
            }
        },
        update = { view ->
            view.bind(path, style.loop, style.muted, style.scaleMode)
        },
        onRelease = { view -> view.releasePlayer() },
    )
}

@Composable
private fun WebBackgroundLayer(style: ReminderStyle, compact: Boolean) {
    if (compact) {
        CustomBackgroundPlaceholder("网页背景")
        return
    }
    val rawUrl = style.webUrl?.trim().orEmpty()
    val safeUrl = runCatching { Uri.parse(rawUrl) }.getOrNull()
        ?.takeIf { it.scheme?.lowercase() in setOf("http", "https") && !it.host.isNullOrBlank() }
        ?.toString() ?: return
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            var loadFailed = false
            WebView(context).apply {
                setBackgroundColor(AndroidColor.TRANSPARENT)
                visibility = View.INVISIBLE
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                setOnTouchListener { _, _ -> true }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.javaScriptCanOpenWindowsAutomatically = false
                settings.setSupportMultipleWindows(false)
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.mediaPlaybackRequiresUserGesture = true
                settings.builtInZoomControls = false
                settings.displayZoomControls = false
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                        loadFailed = false
                    }

                    override fun onPageFinished(view: WebView, url: String) {
                        view.visibility = if (loadFailed) View.GONE else View.VISIBLE
                    }

                    override fun onReceivedError(
                        view: WebView,
                        request: WebResourceRequest,
                        error: android.webkit.WebResourceError,
                    ) {
                        if (request.isForMainFrame) {
                            loadFailed = true
                            view.visibility = View.GONE
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        errorResponse: android.webkit.WebResourceResponse,
                    ) {
                        if (request.isForMainFrame && errorResponse.statusCode >= 400) {
                            loadFailed = true
                            view.visibility = View.GONE
                        }
                    }

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val scheme = request.url.scheme?.lowercase()
                        return scheme != "http" && scheme != "https"
                    }

                    @Deprecated("Deprecated in Java")
                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                        val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull()
                        return scheme != "http" && scheme != "https"
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onCreateWindow(
                        view: WebView,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: android.os.Message,
                    ): Boolean = false
                }
                tag = safeUrl
                loadUrl(safeUrl)
            }
        },
        update = { view ->
            if (view.tag != safeUrl) {
                view.tag = safeUrl
                view.stopLoading()
                view.loadUrl(safeUrl)
            }
        },
        onRelease = { view ->
            runCatching {
                view.stopLoading()
                view.loadUrl("about:blank")
                view.removeAllViews()
                view.destroy()
            }
        },
    )
}

@Composable
private fun CustomBackgroundPlaceholder(label: String) {
    val colors = LocalSugarColors.current
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.surface2, colors.caramel.copy(alpha = 0.34f), colors.surface),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = colors.ink2, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

private fun decodeSampledBitmap(path: String, reqWidth: Int = 1440, reqHeight: Int = 2400): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > reqWidth * 2 || bounds.outHeight / sample > reqHeight * 2) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            path,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    }.getOrNull()
}

/** 用 TextureView + MediaPlayer 播放本地视频；支持铺满裁剪和适应留边，不依赖额外播放器库。 */
private class BackgroundVideoView(context: Context) : FrameLayout(context) {
    private val textureView = TextureView(context)
    private var player: MediaPlayer? = null
    private var surface: android.view.Surface? = null
    private var path: String? = null
    private var loop: Boolean = true
    private var muted: Boolean = true
    private var scaleMode: BackgroundScaleMode = BackgroundScaleMode.COVER
    private var videoWidth: Int = 0
    private var videoHeight: Int = 0
    private var surfaceAvailable: Boolean = false

    init {
        setBackgroundColor(AndroidColor.TRANSPARENT)
        addView(textureView, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER))
        textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
                surfaceAvailable = true
                preparePlayerIfNeeded()
            }

            override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
                updateTransform()
            }

            override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                surfaceAvailable = false
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
        }
    }

    fun bind(path: String, loop: Boolean, muted: Boolean, scaleMode: BackgroundScaleMode) {
        val changed = this.path != path
        this.path = path
        this.loop = loop
        this.muted = muted
        this.scaleMode = scaleMode
        if (changed) {
            releasePlayer()
            videoWidth = 0
            videoHeight = 0
            textureView.visibility = View.VISIBLE
            preparePlayerIfNeeded()
        } else {
            player?.let {
                runCatching {
                    it.isLooping = loop
                    val volume = if (muted) 0f else 1f
                    it.setVolume(volume, volume)
                }
            }
            updateTransform()
        }
    }

    private fun preparePlayerIfNeeded() {
        val filePath = path ?: return
        if (!surfaceAvailable || !textureView.isAvailable || player != null) return
        if (!File(filePath).exists()) return
        val mp = MediaPlayer()
        val surfaceTexture = textureView.surfaceTexture ?: return
        val surface = android.view.Surface(surfaceTexture)
        player = mp
        this.surface = surface
        runCatching {
            mp.setDataSource(filePath)
            mp.setSurface(surface)
            mp.isLooping = loop
            val volume = if (muted) 0f else 1f
            mp.setVolume(volume, volume)
            mp.setOnVideoSizeChangedListener { _, width, height ->
                videoWidth = width
                videoHeight = height
                updateTransform()
            }
            mp.setOnPreparedListener { prepared ->
                if (player !== prepared) return@setOnPreparedListener
                videoWidth = prepared.videoWidth
                videoHeight = prepared.videoHeight
                textureView.visibility = View.VISIBLE
                updateTransform()
                runCatching { prepared.start() }
            }
            mp.setOnErrorListener { _, _, _ ->
                textureView.visibility = View.GONE
                true
            }
            mp.prepareAsync()
        }.onFailure { failure ->
            releasePlayer()
        }
    }

    private fun updateTransform() {
        val vw = videoWidth
        val vh = videoHeight
        val viewW = width.toFloat()
        val viewH = height.toFloat()
        if (vw <= 0 || vh <= 0 || viewW <= 0f || viewH <= 0f) {
            textureView.setTransform(null)
            return
        }
        val scale = when (scaleMode) {
            BackgroundScaleMode.COVER -> maxOf(viewW / vw, viewH / vh)
            BackgroundScaleMode.FIT -> minOf(viewW / vw, viewH / vh)
        }
        val sx = scale * vw / viewW
        val sy = scale * vh / viewH
        val matrix = Matrix().apply {
            setScale(sx, sy, viewW / 2f, viewH / 2f)
        }
        textureView.setTransform(matrix)
    }

    fun releasePlayer() {
        val current = player
        player = null
        if (current != null) {
            runCatching { if (current.isPlaying) current.stop() }
            runCatching { current.reset() }
            runCatching { current.release() }
        }
        runCatching { surface?.release() }
        surface = null
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateTransform()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        preparePlayerIfNeeded()
    }

    override fun onDetachedFromWindow() {
        releasePlayer()
        super.onDetachedFromWindow()
    }
}
