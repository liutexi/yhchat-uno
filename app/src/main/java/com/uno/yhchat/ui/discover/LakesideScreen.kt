// ============================================================
// Uno — LakesideScreen.kt
// 湖畔页：栏目切换、搜索、卡片流与卡片详情，参照云湖 1.6.41 湖畔接口。
// ============================================================
package com.uno.yhchat.ui.discover

import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.UnoBarBackButton

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.LakesideCard
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.squircleShape
import com.uno.yhchat.ui.theme.pageBackgroundColor
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.rememberMochiNavigator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LakesideScreen(
    onSessionExpired: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onOpenGroupInfo: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenDiscover: (() -> Unit)? = null,
    onDetailVisibleChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LakesideViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: LakesideViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val listState = rememberLazyStaggeredGridState()

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }
    LaunchedEffect(
        listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index,
        state.cards.size,
        state.nextCursor
    ) {
        val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (last >= state.cards.size - 3 && state.nextCursor.isNotBlank()) {
            viewModel.loadMore()
        }
    }

    val nav = rememberMochiNavigator("lakeside")
    // 详情页抬升时通知外层隐藏底部 Tab，返回或离开湖畔时恢复
    val detailVisible = nav.canPop
    LaunchedEffect(detailVisible) { onDetailVisibleChange(detailVisible) }
    DisposableEffect(Unit) { onDispose { onDetailVisibleChange(false) } }
    androidx.activity.compose.BackHandler(enabled = nav.canPop) {
        nav.pop()
        viewModel.dismissDetail()
    }

    MochiNavHost(
        navigator = nav,
        pageTransition = { target -> if (target.startsWith("lakeside/detail/")) MochiPageTransition.MochiCardLift else null },
        modifier = modifier.fillMaxSize()
    ) { route ->
        if (route == "lakeside") {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 12.dp)
                .padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "湖畔",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "发现群聊、作品与产品",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            if (onOpenDiscover != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.surfaceContainerHigh)
                        .clickable(onClick = onOpenDiscover)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "发现",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            LakesideTabSwitcher(selected = state.tab, onSelect = viewModel::selectTab)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = state.keyword,
                onValueChange = viewModel::onKeywordChange,
                placeholder = {
                    Text("搜索湖畔卡片", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null,
                        modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                },
                trailingIcon = {
                    if (state.keyword.isNotEmpty()) {
                        IconButton(onClick = viewModel::clearKeyword) {
                            Icon(Icons.Default.Close, contentDescription = "清空搜索",
                                modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.height(10.dp))

        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            state = pullState,
            isRefreshing = state.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize()
        ) {
            when {
                state.isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AppLoadingIndicator(modifier = Modifier.size(32.dp))
                    }
                }

                state.error != null && state.cards.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.error ?: "加载失败",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = viewModel::refresh) { Text("重试") }
                        }
                    }
                }

                state.cards.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (state.keyword.isBlank()) "暂无湖畔内容" else "没有找到相关卡片",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    val entrance = rememberLakesideEntrance()
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(minSize = 144.dp),
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 12.dp, end = 12.dp, top = 4.dp, bottom = 100.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalItemSpacing = 12.dp
                    ) {
                        itemsIndexed(state.cards, key = { index, card ->
                            card.id.ifBlank { "lakeside-$index" }
                        }) { index, card ->
                            val sourceKey = "lakeside-card-${card.id}"
                            LakesideFeedCard(
                                card = card,
                                modifier = Modifier
                                    .lakesideEntrance(entrance, index)
                                    .mochiNavSource(
                                        key = sourceKey,
                                        cornerRadius = 28.dp,
                                        color = colors.surfaceContainerLow
                                    ),
                                onClick = {
                                    viewModel.openDetail(card.id)
                                    nav.push("lakeside/detail/${card.id}", from = sourceKey)
                                }
                            )
                        }
                        if (state.isLoadingMore || state.nextCursor.isNotBlank() || state.error != null) {
                            item(key = "lakeside-more") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        state.isLoadingMore -> {
                                            AppLoadingIndicator(modifier = Modifier.size(24.dp))
                                        }
                                        state.error != null -> {
                                            TextButton(onClick = viewModel::refresh) { Text("加载失败，点此重试") }
                                        }
                                        else -> {
                                            TextButton(onClick = viewModel::loadMore) { Text("加载更多") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        } else {
            // 卡片抬升后的详情页：整页由源卡片 morph 展开，返回时收回到原卡片
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(pageBackgroundColor())
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(start = 4.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UnoBarBackButton(
                            onBack = {
                                nav.pop()
                                viewModel.dismissDetail()
                            },
                            navId = "uno.lakeside.detail.back"
                        )
                    }
                    val card = state.detailCard
                    if (card == null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator(modifier = Modifier.size(28.dp))
                        }
                    } else {
                        LakesideDetailSheet(
                            card = card,
                            onOpenPost = { id ->
                                nav.pop()
                                viewModel.dismissDetail()
                                onOpenPost(id)
                            },
                            onOpenGroup = { chatId, nickname, avatar ->
                                nav.pop()
                                viewModel.dismissDetail()
                                onOpenGroupInfo(chatId, nickname, avatar)
                            },
                            onOpenUrl = { url ->
                                nav.pop()
                                viewModel.dismissDetail()
                                runCatching { uriHandler.openUri(url) }.onFailure {
                                    UnoToast.show("无法打开链接")
                                }
                            },
                            onUnavailable = {
                                UnoToast.show("原内容暂不可用")
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LakesideTabSwitcher(selected: Int, onSelect: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(20.dp))
            .background(colors.surfaceContainerHigh.copy(alpha = 0.55f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LakesideViewModel.TAB_LABELS.forEachIndexed { index, label ->
            val isSelected = selected == index
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.primaryContainer else Color.Transparent,
                animationSpec = tween(180),
                label = "lakeside-tab-bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                animationSpec = tween(180),
                label = "lakeside-tab-fg"
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                modifier = Modifier
                    .weight(1f)
                    .clip(squircleShape(16.dp))
                    .background(bg)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                    .padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun LakesideFeedCard(
    card: LakesideCard,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val title = cardTitle(card)
    val summary = lakesideSummary(card)
    val countLabel = lakesideCountLabel(card)
    val (banner, icon, paletteUrl) = rememberLakesideArtwork(card)
    val foreground = colors.onSurface
    val mutedForeground = foreground.copy(alpha = 0.86f)

    ElevatedCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = squircleShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = colors.surfaceContainerLow,
            contentColor = foreground
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = 1.dp,
            pressedElevation = 3.dp
        )
    ) {
        Column {
            if (banner != null) {
                AsyncImage(
                    model = banner,
                    contentDescription = "$title 封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .lakesideGradient(paletteUrl)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LakesideIconAndTitle(icon = icon, title = title, foreground = foreground)
                LakesideTypeAndCount(
                    type = card.type,
                    countLabel = countLabel,
                    foreground = foreground,
                    mutedForeground = mutedForeground
                )
                if (summary != null) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedForeground,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = card.publisher?.nickname?.takeIf(String::isNotBlank)
                        ?: card.source?.senderNickname?.takeIf(String::isNotBlank)
                        ?: "湖畔用户",
                    style = MaterialTheme.typography.labelMedium,
                    color = mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LakesideDetailSheet(
    card: LakesideCard,
    onOpenPost: (Long) -> Unit,
    onOpenGroup: (String, String, String) -> Unit,
    onOpenUrl: (String) -> Unit,
    onUnavailable: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val title = cardTitle(card)
    val description = card.content?.description.orEmpty()
        .ifBlank { card.content?.introduction.orEmpty() }
        .ifBlank { lakesideSummary(card).orEmpty() }
    val artwork = rememberLakesideArtwork(card)
    val cover = artwork.cover.orEmpty()
    val url = card.content?.url.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = lakesideTypeLabel(card.type),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary
            )
            if (card.mine) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "我发布的",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface
        )
        val author = card.publisher?.nickname.orEmpty()
        val time = lakesideTime(card.publishTimeSeconds)
        if (author.isNotBlank() || time.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = listOf(author, time).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        if (cover.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(squircleShape(20.dp))
            )
        }
        if (description.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface
            )
        }
        val groupName = card.group?.nickname.orEmpty()
        val boardName = card.board?.name.orEmpty()
        val tags = listOfNotNull(
            groupName.takeIf { it.isNotBlank() }?.let { "群聊 · $it" },
            boardName.takeIf { it.isNotBlank() }?.let { "板块 · $it" }
        )
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(
                onClick = {
                    when (card.type) {
                        1 -> {
                            val chatId = card.source?.chatId.orEmpty()
                                .ifBlank { card.sourceIdText }
                            val nickname = card.source?.nickname.orEmpty()
                                .ifBlank { card.group?.nickname.orEmpty() }
                            if (chatId.isNotBlank()) onOpenGroup(chatId, nickname, card.source?.avatarUrl.orEmpty())
                            else onUnavailable()
                        }
                        3 -> {
                            val id = card.source?.idText?.toLongOrNull()
                                ?: card.sourceIdText.toLongOrNull()
                            if (id != null) onOpenPost(id) else onUnavailable()
                        }
                        2 -> onUnavailable()
                        4 -> {
                            if (url.isNotBlank()) onOpenUrl(url) else onUnavailable()
                        }
                        else -> onUnavailable()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    when (card.type) {
                        1 -> "查看群聊"
                        2 -> "查看板块"
                        3 -> "查看文章"
                        4 -> "打开产品链接"
                        else -> "查看详情"
                    }
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun lakesideTime(seconds: Long): String {
    if (seconds <= 0L) return ""
    val ms = if (seconds < 10_000_000_000L) seconds * 1000L else seconds
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}
