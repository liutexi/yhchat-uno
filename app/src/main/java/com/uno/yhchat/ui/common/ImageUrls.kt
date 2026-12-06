// ============================================================
// Uno — ImageUrls.kt
// 图片地址归一化的公共逻辑：会话头像、「我的」头像共用。
// ============================================================
package com.uno.yhchat.ui.common

/**
 * 头像地址归一化：
 * 1. 补协议（部分接口返回 //xxx 或裸域名）；
 * 2. 保留原始 http/https（图片域名已在 network_security_config 白名单）；
 * 3. 拼上 CDN 缩略参数，避免为了几十 dp 的头像下载原图。
 *
 * @param sizePx 期望的缩略图边长（像素），默认 144 足够 72dp @2x
 */
fun avatarImageUrl(raw: String, sizePx: Int = 144): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    val withScheme = when {
        trimmed.startsWith("//") -> "https:$trimmed"
        trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
        else -> "https://$trimmed"
    }

    return if (withScheme.contains("?")) withScheme
    else "$withScheme?imageView2/2/w/$sizePx/h/$sizePx"
}
