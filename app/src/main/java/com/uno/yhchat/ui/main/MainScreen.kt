// ============================================================
// Uno — MainScreen.kt
// 主界面：底部五个 Tab（会话 / 通讯录 / 社区 / 发现 / 我的）；我的 → 设置；会话 → 聊天。
// 通讯录 / 社区 / 发现 为占位页，显示「开发中」。
// 聊天页与设置页都覆盖整个 Tab 区域（含底部栏），返回键逐层退出。
//
// 转场：全部走 ui/common/Motion.kt。
//  · 聊天页进出、设置页进出、底部 Tab 切换统一用 mx 式方向感知整屏平推；
//  · 进场弹簧滑入，退场快速淡出让位，重列表也不掉帧。
// 状态：rememberSaveableStateHolder 包住每一层，来回切换后
// 列表滚动位置、输入内容都还在原位，不会"跳回顶部"。
// ============================================================
package com.uno.yhchat.ui.main
import androidx.activity.compose.BackHandler
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.Capsule
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.chat.ChatScreen
import com.uno.yhchat.ui.chat.StickerManagerScreen
import com.uno.yhchat.ui.chat.StickerPackDetailScreen
import com.uno.yhchat.ui.chatlist.ChatListScreen
import com.uno.yhchat.ui.chatlist.AddConversationScreen
import com.uno.yhchat.ui.profile.UserProfileScreen
import com.uno.yhchat.ui.profile.BotProfileScreen
import com.uno.yhchat.ui.profile.GroupInfoScreen
import com.uno.yhchat.ui.profile.EditProfileScreen
import com.uno.yhchat.ui.contacts.ContactsScreen
import com.uno.yhchat.ui.discover.DiscoverScreen
import com.uno.yhchat.ui.discover.LakesideScreen
import com.uno.yhchat.ui.community.CommunityScreen
import com.uno.yhchat.ui.community.PostDetailScreen
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.UnoMetaballLink
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import coil.compose.AsyncImage
import com.uno.yhchat.data.model.ShareInfoRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import com.uno.yhchat.ui.theme.LocalAppBackgroundEnabled
import com.uno.yhchat.ui.theme.LocalAppBackgroundUrl
import com.uno.yhchat.ui.theme.LocalChatBackgroundOpacity
import com.uno.yhchat.ui.theme.LocalChatBackgroundBlur
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_OPACITY
import com.uno.yhchat.ui.theme.chatBackgroundBlur
import com.uno.yhchat.ui.theme.rememberChatBackgroundModel
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_BLUR
import com.uno.yhchat.ui.theme.overlayPageModifier
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
import com.uno.yhchat.ui.theme.materialOutline
import com.uno.yhchat.ui.theme.liquidglass.LiquidBottomTabs
import com.uno.yhchat.ui.common.isLargeScreenLayout
import com.uno.yhchat.ui.mine.CoinRecordScreen
import com.uno.yhchat.ui.mine.MineScreen
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import com.uno.yhchat.ui.settings.ChatBackgroundScreen
import com.uno.yhchat.ui.settings.SettingsScreen
import com.uno.yhchat.ui.share.SharePayload
import com.uno.yhchat.ui.share.ShareSendScreen
import com.uno.yhchat.ui.share.UnoMochiShareSheet
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem


@Composable
fun MainScreen(
    onSessionExpired: () -> Unit,
    shareParams: Pair<String, String>? = null,
    onShareHandled: () -> Unit = {},
    sharePayload: SharePayload? = null,
    onSharePayloadHandled: () -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    // 当前打开的会话，null = 停留在 Tab 页
    var openedChat by remember { mutableStateOf<Conversation?>(null) }
    // 设置页是否在前台
    var showSettings by rememberSaveable { mutableStateOf(false) }
    // 聊天背景设置页：Pair(chatId, chatName)，null = 未打开
    var bgPage by remember { mutableStateOf<Pair<String, String>?>(null) }
    // 表情包管理页是否在前台
    var showStickerManager by remember { mutableStateOf(false) }
    // 他人主页：Triple(userId, name, avatarUrl)，null = 未打开
    var userProfilePage by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    // 机器人资料页：Triple(botId, name, avatarUrl)
    var botProfilePage by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    // 群聊详情页：Triple(groupId, name, avatarUrl)
    var groupInfoPage by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    // 编辑资料页：Pair(name, avatarUrl)，null=未打开
    var editProfileTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    // 金币记录页是否在前台：Pair(当前余额)，null=未打开
    var coinRecordBalance by remember { mutableStateOf<Double?>(null) }
    // 添加会话页是否在前台（从会话列表「+」进入）
    var showAddConversation by remember { mutableStateOf(false) }
    // 从「添加会话」进入资料主页时的上下文：(chatType, 申请备注)；普通从聊天进主页时为 null
    var addEntryContext by remember { mutableStateOf<Pair<Int, String>?>(null) }
    // 文章详情页：文章 ID，null=未打开（社区列表 / 会话链接 / 神必设置进入）
    var openPostId by remember { mutableStateOf<Long?>(null) }
    // 分享面板（mochi）+ 多选「发送至」页面：来自文章分享或系统外部分享
    var pendingShare by remember { mutableStateOf<SharePayload?>(null) }
    var shareMultiSelect by remember { mutableStateOf(false) }
    // 表情包详情页：表情包 ID，null=未打开（神必设置 ID 直达进入）
    var openStickerPackId by remember { mutableStateOf<Long?>(null) }
    // 资料保存成功后递增，通知「我的」页刷新
    var profileRefreshToken by remember { mutableIntStateOf(0) }
    // 背景设置完成后递增，通知会话页重新加载背景
    var bgRefreshToken by remember { mutableIntStateOf(0) }
    // 应用范围为「所有页面」时，铺在所有主页面底层的背景图
    val backgroundScope by UnoApplication.instance.settingsDataStore.backgroundScopeFlow
        .collectAsState(initial = "chats")
    val appBackgroundUrl by UnoApplication.instance.settingsDataStore.appBackgroundUrlFlow
        .collectAsState(initial = "")
    val chatBackgroundOpacity by UnoApplication.instance.settingsDataStore.chatBackgroundOpacityFlow
        .collectAsState(initial = DEFAULT_CHAT_BACKGROUND_OPACITY)
    val chatBackgroundBlur by UnoApplication.instance.settingsDataStore.chatBackgroundBlurFlow
        .collectAsState(initial = DEFAULT_CHAT_BACKGROUND_BLUR)
    val appBackgroundActive = backgroundScope == "all" && appBackgroundUrl.isNotBlank()

    LaunchedEffect(Unit) {
        val params = shareParams ?: return@LaunchedEffect
        onShareHandled()
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                ?: return@LaunchedEffect
            val resp = ApiClient.apiService.getShareInfo(
                token, ShareInfoRequest(params.first, params.second)
            )
            val share = resp.body()?.data?.share
            if (!resp.isSuccessful || share == null || share.chatId.isBlank()) return@LaunchedEffect
            val avatar = share.imageUrl.let {
                when {
                    it.isBlank() -> ""
                    it.startsWith("http", true) -> it
                    else -> "https://chat-img.jwznb.com/${it.trimStart('/')}"
                }
            }
            addEntryContext = Pair(share.chatType, "")
            when (share.chatType) {
                2 -> groupInfoPage = Triple(share.chatId, share.chatName, avatar)
                3 -> botProfilePage = Triple(share.chatId, share.chatName, avatar)
                else -> userProfilePage = Triple(share.chatId, share.chatName, avatar)
            }
        } catch (_: Exception) {
        }
    }

    LaunchedEffect(sharePayload) {
        val incoming = sharePayload ?: return@LaunchedEffect
        onSharePayloadHandled()
        pendingShare = incoming
        shareMultiSelect = false
    }

    // 大屏模式：设置里可强制手机布局；大屏时底部导航变侧边栏
    val configuration = LocalConfiguration.current
    val largeScreenMode by UnoApplication.instance.settingsDataStore.largeScreenModeFlow
        .collectAsState(initial = "auto")
    val isLargeScreen = isLargeScreenLayout(configuration, forcePhone = largeScreenMode == "phone")

    val motionConfig = LocalMotionConfig.current
    // 整屏平推距离（px）：会话进出、设置进出共用，取屏宽作为推进幅度
    val screenSlidePx = with(LocalDensity.current) { configuration.screenWidthDp.dp.toPx() }.toInt()
    // 每一层的可保存状态（列表滚动位置等）挂在 key 下，离开再回来能落回原位
    val layers = rememberSaveableStateHolder()

    // 返回键：先退背景页，再退聊天页/设置页，最后才退出 App
    BackHandler(enabled = pendingShare != null || openStickerPackId != null || coinRecordBalance != null || openPostId != null || bgPage != null || userProfilePage != null || botProfilePage != null || groupInfoPage != null || editProfileTarget != null || showStickerManager || showAddConversation || openedChat != null || showSettings) {
        when {
            shareMultiSelect -> shareMultiSelect = false
            pendingShare != null -> pendingShare = null
            openStickerPackId != null -> openStickerPackId = null
            coinRecordBalance != null -> coinRecordBalance = null
            openPostId != null -> openPostId = null
            showAddConversation -> showAddConversation = false
            bgPage != null -> bgPage = null
            userProfilePage != null -> { userProfilePage = null; addEntryContext = null }
            botProfilePage != null -> { botProfilePage = null; addEntryContext = null }
            groupInfoPage != null -> { groupInfoPage = null; addEntryContext = null }
            editProfileTarget != null -> editProfileTarget = null
            showStickerManager -> showStickerManager = false
            openedChat != null -> openedChat = null
            showSettings -> showSettings = false
        }
    }

    CompositionLocalProvider(
        LocalAppBackgroundEnabled provides appBackgroundActive,
        LocalAppBackgroundUrl provides appBackgroundUrl,
        LocalChatBackgroundOpacity provides chatBackgroundOpacity,
        LocalChatBackgroundBlur provides chatBackgroundBlur
    ) {
    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // 应用范围为「所有页面」时，在最底层铺背景图；各页面按通透度透出，并同步应用模糊度
        if (appBackgroundActive) {
            val bgUrl = resolveBackgroundUrl(appBackgroundUrl)
            val bgModel = rememberChatBackgroundModel(bgUrl)
            AsyncImage(
                model = bgModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().chatBackgroundBlur()
            )
        }
        AnimatedContent(
            targetState = openedChat,
            transitionSpec = {
                // 与设置页 / Tab 完全同一套 mx 式整屏平推：
                // 进入会话 = 新页从右推进；返回 = 新页从左回退
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "chat-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { chat ->
            if (chat != null) {
                ChatScreen(
                    conversation = chat,
                    onBack = { openedChat = null },
                    onSessionExpired = onSessionExpired,
                    onOpenBackground = { id, name -> bgPage = id to name },
                    onOpenStickerManager = { showStickerManager = true },
                    onOpenUserProfile = { id, name, avatar -> userProfilePage = Triple(id, name, avatar) },
                    onOpenBotProfile = { id, name, avatar -> botProfilePage = Triple(id, name, avatar) },
                    onOpenGroupInfo = { id, name, avatar -> groupInfoPage = Triple(id, name, avatar) },
                    onOpenPost = { openPostId = it },
                    backgroundRefreshToken = bgRefreshToken,
                    isLargeScreen = isLargeScreen
                )
            } else {
                AnimatedContent(
                    targetState = showSettings,
                    transitionSpec = {
                        val forward = targetState
                        Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                            Motion.tabPushOut(forward, screenSlidePx, motionConfig)
                    },
                    label = "settings-layer",
                    modifier = Modifier.fillMaxSize().clipToBounds()
                ) { settings ->
                    if (settings) {
                        layers.SaveableStateProvider("settings") {
                            SettingsScreen(
                                onBack = { showSettings = false },
                                onOpenBackground = { id, name -> bgPage = id to name },
                                onLogout = {
                                    showSettings = false
                                    onSessionExpired()
                                },
                                onOpenPost = { openPostId = it },
                                onOpenStickerPack = { openStickerPackId = it },
                                onReplayOnboarding = onReplayOnboarding,
                                backgroundRefreshToken = bgRefreshToken
                            )
                        }
                    } else {
                        layers.SaveableStateProvider("tabs") {
                        MainTabs(
                            onSessionExpired = onSessionExpired,
                            onOpenChat = { openedChat = it },
                            onAddConversation = { showAddConversation = true },
                            onOpenPost = { openPostId = it },
                            onOpenBotProfile = { id, name, avatar -> botProfilePage = Triple(id, name, avatar) },
                            onOpenGroupInfo = { id, name, avatar -> groupInfoPage = Triple(id, name, avatar) },
                            onOpenCoinRecords = { coinRecordBalance = it },
                            onOpenSettings = { showSettings = true },
                            onEditProfile = { name, avatar -> editProfileTarget = name to avatar },
                            profileRefreshToken = profileRefreshToken,
                            isLargeScreen = isLargeScreen
                        )
                        }
                    }
                }
            }
        }

        // 聊天背景设置页：盖在最上层
        bgPage?.let { (id, name) ->
            ChatBackgroundScreen(
                chatId = id,
                chatName = name,
                onBack = {
                    bgPage = null
                    bgRefreshToken++
                },
                modifier = overlayPageModifier()
            )
        }

        // 表情包管理页：整屏平推覆盖
        androidx.compose.animation.AnimatedContent(
            targetState = showStickerManager,
            transitionSpec = {
                val forward = targetState
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "sticker-manager-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { show ->
            if (show) {
                StickerManagerScreen(
                    onBack = { showStickerManager = false },
                    modifier = overlayPageModifier()
                )
            }
        }

        // 他人主页：整屏平推覆盖，从聊天页点头像进入
        androidx.compose.animation.AnimatedContent(
            targetState = userProfilePage,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "user-profile-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { profile ->
            if (profile != null) {
                UserProfileScreen(
                    userId = profile.first,
                    fallbackName = profile.second,
                    fallbackAvatar = profile.third,
                    fromAdd = addEntryContext?.first == 1,
                    applyRemark = addEntryContext?.second.orEmpty(),
                    onSessionExpired = onSessionExpired,
                    onBack = { userProfilePage = null; addEntryContext = null },
                    onSendMessage = {
                        openedChat = Conversation(
                            chatId = profile.first,
                            chatType = 1,
                            name = profile.second,
                            avatarUrl = profile.third
                        )
                        userProfilePage = null
                    },
                    modifier = overlayPageModifier()
                )
            }
        }

        // 机器人资料页：整屏平推覆盖，从机器人头像进入
        androidx.compose.animation.AnimatedContent(
            targetState = botProfilePage,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "bot-profile-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { profile ->
            if (profile != null) {
                BotProfileScreen(
                    botId = profile.first,
                    fallbackName = profile.second,
                    fallbackAvatar = profile.third,
                    fromAdd = addEntryContext?.first == 3,
                    applyRemark = addEntryContext?.second.orEmpty(),
                    onSessionExpired = onSessionExpired,
                    onBack = { botProfilePage = null; addEntryContext = null },
                    onSendMessage = {
                        openedChat = Conversation(
                            chatId = profile.first,
                            chatType = 3,
                            name = profile.second,
                            avatarUrl = profile.third
                        )
                        botProfilePage = null
                    },
                    modifier = overlayPageModifier()
                )
            }
        }

        // 群聊详情页：整屏平推覆盖，从顶栏「更多」进入
        androidx.compose.animation.AnimatedContent(
            targetState = groupInfoPage,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "group-info-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { group ->
            if (group != null) {
                GroupInfoScreen(
                    groupId = group.first,
                    fallbackName = group.second,
                    fallbackAvatar = group.third,
                    fromAdd = addEntryContext?.first == 2,
                    applyRemark = addEntryContext?.second.orEmpty(),
                    onSessionExpired = onSessionExpired,
                    onOpenProfile = { id, name, avatar ->
                        userProfilePage = Triple(id, name, avatar)
                    },
                    onBack = { groupInfoPage = null; addEntryContext = null },
                    onExit = { groupInfoPage = null; openedChat = null },
                    modifier = overlayPageModifier()
                )
            }
        }

        // 编辑资料页：整屏平推覆盖，从「我的」头像进入
        androidx.compose.animation.AnimatedContent(
            targetState = editProfileTarget,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "edit-profile-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { target ->
            if (target != null) {
                EditProfileScreen(
                    currentName = target.first,
                    currentAvatar = target.second,
                    onBack = { editProfileTarget = null },
                    onSaved = { profileRefreshToken++ },
                    modifier = overlayPageModifier()
                )
            }
        }

        // 添加会话页：整屏平推覆盖，从会话列表「+」进入
        androidx.compose.animation.AnimatedContent(
            targetState = showAddConversation,
            transitionSpec = {
                val forward = targetState
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "add-conversation-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { show ->
            if (show) {
                AddConversationScreen(
                    onBack = { showAddConversation = false },
                    onOpenProfile = { type, id, remark ->
                        addEntryContext = Pair(type, remark)
                        showAddConversation = false
                        when (type) {
                            2 -> groupInfoPage = Triple(id, "", "")
                            3 -> botProfilePage = Triple(id, "", "")
                            else -> userProfilePage = Triple(id, "", "")
                        }
                    },
                    onSessionExpired = onSessionExpired,
                    modifier = overlayPageModifier()
                )
            }
        }

        // 金币记录页：整屏平推覆盖，从「我的」金币卡片进入
        androidx.compose.animation.AnimatedContent(
            targetState = coinRecordBalance,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "coin-record-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { balance ->
            if (balance != null) {
                CoinRecordScreen(
                    currentCoin = balance,
                    onBack = { coinRecordBalance = null },
                    onSessionExpired = onSessionExpired,
                    modifier = overlayPageModifier()
                )
            }
        }

        // 文章详情页：整屏平推覆盖，从社区列表 / 会话链接进入
        androidx.compose.animation.AnimatedContent(
            targetState = openPostId,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "post-detail-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { id ->
            if (id != null) {
                PostDetailScreen(
                    postId = id,
                    onBack = { openPostId = null },
                    onSharePost = { pendingShare = SharePayload.Post(it) },
                    onOpenPost = { openPostId = it },
                    onSessionExpired = onSessionExpired,
                    modifier = overlayPageModifier()
                )
            }
        }

        // 表情包详情页：整屏平推覆盖，从「神必设置 → ID 直达」进入
        androidx.compose.animation.AnimatedContent(
            targetState = openStickerPackId,
            transitionSpec = {
                val forward = targetState != null
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "sticker-pack-detail-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { id ->
            if (id != null) {
                StickerPackDetailScreen(
                    packId = id,
                    onBack = { openStickerPackId = null },
                    onSessionExpired = onSessionExpired,
                    modifier = overlayPageModifier()
                )
            }
        }

        // 多选「发送至」页面：从分享面板进入，返回时回到分享面板
        androidx.compose.animation.AnimatedContent(
            targetState = shareMultiSelect,
            transitionSpec = {
                val forward = targetState
                Motion.tabPushIn(forward, screenSlidePx, motionConfig) togetherWith
                    Motion.tabPushOut(forward, screenSlidePx, motionConfig)
            },
            label = "share-send-layer",
            modifier = Modifier.fillMaxSize().clipToBounds()
        ) { show ->
            val share = pendingShare
            if (show && share != null) {
                ShareSendScreen(
                    payload = share,
                    onBack = { shareMultiSelect = false },
                    onDone = {
                        shareMultiSelect = false
                        pendingShare = null
                    },
                    onSessionExpired = onSessionExpired,
                    modifier = overlayPageModifier()
                )
            }
        }

        // mochi 分享面板：半屏可拉全屏，近期联系人一键发送 + 操作列表
        UnoMochiShareSheet(
            visible = pendingShare != null && !shareMultiSelect,
            payload = pendingShare,
            onDismiss = { pendingShare = null },
            onOpenMultiSelect = { shareMultiSelect = true },
            onDone = {
                shareMultiSelect = false
                pendingShare = null
            },
            onSessionExpired = onSessionExpired
        )
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTabs(
    onSessionExpired: () -> Unit,
    onOpenChat: (Conversation) -> Unit,
    onAddConversation: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onOpenBotProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenGroupInfo: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenCoinRecords: (Double) -> Unit = {},
    onOpenSettings: () -> Unit,
    onEditProfile: (String, String) -> Unit,
    profileRefreshToken: Int,
    isLargeScreen: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current
    // 底部 Tab 推进动画：位移取屏宽的 42%。整屏宽会让两页长时间重叠绘制，
    // 会话 / 通讯录都是重型列表，缩短位移 + 加快退场可明显减少切换掉帧。
    val density = LocalDensity.current
    val tabSlidePx = with(density) { (LocalConfiguration.current.screenWidthDp * 0.42f).dp.toPx() }.toInt()
    // rememberSaveable：切 Tab 或旋转屏幕后仍停在原 Tab
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = rememberSaveableStateHolder()
    // 湖畔详情卡片抬升展开时隐藏底部 Tab，返回后自动恢复
    var lakesideDetailVisible by remember { mutableStateOf(false) }

    // 页面索引固定（0=会话 1=通讯录 2=社区 3=发现 4=我），与显示位置解耦
    val pageItems = listOf(
        Triple(Icons.Default.Email, "会话", 0),
        Triple(Icons.Default.Person, "通讯录", 1),
        Triple(Icons.Default.Edit, "社区", 2),
        Triple(Icons.Default.Star, "发现", 3),
        Triple(Icons.Default.Face, "我", 4)
    )
    // 自定义底栏 Tab 与页面顺序：逗号分隔的页面索引，缺省/非法项按默认顺序补齐
    val tabOrderRaw by UnoApplication.instance.settingsDataStore.bottomTabOrderFlow
        .collectAsState(initial = "")
    val orderedPages = remember(tabOrderRaw) {
        val parsed = tabOrderRaw.split(',').mapNotNull { it.trim().toIntOrNull() }
            .distinct().filter { it in pageItems.indices }
        val missing = pageItems.indices.filter { it !in parsed }
        parsed + missing
    }
    // 底栏用「显示位置」索引（0..4），点击后再映射回页面索引
    val navItems = orderedPages.mapIndexed { pos, pageIdx ->
        Triple(pageItems[pageIdx].first, pageItems[pageIdx].second, pos)
    }
    val selectedPos = orderedPages.indexOf(selectedTab).coerceAtLeast(0)
    // 「发现」Tab 承载发现 / 湖畔两个页面：指示器在别的 Tab 时长按发现弹出选择器
    var discoverVariant by remember { mutableStateOf("discover") }
    var showDiscoverPicker by remember { mutableStateOf(false) }
    val hideBottomBar = lakesideDetailVisible && selectedTab == 3 && discoverVariant == "lakeside"
    // 融球连接：底部悬浮导航胶囊 ↔「打开发现」弹层
    var navBarBounds by remember { mutableStateOf<Rect?>(null) }
    var pickerBounds by remember { mutableStateOf<Rect?>(null) }
    val metaballProgress = remember { Animatable(0f) }
    LaunchedEffect(showDiscoverPicker) {
        metaballProgress.animateTo(if (showDiscoverPicker) 1f else 0f, tween(180))
    }
    val variantScope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        discoverVariant = UnoApplication.instance.settingsDataStore.discoverVariantFlow.firstOrNull()
            ?: "discover"
    }
    fun selectDiscoverVariant(variant: String) {
        discoverVariant = variant
        variantScope.launch { UnoApplication.instance.settingsDataStore.setDiscoverVariant(variant) }
    }
    fun onDiscoverTabLongClick(pos: Int) {
        if (orderedPages[pos] == 3 && selectedTab != 3) showDiscoverPicker = true
    }
    BackHandler(enabled = showDiscoverPicker) { showDiscoverPicker = false }
    val onSelectPos: (Int) -> Unit = { pos ->
        val page = orderedPages[pos]
        if (page == 3 && selectedTab == 3 && discoverVariant == "lakeside") {
            selectDiscoverVariant("discover")
        } else {
            selectedTab = page
        }
    }

    // 悬浮底栏开关：关闭后改用标准 Material3 底部导航，保证仍能切 Tab
    val floatingNavEnabled by UnoApplication.instance.settingsDataStore.floatingNavEnabledFlow
        .collectAsState(initial = true)
    // 液态玻璃开关：开启时悬浮底栏用玻璃材质，并录制内容区作为采样源
    val glassEnabled = LocalLiquidGlassEnabled.current
    val navBackdrop = if (glassEnabled && floatingNavEnabled && !isLargeScreen) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else {
        null
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // 大屏：侧边导航栏
        if (isLargeScreen) {
            NavigationRail(
                containerColor = pageBackgroundColor(colors.surface),
                modifier = Modifier.fillMaxHeight()
            ) {
                Spacer(Modifier.height(16.dp))
                val railColors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.onPrimaryContainer,
                    selectedTextColor = colors.onSurface,
                    indicatorColor = colors.primaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                )
                navItems.forEach { (icon, label, index) ->
                    NavigationRailItem(
                        selected = selectedPos == index,
                        onClick = { onSelectPos(index) },
                        icon = { Icon(icon, contentDescription = null) },
                        label = { Text(label) },
                        colors = railColors,
                        modifier = Modifier.then(
                            if (label == "发现") {
                                Modifier.combinedClickable(
                                    onClick = {},
                                    onLongClick = { onDiscoverTabLongClick(index) }
                                )
                            } else Modifier
                        )
                    )
                }
            }
        }

        // 小屏：内容区 + 悬浮底栏。内容区录制为 backdrop，悬浮栏在其外部采样（避免自引用）
        Box(modifier = Modifier.fillMaxSize().weight(1f)) {
            // 底栏与「打开发现」弹层之间的融球液态颈部
            UnoMetaballLink(
                primary = navBarBounds,
                secondary = pickerBounds,
                progress = metaballProgress.value,
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxSize()
            )
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                // 透明：各 Tab 页根部自带半透明页面底色，避免 Scaffold 与页面底色双层压暗背景
                containerColor = Color.Transparent,
                bottomBar = {
                    // 悬浮底栏开启时浮在内容之上，不占 Scaffold 槽位；
                    // 关闭后换成标准底部导航，让内容区自动让出空间（大屏用侧边栏，不叠加）。
                    if (!isLargeScreen && !floatingNavEnabled) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !hideBottomBar,
                            enter = fadeIn(tween(160)) + slideInVertically { it },
                            exit = fadeOut(tween(120)) + slideOutVertically { it }
                        ) {
                            StandardNavBar(
                                items = navItems,
                                selectedTab = selectedPos,
                                onSelect = onSelectPos,
                                onTabLongClick = ::onDiscoverTabLongClick
                            )
                        }
                    } else {
                        Spacer(Modifier.height(0.dp))
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                        .then(
                            if (navBackdrop != null) Modifier.layerBackdrop(navBackdrop) else Modifier
                        )
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            // 目标 tab 显示位置变大 → 向左推进；变小 → 向右回退。
                            // 用 Tab 专用快速补间：短位移、无淡入混合，重型列表不长时间重叠绘制。
                            val forward = orderedPages.indexOf(targetState) > orderedPages.indexOf(initialState)
                            Motion.tabSwitchIn(forward, tabSlidePx, motionConfig) togetherWith
                                Motion.tabSwitchOut(forward, tabSlidePx, motionConfig)
                        },
                        label = "tab-switch"
                    ) { tab ->
                        tabs.SaveableStateProvider(if (tab == 3) "3-$discoverVariant" else tab) {
                            when (tab) {
                                0 -> ChatListScreen(
                                    onSessionExpired = onSessionExpired,
                                    onOpenChat = onOpenChat,
                                    onAddConversation = onAddConversation
                                )

                                1 -> ContactsScreen(
                                    onSessionExpired = onSessionExpired,
                                    onOpenChat = onOpenChat
                                )
                                2 -> CommunityScreen(
                                    onSessionExpired = onSessionExpired,
                                    onOpenPost = onOpenPost
                                )
                                3 -> if (discoverVariant == "lakeside") {
                                    LakesideScreen(
                                        onSessionExpired = onSessionExpired,
                                        onOpenPost = onOpenPost,
                                        onOpenGroupInfo = onOpenGroupInfo,
                                        onOpenDiscover = { selectDiscoverVariant("discover") },
                                        onDetailVisibleChange = { lakesideDetailVisible = it }
                                    )
                                } else {
                                    DiscoverScreen(
                                        onSessionExpired = onSessionExpired,
                                        onOpenBotProfile = onOpenBotProfile,
                                        onOpenGroupInfo = onOpenGroupInfo,
                                        onOpenLakeside = { selectDiscoverVariant("lakeside") }
                                    )
                                }

                                else -> MineScreen(
                                    onLoggedOut = onSessionExpired,
                                    onOpenSettings = onOpenSettings,
                                    onOpenCoinRecords = onOpenCoinRecords,
                                    onEditProfile = onEditProfile,
                                    profileRefreshToken = profileRefreshToken
                                )
                            }
                        }
                    }
                }
            }

            if (!isLargeScreen && floatingNavEnabled) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = !hideBottomBar,
                    enter = fadeIn(tween(160)) + slideInVertically { it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically { it / 2 },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    if (glassEnabled && navBackdrop != null) {
                        LiquidBottomTabs(
                            selectedTabIndex = selectedPos,
                            onTabSelected = onSelectPos,
                            onTabLongClick = ::onDiscoverTabLongClick,
                            backdrop = navBackdrop,
                            tabsCount = navItems.size,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                                )
                                .padding(bottom = 12.dp)
                                .onGloballyPositioned { navBarBounds = it.boundsInRoot() }
                        ) { index, selected, _ ->
                            FloatingTabContent(
                                icon = navItems[index].first,
                                label = navItems[index].second,
                                selected = selected
                            )
                        }
                    } else {
                        FloatingNavBar(
                            items = navItems,
                            selectedTab = selectedPos,
                            onSelect = onSelectPos,
                            onTabLongClick = ::onDiscoverTabLongClick,
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                                )
                                .padding(bottom = 12.dp)
                                .onGloballyPositioned { navBarBounds = it.boundsInRoot() }
                        )
                    }
                }
            }

            DiscoverVariantPicker(
                visible = showDiscoverPicker,
                selected = discoverVariant,
                bottomOffset = if (!isLargeScreen && floatingNavEnabled) 90.dp else 24.dp,
                onBoundsChange = { pickerBounds = it },
                onDismiss = { showDiscoverPicker = false },
                onSelect = { variant ->
                    selectDiscoverVariant(variant)
                    showDiscoverPicker = false
                    selectedTab = 3
                }
            )
        }
    }
}

@Composable
private fun DiscoverVariantPicker(
    visible: Boolean,
    selected: String,
    bottomOffset: Dp,
    onBoundsChange: (Rect?) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(visible) { revealed = visible }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(120)),
        exit = fadeOut(tween(110))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(bottom = bottomOffset),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerHigh,
                shadowElevation = 14.dp,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 340.dp)
                    .fillMaxWidth()
                    .animateEnterExit(
                        enter = scaleIn(
                            initialScale = 0.92f,
                            animationSpec = tween(160),
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        ) + fadeIn(tween(140)),
                        exit = scaleOut(
                            targetScale = 0.96f,
                            animationSpec = tween(120),
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        ) + fadeOut(tween(100))
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .onGloballyPositioned { onBoundsChange(it.boundsInRoot()) }
            ) {
                Column(modifier = Modifier.padding(vertical = 8.dp)) {
                    MochiBlurRevealText(
                        text = "打开发现",
                        visible = revealed,
                        unit = MochiBlurRevealUnit.Character,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 12.dp)
                    )
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    DiscoverVariantRow(
                        title = "发现",
                        subtitle = "机器人、群聊与表情包",
                        icon = Icons.Default.Star,
                        selected = selected == "discover",
                        onClick = { onSelect("discover") }
                    )
                    DiscoverVariantRow(
                        title = "湖畔",
                        subtitle = "群聊、作品与产品推荐",
                        icon = Icons.Default.Waves,
                        selected = selected == "lakeside",
                        onClick = { onSelect("lakeside") }
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun DiscoverVariantRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(
                    if (selected) colors.primaryContainer else colors.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** 液态玻璃底栏的单个标签内容：图标 + 文字，选中态用主题色。 */
@Composable
private fun FloatingTabContent(
    icon: ImageVector,
    label: String,
    selected: Boolean
) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) colors.primary else colors.onSurfaceVariant
        )
    }
}

/** 关闭液态玻璃时的悬浮底栏：mochi 标签栏，带果冻滑块与按住滑选。 */
@Composable
private fun FloatingNavBar(
    items: List<Triple<ImageVector, String, Int>>,
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    onTabLongClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val tabItems = remember(items) {
        items.map { (icon, label, _) ->
            MochiTabItem(label = label, icon = icon, selectedIcon = icon, size = 22.dp)
        }.toImmutableList()
    }
    val tabColors = MochiTabBarDefaults.colors(
        // 底栏容器与选中指示器跟随主题表面 / 主色，切种子色与 Monet 动态取色时一起联动
        container = colors.surfaceContainer.copy(alpha = 0.94f),
        indicator = colors.primary.copy(alpha = 0.16f),
        selectedContent = colors.primary,
        content = colors.onSurfaceVariant,
        shadow = Color.Black.copy(alpha = 0.16f)
    )
    MochiTabBar(
        selectedIndex = selectedTab,
        onSelect = onSelect,
        items = tabItems,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onTabLongClick != null) Modifier.unoTabLongPress(items.size, onTabLongClick) else Modifier),
        colors = tabColors,
        behavior = MochiTabBarDefaults.behavior(height = 64.dp, itemWidth = 86.dp),
        windowInsets = WindowInsets(0),
        material = null
    )
}

/** 在 mochi 标签栏上补一个长按回调，不拦截普通点击与滑动。 */
private fun Modifier.unoTabLongPress(
    tabCount: Int,
    onLongClick: (Int) -> Unit
): Modifier = pointerInput(tabCount, onLongClick) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val index = (down.position.x / (size.width.toFloat() / tabCount.coerceAtLeast(1)))
            .toInt().coerceIn(0, tabCount - 1)
        val timeout = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis.toLong()) {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            }
        }
        if (timeout != null) onLongClick(index)
    }
}

/** 悬浮底栏关闭后的标准 Material3 底部导航，固定在底部并占用 Scaffold 槽位。 */
@Composable
private fun StandardNavBar(
    items: List<Triple<ImageVector, String, Int>>,
    selectedTab: Int,
    onSelect: (Int) -> Unit,
    onTabLongClick: ((Int) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant
    )
    NavigationBar(
        containerColor = pageBackgroundColor(colors.surfaceContainer),
        tonalElevation = 0.dp
    ) {
        items.forEach { (icon, label, index) ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = null) },
                label = { Text(label) },
                colors = itemColors,
                modifier = Modifier.then(
                    if (label == "发现" && onTabLongClick != null) {
                        Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = { onTabLongClick(index) }
                        )
                    } else Modifier
                )
            )
        }
    }
}

/** 占位页：通讯录 / 社区 / 发现。居中显示模块名与「开发中」，跟随主题色。 */
@Composable
private fun ComingSoonScreen(name: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = null,
                tint = colors.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "开发中",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}





