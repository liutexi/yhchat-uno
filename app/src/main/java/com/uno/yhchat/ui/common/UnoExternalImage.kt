package com.uno.yhchat.ui.common

import android.content.Context
import coil.request.ImageRequest

private const val EXTERNAL_IMAGE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

/** 站外图片统一带浏览器 UA 与平台 Referer，避免 B 站/知乎等 CDN 防盗链返回黑块。 */
fun unoExternalImageRequest(
    context: Context,
    url: String,
    referer: String? = null
): ImageRequest = ImageRequest.Builder(context)
    .data(url)
    .crossfade(true)
    .addHeader("User-Agent", EXTERNAL_IMAGE_UA)
    .apply { if (!referer.isNullOrBlank()) addHeader("Referer", referer) }
    .build()
