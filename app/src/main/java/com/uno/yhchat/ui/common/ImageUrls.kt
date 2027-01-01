// ============================================================
// Uno — ImageUrls.kt
// 图片地址归一化的公共逻辑：会话头像、「我的」头像共用。
// ============================================================
package com.uno.yhchat.ui.common

/** 头像图片 CDN（与 QiniuUploader.IMAGE_BASE_URL 一致） */
private const val AVATAR_CDN = "https://chat-img.jwznb.com/"

/**
 * 统一补协议：//xxx 或裸域名 → 完整 http(s) 地址；
 * 服务端若直接下发七牛 key（不含域名），补头像 CDN 域名，避免拼成 https://<key> 而 404。
 */
private fun withScheme(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    return when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
        trimmed.substringBefore('/').contains('.') -> "https://$trimmed"
        else -> "$AVATAR_CDN${trimmed.trimStart('/')}"
    }
}

/**
 * 静态头像地址：补协议 + 拼上 CDN 缩略参数，避免为了几十 dp 的头像下载原图。
 * 用于聊天图片、大图浏览等不需要动画的场景。
 *
 * @param sizePx 期望的缩略图边长（像素），默认 144 足够 72dp @2x
 */
fun avatarImageUrl(raw: String, sizePx: Int = 144): String? {
    val withScheme = withScheme(raw) ?: return null
    return if (withScheme.contains("?")) withScheme
    else "$withScheme?imageView2/2/w/$sizePx/h/$sizePx"
}

/**
 * 动态头像地址：只补协议，不拼 imageView2 缩略参数。
 *
 * 关键：七牛的 imageView2 会把 GIF 压成静态首帧，动态头像就不动了。
 * 这里直接取原始文件（GIF / Animated WebP / 视频），交给 Coil 的
 * ImageDecoderDecoder / GifDecoder / VideoFrameDecoder 去解码播放。
 * Referer 防盗链由全局 ImageLoader 拦截器统一补，不受影响。
 */
fun avatarOriginalUrl(raw: String): String? = withScheme(raw)

/**
 * 视频展示地址：服务端下发的是七牛 key，需拼视频 CDN 域名。
 * 已经是完整 http(s) 地址时原样返回。
 */
fun videoDisplayUrl(raw: String): String {
    val value = raw.trim().ifBlank { return "" }
    return when {
        value.startsWith("http://", true) || value.startsWith("https://", true) -> value
        value.startsWith("//") -> "https:$value"
        else -> "https://chat-video1.jwznb.com/${value.trimStart('/')}"
    }
}

/**
 * 文件展示地址：服务端下发的是七牛 key，需拼文件 CDN 域名。
 * 已经是完整 http(s) 地址时原样返回。
 */
fun fileDisplayUrl(raw: String): String {
    val value = raw.trim().ifBlank { return "" }
    return when {
        value.startsWith("http://", true) || value.startsWith("https://", true) -> value
        value.startsWith("//") -> "https:$value"
        else -> "https://chat-file.jwznb.com/${value.trimStart('/')}"
    }
}
