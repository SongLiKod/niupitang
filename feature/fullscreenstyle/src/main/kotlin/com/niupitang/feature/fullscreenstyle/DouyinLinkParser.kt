package com.niupitang.feature.fullscreenstyle

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

data class DouyinResolvedMedia(
    val title: String,
    val sourceUrl: String,
    val videoUrl: String? = null,
    val imageUrls: List<String> = emptyList(),
    val coverUrls: List<String> = emptyList(),
) {
    val isImages: Boolean get() = imageUrls.isNotEmpty()
}

/**
 * 仅做本机 best-effort 解析：从公开抖音分享页里提取标题、视频或图文图片地址。
 * 不绕过登录、付费、水印或 DRM；页面结构变化或链接失效时由界面引导用户本地导入。
 */
object DouyinLinkParser {
    private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    private val RENDER_DATA_REGEX = Regex(
        """<script[^>]*id=["']RENDER_DATA["'][^>]*>(.*?)</script>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    fun extractLink(text: String): String? {
        val match = URL_REGEX.find(text.trim()) ?: return null
        return match.value.trim().trimEnd(
            '。', '，', ',', '.', ';', '；', '！', '!', '）', ')', ']', '】', '"', '\'',
        )
    }

    fun isDouyinUrl(url: String): Boolean {
        val host = runCatching { java.net.URI(url).host }.getOrNull()?.lowercase() ?: return false
        return host == "douyin.com" || host.endsWith(".douyin.com") ||
            host == "iesdouyin.com" || host.endsWith(".iesdouyin.com")
    }

    fun parseHtml(html: String, sourceUrl: String): DouyinResolvedMedia? {
        val candidates = buildList {
            extractRouterData(html)?.let(::add)
            extractRenderData(html)?.let(::add)
        }
        for (root in candidates) {
            val item = findItemObject(root) ?: continue
            buildMedia(item, sourceUrl)?.let { return it }
        }
        return null
    }

    internal fun extractRouterData(html: String): JSONObject? {
        val marker = html.indexOf("_ROUTER_DATA")
        if (marker < 0) return null
        val start = html.indexOf('{', marker)
        if (start < 0) return null
        val raw = takeBalancedJsonObject(html, start) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    internal fun extractRenderData(html: String): JSONObject? {
        val match = RENDER_DATA_REGEX.find(html) ?: return null
        val decoded = runCatching { URLDecoder.decode(match.groupValues[1].trim(), "UTF-8") }.getOrNull()
            ?: return null
        return runCatching { JSONObject(decoded) }.getOrNull()
    }

    private fun takeBalancedJsonObject(text: String, start: Int): String? {
        if (start !in text.indices || text[start] != '{') return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            if (inString) {
                if (escaped) escaped = false else if (c == '\\') escaped = true else if (c == '"') inString = false
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null
    }

    private fun findItemObject(node: Any?): JSONObject? {
        when (node) {
            is JSONObject -> {
                val list = node.optJSONArray("item_list")
                if (list != null && list.length() > 0) {
                    list.optJSONObject(0)?.let { return it }
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "item_list") continue
                    findItemObject(node.opt(key))?.let { return it }
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findItemObject(node.opt(i))?.let { return it }
                }
            }
        }
        return null
    }

    private fun buildMedia(item: JSONObject, sourceUrl: String): DouyinResolvedMedia? {
        val rawTitle = sequenceOf(
            item.optString("desc"),
            item.optString("title"),
            item.optJSONObject("share_info")?.optString("share_title"),
            item.optJSONObject("preview_video_info")?.optString("desc"),
        ).firstOrNull { !it.isNullOrBlank() }.orEmpty()
        val title = cleanTitle(rawTitle)

        val video = item.optJSONObject("video")
        val coverUrls = buildList {
            listOf("cover", "origin_cover", "dynamic_cover").forEach { key ->
                collectUrlList(video?.optJSONObject(key))?.let { addAll(it) }
            }
        }.distinct()

        val images = item.optJSONArray("images")
        val imageUrls = buildList {
            if (images != null) {
                for (i in 0 until images.length()) {
                    val image = images.optJSONObject(i) ?: continue
                    val urls = collectUrlList(image).orEmpty()
                    val preferred = urls.firstOrNull { !it.contains(".heic", true) } ?: urls.firstOrNull()
                    if (preferred != null && (preferred.startsWith("http://") || preferred.startsWith("https://"))) {
                        add(preferred)
                    }
                }
            }
        }.distinct()

        if (imageUrls.isNotEmpty()) {
            return DouyinResolvedMedia(
                title = title.ifBlank { "抖音图文背景" },
                sourceUrl = sourceUrl,
                videoUrl = null,
                imageUrls = imageUrls.take(12),
                coverUrls = coverUrls,
            )
        }

        val videoUrl = collectVideoUrls(item, video).firstOrNull()
        if (videoUrl == null && coverUrls.isEmpty()) return null
        return DouyinResolvedMedia(
            title = title.ifBlank { if (videoUrl != null) "抖音视频背景" else "抖音背景" },
            sourceUrl = sourceUrl,
            videoUrl = videoUrl,
            imageUrls = emptyList(),
            coverUrls = coverUrls,
        )
    }

    private fun collectVideoUrls(item: JSONObject, video: JSONObject?): List<String> = buildList {
        val play = video?.optJSONObject("play_addr")
        collectUrlList(play)?.let { addAll(it) }
        collectUrlList(video?.optJSONObject("play_addr_h264"))?.let { addAll(it) }
        collectUrlList(video?.optJSONObject("play_addr_265"))?.let { addAll(it) }
        val bitRates = video?.optJSONArray("bit_rate")
        if (bitRates != null) {
            for (i in 0 until bitRates.length()) {
                val rate = bitRates.optJSONObject(i) ?: continue
                collectUrlList(rate.optJSONObject("play_addr"))?.let { addAll(it) }
            }
        }
        collectUrlList(video?.optJSONObject("download_addr"))?.let { addAll(it) }
        val playInfo = item.optJSONObject("video")
        collectUrlList(playInfo?.optJSONObject("play_addr"))?.let { addAll(it) }
    }.filter { it.startsWith("http://") || it.startsWith("https://") }
        .filterNot { it.contains(".mp3", true) || it.contains(".jpeg", true) || it.contains(".jpg", true) }
        .distinct()

    private fun collectUrlList(container: JSONObject?): List<String>? {
        if (container == null) return null
        val arrays = listOf(
            container.optJSONArray("url_list"),
            container.optJSONArray("download_url_list"),
            container.optJSONArray("backup_url_list"),
        )
        return arrays.filterNotNull().flatMap { array ->
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i)
                    if (value.startsWith("http://") || value.startsWith("https://")) add(value)
                }
            }
        }.takeIf { it.isNotEmpty() }
    }

    private fun cleanTitle(raw: String): String {
        return raw.replace('\n', ' ').replace('\r', ' ')
            .trim()
            .substringBefore(" #")
            .trim()
            .take(26)
    }
}
