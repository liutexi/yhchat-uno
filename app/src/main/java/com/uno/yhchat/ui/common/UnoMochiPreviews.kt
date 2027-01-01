package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.PostIdRequest
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.proto.ListMsgBySeqRequest
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import androidx.compose.ui.text.TextStyle

private val PreviewMediaType = "application/x-protobuf".toMediaType()

/**
 * 文章消息长按预览：浮层出现即自动拉取文章全文，复用文章详情页的 Markdown 渲染。
 * 长按失败或文章编号无效时回落为消息自带的标题与摘要，不会白屏。
 */
@Composable
fun ArticlePreviewPlatter(
    postId: Long,
    fallbackTitle: String,
    fallbackContent: String
) {
    val colors = MaterialTheme.colorScheme
    var post by remember(postId) { mutableStateOf<PostItem?>(null) }
    var loading by remember(postId) { mutableStateOf(postId > 0L) }
    var loadError by remember(postId) { mutableStateOf<String?>(null) }

    LaunchedEffect(postId) {
        if (postId <= 0L) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        loadError = null
        fetchArticlePreview(postId)
            .onSuccess { post = it }
            .onFailure { loadError = it.message?.takeIf { it.isNotBlank() } ?: "文章加载失败" }
        loading = false
    }

    val title = post?.title?.takeIf { it.isNotBlank() } ?: fallbackTitle.ifBlank { "文章" }
    val body = post?.content?.takeIf { it.isNotBlank() } ?: fallbackContent
    val author = post?.senderNickname.orEmpty()
    val timeText = post?.createTimeText.orEmpty()

    Column(
        modifier = Modifier
            .widthIn(min = 280.dp, max = 380.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (author.isNotBlank() || timeText.isNotBlank()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = listOf(author, timeText).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            when {
                loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppLoadingIndicator(modifier = Modifier.size(20.dp))
                        Text(
                            text = "正在加载全文…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                body.isBlank() -> {
                    Text(
                        text = "暂无正文内容",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                else -> {
                    SelectionContainer {
                        val bodyStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp)
                        val typography = markdownTypography(
                            h1 = bodyStyle.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                            h2 = bodyStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                            h3 = bodyStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                            h4 = bodyStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                            h5 = bodyStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            h6 = bodyStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            text = bodyStyle,
                            paragraph = bodyStyle,
                            bullet = bodyStyle,
                            ordered = bodyStyle,
                            list = bodyStyle,
                            quote = bodyStyle.copy(fontStyle = FontStyle.Italic),
                            code = bodyStyle.copy(fontFamily = FontFamily.Monospace),
                            inlineCode = bodyStyle.copy(fontFamily = FontFamily.Monospace),
                            table = bodyStyle.copy(fontSize = 12.sp)
                        )
                        val mdColors = markdownColor(
                            text = colors.onSurface,
                            codeBackground = colors.surfaceContainerHigh,
                            inlineCodeBackground = colors.surfaceContainerHigh,
                            dividerColor = colors.outlineVariant
                        )
                        LatexMarkdown(
                            content = body,
                            colors = mdColors,
                            typography = typography,
                            imageTransformer = CoilImageTransformer
                        )
                    }
                }
            }
        }
        if (loadError != null) {
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))
            Text(
                text = "$loadError，点击查看原文",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
        Text(
            text = "点击查看完整文章",
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

/**
 * 会话列表长按预览：浮层出现即拉取该会话最近三条消息，按聊天气泡样式呈现。
 * 点预览直接进入会话。
 */
@Composable
fun ConversationRecentPreviewPlatter(conversation: Conversation) {
    val colors = MaterialTheme.colorScheme
    var messages by remember(conversation.chatId) { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var loading by remember(conversation.chatId) { mutableStateOf(true) }
    var failed by remember(conversation.chatId) { mutableStateOf(false) }

    LaunchedEffect(conversation.chatId, conversation.chatType) {
        loading = true
        failed = false
        runCatching { fetchRecentMessages(conversation.chatId, conversation.chatType) }
            .onSuccess { messages = it }
            .onFailure { failed = true }
        loading = false
    }

    Column(
        modifier = Modifier
            .width(340.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RemoteAvatar(
                url = conversation.avatarUrl,
                size = 36.dp,
                contentDescription = conversation.name.takeIf { it.isNotBlank() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = conversation.name.ifBlank { conversation.chatId },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "最近 3 条消息",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            when {
                loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AppLoadingIndicator(modifier = Modifier.size(20.dp))
                        Text(
                            text = "正在加载消息…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                failed -> {
                    Text(
                        text = "消息暂时无法加载",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                messages.isEmpty() -> {
                    Text(
                        text = "暂无消息",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        messages.forEach { msg ->
                            val mine = msg.isOutgoing
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 264.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (mine) colors.primaryContainer else colors.surfaceContainerHigh)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (conversation.chatType == 2 && !mine && msg.sender.name.isNotBlank()) {
                                        Text(
                                            text = msg.sender.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = previewMessageText(msg),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                        color = if (mine) colors.onPrimaryContainer else colors.onSurface,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val time = formatConversationTime(msg.sendTimestampMs)
                                    if (time.isNotBlank()) {
                                        Text(
                                            text = time,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (mine) {
                                                colors.onPrimaryContainer.copy(alpha = 0.7f)
                                            } else colors.onSurfaceVariant,
                                            modifier = Modifier.align(Alignment.End)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.45f))
        Text(
            text = "点击进入会话",
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        )
    }
}

private suspend fun fetchArticlePreview(postId: Long): Result<PostItem> = runCatching {
    val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
        ?: error("登录已过期")
    val response = ApiClient.apiService.getPostDetail(token, PostIdRequest(id = postId))
    val body = response.body()
    if (!response.isSuccessful || body == null || body.code != 1) {
        error(body?.msg?.takeIf { it.isNotBlank() } ?: "加载文章失败")
    }
    body.data?.post ?: error("文章不存在")
}

private suspend fun fetchRecentMessages(chatId: String, chatType: Int): List<ChatMessage> {
    val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
        ?: error("登录已过期")
    val payload = ListMsgBySeqRequest.newBuilder()
        .setMsgStart(0L)
        .setChatTypeValue(chatType)
        .setChatId(chatId)
        .build()
    val response = ApiClient.apiService.listMessageBySeq(
        token,
        payload.toByteArray().toRequestBody(PreviewMediaType)
    )
    if (!response.isSuccessful) error("HTTP ${response.code()}")
    val bytes = response.body()?.bytes() ?: error("消息响应为空")
    return ProtoDecoder.decodeMessageList(bytes).getOrThrow()
        .sortedBy { it.msgSeq }
        .takeLast(3)
}

private fun previewMessageText(msg: ChatMessage): String {
    if (msg.isRecalled) return "消息已撤回"
    return when (msg.contentType) {
        2 -> "[图片] ${msg.content.text}".trim()
        10 -> "[视频] ${msg.content.text}".trim()
        4 -> "[文件] ${msg.content.fileName.ifBlank { msg.content.text }}".trim()
        7 -> "[表情]"
        6 -> "[文章] ${msg.content.postTitle.ifBlank { msg.content.postId }}"
        5, 14 -> "[互动卡片] ${msg.content.text}".trim()
        else -> msg.content.text.ifBlank { "消息" }
    }
}
