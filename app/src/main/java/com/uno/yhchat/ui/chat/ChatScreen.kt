// ============================================================
// Uno — ChatScreen.kt
// 单会话聊天页：顶栏（返回 + 名称）、消息列表（左右气泡）、底部输入栏。
// 数据来自 ChatViewModel（Protobuf 消息接口），不做分页与已读回执。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.MESSAGE_TIME_GAP_MS
import com.uno.yhchat.ui.common.SkeletonBar
import com.uno.yhchat.ui.common.SkeletonCircle
import com.uno.yhchat.ui.common.avatarImageUrl
import com.uno.yhchat.ui.common.formatMessageTime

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
            // 底部同时避让导航栏与键盘（safeDrawing 取两者最大值，不会叠加）
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
            )
    ) {
        ChatTopBar(
            name = conversation.name,
            avatarUrl = conversation.avatarUrl,
            onBack = onBack
        )

        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

        Box(modifier = Modifier.weight(1f)) {
            when {
                state.isLoading && state.messages.isEmpty() -> ChatSkeleton()

                state.error != null && state.messages.isEmpty() -> ChatPlaceholder(
                    text = state.error.orEmpty(),
                    action = "重试",
                    onAction = viewModel::loadMessages
                )

                state.messages.isEmpty() -> ChatPlaceholder(
                    text = "还没有消息",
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
// 顶栏
// ------------------------------------------------------------

@Composable
private fun ChatTopBar(
    name: String,
    avatarUrl: String,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = colors.onSurface
            )
        }

        ChatAvatar(url = avatarUrl, size = 32.dp)

        Spacer(Modifier.width(10.dp))

        Text(
            text = name.ifBlank { "会话" },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        // TODO: 会话设置（免打扰 / 置顶 / 成员），先占位
        IconButton(onClick = { /* 会话设置 */ }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "更多",
                tint = colors.onSurfaceVariant
            )
        }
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
    // reverseLayout：最新消息贴底，键盘弹出时也不用再手动滚动
    val ordered = messages.asReversed()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        reverseLayout = true,
        contentPadding = PaddingValues(
            start = 12.dp,
            end = 12.dp,
            top = 8.dp,
            bottom = 8.dp
        )
    ) {
        itemsIndexed(
            items = ordered,
            key = { _, message -> message.msgId }
        ) { index, message ->
            // 与更早一条消息间隔超过 5 分钟就插一条时间
            val older = ordered.getOrNull(index + 1)
            val showTime = older == null ||
                    message.sendTimestampMs - older.sendTimestampMs > MESSAGE_TIME_GAP_MS

            Column(modifier = Modifier.fillMaxWidth()) {
                if (showTime) {
                    Text(
                        text = formatMessageTime(message.sendTimestampMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 6.dp)
                    )
                }

                MessageRow(
                    message = message,
                    showSenderName = isGroup && !message.isOutgoing,
                    onResend = { onResend(message) }
                )
            }
        }
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    showSenderName: Boolean,
    onResend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!outgoing) {
            ChatAvatar(url = message.sender.avatarUrl, size = 34.dp)
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start
        ) {
            if (showSenderName) {
                Text(
                    text = message.sender.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // 自己消息的发送状态：转圈 / 失败可点重发
                if (outgoing) {
                    when {
                        message.isSending -> CircularProgressIndicator(
                            color = colors.onSurfaceVariant,
                            strokeWidth = 1.5.dp,
                            modifier = Modifier.size(12.dp)
                        )

                        message.isFailed -> Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "重发",
                            tint = colors.error,
                            modifier = Modifier
                                .size(16.dp)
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
    val bubbleColor = if (outgoing) colors.primary else colors.surfaceContainerHigh
    val textColor = if (outgoing) colors.onPrimary else colors.onSurface

    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomEnd = if (outgoing) 6.dp else 18.dp,
        bottomStart = if (outgoing) 18.dp else 6.dp
    )

    Surface(
        color = bubbleColor,
        shape = shape,
        modifier = Modifier.widthIn(max = 268.dp)
    ) {
        when (message.contentType) {
            // 文本 / Markdown / HTML：都按纯文本渲染
            ChatViewModel.CONTENT_TYPE_TEXT, 3, 8 -> Text(
                text = message.content.text,
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )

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
                            .widthIn(max = 220.dp)
                            .clip(shape)
                    )
                } else {
                    Text(
                        text = "[图片]",
                        style = MaterialTheme.typography.bodyLarge,
                        color = textColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }

            // 提示类（入群、撤回等）
            9 -> Text(
                text = message.content.text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )

            else -> Text(
                text = "[暂不支持的消息]",
                style = MaterialTheme.typography.bodyLarge,
                color = textColor,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

/** 消息头像：加载中骨架，失败纯灰圆，成功后显示图片 */
@Composable
private fun ChatAvatar(url: String, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val model = remember(url) { avatarImageUrl(url, sizePx = (size.value * 3).toInt()) }
    val painter = rememberAsyncImagePainter(model = model)

    when (painter.state) {
        is AsyncImagePainter.State.Success -> Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
        )

        is AsyncImagePainter.State.Loading -> SkeletonCircle(size = size)

        else -> Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest)
        )
    }
}

// ------------------------------------------------------------
// 输入栏
// ------------------------------------------------------------

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Surface(
            color = colors.surfaceContainerHigh,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.weight(1f)
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = "发消息…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }

        Spacer(Modifier.width(8.dp))

        FilledIconButton(
            onClick = onSend,
            enabled = value.isNotBlank(),
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "发送",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ------------------------------------------------------------
// 加载 / 空态
// ------------------------------------------------------------

/** 消息加载骨架：左右交替的气泡条 */
@Composable
private fun ChatSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        repeat(6) { index ->
            val outgoing = index % 2 == 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Top
            ) {
                if (!outgoing) {
                    SkeletonCircle(size = 34.dp)
                    Spacer(Modifier.width(8.dp))
                }
                SkeletonBar(
                    width = (110 + (index * 43) % 110).dp,
                    height = if (index % 3 == 0) 54.dp else 40.dp,
                    shape = RoundedCornerShape(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatPlaceholder(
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
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (action != null && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(action)
                }
            }
        }
    }
}
