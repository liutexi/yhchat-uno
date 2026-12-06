// ============================================================
// Uno — ChatScreen.kt
// 单会话聊天页：紧凑顶栏、合并连续消息的气泡列表、低调输入栏。
// 版式取向：小圆角、少分割线、少彩色块，尽量贴近真实 IM 而不是演示样例。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.MESSAGE_TIME_GAP_MS
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.SkeletonBar
import com.uno.yhchat.ui.common.SkeletonCircle
import com.uno.yhchat.ui.common.avatarImageUrl
import com.uno.yhchat.ui.common.formatMessageTime

/** 同一人连续发言合并的窗口：窗口内不再重复头像与昵称 */
private const val MERGE_WINDOW_MS = 3 * 60 * 1000L

/** 气泡圆角：跟全局 4dp 取同一档，稍微放宽一点以容纳多行文本 */
private val BubbleShape = RoundedCornerShape(6.dp)

/** 气泡最大宽度，长消息在这个宽度内换行 */
private val BubbleMaxWidth = 268.dp

private val AvatarSize = 32.dp

@Composable
fun ChatScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember(conversation.chatId) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatViewModel(
                    tokenDataStore = UnoApplication.instance.tokenDataStore,
                    chatId = conversation.chatId,
                    chatType = conversation.chatType
                ) as T
            }
        }
    }
    val viewModel: ChatViewModel = viewModel(
        key = "chat-${conversation.chatId}",
        factory = factory
    )
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val isGroup = conversation.chatType == 2

    var input by rememberSaveable { mutableStateOf("") }

    // 每次进入会话都刷新一次（ViewModel 会随 Activity 缓存复用）
    LaunchedEffect(Unit) {
        viewModel.loadMessages()
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            // 顶部避让状态栏/挖孔，底部同时避让导航栏与键盘（取两者最大值，不叠加）
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                )
            )
    ) {
        ChatTopBar(
            name = conversation.name,
            avatarUrl = conversation.avatarUrl,
            onBack = onBack
        )

        Box(modifier = Modifier.weight(1f)) {
            when {
                state.isLoading && state.messages.isEmpty() -> ChatSkeleton()

                state.error != null && state.messages.isEmpty() -> ChatHint(
                    text = state.error.orEmpty(),
                    action = "重试",
                    onAction = viewModel::loadMessages
                )

                state.messages.isEmpty() -> ChatHint(
                    text = "这里还没有消息",
                    action = null,
                    onAction = null
                )

                else -> MessageList(
                    messages = state.messages,
                    isGroup = isGroup,
                    onResend = viewModel::resend
                )
            }
        }

        ChatInputBar(
            value = input,
            onValueChange = { input = it },
            onSend = {
                val text = input
                input = ""
                viewModel.sendText(text)
            }
        )
    }
}

// ------------------------------------------------------------
// 顶栏：52dp，只有返回、头像、名称，不堆功能按钮
// ------------------------------------------------------------

@Composable
private fun ChatTopBar(
    name: String,
    avatarUrl: String,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(start = 2.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(Modifier.width(4.dp))

            RemoteAvatar(
                url = avatarUrl,
                size = 26.dp,
                contentDescription = name.takeIf { it.isNotBlank() }
            )

            Spacer(Modifier.width(9.dp))

            Text(
                text = name.ifBlank { "会话" },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // TODO: 会话设置（免打扰 / 成员），先占位
            IconButton(
                onClick = { /* 会话设置 */ },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = colors.onSurfaceVariant.copy(alpha = 0.9f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 极细的一条，只在滚动内容贴上来时形成边界感
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.28f),
            thickness = 0.5.dp
        )
    }
}

// ------------------------------------------------------------
// 消息列表
// ------------------------------------------------------------

@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    isGroup: Boolean,
    onResend: (ChatMessage) -> Unit
) {
    // reverseLayout：index 0 是最新消息，贴在底部
    val ordered = messages.asReversed()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        itemsIndexed(
            items = ordered,
            key = { _, message -> message.msgId }
        ) { index, message ->
            // 视觉上方的那条（更早的）消息
            val older = ordered.getOrNull(index + 1)
            val olderGap = if (older == null) Long.MAX_VALUE
            else message.sendTimestampMs - older.sendTimestampMs

            val showTime = older == null || olderGap > MESSAGE_TIME_GAP_MS

            // 同一个人、三分钟内、中间没隔时间：算同一条「消息组」
            val merged = !showTime &&
                    older != null &&
                    older.isOutgoing == message.isOutgoing &&
                    older.sender.id == message.sender.id &&
                    older.sender.name == message.sender.name &&
                    olderGap >= 0 &&
                    olderGap <= MERGE_WINDOW_MS

            Column(modifier = Modifier.fillMaxWidth()) {
                if (showTime) {
                    Text(
                        text = formatMessageTime(message.sendTimestampMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 7.dp)
                    )
                }

                MessageRow(
                    message = message,
                    showAvatar = !merged,
                    showSenderName = isGroup && !message.isOutgoing && !merged,
                    onResend = { onResend(message) }
                )
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    showAvatar: Boolean,
    showSenderName: Boolean,
    onResend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (showAvatar) 6.dp else 2.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!outgoing) {
            if (showAvatar) {
                RemoteAvatar(url = message.sender.avatarUrl, size = AvatarSize)
            } else {
                // 同组消息留出等宽空白，保证文字左边界对齐
                Spacer(Modifier.width(AvatarSize))
            }
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start
        ) {
            if (showSenderName) {
                Text(
                    text = message.sender.name,
                    fontSize = 11.sp,
                    color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // 自己消息的发送状态：细环 / 失败可点重发
                if (outgoing) {
                    when {
                        message.isSending -> CircularProgressIndicator(
                            color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                            strokeWidth = 1.2.dp,
                            modifier = Modifier.size(11.dp)
                        )

                        message.isFailed -> Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "重发",
                            tint = colors.error,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable(onClick = onResend)
                        )
                    }
                    if (message.isSending || message.isFailed) Spacer(Modifier.width(6.dp))
                }

                MessageBubble(message = message)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing

    // 自己的消息用深紫容器而不是高亮紫，整屏只有少量强色块
    val bubbleColor = if (outgoing) colors.primaryContainer else colors.surfaceContainerHigh
    val textColor = if (outgoing) colors.onPrimaryContainer else colors.onSurface
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp,
        lineHeight = 21.sp
    )

    Surface(
        color = bubbleColor,
        shape = BubbleShape,
        modifier = Modifier.widthIn(max = BubbleMaxWidth)
    ) {
        when (message.contentType) {
            // 文本 / Markdown / HTML：都按纯文本渲染，可长按选中复制
            ChatViewModel.CONTENT_TYPE_TEXT, 3, 8 -> SelectionContainer {
                Text(
                    text = message.content.text,
                    style = bodyStyle,
                    color = textColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // 图片
            2 -> {
                val url = remember(message.content.imageUrl) {
                    avatarImageUrl(message.content.imageUrl, sizePx = 480)
                }
                if (url != null) {
                    AsyncImage(
                        model = url,
                        contentDescription = "图片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .widthIn(max = 200.dp)
                            .clip(BubbleShape)
                    )
                } else {
                    BubbleText("[图片]", bodyStyle, textColor)
                }
            }

            // 提示类（入群、撤回等）
            9 -> BubbleText(
                text = message.content.text,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = colors.onSurfaceVariant
            )

            else -> BubbleText("[暂不支持的消息]", bodyStyle, textColor)
        }
    }
}

@Composable
private fun BubbleText(text: String, style: TextStyle, color: Color) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

// ------------------------------------------------------------
// 输入栏：一条 6dp 圆角的输入框 + 一个纯图标发送键
// ------------------------------------------------------------

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val canSend = value.isNotBlank()

    Column(modifier = Modifier.background(colors.background)) {
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.28f),
            thickness = 0.5.dp
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Surface(
                color = colors.surfaceContainerHigh,
                shape = BubbleShape,
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        color = colors.onSurface
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty()) {
                                Text(
                                    text = "发消息",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = colors.onSurfaceVariant.copy(alpha = 0.55f)
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }

            Spacer(Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(BubbleShape)
                    .clickable(enabled = canSend, onClick = onSend),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "发送",
                    tint = if (canSend) colors.primary
                    else colors.onSurfaceVariant.copy(alpha = 0.28f),
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------
// 加载 / 空态
// ------------------------------------------------------------

/** 消息加载骨架：与真实消息同样的小圆角与间距 */
@Composable
private fun ChatSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        repeat(7) { index ->
            val outgoing = index == 3 || index == 6
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Top
            ) {
                if (!outgoing) {
                    if (index == 0 || index == 4) {
                        SkeletonCircle(size = AvatarSize)
                    } else {
                        Spacer(Modifier.width(AvatarSize))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                SkeletonBar(
                    width = (96 + (index * 47) % 118).dp,
                    height = if (index % 3 == 2) 52.dp else 36.dp,
                    shape = BubbleShape
                )
            }
        }
    }
}

@Composable
private fun ChatHint(
    text: String,
    action: String?,
    onAction: (() -> Unit)?
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 40.dp)
        ) {
            Text(
                text = text,
                fontSize = 13.sp,
                color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
            if (action != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(action, fontSize = 13.sp)
                }
            }
        }
    }
}
