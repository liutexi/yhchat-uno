// ============================================================
// Uno — CommunityScreen.kt
// 社区：推荐 / 最新文章列表（MD3e 风格）。
// 下拉刷新、滚动到底加载更多，点击文章进详情页。
// ============================================================
package com.uno.yhchat.ui.community

import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.materialOutline
import com.uno.yhchat.ui.theme.materialSource
import com.kyant.shapes.Capsule
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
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
import com.uno.yhchat.data.model.BaItem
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
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    var tripleAnimToken by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var showTripleAnim by remember { androidx.compose.runtime.mutableStateOf(false) }
    val tripleAlpha by animateFloatAsState(
        targetValue = if (showTripleAnim) 1f else 0f,
        animationSpec = tween(220),
        label = "triple_anim_alpha"
    )

    LaunchedEffect(tripleAnimToken) {
        if (tripleAnimToken > 0) {
            showTripleAnim = true
            delay(2200)
            showTripleAnim = false
        }
    }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .materialSource(hazeState)
    ) {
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
            val showBoards = state.openBoard == null &&
                (state.tab == CommunityViewModel.TAB_BOARDS || state.tab == CommunityViewModel.TAB_FOLLOWING)
            val showMine = state.openBoard == null && state.tab == CommunityViewModel.TAB_MINE
            val isEmpty = if (showBoards) state.boards.isEmpty()
            else if (showMine) state.mine.createdBoards.isEmpty() &&
                state.mine.collectedPosts.isEmpty() && state.mine.drafts.isEmpty()
            else state.posts.isEmpty()
            when {
                state.isLoading && isEmpty -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(modifier = Modifier.size(44.dp), color = colors.primary)
                    }
                }

                state.error != null && isEmpty -> {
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

                showBoards && state.boards.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text(
                            if (state.tab == CommunityViewModel.TAB_FOLLOWING) "还没有关注的板块" else "暂无板块",
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                showBoards -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 70.dp, bottom = 10.dp)
                    ) {
                        items(state.boards, key = { it.id }) { board ->
                            BoardCard(
                                board = board,
                                onClick = { viewModel.openBoard(board) },
                                onFollowClick = { viewModel.toggleFollow(board) }
                            )
                        }
                    }
                }

                showMine -> {
                    MineContent(
                        mine = state.mine,
                        hazeState = hazeState,
                        onOpenBoard = viewModel::openBoard,
                        onOpenPost = onOpenPost,
                        onFollowBoard = viewModel::toggleFollow,
                        onLikePost = viewModel::togglePostLike,
                        onTriplePost = { post ->
                            viewModel.triplePost(post)
                            tripleAnimToken++
                        }
                    )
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
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 70.dp, bottom = 10.dp)
                    ) {
                        if (state.openBoard != null) {
                            item(key = "board_header") {
                                BoardHeader(
                                    board = state.openBoard!!,
                                    onFollowClick = { viewModel.toggleFollow(state.openBoard!!) }
                                )
                            }
                        }
                        items(state.posts, key = { post -> post.id }) { post ->
                            PostCard(
                                post = post,
                                onClick = { onOpenPost(post.id) },
                                onLikeClick = { viewModel.togglePostLike(post) },
                                onTripleLike = {
                                    viewModel.triplePost(post)
                                    tripleAnimToken++
                                }
                            )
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

    if (state.openBoard != null) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(60.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable { viewModel.closeBoard() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    } else {
        CommunityTabBar(
            selected = state.tab,
            onSelect = { viewModel.switchTab(it) },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
    if (tripleAnimToken > 0 && tripleAlpha > 0.01f) {
        AsyncImage(
            model = com.uno.yhchat.R.raw.coin22_triple,
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 104.dp)
                .size(width = 100.dp, height = 138.dp)
                .graphicsLayer { alpha = tripleAlpha }
        )
    }
    }
}

@Composable
private fun CommunityTabBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    PillTabRow(
        labels = listOf("推荐", "最新", "板块", "关注", "我的"),
        selected = selected,
        onSelect = onSelect,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).then(modifier)
    )
}

@Composable
private fun PillTabRow(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isLightTheme = colors.background.luminance() > 0.5f
    val containerColor = if (isLightTheme) {
        Color(0xFFFAFAFA).copy(alpha = 0.72f)
    } else {
        Color(0xFF121212).copy(alpha = 0.72f)
    }
    val markerColor = if (isLightTheme) {
        Color.Black.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.10f)
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(Capsule())
            .background(containerColor)
            .materialOutline(Capsule()),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = LocalDensity.current
        val tabWidthPx = constraints.maxWidth.toFloat() / labels.size.coerceAtLeast(1)
        val markerWidth = with(density) {
            (tabWidthPx - 8.dp.toPx()).coerceAtLeast(0f).toDp()
        }
        val markerOffset by animateDpAsState(
            targetValue = with(density) { (selected * tabWidthPx + 4.dp.toPx()).toDp() },
            animationSpec = spring(dampingRatio = 1f, stiffness = 340f),
            label = "pill_tab_indicator"
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = markerOffset)
                .width(markerWidth)
                .height(44.dp)
                .clip(Capsule())
                .background(markerColor)
        )
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                val active = selected == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(Capsule())
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (active) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MineContent(
    mine: CommunityViewModel.MineData,
    hazeState: HazeState,
    onOpenBoard: (BaItem) -> Unit,
    onOpenPost: (Long) -> Unit,
    onFollowBoard: (BaItem) -> Unit,
    onLikePost: (PostItem) -> Unit,
    onTriplePost: (PostItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    var subTab by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val subLabels = listOf("我创建的板块", "收藏的文章", "文章草稿")

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(Modifier.height(60.dp))
        PillTabRow(
            labels = subLabels,
            selected = subTab,
            onSelect = { subTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .materialSource(hazeState)
        ) {
        val emptyText = when (subTab) {
            0 -> "还没有创建的板块"
            1 -> "还没有收藏的文章"
            else -> "还没有草稿"
        }
        val isEmpty = when (subTab) {
            0 -> mine.createdBoards.isEmpty()
            1 -> mine.collectedPosts.isEmpty()
            else -> mine.drafts.isEmpty()
        }
        if (isEmpty) {
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text(emptyText, color = colors.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp)
            ) {
                when (subTab) {
                    0 -> items(mine.createdBoards, key = { "cb-${it.id}" }) { board ->
                        BoardCard(
                            board = board,
                            onClick = { onOpenBoard(board) },
                            onFollowClick = { onFollowBoard(board) }
                        )
                    }
                    1 -> items(mine.collectedPosts, key = { "cp-${it.id}" }) { post ->
                        PostCard(
                            post = post,
                            onClick = { onOpenPost(post.id) },
                            onLikeClick = { onLikePost(post) },
                            onTripleLike = { onTriplePost(post) }
                        )
                    }
                    else -> items(mine.drafts, key = { "d-${it.id}" }) { draft ->
                        DraftCard(draft = draft)
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun DraftCard(draft: com.uno.yhchat.data.model.PostDraft) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = colors.tertiaryContainer, shape = CircleShape) {
                    Text(
                        "草稿",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (draft.baName.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(draft.baName, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = draft.title.ifBlank { "(无标题)" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (draft.content.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = draft.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FollowPill(followed: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = if (followed) colors.surfaceContainerHigh else colors.primaryContainer,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = if (followed) "已关注" else "关注",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = if (followed) colors.onSurfaceVariant else colors.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun BoardHeader(board: BaItem, onFollowClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(url = board.avatar, size = 60.dp, contentDescription = board.name)
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = board.name.ifBlank { "板块" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${board.memberNum} 关注 · ${board.postNum} 文章",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            FollowPill(
                followed = board.isFollowed == 1,
                onClick = onFollowClick
            )
        }
    }
}

@Composable
private fun BoardCard(
    board: BaItem,
    onClick: () -> Unit,
    onFollowClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(url = board.avatar, size = 52.dp, contentDescription = board.name)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = board.name.ifBlank { "板块" },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${board.memberNum} 关注 · ${board.postNum} 文章",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            FollowPill(followed = board.isFollowed == 1, onClick = onFollowClick)
        }
    }
}

@Composable
private fun PostCard(
    post: PostItem,
    onClick: () -> Unit,
    onLikeClick: () -> Unit,
    onTripleLike: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val liked = post.isLiked == 1
    val collected = post.isCollected == 1
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick),
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RemoteAvatar(url = post.senderAvatar, size = 36.dp, contentDescription = post.senderNickname)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.senderNickname.ifBlank { "匿名作者" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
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
                val typeLabel = if (post.contentType == 2) "MD" else "文本"
                Surface(
                    color = colors.surfaceContainerHigh,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        typeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (post.contentType == 2) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = post.title.ifBlank { "(无标题)" },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (post.content.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = cleanPostExcerpt(post.content),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .then(
                            if (onTripleLike != null) {
                                Modifier.combinedClickable(onClick = onLikeClick, onLongClick = onTripleLike)
                            } else {
                                Modifier.clickable(onClick = onLikeClick)
                            }
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        null,
                        tint = if (liked) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${post.likeNum}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (liked) colors.primary else colors.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.AutoMirrored.Filled.Comment,
                        null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("${post.commentNum}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Star,
                        null,
                        tint = if (collected) colors.primary else colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "${post.collectNum}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (collected) colors.primary else colors.onSurfaceVariant
                    )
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

private fun cleanPostExcerpt(raw: String): String = raw
    .lines()
    .map { line ->
        line.replace(Regex("""^\s{0,3}(#{1,6}|>|[-*+])\s+"""), "")
            .replace(Regex("""\*\*|__|`"""), "")
            .trim()
    }
    .filter { it.isNotBlank() }
    .joinToString(" ")
