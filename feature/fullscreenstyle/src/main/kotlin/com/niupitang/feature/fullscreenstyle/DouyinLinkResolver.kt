package com.niupitang.feature.fullscreenstyle

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DouyinLinkResolver @Inject constructor() {

    suspend fun resolve(shareTextOrLink: String): DouyinResolvedMedia = withContext(Dispatchers.IO) {
        val link = DouyinLinkParser.extractLink(shareTextOrLink)
            ?: throw IllegalArgumentException("没有找到抖音链接，请先复制分享链接")
        if (!DouyinLinkParser.isDouyinUrl(link)) {
            throw IllegalArgumentException("只支持抖音分享链接（douyin.com / iesdouyin.com）")
        }
        val page = fetchPage(link)
        DouyinLinkParser.parseHtml(page.second, link)
            ?: throw IllegalStateException("没有解析到公开的视频或图片，可以先保存到相册后本地导入")
    }

    suspend fun download(url: String, destination: File, maxBytes: Long, referer: String? = null) =
        withContext(Dispatchers.IO) {
            destination.parentFile?.mkdirs()
            if (destination.exists()) destination.delete()
            val part = File(destination.parentFile, destination.name + ".part")
            if (part.exists()) part.delete()
            var current = URL(url)
            var connection: HttpURLConnection? = null
            try {
                var redirects = 0
                while (true) {
                    val conn = openConnection(current, referer)
                    val code = conn.responseCode
                    if (code in REDIRECT_CODES) {
                        val location = conn.getHeaderField("Location")
                        conn.disconnect()
                        if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                            throw IOException("下载重定向过多")
                        }
                        current = URL(current, location)
                        redirects++
                        continue
                    }
                    if (code !in 200..299) {
                        conn.disconnect()
                        throw IOException("下载失败（HTTP $code）")
                    }
                    connection = conn
                    break
                }
                val active = connection ?: throw IOException("下载连接失败")
                val declared = active.contentLengthLong
                if (declared > maxBytes) throw IOException("文件过大，超过限制")
                active.inputStream.use { input ->
                    FileOutputStream(part).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > maxBytes) throw IOException("文件过大，超过限制")
                            output.write(buffer, 0, read)
                        }
                    }
                }
                active.disconnect()
                connection = null
                if (part.length() <= 0L) throw IOException("下载内容为空")
                if (destination.exists()) destination.delete()
                if (!part.renameTo(destination)) {
                    part.copyTo(destination, overwrite = true)
                    part.delete()
                }
            } catch (error: Throwable) {
                runCatching { connection?.disconnect() }
                runCatching { part.delete() }
                throw if (error is IOException) error else IOException(error.message ?: "下载失败", error)
            }
        }

    private fun fetchPage(link: String): Pair<String, String> {
        var current = URL(link)
        var redirects = 0
        while (true) {
            val conn = openConnection(current, referer = "https://www.douyin.com/")
            conn.setRequestProperty(
                "Accept",
                "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
            )
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6")
            val code = conn.responseCode
            if (code in REDIRECT_CODES) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank() || redirects >= MAX_REDIRECTS) {
                    throw IOException("打开分享链接失败")
                }
                current = URL(current, location)
                redirects++
                continue
            }
            if (code !in 200..299) {
                conn.disconnect()
                throw IOException("打开分享链接失败（HTTP $code）")
            }
            try {
                val encoding = conn.contentEncoding?.lowercase().orEmpty()
                val rawInput = conn.inputStream
                val input = if (encoding.contains("gzip")) GZIPInputStream(rawInput) else rawInput
                val text = input.use { stream ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_PAGE_BYTES) break
                        out.write(buffer, 0, read)
                    }
                    out.toString("UTF-8")
                }
                return current.toString() to text
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openConnection(url: URL, referer: String?): HttpURLConnection {
        val conn = url.openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15_000
        conn.readTimeout = 25_000
        conn.requestMethod = "GET"
        conn.setRequestProperty("User-Agent", MOBILE_UA)
        if (!referer.isNullOrBlank()) conn.setRequestProperty("Referer", referer)
        return conn
    }

    private companion object {
        const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/124.0.0.0 Mobile Safari/537.36"
        const val MAX_REDIRECTS = 6
        const val MAX_PAGE_BYTES = 4 * 1024 * 1024
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
    }
}
