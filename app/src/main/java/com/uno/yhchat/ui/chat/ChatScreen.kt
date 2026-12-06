// ============================================================
// Uno — ChatScreen.kt
// 单会话聊天页。版式参考 Murexide：
// · 气泡 18dp 圆角，同一发送者的连续消息把内侧圆角压到 4.5dp，
//   组底再切一个 0dp 的角并接一段 8×16 的四分之一圆弧，形成"粘连"。
// · 时间戳不占行，叠在气泡右下角，正文末尾用 inline 占位让出宽度。
// · 顶栏 40dp 头像 + 16sp 粗标题；输入栏无边框，只有纯文本区与 36dp 圆按钮。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Face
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.SkeletonBar
import com.uno.yhchat.ui.common.SkeletonCircle
import com.uno.yhchat.ui.common.avatarImageUrl
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 气泡圆角：与 Murexide 一致 */
private const val BUBBLE_CORNER_DP = 18f

/** 同一发送者相邻消息之间被压扁的圆角 */
private const val BUBBLE_INNER_CORNER_DP = 4.5f

private val AvatarSize = 36.dp
private val BubbleMaxWidth = 272.dp
private val TailWidth = 8.dp
private val TailHeight = 16.dp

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
// 顶栏：40dp 头像 + 粗标题，右侧一个圆形更多按钮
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
                .heightIn(min = 54.dp)
                .padding(start = 2.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(46.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            RemoteAvatar(
                url = avatarUrl,
                size = 40.dp,
                contentDescription = name.takeIf { it.isNotBlank() }
            )

            Spacer(Modifier.width(10.dp))

            Text(
                text = name.ifBlank { "会话" },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )

            // TODO: 会话设置（免打扰 / 成员），先占位
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .clickable { /* 会话设置 */ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.22f),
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
    // reverseLayout：index 0 贴在底部
    val ordered = remember(messages) { messages.asReversed() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        reverseLayout = true,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        itemsIndexed(
            items = ordered,
            key = { _, message -> message.msgId }
        ) { index, message ->
            val older = ordered.getOrNull(index + 1)   // 更早的一条
            val newer = ordered.getOrNull(index - 1)   // 更新的一条

            // 组内第一条（时间最早、视觉最上）：出头像与昵称
            val isGroupTop = older == null || !sameSender(older, message)
            // 组内最后一条（时间最晚、视觉最下）：切角并接尾巴
            val isGroupBottom = newer == null || !sameSender(newer, message)

            MessageRow(
                message = message,
                isGroupTop = isGroupTop,
                isGroupBottom = isGroupBottom,
                showSenderName = isGroup && !message.isOutgoing && isGroupTop,
                onResend = { onResend(message) }
            )
        }
    }
}

private fun sameSender(a: ChatMessage, b: ChatMessage): Boolean =
    a.isOutgoing == b.isOutgoing &&
            a.sender.id == b.sender.id &&
            a.sender.name == b.sender.name

@Composable
private fun MessageRow(
    message: ChatMessage,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    showSenderName: Boolean,
    onResend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isGroupTop) 6.dp else 0.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!outgoing) {
            if (isGroupTop) {
                RemoteAvatar(url = message.sender.avatarUrl, size = AvatarSize)
            } else {
                Spacer(Modifier.width(AvatarSize))
            }
            Spacer(Modifier.width(4.dp))
        }

        // 自己消息的处理中 / 失败标记，贴在气泡左侧
        if (outgoing) {
            when {
                message.isSending -> CircularProgressIndicator(
                    color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                    strokeWidth = 1.2.dp,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(11.dp)
                )

                message.isFailed -> Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "重发",
                    tint = colors.error,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(15.dp)
                        .clickable(onClick = onResend)
                )
            }
        }

        MessageBubble(
            message = message,
            isGroupTop = isGroupTop,
            isGroupBottom = isGroupBottom,
            showSenderName = showSenderName
        )

        if (outgoing) Spacer(Modifier.width(28.dp)) else Spacer(Modifier.width(24.dp))
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    showSenderName: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    val bubbleColor = if (outgoing) {
        colors.primaryContainer.copy(alpha = 0.9f)
    } else {
        colors.surfaceContainerHigh.copy(alpha = 0.9f)
    }
    val textColor = if (outgoing) colors.onPrimaryContainer else colors.onSurface

    // 靠近头像的一侧窄角、组底一切到底，其余全圆
    val full = BUBBLE_CORNER_DP.dp
    val inner = BUBBLE_INNER_CORNER_DP.dp
    val bubbleShape = RoundedCornerShape(
        topStart = if (outgoing) full else if (isGroupTop) full else inner,
        topEnd = if (!outgoing) full else if (isGroupTop) full else inner,
        bottomStart = if (outgoing) full else if (isGroupBottom) 0.dp else inner,
        bottomEnd = if (!outgoing) full else if (isGroupBottom) 0.dp else inner
    )

    Row(verticalAlignment = Alignment.Bottom) {
        if (!outgoing && isGroupBottom) {
            BubbleTail(color = bubbleColor, isMine = false)
        }

        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            modifier = Modifier.widthIn(max = BubbleMaxWidth)
        ) {
            if (message.contentType == 2) {
                ImageBubble(message = message, shape = bubbleShape)
            } else {
                TextBubble(
                    message = message,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    ),
                    textColor = textColor,
                    timeColor = if (outgoing) {
                        colors.onPrimaryContainer.copy(alpha = 0.6f)
                    } else {
                        colors.onSurfaceVariant.copy(alpha = 0.7f)
                    },
                    showSenderName = showSenderName
                )
            }
        }

        if (outgoing && isGroupBottom) {
            BubbleTail(color = bubbleColor, isMine = true)
        }
    }
}

@Composable
private fun TextBubble(
    message: ChatMessage,
    textStyle: TextStyle,
    textColor: Color,
    timeColor: Color,
    showSenderName: Boolean
) {
    val timeText = remember(message.sendTimestampMs) { formatBubbleTime(message.sendTimestampMs) }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val timeStyle = remember { TextStyle(fontSize = 10.sp, lineHeight = 16.sp) }
    // 时间戳叠在右下角，正文最后一行需要让出等宽的空间
    val reserveWidth = remember(timeText) {
        measurer.measure(timeText, timeStyle).size.width
    }
    val reserveSp = with(density) { reserveWidth.toSp() }
    val reserveId = "bubble_time_reserve"

    val annotated = remember(message.content.text) {
        buildAnnotatedString {
            append(message.content.text)
            appendInlineContent(reserveId, "\u00A0")
        }
    }
    val inlineContent = remember(reserveSp) {
        mapOf(
            reserveId to InlineTextContent(
                Placeholder(
                    width = reserveSp + 5.sp,
                    height = 1.em,
                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextBottom
                )
            ) { }
        )
    }

    Box(modifier = Modifier.padding(8.dp)) {
        Column {
            if (showSenderName) {
                Text(
                    text = message.sender.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            SelectionContainer {
                BasicText(
                    text = annotated,
                    style = textStyle.copy(color = textColor),
                    inlineContent = inlineContent
                )
            }
        }

        Text(
            text = timeText,
            style = timeStyle,
            color = timeColor,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = 4.dp)
        )
    }
}

@Composable
private fun ImageBubble(message: ChatMessage, shape: RoundedCornerShape) {
    val url = remember(message.content.imageUrl) {
        avatarImageUrl(message.content.imageUrl, sizePx = 480)
    }
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = "图片",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .widthIn(max = 210.dp)
                .clip(shape)
        )
    } else {
        Text(
            text = "[图片]",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

/**
 * 气泡底部的四分之一圆弧，把切平的角补成一段过渡。
 * 与气泡同色，紧贴在气泡外侧。
 */
@Composable
private fun BubbleTail(color: Color, isMine: Boolean) {
    Canvas(modifier = Modifier.size(width = TailWidth, height = TailHeight)) {
        val w = size.width
        val h = size.height
        val cx = if (isMine) w else 0f
        val rect = Rect(cx - w, -h, cx + w, h)

        val rectPath = Path().apply { addRect(rect) }
        val ovalPath = Path().apply { addOval(rect) }
        val diff = Path().apply { op(rectPath, ovalPath, PathOperation.Difference) }

        clipRect(left = 0f, top = 0f, right = w, bottom = h) {
            drawPath(path = diff, color = color)
        }
    }
}

// ------------------------------------------------------------
// 输入栏：无边框文本区 + 36dp 圆按钮
// ------------------------------------------------------------

@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val hasText = value.isNotEmpty()

    Column(modifier = Modifier.background(colors.background)) {
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.22f),
            thickness = 0.5.dp
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // TODO: 表情面板（功能待接入，先占位）
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable { /* 表情 */ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Face,
                    contentDescription = "表情",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = colors.onSurface
                ),
                cursorBrush = SolidColor(colors.primary),
                maxLines = 5,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(max = 132.dp)
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = "输入消息…",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                color = colors.onSurfaceVariant.copy(alpha = 0.65f)
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (hasText) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer)
                        .clickable(onClick = onSend),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                // TODO: 附件 / 更多（功能待接入，先占位）
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { /* 附件 */ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "更多",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------
// 加载 / 空态
// ------------------------------------------------------------

/** 消息加载骨架：与真实气泡同样的小圆角与间距 */
@Composable
private fun ChatSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(7) { index ->
            val outgoing = index == 3 || index == 6
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
                verticalAlignment = Alignment.Bottom
            ) {
                if (!outgoing) {
                    if (index == 0 || index == 4) {
                        SkeletonCircle(size = AvatarSize)
                    } else {
                        Spacer(Modifier.width(AvatarSize))
                    }
                    Spacer(Modifier.width(4.dp))
                }
                SkeletonBar(
                    width = (96 + (index * 47) % 118).dp,
                    height = if (index % 3 == 2) 54.dp else 38.dp,
                    shape = RoundedCornerShape(BUBBLE_CORNER_DP.dp)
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

/** 气泡里的时间：同一天只给 HH:mm，跨天补上日期 */
private fun formatBubbleTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    val pattern = if (sameDay) "HH:mm" else "MM-dd HH:mm"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestampMs))
}
