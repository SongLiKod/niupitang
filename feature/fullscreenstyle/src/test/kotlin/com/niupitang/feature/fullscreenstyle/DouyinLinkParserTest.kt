package com.niupitang.feature.fullscreenstyle

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DouyinLinkParserTest {

    @Test
    fun `extracts link from copied share text and trims trailing punctuation`() {
        val share = "2.02 复制打开抖音，看看【测试作品】 https://v.douyin.com/abc123/ ，发布在抖音！"
        assertEquals("https://v.douyin.com/abc123/", DouyinLinkParser.extractLink(share))
    }

    @Test
    fun `handles share text without whitespace between punctuation`() {
        val link = DouyinLinkParser.extractLink("长按复制此条消息，打开抖音搜索，查看TA的更多作品。https://www.douyin.com/note/123。")
        assertEquals("https://www.douyin.com/note/123", link)
    }

    @Test
    fun `rejects non douyin hosts`() {
        assertTrue(DouyinLinkParser.isDouyinUrl("https://v.douyin.com/abc/"))
        assertTrue(DouyinLinkParser.isDouyinUrl("https://www.iesdouyin.com/share/note/1/"))
        assertFalse(DouyinLinkParser.isDouyinUrl("https://example.com/douyin"))
        assertNull(DouyinLinkParser.extractLink("没有链接的文本"))
    }
}

class DouyinLinkParserHtmlTest {

    @Test
    fun `parses router data image note into slideshow with title`() {
        val html = """
            <html><script>
            window._ROUTER_DATA = {"loaderData":{"note_(id)/page":{"videoInfoRes":{"item_list":[{
              "desc":"养生时钟壁纸 #壁纸",
              "images":[
                {"url_list":["https://p1.example/a.webp","https://p2.example/a.webp"]},
                {"url_list":["https://p1.example/b.webp"]}
              ],
              "video":{"play_addr":{"url_list":["https://v.example/should-not-use.mp4"]}}
            }]}}}};
            </script></html>
        """.trimIndent()
        val parsed = DouyinLinkParser.parseHtml(html, "https://v.douyin.com/demo/")
        org.junit.Assert.assertNotNull(parsed)
        parsed!!
        org.junit.Assert.assertEquals("养生时钟壁纸", parsed.title)
        org.junit.Assert.assertNull(parsed.videoUrl)
        org.junit.Assert.assertEquals(listOf("https://p1.example/a.webp", "https://p1.example/b.webp"), parsed.imageUrls)
    }

    @Test
    fun `parses router data video note`() {
        val html = """
            <html><script>
            window._ROUTER_DATA = {"loaderData":{"video_(id)/page":{"videoInfoRes":{"item_list":[{
              "desc":"今天的提醒视频",
              "video":{"play_addr":{"url_list":["https://v.example/play.mp4"]},"cover":{"url_list":["https://p.example/cover.jpg"]}}
            }]}}}};
            </script></html>
        """.trimIndent()
        val parsed = DouyinLinkParser.parseHtml(html, "https://v.douyin.com/demo/")
        org.junit.Assert.assertNotNull(parsed)
        parsed!!
        org.junit.Assert.assertEquals("今天的提醒视频", parsed.title)
        org.junit.Assert.assertEquals("https://v.example/play.mp4", parsed.videoUrl)
        org.junit.Assert.assertTrue(parsed.imageUrls.isEmpty())
    }

    @Test
    fun `returns null for unrelated page`() {
        org.junit.Assert.assertNull(DouyinLinkParser.parseHtml("<html>hello</html>", "https://v.douyin.com/x/"))
    }
}
