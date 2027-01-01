// ============================================================
// Uno — AppBackground.kt
// 聊天背景「应用范围 = 所有页面」时，给各主页面提供统一的半透明底色，
// 让铺在 MainScreen 最底层的背景图能透出来，同时保证文字可读。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.rememberAsyncImagePainter

/** 是否把背景图应用到所有页面（由 MainScreen 根据背景范围 + 背景 URL 提供） */
val LocalAppBackgroundEnabled = compositionLocalOf { false }

/** 当前全局背景地址，供叠加层页面独立铺底 */
val LocalAppBackgroundUrl = compositionLocalOf { "" }

/** 聊天背景通透度：0f 不显示背景，1f 完全清晰；主页面、叠加层与预览共用 */
val LocalChatBackgroundOpacity = compositionLocalOf { DEFAULT_CHAT_BACKGROUND_OPACITY }
const val DEFAULT_CHAT_BACKGROUND_OPACITY = 0.25f

/** 页面底色：启用全局背景时按通透度透出底图，否则为纯色 */
@Composable
fun pageBackgroundColor(fallback: Color = MaterialTheme.colorScheme.background): Color =
    if (LocalAppBackgroundEnabled.current) fallback.copy(alpha = 1f - LocalChatBackgroundOpacity.current) else fallback

/** 云端背景 imgUrl 可能是七牛文件 key，统一补全为可加载的完整地址 */
fun resolveBackgroundUrl(url: String?): String {
    val raw = url?.trim().orEmpty()
    return when {
        raw.isEmpty() -> ""
        raw.startsWith("http://", true) || raw.startsWith("https://", true) -> raw
        else -> "https://chat-img.jwznb.com/${raw.trimStart('/')}"
    }
}

/**
 * 叠加层页面（资料页、添加会话、背景设置、设置页等）的根 Modifier：
 * 先铺不透明底色切断下层页面内容，再铺同一张全局背景图，避免透底串页。
 * 背景图按全强度铺底，页面自身的半透明底色（pageBackgroundColor）会按通透度统一压暗，
 * 这样各页面与聊天页的背景强度保持一致，也不会因多层底色叠加而越来越淡。
 */
@Composable
fun overlayPageModifier(): Modifier {
    val active = LocalAppBackgroundEnabled.current
    val url = LocalAppBackgroundUrl.current
    val painter = rememberAsyncImagePainter(
        model = resolveBackgroundUrl(url).takeIf { active && it.isNotBlank() }
    )
    return Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .then(
            if (active && url.isNotBlank()) {
                Modifier.paint(
                    painter,
                    contentScale = ContentScale.Crop,
                    alpha = 1f
                )
            } else Modifier
        )
}
