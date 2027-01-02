// ============================================================
// Uno — LinkPreviewCard.kt
// 移送自 Mx-Pri 的多平台外链卡片解析与展示：
// B站 / 酷安 / 抖音 / 快手 / 小红书 / 知乎 / 微博 / 今日头条 / GitHub
// 以及通用网页 OG / JSON-LD 元数据。解析结果由 LinkPreviewRepository 提供，
// 卡片外观与动效对齐 Uno 主题与 Motion 设置。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.uno.yhchat.data.network.ExternalContentParserRepository
import com.uno.yhchat.data.network.LinkPreviewData
import com.uno.yhchat.data.network.LinkPreviewRepository

/** 消息正文里出现的链接预览卡片区域（最多 2 张，跳过代码块与图片链接）。 */
@Composable
fun MessageLinkPreviewSection(
    content: String,
    isMarkdown: Boolean,
    isMine: Boolean,
    hideImages: Boolean = false,
    isSelectionMode: Boolean = false,
    onSelectionClick: () -> Unit = {},
    onOpenUrl: ((String) -> Unit)? = null,
    bottomClearance: Dp = 6.dp,
    contentColor: Color? = null,
    accentColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val motion = LocalMotionConfig.current
    val urls = remember(content, isMarkdown) {
        LinkPreviewRepository.extractPreviewableLinks(
            text = content,
            isMarkdown = isMarkdown,
            maxLinks = 2
        )
    }
    if (urls.isEmpty()) return

    val context = LocalContext.current
    val resolvedPreviews = remember(urls) {
        mutableStateMapOf<String, LinkPreviewData?>().apply {
            urls.forEach { url ->
                if (LinkPreviewRepository.isCached(url)) {
                    put(url, LinkPreviewRepository.getCached(url))
                }
            }
        }
    }

    urls.forEach { url ->
        LaunchedEffect(url) {
            if (!resolvedPreviews.containsKey(url)) {
                resolvedPreviews[url] = LinkPreviewRepository.resolvePreview(context, url)
            }
        }
    }

    val visiblePreviews = urls.mapNotNull { resolvedPreviews[it] }
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    val cardContentColor = contentColor ?: colors.onSurface
    val cardAccentColor = accentColor ?: colors.primary

    AnimatedVisibility(
        visible = visiblePreviews.isNotEmpty(),
        enter = fadeIn(Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate)) +
            expandVertically(Motion.tweenSpec(200, motion, Motion.EmphasizedDecelerate)),
        exit = fadeOut(Motion.tweenSpec(120, motion, Motion.EmphasizedAccelerate)) +
            shrinkVertically(Motion.tweenSpec(150, motion, Motion.EmphasizedAccelerate))
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            visiblePreviews.forEach { data ->
                LinkPreviewCard(
                    data = data,
                    isMine = isMine,
                    hideImages = hideImages,
                    contentColor = cardContentColor,
                    accentColor = cardAccentColor,
                    onClick = {
                        if (isSelectionMode) {
                            onSelectionClick()
                        } else if (onOpenUrl != null) {
                            // 传原始链接以命中解析缓存，避免点击时重复请求短链
                            onOpenUrl(data.originalUrl)
                        } else {
                            runCatching { uriHandler.openUri(data.resolvedUrl) }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun LinkPreviewCard(
    data: LinkPreviewData,
    isMine: Boolean,
    hideImages: Boolean,
    contentColor: Color,
    accentColor: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    // 与 QuoteCard / PostBubble 一致：内嵌卡片完全由气泡正文色派生，跟随深浅色与头像主题
    val containerColor = contentColor.copy(alpha = 0.15f)
    val borderColor = contentColor.copy(alpha = 0.10f)
    val mutedColor = contentColor.copy(alpha = 0.72f)
    val referer = remember(data.resolvedUrl, data.originalUrl) {
        (ExternalContentParserRepository.detectPlatform(data.resolvedUrl)
            ?: ExternalContentParserRepository.detectPlatform(data.originalUrl))
            ?.referer?.takeIf { it.isNotBlank() }
    }
    var faviconFailed by remember(data.faviconUrl) { mutableStateOf(false) }
    var coverFailed by remember(data.imageUrl) { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .padding(vertical = 7.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (!hideImages && !data.faviconUrl.isNullOrBlank() && !data.isYunhuNative && !faviconFailed) {
                            AsyncImage(
                                model = remember(data.faviconUrl, referer) {
                                    unoExternalImageRequest(context, data.faviconUrl, referer)
                                },
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                onError = { faviconFailed = true },
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(3.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Explore,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = data.siteName.ifBlank { "外部链接" },
                            style = MaterialTheme.typography.labelSmall,
                            color = mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!data.badgeLabel.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = data.badgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = data.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (data.description.isNotBlank()) {
                        Text(
                            text = data.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = mutedColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!hideImages && !data.imageUrl.isNullOrBlank() && !coverFailed) {
                    AsyncImage(
                        model = remember(data.imageUrl, referer) {
                            unoExternalImageRequest(context, data.imageUrl, referer)
                        },
                        contentDescription = data.title,
                        contentScale = ContentScale.Crop,
                        onError = { coverFailed = true },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(containerColor)
                    )
                }
            }
        }
    }
}
