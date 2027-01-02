// ============================================================
// Uno — SettingsScreen.kt
// 「设置」：分类主页（账号卡 + 分组入口）+ 独立子页面（外观/消息/存储/关于）。
// 分类卡片风格：图标用主题色圆底、行距更舒展、大屏居中限宽。
// 只放真的能生效的项，未实现的统一标「开发中」，不做假开关。
// ============================================================
package com.uno.yhchat.ui.settings
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.BrandLogo
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Launch
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import android.graphics.Bitmap
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.HorizontalDivider
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.ui.theme.overlayPageModifier
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
import com.uno.yhchat.ui.theme.LocalChatBackgroundOpacity
import com.uno.yhchat.ui.theme.chatBackgroundBlur
import com.uno.yhchat.ui.theme.rememberChatBackgroundModel
import com.uno.yhchat.ui.common.AppLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.R
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.local.NfcCard
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.WebSocketManager
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlin.math.roundToInt
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.NfcCardTag
import com.uno.yhchat.ui.common.canUseBiometric
import com.uno.yhchat.ui.common.canUseNfc
import com.uno.yhchat.ui.common.listenNfcCards
import com.uno.yhchat.ui.common.playNfcSuccessSound
import com.uno.yhchat.ui.common.LoadingStyleOptions
import com.uno.yhchat.ui.common.LoadingStyle
import com.uno.yhchat.ui.common.squircleShape
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.UnoActionSheet
import com.uno.yhchat.ui.common.UnoConfirmDialog
import com.uno.yhchat.ui.common.UnoMochiDialog
import com.uno.yhchat.ui.common.UnoBarBackButton
import com.uno.yhchat.ui.common.UnoBarIconButton
import com.uno.yhchat.ui.common.UnoSharedGlassIconButton
import com.uno.yhchat.ui.common.UnoActionSheetItem
import com.uno.yhchat.ui.common.UnoButton
import com.uno.yhchat.ui.common.UnoButtonStyle
import com.uno.yhchat.ui.common.UnoTextField
import com.uno.yhchat.ui.common.UnoCounterText
import com.uno.yhchat.ui.common.UnoMochiSlider
import com.uno.yhchat.ui.common.rememberCounterDirection
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.buildCustomColorScheme
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.materialBlur
import com.uno.yhchat.ui.theme.materialOutline
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.ThemeMode
import com.uno.yhchat.ui.common.unoMochiListColors
import com.uno.yhchat.ui.theme.unoColorSchemeFor
import com.uno.yhchat.ui.theme.UnoPrimary
import com.uno.yhchat.ui.theme.UNO_DEFAULT_SEED_COLOR
import com.uno.yhchat.ui.theme.UNO_DEFAULT_PALETTE_STYLE
import com.uno.yhchat.ui.theme.UNO_PALETTE_STYLES
import com.uno.yhchat.ui.theme.UNO_PALETTE_STYLE_LABELS
import com.uno.yhchat.ui.theme.unoPaletteStyleOf
import com.uno.yhchat.ui.theme.unoSeedColorOf
import com.uno.yhchat.ui.common.UnoSegmentedControl
import com.uno.yhchat.ui.common.GroupShareCardBg
import com.uno.yhchat.ui.common.buildGroupShareCard
import com.uno.yhchat.ui.theme.liquidglass.LiquidBottomTabs
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.chat.MENU_ACTION_META
import com.uno.yhchat.ui.chat.resolveBubblePalette
import com.uno.yhchat.ui.chat.resolveBubbleShape
import com.uno.yhchat.ui.chat.sortMenuOrder
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream



import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.picker.MochiSeedPalette
import ui.feice.mochi.picker.MochiSeedPaletteDefaults
private const val PROJECT_URL = "https://github.com/liutexi/yhchat-uno"

// 页面 id
private const val PAGE_HOME = 0
private const val PAGE_APPEARANCE = 1
private const val PAGE_MESSAGE = 2
private const val PAGE_STORAGE = 3
private const val PAGE_ABOUT = 4
private const val PAGE_GLASS_PREVIEW = 5
private const val PAGE_BUBBLE_PREVIEW = 6
private const val PAGE_CHAT_LIST = 7
private const val PAGE_MENU_PREVIEW = 8
private const val PAGE_FONT = 9
private const val PAGE_SECRET = 10
private const val PAGE_THEME_PREVIEW = 11
private const val PAGE_LOADING_STYLE = 14
private const val PAGE_NFC_CARDS = 15
private const val PAGE_BOTTOM_TABS = 16
private const val PAGE_SCREENSHOT = 17
private const val PAGE_GROUP_SHARE_BG = 18
private const val PAGE_ANIMATION = 19

/** 设置页顶栏是否用液态悬浮玻璃按钮（子页内部读取，避免逐层传参） */
private val LocalSettingsFloatingTopBar = compositionLocalOf { false }
private val LocalSettingsLiquidGlass = compositionLocalOf { false }

/** 页面层级：主页 0 / 一级子页 1 / 二级预览页 2 —— 用于判断平推方向 */
private fun pageDepth(page: Int): Int = when (page) {
    PAGE_HOME -> 0
    PAGE_GLASS_PREVIEW, PAGE_BUBBLE_PREVIEW, PAGE_MENU_PREVIEW, PAGE_THEME_PREVIEW,
    PAGE_LOADING_STYLE, PAGE_NFC_CARDS, PAGE_BOTTOM_TABS, PAGE_GROUP_SHARE_BG,
    PAGE_ANIMATION -> 2
    else -> 1
}

/** WS 连接测试状态。 */
private sealed interface WsTestState {
    data object Idle : WsTestState
    data object Testing : WsTestState
    data class Success(val elapsedMs: Long) : WsTestState
    data class Failure(val reason: String) : WsTestState
}

/**
 * 主动测试 WebSocket 连接：用当前登录凭证强制建连一次，观察最终状态。
 * 不改动实时消息开关——测试结束后若开关是关的则断开，避免后台一直挂连接。
 */
private suspend fun runWsTest(
    tokenDataStore: com.uno.yhchat.data.local.TokenDataStore,
    enabled: Boolean,
    onState: (WsTestState) -> Unit
) {
    val token = tokenDataStore.tokenFlow.firstOrNull()
    if (token.isNullOrBlank()) {
        onState(WsTestState.Failure("未登录，缺少有效凭证"))
        return
    }
    val userId = tokenDataStore.userIdFlow.firstOrNull().orEmpty()
    val deviceId = tokenDataStore.deviceIdFlow.firstOrNull().orEmpty()
    val ws = WebSocketManager.getInstance()
    onState(WsTestState.Testing)
    val start = System.currentTimeMillis()
    ws.disconnect()
    ws.connect(userId = userId, token = token, deviceId = deviceId)
    // 连接超时常量 10s，这里给 12s 余量，取第一个终态
    val outcome = withTimeoutOrNull(12_000L) {
        ws.state.first {
            it is WebSocketManager.WsState.Connected || it is WebSocketManager.WsState.Failed
        }
    }
    val cost = System.currentTimeMillis() - start
    when (outcome) {
        is WebSocketManager.WsState.Connected -> {
            if (!enabled) ws.disconnect()
            onState(WsTestState.Success(cost))
        }
        is WebSocketManager.WsState.Failed -> {
            onState(WsTestState.Failure("${outcome.reason}（${cost} ms）"))
        }
        else -> onState(WsTestState.Failure("连接超时（12 秒）"))
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenBackground: (String, String) -> Unit = { _, _ -> },
    onLogout: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onOpenStickerPack: (Long) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    backgroundRefreshToken: Int = 0,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = remember { context.imageLoader }
    val settings = remember { UnoApplication.instance.settingsDataStore }

    // 共享设置值（子页面与对话框共用）
    val themeMode by settings.themeModeFlow.collectAsState(
        initial = com.uno.yhchat.data.local.SettingsDataStore.cachedThemeMode
    )
    val themeSeedColor by settings.themeSeedColorFlow.collectAsState(initial = UNO_DEFAULT_SEED_COLOR)
    val themePaletteStyle by settings.themePaletteStyleFlow.collectAsState(initial = UNO_DEFAULT_PALETTE_STYLE)
    val themeUseWallpaper by settings.themeUseWallpaperFlow.collectAsState(initial = false)
    val themeContrastLevel by settings.themeContrastLevelFlow.collectAsState(initial = 0.0)
    val themePureBlackDark by settings.themePureBlackDarkFlow.collectAsState(initial = false)
    val themeTonalSurfaces by settings.themeTonalSurfacesFlow.collectAsState(initial = false)
    val loadingStyle by settings.loadingStyleFlow.collectAsState(initial = "morph")
    val fingerprintUnlock by settings.fingerprintUnlockFlow.collectAsState(initial = false)
    val biometricSupported = remember { canUseBiometric(context) }
    val nfcUnlock by settings.nfcUnlockFlow.collectAsState(initial = false)
    val nfcCards by settings.nfcCardsFlow.collectAsState(initial = emptyList())
    val nfcSuccessSoundUri by settings.nfcSuccessSoundUriFlow.collectAsState(initial = null)
    val nfcSupported = remember { canUseNfc(context) }
    val wsEnabled by settings.wsEnabledFlow.collectAsState(initial = true)
    val bubbleStyle by settings.bubbleStyleFlow.collectAsState(initial = BubbleStyle.UNO)
    val bubbleCornerRadius by settings.bubbleCornerRadiusFlow.collectAsState(initial = 18f)
    val bubbleOpacity by settings.bubbleOpacityFlow.collectAsState(initial = 0.9f)
    val bubbleAvatarTheme by settings.bubbleAvatarThemeFlow.collectAsState(initial = true)
    val showMyBubbleAvatar by settings.showMyBubbleAvatarFlow.collectAsState(initial = true)
    val showMsgTags by settings.showMsgTagsFlow.collectAsState(initial = true)
    val bubbleMaxWidth by settings.bubbleMaxWidthFlow.collectAsState(initial = 0.82f)
    val bubblePadding by settings.bubblePaddingFlow.collectAsState(initial = 10f)
    val messageSpacing by settings.messageSpacingFlow.collectAsState(initial = 6f)
    val showBubbleTime by settings.showBubbleTimeFlow.collectAsState(initial = true)
    val showSenderName by settings.showSenderNameFlow.collectAsState(initial = true)
    val largeScreenMode by settings.largeScreenModeFlow.collectAsState(initial = "auto")
    val liquidGlassEnabled by settings.liquidGlassEnabledFlow.collectAsState(initial = false)
    val floatingNavEnabled by settings.floatingNavEnabledFlow.collectAsState(initial = true)
    val floatingTopBar by settings.floatingTopBarFlow.collectAsState(initial = false)
    val savedMotionConfig by settings.motionConfigFlow.collectAsState(initial = com.uno.yhchat.ui.common.MotionConfig.Default)
    val glassBlur by settings.glassBlurFlow.collectAsState(initial = 1f)

    // 自身头像（气泡预览里「我方」用真实头像）
    var myAvatarUrl by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        runCatching {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (!token.isNullOrBlank()) {
                val resp = ApiClient.apiService.getUserInfo(token)
                val bytes = resp.takeIf { it.isSuccessful }?.body()?.bytes()
                if (bytes != null) {
                    myAvatarUrl = ProtoDecoder.decodeUserInfo(bytes).getOrNull()?.avatarUrl.orEmpty()
                }
            }
        }
    }

    // 当前聊天背景：与聊天页一致，优先全局生效背景，否则取云端「所有会话」背景
    val appBackgroundUrl by settings.appBackgroundUrlFlow.collectAsState(initial = "")
    val backgroundScope by settings.backgroundScopeFlow.collectAsState(initial = "chats")
    var cloudChatBackground by remember { mutableStateOf("") }
    LaunchedEffect(backgroundRefreshToken) {
        val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            ?: return@LaunchedEffect
        val list = runCatching {
            ApiClient.apiService.getChatBackgroundList(token).body()?.data?.list
        }.getOrNull()
        cloudChatBackground = resolveBackgroundUrl(
            list?.firstOrNull { it.chatId == "all" }?.imgUrl?.takeIf { it.isNotBlank() }
        )
    }
    val chatPreviewBackground = remember(appBackgroundUrl, backgroundScope, cloudChatBackground) {
        if (backgroundScope == "all" && appBackgroundUrl.isNotBlank()) {
            resolveBackgroundUrl(appBackgroundUrl)
        } else {
            cloudChatBackground
        }
    }

    // 置顶会话设置
    val showSticky by settings.showStickyConversationsFlow.collectAsState(initial = true)
    val stickyLayout by settings.stickyLayoutModeFlow.collectAsState(initial = "single_line")
    val stickyDisplay by settings.stickyDisplayModeFlow.collectAsState(initial = "no_name")
    val stickyAlign by settings.stickyAlignmentFlow.collectAsState(initial = "center")
    val stickyCollapse by settings.showStickyCollapseToggleFlow.collectAsState(initial = true)
    val chatListTopBlur by settings.chatListTopBlurFlow.collectAsState(initial = true)
    val bottomTabOrder by settings.bottomTabOrderFlow.collectAsState(initial = "")
    val splitUploadEnabled by settings.splitUploadEnabledFlow.collectAsState(initial = true)
    val splitChunkMib by settings.splitChunkMibFlow.collectAsState(initial = 32f)
    val splitThresholdMb by settings.splitThresholdMbFlow.collectAsState(initial = 40f)

    // 消息操作菜单设置
    val menuTrigger by settings.menuTriggerFlow.collectAsState(initial = "long_press")
    val menuCorner by settings.menuCornerFlow.collectAsState(initial = 16f)
    val menuBlur by settings.menuBlurFlow.collectAsState(initial = 1f)
    val menuGlass by settings.menuGlassFlow.collectAsState(initial = true)
    val menuOrder by settings.menuOrderFlow.collectAsState(initial = "quote,copy,edit,repeat,select,recall")
    val menuStyle by settings.menuStyleFlow.collectAsState(initial = "uno")
    val swipeQuoteEnabled by settings.swipeQuoteFlow.collectAsState(initial = true)
    val customFont by settings.customFontFlow.collectAsState(initial = "")
    val fontScale by settings.fontScaleFlow.collectAsState(initial = 1f)

    // 截图设置（控制 → 截图设置）
    val screenshotHideSenderInfo by settings.screenshotHideSenderInfoFlow.collectAsState(initial = false)
    val screenshotHideMyInfo by settings.screenshotHideMyInfoFlow.collectAsState(initial = false)
    val screenshotHideSessionInfo by settings.screenshotHideSessionInfoFlow.collectAsState(initial = false)
    val screenshotHideImages by settings.screenshotHideImagesFlow.collectAsState(initial = false)

    // 启动动画设置（控制 → 启动动画）
    val launchAnimationStyle by settings.launchAnimationStyleFlow.collectAsState(initial = "scale")
    val launchAnimationDuration by settings.launchAnimationDurationFlow.collectAsState(initial = 600f)

    // 群聊分享名片背景（控制 → 群分享名片背景）
    val groupShareCardBgRaw by settings.groupShareCardBgFlow.collectAsState(initial = "")

    // 设置页导航栈：主页 → 一级子页 → 二级预览页，顶栏返回与系统返回键统一逐级回退
    var pageStack by remember { mutableStateOf(listOf(PAGE_HOME)) }
    val page = pageStack.last()
    fun openPage(target: Int) {
        if (target != page) pageStack = pageStack + target
    }
    fun popPage() {
        if (pageStack.size > 1) pageStack = pageStack.dropLast(1)
    }

    // WS 连接测试状态（消息子页用）
    var wsTestState by remember { mutableStateOf<WsTestState>(WsTestState.Idle) }

    // 外观页的对话框
    // 会话列表页的对话框
    var showStickyLayoutDialog by remember { mutableStateOf(false) }
    var showStickyDisplayDialog by remember { mutableStateOf(false) }
    var showStickyAlignDialog by remember { mutableStateOf(false) }

    // 消息菜单设置对话框
    var showMenuTriggerDialog by remember { mutableStateOf(false) }
    // 启动动画样式选择弹窗
    var showLaunchAnimationStyleDialog by remember { mutableStateOf(false) }

    if (showLaunchAnimationStyleDialog) {
        LaunchAnimationStyleDialog(
            currentStyle = launchAnimationStyle,
            onSelect = { scope.launch { settings.setLaunchAnimationStyle(it) } },
            onDismiss = { showLaunchAnimationStyleDialog = false }
        )
    }

    // 退出登录确认弹窗
    var showLogoutDialog by remember { mutableStateOf(false) }

    // 返回键：按导航栈逐级回退，栈底才退出设置
    androidx.activity.compose.BackHandler(enabled = pageStack.size > 1) {
        popPage()
    }

    Surface(
        // 与其它叠加页一致：先铺不透明底色切断下层页面，再铺全局背景图；
        // 内部各子页用自己的半透明底色按通透度透出背景
        modifier = modifier.fillMaxSize().then(overlayPageModifier()),
        color = Color.Transparent,
        // 显式给出内容色：项目根节点没有 Surface，缺失时深色下文字会回落成黑色
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        val motionConfig = LocalMotionConfig.current
        val density = LocalDensity.current
        // 设置子页切换：与会话进出 / 底部 Tab 同一套 mx 式方向感知平推。
        // 进入更深层（主页→子页→预览）从右侧推进；返回更浅层从左回退；同层淡入淡出。
        val slidePx = with(density) { 420.dp.toPx() }.toInt()
        CompositionLocalProvider(
            LocalSettingsFloatingTopBar provides (floatingTopBar && liquidGlassEnabled),
            LocalSettingsLiquidGlass provides liquidGlassEnabled
        ) {
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val from = pageDepth(initialState)
                val to = pageDepth(targetState)
                when {
                    to > from -> Motion.tabPushIn(true, slidePx, motionConfig) togetherWith
                            Motion.tabPushOut(true, slidePx, motionConfig)
                    to < from -> Motion.tabPushIn(false, slidePx, motionConfig) togetherWith
                            Motion.tabPushOut(false, slidePx, motionConfig)
                    else -> Motion.fadeThroughIn(motionConfig) togetherWith
                            Motion.fadeThroughOut(motionConfig)
                }
            },
            label = "settings-page"
        ) { current ->
            when (current) {
                PAGE_HOME -> SettingsHomePage(
                    onBack = onBack,
                    onOpenPage = ::openPage,
                    onOpenBackground = onOpenBackground,
                    onLogoutClick = { showLogoutDialog = true }
                )

                PAGE_APPEARANCE -> SettingsSubPage(
                    title = "外观",
                    onBack = ::popPage
                ) {
                    AppearanceContent(
                        themeMode = themeMode,
                        loadingStyle = loadingStyle,
                        bubbleStyle = bubbleStyle,
                        largeScreenMode = largeScreenMode,
                        liquidGlassEnabled = liquidGlassEnabled,
                        motionPresetLabel = savedMotionConfig.preset.label,
                        onTheme = { openPage(PAGE_THEME_PREVIEW) },
                        onLoadingStyle = { openPage(PAGE_LOADING_STYLE) },
                        onBubble = { openPage(PAGE_BUBBLE_PREVIEW) },
                        onFont = { openPage(PAGE_FONT) },
                        onBackground = { onOpenBackground("all", "全局背景") },
                        onLargeScreen = { enabled ->
                            scope.launch {
                                settings.setLargeScreenMode(if (enabled) "auto" else "phone")
                            }
                        },
                        onAnimation = { openPage(PAGE_ANIMATION) },
                        onGlassPreview = { openPage(PAGE_GLASS_PREVIEW) },
                        onBottomTabOrder = { openPage(PAGE_BOTTOM_TABS) }
                    )
                }

                PAGE_BOTTOM_TABS -> SettingsSubPage(
                    title = "底栏与页面顺序",
                    onBack = ::popPage
                ) {
                    BottomTabOrderContent(
                        order = bottomTabOrder,
                        onOrderChange = { scope.launch { settings.setBottomTabOrder(it) } }
                    )
                }

                PAGE_GLASS_PREVIEW -> SettingsSubPage(
                    title = "液态玻璃",
                    onBack = ::popPage
                ) {
                    GlassPreviewContent(
                        backgroundUrl = chatPreviewBackground,
                        enabled = liquidGlassEnabled,
                        blur = glassBlur,
                        floatingNavEnabled = floatingNavEnabled,
                        floatingTopBar = floatingTopBar,
                        onToggle = { scope.launch { settings.setLiquidGlassEnabled(it) } },
                        onBlurChange = { scope.launch { settings.setGlassBlur(it) } },
                        onFloatingNav = { scope.launch { settings.setFloatingNavEnabled(it) } },
                        onFloatingTopBar = { scope.launch { settings.setFloatingTopBar(it) } }
                    )
                }

                PAGE_THEME_PREVIEW -> SettingsSubPage(
                    title = "主题",
                    onBack = ::popPage
                ) {
                    ThemePreviewContent(
                        currentMode = themeMode,
                        seedColor = themeSeedColor,
                        paletteStyle = themePaletteStyle,
                        useWallpaper = themeUseWallpaper,
                        contrastLevel = themeContrastLevel,
                        pureBlackDark = themePureBlackDark,
                        tonalSurfaces = themeTonalSurfaces,
                        backgroundUrl = chatPreviewBackground,
                        onSelect = { mode ->
                            // 直接落盘主题模式：不要依赖揭示动画的回调来写入设置，
                            // 否则动画捕获/播放异常时主题模式永远不会生效。
                            // 深浅色过渡由 UnoTheme 的 420ms 配色插值统一完成。
                            android.util.Log.d("UnoTheme", "onSelect mode=$mode")
                            scope.launch { settings.setThemeMode(mode) }
                        },
                        onSeedChange = { color ->
                            scope.launch {
                                settings.setThemeSeedColor(color)
                                if (themeUseWallpaper) settings.setThemeUseWallpaper(false)
                            }
                        },
                        onStyleChange = { style -> scope.launch { settings.setThemePaletteStyle(style) } },
                        onWallpaperChange = { enabled ->
                            scope.launch { settings.setThemeUseWallpaper(enabled) }
                        },
                        onContrastChange = { level -> scope.launch { settings.setThemeContrastLevel(level) } },
                        onPureBlackChange = { enabled -> scope.launch { settings.setThemePureBlackDark(enabled) } },
                        onTonalSurfacesChange = { enabled -> scope.launch { settings.setThemeTonalSurfaces(enabled) } }
                    )
                }

                PAGE_LOADING_STYLE -> SettingsSubPage(
                    title = "加载圈样式",
                    onBack = ::popPage
                ) {
                    LoadingStylePickerContent(
                        current = loadingStyle,
                        onSelect = { key -> scope.launch { settings.setLoadingStyle(key) } }
                    )
                }

                PAGE_BUBBLE_PREVIEW -> SettingsSubPage(
                    title = "气泡",
                    onBack = ::popPage
                ) {
                    BubblePreviewContent(
                        style = bubbleStyle,
                        cornerRadius = bubbleCornerRadius,
                        opacity = bubbleOpacity,
                        avatarTheme = bubbleAvatarTheme,
                        showMyAvatar = showMyBubbleAvatar,
                        showTags = showMsgTags,
                        myAvatarUrl = myAvatarUrl,
                        maxWidth = bubbleMaxWidth,
                        padding = bubblePadding,
                        spacing = messageSpacing,
                        showTime = showBubbleTime,
                        showSender = showSenderName,
                        backgroundUrl = chatPreviewBackground,
                        onSelect = { scope.launch { settings.setBubbleStyle(it) } },
                        onCornerChange = { scope.launch { settings.setBubbleCornerRadius(it) } },
                        onOpacityChange = { scope.launch { settings.setBubbleOpacity(it) } },
                        onAvatarTheme = { scope.launch { settings.setBubbleAvatarTheme(it) } },
                        onShowMyAvatar = { scope.launch { settings.setShowMyBubbleAvatar(it) } },
                        onShowTags = { scope.launch { settings.setShowMsgTags(it) } },
                        onMaxWidthChange = { scope.launch { settings.setBubbleMaxWidth(it) } },
                        onPaddingChange = { scope.launch { settings.setBubblePadding(it) } },
                        onSpacingChange = { scope.launch { settings.setMessageSpacing(it) } },
                        onShowTime = { scope.launch { settings.setShowBubbleTime(it) } },
                        onShowSender = { scope.launch { settings.setShowSenderName(it) } }
                    )
                }

                PAGE_MESSAGE -> SettingsSubPage(
                    title = "控制",
                    onBack = ::popPage
                ) {
                    MessageContent(
                        wsEnabled = wsEnabled,
                        onToggle = { scope.launch { settings.setWsEnabled(it) } },
                        testState = wsTestState,
                        onTest = {
                            scope.launch {
                                runWsTest(
                                    tokenDataStore = UnoApplication.instance.tokenDataStore,
                                    enabled = wsEnabled
                                ) { wsTestState = it }
                            }
                        },
                        menuTrigger = menuTrigger,
                        swipeQuoteEnabled = swipeQuoteEnabled,
                        onSwipeQuoteToggle = { scope.launch { settings.setSwipeQuote(it) } },
                        onMenuTrigger = { showMenuTriggerDialog = true },
                        onMenuCustom = { openPage(PAGE_MENU_PREVIEW) },
                        fingerprintUnlock = fingerprintUnlock,
                        biometricSupported = biometricSupported,
                        onFingerprintToggle = { enabled ->
                            if (!biometricSupported && enabled) {
                                UnoToast.show("此设备不支持指纹解锁")
                            } else {
                                scope.launch { settings.setFingerprintUnlock(enabled) }
                            }
                        },
                        nfcUnlock = nfcUnlock,
                        nfcSupported = nfcSupported,
                        nfcCardCount = nfcCards.size,
                        onOpenNfcCards = { openPage(PAGE_NFC_CARDS) },
                        splitUploadEnabled = splitUploadEnabled,
                        splitChunkMib = splitChunkMib,
                        splitThresholdMb = splitThresholdMb,
                        onSplitUploadToggle = { scope.launch { settings.setSplitUploadEnabled(it) } },
                        onChunkMibChange = { scope.launch { settings.setSplitChunkMib(it) } },
                        onThresholdMbChange = { scope.launch { settings.setSplitThresholdMb(it) } },
                        screenshotHideSenderInfo = screenshotHideSenderInfo,
                        screenshotHideMyInfo = screenshotHideMyInfo,
                        screenshotHideSessionInfo = screenshotHideSessionInfo,
                        screenshotHideImages = screenshotHideImages,
                        onOpenScreenshotSettings = { openPage(PAGE_SCREENSHOT) },
                        launchAnimationStyle = launchAnimationStyle,
                        launchAnimationDuration = launchAnimationDuration,
                        onLaunchAnimationStyle = { showLaunchAnimationStyleDialog = true },
                        onLaunchAnimationDuration = {
                            scope.launch { settings.setLaunchAnimationDuration(it) }
                        },
                        groupShareCardBg = groupShareCardBgRaw,
                        onOpenGroupShareBg = { openPage(PAGE_GROUP_SHARE_BG) }
                    )
                }

                PAGE_GROUP_SHARE_BG -> SettingsSubPage(
                    title = "群分享名片背景",
                    onBack = ::popPage
                ) {
                    GroupShareBgContent(
                        configRaw = groupShareCardBgRaw,
                        onSave = { config -> scope.launch { settings.setGroupShareCardBg(config) } }
                    )
                }

                PAGE_ANIMATION -> SettingsSubPage(
                    title = "动画",
                    onBack = ::popPage
                ) {
                    AnimationSettingsContent(
                        config = savedMotionConfig,
                        settings = settings,
                        scope = scope
                    )
                }

                PAGE_SCREENSHOT -> SettingsSubPage(
                    title = "截图设置",
                    onBack = ::popPage
                ) {
                    ScreenshotSettingsContent(
                        hideSenderInfo = screenshotHideSenderInfo,
                        hideMyInfo = screenshotHideMyInfo,
                        hideSessionInfo = screenshotHideSessionInfo,
                        hideImages = screenshotHideImages,
                        onHideSenderInfo = { scope.launch { settings.setScreenshotHideSenderInfo(it) } },
                        onHideMyInfo = { scope.launch { settings.setScreenshotHideMyInfo(it) } },
                        onHideSessionInfo = { scope.launch { settings.setScreenshotHideSessionInfo(it) } },
                        onHideImages = { scope.launch { settings.setScreenshotHideImages(it) } }
                    )
                }

                PAGE_NFC_CARDS -> SettingsSubPage(
                    title = "NFC 卡片解锁",
                    onBack = ::popPage
                ) {
                    NfcCardsContent(
                        enabled = nfcUnlock,
                        supported = nfcSupported,
                        cards = nfcCards,
                        onToggle = { enabled ->
                            if (enabled && nfcCards.isEmpty()) {
                                UnoToast.show("请先录入至少一张 NFC 卡片")
                            } else {
                                scope.launch { settings.setNfcUnlock(enabled) }
                            }
                        },
                        onCardScanned = { card ->
                            scope.launch {
                                val existing = settings.nfcCardsFlow.firstOrNull().orEmpty()
                                val name = "NFC 卡片 ${existing.size + 1}"
                                settings.addNfcCard(
                                    NfcCard(uid = card.uid, name = name, techLabel = card.techLabel)
                                )
                                if (settings.nfcUnlockFlow.firstOrNull() != true) {
                                    settings.setNfcUnlock(true)
                                }
                            }
                        },
                        onRename = { uid, name ->
                            scope.launch { settings.renameNfcCard(uid, name) }
                        },
                        onRemove = { uid ->
                            scope.launch { settings.removeNfcCard(uid) }
                        },
                        successSoundUri = nfcSuccessSoundUri,
                        onSoundUriChange = { uri ->
                            scope.launch { settings.setNfcSuccessSoundUri(uri) }
                        }
                    )
                }

                PAGE_MENU_PREVIEW -> SettingsSubPage(
                    title = "消息菜单",
                    onBack = ::popPage
                ) {
                    MessageMenuCustomContent(
                        backgroundUrl = chatPreviewBackground,
                        style = menuStyle,
                        corner = menuCorner,
                        blur = menuBlur,
                        glass = menuGlass,
                        order = menuOrder,
                        onStyleChange = { scope.launch { settings.setMenuStyle(it) } },
                        onCornerChange = { scope.launch { settings.setMenuCorner(it) } },
                        onBlurChange = { scope.launch { settings.setMenuBlur(it) } },
                        onGlassChange = { scope.launch { settings.setMenuGlass(it) } },
                        onOrderChange = { scope.launch { settings.setMenuOrder(it) } }
                    )
                }

                PAGE_SECRET -> SettingsSubPage(
                    title = "神必设置",
                    onBack = ::popPage
                ) {
                    SecretContent(
                        onOpenPost = onOpenPost,
                        onOpenStickerPack = onOpenStickerPack
                    )
                }

                PAGE_FONT -> SettingsSubPage(
                    title = "字体",
                    onBack = ::popPage
                ) {
                    FontContent(
                        currentFont = customFont,
                        backgroundUrl = chatPreviewBackground,
                        fontScale = fontScale,
                        onSelect = { name -> scope.launch { settings.setCustomFont(name) } },
                        onFontScaleChange = { scale -> scope.launch { settings.setFontScale(scale) } }
                    )
                }

                PAGE_CHAT_LIST -> SettingsSubPage(
                    title = "会话列表",
                    onBack = ::popPage
                ) {
                    ChatListContent(
                        showSticky = showSticky,
                        stickyLayout = stickyLayout,
                        stickyDisplay = stickyDisplay,
                        stickyAlign = stickyAlign,
                        stickyCollapse = stickyCollapse,
                        onShowSticky = { scope.launch { settings.setShowStickyConversations(it) } },
                        onLayout = { showStickyLayoutDialog = true },
                        onDisplay = { showStickyDisplayDialog = true },
                        onAlign = { showStickyAlignDialog = true },
                        onCollapse = { scope.launch { settings.setShowStickyCollapseToggle(it) } },
                        topBlur = chatListTopBlur,
                        onTopBlur = { scope.launch { settings.setChatListTopBlur(it) } }
                    )
                }

                PAGE_STORAGE -> SettingsSubPage(
                    title = "存储",
                    onBack = ::popPage
                ) {
                    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
                        MxSettingsItem(
                            title = "清除图片缓存",
                            isTop = isTop, isBottom = isBottom,
                            onClick = {
                                imageLoader.memoryCache?.clear()
                                scope.launch {
                                    imageLoader.diskCache?.clear()
                                    UnoToast.show("已清除图片缓存")
                                }
                            },
                            showArrow = true
                        )
                    }
                }

                PAGE_ABOUT -> SettingsSubPage(
                    title = "关于",
                    onBack = ::popPage
                ) {
                    AboutContent(
                        onOpenProject = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL))
                                )
                            }.onFailure { UnoToast.show("无法打开项目主页") }
                        },
                        onReplayOnboarding = onReplayOnboarding
                    )
                }
            }
        }
        }
    }

    // ---------- 对话框（外观页）----------
    // ---------- 对话框（会话列表页）----------
        UnoActionSheet(visible = showStickyLayoutDialog, onDismiss = { showStickyLayoutDialog = false }, title = "置顶布局") {
            ThemeOption("单行横滑", stickyLayout == "single_line", {
                showStickyLayoutDialog = false
                scope.launch { settings.setStickyLayoutMode("single_line") }
            })
            ThemeOption("平铺", stickyLayout == "grid", {
                showStickyLayoutDialog = false
                scope.launch { settings.setStickyLayoutMode("grid") }
            })
            ThemeOption("列表", stickyLayout == "list", {
                showStickyLayoutDialog = false
                scope.launch { settings.setStickyLayoutMode("list") }
            })
        }

        UnoActionSheet(visible = showStickyDisplayDialog, onDismiss = { showStickyDisplayDialog = false }, title = "显示内容") {
            ThemeOption("仅头像", stickyDisplay == "no_name", {
                showStickyDisplayDialog = false
                scope.launch { settings.setStickyDisplayMode("no_name") }
            })
            ThemeOption("头像与名称", stickyDisplay == "with_name", {
                showStickyDisplayDialog = false
                scope.launch { settings.setStickyDisplayMode("with_name") }
            })
            ThemeOption("仅名称", stickyDisplay == "no_avatar", {
                showStickyDisplayDialog = false
                scope.launch { settings.setStickyDisplayMode("no_avatar") }
            })
        }

        UnoActionSheet(visible = showStickyAlignDialog, onDismiss = { showStickyAlignDialog = false }, title = "平铺对齐") {
            ThemeOption("居中", stickyAlign == "center", {
                showStickyAlignDialog = false
                scope.launch { settings.setStickyAlignment("center") }
            })
            ThemeOption("靠左", stickyAlign == "start", {
                showStickyAlignDialog = false
                scope.launch { settings.setStickyAlignment("start") }
            })
            ThemeOption("靠右", stickyAlign == "end", {
                showStickyAlignDialog = false
                scope.launch { settings.setStickyAlignment("end") }
            })
        }

        UnoActionSheet(visible = showMenuTriggerDialog, onDismiss = { showMenuTriggerDialog = false }, title = "触发方式") {
            ThemeOption("长按气泡", menuTrigger == "long_press", {
                showMenuTriggerDialog = false
                scope.launch { settings.setMenuTrigger("long_press") }
            })
            ThemeOption("单击气泡", menuTrigger == "single_click", {
                showMenuTriggerDialog = false
                scope.launch { settings.setMenuTrigger("single_click") }
            })
        }


    UnoConfirmDialog(
        visible = showLogoutDialog,
        onDismiss = { showLogoutDialog = false },
        title = "退出登录",
        message = "将清除本机登录凭证，下次打开需要重新登录。你的聊天记录不会被删除。",
        confirmLabel = "退出",
        onConfirm = {
            scope.launch {
                UnoApplication.instance.tokenDataStore.clear()
                onLogout()
            }
        },
        destructive = true
    )
}

// ------------------------------------------------------------
// 设置主页：账号卡 + 分类入口
// ------------------------------------------------------------
@Composable
private fun SettingsHomePage(
    onBack: () -> Unit,
    onOpenPage: (Int) -> Unit,
    onOpenBackground: (String, String) -> Unit,
    onLogoutClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current
    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(searchActive) {
        if (searchActive) {
            runCatching { searchFocusRequester.requestFocus() }
        }
    }
    val listState = rememberLazyListState()
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val liquidBackdrop = rememberLayerBackdrop {
        drawRect(colors.background)
        drawContent()
    }

    // 搜索过滤：标题或副标题命中即显示
    val q = query.trim()
    fun matches(title: String, subtitle: String): Boolean =
        q.isEmpty() || title.contains(q, true) || subtitle.contains(q, true)

    val personal = buildList {
        if (matches("外观与界面", "主题、布局、字体与个性化"))
            add(
                HomeEntry(
                    icon = Icons.Default.Palette,
                    tint = colors.primary,
                    title = "外观与界面",
                    subtitle = "主题、布局、字体与个性化",
                    onClick = { onOpenPage(PAGE_APPEARANCE) }
                )
            )
    }
    val feature = buildList {
        if (matches("会话列表", "置顶会话显示与布局"))
            add(
                HomeEntry(
                    icon = Icons.AutoMirrored.Filled.List,
                    tint = colors.tertiary,
                    title = "会话列表",
                    subtitle = "置顶会话显示与布局",
                    onClick = { onOpenPage(PAGE_CHAT_LIST) }
                )
            )
        if (matches("动画", "转场、缓动、时长与按压反馈"))
            add(
                HomeEntry(
                    icon = Icons.Default.AutoAwesome,
                    tint = colors.tertiary,
                    title = "动画",
                    subtitle = "转场、缓动、时长与按压反馈",
                    onClick = { onOpenPage(PAGE_ANIMATION) }
                )
            )
        if (matches("控制", "消息操作与实时连接"))
            add(
                HomeEntry(
                    icon = Icons.Default.Build,
                    tint = colors.secondary,
                    title = "控制",
                    subtitle = "消息操作与实时连接",
                    onClick = { onOpenPage(PAGE_MESSAGE) }
                )
            )
        if (matches("存储", "清除图片缓存"))
            add(
                HomeEntry(
                    icon = Icons.Default.Storage,
                    tint = colors.primary,
                    title = "存储",
                    subtitle = "清除图片缓存",
                    onClick = { onOpenPage(PAGE_STORAGE) }
                )
            )
    }
    val other = buildList {
        if (matches("关于", "版本信息、项目主页"))
            add(
                HomeEntry(
                    icon = Icons.Default.Info,
                    tint = colors.secondary,
                    title = "关于",
                    subtitle = "版本信息、项目主页",
                    onClick = { onOpenPage(PAGE_ABOUT) }
                )
            )
        if (matches("神必设置", "查看与提取登录凭证"))
            add(
                HomeEntry(
                    icon = Icons.Default.Settings,
                    tint = colors.tertiary,
                    title = "神必设置",
                    subtitle = "查看与提取登录凭证",
                    onClick = { onOpenPage(PAGE_SECRET) }
                )
            )
        if (matches("退出登录", "清除本机登录凭证"))
            add(
                HomeEntry(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    tint = colors.error,
                    title = "退出登录",
                    subtitle = "清除本机登录凭证",
                    onClick = onLogoutClick
                )
            )
    }
    val anyMatch = personal.isNotEmpty() || feature.isNotEmpty() || other.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize().background(pageBackgroundColor())) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                )
        ) {
            // mx 同款顶栏：圆形液态玻璃返回 + 裸文字标题 + 右上玻璃胶囊（搜索/信息），无遮罩
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp)
                    .zIndex(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnoSharedGlassIconButton(
                    onClick = {
                        if (searchActive) {
                            searchActive = false
                            query = ""
                        } else {
                            onBack()
                        }
                    },
                    icon = if (searchActive) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = if (searchActive) "关闭搜索" else "返回",
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    size = 48.dp,
                    navId = "uno.shared.back",
                    contentKey = if (searchActive) "close" else "back",
                    surfaceAlpha = 0.24f
                )
                Spacer(Modifier.width(12.dp))
                AnimatedContent(
                    targetState = searchActive,
                    transitionSpec = {
                        (fadeIn(animationSpec = Motion.tweenSpec(180, motionConfig, Motion.EmphasizedDecelerate)) +
                                scaleIn(
                                    initialScale = 0.94f,
                                    animationSpec = Motion.tweenSpec(180, motionConfig, Motion.EmphasizedDecelerate)
                                )) togetherWith
                                (fadeOut(animationSpec = Motion.tweenSpec(120, motionConfig, Motion.EmphasizedAccelerate)) +
                                        scaleOut(
                                            targetScale = 0.96f,
                                            animationSpec = Motion.tweenSpec(120, motionConfig, Motion.EmphasizedAccelerate)
                                        ))
                    },
                    label = "settings-home-search-toggle"
                ) { active ->
                    if (active) {
                        SettingsSearchTextField(
                            query = query,
                            onQueryChange = { query = it },
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                                .focusRequester(searchFocusRequester)
                        )
                    } else {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "设置",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .glassControl(
                                        shape = RoundedCornerShape(24.dp),
                                        liquidBackdrop = liquidBackdrop,
                                        hazeState = hazeState,
                                        useGlassBar = true,
                                        surfaceAlpha = 0.24f,
                                        staticHighlightAlpha = 0.6f
                                    ),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { searchActive = true }) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = "搜索设置",
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(onClick = { onOpenPage(PAGE_ABOUT) }) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = "关于 Uno",
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .layerBackdrop(liquidBackdrop)
                    .materialSource(hazeState),
                contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
            ) {

            if (personal.isNotEmpty()) {
                item(key = "group-personal") { MxHomeGroup("个性化", personal) }
            }
            if (feature.isNotEmpty()) {
                item(key = "group-feature") { MxHomeGroup("功能", feature) }
            }
            if (other.isNotEmpty()) {
                item(key = "group-other") { MxHomeGroup("其他", other) }
            }

            if (!anyMatch) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("没有找到相关设置", color = colors.onSurfaceVariant)
                    }
                }
            }
            }
        }
    }
}

/** 主页分类入口的数据：图标 + 图标色 + 标题 + 副标题 + 点击。 */
private data class HomeEntry(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)

/** 主页分类段：组标题 + 连续分段卡。 */
@Composable
private fun MxHomeGroup(header: String, items: List<HomeEntry>) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth()) {
        MxGroupHeader(header)
        MxSettingsGroup(count = items.size) { index, isTop, isBottom ->
            val item = items[index]
            MxSettingsItem(
                title = item.title,
                subtitle = item.subtitle,
                icon = item.icon,
                iconTint = item.tint,
                isTop = isTop,
                isBottom = isBottom,
                onClick = item.onClick,
                showArrow = true
            )
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** 搜索态顶栏输入框：胶囊形、无下划线。 */
@Composable
private fun SettingsSearchTextField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.clip(squircleShape(26.dp)),
        placeholder = { Text("搜索设置") },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        singleLine = true,
        shape = squircleShape(26.dp),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedContainerColor = colors.surfaceContainerHigh,
            unfocusedContainerColor = colors.surfaceContainerHigh
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { })
    )
}

/** 设置顶栏：返回 + 标题；右侧搜索按钮点击后展开搜索。 */
@Composable
private fun MxSettingsTopBar(
    title: String,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    isSearching: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UnoBarBackButton(onBack = onBack, navId = "uno.settings.back")
        Spacer(Modifier.size(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!isSearching) {
            UnoBarIconButton(
                onClick = onSearch,
                navId = "uno.settings.search",
                contentKey = "search"
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = "搜索",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------
// 子页面通用容器
// ------------------------------------------------------------

@Composable
private fun SettingsSubPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val floating = LocalSettingsFloatingTopBar.current
    val liquidEnabled = LocalSettingsLiquidGlass.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val liquidBackdrop = if (liquidEnabled) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else null

    // 内容列表（供普通 / 悬浮两种形态复用）
    val contentBody: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                content()
                Spacer(Modifier.height(28.dp))
            }
        }
    }

    if (floating && liquidBackdrop != null) {
        // 悬浮玻璃顶栏：顺序布局——顶栏在上，内容区占剩余空间。
        // 不再靠估算 statusBars+64dp 去下移覆盖式内容视口（高度稍有偏差就会
        // 让首组设置顶进顶栏被盖住）；内容区始终从顶栏下方开始，任何滚动位置都不重叠。
        // 顶栏玻璃返回按钮采样下方内容区 backdrop，保留折射与高光。
        Column(modifier = Modifier.fillMaxSize().background(pageBackgroundColor())) {
            LiquidSettingsTopBar(
                title = title,
                onBack = onBack,
                liquidBackdrop = liquidBackdrop,
                hazeState = hazeState
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
                    )
                    .layerBackdrop(liquidBackdrop)
                    .materialSource(hazeState)
            ) {
                contentBody()
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(pageBackgroundColor())
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            MxSettingsTopBar(title = title, onBack = onBack, onSearch = {}, isSearching = true)
            Box(modifier = Modifier.weight(1f)) { contentBody() }
        }
    }
}

/**
 * 液态玻璃悬浮顶栏：
 * 只有左侧返回按钮是液态玻璃圆形按钮，标题为裸文字，
 * 顶栏无背景、无渐变遮罩，不遮挡下方内容。
 */
@Composable
private fun LiquidSettingsTopBar(
    title: String,
    onBack: () -> Unit,
    liquidBackdrop: com.kyant.backdrop.Backdrop,
    hazeState: dev.chrisbanes.haze.HazeState
) {
    val colors = MaterialTheme.colorScheme
    val controlSize = 48.dp
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 56.dp)
                .padding(horizontal = 8.dp)
                .zIndex(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 返回：液态玻璃圆形按钮 + Mochi 共享顶部按钮形变
            UnoSharedGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                liquidBackdrop = liquidBackdrop,
                hazeState = hazeState,
                size = controlSize,
                navId = "uno.shared.back",
                contentKey = "back",
                surfaceAlpha = 0.24f
            )
            Spacer(Modifier.width(12.dp))
            // 标题：裸文字，无胶囊、无遮罩
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// ------------------------------------------------------------
// 各子页面内容
// ------------------------------------------------------------

// ------------------------------------------------------------
// 关于页：品牌主视觉 + 版本信息 + 开源入口（MD3e / Mochi 风格）
// ------------------------------------------------------------

@Composable
private fun AboutContent(
    onOpenProject: () -> Unit,
    onReplayOnboarding: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val versionText = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    Spacer(Modifier.height(8.dp))

    // 品牌主视觉：柔和渐变 + 超椭圆卡片 + 主题色光晕，深浅色自动协调
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(squircleShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.primaryContainer.copy(alpha = 0.85f),
                        colors.secondaryContainer.copy(alpha = 0.55f),
                        colors.surfaceContainerHigh
                    )
                )
            )
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), squircleShape(28.dp))
            .padding(vertical = 36.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        // 装饰光晕：不参与点击，纯视觉层次
        // 注意：Modifier.padding 不允许负值（会抛 Padding must be non-negative），
        // 溢出定位必须用 offset。
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 28.dp, y = (-36).dp)
                .size(160.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.08f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-32).dp, y = 48.dp)
                .size(140.dp)
                .clip(CircleShape)
                .background(colors.tertiary.copy(alpha = 0.07f))
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.10f))
                )
                BrandLogo(size = 72.dp)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Uno",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                ),
                color = colors.onSurface
            )
            Text(
                text = BuildConfig.APP_SUBTITLE,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurfaceVariant
            )
            // 版本胶囊
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerHighest.copy(alpha = 0.85f),
                border = androidx.compose.foundation.BorderStroke(
                    0.5.dp, colors.outlineVariant.copy(alpha = 0.6f)
                )
            ) {
                Text(
                    text = "v$versionText",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "为云湖打造的 Material 3 Expressive 客户端",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            // 技术栈标签
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Compose", "MD3e", "Mochi").forEach { tag ->
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }

    MxGroupHeader("信息")
    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "版本",
                subtitle = versionText,
                icon = Icons.Default.Info,
                iconTint = colors.primary,
                isTop = isTop, isBottom = isBottom,
                onClick = {
                    clipboard.setText(AnnotatedString("Uno v$versionText · ${BuildConfig.APPLICATION_ID}"))
                    UnoToast.show("已复制版本信息")
                },
                trailing = {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "复制版本信息",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            1 -> MxSettingsItem(
                title = "项目主页",
                subtitle = PROJECT_URL,
                icon = Icons.Default.Launch,
                iconTint = colors.primary,
                isTop = isTop, isBottom = isBottom,
                onClick = onOpenProject,
                showArrow = true
            )
            else -> MxSettingsItem(
                title = "重看引导页",
                subtitle = "重新查看新功能指引",
                icon = Icons.Default.PlayArrow,
                iconTint = colors.primary,
                isTop = isTop, isBottom = isBottom,
                onClick = onReplayOnboarding,
                showArrow = true
            )
        }
    }

    Spacer(Modifier.height(24.dp))
    Text(
        text = "开源、自由、持续打磨",
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

@Composable
private fun AppearanceContent(
    themeMode: String,
    loadingStyle: String,
    bubbleStyle: String,
    largeScreenMode: String,
    liquidGlassEnabled: Boolean,
    motionPresetLabel: String,
    onTheme: () -> Unit,
    onLoadingStyle: () -> Unit,
    onBubble: () -> Unit,
    onFont: () -> Unit,
    onBackground: () -> Unit,
    onLargeScreen: (Boolean) -> Unit,
    onAnimation: () -> Unit,
    onGlassPreview: () -> Unit,
    onBottomTabOrder: () -> Unit = {}
) {
    MxGroupHeader("显示")
    MxSettingsGroup(count = 4) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "主题", subtitle = themeModeLabel(themeMode),
                isTop = isTop, isBottom = isBottom, onClick = onTheme, showArrow = true
            )
            1 -> MxSettingsItem(
                title = "加载圈样式", subtitle = loadingStyleLabel(loadingStyle),
                isTop = isTop, isBottom = isBottom, onClick = onLoadingStyle, showArrow = true
            )
            2 -> MxSettingsItem(
                title = "气泡",
                subtitle = "${bubbleStyleLabel(bubbleStyle)} · 圆角、透明度与头像配色",
                isTop = isTop, isBottom = isBottom, onClick = onBubble, showArrow = true
            )
            else -> MxSettingsItem(
                title = "字体", subtitle = "系统字体或自定义字体",
                isTop = isTop, isBottom = isBottom, onClick = onFont, showArrow = true
            )
        }
    }

    MxGroupHeader("材质")
    // 背景模糊度已在「聊天背景」页与背景通透度放在一起，这里不再重复
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "液态玻璃",
            subtitle = if (liquidGlassEnabled) "已开启 · 开关、模糊度与实时预览" else "关闭（使用普通纯色材质）",
            isTop = isTop, isBottom = isBottom,
            onClick = onGlassPreview, showArrow = true
        )
    }

    MxGroupHeader("动效")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "动画",
            subtitle = "当前预设：$motionPresetLabel · 转场、缓动、时长与按压反馈",
            isTop = isTop, isBottom = isBottom,
            onClick = onAnimation, showArrow = true
        )
    }

    MxGroupHeader("布局")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "大屏模式",
                subtitle = if (largeScreenMode == "auto") "宽屏设备自动使用侧边导航栏" else "始终使用手机底部导航栏",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = largeScreenMode == "auto") },
                onClick = { onLargeScreen(largeScreenMode != "auto") }
            )
            else -> MxSettingsItem(
                title = "底栏与页面顺序",
                subtitle = "自定义底栏 Tab 与对应页面的排列顺序",
                isTop = isTop, isBottom = isBottom,
                onClick = onBottomTabOrder, showArrow = true
            )
        }
    }
    MxGroupHeader("聊天")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "聊天背景", subtitle = "设置全局背景",
            isTop = isTop, isBottom = isBottom, onClick = onBackground, showArrow = true
        )
    }
}

@Composable
private fun MessageContent(
    wsEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    testState: WsTestState,
    onTest: () -> Unit,
    menuTrigger: String = "long_press",
    swipeQuoteEnabled: Boolean = true,
    onSwipeQuoteToggle: (Boolean) -> Unit = {},
    onMenuTrigger: () -> Unit = {},
    onMenuCustom: () -> Unit = {},
    fingerprintUnlock: Boolean = false,
    biometricSupported: Boolean = true,
    onFingerprintToggle: (Boolean) -> Unit = {},
    nfcUnlock: Boolean = false,
    nfcSupported: Boolean = true,
    nfcCardCount: Int = 0,
    onOpenNfcCards: () -> Unit = {},
    splitUploadEnabled: Boolean = true,
    splitChunkMib: Float = 32f,
    splitThresholdMb: Float = 40f,
    onSplitUploadToggle: (Boolean) -> Unit = {},
    onChunkMibChange: (Float) -> Unit = {},
    onThresholdMbChange: (Float) -> Unit = {},
    screenshotHideSenderInfo: Boolean = false,
    screenshotHideMyInfo: Boolean = false,
    screenshotHideSessionInfo: Boolean = false,
    screenshotHideImages: Boolean = false,
    onOpenScreenshotSettings: () -> Unit = {},
    launchAnimationStyle: String = "scale",
    launchAnimationDuration: Float = 600f,
    groupShareCardBg: String = "",
    onOpenGroupShareBg: () -> Unit = {},
    onLaunchAnimationStyle: () -> Unit = {},
    onLaunchAnimationDuration: (Float) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    // WS 连接状态局部收集，避免连接抖动重组整个设置页
    val wsState by WebSocketManager.getInstance().state.collectAsState()
    MxGroupHeader("安全")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "指纹解锁",
                subtitle = if (!biometricSupported) {
                    "此设备未录入指纹或不支持生物识别"
                } else if (fingerprintUnlock) {
                    "已开启，启动 Uno 时需验证指纹"
                } else {
                    "开启后，每次启动需验证指纹"
                },
                icon = Icons.Default.Fingerprint,
                iconTint = if (fingerprintUnlock) colors.primary else colors.onSurfaceVariant,
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = fingerprintUnlock) },
                onClick = { onFingerprintToggle(!fingerprintUnlock) }
            )
            1 -> MxSettingsItem(
                title = "NFC 卡片解锁",
                subtitle = if (!nfcSupported) {
                    "此设备不支持或未开启 NFC"
                } else if (nfcCardCount == 0) {
                    "录入交通卡等卡片，贴卡即可解锁"
                } else {
                    "已录入 $nfcCardCount 张卡片${if (nfcUnlock) " · 已开启" else " · 未开启"}"
                },
                icon = Icons.Default.Nfc,
                iconTint = if (nfcUnlock && nfcCardCount > 0) colors.primary else colors.onSurfaceVariant,
                isTop = isTop, isBottom = isBottom,
                showArrow = true,
                onClick = onOpenNfcCards
            )
        }
    }

    MxGroupHeader("接收")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "实时消息",
            subtitle = wsStatusText(wsEnabled, wsState),
            isTop = isTop, isBottom = isBottom,
            trailing = { MxSwitch(checked = wsEnabled) },
            onClick = { onToggle(!wsEnabled) }
        )
    }

    MxGroupHeader("连接测试")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> {
                val resultText = when (testState) {
                    is WsTestState.Idle -> "点击下方按钮，用当前账号测试 WebSocket 连接"
                    is WsTestState.Testing -> "正在连接服务器…"
                    is WsTestState.Success -> "连接成功，耗时 ${testState.elapsedMs} ms"
                    is WsTestState.Failure -> "连接失败：${testState.reason}"
                }
                val resultColor = when (testState) {
                    is WsTestState.Success -> colors.primary
                    is WsTestState.Failure -> colors.error
                    else -> colors.onSurfaceVariant
                }
                MxSettingsItem(
                    title = "测试 WebSocket 连接",
                    subtitle = resultText,
                    isTop = isTop, isBottom = isBottom,
                    enabled = testState !is WsTestState.Testing,
                    onClick = onTest,
                    trailing = if (testState is WsTestState.Testing) {
                        { AppLoadingIndicator(modifier = Modifier.size(22.dp)) }
                    } else null,
                    showArrow = testState !is WsTestState.Testing
                )
            }
            else -> MxSettingsItem(
                title = "服务器", subtitle = BuildConfig.YHCHAT_WS_BASE,
                isTop = isTop, isBottom = isBottom
            )
        }
    }

    MxGroupHeader("消息操作")
    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "左滑引用消息",
                subtitle = if (swipeQuoteEnabled) {
                    "在消息内容区向左滑动即可引用该消息（头像不触发）"
                } else {
                    "已关闭左滑引用消息"
                },
                icon = Icons.Default.FormatQuote,
                iconTint = colors.primary,
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = swipeQuoteEnabled) },
                onClick = { onSwipeQuoteToggle(!swipeQuoteEnabled) }
            )
            1 -> MxSettingsItem(
                title = "触发方式",
                subtitle = menuTriggerLabel(menuTrigger),
                isTop = isTop, isBottom = isBottom,
                onClick = onMenuTrigger, showArrow = true
            )
            else -> MxSettingsItem(
                title = "消息菜单",
                subtitle = "圆角、模糊度、液态玻璃、选项排行与预览",
                isTop = isTop, isBottom = isBottom,
                onClick = onMenuCustom, showArrow = true
            )
        }
    }

    MxGroupHeader("传输")
    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "大文件自动分块",
                subtitle = if (splitUploadEnabled) {
                    "超过 ${splitThresholdMb.roundToInt()} MB 自动切块上传并发送 .splitfiles 清单"
                } else {
                    "关闭（始终整文件上传）"
                },
                icon = Icons.Default.Storage,
                iconTint = if (splitUploadEnabled) colors.primary else colors.onSurfaceVariant,
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = splitUploadEnabled) },
                onClick = { onSplitUploadToggle(!splitUploadEnabled) }
            )
            1 -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(settingsItemShape(isTop, isBottom))
                    .background(colors.surfaceContainerHigh)
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), settingsItemShape(isTop, isBottom))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("分块大小", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(Modifier.weight(1f))
                    UnoCounterText(
                        text = "${splitChunkMib.roundToInt()} MiB",
                        direction = rememberCounterDirection(splitChunkMib)
                    )
                }
                Text(
                    text = "每块大小（1–64 MiB）",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                UnoMochiSlider(
                    value = splitChunkMib,
                    onValueChange = onChunkMibChange,
                    valueRange = 1f..64f,
                    steps = 0
                )
            }
            else -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(settingsItemShape(isTop, isBottom))
                    .background(colors.surfaceContainerHigh)
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), settingsItemShape(isTop, isBottom))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("自动分块阈值", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Spacer(Modifier.weight(1f))
                    UnoCounterText(
                        text = "${splitThresholdMb.roundToInt()} MB",
                        direction = rememberCounterDirection(splitThresholdMb)
                    )
                }
                Text(
                    text = "文件大于该大小时启用分块（5–200 MB）",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                UnoMochiSlider(
                    value = splitThresholdMb,
                    onValueChange = onThresholdMbChange,
                    valueRange = 5f..200f,
                    steps = 0
                )
            }
        }
    }

    MxGroupHeader("截图")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        val enabledItems = buildList {
            if (screenshotHideSenderInfo) add("隐藏发送者")
            if (screenshotHideMyInfo) add("隐藏我的信息")
            if (screenshotHideSessionInfo) add("隐藏会话")
            if (screenshotHideImages) add("隐藏图片")
        }
        MxSettingsItem(
            title = "截图设置",
            subtitle = if (enabledItems.isEmpty()) {
                "生成聊天长截图时默认显示全部信息"
            } else {
                "已启用：${enabledItems.joinToString("、")}"
            },
            icon = Icons.Default.Image,
            iconTint = colors.primary,
            isTop = isTop,
            isBottom = isBottom,
            showArrow = true,
            onClick = onOpenScreenshotSettings
        )
    }

    MxGroupHeader("群聊分享")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        val currentBg = GroupShareCardBg.fromJson(groupShareCardBg)
        val bgLabel = when {
            currentBg.preset == "image" || currentBg.imageUri.isNotBlank() -> "自定义图片"
            currentBg.preset == "color" -> "自定义纯色 ${currentBg.color}"
            else -> GroupShareCardBg.PRESETS.firstOrNull { it.key == currentBg.preset }?.label ?: "纸白"
        }
        MxSettingsItem(
            title = "群分享名片背景",
            subtitle = "当前：$bgLabel · 更换并实时预览所有群聊分享图片",
            icon = Icons.Default.QrCode2,
            iconTint = colors.primary,
            isTop = isTop,
            isBottom = isBottom,
            showArrow = true,
            onClick = onOpenGroupShareBg
        )
    }

    MxGroupHeader("启动动画")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "动画样式",
                subtitle = launchAnimationLabel(launchAnimationStyle),
                isTop = isTop,
                isBottom = isBottom,
                showArrow = true,
                onClick = onLaunchAnimationStyle
            )
            else -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(settingsItemShape(isTop, isBottom))
                    .background(colors.surfaceContainerHigh)
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), settingsItemShape(isTop, isBottom))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "动画时长",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = "启动动画播放时长",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    UnoCounterText(
                        text = "${launchAnimationDuration.roundToInt()} ms",
                        direction = rememberCounterDirection(launchAnimationDuration)
                    )
                }
                Spacer(Modifier.height(8.dp))
                UnoMochiSlider(
                    value = launchAnimationDuration,
                    onValueChange = onLaunchAnimationDuration,
                    valueRange = 200f..2000f,
                    steps = 0
                )
            }
        }
    }
}

private fun launchAnimationLabel(style: String): String = when (style) {
    "fade" -> "淡入"
    "slide_up" -> "上滑"
    "none" -> "无动画"
    else -> "缩放"
}

/**
 * 启动动画样式选择弹窗（美化版）：
 * 渐变图标头 + 带说明的选项卡片 + 选中高亮与勾选，替代原生 AlertDialog 列表。
 */
@Composable
private fun LaunchAnimationStyleDialog(
    currentStyle: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val options = listOf(
        Triple("scale", "缩放", "从中心轻轻放大进入，更有仪式感"),
        Triple("fade", "淡入", "柔和渐显，安静自然"),
        Triple("slide_up", "上滑", "从底部轻轻滑入"),
        Triple("none", "无动画", "立即进入，不做过渡")
    )
    UnoMochiDialog(
        visible = true,
        onDismiss = onDismiss,
        title = "启动动画样式",
        message = "选择应用启动时的过渡效果",
        actions = persistentListOf(MochiDialogAction("关闭", MochiDialogActionRole.Cancel)),
        content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { (key, label, desc) ->
                        val selected = currentStyle == key
                        val shape = squircleShape(18.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(
                                    if (selected) colors.primaryContainer
                                    else colors.surfaceContainer.copy(alpha = 0.55f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.5.dp,
                                    color = if (selected) colors.primary
                                    else colors.outlineVariant.copy(alpha = 0.5f),
                                    shape = shape
                                )
                                .clickable {
                                    onSelect(key)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) colors.primary
                                        else colors.surfaceContainerHighest
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label.take(1),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                    color = if (selected) colors.onPrimary else colors.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                    color = if (selected) colors.onPrimaryContainer else colors.onSurface
                                )
                                Text(
                                    text = desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "已选择",
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
        }
    )
}

/**
 * 截图设置子页：管理生成聊天长截图时的默认隐藏项，与截图预览弹层共用同一份持久化偏好。
 */
@Composable
private fun ScreenshotSettingsContent(
    hideSenderInfo: Boolean,
    hideMyInfo: Boolean,
    hideSessionInfo: Boolean,
    hideImages: Boolean,
    onHideSenderInfo: (Boolean) -> Unit,
    onHideMyInfo: (Boolean) -> Unit,
    onHideSessionInfo: (Boolean) -> Unit,
    onHideImages: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    MxGroupHeader("生成截图时默认隐藏")
    MxSettingsGroup(count = 4) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "隐藏发送者信息",
                subtitle = "隐藏他人头像和昵称，匿名显示为「用户1」「用户2」",
                icon = Icons.Default.VisibilityOff,
                iconTint = if (hideSenderInfo) colors.primary else colors.onSurfaceVariant,
                isTop = isTop,
                isBottom = isBottom,
                trailing = { MxSwitch(checked = hideSenderInfo) },
                onClick = { onHideSenderInfo(!hideSenderInfo) }
            )
            1 -> MxSettingsItem(
                title = "隐藏我的信息",
                subtitle = "生成截图时隐藏自己的头像",
                icon = Icons.Default.VisibilityOff,
                iconTint = if (hideMyInfo) colors.primary else colors.onSurfaceVariant,
                isTop = isTop,
                isBottom = isBottom,
                trailing = { MxSwitch(checked = hideMyInfo) },
                onClick = { onHideMyInfo(!hideMyInfo) }
            )
            2 -> MxSettingsItem(
                title = "隐藏会话信息",
                subtitle = "隐藏会话头像、名称与会话 ID，只显示「会话」",
                icon = Icons.Default.VisibilityOff,
                iconTint = if (hideSessionInfo) colors.primary else colors.onSurfaceVariant,
                isTop = isTop,
                isBottom = isBottom,
                trailing = { MxSwitch(checked = hideSessionInfo) },
                onClick = { onHideSessionInfo(!hideSessionInfo) }
            )
            else -> MxSettingsItem(
                title = "隐藏图片",
                subtitle = "图片与表情在截图中以文字占位显示",
                icon = Icons.Default.Image,
                iconTint = if (hideImages) colors.primary else colors.onSurfaceVariant,
                isTop = isTop,
                isBottom = isBottom,
                trailing = { MxSwitch(checked = hideImages) },
                onClick = { onHideImages(!hideImages) }
            )
        }
    }
    Text(
        text = "这些选项会作为生成截图的默认状态，在截图预览弹层里也可以临时切换；修改后会自动保存。",
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
    )
}

private fun menuTriggerLabel(v: String): String = if (v == "single_click") "单击气泡" else "长按气泡"

// ------------------------------------------------------------
// 外观子页：底栏与页面顺序（上下箭头调整 Tab 与对应页面顺序）
// ------------------------------------------------------------
private val BOTTOM_TAB_META = listOf(
    0 to "会话",
    1 to "通讯录",
    2 to "社区",
    3 to "发现",
    4 to "我"
)

@Composable
private fun BottomTabOrderContent(
    order: String,
    onOrderChange: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ordered = remember(order) {
        val parsed = order.split(',').mapNotNull { it.trim().toIntOrNull() }
            .distinct().filter { (0..4).contains(it) }
        (parsed + BOTTOM_TAB_META.map { it.first }.filter { it !in parsed })
    }

    MxGroupHeader("排列顺序（点击上下箭头调整）")
    MxSettingsGroup(count = ordered.size) { index, isTop, isBottom ->
        val key = ordered[index]
        val label = BOTTOM_TAB_META.firstOrNull { it.first == key }?.second ?: "页面 $key"
        MxSettingsItem(
            title = label,
            subtitle = "第 ${index + 1} 个 Tab",
            isTop = isTop, isBottom = isBottom,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.KeyboardArrowUp, "上移",
                        tint = if (index > 0) colors.primary else colors.outlineVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = index > 0) {
                                val swapped = ordered.toMutableList().apply {
                                    val t = this[index - 1]
                                    this[index - 1] = this[index]
                                    this[index] = t
                                }
                                onOrderChange(swapped.joinToString(","))
                            }
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Default.KeyboardArrowDown, "下移",
                        tint = if (index < ordered.lastIndex) colors.primary else colors.outlineVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = index < ordered.lastIndex) {
                                val swapped = ordered.toMutableList().apply {
                                    val t = this[index + 1]
                                    this[index + 1] = this[index]
                                    this[index] = t
                                }
                                onOrderChange(swapped.joinToString(","))
                            }
                    )
                }
            },
            onClick = {}
        )
    }

    if (order.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = "顺序修改后即时生效，底栏图标与对应页面会一起调整",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(8.dp))
        MxSettingsGroup(count = 1) { _, isTop, isBottom ->
            MxSettingsItem(
                title = "恢复默认顺序",
                subtitle = "会话 · 通讯录 · 社区 · 发现 · 我",
                isTop = isTop, isBottom = isBottom,
                onClick = { onOrderChange("") }
            )
        }
    }
}

// ------------------------------------------------------------
// 安全子页：NFC 卡片解锁（录入可信卡片 UID 后贴卡解锁）
// ------------------------------------------------------------
@Composable
private fun NfcCardsContent(
    enabled: Boolean,
    supported: Boolean,
    cards: List<NfcCard>,
    onToggle: (Boolean) -> Unit,
    onCardScanned: (NfcCardTag) -> Unit,
    onRename: (String, String) -> Unit,
    onRemove: (String) -> Unit,
    successSoundUri: String? = null,
    onSoundUriChange: (String?) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val activity = context as? Activity
    var enrolling by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var renameTarget by remember { mutableStateOf<NfcCard?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showSoundDialog by remember { mutableStateOf(false) }
    val soundPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onSoundUriChange(uri.toString())
        }
    }

    DisposableEffect(enrolling, activity, successSoundUri) {
        if (!enrolling || activity == null) {
            onDispose { }
        } else {
            val stop = listenNfcCards(
                activity = activity,
                onCard = { card ->
                    enrolling = false
                    playNfcSuccessSound(context, successSoundUri)
                    statusText = "已录入卡片 ${card.uid}"
                    onCardScanned(card)
                },
                onError = { err ->
                    enrolling = false
                    statusText = err
                }
            )
            onDispose { stop() }
        }
    }

    MxGroupHeader("开关")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "NFC 卡片解锁",
            subtitle = if (!supported) {
                "此设备不支持或未开启 NFC"
            } else if (cards.isEmpty()) {
                "请先录入至少一张卡片"
            } else if (enabled) {
                "已开启，启动 Uno 时贴卡即可解锁"
            } else {
                "已录入 ${cards.size} 张卡片，开启后贴卡解锁"
            },
            icon = Icons.Default.Nfc,
            iconTint = if (enabled && cards.isNotEmpty()) colors.primary else colors.onSurfaceVariant,
            isTop = isTop, isBottom = isBottom,
            trailing = {
                MxSwitch(
                    checked = enabled && cards.isNotEmpty(),
                    enabled = supported && cards.isNotEmpty()
                )
            },
            onClick = { onToggle(!enabled) }
        )
    }

    MxGroupHeader("录入卡片")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = if (enrolling) "等待读取卡片…" else "录入新卡片",
            subtitle = when {
                !supported -> "此设备不支持或未开启 NFC"
                enrolling -> "将交通卡等 NFC 卡片贴近手机背面"
                else -> "仅读取卡片 UID，不读取卡内余额或交易信息"
            },
            icon = Icons.Default.Add,
            iconTint = if (enrolling) colors.primary else colors.onSurfaceVariant,
            isTop = isTop, isBottom = isBottom,
            trailing = if (enrolling) {
                { TextButton(onClick = { enrolling = false }) { Text("取消") } }
            } else null,
            onClick = if (enrolling) null else {
                {
                    if (!supported) {
                        UnoToast.show("此设备不支持或未开启 NFC")
                    } else {
                        statusText = null
                        enrolling = true
                    }
                }
            }
        )
    }

    MxGroupHeader("刷卡音效")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "刷卡成功音效",
            subtitle = if (successSoundUri.isNullOrBlank()) {
                "默认：刷卡成功"
            } else {
                "自定义音频（点击可切换）"
            },
            icon = Icons.Default.PlayArrow,
            iconTint = if (!successSoundUri.isNullOrBlank()) colors.primary else colors.onSurfaceVariant,
            isTop = isTop, isBottom = isBottom,
            trailing = {
                IconButton(onClick = { playNfcSuccessSound(context, successSoundUri) }) {
                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = "试听",
                        modifier = Modifier.size(18.dp)
                    )
                }
            },
            onClick = { showSoundDialog = true }
        )
    }

    if (statusText != null) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = statusText.orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = colors.primary,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }

    MxGroupHeader("已录入卡片（${cards.size}）")
    if (cards.isEmpty()) {
        Text(
            text = "还没有录入卡片。点击上方「录入新卡片」，再把交通卡贴近手机背面即可。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    } else {
        MxSettingsGroup(count = cards.size) { index, isTop, isBottom ->
            val card = cards[index]
            MxSettingsItem(
                title = card.name,
                subtitle = buildString {
                    append("UID ").append(card.uid)
                    if (card.techLabel.isNotBlank()) append(" · ").append(card.techLabel)
                },
                icon = Icons.Default.Nfc,
                iconTint = colors.onSurfaceVariant,
                isTop = isTop, isBottom = isBottom,
                trailing = {
                    Row {
                        IconButton(onClick = {
                            renameTarget = card
                            renameText = card.name
                        }) {
                            Icon(
                                Icons.Default.Edit,
                                contentDescription = "重命名",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { onRemove(card.uid) }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "删除",
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )
        }
    }

        UnoActionSheet(visible = renameTarget != null, onDismiss = { renameTarget = null }, title = "重命名卡片") {
            UnoTextField(
                value = renameText,
                onValueChange = { renameText = it },
                placeholder = "卡片名称",
                singleLine = true
            )
            UnoButton(
                text = "保存",
                onClick = {
                    renameTarget?.let { onRename(it.uid, renameText) }
                    renameTarget = null
                },
                style = UnoButtonStyle.Filled,
                modifier = Modifier.fillMaxWidth()
            )
        }

        UnoActionSheet(visible = showSoundDialog, onDismiss = { showSoundDialog = false }, title = "刷卡成功音效") {
            UnoActionSheetItem(
                text = "默认：刷卡成功",
                onClick = {
                    onSoundUriChange(null)
                    showSoundDialog = false
                }
            )
            UnoActionSheetItem(
                text = "选择本地音频…",
                onClick = {
                    showSoundDialog = false
                    soundPicker.launch(arrayOf("audio/*"))
                }
            )
        }
}

// ------------------------------------------------------------
// 会话列表子页：置顶会话显示设置
// ------------------------------------------------------------
@Composable
private fun ChatListContent(
    showSticky: Boolean,
    stickyLayout: String,
    stickyDisplay: String,
    stickyAlign: String,
    stickyCollapse: Boolean,
    onShowSticky: (Boolean) -> Unit,
    onLayout: () -> Unit,
    onDisplay: () -> Unit,
    onAlign: () -> Unit,
    onCollapse: (Boolean) -> Unit,
    topBlur: Boolean = true,
    onTopBlur: (Boolean) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    MxGroupHeader("外观")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "顶部模糊",
            subtitle = if (topBlur) "滚动时顶栏透出模糊的会话内容" else "关闭（顶栏为纯色背景）",
            icon = Icons.Default.Palette,
            iconTint = if (topBlur) colors.primary else colors.onSurfaceVariant,
            isTop = isTop, isBottom = isBottom,
            trailing = { MxSwitch(checked = topBlur) },
            onClick = { onTopBlur(!topBlur) }
        )
    }

    MxGroupHeader("置顶会话")
    MxSettingsGroup(count = 5) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "显示置顶会话",
                subtitle = if (showSticky) "在会话列表顶部单独展示" else "关闭",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = showSticky) },
                onClick = { onShowSticky(!showSticky) }
            )
            1 -> MxSettingsItem(
                title = "布局",
                subtitle = stickyLayoutLabel(stickyLayout),
                isTop = isTop, isBottom = isBottom,
                enabled = showSticky, onClick = onLayout, showArrow = true
            )
            2 -> MxSettingsItem(
                title = "显示内容",
                subtitle = stickyDisplayLabel(stickyDisplay),
                isTop = isTop, isBottom = isBottom,
                enabled = showSticky, onClick = onDisplay, showArrow = true
            )
            3 -> MxSettingsItem(
                title = "对齐方式",
                subtitle = stickyAlignLabel(stickyAlign),
                isTop = isTop, isBottom = isBottom,
                enabled = showSticky && stickyLayout == "grid",
                onClick = onAlign, showArrow = true
            )
            else -> MxSettingsItem(
                title = "可折叠",
                subtitle = if (stickyCollapse) "列表布局下可展开/收起" else "始终展开",
                isTop = isTop, isBottom = isBottom,
                enabled = showSticky && stickyLayout == "list",
                trailing = { MxSwitch(checked = stickyCollapse) },
                onClick = { onCollapse(!stickyCollapse) }
            )
        }
    }
}

private fun stickyLayoutLabel(v: String): String = when (v) {
    "grid" -> "平铺"
    "list" -> "列表"
    else -> "单行横滑"
}

private fun stickyDisplayLabel(v: String): String = when (v) {
    "with_name" -> "头像与名称"
    "no_avatar" -> "仅名称"
    else -> "仅头像"
}

private fun stickyAlignLabel(v: String): String = when (v) {
    "start" -> "靠左"
    "end" -> "靠右"
    else -> "居中"
}

// ------------------------------------------------------------
// 对话框选项 + 复用组件（沿用原版式）
// ------------------------------------------------------------

/**
 * 设置页预览区共用的聊天背景层：铺用户当前生效的聊天背景图，
 * 与聊天页一致地按裁剪与低透明度叠加；未设置背景时可显示彩色采样源，
 * 保证液态玻璃预览仍能看出折射效果。
 */
@Composable
private fun PreviewChatBackground(
    backgroundUrl: String,
    modifier: Modifier = Modifier,
    fallbackSamples: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(colors.background)) {
        if (backgroundUrl.isNotBlank()) {
            val bgModel = rememberChatBackgroundModel(backgroundUrl)
            AsyncImage(
                model = bgModel,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = LocalChatBackgroundOpacity.current,
                modifier = Modifier.matchParentSize().chatBackgroundBlur()
            )
        } else if (fallbackSamples) {
            Box(
                Modifier.fillMaxSize(0.55f).clip(CircleShape)
                    .background(colors.primary).align(Alignment.TopStart)
            )
            Box(
                Modifier.fillMaxSize(0.45f).clip(CircleShape)
                    .background(colors.tertiary).align(Alignment.BottomEnd)
            )
        }
    }
}

/**
 * 主题颜色：按 Mochi 的 ThemeController 生成整套主题色。
 * 支持种子色板与自定义取色、壁纸取色、6 种配色风格、对比度、纯黑深色与带色表面，
 * 并排展示当前色板与浅/深迷你界面实时对比。
 */
@Composable
private fun ThemePreviewContent(
    currentMode: String,
    seedColor: Long,
    paletteStyle: String,
    useWallpaper: Boolean,
    contrastLevel: Double,
    pureBlackDark: Boolean,
    tonalSurfaces: Boolean,
    backgroundUrl: String,
    onSelect: (String) -> Unit,
    onSeedChange: (Long) -> Unit,
    onStyleChange: (String) -> Unit,
    onWallpaperChange: (Boolean) -> Unit,
    onContrastChange: (Double) -> Unit,
    onPureBlackChange: (Boolean) -> Unit,
    onTonalSurfacesChange: (Boolean) -> Unit
) {
    val modeIndex = when (currentMode) {
        ThemeMode.SYSTEM -> 0
        ThemeMode.LIGHT -> 1
        else -> 2
    }
    val styleIndex = UNO_PALETTE_STYLES.indexOf(paletteStyle).coerceAtLeast(0)
    val activeSeed = unoSeedColorOf(seedColor)
    val seeds = remember { persistentListOf(UnoPrimary, *MochiSeedPaletteDefaults.Seeds.toTypedArray()) }
    val listColors = unoMochiListColors()
    val supportsWallpaper = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    MxGroupHeader("外观模式")
    UnoSegmentedControl(
        selectedIndex = modeIndex,
        onSelect = { onSelect(listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)[it]) },
        items = persistentListOf("跟随系统", "浅色", "深色"),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )
    val effectiveDark = when (currentMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    Text(
        text = "当前生效：${if (effectiveDark) "深色" else "浅色"}配色",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)
    )

    MxGroupHeader("主题颜色")
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MochiSeedPalette(
            selected = if (useWallpaper) null else activeSeed,
            onSelect = { color -> onSeedChange(color.toArgb().toLong() and 0xFFFFFFFFL) },
            seeds = seeds,
            style = unoPaletteStyleOf(paletteStyle)
        )
        Text(
            text = when {
                useWallpaper -> "当前跟随系统壁纸色（Monet）"
                seedColor == UNO_DEFAULT_SEED_COLOR -> "当前使用 Uno 默认紫色 #%06X".format(activeSeed.toArgb() and 0xFFFFFF)
                else -> "当前主题色 #%06X".format(seedColor and 0xFFFFFFL)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    MxGroupHeader("配色风格")
    UnoSegmentedControl(
        selectedIndex = styleIndex,
        onSelect = { onStyleChange(UNO_PALETTE_STYLES[it]) },
        items = UNO_PALETTE_STYLE_LABELS.toImmutableList(),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )

    MxGroupHeader("配色微调")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        if (supportsWallpaper) {
            MochiListRow(
                title = "从壁纸取色",
                subtitle = "跟随系统壁纸主色，选择颜色会自动关闭",
                trailing = { MochiSwitch(useWallpaper, onWallpaperChange) },
                colors = listColors
            )
        }
        MochiListRow(
            title = "带色表面",
            subtitle = "浅色模式下卡片带主题色调，分组标题使用主题色",
            trailing = { MochiSwitch(tonalSurfaces, onTonalSurfacesChange) },
            colors = listColors
        )
        MochiListRow(
            title = "纯黑背景",
            subtitle = "深色模式下使用纯黑画布，适合 OLED 屏幕",
            trailing = { MochiSwitch(pureBlackDark, onPureBlackChange) },
            colors = listColors
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("对比度", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                UnoCounterText(
                    text = String.format("%+.2f", contrastLevel),
                    direction = rememberCounterDirection(contrastLevel.toFloat())
                )
            }
            Spacer(Modifier.height(6.dp))
            UnoMochiSlider(
                value = contrastLevel.toFloat(),
                onValueChange = { onContrastChange(it.toDouble()) },
                valueRange = -0.5f..1.0f,
                steps = 5
            )
        }
    }

    if (seedColor != UNO_DEFAULT_SEED_COLOR || useWallpaper || paletteStyle != UNO_DEFAULT_PALETTE_STYLE ||
        contrastLevel != 0.0 || pureBlackDark || tonalSurfaces
    ) {
        Spacer(Modifier.height(12.dp))
        MochiButton(
            onClick = {
                onSeedChange(UNO_DEFAULT_SEED_COLOR)
                onWallpaperChange(false)
                onStyleChange(UNO_DEFAULT_PALETTE_STYLE)
                onContrastChange(0.0)
                onPureBlackChange(false)
                onTonalSurfacesChange(false)
            },
            style = MochiButtonStyle.Tonal,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        ) {
            Text("恢复默认主题")
        }
    }

    MxGroupHeader("主题色板")
    ThemePaletteShowcase(
        mode = if (currentMode == ThemeMode.LIGHT) ThemeMode.LIGHT else ThemeMode.DARK,
        seedColor = seedColor,
        paletteStyle = paletteStyle,
        useWallpaper = useWallpaper,
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark,
        tonalSurfaces = tonalSurfaces,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    )

    MxGroupHeader("效果预览")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(modifier = Modifier.weight(1f)) {
            ThemePreviewCard(
                mode = ThemeMode.LIGHT,
                seedColor = seedColor,
                paletteStyle = paletteStyle,
                useWallpaper = useWallpaper,
                contrastLevel = contrastLevel,
                pureBlackDark = pureBlackDark,
                tonalSurfaces = tonalSurfaces,
                backgroundUrl = backgroundUrl,
                caption = "浅色",
                selected = currentMode == ThemeMode.LIGHT,
                onClick = { onSelect(ThemeMode.LIGHT) }
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            ThemePreviewCard(
                mode = ThemeMode.DARK,
                seedColor = seedColor,
                paletteStyle = paletteStyle,
                useWallpaper = useWallpaper,
                contrastLevel = contrastLevel,
                pureBlackDark = pureBlackDark,
                tonalSurfaces = tonalSurfaces,
                backgroundUrl = backgroundUrl,
                caption = "深色",
                selected = currentMode == ThemeMode.DARK,
                onClick = { onSelect(ThemeMode.DARK) }
            )
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(
        text = "色板由 Mochi 主题引擎实时生成，点击彩虹色块可自定义任意主题色",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
    )
}

/** 当前生成的语义色板 + 表面层级，随种子色 / 风格 / 对比度实时联动 */
@Composable
private fun ThemePaletteShowcase(
    mode: String,
    seedColor: Long,
    paletteStyle: String,
    useWallpaper: Boolean,
    contrastLevel: Double,
    pureBlackDark: Boolean,
    tonalSurfaces: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = unoColorSchemeFor(
        themeMode = mode,
        seedColor = seedColor,
        paletteStyle = paletteStyle,
        useWallpaper = useWallpaper,
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark,
        tonalSurfaces = tonalSurfaces
    )
    val swatches = remember(cs) {
        listOf(
            "主色" to cs.primary,
            "主色容器" to cs.primaryContainer,
            "辅助色" to cs.secondary,
            "辅助容器" to cs.secondaryContainer,
            "第三色" to cs.tertiary,
            "第三容器" to cs.tertiaryContainer
        )
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(cs.surfaceContainerLow)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            swatches.take(3).forEach { (label, color) ->
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            swatches.drop(3).forEach { (label, color) ->
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(color)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(cs.outlineVariant.copy(alpha = 0.35f))
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val levels = listOf(
                cs.surfaceContainerLowest, cs.surfaceContainerLow, cs.surfaceContainer,
                cs.surfaceContainerHigh, cs.surfaceContainerHighest
            )
            levels.forEach { color ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(18.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(color)
                )
            }
        }
    }
}

/** 单张主题预览卡：局部套用目标配色，渲染迷你顶栏 + 消息气泡 + 开关项 */
@Composable
private fun ThemePreviewCard(
    mode: String,
    seedColor: Long,
    paletteStyle: String,
    useWallpaper: Boolean,
    contrastLevel: Double,
    pureBlackDark: Boolean,
    tonalSurfaces: Boolean,
    backgroundUrl: String,
    caption: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val outer = MaterialTheme.colorScheme
    val cs = unoColorSchemeFor(
        themeMode = mode,
        seedColor = seedColor,
        paletteStyle = paletteStyle,
        useWallpaper = useWallpaper,
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark,
        tonalSurfaces = tonalSurfaces
    )
    MaterialTheme(colorScheme = cs) {
        val c = MaterialTheme.colorScheme
        Column {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) c.primary else c.outlineVariant,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable(onClick = onClick),
                color = c.surfaceContainerLow
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // 迷你顶栏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceContainer)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(c.primary)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("消息", style = MaterialTheme.typography.labelLarge, color = c.onSurface)
                    }
                    // 迷你消息区：铺用户当前聊天背景
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        PreviewChatBackground(backgroundUrl, modifier = Modifier.matchParentSize())
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.surfaceContainerHigh)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .fillMaxWidth(0.8f)
                            ) {
                                Text("你好呀", style = MaterialTheme.typography.bodySmall, color = c.onSurface)
                            }
                            Box(
                                Modifier
                                    .align(Alignment.End)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.primary)
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text("在吗？", style = MaterialTheme.typography.bodySmall, color = c.onPrimary)
                            }
                        }
                    }
                    // 迷你底栏
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surfaceContainer)
                            .padding(vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(c.primary))
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(c.onSurfaceVariant.copy(alpha = 0.4f)))
                        Box(Modifier.size(7.dp).clip(RoundedCornerShape(4.dp)).background(c.onSurfaceVariant.copy(alpha = 0.4f)))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    caption,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) outer.primary else outer.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (selected) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = outer.primary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** 加载圈样式选择：每项右侧实时播放对应动画 */
@Composable
private fun LoadingStylePickerContent(
    current: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    MxGroupHeader("加载圈样式")
    MxSettingsGroup(count = LoadingStyleOptions.size) { index, isTop, isBottom ->
        val (key, label) = LoadingStyleOptions[index]
        MxSettingsItem(
            title = label,
            subtitle = if (key == current) "当前使用中" else "点击切换",
            isTop = isTop, isBottom = isBottom,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLoadingIndicator(modifier = Modifier.size(28.dp), color = colors.primary, style = key)
                    if (key == current) {
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.Default.Check, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                    }
                }
            },
            onClick = { onSelect(key) }
        )
    }
}

private fun loadingStyleLabel(style: String): String =
    LoadingStyleOptions.firstOrNull { it.first == style }?.second ?: "形变（MD3 Expressive）"

@Composable
private fun ThemeOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun themeModeLabel(mode: String): String = when (mode) {
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.SYSTEM -> "跟随系统"
    else -> "深色"
}

private fun bubbleStyleLabel(style: String): String = when (style) {
    BubbleStyle.CLASSIC -> "Telegram"
    BubbleStyle.MX -> "Murexide"
    else -> "Uno 原创"
}

private fun wsStatusText(enabled: Boolean, state: WebSocketManager.WsState): String = when {
    !enabled -> "已关闭，只在下拉刷新时更新"
    state is WebSocketManager.WsState.Connected -> "已连接，新消息会自动推送"
    state is WebSocketManager.WsState.Connecting -> "正在连接…"
    state is WebSocketManager.WsState.Failed -> "未连接（${state.reason}）"
    else -> "未连接"
}

/** 带数值标签与说明的滑块行，用于动效强度 / 玻璃模糊等连续设置。 */

/** 滑块行：带分段圆角背景。 */
@Composable
internal fun MxSliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    description: String,
    enabled: Boolean = true,
    isTop: Boolean = false,
    isBottom: Boolean = false,
    onValueChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = settingsItemShape(isTop, isBottom)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) colors.onSurface else colors.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            UnoCounterText(
                text = valueLabel,
                direction = rememberCounterDirection(value),
                color = if (enabled) colors.primary else colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        UnoMochiSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 动效强度：0=关闭，0.5=舒缓，1=标准，1.5=浓郁 */
private fun motionIntensityLabel(value: Float): String = when {
    value <= 0.01f -> "关闭"
    value < 0.75f -> "舒缓"
    value < 1.25f -> "标准"
    else -> "浓郁"
}

/** 玻璃模糊：0=无，1=标准，2=强，显示为百分比 */
private fun glassBlurLabel(value: Float): String = when {
    value <= 0.01f -> "无"
    else -> "${(value * 100).toInt()}%"
}

// ------------------------------------------------------------
// 气泡风格预览：用与聊天页一致的形状逻辑，收发各一条示例消息
// ------------------------------------------------------------

@Composable
private fun BubblePreviewContent(
    style: String,
    cornerRadius: Float,
    opacity: Float,
    avatarTheme: Boolean,
    showMyAvatar: Boolean,
    showTags: Boolean,
    myAvatarUrl: String,
    maxWidth: Float,
    padding: Float,
    spacing: Float,
    showTime: Boolean,
    showSender: Boolean,
    backgroundUrl: String,
    onSelect: (String) -> Unit,
    onCornerChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onAvatarTheme: (Boolean) -> Unit,
    onShowMyAvatar: (Boolean) -> Unit,
    onShowTags: (Boolean) -> Unit,
    onMaxWidthChange: (Float) -> Unit,
    onPaddingChange: (Float) -> Unit,
    onSpacingChange: (Float) -> Unit,
    onShowTime: (Boolean) -> Unit,
    onShowSender: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isUno = style == BubbleStyle.UNO
    val isMx = style == BubbleStyle.MX

    MxGroupHeader("实时预览")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
    ) {
        PreviewChatBackground(backgroundUrl, modifier = Modifier.matchParentSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(spacing.dp)
        ) {
            PreviewBubbleSamples.forEach { sample ->
                PreviewBubble(
                    sample = sample,
                    isUno = isUno,
                    isMx = isMx,
                    cornerRadius = cornerRadius,
                    opacity = opacity,
                    avatarTheme = avatarTheme,
                    showMyAvatar = showMyAvatar,
                    showTags = showTags,
                    myAvatarUrl = myAvatarUrl,
                    maxWidth = maxWidth,
                    padding = padding,
                    showTime = showTime,
                    showSender = showSender
                )
            }
        }
    }

    MxGroupHeader("气泡样式")
    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "Uno 原创",
                subtitle = "单侧收角卡片 · 三角尾巴 · 实心主色气泡",
                isTop = isTop, isBottom = isBottom,
                trailing = if (isUno) {{ Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary) }} else null,
                onClick = { onSelect(BubbleStyle.UNO) }
            )
            1 -> MxSettingsItem(
                title = "Telegram",
                subtitle = "经典圆角 · 弯曲尖角尾巴 · 浅绿/白气泡",
                isTop = isTop, isBottom = isBottom,
                trailing = if (!isUno && !isMx) {{ Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary) }} else null,
                onClick = { onSelect(BubbleStyle.CLASSIC) }
            )
            else -> MxSettingsItem(
                title = "Murexide",
                subtitle = "四分之一圆尾巴 · 组内粘连 · 悬浮头像",
                isTop = isTop, isBottom = isBottom,
                trailing = if (isMx) {{ Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary) }} else null,
                onClick = { onSelect(BubbleStyle.MX) }
            )
        }
    }

    MxGroupHeader("气泡外观")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        if (index == 0) {
            MxSliderRow(
                title = "气泡圆角",
                value = cornerRadius,
                valueRange = 0f..24f,
                steps = 23,
                valueLabel = "${cornerRadius.toInt()}dp",
                description = "调整气泡四个角的圆角大小（0–24dp）",
                isTop = isTop, isBottom = isBottom,
                onValueChange = onCornerChange
            )
        } else {
            MxSliderRow(
                title = "气泡不透明度",
                value = opacity,
                valueRange = 0.4f..1f,
                steps = 5,
                valueLabel = "${(opacity * 100).toInt()}%",
                description = "让聊天背景透过气泡显示（40%–100%）",
                isTop = isTop, isBottom = isBottom,
                onValueChange = onOpacityChange
            )
        }
    }

    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "跟随头像配色",
                subtitle = "根据发送者头像的主色，为气泡生成独立主题",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = avatarTheme) },
                onClick = { onAvatarTheme(!avatarTheme) }
            )
            1 -> MxSettingsItem(
                title = "显示我的头像",
                subtitle = "在我发送的消息气泡旁显示我的头像",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = showMyAvatar) },
                onClick = { onShowMyAvatar(!showMyAvatar) }
            )
            else -> MxSettingsItem(
                title = "显示用户标签",
                subtitle = "在发送者名称旁显示 Ta 的标签",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = showTags) },
                onClick = { onShowTags(!showTags) }
            )
        }
    }

    MxGroupHeader("尺寸与留白")
    MxSettingsGroup(count = 3) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSliderRow(
                title = "气泡最大宽度",
                value = maxWidth,
                valueRange = 0.55f..1f,
                steps = 8,
                valueLabel = "${(maxWidth * 100).toInt()}%",
                description = "气泡占屏幕宽度的比例",
                isTop = isTop, isBottom = isBottom,
                onValueChange = onMaxWidthChange
            )
            1 -> MxSliderRow(
                title = "气泡内边距",
                value = padding,
                valueRange = 6f..18f,
                steps = 11,
                valueLabel = "${padding.toInt()}dp",
                description = "气泡内容与边缘的留白",
                isTop = isTop, isBottom = isBottom,
                onValueChange = onPaddingChange
            )
            else -> MxSliderRow(
                title = "消息间距",
                value = spacing,
                valueRange = 0f..18f,
                steps = 17,
                valueLabel = "${spacing.toInt()}dp",
                description = "相邻消息之间的纵向间距",
                isTop = isTop, isBottom = isBottom,
                onValueChange = onSpacingChange
            )
        }
    }

    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "显示消息时间",
                subtitle = "在气泡内显示发送时间",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = showTime) },
                onClick = { onShowTime(!showTime) }
            )
            else -> MxSettingsItem(
                title = "显示发送者名称",
                subtitle = "在群聊消息上方显示发送者昵称",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = showSender) },
                onClick = { onShowSender(!showSender) }
            )
        }
    }
}

/** 设置页预览用的一条示例消息 */
private data class PreviewBubbleSample(
    val outgoing: Boolean,
    val text: String,
    val seedColor: Color,
    val avatarLabel: String,
    val showName: Boolean = false,
    val senderName: String = "",
    val tags: List<Pair<String, String>> = emptyList(),
    val avatarRes: Int? = null,
    val useMyAvatar: Boolean = false
)

/** 示例数据只构造一次，避免每次重组重新分配列表 */
private val PreviewBubbleSamples = listOf(
    PreviewBubbleSample(
        outgoing = false,
        text = "你好！",
        seedColor = Color(0xFF42A5F5),
        avatarLabel = "x",
        showName = true,
        senderName = "xhkj",
        tags = listOf("化学式" to "#66CCFF", "Hi" to "#6DB4FF"),
        avatarRes = R.drawable.peer_avatar
    ),
    PreviewBubbleSample(
        outgoing = false,
        text = "看看这个气泡效果怎么样？",
        seedColor = Color(0xFF42A5F5),
        avatarLabel = "x",
        avatarRes = R.drawable.peer_avatar
    ),
    PreviewBubbleSample(
        outgoing = true,
        text = "效果不错！可以调整圆角和透明度",
        seedColor = Color(0xFFFF8A65),
        avatarLabel = "我",
        useMyAvatar = true
    )
)

/** 气泡预览：与聊天页共用配色/形状计算，包含头像取色、圆角与透明度 */
@Composable
private fun PreviewBubble(
    sample: PreviewBubbleSample,
    isUno: Boolean,
    isMx: Boolean,
    cornerRadius: Float,
    opacity: Float,
    avatarTheme: Boolean,
    showMyAvatar: Boolean,
    showTags: Boolean,
    myAvatarUrl: String,
    maxWidth: Float,
    padding: Float,
    showTime: Boolean,
    showSender: Boolean
) {
    val base = MaterialTheme.colorScheme
    val isDay = base.background.luminance() > 0.5f
    // 预览用固定头像色走同一套取色算法；聊天页由 AvatarBubbleTheme 从真实头像取色
    val colors = remember(base, sample.seedColor, isDay, avatarTheme) {
        if (avatarTheme) buildCustomColorScheme(base, sample.seedColor, isDay) else base
    }
    val palette = resolveBubblePalette(
        colors = colors,
        isDay = isDay,
        isUno = isUno,
        outgoing = sample.outgoing,
        opacity = opacity,
        mx = isMx
    )
    val shape = resolveBubbleShape(
        isUno = isUno,
        outgoing = sample.outgoing,
        isGroupTop = true,
        isGroupBottom = false,
        isImage = false,
        cornerRadius = cornerRadius,
        standalone = true,
        mx = isMx
    )
    val avatarColor = if (avatarTheme) sample.seedColor else colors.primary
    val avatarUrl = if (sample.useMyAvatar) myAvatarUrl else ""
    val showAvatar = if (sample.outgoing) showMyAvatar else true

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (sample.outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!sample.outgoing) {
            PreviewAvatar(
                label = sample.avatarLabel,
                color = avatarColor,
                resId = sample.avatarRes,
                url = avatarUrl
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (sample.outgoing) Alignment.End else Alignment.Start
        ) {
            if (sample.showName && showSender) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = sample.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary,
                        maxLines = 1
                    )
                    if (showTags) {
                        sample.tags.forEach { (label, hex) ->
                            Spacer(Modifier.width(4.dp))
                            PreviewTagChip(
                                text = label,
                                colorHex = hex,
                                fallback = colors.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            Box(
                modifier = Modifier
                    .widthIn(max = (320f * maxWidth).dp)
                    .clip(shape)
                    .background(palette.background)
                    .padding(horizontal = padding.dp, vertical = (padding * 0.8f).dp)
            ) {
                Column {
                    Text(
                        text = sample.text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        color = palette.content
                    )
                    if (showTime) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "12:30",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = palette.content.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }
        if (sample.outgoing && showAvatar) {
            Spacer(Modifier.width(8.dp))
            PreviewAvatar(
                label = sample.avatarLabel,
                color = avatarColor,
                resId = sample.avatarRes,
                url = avatarUrl
            )
        }
    }
}

/** 预览头像：优先本地资源，其次网络 URL，都没有则用色块+首字兜底 */
@Composable
private fun PreviewAvatar(
    label: String,
    color: Color,
    resId: Int? = null,
    url: String = ""
) {
    val modifier = Modifier
        .size(30.dp)
        .clip(CircleShape)
    when {
        resId != null -> {
            Image(
                painter = painterResource(resId),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }

        url.isNotBlank() -> {
            AsyncImage(
                model = url,
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        }

        else -> PreviewAvatarCircle(label, color)
    }
}

@Composable
private fun PreviewAvatarCircle(label: String, color: Color) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PreviewTagChip(
    text: String,
    colorHex: String,
    fallback: Color
) {
    val color = remember(colorHex, fallback) {
        runCatching {
            Color(android.graphics.Color.parseColor(colorHex))
        }.getOrDefault(fallback)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.2f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = text,
            fontSize = 9.sp,
            color = color,
            maxLines = 1
        )
    }
}

// ------------------------------------------------------------
// 液态玻璃预览：背景层录制为 backdrop，玻璃卡片在其外部采样（避免自引用）
// ------------------------------------------------------------

@Composable
private fun GlassPreviewContent(
    backgroundUrl: String,
    enabled: Boolean,
    blur: Float,
    floatingNavEnabled: Boolean,
    floatingTopBar: Boolean,
    onToggle: (Boolean) -> Unit,
    onBlurChange: (Float) -> Unit,
    onFloatingNav: (Boolean) -> Unit,
    onFloatingTopBar: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    // 背景层录制为 backdrop；三处玻璃（顶栏/输入栏/底栏）都在其外部采样，避免自引用递归
    val glassBackdrop = if (enabled) rememberLayerBackdrop {
        drawRect(colors.surface)
        drawContent()
    } else null
    var previewTab by remember { mutableIntStateOf(0) }
    val previewIcons = listOf(
        Icons.Default.Email, Icons.Default.Star,
        Icons.Default.Create, Icons.Default.Build, Icons.Default.Info
    )
    val previewLabels = listOf("会话", "发现", "社区", "工具", "关于")

    MxGroupHeader("全局开关")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSettingsItem(
            title = "启用液态玻璃",
            subtitle = "开启后全 App 的顶栏、输入栏、底栏统一使用玻璃折射质感",
            isTop = isTop, isBottom = isBottom,
            trailing = { MxSwitch(checked = enabled) },
            onClick = { onToggle(!enabled) }
        )
    }

    MxGroupHeader("悬浮效果")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        when (index) {
            0 -> MxSettingsItem(
                title = "悬浮底栏",
                subtitle = if (floatingNavEnabled) "底栏悬浮于内容之上（带滑动指示器）" else "关闭（使用标准底部导航）",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = floatingNavEnabled) },
                onClick = { onFloatingNav(!floatingNavEnabled) }
            )
            else -> MxSettingsItem(
                title = "悬浮会话顶栏",
                subtitle = if (floatingTopBar) "顶栏控件悬浮为玻璃胶囊（需开启液态玻璃）" else "关闭（使用普通顶栏）",
                isTop = isTop, isBottom = isBottom,
                trailing = { MxSwitch(checked = floatingTopBar) },
                onClick = { onFloatingTopBar(!floatingTopBar) }
            )
        }
    }

    MxGroupHeader("全局模糊度")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSliderRow(
            title = "全局玻璃模糊",
            value = blur,
            valueRange = 0f..2f,
            steps = 4,
            valueLabel = glassBlurLabel(blur),
            description = if (enabled) "调节全 App 所有玻璃元素的模糊强度，下方三处实时预览" else "开启液态玻璃后生效",
            enabled = enabled,
            isTop = isTop, isBottom = isBottom,
            onValueChange = onBlurChange
        )
    }

    MxGroupHeader("全局预览 · 顶栏 / 输入栏 / 底栏")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 模拟聊天画面：彩色块作为采样源，三处玻璃叠在其上
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                // 采样源层：铺用户当前聊天背景（未设置时保留彩色采样源）
                PreviewChatBackground(
                    backgroundUrl = backgroundUrl,
                    fallbackSamples = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (glassBackdrop != null) Modifier.layerBackdrop(glassBackdrop) else Modifier)
                        .materialSource(hazeState)
                )

                // 顶栏玻璃胶囊：模拟返回 / 标题 / 更多
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(40.dp).then(
                            if (glassBackdrop != null) Modifier.glassControl(
                                shape = CircleShape,
                                liquidBackdrop = glassBackdrop,
                                hazeState = hazeState,
                                useGlassBar = true
                            ) else Modifier.clip(CircleShape).background(colors.surfaceContainerHigh)
                        ), Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null,
                            tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.height(40.dp).weight(1f).then(
                            if (glassBackdrop != null) Modifier.glassControl(
                                shape = RoundedCornerShape(20.dp),
                                liquidBackdrop = glassBackdrop,
                                hazeState = hazeState,
                                useGlassBar = true
                            ) else Modifier.clip(RoundedCornerShape(20.dp)).background(colors.surfaceContainerHigh)
                        ).padding(horizontal = 14.dp),
                        Alignment.CenterStart
                    ) {
                        Text("会话标题", style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        Modifier.size(40.dp).then(
                            if (glassBackdrop != null) Modifier.glassControl(
                                shape = CircleShape,
                                liquidBackdrop = glassBackdrop,
                                hazeState = hazeState,
                                useGlassBar = true
                            ) else Modifier.clip(CircleShape).background(colors.surfaceContainerHigh)
                        ), Alignment.Center
                    ) {
                        Icon(Icons.Default.MoreVert, null,
                            tint = colors.onSurface, modifier = Modifier.size(18.dp))
                    }
                }

                // 输入栏玻璃胶囊
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 74.dp)
                        .height(44.dp)
                        .then(
                            if (glassBackdrop != null) Modifier.glassControl(
                                shape = CircleShape,
                                liquidBackdrop = glassBackdrop,
                                hazeState = hazeState,
                                useGlassBar = true
                            ) else Modifier.clip(CircleShape).background(colors.surfaceContainerHigh)
                        )
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text("输入消息…", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant)
                }

                // 底栏玻璃导航
                if (glassBackdrop != null) {
                    LiquidBottomTabs(
                        selectedTabIndex = previewTab,
                        onTabSelected = { previewTab = it },
                        backdrop = glassBackdrop,
                        tabsCount = previewIcons.size,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 12.dp)
                    ) { index, selected, _ ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                previewIcons[index], previewLabels[index],
                                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                previewLabels[index],
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text(
                text = "三处玻璃统一受「全局玻璃模糊」控制。拖动上方滑块实时生效；关闭开关可对比普通材质。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

// ------------------------------------------------------------
// ------------------------------------------------------------
// 消息菜单自定义页：圆角 / 模糊度 / 液态玻璃 / 选项排行 + 实时预览
// ------------------------------------------------------------
@Composable
private fun MessageMenuCustomContent(
    backgroundUrl: String,
    style: String,
    corner: Float,
    blur: Float,
    glass: Boolean,
    order: String,
    onStyleChange: (String) -> Unit,
    onCornerChange: (Float) -> Unit,
    onBlurChange: (Float) -> Unit,
    onGlassChange: (Boolean) -> Unit,
    onOrderChange: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val ordered = sortMenuOrder(order)
    val isMochi = style == "mochi"

    // 实时预览：模拟聊天背景上的菜单
    MxGroupHeader("实时预览")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerLowest)
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
        ) {
            // 预览背景：使用用户当前聊天背景，同时作为玻璃模糊采样源
            PreviewChatBackground(
                backgroundUrl = backgroundUrl,
                fallbackSamples = true,
                modifier = Modifier.matchParentSize().materialSource(hazeState)
            )
            // 预览菜单：Mochi 样式预览横排玻璃胶囊，经典样式预览竖排下拉列表
            PreviewCustomMenu(
                style = style,
                corner = corner,
                blur = blur,
                glass = glass,
                order = ordered,
                hazeState = hazeState,
                modifier = Modifier
                    .align(if (isMochi) Alignment.Center else Alignment.CenterEnd)
                    .padding(end = if (isMochi) 0.dp else 12.dp)
            )
        }
    }

    MxGroupHeader("菜单样式")
    MxSettingsGroup(count = 2) { index, isTop, isBottom ->
        if (index == 0) {
            MxSettingsItem(
                title = "经典竖排",
                subtitle = "MD3 下拉菜单 · 带图标与分隔线 · 可调圆角 / 模糊 / 玻璃",
                isTop = isTop, isBottom = isBottom,
                trailing = if (!isMochi) {{
                    Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary)
                }} else null,
                onClick = { onStyleChange("uno") }
            )
        } else {
            MxSettingsItem(
                title = "Mochi 横排",
                subtitle = "mochi 编辑菜单 · 横向玻璃胶囊 · 操作多时可翻页",
                isTop = isTop, isBottom = isBottom,
                trailing = if (isMochi) {{
                    Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary)
                }} else null,
                onClick = { onStyleChange("mochi") }
            )
        }
    }

    if (isMochi) {
        Text(
            text = "Mochi 样式使用组件库自带的玻璃胶囊外观与按压缩放动效，圆角 / 模糊 / 液态玻璃设置仅作用于经典样式。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
    } else {
        MxGroupHeader("外观")
        MxSettingsGroup(count = 3) { index, isTop, isBottom ->
            when (index) {
                0 -> MxSliderRow(
                    title = "圆角",
                    value = corner,
                    valueRange = 0f..28f,
                    steps = 13,
                    valueLabel = "${corner.roundToInt()} dp",
                    description = "菜单四角圆润程度",
                    isTop = isTop, isBottom = isBottom,
                    onValueChange = onCornerChange
                )
                1 -> MxSliderRow(
                    title = "模糊度",
                    value = blur,
                    valueRange = 0f..2f,
                    steps = 4,
                    valueLabel = glassBlurLabel(blur),
                    description = if (glass) "液态玻璃背景模糊强度" else "开启液态玻璃后生效",
                    enabled = glass,
                    isTop = isTop, isBottom = isBottom,
                    onValueChange = onBlurChange
                )
                else -> MxSettingsItem(
                    title = "液态玻璃",
                    subtitle = if (glass) "模糊采样消息内容，呈现玻璃折射质感" else "关闭（使用普通纯色菜单）",
                    isTop = isTop, isBottom = isBottom,
                    trailing = { MxSwitch(checked = glass) },
                    onClick = { onGlassChange(!glass) }
                )
            }
        }
    }

    MxGroupHeader("选项排行（点击上下箭头调整顺序）")
    MxSettingsGroup(count = ordered.size) { index, isTop, isBottom ->
        val key = ordered[index]
        val meta = MENU_ACTION_META.firstOrNull { it.first == key }
        MxSettingsItem(
            title = meta?.third ?: key,
            subtitle = "第 ${index + 1} 项",
            isTop = isTop, isBottom = isBottom,
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.KeyboardArrowUp, "上移",
                        tint = if (index > 0) colors.primary else colors.outlineVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = index > 0) {
                                val swapped = ordered.toMutableList().apply {
                                    val t = this[index - 1]
                                    this[index - 1] = this[index]
                                    this[index] = t
                                }
                                onOrderChange(swapped.joinToString(","))
                            }
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Default.KeyboardArrowDown, "下移",
                        tint = if (index < ordered.lastIndex) colors.primary else colors.outlineVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable(enabled = index < ordered.lastIndex) {
                                val swapped = ordered.toMutableList().apply {
                                    val t = this[index + 1]
                                    this[index + 1] = this[index]
                                    this[index] = t
                                }
                                onOrderChange(swapped.joinToString(","))
                            }
                    )
                }
            },
            onClick = {}
        )
    }
}

@Composable
private fun PreviewCustomMenu(
    style: String,
    corner: Float,
    blur: Float,
    glass: Boolean,
    order: List<String>,
    hazeState: dev.chrisbanes.haze.HazeState,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corner.dp)
    val items = order.mapNotNull { key ->
        MENU_ACTION_META.firstOrNull { it.first == key }
    }
    if (style == "mochi") {
        PreviewMochiEditMenu(
            blur = blur,
            glass = glass,
            items = items,
            hazeState = hazeState,
            modifier = modifier
        )
        return
    }
    val menuModifier = if (glass) {
        val style = HazeMaterials.thin().then {
            blurRadius(32.dp * blur)
            noiseFactor(0f)
        }
        modifier
            .clip(shape)
            .materialBlur(state = hazeState, style = style)
            .background(colors.surfaceContainer.copy(alpha = 0.58f))
            .materialOutline(shape)
    } else {
        modifier
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
    }
    Column(modifier = menuModifier.width(168.dp).padding(vertical = 4.dp)) {
        items.forEachIndexed { index, (_, icon, label) ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))
            PreviewMenuItemRow(icon, label, label == "撤回", 20.dp, 9.dp)
        }
    }
}

/** Mochi 样式预览：横向玻璃胶囊 + 右侧翻页箭头 */
@Composable
private fun PreviewMochiEditMenu(
    blur: Float,
    glass: Boolean,
    items: List<Triple<String, ImageVector, String>>,
    hazeState: dev.chrisbanes.haze.HazeState,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = CircleShape
    val base = modifier.height(46.dp)
    val menuModifier = if (glass) {
        val style = HazeMaterials.thin().then {
            blurRadius(32.dp * blur)
            noiseFactor(0f)
        }
        base
            .clip(shape)
            .materialBlur(state = hazeState, style = style)
            .background(colors.surfaceContainer.copy(alpha = 0.58f))
            .materialOutline(shape)
    } else {
        base
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
    }
    Row(
        modifier = menuModifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.take(3).forEachIndexed { index, (_, _, label) ->
            if (index > 0) {
                Box(
                    Modifier
                        .width(0.5.dp)
                        .height(22.dp)
                        .background(colors.outlineVariant.copy(alpha = 0.42f))
                )
            }
            Text(
                text = label,
                fontSize = 14.sp,
                color = if (label == "撤回") colors.error else colors.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        Box(
            Modifier
                .width(0.5.dp)
                .height(22.dp)
                .background(colors.outlineVariant.copy(alpha = 0.42f))
        )
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = "翻页",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PreviewMenuItemRow(
    icon: ImageVector,
    label: String,
    destructive: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    verticalPad: androidx.compose.ui.unit.Dp
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (destructive) colors.error else colors.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = verticalPad),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) colors.error else colors.onSurfaceVariant,
            modifier = Modifier.size(iconSize)
        )
        Spacer(Modifier.width(10.dp))
        Text(text = label, fontSize = 14.sp, color = tint)
    }
}

// 字体设置：系统字体 / 上传字体 / 快速预览
// ------------------------------------------------------------

@Composable
private fun FontContent(
    currentFont: String,
    backgroundUrl: String,
    fontScale: Float,
    onSelect: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val fontRepo = remember { UnoApplication.instance.fontRepository }
    var fonts by remember { mutableStateOf(fontRepo.listFonts()) }

    fun refresh() { fonts = fontRepo.listFonts() }

    val pickFont = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val saved = fontRepo.saveFont(uri)
            if (saved != null) {
                UnoToast.show("字体已导入")
                refresh()
                onSelect(saved)
            } else {
                UnoToast.show("导入失败，请选择 .ttf / .otf 文件")
            }
        }
    }

    // 当前字体对应的 FontFamily（用于预览；空 = 系统默认）
    val previewFamily = remember(currentFont) { fontRepo.fontFamily(currentFont) }

    MxGroupHeader("快速预览")
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(18.dp))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.3f), squircleShape(18.dp))
    ) {
        PreviewChatBackground(backgroundUrl, modifier = Modifier.matchParentSize())
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = "你好，世界",
                style = MaterialTheme.typography.displaySmall,
                color = colors.onSurface,
                fontFamily = previewFamily
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "1234567.,!?",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onSurfaceVariant,
                fontFamily = previewFamily
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    MxGroupHeader("字体大小")
    MxSettingsGroup(count = 1) { _, isTop, isBottom ->
        MxSliderRow(
            title = "字体大小",
            value = fontScale,
            valueRange = 0.8f..1.4f,
            steps = 5,
            valueLabel = "${(fontScale * 100).toInt()}%",
            description = "标准 100%，全局生效",
            isTop = isTop, isBottom = isBottom,
            onValueChange = onFontScaleChange
        )
    }

    Spacer(Modifier.height(14.dp))
    MxGroupHeader("选择字体")
    MxSettingsGroup(count = 1 + fonts.size) { index, isTop, isBottom ->
        if (index == 0) {
            MxSettingsItem(
                title = "系统字体",
                subtitle = if (currentFont.isBlank()) "当前使用中" else "使用系统默认字体",
                isTop = isTop, isBottom = isBottom,
                trailing = {
                    if (currentFont.isBlank()) {
                        Icon(Icons.Default.Check, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    }
                },
                onClick = { onSelect("") }
            )
        } else {
            val name = fonts[index - 1]
            MxSettingsItem(
                title = name,
                subtitle = if (currentFont == name) "当前使用中" else "点击应用",
                isTop = isTop, isBottom = isBottom,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (currentFont == name) {
                            Icon(Icons.Default.Check, null, tint = colors.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                        }
                        Icon(
                            Icons.Default.Close, "删除字体",
                            tint = colors.error,
                            modifier = Modifier.size(20.dp).clickable {
                                val wasCurrent = currentFont == name
                                if (fontRepo.deleteFont(name)) {
                                    if (wasCurrent) onSelect("")
                                    refresh()
                                    UnoToast.show("已删除")
                                }
                            }
                        )
                    }
                },
                onClick = { onSelect(name) }
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    androidx.compose.material3.FilledTonalButton(
        onClick = { pickFont.launch("font/*") },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.Create, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("上传字体文件（.ttf / .otf）")
    }
}

// ------------------------------------------------------------
// 神必设置：查看 / 复制 / 提取登录凭证（token、用户 ID、设备 ID）
// ------------------------------------------------------------
@Composable
private fun SecretContent(
    onOpenPost: (Long) -> Unit = {},
    onOpenStickerPack: (Long) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val tokenStore = remember { UnoApplication.instance.tokenDataStore }

    var token by remember { mutableStateOf("") }
    var userId by remember { mutableStateOf("") }
    var deviceId by remember { mutableStateOf("") }
    var reveal by remember { mutableStateOf(false) }

    // ID 直达对话框
    var showStickerIdDialog by remember { mutableStateOf(false) }
    var showPostIdDialog by remember { mutableStateOf(false) }
    var stickerIdInput by remember { mutableStateOf("") }
    var postIdInput by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        token = tokenStore.tokenFlow.firstOrNull().orEmpty()
        userId = tokenStore.userIdFlow.firstOrNull().orEmpty()
        deviceId = tokenStore.deviceIdFlow.firstOrNull().orEmpty()
    }

    fun copy(label: String, value: String) {
        if (value.isBlank()) return
        clipboard.setText(AnnotatedString(value))
        UnoToast.show("$label 已复制")
    }

    fun share(text: String) {
        if (text.isBlank()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "提取 token"))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = squircleShape(18.dp),
            color = colors.errorContainer.copy(alpha = 0.5f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "登录凭证属于敏感信息，请勿泄露给他人。提取后请妥善保管。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }

        // Token 卡片
        MxGroupHeader("登录 Token")
        Surface(
            shape = squircleShape(20.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = if (token.isBlank()) "（未登录）"
                    else if (reveal) token
                    else token.take(6) + "••••••" + token.takeLast(6),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    ),
                    color = colors.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { reveal = !reveal },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = squircleShape(14.dp)
                    ) { Text(if (reveal) "隐藏" else "显示") }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { copy("Token", token) },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = squircleShape(14.dp)
                    ) { Text("复制") }
                    androidx.compose.material3.OutlinedButton(
                        onClick = { share(token) },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = squircleShape(14.dp)
                    ) { Text("分享") }
                }
            }
        }

        // 用户 ID / 设备 ID
        MxGroupHeader("标识")
        MxSettingsGroup(count = 2) { index, isTop, isBottom ->
            if (index == 0) {
                MxSettingsItem(
                    title = "用户 ID",
                    subtitle = userId.ifBlank { "（无）" },
                    isTop = isTop, isBottom = isBottom,
                    onClick = { copy("用户 ID", userId) }
                )
            } else {
                MxSettingsItem(
                    title = "设备 ID",
                    subtitle = deviceId.ifBlank { "（无）" },
                    isTop = isTop, isBottom = isBottom,
                    onClick = { copy("设备 ID", deviceId) }
                )
            }
        }

        MxGroupHeader("ID 直达")
        MxSettingsGroup(count = 2) { index, isTop, isBottom ->
            if (index == 0) {
                MxSettingsItem(
                    title = "表情包详情",
                    subtitle = "输入表情包 ID，直接进入表情包详情页",
                    isTop = isTop, isBottom = isBottom,
                    showArrow = true,
                    onClick = {
                        stickerIdInput = ""
                        showStickerIdDialog = true
                    }
                )
            } else {
                MxSettingsItem(
                    title = "文章详情",
                    subtitle = "输入文章 ID，直接进入文章详情页",
                    isTop = isTop, isBottom = isBottom,
                    showArrow = true,
                    onClick = {
                        postIdInput = ""
                        showPostIdDialog = true
                    }
                )
            }
        }
    }

        UnoActionSheet(visible = showStickerIdDialog, onDismiss = { showStickerIdDialog = false }, title = "表情包 ID") {
            Text(
                text = "输入数字表情包 ID，将打开对应的表情包详情页",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            UnoTextField(
                value = stickerIdInput,
                onValueChange = { value -> stickerIdInput = value.filter { it.isDigit() } },
                placeholder = "例如 12345",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                )
            )
            UnoButton(
                text = "打开",
                onClick = {
                    val id = stickerIdInput.trim().toLongOrNull()
                    if (id == null || id <= 0L) {
                        UnoToast.show("请输入有效的表情包 ID")
                    } else {
                        showStickerIdDialog = false
                        onOpenStickerPack(id)
                    }
                },
                style = UnoButtonStyle.Filled,
                modifier = Modifier.fillMaxWidth()
            )
        }

        UnoActionSheet(visible = showPostIdDialog, onDismiss = { showPostIdDialog = false }, title = "文章 ID") {
            Text(
                text = "输入数字文章 ID，将打开对应的社区文章详情页",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            UnoTextField(
                value = postIdInput,
                onValueChange = { value -> postIdInput = value.filter { it.isDigit() } },
                placeholder = "例如 12345",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                )
            )
            UnoButton(
                text = "打开",
                onClick = {
                    val id = postIdInput.trim().toLongOrNull()
                    if (id == null || id <= 0L) {
                        UnoToast.show("请输入有效的文章 ID")
                    } else {
                        showPostIdDialog = false
                        onOpenPost(id)
                    }
                },
                style = UnoButtonStyle.Filled,
                modifier = Modifier.fillMaxWidth()
            )
        }
}

/**
 * 群聊分享名片背景设置：预设渐变 / 自定义纯色 / 相册图片，实时用同一套生成器预览。
 * 所有群聊分享（保存名片、分享名片、外部分享）均读取此配置。
 */
@Composable
private fun GroupShareBgContent(
    configRaw: String,
    onSave: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val current = remember(configRaw) { GroupShareCardBg.fromJson(configRaw) }
    var hexInput by remember(current) {
        mutableStateOf(if (current.preset == "color") current.color else "#FFFFFF")
    }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var generating by remember { mutableStateOf(false) }
    val themeColors = colors.primaryContainer.toArgb() to colors.secondaryContainer.toArgb()

    val scope = rememberCoroutineScope()
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                // 把相册图片复制到应用私有目录，避免 SAF URI 权限在重启后失效
                val savedPath = runCatching {
                    val dir = File(context.filesDir, "group_share_bg").apply { mkdirs() }
                    val file = File(dir, "bg.png")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(file).use { out -> input.copyTo(out) }
                    } ?: return@runCatching null
                    file.absolutePath
                }.getOrNull()
                val path = savedPath ?: runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                    uri.toString()
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (path.isNullOrBlank()) {
                        UnoToast.show("背景图片读取失败")
                    } else {
                        onSave(
                            current.copy(preset = "image", imageUri = path).toJson()
                        )
                        UnoToast.show("已更换为背景图片")
                    }
                }
            }
        }
    }

    LaunchedEffect(configRaw, themeColors) {
        generating = true
        preview = buildGroupShareCard(
            context = context,
            groupName = "糖味堂-闲聊",
            groupId = "418769995",
            avatarUrl = "",
            qrContent = "https://yhfx.jwznb.com/share?key=demo&ts=0",
            bg = current,
            themeColors = themeColors
        )
        generating = false
    }

    // 注意：SettingsSubPage 的外层已包 verticalScroll，此处不能再嵌套滚动，
    // 否则内层 verticalScroll 会拿到无限高度约束并抛 IllegalStateException 闪退。
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "实时预览",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(squircleShape(24.dp))
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            val bmp = preview
            when {
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "群分享名片预览",
                    modifier = Modifier.fillMaxWidth()
                )
                generating -> Column(
                    modifier = Modifier.padding(vertical = 56.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.primary,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "正在生成预览…",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                else -> Text(
                    text = "预览生成失败",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                    modifier = Modifier.padding(vertical = 48.dp)
                )
            }
        }
        Text(
            text = "所有群聊分享（保存名片、分享名片、外部分享）都会使用这一格式与背景；动态头像自动截取第一帧。",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )

        MxGroupHeader("预设背景")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GroupShareCardBg.PRESETS.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { preset ->
                        val selected = current.preset == preset.key
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(squircleShape(16.dp))
                                .background(colors.surfaceContainerHigh)
                                .border(
                                    width = if (selected) 2.dp else 0.5.dp,
                                    color = if (selected) colors.primary else colors.outlineVariant.copy(alpha = 0.5f),
                                    shape = squircleShape(16.dp)
                                )
                                .clickable {
                                    onSave(GroupShareCardBg(preset = preset.key).toJson())
                                }
                                .padding(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(preset.top), Color(preset.bottom))
                                        )
                                    )
                                    .border(
                                        0.5.dp,
                                        colors.outlineVariant.copy(alpha = 0.4f),
                                        RoundedCornerShape(10.dp)
                                    )
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (selected) "${preset.label}  ✓" else preset.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.primary else colors.onSurface
                            )
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        MxGroupHeader("自定义纯色")
        MxSettingsGroup(count = 1) { _, isTop, isBottom ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .clip(settingsItemShape(isTop, isBottom))
                    .background(colors.surfaceContainerHigh)
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), settingsItemShape(isTop, isBottom))
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "快捷色板",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf("#FFFFFF", "#FFF3E0", "#E3F2FD", "#E8DEF8", "#D7CCC8", "#1E2430", "#2E1F3D")
                        .forEach { hex ->
                            val selected = current.preset == "color" && current.color.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(android.graphics.Color.parseColor(hex)))
                                    .border(
                                        width = if (selected) 2.dp else 0.5.dp,
                                        color = if (selected) colors.primary else colors.outlineVariant,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        hexInput = hex
                                        onSave(GroupShareCardBg(preset = "color", color = hex).toJson())
                                    }
                            )
                        }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { hexInput = it },
                    label = { Text("HEX 颜色，如 #E8DEF8") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                MochiButton(
                    onClick = {
                        val hex = hexInput.trim()
                        val valid = runCatching { android.graphics.Color.parseColor(hex) }.isSuccess
                        if (valid) {
                            onSave(GroupShareCardBg(preset = "color", color = hex).toJson())
                            UnoToast.show("已应用自定义颜色")
                        } else {
                            UnoToast.show("请输入有效的 HEX 颜色")
                        }
                    },
                    style = MochiButtonStyle.Tonal,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("应用颜色") }
            }
        }

        MxGroupHeader("自定义图片")
        MxSettingsGroup(count = 1) { _, isTop, isBottom ->
            MxSettingsItem(
                title = "从相册选择背景图片",
                subtitle = "图片将裁剪铺满名片，通透度与模糊度可在下方调节",
                icon = Icons.Default.Image,
                iconTint = colors.primary,
                isTop = isTop,
                isBottom = isBottom,
                showArrow = true,
                onClick = { pickImage.launch("image/*") }
            )
        }

        MxGroupHeader("背景调节")
        MxSettingsGroup(count = 2) { index, isTop, isBottom ->
            when (index) {
                0 -> MxSliderRow(
                    title = "背景通透度",
                    value = current.opacity,
                    valueRange = 0f..1f,
                    steps = 9,
                    valueLabel = "${(current.opacity * 100).roundToInt()}%",
                    description = "仅对自定义图片生效；越高越清晰，0% 几乎完全遮罩",
                    isTop = isTop,
                    isBottom = false,
                    onValueChange = { onSave(current.copy(opacity = it).toJson()) }
                )
                else -> MxSliderRow(
                    title = "背景模糊度",
                    value = current.blur,
                    valueRange = 0f..GroupShareCardBg.MAX_BLUR_DP,
                    steps = 39,
                    valueLabel = if (current.blur <= 0f) "关闭" else "${current.blur.roundToInt()} dp",
                    description = "仅对自定义图片生效；越高越柔焦，0 关闭模糊",
                    isTop = false,
                    isBottom = isBottom,
                    onValueChange = { onSave(current.copy(blur = it).toJson()) }
                )
            }
        }

        MxSettingsGroup(count = 1) { _, isTop, isBottom ->
            MxSettingsItem(
                title = "恢复默认纸白背景",
                subtitle = "回到最初的白底名片样式",
                isTop = isTop,
                isBottom = isBottom,
                onClick = {
                    onSave(GroupShareCardBg().toJson())
                    UnoToast.show("已恢复默认背景")
                }
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

