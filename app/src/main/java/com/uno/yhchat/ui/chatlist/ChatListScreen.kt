// ============================================================
// Uno — ChatListScreen.kt
// 最简单的会话列表：头像 + 名称 + 最后一条消息 + 时间 + 未读红点。
// 数据来自 POST /v1/conversation/list（Protobuf），不做分页、不做增量。
// ============================================================
package com.uno.yhchat.ui.chatlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.requiredHeight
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ContentCopy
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.StickyItem
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.CertificationBadge
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.UnoPopupMenuList
import com.uno.yhchat.ui.common.UnoMochiContextMenu
import com.uno.yhchat.ui.common.ConversationRecentPreviewPlatter
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.unoMochiPopoverColors
import com.uno.yhchat.ui.common.formatConversationTime
import com.uno.yhchat.ui.common.UnoMetaballLink
import com.uno.yhchat.ui.common.rememberUnoBounds
import com.uno.yhchat.ui.common.unoTrackBounds
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.chrisbanes.haze.rememberHazeState
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPopoverBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    onSessionExpired: () -> Unit = {},
    onOpenChat: (Conversation) -> Unit = {},
    onAddConversation: () -> Unit = {},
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
    val liquidGlassEnabled = LocalLiquidGlassEnabled.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val topBarBackdrop = if (liquidGlassEnabled) {
        rememberLayerBackdrop { drawRect(colors.background); drawContent() }
    } else null

    // 置顶会话显示设置
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val showSticky by settings.showStickyConversationsFlow.collectAsState(initial = true)
    val stickyLayout by settings.stickyLayoutModeFlow.collectAsState(initial = "single_line")
    val stickyDisplay by settings.stickyDisplayModeFlow.collectAsState(initial = "no_name")
    val stickyAlign by settings.stickyAlignmentFlow.collectAsState(initial = "center")
    val stickyCollapse by settings.showStickyCollapseToggleFlow.collectAsState(initial = true)

    // ---------- 会话搜索 ----------
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    val searchReveal = remember { Animatable(if (isSearchActive) 1f else 0f) }
    val searchFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // 展开/收起：先动画到位再请求焦点，避免键盘抢在搜索框长出前弹出
    LaunchedEffect(isSearchActive) {
        if (isSearchActive) {
            searchReveal.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium))
            runCatching { searchFocusRequester.requestFocus() }
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
            searchReveal.animateTo(0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    // 搜索时本地过滤：会话名 / 最后一条消息 / 会话 ID
    val filteredItems = remember(state.items, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) state.items
        else state.items.filter {
            it.name.contains(q, ignoreCase = true) ||
                    it.lastMessage.contains(q, ignoreCase = true) ||
                    it.chatId.contains(q, ignoreCase = true)
        }
    }
    fun closeSearch() {
        searchQuery = ""
        isSearchActive = false
        focusManager.clearFocus()
    }
    BackHandler(enabled = isSearchActive) {
        if (searchQuery.isNotEmpty()) searchQuery = "" else closeSearch()
    }

    // Token 失效：清完本地凭证后回到登录页
    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    // 状态栏与左右挖孔只在外层 Box 消费一次；列表、悬浮顶栏、搜索栏共享同一坐标系，
    // 避免多处 windowInsetsPadding 重复消费导致首次进入时首项与顶栏重叠。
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
            .then(if (topBarBackdrop != null) Modifier.layerBackdrop(topBarBackdrop) else Modifier)
    ) {
        // 顶栏高度显式占位：悬浮标题/按钮与列表首项严格分离，
        // 不再依赖 contentPadding 与 insets 的推算，避免首次进入时置顶头像压到标题上。
        Spacer(Modifier.height(if (isSearchActive) 72.dp else 60.dp))

        // 内容直接延伸到顶部，搜索框使用悬浮覆盖层。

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
                    AppLoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        ) {
            // 骨架 → 内容不做硬切：淡出淡入，避免数据到达时画面"啪"地闪一下
            val phase = when {
                isSearchActive -> ListPhase.Search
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

                    ListPhase.Search -> if (filteredItems.isEmpty()) {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Text(
                                if (searchQuery.isBlank()) "输入关键词搜索会话" else "没有找到相关会话",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            // 顶部留白已由顶栏占位 Spacer 提供，底部为悬浮底栏让位
                            contentPadding = PaddingValues(top = 0.dp, bottom = 88.dp)
                        ) {
                            items(filteredItems, key = { it.chatId }) { conversation ->
                                ConversationRow(
                                    conversation = conversation,
                                    onClick = {
                                        closeSearch()
                                        onOpenChat(conversation)
                                    }
                                )
                                HorizontalDivider(
                                    color = colors.outlineVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(start = 82.dp, end = 18.dp)
                                )
                            }
                        }
                    }

                    ListPhase.Content -> LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        // 顶部留白已由顶栏占位 Spacer 提供，底部为悬浮底栏让位
                        contentPadding = PaddingValues(top = 0.dp, bottom = 88.dp)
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
                                                isPinned = true,
                                                certificationLevel = sticky.certificationLevel
                                            )
                                        )
                                    },
                                    onTop = viewModel::topSticky,
                                    onUnpin = viewModel::unpinSticky
                                )
                            }
                        }
                        items(state.items, key = { it.chatId }) { conversation ->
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

    // 顶部只保留搜索玻璃按钮；添加会话移到右下角液态玻璃悬浮按钮，避免重复入口。
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 8.dp)
            .zIndex(5f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSearchActive) {
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                text = "YhchatUno",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
        }
        val searchBounds = rememberUnoBounds()
        val addBounds = rememberUnoBounds()
        Box(modifier = Modifier.size(96.dp)) {
            // 搜索与加号之间的液态融球颈部
            UnoMetaballLink(
                primary = searchBounds.value,
                secondary = addBounds.value,
                progress = 1f,
                color = colors.surfaceContainer.copy(alpha = 0.84f),
                modifier = Modifier.matchParentSize(),
                fuse = 18.dp,
                restGap = 40.dp,
                primaryCorner = 22.dp,
                secondaryCorner = 22.dp
            )
            Row(
                modifier = Modifier.matchParentSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .unoTrackBounds(searchBounds)
                        .glassControl(
                            shape = CircleShape,
                            liquidBackdrop = topBarBackdrop,
                            hazeState = hazeState,
                            useGlassBar = liquidGlassEnabled,
                            isInteractive = true,
                            surfaceAlpha = 0.42f
                        )
                        .clickable(enabled = !isSearchActive) { isSearchActive = true },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Search, contentDescription = "搜索", tint = colors.onSurface) }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .unoTrackBounds(addBounds)
                        .glassControl(
                            shape = CircleShape,
                            liquidBackdrop = topBarBackdrop,
                            hazeState = hazeState,
                            useGlassBar = liquidGlassEnabled,
                            isInteractive = true,
                            surfaceAlpha = 0.42f
                        )
                        .clickable { onAddConversation() },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Add, contentDescription = "添加会话", tint = colors.onSurface) }
            }
        }
    }
    if (isSearchActive) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp, start = 16.dp, end = 112.dp)
                .zIndex(6f)
        ) {
            ConversationSearchBar(
                reveal = searchReveal, query = searchQuery,
                onQueryChange = { searchQuery = it }, onClose = { closeSearch() },
                onClear = { searchQuery = "" }, focusRequester = searchFocusRequester, enabled = true
            )
        }
    }
    }
}

/** 列表的几种面貌，用来驱动淡入淡出，而不是直接 if/else 硬切 */
private enum class ListPhase { Loading, Error, Empty, Content, Search }

/**
 * 会话搜索栏：从顶栏下沿被裁剪着抽出，整条由 [reveal] 单一进度驱动，
 * 内容用 requiredHeight 固定排版、外层裁剪，做到"被露出来"而非被压扁。
 */
@Composable
private fun ConversationSearchBar(
    reveal: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester,
    enabled: Boolean
) {
    val progress = reveal.value.coerceIn(0f, 1f)
    if (progress <= 0f) return

    val colors = MaterialTheme.colorScheme
    val container = colors.surfaceContainerHigh
    val contentColor = colors.onSurface

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp * progress)
            .clipToBoundsLazy()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                .requiredHeight(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(container)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "退出搜索",
                tint = contentColor,
                modifier = Modifier.size(20.dp).clickable(onClick = onClose)
            )
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索会话名称、消息或 ID",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                        maxLines = 1
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = contentColor),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    singleLine = true,
                    enabled = enabled
                )
            }
            AnimatedVisibility(
                visible = query.isNotEmpty(),
                enter = fadeIn(animationSpec = tween(120)) + scaleIn(initialScale = 0.85f, animationSpec = tween(140)),
                exit = fadeOut(animationSpec = tween(90)) + scaleOut(targetScale = 0.85f, animationSpec = tween(90))
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "清除",
                    tint = contentColor,
                    modifier = Modifier.size(20.dp).clickable(onClick = onClear)
                )
            }
        }
    }
}

/** clipToBounds 的别名 */
private fun Modifier.clipToBoundsLazy(): Modifier = this.then(Modifier.clipToBounds())

@Composable
private fun ConversationRow(
    conversation: Conversation,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val menuItems = listOf(
        MochiItem(
            label = "打开会话",
            icon = { tint -> Icon(Icons.Default.Chat, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
            onClick = onClick
        ),
        MochiItem(
            label = "复制会话名",
            icon = { tint -> Icon(Icons.Default.ContentCopy, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
            onClick = {
                clipboard.setText(AnnotatedString(conversation.name.ifBlank { conversation.chatId }))
                UnoToast.show("已复制")
            }
        )
    )

    // 长按会话：mochi 富预览舞台浮起，自动加载最近三条消息；点预览直接进入会话
    UnoMochiContextMenu(
        items = menuItems,
        shape = RoundedCornerShape(16.dp),
        cornerRadius = 16.dp,
        previewCornerRadius = 24.dp,
        onPreviewClick = onClick,
        preview = { ConversationRecentPreviewPlatter(conversation) }
    ) {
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
            unreadCount = conversation.unreadCount,
            certificationLevel = conversation.certificationLevel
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
}

@Composable
private fun Avatar(
    name: String,
    url: String,
    unreadCount: Int,
    certificationLevel: Int = 0
) {
    val colors = MaterialTheme.colorScheme

    Box(modifier = Modifier.size(52.dp)) {
        RemoteAvatar(
            url = url,
            size = 52.dp,
            contentDescription = name.takeIf { it.isNotBlank() }
        )

        // 认证徽标：官方 / 地区 / 已认证，叠在头像右下角
        CertificationBadge(
            level = certificationLevel,
            size = 18.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 2.dp, y = 2.dp)
        )

        // 未读角标：叠在头像右上角的正圆（固定边长 → CircleShape 裁出标准圆）
        if (unreadCount > 0) {
            val label = if (unreadCount > 99) "99+" else unreadCount.toString()
            // 两位数/99+ 用稍大的圆，保证数字居中放得下
            val badgeSize = if (label.length >= 2) 22.dp else 18.dp
            Surface(
                color = colors.error,
                contentColor = colors.onError,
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
    onOpen: (StickyItem) -> Unit,
    onTop: (StickyItem) -> Unit,
    onUnpin: (StickyItem) -> Unit
) {
    when (layout) {
        "list" -> StickyListLayout(
            items = items,
            display = display,
            showCollapse = showCollapse,
            onOpen = onOpen,
            onTop = onTop,
            onUnpin = onUnpin
        )
        "grid" -> StickyGridLayout(
            items = items,
            display = display,
            alignment = alignment,
            onOpen = onOpen,
            onTop = onTop,
            onUnpin = onUnpin
        )
        else -> StickySingleLineLayout(
            items = items,
            display = display,
            onOpen = onOpen,
            onTop = onTop,
            onUnpin = onUnpin
        )
    }
}

/** 单行横滑：头像排成一行，可左右滑动；长按头像弹出置顶操作 */
@Composable
private fun StickySingleLineLayout(
    items: List<StickyItem>,
    display: String,
    onOpen: (StickyItem) -> Unit,
    onTop: (StickyItem) -> Unit,
    onUnpin: (StickyItem) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        itemsIndexed(items, key = { _, sticky -> sticky.id }) { index, sticky ->
            StickyAvatarCard(
                sticky = sticky,
                display = display,
                isFirst = index == 0,
                onOpen = onOpen,
                onTop = onTop,
                onUnpin = onUnpin
            )
        }
    }
}

/** 平铺：FlowRow 自动换行，对齐方式由设置决定；长按头像弹出置顶操作 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StickyGridLayout(
    items: List<StickyItem>,
    display: String,
    alignment: String,
    onOpen: (StickyItem) -> Unit,
    onTop: (StickyItem) -> Unit,
    onUnpin: (StickyItem) -> Unit
) {
    val flowAlign = when (alignment) {
        "start" -> Alignment.Start
        "end" -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, flowAlign),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEachIndexed { index, sticky ->
            StickyAvatarCard(
                sticky = sticky,
                display = display,
                isFirst = index == 0,
                onOpen = onOpen,
                onTop = onTop,
                onUnpin = onUnpin
            )
        }
    }
}

/** 列表展示：和普通会话一样的整行，可折叠/展开；长按整行弹出置顶操作 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickyListLayout(
    items: List<StickyItem>,
    display: String,
    showCollapse: Boolean,
    onOpen: (StickyItem) -> Unit,
    onTop: (StickyItem) -> Unit,
    onUnpin: (StickyItem) -> Unit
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
            items.forEachIndexed { index, sticky ->
                var menuOpen by remember(sticky.id) { mutableStateOf(false) }
                StickyPopoverBox(
                    expanded = menuOpen,
                    onExpandedChange = { menuOpen = it },
                    isFirst = index == 0,
                    onTop = { onTop(sticky) },
                    onUnpin = { onUnpin(sticky) },
                    anchorCornerRadius = 16.dp,
                    align = MochiAlign.End
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onOpen(sticky) },
                                onLongClick = { menuOpen = true }
                            )
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(44.dp)) {
                            RemoteAvatar(
                                url = sticky.avatarUrl,
                                size = 44.dp,
                                contentDescription = sticky.chatName.takeIf { it.isNotBlank() }
                            )
                            CertificationBadge(
                                level = sticky.certificationLevel,
                                size = 15.dp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 2.dp, y = 2.dp)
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

/** 置顶卡片：单行/平铺复用。display 决定有无头像、有无名称；长按弹出操作菜单 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickyAvatarCard(
    sticky: StickyItem,
    display: String,
    isFirst: Boolean,
    onOpen: (StickyItem) -> Unit,
    onTop: (StickyItem) -> Unit,
    onUnpin: (StickyItem) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var menuOpen by remember(sticky.id) { mutableStateOf(false) }
    if (display == "no_avatar") {
        // 不显示头像：名称胶囊
        StickyPopoverBox(
            expanded = menuOpen,
            onExpandedChange = { menuOpen = it },
            isFirst = isFirst,
            onTop = { onTop(sticky) },
            onUnpin = { onUnpin(sticky) },
            anchorCornerRadius = 16.dp,
            anchorColor = colors.surfaceContainerHigh
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onOpen(sticky) },
                        onLongClick = { menuOpen = true }
                    )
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
        }
        return
    }

    val withName = display == "with_name"
    StickyPopoverBox(
        expanded = menuOpen,
        onExpandedChange = { menuOpen = it },
        isFirst = isFirst,
        onTop = { onTop(sticky) },
        onUnpin = { onUnpin(sticky) },
        anchorCornerRadius = 24.dp
    ) {
        Column(
            modifier = Modifier
                .width(if (withName) 60.dp else 48.dp)
                .combinedClickable(
                    onClick = { onOpen(sticky) },
                    onLongClick = { menuOpen = true }
                )
                .padding(2.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.size(if (withName) 48.dp else 44.dp)) {
                RemoteAvatar(
                    url = sticky.avatarUrl,
                    size = if (withName) 48.dp else 44.dp,
                    contentDescription = sticky.chatName.takeIf { it.isNotBlank() }
                )
                CertificationBadge(
                    level = sticky.certificationLevel,
                    size = 15.dp,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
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
}

/** 长按置顶头像后的操作菜单：移到最前面 / 取消置顶，弹出层走 mochi 形变动画 */
@Composable
private fun StickyPopoverBox(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    isFirst: Boolean,
    onTop: () -> Unit,
    onUnpin: () -> Unit,
    anchorCornerRadius: androidx.compose.ui.unit.Dp,
    anchorColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    align: MochiAlign = MochiAlign.Center,
    anchor: @Composable () -> Unit
) {
    val items = buildList {
        if (!isFirst) add(MochiItem("移到最前面", onClick = onTop))
        add(MochiItem("取消置顶", onClick = onUnpin))
    }
    MochiPopoverBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        popover = {
            UnoPopupMenuList(items = items, onSelect = { onExpandedChange(false) })
        },
        width = 168.dp,
        align = MochiAlign.Center,
        anchorCornerRadius = anchorCornerRadius,
        contentPadding = PaddingValues(6.dp),
        colors = unoMochiPopoverColors(anchor = anchorColor),
        anchor = anchor
    )
}
