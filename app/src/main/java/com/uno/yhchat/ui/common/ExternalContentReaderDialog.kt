// ============================================================
// Uno — ExternalContentReaderDialog.kt
// 移送自 Mx-Pri 的免登录内容阅读页：展示多平台解析出的正文、
// 作者、时间、地点、互动数据、标签与图片列表。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import coil.compose.AsyncImage
import com.uno.yhchat.data.network.ExternalContentParserRepository
import com.uno.yhchat.data.network.ParsedExternalContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 全屏免登录阅读页：解析失败时仍提供「在浏览器打开」出口。 */
@Composable
fun ExternalContentReaderDialog(
    url: String,
    onDismiss: () -> Unit,
    onImageClick: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val colors = MaterialTheme.colorScheme
    var state by remember(url) { mutableStateOf<ReaderState>(ReaderState.Loading) }

    LaunchedEffect(url) {
        state = ReaderState.Loading
        val parsed = withContext(Dispatchers.IO) {
            ExternalContentParserRepository.parse(url)
                ?: ExternalContentParserRepository.getCached(url)
        }
        state = if (parsed != null) ReaderState.Success(parsed) else ReaderState.Failed
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.surface
    ) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnoBarBackButton(onBack = onDismiss)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when (val s = state) {
                        is ReaderState.Success -> s.content.platformName
                        ReaderState.Loading -> "内容解析中"
                        ReaderState.Failed -> "网页速览"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "浏览器打开",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { runCatching { uriHandler.openUri(url) } }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))

            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "externalReaderState"
            ) { current ->
                when (current) {
                    ReaderState.Loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = colors.primary, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("正在免登录解析内容…", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                    ReaderState.Failed -> Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("暂时无法解析该页面", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(8.dp))
                        Text("可以直接在浏览器中打开原链接查看", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Spacer(Modifier.height(20.dp))
                        Surface(
                            onClick = { runCatching { uriHandler.openUri(url) } },
                            shape = RoundedCornerShape(999.dp),
                            color = colors.primaryContainer
                        ) {
                            Text(
                                "打开原链接",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                    is ReaderState.Success -> ExternalContentBody(
                        content = current.content,
                        context = context,
                        onImageClick = onImageClick
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalContentBody(
    content: ParsedExternalContent,
    context: android.content.Context,
    onImageClick: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val referer = content.imageReferer
    var avatarFailed by remember(content.authorAvatar) { mutableStateOf(false) }
    var coverFailed by remember(content.coverUrl) { mutableStateOf(false) }
    val failedImages = remember { mutableStateMapOf<String, Boolean>() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = content.title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
        }
        if (content.authorName.isNotBlank() || content.publishTime.isNotBlank() || content.locationLabel.isNotBlank()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!content.authorAvatar.isNullOrBlank() && !avatarFailed) {
                        AsyncImage(
                            model = remember(content.authorAvatar, referer) {
                                unoExternalImageRequest(context, content.authorAvatar, referer)
                            },
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            onError = { avatarFailed = true },
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.surfaceContainer)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (content.authorName.isNotBlank()) {
                            Text(
                                text = content.authorName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val meta = listOfNotNull(
                            content.publishTime.takeIf { it.isNotBlank() },
                            content.locationLabel.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(text = meta, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (content.stats.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    content.stats.forEach { (label, value) ->
                        Surface(shape = RoundedCornerShape(999.dp), color = colors.surfaceContainerHigh) {
                            Text(
                                text = "$label $value",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        val cover = content.coverUrl
        if (!cover.isNullOrBlank() && !coverFailed) {
            item {
                AsyncImage(
                    model = remember(cover, referer) {
                        unoExternalImageRequest(context, cover, referer)
                    },
                    contentDescription = content.title,
                    contentScale = ContentScale.Crop,
                    onError = { coverFailed = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainer)
                        .clickable { onImageClick(cover) }
                )
            }
        }
        val bodyText = content.body.trim()
        val repeatsTitle = bodyText == content.title ||
            (content.title.length >= 20 && bodyText.startsWith(content.title.take(20)))
        if (bodyText.isNotBlank() && !repeatsTitle) {
            item {
                Text(
                    text = bodyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    lineHeight = MaterialTheme.typography.bodyMedium.lineHeight
                )
            }
        }
        if (content.tags.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    content.tags.forEach { tag ->
                        Surface(shape = RoundedCornerShape(999.dp), color = colors.primaryContainer.copy(alpha = 0.45f)) {
                            Text(
                                text = "#$tag",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
        val extraImages = content.images.filter { it != cover }
        if (extraImages.isNotEmpty()) {
            item {
                Text(
                    text = "配图",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }
            items(extraImages, key = { it }) { image ->
                if (failedImages[image] == true) return@items
                AsyncImage(
                    model = remember(image, referer) {
                        unoExternalImageRequest(context, image, referer)
                    },
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    onError = { failedImages[image] = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainer)
                        .clickable { onImageClick(image) }
                )
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

private sealed interface ReaderState {
    data object Loading : ReaderState
    data object Failed : ReaderState
    data class Success(val content: ParsedExternalContent) : ReaderState
}
