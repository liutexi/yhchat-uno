// ============================================================
// Uno — ChatListScreen.kt
// 最简单的会话列表：头像 + 名称 + 最后一条消息 + 时间 + 未读红点。
// 数据来自 POST /v1/conversation/list（Protobuf），不做分页、不做增量。
// ============================================================
package com.uno.yhchat.ui.chatlist

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.SkeletonBar
import com.uno.yhchat.ui.common.SkeletonCircle
import com.uno.yhchat.ui.common.formatConversationTime
import com.uno.yhchat.ui.common.avatarImageUrl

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

        PullToRefreshBox(
            isRefreshing = state.isLoading && state.items.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
        when {
            state.isLoading && state.items.isEmpty() -> ConversationSkeletonList()

            state.error != null && state.items.isEmpty() -> Box(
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

            state.items.isEmpty() -> Box(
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

            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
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
    val model = remember(url) { avatarImageUrl(url) }

    val painter = rememberAsyncImagePainter(model = model)

    Box(modifier = Modifier.size(52.dp)) {
        // 加载中显示骨架圆，成功后换成图片；无头像/加载失败则是纯灰圆
        when (painter.state) {
            is AsyncImagePainter.State.Success -> Image(
                painter = painter,
                contentDescription = name.takeIf { it.isNotBlank() },
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
            )

            is AsyncImagePainter.State.Loading -> SkeletonCircle(size = 52.dp)

            else -> Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHighest)
            )
        }

        // 未读角标：叠在头像右上角
        if (unreadCount > 0) {
            Surface(
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-2).dp)
            ) {
                Text(
                    text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }
        }
    }
}

/**
 * 首屏加载骨架：结构与真实会话行一致（头像 + 两行文字 + 时间），
 * 这样数据回来时不会发生高度跳变。
 */
@Composable
private fun ConversationSkeletonList() {
    Column(modifier = Modifier.fillMaxSize()) {
        repeat(8) { index ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                SkeletonCircle(size = 52.dp)

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SkeletonBar(width = 88.dp, height = 14.dp)
                        Spacer(Modifier.weight(1f))
                        SkeletonBar(width = 34.dp, height = 10.dp)
                    }
                    Spacer(Modifier.height(9.dp))
                    // 每条预览宽度错开一点，避免整列看起来像表格
                    SkeletonBar(
                        width = (148 + (index * 31) % 78).dp,
                        height = 11.dp
                    )
                }
            }
        }
    }
}
