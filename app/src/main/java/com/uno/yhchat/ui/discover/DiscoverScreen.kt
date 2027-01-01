// ============================================================
// Uno — DiscoverScreen.kt
// 发现页：机器人广场（轮播 + 机器人列表）、群聊推荐（分类 + 搜索）与表情广场（第三方目录）。
// 视觉沿用 MD3e 圆角卡片 + 语义色，交互参照 Murexide DiscoverScreen。
// ============================================================
package com.uno.yhchat.ui.discover

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.DiscoverBanner
import com.uno.yhchat.data.model.DiscoverBotItem
import com.uno.yhchat.data.model.DiscoverGroupItem
import com.uno.yhchat.ui.chat.StickerMarketPage
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.squircleShape
import com.uno.yhchat.ui.theme.pageBackgroundColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(
    onSessionExpired: () -> Unit = {},
    onOpenBotProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenGroupInfo: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenLakeside: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiscoverViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: DiscoverViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "发现",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "发现值得一试的机器人、群聊与表情包",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (onOpenLakeside != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClick = onOpenLakeside)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Waves,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "湖畔",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            DiscoverTabSwitcher(
                selected = state.tab,
                onSelect = viewModel::selectTab
            )
        }

        Spacer(Modifier.height(10.dp))

        when (state.tab) {
            DiscoverViewModel.TAB_BOTS -> BotsTab(
                state = state,
                onRefresh = viewModel::refreshBots,
                onBannerClick = { banner ->
                    if (banner.targetUrl.isNotBlank()) {
                        runCatching { uriHandler.openUri(banner.targetUrl) }
                    } else if (banner.targetId.isNotBlank()) {
                        onOpenBotProfile(banner.targetId, banner.title, banner.imageUrl)
                    }
                },
                onBotClick = { bot ->
                    if (bot.chatId.isNotBlank()) {
                        onOpenBotProfile(
                            bot.chatId,
                            bot.nickname.ifBlank { "机器人" },
                            bot.avatarUrl
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            DiscoverViewModel.TAB_GROUPS -> GroupsTab(
                state = state,
                onKeywordChange = viewModel::onKeywordChange,
                onClearKeyword = viewModel::clearKeyword,
                onSelectParent = viewModel::selectParent,
                onSelectCategory = viewModel::selectCategory,
                onRefresh = viewModel::refreshGroups,
                onGroupClick = { group ->
                    if (group.groupId.isNotBlank()) {
                        onOpenGroupInfo(
                            group.groupId,
                            group.name.ifBlank { "群聊" },
                            group.avatarUrl
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            DiscoverViewModel.TAB_STICKERS -> StickerMarketPage(
                toast = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
            )
        }
    }
}

@Composable
private fun DiscoverTabSwitcher(
    selected: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(20.dp))
            .background(colors.surfaceContainerHigh.copy(alpha = 0.55f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            DiscoverViewModel.TAB_BOTS to "机器人广场",
            DiscoverViewModel.TAB_GROUPS to "群聊推荐",
            DiscoverViewModel.TAB_STICKERS to "表情广场"
        ).forEach { (tab, label) ->
            val isSelected = selected == tab
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.primaryContainer else Color.Transparent,
                animationSpec = tween(180),
                label = "discover-tab-bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                animationSpec = tween(180),
                label = "discover-tab-fg"
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(squircleShape(16.dp))
                    .background(bg)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onSelect(tab) }
                    )
                    .padding(vertical = 10.dp, horizontal = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when (tab) {
                        DiscoverViewModel.TAB_BOTS -> Icons.Default.SmartToy
                        DiscoverViewModel.TAB_GROUPS -> Icons.Default.People
                        else -> Icons.Default.Storefront
                    },
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = fg,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BotsTab(
    state: DiscoverViewModel.UiState,
    onRefresh: () -> Unit,
    onBannerClick: (DiscoverBanner) -> Unit,
    onBotClick: (DiscoverBotItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val pullState = rememberPullToRefreshState()
    val refreshing = state.isRefreshingBots
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        state = pullState,
        modifier = modifier,
        indicator = {
            DiscoverRefreshIndicator(
                state = pullState,
                refreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        }
    ) {
        when {
            state.isLoadingBots && state.bots.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(30.dp))
            }

            state.botsError != null && state.bots.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Text(
                        text = state.botsError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = onRefresh) { Text("重试") }
                }
            }

            state.bots.isEmpty() && state.banners.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "暂无机器人推荐",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 4.dp,
                    bottom = 100.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.banners.isNotEmpty()) {
                    item(key = "banners") {
                        BannerPager(
                            banners = state.banners,
                            onBannerClick = onBannerClick
                        )
                    }
                }
                item(key = "bots-header") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "机器人广场",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "共 ${state.bots.size} 个",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                if (state.bots.isEmpty()) {
                    item(key = "bots-empty") {
                        Text(
                            text = "暂无机器人推荐",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                }
                items(state.bots, key = { "${it.chatId}:${it.nickname}" }) { bot ->
                    BotCard(bot = bot, onClick = { onBotClick(bot) })
                }
            }
        }
    }
}

@Composable
private fun BannerPager(
    banners: List<DiscoverBanner>,
    onBannerClick: (DiscoverBanner) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { banners.size })
    val scope = rememberCoroutineScope()

    // 多张轮播时自动轮播；用户手动拖动后依然按当前页继续
    if (banners.size > 1) {
        LaunchedEffect(banners.size) {
            while (true) {
                delay(4500)
                val next = (pagerState.currentPage + 1) % banners.size
                runCatching { pagerState.animateScrollToPage(next) }
            }
        }
    }

    Column {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(148.dp)
        ) { page ->
            val banner = banners[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(squircleShape(24.dp))
                    .background(colors.surfaceContainerHigh)
                    .clickable { onBannerClick(banner) }
            ) {
                if (banner.imageUrl.isNotBlank()) {
                    AsyncImage(
                        model = banner.imageUrl,
                        contentDescription = banner.title.takeIf { it.isNotBlank() },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    if (banner.title.isNotBlank()) {
                        Text(
                            text = banner.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (banner.introduction.isNotBlank()) {
                        Text(
                            text = banner.introduction,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        if (banners.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(banners.size) { index ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .size(width = if (active) 16.dp else 6.dp, height = 6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (active) colors.primary else colors.outlineVariant)
                    )
                }
            }
        }
    }
}

@Composable
private fun BotCard(
    bot: DiscoverBotItem,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(22.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                url = bot.avatarUrl,
                size = 52.dp,
                contentDescription = bot.nickname.takeIf { it.isNotBlank() }
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = bot.nickname.ifBlank { "机器人" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (bot.userCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${bot.userCount} 人使用",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                if (bot.introduction.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bot.introduction,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (bot.instructions.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bot.instructions,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupsTab(
    state: DiscoverViewModel.UiState,
    onKeywordChange: (String) -> Unit,
    onClearKeyword: () -> Unit,
    onSelectParent: (com.uno.yhchat.data.model.DiscoverGroupCategory?) -> Unit,
    onSelectCategory: (Int) -> Unit,
    onRefresh: () -> Unit,
    onGroupClick: (DiscoverGroupItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val pullState = rememberPullToRefreshState()
    val refreshing = state.isRefreshingGroups

    Column(modifier = modifier) {
        OutlinedTextField(
            value = state.keyword,
            onValueChange = onKeywordChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            placeholder = { Text("搜索群聊名称或简介") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = if (state.keyword.isNotEmpty()) {
                {
                    IconButton(onClick = onClearKeyword) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "清空搜索",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = squircleShape(18.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
        )

        if (state.categories.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "all") {
                    CategoryChip(
                        label = "全部",
                        selected = state.selectedParent == null && state.selectedCategoryId == 0,
                        onClick = { onSelectParent(null) }
                    )
                }
                items(state.categories, key = { it.id }) { category ->
                    CategoryChip(
                        label = category.name.ifBlank { "分类" },
                        selected = state.selectedParent?.id == category.id,
                        onClick = { onSelectParent(category) }
                    )
                }
            }
            val subCategories = state.selectedParent?.subItems.orEmpty()
            if (subCategories.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(subCategories, key = { it.id }) { sub ->
                        CategoryChip(
                            label = sub.name.ifBlank { "子分类" },
                            selected = state.selectedCategoryId == sub.id,
                            onClick = { onSelectCategory(sub.id) }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            indicator = {
                DiscoverRefreshIndicator(
                    state = pullState,
                    refreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) {
            when {
                state.isLoadingGroups && state.groups.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(30.dp))
                }

                state.groupsError != null && state.groups.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 32.dp)
                    ) {
                        Text(
                            text = state.groupsError,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = onRefresh) { Text("重试") }
                    }
                }

                state.groups.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (state.keyword.isBlank()) "暂无推荐群聊" else "没有找到相关群聊",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 18.dp,
                        end = 18.dp,
                        top = 2.dp,
                        bottom = 100.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "groups-header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "群聊推荐",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "共 ${state.groups.size} 个",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    items(state.groups, key = { it.groupId.ifBlank { it.id.toString() } }) { group ->
                        GroupCard(group = group, onClick = { onGroupClick(group) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer else colors.surfaceContainerHigh,
        animationSpec = tween(160),
        label = "discover-category-bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        animationSpec = tween(160),
        label = "discover-category-fg"
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = bg,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = fg,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun GroupCard(
    group: DiscoverGroupItem,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(22.dp)
    Surface(
        shape = shape,
        color = colors.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                url = group.avatarUrl,
                size = 52.dp,
                contentDescription = group.name.takeIf { it.isNotBlank() }
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = group.name.ifBlank { "群聊" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (group.headcount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${group.headcount} 人",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    }
                }
                if (group.introduction.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = group.introduction,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (group.category.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colors.secondaryContainer.copy(alpha = 0.75f)
                    ) {
                        Text(
                            text = group.category,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverRefreshIndicator(
    state: androidx.compose.material3.pulltorefresh.PullToRefreshState,
    refreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    PullToRefreshDefaults.IndicatorBox(
        state = state,
        isRefreshing = refreshing,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        containerColor = colors.surfaceContainerHigh
    ) {
        AppLoadingIndicator(
            modifier = Modifier.size(28.dp),
            color = colors.primary
        )
    }
}
