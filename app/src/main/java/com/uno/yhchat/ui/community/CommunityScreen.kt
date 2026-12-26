// ============================================================
// Uno — CommunityScreen.kt
// 社区：推荐 / 最新文章列表（MD3e 风格）。
// 下拉刷新、滚动到底加载更多，点击文章进详情页。
// ============================================================
package com.uno.yhchat.ui.community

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    onSessionExpired: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CommunityViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: CommunityViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            // 避让状态栏与左右挖孔，标题不被系统栏遮挡
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // 标题
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Text(
                text = "社区",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = colors.onBackground
            )
            Text(
                text = "发现云湖的精彩文章",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        // 推荐 / 最新 Tab
        TabRow(
            selectedTabIndex = state.tab,
            containerColor = pageBackgroundColor(),
            contentColor = colors.primary
        ) {
            Tab(
                selected = state.tab == CommunityViewModel.TAB_RECOMMEND,
                onClick = { viewModel.switchTab(CommunityViewModel.TAB_RECOMMEND) },
                text = { Text("推荐") }
            )
            Tab(
                selected = state.tab == CommunityViewModel.TAB_LATEST,
                onClick = { viewModel.switchTab(CommunityViewModel.TAB_LATEST) },
                text = { Text("最新") }
            )
        }

        val pullState = rememberPullToRefreshState()
        val listState = rememberLazyListState()
        // 滚动到底加载更多
        LaunchedEffect(state.posts.size) {
            val info = listState.layoutInfo
            if (state.hasMore && !state.isLoadingMore && state.posts.isNotEmpty()) {
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (last >= state.posts.size - 3) viewModel.loadMore()
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isLoading && state.posts.isNotEmpty(),
            onRefresh = viewModel::refresh,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.IndicatorBox(
                    state = pullState,
                    isRefreshing = state.isLoading && state.posts.isNotEmpty(),
                    modifier = Modifier.align(Alignment.TopCenter),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    containerColor = colors.surfaceContainerHigh
                ) {
                    AppLoadingIndicator(modifier = Modifier.size(28.dp), color = colors.primary)
                }
            }
        ) {
            when {
                state.isLoading && state.posts.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(modifier = Modifier.size(44.dp), color = colors.primary)
                    }
                }

                state.error != null && state.posts.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.error ?: "加载失败",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.error
                            )
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = viewModel::refresh) { Text("重试") }
                        }
                    }
                }

                state.posts.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text("暂无文章", color = colors.onSurfaceVariant)
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)
                    ) {
                        itemsIndexed(state.posts, key = { _, post -> post.id }) { index, post ->
                            PostCard(post = post, onClick = { onOpenPost(post.id) })
                            if (index < state.posts.lastIndex) {
                                HorizontalDivider(
                                    color = colors.outlineVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                        item {
                            if (state.isLoadingMore) {
                                Box(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    Alignment.Center
                                ) {
                                    AppLoadingIndicator(modifier = Modifier.size(24.dp), color = colors.primary)
                                }
                            } else if (!state.hasMore) {
                                Text(
                                    "没有更多了",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostCard(post: PostItem, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val liked = post.isLiked == 1
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        color = colors.surfaceContainerLow,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 作者行
            Row(verticalAlignment = Alignment.CenterVertically) {
                RemoteAvatar(url = post.senderAvatar, size = 36.dp, contentDescription = post.senderNickname)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.senderNickname.ifBlank { "匿名作者" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (post.isVip == 1) {
                            Spacer(Modifier.width(6.dp))
                            Surface(color = colors.tertiaryContainer, shape = CircleShape) {
                                Text(
                                    "VIP", style = MaterialTheme.typography.labelSmall,
                                    color = colors.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = post.createTimeText.ifBlank { formatPostTime(post.createTime) },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (post.contentType == 2) {
                    Surface(color = colors.primaryContainer, shape = CircleShape) {
                        Text(
                            "MD", style = MaterialTheme.typography.labelSmall,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            // 标题
            Text(
                text = post.title.ifBlank { "(无标题)" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (post.content.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = post.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            // 统计胶囊
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = colors.surfaceContainerHigh, shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Favorite, null,
                            tint = if (liked) colors.error else colors.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${post.likeNum}", style = MaterialTheme.typography.labelSmall,
                            color = if (liked) colors.error else colors.onSurfaceVariant)
                    }
                }
                Surface(color = colors.surfaceContainerHigh, shape = CircleShape) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Forum, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${post.commentNum}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private fun formatPostTime(seconds: Long): String {
    if (seconds <= 0) return ""
    val s = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    return s.format(java.util.Date(seconds * 1000))
}
