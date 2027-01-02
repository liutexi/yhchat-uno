package com.uno.yhchat.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LinkPreviewParserTest {

    @Test
    fun detectAllSupportedPlatforms() {
        val cases = mapOf(
            "https://www.bilibili.com/video/BV1xx411c7mD" to ExternalContentParserRepository.Platform.BILIBILI,
            "https://b23.tv/abc123" to ExternalContentParserRepository.Platform.BILIBILI,
            "https://www.coolapk.com/feed/123456" to ExternalContentParserRepository.Platform.COOLAPK,
            "https://v.douyin.com/abcdef/" to ExternalContentParserRepository.Platform.DOUYIN,
            "https://www.kuaishou.com/short-video/abc" to ExternalContentParserRepository.Platform.KUAISHOU,
            "https://www.xiaohongshu.com/explore/123456" to ExternalContentParserRepository.Platform.XIAOHONGSHU,
            "https://xhslink.com/a/abc" to ExternalContentParserRepository.Platform.XIAOHONGSHU,
            "https://zhuanlan.zhihu.com/p/123456" to ExternalContentParserRepository.Platform.ZHIHU,
            "https://www.zhihu.com/question/123/answer/456" to ExternalContentParserRepository.Platform.ZHIHU,
            "https://m.weibo.cn/detail/123456" to ExternalContentParserRepository.Platform.WEIBO,
            "https://www.toutiao.com/article/123456/" to ExternalContentParserRepository.Platform.TOUTIAO,
            "https://github.com/liutexi/yhchat-uno" to ExternalContentParserRepository.Platform.GITHUB
        )
        cases.forEach { (url, expected) ->
            assertEquals(url, expected, ExternalContentParserRepository.detectPlatform(url))
        }
        assertNull(ExternalContentParserRepository.detectPlatform("https://example.com/article"))
    }

    @Test
    fun supportedShareUrlExcludesPlatformHomepages() {
        assertTrue(ExternalContentParserRepository.isSupportedShareUrl("https://www.bilibili.com/video/BV1xx411c7mD"))
        assertTrue(ExternalContentParserRepository.isSupportedShareUrl("https://github.com/liutexi/yhchat-uno"))
        assertTrue(ExternalContentParserRepository.isSupportedShareUrl("https://b23.tv/abc"))
        assertFalse(ExternalContentParserRepository.isSupportedShareUrl("https://github.com/"))
        assertFalse(ExternalContentParserRepository.isSupportedShareUrl("https://www.bilibili.com/"))
        assertFalse(ExternalContentParserRepository.isSupportedShareUrl("https://example.com/a"))
    }

    @Test
    fun extractPreviewableLinksSkipsCodeAndImagesAndDedups() {
        val text = """
            看这个 https://www.bilibili.com/video/BV1xx411c7mD 和 https://zhuanlan.zhihu.com/p/123456
            还有重复 https://www.bilibili.com/video/BV1xx411c7mD
            `https://ignored.example.com/inline`
            ![img](https://ignored.example.com/pic.png)
            ```kotlin
            https://ignored.example.com/in/code
            ```
        """.trimIndent()
        val links = LinkPreviewRepository.extractPreviewableLinks(text, isMarkdown = true, maxLinks = 2)
        assertEquals(2, links.size)
        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD", links[0])
        assertEquals("https://zhuanlan.zhihu.com/p/123456", links[1])
    }

    @Test
    fun extractLinksTrimsTrailingChinesePunctuation() {
        val links = LinkPreviewRepository.extractPreviewableLinks(
            text = "推荐 https://github.com/liutexi/yhchat-uno，真的不错！",
            isMarkdown = false
        )
        assertEquals(listOf("https://github.com/liutexi/yhchat-uno"), links)
    }

    @Test
    fun markdownLinkSyntaxAndNonHtmlExtensions() {
        val links = LinkPreviewRepository.extractPreviewableLinks(
            text = "[文章](https://www.coolapk.com/feed/999) 与 [图片](https://cdn.example.com/a.png)",
            isMarkdown = true
        )
        assertEquals(listOf("https://www.coolapk.com/feed/999"), links)
    }

    @Test
    fun cleanBilibiliTitleSuffixAndExtractInitialState() {
        assertEquals(
            "澎湃4在垃圾note18pro上的表现如何？屎上雕花还是力挽狂澜？",
            ExternalContentParserRepository.cleanPageTitle(
                "澎湃4在垃圾note18pro上的表现如何？屎上雕花还是力挽狂澜？_哔哩哔哩_bilibili"
            )
        )
        val html = """
            <html><head><title>测试_哔哩哔哩_bilibili</title></head>
            <body><script>window.__INITIAL_STATE__={"videoData":{"title":"干净标题","desc":"视频简介","owner":{"name":"Hurlone"}}};</script>
            <p>下载 App</p><p>在App内观看完整视频 立即打开</p><p>wplayer embedded player</p>
            <p>相关推荐</p><p>查看更多</p><p>12.1万 46</p></body></html>
        """.trimIndent()
        val state = ExternalContentParserRepository.extractJsonObjectAfter(html, "window.__INITIAL_STATE__")
        assertEquals("干净标题", state?.optJSONObject("videoData")?.optString("title"))
        assertEquals("", ExternalContentParserRepository.extractArticleSectionText(html))
    }

    @Test
    fun noiseLinesAreFilteredFromArticleBody() {
        val html = """
            <article><p>下载 App</p><p>打开App，流畅又高清</p><p>这篇文章讲的是液态玻璃与融球动效的实现细节，正文内容完整可读。</p></article>
        """.trimIndent()
        val body = ExternalContentParserRepository.extractArticleSectionText(html)
        assertTrue(body.contains("液态玻璃与融球动效"))
        assertFalse(body.contains("下载 App"))
        assertFalse(body.contains("打开App"))
    }
}
