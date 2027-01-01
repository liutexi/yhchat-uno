// ============================================================
// Uno — LakesideArtwork.kt
// 湖畔卡片视觉：封面 / 图标提取、封面取色渐变、入场动画与文案解析。
// 参照 Canary（Kauid323/Yhchat_MD3）的 LakesideAppearance / LakesideFeedCard。
// ============================================================
package com.uno.yhchat.ui.discover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.executeBlocking
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.uno.yhchat.data.model.LakesideCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private val MARKDOWN_IMAGE = Regex("""!\[[^]]*]\((https?://[^)\s]+)""")
private val HTML_IMAGE = Regex("""<img\b[^>]*?src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
private val WHITESPACE = Regex("\\s+")

internal data class LakesideArtwork(val cover: String?, val icon: String?, val paletteUrl: String?)

@Composable
internal fun rememberLakesideArtwork(card: LakesideCard): LakesideArtwork = remember(card) {
    val source = card.source
    val content = card.content
    val cover = content?.banner?.takeIf(String::isNotBlank)
        ?: source?.content?.let { MARKDOWN_IMAGE.find(it)?.groupValues?.get(1) }
        ?: source?.content?.let { HTML_IMAGE.find(it)?.groupValues?.get(1) }
    val icon = content?.icon?.takeIf(String::isNotBlank)
        ?: card.group?.avatarUrl?.takeIf(String::isNotBlank)
        ?: source?.avatarText?.takeIf(String::isNotBlank)
        ?: source?.senderAvatar?.takeIf(String::isNotBlank)
        ?: card.board?.avatar?.takeIf(String::isNotBlank)
        ?: card.publisher?.avatarUrl?.takeIf(String::isNotBlank)
    val paletteUrl = cover ?: icon ?: content?.screenshots?.firstOrNull(String::isNotBlank)
        ?: card.publisher?.avatarUrl?.takeIf(String::isNotBlank)
    LakesideArtwork(cover, icon, paletteUrl)
}

private val tintCache = ConcurrentHashMap<String, Pair<Color, Color>>()

@Composable
internal fun Modifier.lakesideGradient(imageUrl: String?): Modifier {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val fallback = lerp(colors.surfaceContainerLow, colors.primary, 0.18f) to colors.surfaceContainerLow
    val context = LocalContext.current.applicationContext
    var seed by remember(imageUrl, dark) { mutableStateOf(imageUrl?.let { tintCache[it] }) }
    LaunchedEffect(imageUrl, dark) {
        if (imageUrl.isNullOrBlank()) return@LaunchedEffect
        tintCache[imageUrl]?.let { seed = it; return@LaunchedEffect }
        val color = withContext(Dispatchers.IO) { dominantColor(context, imageUrl) }
        if (color != null) {
            val pair = gradientFromSeed(color, dark)
            tintCache[imageUrl] = pair
            seed = pair
        }
    }
    val targets = seed ?: fallback
    val start by animateColorAsState(targets.first, tween(400), label = "lakeside-tint-start")
    val end by animateColorAsState(targets.second, tween(400), label = "lakeside-tint-end")
    return drawWithCache {
        val brush = Brush.linearGradient(listOf(start, end))
        onDrawBehind { drawRect(brush) }
    }
}

private fun dominantColor(context: Context, url: String): Color? = runCatching {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(96, 96)
        .allowHardware(false)
        .build()
    val result = context.imageLoader.executeBlocking(request) as? SuccessResult ?: return null
    val bitmap = when (val drawable = result.drawable) {
        is BitmapDrawable -> drawable.bitmap
        else -> {
            val target = Bitmap.createBitmap(
                drawable.intrinsicWidth.coerceAtLeast(1),
                drawable.intrinsicHeight.coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            drawable.setBounds(0, 0, target.width, target.height)
            drawable.draw(Canvas(target))
            target
        }
    }
    val small = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
    var r = 0L
    var g = 0L
    var b = 0L
    var count = 0
    for (x in 0 until 16) {
        for (y in 0 until 16) {
            val pixel = small.getPixel(x, y)
            if ((pixel ushr 24) < 128) continue
            r += (pixel shr 16) and 0xFF
            g += (pixel shr 8) and 0xFF
            b += pixel and 0xFF
            count++
        }
    }
    if (count == 0) null else Color(r / count / 255f, g / count / 255f, b / count / 255f)
}.getOrNull()

private fun gradientFromSeed(seed: Color, dark: Boolean): Pair<Color, Color> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.argb(
            (seed.alpha * 255).toInt(),
            (seed.red * 255).toInt(),
            (seed.green * 255).toInt(),
            (seed.blue * 255).toInt()
        ),
        hsv
    )
    val hue = hsv[0]
    val sat = hsv[1].coerceAtMost(0.55f)
    return if (dark) {
        Color.hsv(hue, sat.coerceAtMost(0.45f), 0.30f) to
            Color.hsv(hue, sat.coerceAtMost(0.12f), 0.13f)
    } else {
        Color.hsv(hue, sat.coerceAtMost(0.28f), 0.90f) to
            Color.hsv(hue, sat.coerceAtMost(0.08f), 0.98f)
    }
}

// 首屏共用一次入场进度，切回缓存标签或滚动时不重播。
@Composable
internal fun rememberLakesideEntrance(): State<Float> {
    var entered by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    return animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(360, easing = LinearEasing),
        label = "lakesideEntrance"
    )
}

internal fun Modifier.lakesideEntrance(progress: State<Float>, index: Int): Modifier = graphicsLayer {
    val delay = index.coerceAtMost(6) * 0.05f
    val fraction = LinearOutSlowInEasing.transform(((progress.value - delay) / 0.7f).coerceIn(0f, 1f))
    alpha = fraction
    translationY = 16.dp.toPx() * (1f - fraction)
}

internal fun cardTitle(card: LakesideCard): String = when (card.type) {
    1 -> card.group?.nickname ?: card.source?.nickname ?: card.content?.name
    2 -> card.board?.name ?: card.source?.name ?: card.content?.name
    3 -> card.source?.title ?: card.content?.caption ?: card.content?.name
    4 -> card.content?.name
    else -> card.content?.name ?: card.content?.caption ?: card.source?.title
}?.takeIf(String::isNotBlank) ?: "湖畔分享"

internal fun lakesideTypeLabel(type: Int): String = when (type) {
    1 -> "群聊"
    2 -> "社区"
    3 -> "帖子"
    4 -> "产品"
    else -> "湖畔分享"
}

internal fun lakesideCountLabel(card: LakesideCard): String? = when (card.type) {
    1 -> (card.group?.headcountValue ?: card.source?.headcountValue)
        ?.takeIf { it > 0 }?.let { "$it 人" }
    2 -> (card.board?.memberCount ?: card.source?.memberCount)
        ?.takeIf { it > 0 }?.let { "$it 人" }
    3 -> card.source?.likeCount?.takeIf { it > 0 }?.let { "$it 赞" }
    else -> null
}

internal fun lakesideSummary(card: LakesideCard): String? {
    val content = card.content
    val source = card.source
    return content?.introduction?.takeIf(String::isNotBlank)
        ?: content?.description?.takeIf(String::isNotBlank)
        ?: content?.caption?.takeIf(String::isNotBlank)
        ?: card.group?.introduction?.takeIf(String::isNotBlank)
        ?: source?.introduction?.takeIf(String::isNotBlank)
        ?: source?.content?.takeIf(String::isNotBlank)?.let { WHITESPACE.replace(it, " ").take(180) }
}

@Composable
internal fun LakesideTypeAndCount(
    type: Int,
    countLabel: String?,
    foreground: Color,
    mutedForeground: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = lakesideTypeLabel(type),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (countLabel != null) {
            Text(
                text = countLabel,
                style = MaterialTheme.typography.labelMedium,
                color = mutedForeground,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun LakesideIconAndTitle(
    icon: String?,
    title: String,
    foreground: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            AsyncImage(
                model = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = foreground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
