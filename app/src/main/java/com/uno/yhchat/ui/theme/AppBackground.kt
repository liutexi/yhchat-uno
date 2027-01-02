// ============================================================
// Uno — AppBackground.kt
// 聊天背景「应用范围 = 所有页面」时，给各主页面提供统一的半透明底色，
// 让铺在 MainScreen 最底层的背景图能透出来，同时保证文字可读。
// 背景模糊度与通透度共用同一套 CompositionLocal，对齐 Murexide 的实现。
// ============================================================
package com.uno.yhchat.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.uno.yhchat.ui.common.ChatBackgroundBlurTransformation

/** 是否把背景图应用到所有页面（由 MainScreen 根据背景范围 + 背景 URL 提供） */
val LocalAppBackgroundEnabled = compositionLocalOf { false }

/** 当前全局背景地址，供叠加层页面独立铺底 */
val LocalAppBackgroundUrl = compositionLocalOf { "" }

/** 聊天背景通透度：0f 不显示背景，1f 完全清晰；主页面、叠加层与预览共用 */
val LocalChatBackgroundOpacity = compositionLocalOf { DEFAULT_CHAT_BACKGROUND_OPACITY }
const val DEFAULT_CHAT_BACKGROUND_OPACITY = 0.25f

/** 聊天背景模糊半径（dp）：0f 关闭，最大 40f，与 Murexide 一致 */
val LocalChatBackgroundBlur = compositionLocalOf { DEFAULT_CHAT_BACKGROUND_BLUR }
const val DEFAULT_CHAT_BACKGROUND_BLUR = 0f
const val MAX_CHAT_BACKGROUND_BLUR_DP = 40f

/**
 * 背景模糊 Modifier：Android 12+ 用 RenderEffect 实时模糊，
 * Rectangle 边缘处理让画面边缘不产生透明发白，也不放大裁切原图。
 */
@Composable
fun Modifier.chatBackgroundBlur(): Modifier {
    val blurDp = LocalChatBackgroundBlur.current
    return if (blurDp > 0f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        blur(radius = blurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else this
}

/**
 * 背景图加载模型：API < 31 时用 Coil 降采样模糊变换兜底；
 * forceTransformation=true 用于长截图（View 截图不保证 RenderEffect 生效）。
 */
@Composable
fun rememberChatBackgroundModel(
    url: String,
    forceTransformation: Boolean = false
): Any {
    val context = LocalContext.current
    val blurDp = LocalChatBackgroundBlur.current
    val blurPx = with(LocalDensity.current) { blurDp.dp.toPx() }
    val useTransformation = blurPx > 0f &&
        (forceTransformation || Build.VERSION.SDK_INT < Build.VERSION_CODES.S)
    return remember(context, url, blurPx, useTransformation) {
        if (!useTransformation) {
            url
        } else {
            ImageRequest.Builder(context)
                .data(url)
                .transformations(ChatBackgroundBlurTransformation(blurPx))
                .build()
        }
    }
}

/** 页面底色：启用全局背景时按通透度透出底图，否则为纯色 */
@Composable
fun pageBackgroundColor(fallback: Color = MaterialTheme.colorScheme.background): Color =
    if (LocalAppBackgroundEnabled.current) fallback.copy(alpha = 1f - LocalChatBackgroundOpacity.current) else fallback

/**
 * 通用页面根背景：登录 / 注册 / 引导 / 应用锁等不在 MainScreen 叠加层栈里的页面共用。
 * 启用全局背景时铺同一张背景图（单独模糊，不影响页面文字），再叠一层按通透度计算的页面底色；
 * 未启用时退化为主题背景色，和普通页面一致。
 */
@Composable
fun globalPageBackgroundModifier(): Modifier {
    val active = LocalAppBackgroundEnabled.current
    val url = LocalAppBackgroundUrl.current
    val backgroundUrl = resolveBackgroundUrl(url).takeIf { active && it.isNotBlank() } ?: ""
    if (backgroundUrl.isBlank()) {
        return Modifier.fillMaxSize().background(pageBackgroundColor())
    }
    val model = rememberChatBackgroundModel(backgroundUrl, forceTransformation = true)
    val painter = rememberAsyncImagePainter(model = model)
    return Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .paint(painter, contentScale = ContentScale.Crop, alpha = 1f)
        .background(pageBackgroundColor())
}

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
    val backgroundUrl = resolveBackgroundUrl(url).takeIf { active && it.isNotBlank() } ?: ""
    // 只模糊背景图本身（Coil 变换），不能把 Modifier.blur 加在页面根容器上，
    // 否则会让该页面里的文字、卡片等所有内容一起变模糊。
    val model = rememberChatBackgroundModel(backgroundUrl, forceTransformation = true)
    val painter = rememberAsyncImagePainter(model = backgroundUrl.takeIf { it.isNotBlank() }?.let { model })
    return Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .then(
            if (backgroundUrl.isNotBlank()) {
                Modifier.paint(
                    painter,
                    contentScale = ContentScale.Crop,
                    alpha = 1f
                )
            } else Modifier
        )
}
