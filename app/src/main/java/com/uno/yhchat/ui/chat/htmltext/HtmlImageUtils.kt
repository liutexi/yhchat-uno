package com.uno.yhchat.ui.chat.htmltext

import android.content.Context
import coil.request.ImageRequest

/**
 * HTML 消息里的图片请求：云湖 CDN（chat-img.jwznb.com 等）带防盗链，
 * 必须补 Referer / UA 才能加载，否则 403 显示不出来。
 * 从 canary 的 ImageUtils.createImageRequest 精简而来，只保留 Uno 需要的部分。
 */
internal object HtmlImageUtils {
    private fun needsReferer(url: String): Boolean {
        if (url.isBlank()) return false
        val host = runCatching { java.net.URI(url).host }.getOrNull() ?: return false
        return host.endsWith("jwznb.com")
    }

    fun createImageRequest(context: Context, url: String): ImageRequest {
        val builder = ImageRequest.Builder(context).data(url).crossfade(true)
        if (needsReferer(url)) {
            builder.setHeader("Referer", "https://myapp.jwznb.com")
            builder.setHeader(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
            )
        }
        return builder.build()
    }
}
