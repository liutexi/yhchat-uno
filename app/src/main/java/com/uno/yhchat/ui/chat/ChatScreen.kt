// ============================================================
// Uno — ChatScreen.kt
// 单会话聊天页。
// · 气泡 18dp 圆角，同一发送者的连续消息把相接的两个角压到 4.5dp，形成粘连。
// · 时间戳不占行，叠在气泡右下角，正文末尾用 inline 占位让出宽度。
// · 顶栏 40dp 头像 + 16sp 粗标题；输入栏无边框，只有纯文本区与 36dp 圆按钮。
// ============================================================
package com.uno.yhchat.ui.chat

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.avatarImageUrl
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import com.uno.yhchat.ui.theme.BubbleStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 气泡圆角 */
private const val BUBBLE_CORNER_DP = 18f

/** 同一发送者相邻消息之间被压扁的圆角 */
private const val BUBBLE_INNER_CORNER_DP = 4.5f

private val AvatarSize = 36.dp
private val BubbleMaxWidth = 272.dp

/** 当前气泡风格，由设置页驱动；默认 Uno 原创，与 DataStore 默认值一致 */
private val LocalBubbleStyle = compositionLocalOf { BubbleStyle.UNO }

/** 匹配 http/https 与 www. 开头的网址 */
private val URL_PATTERN = Regex(
    pattern = "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    option = RegexOption.IGNORE_CASE
)

/** 云湖消息类型，对应 proto 里的 ContentType 枚举 */
/** buttons 是 JSON 字符串，空串和 "[]" 都算没有按钮 */
private fun hasButtons(raw: String): Boolean {
    val t = raw.trim()
    return t.isNotEmpty() && t != "[]" && t != "{}" && t != "null"
}

private object MessageType {
    const val TEXT = 1
    const val IMAGE = 2
    const val MARKDOWN = 3
    const val EXPRESSION = 7
    const val TIP = 9

    /**
     * 能按纯文本渲染的类型。
     * Markdown(3) 需要富文本渲染，本客户端不做半成品解析，统一交给「暂不支持」气泡。
     */
    fun isTextual(type: Int): Boolean = type == TEXT || type == TIP
}

@Composable
fun ChatScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    onOpenBackground: (String, String) -> Unit = { _, _ -> },
    backgroundRefreshToken: Int = 0,
    isLargeScreen: Boolean = false,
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
    val bubbleStyle by UnoApplication.instance.settingsDataStore.bubbleStyleFlow
        .collectAsState(initial = BubbleStyle.UNO)

    var input by rememberSaveable { mutableStateOf("") }
    // 表情选择面板开关
    var showExpressionPicker by remember { mutableStateOf(false) }
    // 点开的图片地址（null = 没在看图）
    var viewerUrl by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 选图发送：系统图库选择器
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) viewModel.sendImage(context, uri) }

    // 编辑历史弹窗：正在查看的消息 msgId + 历史条目
    var editHistoryMsgId by remember { mutableStateOf<String?>(null) }
    var editHistory by remember { mutableStateOf<List<EditHistoryEntry>>(emptyList()) }
    var editHistoryLoading by remember { mutableStateOf(false) }

    // 一次性 toast（上传失败等）
    LaunchedEffect(state.toast) {
        state.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadMessages()
    }

    // 进入会话 / 从背景设置页返回时（令牌递增）重新加载背景
    LaunchedEffect(backgroundRefreshToken) {
        viewModel.loadChatBackground()
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    // 液态玻璃：把消息区录制成 backdrop，供输入栏在其外部采样（避免录制层包含玻璃组件导致递归崩溃）。
    // 关闭时 backdrop 为 null，所有玻璃组件自动退化为普通背景，零额外开销。
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    // haze 毛玻璃采样状态：液态玻璃关闭时，输入栏用它做真正的毛玻璃。
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val liquidBackdrop = if (liquidGlassEnabled) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else {
        null
    }

    CompositionLocalProvider(
        LocalBubbleStyle provides bubbleStyle,
        LocalLiquidGlassBackdrop provides liquidBackdrop
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ChatTopBar(
                name = conversation.name,
                avatarUrl = conversation.avatarUrl,
                onBack = onBack,
                onMoreClick = { Toast.makeText(context, "功能开发中", Toast.LENGTH_SHORT).show() },
                backdrop = liquidBackdrop,
                hazeState = hazeState,
                glassEnabled = liquidGlassEnabled
            )

            // 消息区作为 backdrop 源层（背景图 + 列表）；玻璃输入栏在其外部采样，避免自引用递归。
            // 同时挂 materialSource 供 haze 毛玻璃采样（液态玻璃关闭时输入栏走 haze）。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (liquidBackdrop != null) Modifier.layerBackdrop(liquidBackdrop) else Modifier)
                    .materialSource(hazeState)
            ) {
                // 聊天背景：底层铺云端设置的背景图（半透明保证气泡可读）
                state.chatBackgroundUrl?.let { bgUrl ->
                    AsyncImage(
                        model = bgUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                        alpha = 0.25f
                    )
                }
                when {
                    state.messages.isNotEmpty() -> MessageList(
                        messages = state.messages,
                        isGroup = isGroup,
                        myAvatarUrl = state.myAvatarUrl,
                        isLoadingMore = state.isLoadingMore,
                        hasMore = state.hasMore,
                        lastSentMsgId = state.lastSentMsgId,
                        onLoadMore = viewModel::loadOlderMessages,
                        onResend = viewModel::resend,
                        onImageClick = { viewerUrl = it },
                        onEditClick = { msg ->
                            editHistoryMsgId = msg.msgId
                            editHistory = emptyList()
                            editHistoryLoading = true
                            scope.launch {
                                editHistory = viewModel.loadEditHistory(msg.msgId)
                                editHistoryLoading = false
                            }
                        },
                        bottomSpacing = 78.dp
                    )

                    state.error != null && !state.isLoading -> ChatHint(
                        text = state.error.orEmpty(),
                        action = "重试",
                        onAction = viewModel::loadMessages
                    )

                    state.isLoading -> Unit   // 加载态只给顶部一条细进度条，不铺骨架
                    else -> ChatHint(
                        text = "这里还没有消息",
                        action = null,
                        onAction = null
                    )
                }

                if (state.isLoading && state.messages.isEmpty()) {
                    LinearProgressIndicator(
                        color = colors.primary,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.TopCenter)
                    )
                }
            }
        }

        // 悬浮输入栏：浮在消息之上，带液态玻璃质感（与悬浮底栏呼应）
        ChatInputBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            value = input,
            onValueChange = { input = it },
            onSend = {
                val text = input
                input = ""
                viewModel.sendText(text)
            },
            onPickImage = { imagePicker.launch("image/*") },
            onExpressionClick = { showExpressionPicker = true },
            isUploading = state.isUploadingImage,
            uploadProgress = state.uploadProgress,
            isLargeScreen = isLargeScreen,
            hazeState = hazeState
        )
    }
    }

    if (showExpressionPicker) {
        ExpressionPickerDialog(
            onPick = { code -> input = input + code },
            onDismiss = { showExpressionPicker = false }
        )
    }

    // 编辑历史弹窗：点击气泡「已编辑」后展示各次编辑前的文本与时间
    editHistoryMsgId?.let { msgId ->
        AlertDialog(
            onDismissRequest = { editHistoryMsgId = null },
            title = { Text("编辑历史") },
            text = {
                if (editHistoryLoading) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), Alignment.Center) {
                        MorphLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }
                } else if (editHistory.isEmpty()) {
                    Text("暂无编辑历史", fontSize = 14.sp, color = colors.onSurfaceVariant)
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        editHistory.forEachIndexed { index, entry ->
                            Text(
                                text = "第 ${index + 1} 版 · ${formatBubbleTime(entry.timeMs)}",
                                fontSize = 12.sp,
                                color = colors.primary
                            )
                            Text(
                                text = entry.text,
                                fontSize = 14.sp,
                                color = colors.onSurface,
                                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editHistoryMsgId = null }) { Text("关闭") }
            },
            containerColor = colors.surfaceContainerHigh
        )
    }

    // 全屏看图：放在 Column 之外，铺满整个窗口
    viewerUrl?.let { url ->
        ImageViewerDialog(
            rawUrl = url,
            onDismiss = { viewerUrl = null }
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
    onBack: () -> Unit,
    onMoreClick: () -> Unit,
    backdrop: Backdrop?,
    hazeState: HazeState,
    glassEnabled: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val capsuleShape = RoundedCornerShape(24.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = 2.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 返回：圆形玻璃按钮（液态玻璃开启时折射，关闭时 haze 毛玻璃）
        Box(
            modifier = Modifier
                .size(46.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = backdrop,
                    hazeState = hazeState,
                    useGlassBar = glassEnabled,
                    isInteractive = false
                )
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = colors.onSurface,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.width(4.dp))

        // 头像 + 标题：胶囊玻璃容器，与底部液态悬浮输入框同一材质语言
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 46.dp)
                .glassControl(
                    shape = capsuleShape,
                    liquidBackdrop = backdrop,
                    hazeState = hazeState,
                    useGlassBar = glassEnabled,
                    isInteractive = false
                )
                .padding(start = 6.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                url = avatarUrl,
                size = 36.dp,
                contentDescription = name.takeIf { it.isNotBlank() }
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = name.ifBlank { "会话" },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.width(4.dp))

        // 更多：圆形玻璃按钮（占位）
        Box(
            modifier = Modifier
                .size(46.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = backdrop,
                    hazeState = hazeState,
                    useGlassBar = glassEnabled,
                    isInteractive = false
                )
                .clickable(onClick = onMoreClick),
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
}

// ------------------------------------------------------------
// 消息列表
// ------------------------------------------------------------

@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    isGroup: Boolean,
    myAvatarUrl: String,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    lastSentMsgId: String?,
    onLoadMore: () -> Unit,
    onResend: (ChatMessage) -> Unit,
    onImageClick: (String) -> Unit,
    onEditClick: (ChatMessage) -> Unit,
    bottomSpacing: Dp = 10.dp
) {
    // 悬浮输入栏占据底部空间，列表内容需要让出这段距离，避免最后一条被遮挡
    // reverseLayout：index 0 贴在底部；最旧的消息在 ordered 的最后一个
    val ordered = remember(messages) { messages.asReversed() }
    val listState = rememberLazyListState()
    var listHeightPx by remember { mutableIntStateOf(0) }

    // 加载更多前的可视锚点（msgId + offset），加载后按 msgId 找回并恢复，避免列表跳动
    // 插入头部消息后保持用户当前停留位置
    var restoreAnchor by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(ordered.size) {
        val anchor = restoreAnchor
        if (anchor != null) {
            val restoredIndex = ordered.indexOfFirst { it.msgId == anchor.first }
            if (restoredIndex >= 0) {
                listState.scrollToItem(index = restoredIndex, scrollOffset = anchor.second)
            }
            restoreAnchor = null
        }
    }

    // 自己发送消息后：平滑滚动到最新消息（reverseLayout 下 index 0 = 视觉底部），
    // 把新消息"顶"上来。仅在 lastSentMsgId 变化时触发，不影响加载更多的锚点恢复。
    LaunchedEffect(lastSentMsgId) {
        if (!lastSentMsgId.isNullOrBlank()) {
            listState.animateScrollToItem(index = 0)
        }
    }

    // 用行内头像，不叠加悬浮头像层
    val isUno = LocalBubbleStyle.current == BubbleStyle.UNO

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { listHeightPx = it.height },
            reverseLayout = true,
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 6.dp, bottom = bottomSpacing),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            itemsIndexed(
                items = ordered,
                key = { _, message -> message.msgId }
            ) { index, message ->
                val older = ordered.getOrNull(index + 1)   // 更早的一条（视觉更上）
                val newer = ordered.getOrNull(index - 1)   // 更新的（时间更新、视觉更下）

                // 组内第一条（时间最早、视觉最上）：决定昵称与粘连圆角的顶边
                val isGroupTop = older == null || !sameGroup(older, message)
                // 组内最后一条（时间最新、视觉最下）：气泡在此收尾并长出朝向头像的小尾巴
                val isGroupBottom = newer == null || !sameGroup(newer, message)

                MessageRow(
                    message = message,
                    isGroupTop = isGroupTop,
                    isGroupBottom = isGroupBottom,
                    showSenderName = isGroup && !message.isOutgoing && isGroupTop,
                    myAvatarUrl = myAvatarUrl,
                    animateEntry = message.msgId == lastSentMsgId,
                    onResend = { onResend(message) },
                    onImageClick = onImageClick,
                    onEditClick = { onEditClick(message) }
                )
            }

            // 加载更多触发器：reverseLayout 下这个 item 位于列表物理最顶部（最旧端）。
            // 仅当用户真正滚到顶部看到它时才进入组合并触发加载。
            if (hasMore) {
                item(key = "load_more_trigger") {
                    LaunchedEffect(Unit) {
                        // 加载前记录可视锚点：第一个可见消息 + 其滚动偏移
                        val firstVisible = listState.firstVisibleItemIndex
                            .coerceAtMost(ordered.lastIndex.coerceAtLeast(0))
                        ordered.getOrNull(firstVisible)?.let { anchorMsg ->
                            restoreAnchor = anchorMsg.msgId to listState.firstVisibleItemScrollOffset
                        }
                        onLoadMore()
                    }
                    if (isLoadingMore) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MorphLoadingIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }

        // 悬浮头像：仅经典风格启用；
        // Uno 原创风格改用行内头像（见 MessageRow），不再叠加此层。
        if (!isUno) {
            FloatingAvatarsLayer(
                listState = listState,
                items = ordered,
                listHeightPx = listHeightPx,
                myAvatarUrl = myAvatarUrl,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/** 同一个人的消息，且间隔不超过 3 分钟，才算同一条气泡组 */
private const val GROUP_WINDOW_MS = 3 * 60 * 1000L

private fun sameGroup(a: ChatMessage, b: ChatMessage): Boolean =
    !a.isRecalled && !b.isRecalled &&
            a.isOutgoing == b.isOutgoing &&
            a.sender.id == b.sender.id &&
            a.sender.name == b.sender.name &&
            kotlin.math.abs(a.sendTimestampMs - b.sendTimestampMs) <= GROUP_WINDOW_MS

// ------------------------------------------------------------
// 悬浮头像层
// 头像不放在消息行里，而是按「同一发送者的连续消息」分组，浮在每组气泡的
// 底部。滚动时头像随可见项移动；当两组首尾相接时，靠 maxTopForNext 约束
// 让上一组头像上移，避免与下一组头像重叠。
// ------------------------------------------------------------

private data class AvatarPlacement(
    val msgId: String,
    val avatarUrl: String,
    val isMine: Boolean,
    val yPx: Float
)

@Composable
private fun FloatingAvatarsLayer(
    listState: LazyListState,
    items: List<ChatMessage>,
    listHeightPx: Int,
    myAvatarUrl: String,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val avatarSizePx = with(density) { AvatarSize.toPx() }
    // 气泡粘连压扁的角，作为头像贴边时的内缩量
    val bubbleInsetPx = with(density) { BUBBLE_INNER_CORNER_DP.dp.toPx() }
    // 头像底部与列表底边的安全间距，防止压到下方输入栏
    val bottomGuardPx = with(density) { 4.dp.toPx() }

    val placements by remember(items, listHeightPx, avatarSizePx, bubbleInsetPx, bottomGuardPx, myAvatarUrl) {
        derivedStateOf {
            computeAvatarPlacements(
                layoutInfo = listState.layoutInfo,
                items = items,
                listHeightPx = listHeightPx,
                avatarSizePx = avatarSizePx,
                bubbleInsetPx = bubbleInsetPx,
                bottomGuardPx = bottomGuardPx,
                myAvatarUrl = myAvatarUrl
            )
        }
    }

    Box(modifier = modifier) {
        placements.forEach { placement ->
            key(placement.msgId) {
                Box(
                    modifier = Modifier
                        .align(if (placement.isMine) Alignment.TopEnd else Alignment.TopStart)
                        .graphicsLayer { translationY = placement.yPx }
                        .padding(horizontal = 8.dp)
                ) {
                    RemoteAvatar(url = placement.avatarUrl, size = AvatarSize)
                }
            }
        }
    }
}

private fun computeAvatarPlacements(
    layoutInfo: LazyListLayoutInfo,
    items: List<ChatMessage>,
    listHeightPx: Int,
    avatarSizePx: Float,
    bubbleInsetPx: Float,
    bottomGuardPx: Float,
    myAvatarUrl: String
): List<AvatarPlacement> {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty() || listHeightPx <= 0) return emptyList()

    // 一个「组」= 同一发送者（且同方向）在当前可见区里的连续消息。
    // minCellTop / maxCellBottom 用可见区域内该组覆盖的纵向范围来定头像位置。
    data class Group(
        val senderId: String,
        val isMine: Boolean,
        val messages: MutableList<ChatMessage> = mutableListOf(),
        var minCellTop: Float = Float.MAX_VALUE,
        var maxCellBottom: Float = Float.MIN_VALUE
    )

    val lastIndex = items.lastIndex
    val groups = ArrayList<Group>()
    var current: Group? = null

    for (info in visible) {
        val message = items.getOrNull(info.index) ?: continue
        // 提示类消息与撤回消息都不参与头像分组
        if (message.contentType == MessageType.TIP || message.isRecalled) {
            current = null
            continue
        }

        // 视觉最底那条（newer 不存在）吃底部内缩；视觉最顶那条吃顶部内缩。
        val newer = items.getOrNull(info.index - 1)      // 更新的、视觉更下
        val older = items.getOrNull(info.index + 1)      // 更早的、视觉更上
        val isGroupBottom = newer == null || !sameGroup(newer, message)
        val isGroupTop = older == null || !sameGroup(older, message)
        val bottomInset = if (isGroupBottom) bubbleInsetPx else 0f
        val topInset = if (isGroupTop) bubbleInsetPx else 0f

        // reverseLayout：offset 是从列表底部往上累加的，转成从顶部算的 y。
        val rawBottom = (listHeightPx - info.offset).toFloat()
        val rawTop = rawBottom - info.size.toFloat()
        val cellBottom = rawBottom - bottomInset
        val cellTop = rawTop + topInset

        // 自己 / 对方的消息都画头像，但分属不同的组（左 / 右两列）
        val sameSender = current != null &&
                current.senderId == message.sender.id &&
                current.isMine == message.isOutgoing
        if (!sameSender) {
            current = Group(senderId = message.sender.id, isMine = message.isOutgoing)
            groups.add(current)
        }
        current.messages.add(message)
        if (cellTop < current.minCellTop) current.minCellTop = cellTop
        if (cellBottom > current.maxCellBottom) current.maxCellBottom = cellBottom
    }

    // 从最底部那组开始往上排，逐组约束头像不要盖住上一组。
    val orderedGroups = groups
        .filter { it.messages.isNotEmpty() }
        .sortedByDescending { it.maxCellBottom }

    val result = ArrayList<AvatarPlacement>(orderedGroups.size)
    var maxTopForNext = listHeightPx.toFloat()
    // 头像底部与列表底边之间留一点安全间距，避免紧贴甚至越过下方的输入栏。
    val bottomLimit = listHeightPx - avatarSizePx - bottomGuardPx

    for (group in orderedGroups) {
        val message = group.messages.first()
        var avatarTop = group.maxCellBottom - avatarSizePx

        // 1) 不能高于本组顶部
        if (avatarTop < group.minCellTop) avatarTop = group.minCellTop
        // 2) 不能盖住更靠上的下一组头像
        if (avatarTop + avatarSizePx > maxTopForNext) avatarTop = maxTopForNext - avatarSizePx
        // 3) 硬边界：头像底部不得越过列表底边（否则会画到输入栏上）
        if (avatarTop > bottomLimit) avatarTop = bottomLimit
        // 4) 硬边界：头像顶部不得越过列表顶边
        if (avatarTop < 0f) avatarTop = 0f
        // 上面 3) 可能把头像推到组顶之上，这里再收一次，但绝不再突破底部硬边界
        if (avatarTop < group.minCellTop) avatarTop = group.minCellTop.coerceAtMost(bottomLimit)

        maxTopForNext = avatarTop

        if (avatarTop + avatarSizePx <= 0f) continue

        // 自己的消息优先用 myAvatarUrl（本地构造时 sender 头像可能为空），
        // 对方消息用 sender.avatarUrl。
        val url = if (group.isMine) {
            myAvatarUrl.ifBlank { message.sender.avatarUrl }
        } else {
            message.sender.avatarUrl
        }
        result.add(
            AvatarPlacement(
                msgId = message.msgId,
                avatarUrl = url,
                isMine = group.isMine,
                yPx = avatarTop
            )
        )
    }

    return result
}

/** 撤回提示：居中的一行浅色小字，克制不抢眼。 */
@Composable
private fun RecalledNotice(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun MessageRow(
    message: ChatMessage,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    showSenderName: Boolean,
    myAvatarUrl: String,
    animateEntry: Boolean,
    onResend: () -> Unit,
    onImageClick: (String) -> Unit,
    onEditClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    val isUno = LocalBubbleStyle.current == BubbleStyle.UNO

    // 已撤回：居中浅色提示条，不占头像列，也不画气泡。
    if (message.isRecalled) {
        RecalledNotice(
            text = if (outgoing) "你撤回了一条消息" else "${message.sender.name.ifBlank { "对方" }}撤回了一条消息"
        )
        return
    }

    // 自己刚发出的消息：Material 3 Expressive 弹簧入场——从下方上滑 + 缩放回弹 + 淡入。
    // 用 mutableFloatStateOf + animateFloatAsState：目标值从 0→1 触发一次动画，
    // 且 animateFloatAsState 返回 State，动画推进会重组，graphicsLayer 能正确刷新。
    // 每条消息的 msgId 唯一，状态随 LazyColumn 的 key 销毁重建，只播一次。
    var entryTarget by remember(message.msgId) { mutableFloatStateOf(if (animateEntry) 0f else 1f) }
    LaunchedEffect(animateEntry) {
        if (animateEntry) entryTarget = 1f
    }
    val motionConfig = LocalMotionConfig.current
    val entry by animateFloatAsState(
        targetValue = entryTarget,
        animationSpec = Motion.springBouncy(motionConfig),
        label = "message-entry"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isGroupTop) 8.dp else 2.dp)
            .graphicsLayer {
                alpha = entry
                translationY = (1f - entry) * 24f
                val scale = 0.88f + 0.12f * entry
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 1f)   // 从底部气泡尖端弹出
            },
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        // 经典风格头像交给悬浮层，气泡贴底对齐；Uno 行内头像与气泡顶部对齐
        verticalAlignment = if (isUno) Alignment.Top else Alignment.Bottom
    ) {
        if (!outgoing) {
            if (isUno) {
                // Uno 原创：行内头像，与气泡顶部对齐；无地址时用默认人形图标兜底
                InlineAvatar(
                    url = message.sender.avatarUrl,
                    label = message.sender.name,
                    modifier = Modifier.padding(end = 8.dp)
                )
            } else {
                // 经典：头像交给 FloatingAvatarsLayer 悬浮绘制，这里只留等宽占位
                Spacer(Modifier.width(AvatarSize))
            }
        }

        // 自己消息的处理中 / 失败标记，贴在气泡左侧
        if (outgoing) {
            when {
                message.isSending -> MorphLoadingIndicator(
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(end = 6.dp)
                        .size(13.dp)
                )

                message.isFailed -> Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "重发",
                    tint = colors.error,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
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
            showSenderName = showSenderName,
            onImageClick = onImageClick,
            onEditClick = onEditClick
        )

        if (outgoing && isUno) {
            // Uno 原创：自己的行内头像
            InlineAvatar(
                url = myAvatarUrl.takeIf { it.isNotBlank() }
                    ?: message.sender.avatarUrl,
                label = "我",
                modifier = Modifier.padding(start = 8.dp)
            )
        } else if (!isUno) {
            // 经典：左右对称留出头像列（悬浮头像浮在这一列里）
            Spacer(Modifier.width(AvatarSize))
        }
    }
}

/**
 * Uno 原创行内头像：有地址显示真实头像（保留动态头像能力），
 * 无地址时用「珊瑚红（对方）/ 紫色（自己）+ 名字首字」兜底。
 */
@Composable
private fun InlineAvatar(
    url: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    // 无头像时不再用彩色底 + 首字，改为中性默认人形图标；
    // 有地址则正常加载真实头像（RemoteAvatar 已处理动态头像与失败兜底）。
    Box(
        modifier = modifier
            .size(AvatarSize)
            .clip(CircleShape)
            .background(colors.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank()) {
            RemoteAvatar(url = url, size = AvatarSize)
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = label,
                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(AvatarSize * 0.6f)
            )
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    showSenderName: Boolean,
    onImageClick: (String) -> Unit,
    onEditClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    // 两种风格的核心差异：经典用淡紫容器色，Uno 原创用实心主色气泡
    val isUno = LocalBubbleStyle.current == BubbleStyle.UNO
    val bubbleColor = when {
        outgoing && isUno -> colors.primary
        outgoing -> colors.primaryContainer
        else -> colors.surfaceContainerHigh
    }
    val textColor = when {
        outgoing && isUno -> colors.onPrimary
        outgoing -> colors.onPrimaryContainer
        else -> colors.onSurface
    }

    // 表情（7）也带图，按图片渲染；图片和表情都能点开看大图
    val isImage = message.contentType == MessageType.IMAGE ||
            (message.contentType == MessageType.EXPRESSION &&
                    message.content.imageUrl.isNotBlank())
    val isMarkdown = message.contentType == MessageType.MARKDOWN

    // 经典风格：18dp 大圆角 + 组内粘连 + 仅组底收直角画四分之一圆尾巴。
    // Uno 原创：单侧收角的卡片式气泡（左下/右下 4dp），每条独立、带三角尾巴与柔和阴影——
    // 造型来自 DeepSeek 建议，颜色改用 Uno 主题语义色以自适应深浅色。
    // RoundedCornerShape 参数顺序：(topStart, topEnd, bottomEnd, bottomStart)
    val bubbleShape = if (isUno) {
        if (outgoing) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
        else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    } else {
        val full = BUBBLE_CORNER_DP.dp
        val inner = BUBBLE_INNER_CORNER_DP.dp
        RoundedCornerShape(
            topStart = if (outgoing) full else if (isGroupTop) full else inner,
            topEnd = if (!outgoing) full else if (isGroupTop) full else inner,
            bottomStart = if (outgoing) full else if (isGroupBottom && !isImage) 0.dp else inner,
            bottomEnd = if (!outgoing) full else if (isGroupBottom && !isImage) 0.dp else inner
        )
    }
    // Uno 每条非图片消息都带三角尾巴；经典只有组底才有尾巴
    val hasTail = !isImage && (isUno || isGroupBottom)
    // Uno 柔和阴影：对方淡黑、自己主色调，对应 0dp/1dp/3dp 的轻投影
    val shadowColor = if (outgoing) colors.primary.copy(alpha = 0.30f)
    else Color.Black.copy(alpha = 0.08f)

    Row(verticalAlignment = Alignment.Bottom) {
        // 靠头像一侧的尾巴：Uno 为三角、经典为四分之一圆；没有尾巴时用 12dp 空位对齐
        if (!outgoing) {
            when {
                !hasTail -> Spacer(Modifier.width(12.dp))
                isUno -> TriangleTail(color = bubbleColor, isMine = false)
                else -> BubbleTail(color = bubbleColor, isMine = false)
            }
        }

        Surface(
            color = bubbleColor,
            shape = bubbleShape,
            modifier = Modifier
                .then(
                    if (isUno) Modifier.shadow(
                        elevation = 3.dp,
                        shape = bubbleShape,
                        ambientColor = shadowColor,
                        spotColor = shadowColor
                    ) else Modifier
                )
                .widthIn(max = BubbleMaxWidth)
        ) {
            Column {
                // 引用卡片：有引用文本或引用图片时才显示，贴着气泡顶部
                if (message.quoteMsgText.isNotBlank() || message.quoteImageUrl.isNotBlank()) {
                    QuoteCard(
                        quoteText = message.quoteMsgText,
                        quoteImageUrl = message.quoteImageUrl,
                        contentColor = textColor
                    )
                }

                if (isImage) {
                    ImageBubble(
                        message = message,
                        shape = bubbleShape,
                        bubbleColor = bubbleColor,
                        contentColor = textColor,
                        onImageClick = onImageClick
                    )
                } else if (isMarkdown) {
                    MarkdownBubble(
                        text = message.content.text,
                        textColor = textColor,
                        linkColor = if (outgoing) textColor else colors.primary,
                        contentColor = textColor
                    )
                } else if (!MessageType.isTextual(message.contentType)) {
                    UnsupportedBubble(contentColor = textColor)
                } else {
                    TextBubble(
                        message = message,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        ),
                        textColor = textColor,
                        linkColor = if (outgoing) textColor else colors.primary,
                        timeColor = when {
                            outgoing && isUno -> colors.onPrimary.copy(alpha = 0.7f)
                            outgoing -> colors.onPrimaryContainer.copy(alpha = 0.6f)
                            else -> colors.onSurfaceVariant.copy(alpha = 0.7f)
                        },
                        showSenderName = showSenderName
                    )
                }

                // md 角标：markdown 消息在气泡右下角标出「MD」，对方和自己发的都显示
                if (isMarkdown) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "MD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = textColor.copy(alpha = 0.55f),
                            modifier = Modifier.padding(end = 10.dp, bottom = 6.dp)
                        )
                    }
                }

                // 已编辑标记：编辑过的消息显示「已编辑」，点击展开编辑历史
                if (message.isEdited) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "已编辑",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = textColor.copy(alpha = 0.7f),
                            modifier = Modifier
                                .padding(start = 8.dp, end = 10.dp, bottom = 4.dp)
                                .clickable(onClick = onEditClick)
                        )
                    }
                }
            }
        }

        // outgoing：头像在右，尾巴画在气泡右侧
        if (outgoing) {
            when {
                !hasTail -> Spacer(Modifier.width(12.dp))
                isUno -> TriangleTail(color = bubbleColor, isMine = true)
                else -> BubbleTail(color = bubbleColor, isMine = true)
            }
        }
    }
}

/**
 * Uno 原创气泡的三角尾巴：一个贴在气泡底部、尖端朝向头像的小三角形。
 * 用 Canvas 直接填充，不影响气泡本身的圆角（DeepSeek 建议的 drawBehind/Canvas 思路）。
 * isMine=false 尖朝左（对方气泡在右侧绘制端），isMine=true 尖朝右。
 */
@Composable
private fun TriangleTail(color: Color, isMine: Boolean) {
    Canvas(modifier = Modifier.size(width = 8.dp, height = 14.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (isMine) {
                // 尖朝右：竖边贴在左侧（靠气泡），顶点在右侧中部偏下
                moveTo(0f, h * 0.15f)
                lineTo(w, h * 0.55f)
                lineTo(0f, h * 0.95f)
            } else {
                // 尖朝左：竖边贴在右侧（靠气泡），顶点在左侧中部偏下
                moveTo(w, h * 0.15f)
                lineTo(0f, h * 0.55f)
                lineTo(w, h * 0.95f)
            }
            close()
        }
        drawPath(path = path, color = color)
    }
}

/**
 * 气泡组底部朝向头像一侧的小尾巴：一个 8×16dp 的四分之一圆，颜色与气泡一致。
 * QuarterCircleCorner —— 矩形减去椭圆后取靠气泡的那个角。
 */
@Composable
private fun BubbleTail(
    color: Color,
    isMine: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 16.dp
) {
    val halfWidth = size / 2
    Canvas(modifier = modifier.size(width = halfWidth, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = if (isMine) w else 0f
        val cy = 0f
        val left = cx - w
        val top = cy - h
        val right = cx + w
        val bottom = cy + h
        val rectPath = Path().apply { addRect(Rect(left, top, right, bottom)) }
        val ovalPath = Path().apply { addOval(Rect(left, top, right, bottom)) }
        val diffPath = Path().apply { op(rectPath, ovalPath, PathOperation.Difference) }
        clipRect(left = 0f, top = 0f, right = w, bottom = h) {
            drawPath(path = diffPath, color = color)
        }
    }
}

/**
 * 引用消息卡片（Uno 原创样式）：
 * 左侧一条强调竖条 + 引用文本（最多两行）+ 可选的引用图片缩略图。
 * 纯展示、不跳转，底色随气泡深浅自动协调，圆角与全局 4dp 语言一致。
 */
@Composable
private fun QuoteCard(
    quoteText: String,
    quoteImageUrl: String,
    contentColor: Color
) {
    // 卡片底/竖条/文字统一由气泡正文色派生，深浅色、两种气泡风格都能自适应，
    // 避免 outgoing 实心紫气泡上出现浅字浅底的对比度问题。
    val cardColor = contentColor.copy(alpha = 0.10f)
    val barColor = contentColor
    val thumb = remember(quoteImageUrl) {
        quoteImageUrl.takeIf { it.isNotBlank() }?.let { avatarImageUrl(it, sizePx = 120) }
    }

    Row(
        modifier = Modifier
            .padding(start = 11.dp, end = 11.dp, top = 9.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(4.dp))
            .background(cardColor)
    ) {
        // 左侧强调竖条
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(barColor)
        )
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                AsyncImage(
                    model = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
                if (quoteText.isNotBlank()) Spacer(Modifier.width(8.dp))
            }
            if (quoteText.isNotBlank()) {
                Text(
                    text = quoteText,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = contentColor.copy(alpha = 0.75f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 把纯文本里的网址转成可点击的链接注解，其余文本原样追加 */
private fun AnnotatedString.Builder.appendWithLinks(text: String, linkColor: Color) {
    var lastIndex = 0
    URL_PATTERN.findAll(text).forEach { match ->
        if (match.range.first > lastIndex) {
            append(text.substring(lastIndex, match.range.first))
        }
        val url = match.value
        val fullUrl = if (url.startsWith("www.", ignoreCase = true)) "https://$url" else url
        withLink(
            LinkAnnotation.Url(
                url = fullUrl,
                styles = TextLinkStyles(
                    style = SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline
                    )
                )
            )
        ) {
            append(url)
        }
        lastIndex = match.range.last + 1
    }
    if (lastIndex < text.length) {
        append(text.substring(lastIndex))
    }
}

@Composable
private fun TextBubble(
    message: ChatMessage,
    textStyle: TextStyle,
    textColor: Color,
    linkColor: Color,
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
    // 转成 sp 数值再做加法，避免 TextUnit 与 Float 混算
    val reserveSp = with(density) { reserveWidth.toSp().value }
    val reserveId = "bubble_time_reserve"

    // 表情 [.xxx] 渲染为内联 SVG 表情，网址保持可点击；末尾追加时间戳占位
    val (annotated, inlineContent) = rememberMessageAnnotatedString(
        text = message.content.text,
        linkColor = linkColor,
        reserveId = reserveId,
        reserveWidthSp = reserveSp
    )

    Box(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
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

            // LinkAnnotation.Url 在 Compose 1.7+ 内置点击即走 LocalUriHandler 打开浏览器，
            // 与 SelectionContainer 的长按选择共存。
            SelectionContainer {
                BasicText(
                    text = annotated,
                    style = textStyle.copy(color = textColor),
                    inlineContent = inlineContent
                )
            }

            // 云湖的按钮存在 content.buttons 里，本客户端不解析，只如实告知
            if (hasButtons(message.content.buttons)) {
                Text(
                    text = "（本消息带有按钮，本客户端暂不支持显示按钮）",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    ),
                    color = textColor.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 4.dp, end = 44.dp)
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
private fun ImageBubble(
    message: ChatMessage,
    shape: RoundedCornerShape,
    bubbleColor: Color,
    contentColor: Color,
    onImageClick: (String) -> Unit
) {
    val raw = message.content.imageUrl
    val url = remember(raw) { avatarImageUrl(raw, sizePx = 480) }
    val timeText = remember(message.sendTimestampMs) { formatBubbleTime(message.sendTimestampMs) }
    if (url != null) {
        Box {
            AsyncImage(
                model = url,
                contentDescription = "图片",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 210.dp)
                    .clip(shape)
                    .clickable { onImageClick(raw) }
            )
            // 图片消息的时间戳：右下角、半透明气泡底、24dp 圆角
            Text(
                text = timeText,
                style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp),
                color = contentColor.copy(alpha = 0.7f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(bubbleColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    } else {
        Text(
            text = "[图片]",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

/**
 * Markdown 富文本气泡：用 mikepenz multiplatform-markdown-renderer 渲染。
 * 颜色全部走参数派生（气泡正文色），深浅色、两种气泡风格都能自适应；
 * 字号压缩到气泡友好尺寸，避免默认 bodyLarge/display 撑破窄气泡。
 */
@Composable
private fun MarkdownBubble(
    text: String,
    textColor: Color,
    linkColor: Color,
    contentColor: Color
) {
    val bodyStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)
    val typography = markdownTypography(
        h1 = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold),
        h2 = TextStyle(fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold),
        h3 = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold),
        h4 = TextStyle(fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold),
        h5 = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
        h6 = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold),
        text = bodyStyle,
        paragraph = bodyStyle,
        bullet = bodyStyle,
        ordered = bodyStyle,
        list = bodyStyle,
        quote = bodyStyle.copy(fontStyle = FontStyle.Italic),
        code = bodyStyle.copy(fontFamily = FontFamily.Monospace),
        inlineCode = bodyStyle.copy(fontFamily = FontFamily.Monospace),
        table = bodyStyle.copy(fontSize = 13.sp),
        textLink = TextLinkStyles(
            style = SpanStyle(
                color = linkColor,
                textDecoration = TextDecoration.Underline
            )
        )
    )
    Markdown(
        content = text,
        colors = markdownColor(
            text = textColor,
            codeBackground = contentColor.copy(alpha = 0.10f),
            inlineCodeBackground = contentColor.copy(alpha = 0.10f),
            dividerColor = contentColor.copy(alpha = 0.25f),
            tableBackground = contentColor.copy(alpha = 0.04f)
        ),
        typography = typography,
        modifier = Modifier
            .wrapContentSize()
            .padding(horizontal = 11.dp, vertical = 8.dp)
    )
}

/** 暂不支持的消息：文件、HTML、视频、语音、表单等 */
@Composable
private fun UnsupportedBubble(contentColor: Color) {
    Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            tint = contentColor.copy(alpha = 0.7f),
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "抱歉，暂不支持渲染此消息",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = contentColor
        )
    }
}

// ------------------------------------------------------------
// 输入栏：无边框文本区 + 36dp 圆按钮
// ------------------------------------------------------------

@Composable
private fun ChatInputBar(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickImage: () -> Unit,
    onExpressionClick: () -> Unit,
    isUploading: Boolean,
    uploadProgress: Float,
    isLargeScreen: Boolean = false,
    hazeState: dev.chrisbanes.haze.HazeState
) {
    val colors = MaterialTheme.colorScheme
    val hasText = value.isNotEmpty()
    val glassBackdrop = LocalLiquidGlassBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current

    // 整体悬浮胶囊：glassControl 双库方案——开玻璃走 backdrop 折射，关玻璃走 haze 毛玻璃，
    // 采样源都是外部消息区，不会自引用。无论开关如何，输入框始终是玻璃材质。
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isLargeScreen) Modifier.widthIn(max = 900.dp) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .glassControl(
                shape = RoundedCornerShape(28.dp),
                liquidBackdrop = glassBackdrop,
                hazeState = hazeState,
                useGlassBar = glassEnabled,
                isInteractive = false
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        // 表情入口
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(onClick = onExpressionClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Face,
                contentDescription = "表情",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(23.dp)
            )
        }

        Spacer(Modifier.size(4.dp))

        // 输入框：外层胶囊已承载玻璃，这里只给一点透明底色区分层次
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp, max = 132.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainerHigh.copy(alpha = 0.4f)),
            contentAlignment = Alignment.CenterStart
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = colors.onSurface
                ),
                cursorBrush = SolidColor(colors.primary),
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.TopStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = "输入消息…",
                                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                                color = colors.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }

        Spacer(Modifier.size(4.dp))

        // 发送 / 图片按钮：未输入时弱化为图片入口，输入后高亮为发送
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (hasText) colors.primary else colors.surfaceContainerHigh)
                .clickable(enabled = hasText || !isUploading) {
                    if (hasText) onSend() else onPickImage()
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                hasText -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "发送",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(20.dp)
                )

                isUploading -> MorphLoadingIndicator(
                    color = colors.primary,
                    modifier = Modifier.size(24.dp)
                )

                else -> Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "发送图片",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------
// 加载 / 空态
// ------------------------------------------------------------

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
