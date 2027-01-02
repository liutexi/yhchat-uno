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
}
