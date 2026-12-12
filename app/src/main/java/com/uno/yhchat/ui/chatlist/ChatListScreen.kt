// ============================================================
// Uno — ChatListScreen.kt
// 最简单的会话列表：头像 + 名称 + 最后一条消息 + 时间 + 未读红点。
// 数据来自 POST /v1/conversation/list（Protobuf），不做分页、不做增量。
// ============================================================
package com.uno.yhchat.ui.chatlist

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.StickyItem
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.formatConversationTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    onSessionExpired: () -> Unit = {},
    onOpenChat: (Conversation) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ChatListViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: ChatListViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme

    // 置顶会话显示设置
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val showSticky by settings.showStickyConversationsFlow.collectAsState(initial = true)
    val stickyLayout by settings.stickyLayoutModeFlow.collectAsState(initial = "single_line")
    val stickyDisplay by settings.stickyDisplayModeFlow.collectAsState(initial = "no_name")
    val stickyAlign by settings.stickyAlignmentFlow.collectAsState(initial = "center")
    val stickyCollapse by settings.showStickyCollapseToggleFlow.collectAsState(initial = true)

    // Token 失效：清完本地凭证后回到登录页
    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            // 底部内边距交给外层 Scaffold（底部 Tab 栏），这里只避让状态栏与左右挖孔
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // ---------- 顶栏 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "消息",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Spacer(Modifier.weight(1f))
            // TODO: 搜索会话（功能待接入，先占位）
            IconButton(onClick = { /* 搜索 */ }) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "搜索",
                    tint = colors.onSurfaceVariant
                )
            }
            // TODO: 新建会话 / 扫一扫（功能待接入，先占位）
            IconButton(onClick = { /* 新建 */ }) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "新建",
                    tint = colors.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))

        // 下拉刷新失败：列表还在，顶部给一条提示，不打断浏览
        state.error?.let { message ->
            if (state.items.isNotEmpty()) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }

        val pullState = rememberPullToRefreshState()
        val refreshing = state.isLoading && state.items.isNotEmpty()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                // 复用 M3 的 IndicatorBox 处理拖拽位移/裁剪/阴影，圆角对齐内容卡片；
                // 内部用形状变换（morph）动画替代默认圆环，与全局加载动画一致。
                PullToRefreshDefaults.IndicatorBox(
                    state = pullState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    MorphLoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            // 骨架 → 内容不做硬切：淡出淡入，避免数据到达时画面"啪"地闪一下
            val phase = when {
                state.isLoading && state.items.isEmpty() -> ListPhase.Loading
                state.error != null && state.items.isEmpty() -> ListPhase.Error
                state.items.isEmpty() -> ListPhase.Empty
                else -> ListPhase.Content
            }
            val listState = rememberLazyListState()

            val motionConfig = LocalMotionConfig.current
            AnimatedContent(
                targetState = phase,
                transitionSpec = {
                    Motion.fadeThroughIn(motionConfig) togetherWith Motion.fadeThroughOut(motionConfig)
                },
                label = "chat-list-phase"
            ) { current ->
                when (current) {
                    ListPhase.Loading -> Box(modifier = Modifier.fillMaxSize())

                    ListPhase.Error -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 32.dp)
                        ) {
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                            TextButton(onClick = viewModel::refresh) {
                                Text("重试")
                            }
                        }
                    }

                    ListPhase.Empty -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "暂无会话",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                            TextButton(onClick = viewModel::refresh) {
                                Text("刷新")
                            }
                        }
                    }

                    ListPhase.Content -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // 置顶会话区：三种布局（单行横滑 / 平铺 / 列表），点击打开对应会话
                        if (showSticky && state.stickyItems.isNotEmpty()) {
                            item(key = "sticky-section") {
                                StickySection(
                                    items = state.stickyItems,
                                    layout = stickyLayout,
                                    display = stickyDisplay,
                                    alignment = stickyAlign,
                                    showCollapse = stickyCollapse,
                                    onOpen = { sticky ->
                                        onOpenChat(
                                            Conversation(
                                                chatId = sticky.chatId,
                                                chatType = sticky.chatType,
                                                name = sticky.chatName,
                                                avatarUrl = sticky.avatarUrl,
                                                isPinned = true
                                            )
                                        )
                                    }
                                )
                            }
                        }
                        items(state.items) { conversation ->
                            ConversationRow(
                                conversation = conversation,
                                onClick = { onOpenChat(conversation) }
                            )
                            HorizontalDivider(
                                color = colors.outlineVariant.copy(alpha = 0.4f),
                                modifier = Modifier.padding(start = 82.dp, end = 18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 列表的四种面貌，用来驱动淡入淡出，而不是直接 if/else 硬切 */
private enum class ListPhase { Loading, Error, Empty, Content }

@Composable
private fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Avatar(
            name = conversation.name,
            url = conversation.avatarUrl,
            unreadCount = conversation.unreadCount
        )

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.name.ifBlank { conversation.chatId },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatConversationTime(conversation.lastMessageTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(5.dp))

            Text(
                text = conversation.lastMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Avatar(
    name: String,
    url: String,
    unreadCount: Int
) {
    val colors = MaterialTheme.colorScheme

    Box(modifier = Modifier.size(52.dp)) {
        RemoteAvatar(
            url = url,
            size = 52.dp,
            contentDescription = name.takeIf { it.isNotBlank() }
        )

        // 未读角标：叠在头像右上角的正圆（固定边长 → CircleShape 裁出标准圆）
        if (unreadCount > 0) {
            val label = if (unreadCount > 99) "99+" else unreadCount.toString()
            // 两位数/99+ 用稍大的圆，保证数字居中放得下
            val badgeSize = if (label.length >= 2) 22.dp else 18.dp
            Surface(
                color = colors.error,
                contentColor = androidx.compose.ui.graphics.Color.White,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-2).dp)
                    .size(badgeSize)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        fontSize = if (label.length >= 2) 9.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = if (label.length >= 2) 9.sp else 10.sp
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------
// 置顶会话区：仿 MD3 的三种布局 + 显示内容 / 对齐 / 折叠
// ------------------------------------------------------------

@Composable
private fun StickySection(
    items: List<StickyItem>,
    layout: String,
    display: String,
    alignment: String,
    showCollapse: Boolean,
    onOpen: (StickyItem) -> Unit
) {
    when (layout) {
        "list" -> StickyListLayout(
            items = items,
            display = display,
            showCollapse = showCollapse,
            onOpen = onOpen
        )
        "grid" -> StickyGridLayout(
            items = items,
            display = display,
            alignment = alignment,
            onOpen = onOpen
        )
        else -> StickySingleLineLayout(
            items = items,
            display = display,
            onOpen = onOpen
        )
    }
}

/** 单行横滑：头像排成一行，可左右滑动 */
@Composable
private fun StickySingleLineLayout(
    items: List<StickyItem>,
    display: String,
    onOpen: (StickyItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(
            text = "置顶会话",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(items, key = { it.id }) { sticky ->
                StickyAvatarCard(sticky = sticky, display = display, onOpen = onOpen)
            }
        }
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

/** 平铺：FlowRow 自动换行，对齐方式由设置决定 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StickyGridLayout(
    items: List<StickyItem>,
    display: String,
    alignment: String,
    onOpen: (StickyItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val flowAlign = when (alignment) {
        "start" -> Alignment.Start
        "end" -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    Column {
        Text(
            text = "置顶会话",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, flowAlign),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { sticky ->
                StickyAvatarCard(sticky = sticky, display = display, onOpen = onOpen)
            }
        }
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

/** 列表展示：和普通会话一样的整行，可折叠/展开 */
@Composable
private fun StickyListLayout(
    items: List<StickyItem>,
    display: String,
    showCollapse: Boolean,
    onOpen: (StickyItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(true) }
    Column {
        if (showCollapse) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "置顶会话 (${items.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Text(
                text = "置顶会话",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }

        if (!showCollapse || expanded) {
            items.forEach { sticky ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(sticky) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(44.dp)) {
                        RemoteAvatar(
                            url = sticky.avatarUrl,
                            size = 44.dp,
                            contentDescription = sticky.chatName.takeIf { it.isNotBlank() }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sticky.chatName.ifBlank { sticky.chatId },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = colors.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = when (sticky.chatType) {
                                2 -> "群聊"
                                3 -> "机器人"
                                else -> "好友"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(
                    color = colors.outlineVariant.copy(alpha = 0.4f),
                    modifier = Modifier.padding(start = 74.dp, end = 18.dp)
                )
            }
        }
        HorizontalDivider(
            color = colors.outlineVariant.copy(alpha = 0.5f),
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }
}

/** 置顶卡片：单行/平铺复用。display 决定有无头像、有无名称 */
@Composable
private fun StickyAvatarCard(
    sticky: StickyItem,
    display: String,
    onOpen: (StickyItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    if (display == "no_avatar") {
        // 不显示头像：名称胶囊
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .clickable { onOpen(sticky) }
        ) {
            Text(
                text = sticky.chatName.ifBlank { sticky.chatId },
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(min = 56.dp, max = 120.dp)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
        return
    }

    val withName = display == "with_name"
    Column(
        modifier = Modifier
            .width(if (withName) 60.dp else 48.dp)
            .clickable { onOpen(sticky) }
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size(if (withName) 48.dp else 44.dp)) {
            RemoteAvatar(
                url = sticky.avatarUrl,
                size = if (withName) 48.dp else 44.dp,
                contentDescription = sticky.chatName.takeIf { it.isNotBlank() }
            )
        }
        if (withName) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = sticky.chatName.ifBlank { sticky.chatId },
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.sp,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
