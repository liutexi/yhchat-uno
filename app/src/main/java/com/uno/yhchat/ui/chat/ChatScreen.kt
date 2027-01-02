// ============================================================
// Uno — ChatScreen.kt
// 单会话聊天页。
// · 气泡 18dp 圆角，同一发送者的连续消息把相接的两个角压到 4.5dp，形成粘连。
// · 时间戳不占行，叠在气泡右下角，正文末尾用 inline 占位让出宽度。
// · 顶栏 40dp 头像 + 16sp 粗标题；输入栏无边框，只有纯文本区与 36dp 圆按钮。
// ============================================================
package com.uno.yhchat.ui.chat

import com.uno.yhchat.data.model.UnoInstruction
import com.uno.yhchat.ui.common.UnoDropdownMenu
import com.uno.yhchat.ui.common.UnoMochiContextMenu
import com.uno.yhchat.ui.common.unoMochiEditMenuColors
import com.uno.yhchat.ui.common.ArticlePreviewPlatter
import com.uno.yhchat.ui.common.UnoPopupMenuList
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.unoMochiDropdownColors
import com.uno.yhchat.ui.common.unoMochiPopoverColors

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInWindow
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.CompositionLocalProvider
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.theme.LocalAppBackgroundEnabled
import com.uno.yhchat.ui.theme.LocalChatBackgroundOpacity
import com.uno.yhchat.ui.theme.chatBackgroundBlur
import com.uno.yhchat.ui.theme.rememberChatBackgroundModel
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBlur
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.materialBlur
import com.uno.yhchat.ui.theme.materialOutline
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.roundToInt
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.mikepenz.markdown.model.MarkdownColors
import com.mikepenz.markdown.model.MarkdownTypography
import com.uno.yhchat.ui.chat.htmltext.HtmlTextMessage
import com.uno.yhchat.UnoApplication
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiEditMenu
import ui.feice.mochi.basic.MochiEditMenuItem
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPopoverBox
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiMorphIcon
import com.uno.yhchat.data.model.ForwardMessageRequest
import com.uno.yhchat.data.model.ForwardReceiveRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.UnoFileDownloader
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.stickerImageKey
import com.uno.yhchat.data.model.stickerImageUrl
import com.uno.yhchat.data.model.SenderTag
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.CoilImageTransformer
import com.uno.yhchat.ui.common.LatexMarkdown
import com.uno.yhchat.ui.common.avatarImageUrl
import com.uno.yhchat.ui.common.videoDisplayUrl
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.formatBubbleTime
import com.uno.yhchat.ui.common.squircleShape
import com.uno.yhchat.ui.common.UnoBarBackButton
import com.uno.yhchat.ui.common.UnoBarIconButton
import com.uno.yhchat.ui.common.UnoSharedGlassIconButton
import com.uno.yhchat.ui.common.UnoGlassFab
import com.uno.yhchat.data.network.ExternalContentParserRepository
import com.uno.yhchat.ui.common.ExternalContentReaderDialog
import com.uno.yhchat.ui.common.MessageLinkPreviewSection
import com.uno.yhchat.ui.common.UnoMetaballLink
import com.uno.yhchat.ui.common.rememberUnoBounds
import com.uno.yhchat.ui.common.unoTrackBounds
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.AvatarBubbleTheme

private val AvatarSize = 36.dp
private val BubbleMaxWidth = 272.dp
// 消息列表入场/位移动画规格：提到顶层复用，避免每条消息重组时重复分配
private val MessagePlacementSpec =
    androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(220, easing = FastOutSlowInEasing)
private val MessageFadeOutSpec = androidx.compose.animation.core.tween<Float>(120)
/** HTML 富卡片气泡：比普通文本宽，容纳图片+文字的横向卡片布局 */
private val HtmlBubbleMaxWidth = 340.dp

/** 当前气泡风格，由设置页驱动；默认 Uno 原创，与 DataStore 默认值一致 */
private val LocalBubbleStyle = compositionLocalOf { BubbleStyle.UNO }

/** 点击头像打开他人主页：(userId, name, avatarUrl) */
private val LocalOpenUserProfile = compositionLocalOf<(String, String, String) -> Unit> { { _, _, _ -> } }
/** 打开机器人资料页：userId, name, avatar */
private val LocalOpenBotProfile = compositionLocalOf<(String, String, String) -> Unit> { { _, _, _ -> } }
private val LocalOpenExternalReader = compositionLocalOf<((String) -> Unit)?> { null }

/** 匹配 http/https 与 www. 开头的网址 */
private val URL_PATTERN = Regex(
    pattern = "(https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+|www\\.[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+)",
    option = RegexOption.IGNORE_CASE
)

/** 云湖消息类型，对应 proto 里的 ContentType 枚举 */
/** 气泡外观设置（对齐 Murexide 的气泡控制项） */
private data class BubbleSettings(
    val cornerRadius: Float = 18f,
    val opacity: Float = 0.9f,
    val avatarTheme: Boolean = true,
    val showMyAvatar: Boolean = true,
    val showTags: Boolean = true,
    val maxWidth: Float = 0.82f,
    val padding: Float = 10f,
    val spacing: Float = 6f,
    val showTime: Boolean = true,
    val showSender: Boolean = true
)

private object MessageType {
    const val TEXT = 1
    const val IMAGE = 2
    const val MARKDOWN = 3
    const val FILE = 4
    const val FORM = 5
    const val POST = 6
    const val EXPRESSION = 7
    const val HTML = 8
    const val TIP = 9
    const val VIDEO = 10
    const val A2UI = 14

    /**
     * 能按纯文本渲染的类型。
     * Markdown(3) 需要富文本渲染，本客户端不做半成品解析，统一交给「暂不支持」气泡。
     */
    fun isTextual(type: Int): Boolean = type == TEXT || type == TIP

    /** 可编辑的消息类型：文本、Markdown、HTML（对齐 Murexide 的编辑能力） */
    fun isEditable(type: Int): Boolean =
        type == TEXT || type == TIP || type == MARKDOWN || type == HTML
}

/**
 * 判断一条消息是不是表情（用于点击查看表情详情）：
 * - 表情消息（contentType=7）一律算；
 * - 图片消息带 sticker 字段 / 表情包 ID，或图片 key 位于 sticker/ 目录，也按表情处理。
 */
private fun isStickerMessage(message: ChatMessage): Boolean {
    val content = message.content
    if (message.contentType == MessageType.EXPRESSION) return true
    if (message.contentType != MessageType.IMAGE) return false
    // 注意：字段 9 在发送协议里也用于普通图片 key，不能仅凭 stickerUrl 非空判定
    if (content.stickerPackId > 0 || content.stickerItemId > 0 || content.expressionId.isNotBlank()) return true
    val key = stickerImageKey(content.imageUrl)
    return key.startsWith("sticker/", ignoreCase = true)
}

/** 按钮 actionType：与 MessageButtons.kt 保持一致 */
private const val BUTTON_ACTION_OPEN_URL = 1
private const val BUTTON_ACTION_COPY = 2
private const val BUTTON_ACTION_REPORT = 3

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    conversation: Conversation,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    onOpenBackground: (String, String) -> Unit = { _, _ -> },
    onOpenStickerManager: () -> Unit = {},
    onOpenUserProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenBotProfile: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenGroupInfo: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenPost: (Long) -> Unit = {},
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
    val density = LocalDensity.current
    // 底部输入栏（含引用/编辑条、表情面板、多选操作栏）的实际高度：
    // 消息列表用它作为底部 contentPadding，让新消息顶推动画精确停在输入框上方。
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val bottomBarHeightDp = with(density) { bottomBarHeightPx.toDp() }
    val isGroup = conversation.chatType == 2
    // 群主(100) / 管理员(2) 可撤回群内成员与机器人的消息
    val canModerate = isGroup && (state.myRole == 100 || state.myRole == 2)
    val bubbleStyle by UnoApplication.instance.settingsDataStore.bubbleStyleFlow
        .collectAsState(initial = BubbleStyle.UNO)
    // 消息操作菜单：触发方式 + 样式（可在设置页切换）
    val menuTrigger by UnoApplication.instance.settingsDataStore.menuTriggerFlow
        .collectAsState(initial = "long_press")
    val swipeQuoteEnabled by UnoApplication.instance.settingsDataStore.swipeQuoteFlow
        .collectAsState(initial = true)
    val menuCorner by UnoApplication.instance.settingsDataStore.menuCornerFlow
        .collectAsState(initial = 16f)
    val menuBlur by UnoApplication.instance.settingsDataStore.menuBlurFlow
        .collectAsState(initial = 1f)
    val menuGlass by UnoApplication.instance.settingsDataStore.menuGlassFlow
        .collectAsState(initial = true)
    val menuOrder by UnoApplication.instance.settingsDataStore.menuOrderFlow
        .collectAsState(initial = "quote,copy,edit,repeat,select,recall")
    val menuStyle by UnoApplication.instance.settingsDataStore.menuStyleFlow
        .collectAsState(initial = "uno")
    val menuConfig = MenuConfig(menuCorner, menuBlur, menuGlass, menuOrder, menuStyle)
    // 液态悬浮会话顶栏开关（Murexide 风格）
    val floatingTopBar by UnoApplication.instance.settingsDataStore.floatingTopBarFlow
        .collectAsState(initial = com.uno.yhchat.data.local.SettingsDataStore.cachedFloatingTopBar)
    val appBackgroundUrl by UnoApplication.instance.settingsDataStore.appBackgroundUrlFlow
        .collectAsState(initial = "")
    // 气泡外观设置（移植自 Murexide）：圆角 / 不透明度 / 头像配色 / 我的头像 / 用户标签
    val bubbleCornerRadius by UnoApplication.instance.settingsDataStore.bubbleCornerRadiusFlow
        .collectAsState(initial = 18f)
    val bubbleOpacity by UnoApplication.instance.settingsDataStore.bubbleOpacityFlow
        .collectAsState(initial = 0.9f)
    val bubbleAvatarTheme by UnoApplication.instance.settingsDataStore.bubbleAvatarThemeFlow
        .collectAsState(initial = true)
    val showMyBubbleAvatar by UnoApplication.instance.settingsDataStore.showMyBubbleAvatarFlow
        .collectAsState(initial = true)
    val showMsgTags by UnoApplication.instance.settingsDataStore.showMsgTagsFlow
        .collectAsState(initial = true)
    val bubbleMaxWidth by UnoApplication.instance.settingsDataStore.bubbleMaxWidthFlow
        .collectAsState(initial = 0.82f)
    val bubblePadding by UnoApplication.instance.settingsDataStore.bubblePaddingFlow
        .collectAsState(initial = 10f)
    val messageSpacing by UnoApplication.instance.settingsDataStore.messageSpacingFlow
        .collectAsState(initial = 6f)
    val showBubbleTime by UnoApplication.instance.settingsDataStore.showBubbleTimeFlow
        .collectAsState(initial = true)
    val showSenderName by UnoApplication.instance.settingsDataStore.showSenderNameFlow
        .collectAsState(initial = true)
    val bubbleSettings = BubbleSettings(
        cornerRadius = bubbleCornerRadius,
        opacity = bubbleOpacity,
        avatarTheme = bubbleAvatarTheme,
        showMyAvatar = showMyBubbleAvatar,
        showTags = showMsgTags,
        maxWidth = bubbleMaxWidth,
        padding = bubblePadding,
        spacing = messageSpacing,
        showTime = showBubbleTime,
        showSender = showSenderName
    )

    // 输入框内容用 TextFieldValue 持有：@ 昵称 / 插入表情后能把光标精确放到追加文本之后。
    // 必须显式指定 TextFieldValue.Saver（它未实现 Parcelable，默认 autoSaver 会在状态保存时崩溃）。
    var input by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(""))
    }
    val inputFocusRequester = remember { FocusRequester() }
    var focusInputToken by remember { mutableIntStateOf(0) }
    // 当前发送格式：普通文本 / Markdown / HTML（长按发送按钮可切换，对齐 Murexide）
    var inputContentType by rememberSaveable { mutableStateOf(MessageType.TEXT) }
    // 全局动效强度：面板展开、提示条、整页转场统一从这里取时长
    val motion = LocalMotionConfig.current
    // 表情选择面板开关
    var showExpressionPicker by remember { mutableStateOf(false) }
    // 指令选择面板开关、当前选中的普通指令、待填写的自定义输入指令表单
    var showInstructionPicker by remember { mutableStateOf(false) }
    // 输入栏 / 面板 / 回到底部悬浮按钮的融球连接坐标
    val chatInputBounds = rememberUnoBounds()
    val chatPanelBounds = rememberUnoBounds()
    val chatPanelMetaball by animateFloatAsState(
        targetValue = if (showExpressionPicker || showInstructionPicker) 1f else 0f,
        animationSpec = Motion.tweenSpec(200, motion, Motion.EmphasizedDecelerate),
        label = "chatPanelMetaball"
    )
    var selectedInstruction by remember { mutableStateOf<UnoInstruction?>(null) }
    var formInstruction by remember { mutableStateOf<UnoInstruction?>(null) }
    // 点开的图片地址（null = 没在看图）
    var viewerUrl by remember { mutableStateOf<String?>(null) }
    // 多平台免登录内容阅读页
    var readerUrl by remember { mutableStateOf<String?>(null) }
    // 全屏视频播放地址
    var videoViewerUrl by remember { mutableStateOf<String?>(null) }
    // 对方表情消息：点击查看单个表情详情与表情包合集
    var stickerDetailMessage by remember { mutableStateOf<ChatMessage?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 媒体：系统相册选择器，一次可选图片或视频（按 mime 分流上传）
    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.sendImage(context, uri) }
    // 文件单独入口
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) viewModel.sendFile(context, uri) }

    // 编辑历史弹窗：正在查看的消息 msgId + 历史条目
    var editHistoryMsgId by remember { mutableStateOf<String?>(null) }
    var editHistory by remember { mutableStateOf<List<EditHistoryEntry>>(emptyList()) }
    var editHistoryLoading by remember { mutableStateOf(false) }

    // 输入框上方的引用预览条
    var quoteTarget by remember { mutableStateOf<QuoteTarget?>(null) }
    // 正在编辑的消息：非空时输入框进入编辑态，发送键改为「保存」
    var editingMsg by remember { mutableStateOf<ChatMessage?>(null) }
    // 消息多选模式（用于生成聊天长截图，参照 Murexide 的选中消息截图）
    var selectionMode by remember { mutableStateOf(false) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showScreenshotSheet by remember { mutableStateOf(false) }
    BackHandler(enabled = selectionMode && !showScreenshotSheet) {
        selectionMode = false
        selectedMessageIds = emptySet()
    }
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    // 引用一条消息：菜单「引用」与左滑引用共用，设置输入框上方的引用预览条
    val quoteMessage: (ChatMessage) -> Unit = { msg ->
        quoteTarget = QuoteTarget(
            msgId = msg.msgId,
            senderName = if (msg.isOutgoing) "我" else msg.sender.name,
            text = msg.content.text,
            imageUrl = msg.content.imageUrl
        )
    }

    // 消息菜单操作（参考 Murexide：菜单在各气泡内用 Material3 DropdownMenu 弹出）
    val messageMenuHandlers = MessageMenuHandlers(
        onQuote = { msg -> quoteMessage(msg) },
        onMention = { msg ->
            val name = msg.sender.name
            if (name.isBlank()) return@MessageMenuHandlers
            val prefix = if (input.text.isEmpty() || input.text.last().isWhitespace()) "" else " "
            // 追加「@昵称 」并把光标放在昵称后面的空格之后，可直接继续输入
            val newText = "${input.text}$prefix@$name "
            input = TextFieldValue(
                text = newText,
                selection = TextRange(newText.length)
            )
            editingMsg = null
            quoteTarget = null
            inputContentType = MessageType.TEXT
            showExpressionPicker = false
            focusInputToken++
        },
        canMention = conversation.chatType == 2,
        onCopy = { msg ->
            clipboardManager.setText(AnnotatedString(msg.content.text))
            UnoToast.show("已复制")
        },
        onEdit = { msg ->
            input = TextFieldValue(
                text = msg.content.text,
                selection = TextRange(msg.content.text.length)
            )
            editingMsg = msg
            quoteTarget = null
            selectedInstruction = null
            showInstructionPicker = false
            inputContentType = when (msg.contentType) {
                MessageType.MARKDOWN -> MessageType.MARKDOWN
                MessageType.HTML -> MessageType.HTML
                else -> MessageType.TEXT
            }
        },
        onRecall = { msg -> viewModel.recallMessage(msg.msgId) },
        onRepeat = { msg ->
            if (msg.msgId.isBlank()) return@MessageMenuHandlers
            scope.launch {
                try {
                    val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                        ?: return@launch
                    val resp = ApiClient.apiService.forwardMessage(
                        token,
                        ForwardMessageRequest(
                            msgId = msg.msgId,
                            chatType = conversation.chatType,
                            receive = listOf(
                                ForwardReceiveRequest(
                                    chatId = conversation.chatId,
                                    chatType = conversation.chatType
                                )
                            )
                        )
                    )
                    val body = resp.body()
                    if (!resp.isSuccessful || body == null || body.code != 1) {
                        UnoToast.show("+1 失败：${body?.msg ?: "转发失败"}")
                    }
                } catch (_: Exception) {
                    UnoToast.show("+1 失败，请稍后重试")
                }
            }
        },
        onSelect = { msg ->
            selectionMode = true
            selectedMessageIds = setOf(msg.msgId)
            quoteTarget = null
            editingMsg = null
            showExpressionPicker = false
        }
    )

    // 消息按钮点击：按 actionType 分发——打开链接 / 复制文本 / 点击上报
    val handleButtonClick: (MessageButton, ChatMessage) -> Unit = { button, message ->
        when (button.actionType) {
            BUTTON_ACTION_OPEN_URL -> {
                runCatching { uriHandler.openUri(button.url) }
                    .onFailure { UnoToast.show("无法打开链接") }
            }

            BUTTON_ACTION_COPY -> {
                clipboardManager.setText(AnnotatedString(button.value))
                UnoToast.show("已复制")
            }

            BUTTON_ACTION_REPORT -> {
                viewModel.reportButton(message.msgId, message.sender.id, button.value)
            }
        }
    }

    // 发送：短按恒发纯文本；长按格式菜单可指定 Markdown / HTML；编辑消息默认沿用原格式
    // 选中的普通/自定义输入指令随消息带上 instruction_id，发送后即清除选中态
    val doSend = { formatOverride: Int? ->
        val text = input.text
        input = TextFieldValue("")
        val editing = editingMsg
        val contentType = formatOverride ?: inputContentType
        val instructionId = if (editing == null) selectedInstruction?.id else null
        if (editing != null) {
            viewModel.editMessage(editing.msgId, text, contentType)
            editingMsg = null
            quoteTarget = null
        } else {
            viewModel.sendText(text, quoteTarget, contentType, instructionId)
            quoteTarget = null
        }
        selectedInstruction = null
        inputContentType = MessageType.TEXT
        Unit
    }

    // 指令点击：直发立即发送 "/name"，普通指令选中后填输入框，自定义输入指令打开表单
    val handleInstructionClick: (UnoInstruction) -> Unit = { instruction ->
        showInstructionPicker = false
        showExpressionPicker = false
        when {
            instruction.auth == 1 -> UnoToast.show("该指令已禁用")
            instruction.auth == 2 && state.myRole < 100 -> UnoToast.show("仅群主可用该指令")
            instruction.auth == 3 && state.myRole < 2 -> UnoToast.show("仅群主和管理员可用该指令")
            instruction.isDirect -> {
                val text = "/${instruction.name}"
                selectedInstruction = null
                viewModel.sendText(text, quoteTarget, MessageType.TEXT, instruction.id)
                input = TextFieldValue("")
                quoteTarget = null
                editingMsg = null
                inputContentType = MessageType.TEXT
            }
            instruction.isCustomInput -> {
                formInstruction = instruction
            }
            else -> {
                selectedInstruction = instruction
                if (instruction.defaultText.isNotBlank() && input.text.isBlank()) {
                    input = TextFieldValue(
                        text = instruction.defaultText,
                        selection = TextRange(instruction.defaultText.length)
                    )
                }
                focusInputToken++
            }
        }
    }

    // 跳转高亮：闪烁一段时间后通知 VM 清理（滚动定位由 MessageList 消费）
    LaunchedEffect(state.highlightMsgId) {
        if (!state.highlightMsgId.isNullOrBlank()) {
            kotlinx.coroutines.delay(1600)
            viewModel.consumeHighlight()
        }
    }

    // 一次性 toast（上传失败等）
    LaunchedEffect(state.toast) {
        state.toast?.let {
            UnoToast.show(it)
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
    // 首帧不建 backdrop：解锁/进入聊天瞬间，列表还在加载，此时创建录制层会与
    // 首帧组合、消息加载挤在一起造成卡顿。等消息出来后再启用玻璃采样。
    val liquidBackdrop = if (liquidGlassEnabled && state.messages.isNotEmpty()) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else {
        null
    }

    CompositionLocalProvider(
        LocalBubbleStyle provides bubbleStyle,
        LocalLiquidGlassBackdrop provides liquidBackdrop,
        LocalOpenUserProfile provides onOpenUserProfile,
        LocalOpenBotProfile provides onOpenBotProfile,
        LocalOpenExternalReader provides { readerUrl = it }
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            // 左右与底部保留安全区；顶部不 padding，让壁纸/消息区延伸到状态栏下方，
            // 避免悬浮顶栏上方露出一条 background 色的横条。顶部安全区由顶栏/列表自己处理。
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                )
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 只要开了液态玻璃且开了悬浮顶栏，首帧就直接走玻璃顶栏布局；
            // messages 还没加载完时 backdrop 为 null，玻璃控件会退化成实色胶囊，
            // 不会先闪一帧「关闭液态玻璃」的普通顶栏。
            val floatingTopBarActive = floatingTopBar && liquidGlassEnabled

            // 顶栏「更多」：群聊进群详情，机器人进机器人资料，私聊进对方资料
            val onMoreClick: () -> Unit = {
                when {
                    isGroup -> onOpenGroupInfo(conversation.chatId, conversation.name, conversation.avatarUrl)
                    conversation.chatType == 3 ->
                        onOpenBotProfile(conversation.chatId, conversation.name, conversation.avatarUrl)
                    else -> onOpenUserProfile(conversation.chatId, conversation.name, conversation.avatarUrl)
                }
            }

            // 消息区容器：顶栏（悬浮玻璃 / 普通毛玻璃）都会作为覆盖层盖在它上面，
            // 这样顶栏才能采样到下方延伸进状态栏的壁纸与消息内容。
            Box(modifier = Modifier.weight(1f)) {
                // 录制层：壁纸 + 列表专供 backdrop / haze 采样；玻璃顶栏在其外部，避免自引用递归
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(if (liquidBackdrop != null) Modifier.layerBackdrop(liquidBackdrop) else Modifier)
                        .materialSource(hazeState)
                ) {
                    // 聊天背景：应用范围为「所有页面」时背景已由 MainScreen 底层统一铺，
                    // 这里不再重复叠加；仅聊天页范围时才在消息区单独铺云端背景图
                    if (!LocalAppBackgroundEnabled.current) {
                        state.chatBackgroundUrl?.let { bgUrl ->
                            val bgModel = rememberChatBackgroundModel(resolveBackgroundUrl(bgUrl))
                            AsyncImage(
                                model = bgModel,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize().chatBackgroundBlur(),
                                alpha = LocalChatBackgroundOpacity.current
                            )
                        }
                    }
                    when {
                        state.messages.isNotEmpty() -> MessageList(
                            messages = state.messages,
                            isGroup = isGroup,
                            myAvatarUrl = state.myAvatarUrl,
                            isLoadingMore = state.isLoadingMore,
                            hasMore = state.hasMore,
                            lastSentMsgId = state.lastSentMsgId,
                            lastIncomingMsgId = state.lastIncomingMsgId,
                            menuTrigger = menuTrigger,
                            swipeQuoteEnabled = swipeQuoteEnabled && !selectionMode,
                            onSwipeQuote = quoteMessage,
                            onLoadMore = viewModel::loadOlderMessages,
                            onResend = viewModel::resend,
                            onImageClick = { viewerUrl = it },
                            onVideoClick = { videoViewerUrl = com.uno.yhchat.ui.common.videoDisplayUrl(it) },
                            onStickerClick = { msg -> stickerDetailMessage = msg },
                            settings = bubbleSettings,
                            onEditClick = { msg ->
                                editHistoryMsgId = msg.msgId
                                editHistory = emptyList()
                                editHistoryLoading = true
                                scope.launch {
                                    editHistory = viewModel.loadEditHistory(msg.msgId)
                                    editHistoryLoading = false
                                }
                            },
                            menuConfig = menuConfig,
                            canModerate = canModerate,
                            messageMenuHandlers = messageMenuHandlers,
                            onQuoteClick = { viewModel.jumpToMessage(it) },
                            onButtonClick = handleButtonClick,
                            jumpToMsgId = state.jumpToMsgId,
                            highlightMsgId = state.highlightMsgId,
                            onJumpConsumed = { viewModel.consumeJump() },
                            topSpacing = 6.dp,
                            bottomSpacing = if (bottomBarHeightPx > 0) {
                                bottomBarHeightDp + if (bubbleStyle == BubbleStyle.MX) 6.dp else 18.dp
                            } else if (selectionMode) {
                                98.dp
                            } else {
                                84.dp
                            },
                            groupOwnerId = state.groupOwnerId,
                            groupAdminIds = state.groupAdminIds,
                            selectionMode = selectionMode,
                            selectedIds = selectedMessageIds,
                            onToggleSelection = { msg ->
                                selectedMessageIds = if (msg.msgId in selectedMessageIds) {
                                    selectedMessageIds - msg.msgId
                                } else {
                                    selectedMessageIds + msg.msgId
                                }
                            },
                            consumeFreshMessage = { msgId -> viewModel.consumeFreshMessage(msgId) },
                            onOpenPost = onOpenPost,
                            onDownloadSplit = { target, onStatus ->
                                viewModel.downloadSplitFile(target, context, onStatus)
                            },
                            composerHeightPx = bottomBarHeightPx,
                            chatInputBounds = chatInputBounds
                        )

                        state.error != null && !state.isLoading -> ChatHint(
                            text = state.error.orEmpty(),
                            action = "重试",
                            onAction = viewModel::loadMessages
                        )

                        state.isLoading -> Unit   // 加载态留白，不再铺顶部进度条与骨架
                        else -> ChatHint(
                            text = "这里还没有消息",
                            action = null,
                            onAction = null
                        )
                    }
                }

                if (selectionMode) {
                    // 多选工具栏：取消 / 已选数量 / 全选
                    val selectableIds = remember(state.messages) {
                        state.messages
                            .filter { it.contentType != MessageType.TIP && !it.isRecalled }
                            .map { it.msgId }
                            .toSet()
                    }
                    val allSelected = selectableIds.isNotEmpty() && selectedMessageIds.size >= selectableIds.size
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .zIndex(3f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .glassControl(
                                    shape = CircleShape,
                                    liquidBackdrop = liquidBackdrop,
                                    hazeState = hazeState,
                                    useGlassBar = liquidGlassEnabled,
                                    surfaceAlpha = 0.28f,
                                    staticHighlightAlpha = 0.55f
                                )
                                .clip(CircleShape)
                                .clickable {
                                    selectionMode = false
                                    selectedMessageIds = emptySet()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Close, "取消",
                                tint = colors.onSurface, modifier = Modifier.size(21.dp)
                            )
                        }
                        MochiBlurText(
                            text = "已选 ${selectedMessageIds.size} 条",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            ),
                            color = colors.onSurface
                        )
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .glassControl(
                                    shape = CircleShape,
                                    liquidBackdrop = liquidBackdrop,
                                    hazeState = hazeState,
                                    useGlassBar = liquidGlassEnabled,
                                    surfaceAlpha = 0.28f,
                                    staticHighlightAlpha = 0.45f
                                )
                                .clip(CircleShape)
                                .clickable {
                                    selectedMessageIds = if (allSelected) emptySet() else selectableIds
                                }
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allSelected) "取消全选" else "全选",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onSurface
                            )
                        }
                    }
                } else {
                // 顶栏覆盖层：液态玻璃开→玻璃胶囊（自带状态栏避让），关闭→通栏毛玻璃（含状态栏区域模糊）
                // 下方叠加看板面板（Murexide BoardPanel），展开时透出下方消息采样毛玻璃
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .then(if (floatingTopBarActive) Modifier.statusBarsPadding() else Modifier)
                        .zIndex(2f)
                ) {
                    ChatTopBar(
                        name = conversation.name,
                        avatarUrl = conversation.avatarUrl,
                        isGroup = isGroup,
                        memberCount = state.groupMemberCount,
                        floating = floatingTopBarActive,
                        liquidBackdrop = liquidBackdrop,
                        hazeState = hazeState,
                        hasBoard = state.boardPanel.boards.isNotEmpty(),
                        boardExpanded = state.boardPanel.isExpanded,
                        onToggleBoard = viewModel::toggleBoard,
                        onBack = onBack,
                        onMoreClick = onMoreClick
                    )

                    val boardUriHandler = LocalUriHandler.current
                    AnimatedVisibility(
                        visible = state.boardPanel.isExpanded && state.boardPanel.boards.isNotEmpty(),
                        enter = fadeIn(Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate)) +
                            expandVertically(Motion.tweenSpec(220, motion, Motion.EmphasizedDecelerate)),
                        exit = fadeOut(Motion.tweenSpec(120, motion, Motion.EmphasizedAccelerate)) +
                            shrinkVertically(Motion.tweenSpec(160, motion, Motion.EmphasizedAccelerate))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .glassControl(
                                    shape = RoundedCornerShape(20.dp),
                                    liquidBackdrop = liquidBackdrop,
                                    hazeState = hazeState,
                                    useGlassBar = liquidGlassEnabled,
                                    isInteractive = false
                                )
                        ) {
                            BoardPanel(
                                boards = state.boardPanel.boards,
                                onImageClick = { viewerUrl = it },
                                onUriClick = { url -> runCatching { boardUriHandler.openUri(url) } }
                            )
                        }
                    }
                }
                }
            }
        }

        // 底部：多选时替换为生成截图操作栏；否则显示表情面板 + 输入栏
        Box(modifier = Modifier.align(Alignment.BottomCenter)) {
            // 表情 / 指令面板与输入栏之间的液态融球颈部
            UnoMetaballLink(
                primary = chatInputBounds.value,
                secondary = chatPanelBounds.value,
                progress = chatPanelMetaball,
                color = colors.surfaceContainerHigh.copy(alpha = 0.88f),
                modifier = Modifier.matchParentSize(),
                fuse = 28.dp,
                restGap = 48.dp,
                primaryCorner = 28.dp,
                secondaryCorner = 22.dp
            )
        Column(
            modifier = Modifier.onSizeChanged { bottomBarHeightPx = it.height }
        ) {
            if (selectionMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .height(54.dp)
                        .glassControl(
                            shape = RoundedCornerShape(27.dp),
                            liquidBackdrop = liquidBackdrop,
                            hazeState = hazeState,
                            useGlassBar = liquidGlassEnabled,
                            surfaceAlpha = 0.30f,
                            staticHighlightAlpha = 0.5f
                        )
                        .clip(RoundedCornerShape(27.dp))
                        .clickable(enabled = selectedMessageIds.isNotEmpty()) {
                            if (selectedMessageIds.isNotEmpty()) showScreenshotSheet = true
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Image,
                            contentDescription = null,
                            tint = if (selectedMessageIds.isNotEmpty()) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "生成截图（${selectedMessageIds.size}）",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selectedMessageIds.isNotEmpty()) colors.primary else colors.onSurfaceVariant
                        )
                    }
                }
            } else {
            androidx.compose.animation.AnimatedVisibility(
                visible = showExpressionPicker,
                enter = fadeIn(Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate)) +
                        expandVertically(Motion.tweenSpec(220, motion, Motion.EmphasizedDecelerate), expandFrom = Alignment.Top),
                exit = fadeOut(Motion.tweenSpec(120, motion, Motion.EmphasizedAccelerate)) +
                        shrinkVertically(Motion.tweenSpec(160, motion, Motion.EmphasizedAccelerate), shrinkTowards = Alignment.Top)
            ) {
                ExpressionPanel(
                    onPickExpression = { code ->
                        // 插入表情码后把光标放在追加内容之后，避免光标跳回行首
                        val newText = input.text + code
                        input = TextFieldValue(newText, TextRange(newText.length))
                    },
                    onSendSticker = { key, url ->
                        viewModel.sendStickerImage(key, url)
                        showExpressionPicker = false
                    },
                    onToast = { msg -> UnoToast.show(msg) },
                    onOpenManager = {
                        showExpressionPicker = false
                        onOpenStickerManager()
                    },
                    onDismiss = { showExpressionPicker = false },
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    liquidGlassEnabled = liquidGlassEnabled,
                    modifier = Modifier.unoTrackBounds(chatPanelBounds)
                )
            }
            val canUseInstructions = conversation.chatType == 2 || conversation.chatType == 3
            androidx.compose.animation.AnimatedVisibility(
                visible = showInstructionPicker && canUseInstructions && editingMsg == null,
                enter = fadeIn(Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate)) +
                        expandVertically(Motion.tweenSpec(220, motion, Motion.EmphasizedDecelerate), expandFrom = Alignment.Bottom),
                exit = fadeOut(Motion.tweenSpec(120, motion, Motion.EmphasizedAccelerate)) +
                        shrinkVertically(Motion.tweenSpec(160, motion, Motion.EmphasizedAccelerate), shrinkTowards = Alignment.Bottom)
            ) {
                InstructionPicker(
                    instructions = state.instructions,
                    isLoading = state.instructionsLoading,
                    error = state.instructionsError,
                    onInstructionClick = handleInstructionClick,
                    onRetry = viewModel::loadInstructions,
                    onDismiss = { showInstructionPicker = false },
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    liquidGlassEnabled = liquidGlassEnabled,
                    modifier = Modifier.unoTrackBounds(chatPanelBounds)
                )
            }
            val keyboardController = LocalSoftwareKeyboardController.current
            ChatInputBar(
                value = input,
                onValueChange = { input = it },
                onSend = { doSend(if (editingMsg != null) null else MessageType.TEXT) },
                onSendWithFormat = { type -> doSend(type) },
                onPickMedia = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                onPickFile = { filePicker.launch("*/*") },
                onExpressionClick = {
                    showInstructionPicker = false
                    // 展开面板时收起键盘，避免面板被键盘顶到屏幕外
                    if (!showExpressionPicker) keyboardController?.hide()
                    showExpressionPicker = !showExpressionPicker
                },
                showInstructionButton = canUseInstructions && editingMsg == null,
                instructionOpen = showInstructionPicker,
                expressionOpen = showExpressionPicker,
                selectedInstruction = selectedInstruction,
                onToggleInstructions = {
                    showExpressionPicker = false
                    if (!showInstructionPicker) keyboardController?.hide()
                    showInstructionPicker = !showInstructionPicker
                },
                onClearInstruction = { selectedInstruction = null },
                quote = quoteTarget,
                onCancelQuote = { quoteTarget = null },
                editingTarget = editingMsg?.content?.text,
                onCancelEdit = {
                    editingMsg = null
                    inputContentType = MessageType.TEXT
                },
                isUploading = state.isUploadingImage,
                uploadProgress = state.uploadProgress,
                myAvatarUrl = state.myAvatarUrl,
                isLargeScreen = isLargeScreen,
                hazeState = hazeState,
                liquidBackdrop = liquidBackdrop,
                focusRequester = inputFocusRequester,
                focusToken = focusInputToken,
                metaballBounds = chatInputBounds
            )
            }
        }
        }

        if (showScreenshotSheet) {
            val selectedMessages = remember(selectedMessageIds, state.messages) {
                state.messages.filter { it.msgId in selectedMessageIds }
            }
            ChatScreenshotSheet(
                messages = selectedMessages,
                chatName = conversation.name,
                chatId = conversation.chatId,
                chatAvatar = conversation.avatarUrl,
                chatType = conversation.chatType,
                ownerId = state.groupOwnerId,
                adminIds = state.groupAdminIds,
                isUno = bubbleStyle == BubbleStyle.UNO,
                bubbleOpacity = bubbleOpacity,
                isDay = colors.background.luminance() > 0.5f,
                myAvatarUrl = state.myAvatarUrl,
                backgroundUrl = resolveBackgroundUrl(
                    if (LocalAppBackgroundEnabled.current)
                        appBackgroundUrl.ifBlank { state.chatBackgroundUrl }
                    else state.chatBackgroundUrl
                ),
                backgroundOpacity = LocalChatBackgroundOpacity.current,
                onDismiss = { showScreenshotSheet = false }
            )
        }
    }
    }

    // 自定义输入指令表单弹窗：提交后以 content_type=5 + form_json + instruction_id 发出
    // visible 驱动弹层退场动画，内部自行保留最后一条指令
    InstructionFormSheet(
        visible = formInstruction != null,
        instruction = formInstruction,
        onDismiss = { formInstruction = null },
        onSubmit = { formJson, displayText ->
            val instruction = formInstruction
            if (instruction != null) {
                viewModel.sendFormMessage(formJson, displayText, instruction.id)
                selectedInstruction = null
                quoteTarget = null
            }
            formInstruction = null
        }
    )

    // 编辑历史弹窗：点击气泡「已编辑」后，按消息类型还原各次编辑前的内容
    // 历史里自带的按钮点击时，用原消息(msgId/senderId)发请求，即「发送原来的请求」
    editHistoryMsgId?.let { hid ->
        val historyMsg = state.messages.firstOrNull { it.msgId == hid }
        EditHistoryDialog(
            entries = editHistory,
            loading = editHistoryLoading,
            onDismiss = { editHistoryMsgId = null },
            onImageClick = { viewerUrl = it },
            onButtonClick = { button ->
                if (historyMsg != null) handleButtonClick(button, historyMsg)
                else if (button.actionType == BUTTON_ACTION_COPY) {
                    clipboardManager.setText(AnnotatedString(button.value))
                    UnoToast.show("已复制")
                }
                Unit
            }
        )
    }

    // 多平台免登录内容阅读页
    readerUrl?.let { url ->
        ExternalContentReaderDialog(
            url = url,
            onDismiss = { readerUrl = null },
            onImageClick = { imageUrl -> viewerUrl = imageUrl }
        )
    }

    // 全屏看图：放在 Column 之外，铺满整个窗口
    viewerUrl?.let { url ->
        ImageViewerDialog(
            rawUrl = url,
            onDismiss = { viewerUrl = null }
        )
    }

    // 全屏视频播放
    videoViewerUrl?.let { url ->
        VideoPlayerDialog(
            url = url,
            onDismiss = { videoViewerUrl = null }
        )
    }

    // 对方表情消息的详情弹层：单个表情详情 + 表情包合集信息
    stickerDetailMessage?.let { msg ->
        StickerDetailSheet(
            message = msg,
            onDismiss = { stickerDetailMessage = null },
            onViewImage = { url ->
                stickerDetailMessage = null
                viewerUrl = url
            }
        )
    }
}

// ------------------------------------------------------------
// 顶栏：普通版（Uno 自有语言） / Murexide 风格液态悬浮玻璃版，由开关切换
// ------------------------------------------------------------

/** 顶栏副标题：私聊显示「私聊」，群聊显示「群聊 · 共XX人」（人数未加载到前只显示「群聊」） */
private fun chatSubtitle(isGroup: Boolean, memberCount: Long): String = when {
    !isGroup -> "私聊"
    memberCount > 0 -> "群聊 · 共${memberCount}人"
    else -> "群聊"
}

@Composable
private fun ChatTopBar(
    name: String,
    avatarUrl: String,
    isGroup: Boolean,
    memberCount: Long,
    floating: Boolean,
    liquidBackdrop: Backdrop?,
    hazeState: HazeState,
    hasBoard: Boolean = false,
    boardExpanded: Boolean = false,
    onToggleBoard: () -> Unit = {},
    onBack: () -> Unit,
    onMoreClick: () -> Unit
) {
    if (floating) {
        FloatingChatTopBar(
            name = name,
            avatarUrl = avatarUrl,
            isGroup = isGroup,
            memberCount = memberCount,
            liquidBackdrop = liquidBackdrop,
            hazeState = hazeState,
            hasBoard = hasBoard,
            boardExpanded = boardExpanded,
            onToggleBoard = onToggleBoard,
            onBack = onBack,
            onMoreClick = onMoreClick
        )
        return
    }

    // ---- 普通顶栏（关闭液态玻璃）：MD3e 紧凑布局，顶部纯色渐隐 + 头像 + 两行标题 + 圆形 tonal 按钮 ----
    val colors = MaterialTheme.colorScheme
    val subtitle = chatSubtitle(isGroup, memberCount)
    // 顶部不透明遮住滚上去的消息，底部一小段渐隐，避免出现硬边
    val fadeBrush = Brush.verticalGradient(
        0f to colors.background,
        0.7f to colors.background.copy(alpha = 0.96f),
        1f to colors.background.copy(alpha = 0f)
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(fadeBrush)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .heightIn(min = 64.dp)
                .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 返回：Mochi 共享顶部按钮（跨页按压形变）
            UnoBarBackButton(
                onBack = onBack,
                modifier = Modifier.size(44.dp),
                navId = "uno.shared.back"
            )

            Spacer(Modifier.width(10.dp))

            RemoteAvatar(
                url = avatarUrl,
                size = 36.dp,
                contentDescription = name.takeIf { it.isNotBlank() }
            )

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                MochiBlurText(
                    text = name.ifBlank { "会话" },
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp
                    ),
                    color = colors.onSurface,
                    maxLines = 1
                )
                Spacer(Modifier.height(1.dp))
                MochiBlurText(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }

            // 看板展开 / 收起箭头集成在标题右侧
            if (hasBoard) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onToggleBoard),
                    contentAlignment = Alignment.Center
                ) {
                    MochiMorphIcon(
                        icon = if (boardExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        tint = colors.onSurfaceVariant,
                        size = 22.dp
                    )
                }
                Spacer(Modifier.width(2.dp))
            }

            // 更多：圆形 tonal 按钮
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
                    .clickable(onClick = onMoreClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "更多",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Murexide 风格液态悬浮顶栏：
 * 不加任何顶部遮罩，返回 / 标题 / 更多各自是独立的玻璃胶囊，
 * 直接悬浮在消息内容之上，backdrop 采样下方画面呈现真实液态玻璃折射。
 */
@Composable
private fun FloatingChatTopBar(
    name: String,
    avatarUrl: String,
    isGroup: Boolean,
    memberCount: Long,
    liquidBackdrop: Backdrop?,
    hazeState: HazeState,
    hasBoard: Boolean,
    boardExpanded: Boolean,
    onToggleBoard: () -> Unit,
    onBack: () -> Unit,
    onMoreClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val controlSize = 48.dp
    // 消息还没加载完时 backdrop 尚未建立：此时用不透明度更高的实色胶囊，
    // 布局与玻璃版完全一致，数据到位后直接切到玻璃采样，不改变布局、不闪跳。
    val glassActive = liquidBackdrop != null
    val surfaceAlpha = if (glassActive) 0.28f else 0.88f
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = controlSize + 8.dp)
                .padding(horizontal = 4.dp)
                .zIndex(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 返回：液态玻璃 + Mochi 共享顶部按钮
            UnoSharedGlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                liquidBackdrop = liquidBackdrop,
                hazeState = hazeState,
                size = controlSize,
                navId = "uno.shared.back",
                contentKey = "back",
                surfaceAlpha = surfaceAlpha
            )

            Spacer(Modifier.width(4.dp))

            // 标题：圆角玻璃胶囊（头像 + 名称 + 类型，看板箭头内嵌在胶囊右侧）
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(controlSize)
                    .glassControl(
                        shape = RoundedCornerShape(controlSize / 2),
                        liquidBackdrop = liquidBackdrop,
                        hazeState = hazeState,
                        useGlassBar = glassActive,
                        surfaceAlpha = surfaceAlpha,
                        staticHighlightAlpha = 0.4f
                    )
                    .clip(RoundedCornerShape(controlSize / 2))
                    .padding(start = 6.dp, end = if (hasBoard) 6.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RemoteAvatar(
                    url = avatarUrl,
                    size = 36.dp,
                    contentDescription = name.takeIf { it.isNotBlank() }
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    MochiBlurText(
                        text = name.ifBlank { "会话" },
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp
                        ),
                        color = colors.onSurface,
                        maxLines = 1
                    )
                    MochiBlurText(
                        text = chatSubtitle(isGroup, memberCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                if (hasBoard) {
                    Spacer(Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleBoard),
                        contentAlignment = Alignment.Center
                    ) {
                        MochiMorphIcon(
                            icon = if (boardExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            tint = colors.onSurface,
                            size = 20.dp
                        )
                    }
                }
            }

            Spacer(Modifier.width(4.dp))

            // 更多：圆形玻璃按钮
            Box(
                modifier = Modifier
                    .size(controlSize)
                    .glassControl(
                        shape = CircleShape,
                        liquidBackdrop = liquidBackdrop,
                        hazeState = hazeState,
                        useGlassBar = glassActive,
                        surfaceAlpha = surfaceAlpha,
                        staticHighlightAlpha = 0.55f
                    )
                    .clickable(onClick = onMoreClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MoreVert, "更多",
                    tint = colors.onSurfaceVariant, modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

/** 顶栏圆形按钮：半透明表面 + 细描边，深浅色下都干净，不吃 backdrop。 */
@Composable
private fun TopBarCircleButton(
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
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
    lastIncomingMsgId: String? = null,
    menuTrigger: String,
    swipeQuoteEnabled: Boolean,
    onSwipeQuote: (ChatMessage) -> Unit,
    onLoadMore: () -> Unit,
    onResend: (ChatMessage) -> Unit,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onStickerClick: (ChatMessage) -> Unit,
    settings: BubbleSettings,
    onEditClick: (ChatMessage) -> Unit,
    menuConfig: MenuConfig,
    canModerate: Boolean,
    messageMenuHandlers: MessageMenuHandlers,
    onQuoteClick: (String) -> Unit,
    onButtonClick: (MessageButton, ChatMessage) -> Unit,
    jumpToMsgId: String?,
    highlightMsgId: String?,
    onJumpConsumed: () -> Unit,
    topSpacing: Dp = 6.dp,
    bottomSpacing: Dp = 10.dp,
    groupOwnerId: String = "",
    groupAdminIds: Set<String> = emptySet(),
    selectionMode: Boolean = false,
    selectedIds: Set<String> = emptySet(),
    onToggleSelection: (ChatMessage) -> Unit = {},
    consumeFreshMessage: (String) -> Boolean = { false },
    onOpenPost: (Long) -> Unit = {},
    onDownloadSplit: suspend (ChatMessage, (String) -> Unit) -> Result<com.uno.yhchat.data.network.splitfile.SplitFileController.SplitDownloadResult> = { _, _ -> Result.failure(IllegalStateException("分块下载不可用")) },
    composerHeightPx: Int = 0,
    chatInputBounds: MutableState<Rect?>? = null
) {
    // 悬浮输入栏占据底部空间，列表内容需要让出这段距离，避免最后一条被遮挡
    // reverseLayout：index 0 贴在底部；最旧的消息在 ordered 的最后一个
    val ordered = remember(messages) { messages.asReversed() }
    val isMx = LocalBubbleStyle.current == BubbleStyle.MX
    // 仅 MX 气泡风格使用悬浮头像层；默认 Uno / Classic 跳过整表包装与锚点清理
    val floatingItems = remember(ordered, isMx) {
        if (isMx) ordered.map { FloatingAvatarItemData(it) } else emptyList()
    }
    // 实测每条消息在列表容器内的纵向位置，供悬浮头像精确吸附（不依赖 reverseLayout 的 offset 语义）
    val avatarAnchors = remember { mutableStateMapOf<String, FloatingAvatarAnchor>() }
    LaunchedEffect(ordered, isMx) {
        if (!isMx) return@LaunchedEffect
        val activeIds = ordered.mapTo(HashSet()) { it.msgId }
        avatarAnchors.keys.retainAll(activeIds)
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 是否离开底部（用于显示「回到底部」悬浮按钮）。reverseLayout 下 index 0 = 视觉底部最新消息
    val showJumpToBottom by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 3 ||
                    (listState.firstVisibleItemIndex == 3 && listState.firstVisibleItemScrollOffset > 0)
        }
    }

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

    val latestMessages by rememberUpdatedState(messages)
    LaunchedEffect(Unit) {
        var lastMsgId: String? = null
        var lastTextLength = 0
        snapshotFlow {
            val last = latestMessages.lastOrNull()
            last?.msgId to (last?.content?.text?.length ?: 0)
        }.collect { (msgId, textLength) ->
            if (msgId.isNullOrBlank()) return@collect
            val isNew = msgId != lastMsgId
            val grew = !isNew && textLength > lastTextLength
            val first = lastMsgId == null
            lastMsgId = msgId
            lastTextLength = textLength
            if (!first && (isNew || (grew && !listState.canScrollBackward))) {
                listState.animateScrollToItem(index = 0)
            }
        }
    }

    // 点击引用：定位到被引用的消息；消息还没加载时先把更早的历史拉出来再找
    LaunchedEffect(jumpToMsgId, ordered.size, isLoadingMore) {
        if (jumpToMsgId.isNullOrBlank()) return@LaunchedEffect
        val index = ordered.indexOfFirst { it.msgId == jumpToMsgId }
        if (index >= 0) {
            kotlinx.coroutines.delay(80)   // 等列表稳定后再滚动
            listState.animateScrollToItem(index = index)
            onJumpConsumed()
        } else if (!isLoadingMore && hasMore) {
            // 还没加载到：继续往前翻历史，加载完成后本 effect 会因 size 变化重跑
            onLoadMore()
        } else if (!hasMore) {
            // 翻到最早仍找不到（可能已删除），放弃定位
            onJumpConsumed()
        }
    }

    // 全部使用行内头像（见 MessageRow 的 isGroupTop 分支）
    val jumpFabBounds = rememberUnoBounds()
    Box(modifier = Modifier.fillMaxSize()) {
        // 回到底部悬浮按钮与输入栏之间的液态融球颈部
        UnoMetaballLink(
            primary = chatInputBounds?.value,
            secondary = jumpFabBounds.value,
            progress = if (showJumpToBottom) 1f else 0f,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
            modifier = Modifier.fillMaxSize(),
            fuse = 26.dp,
            restGap = 52.dp,
            primaryCorner = 28.dp,
            secondaryCorner = 24.dp
        )
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            reverseLayout = true,
            contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = topSpacing, bottom = bottomSpacing),
            verticalArrangement = Arrangement.spacedBy(settings.spacing.dp)
        ) {
            itemsIndexed(
                items = ordered,
                key = { _, message -> message.msgId },
                contentType = { _, message -> message.contentType }
            ) { index, message ->
                val older = ordered.getOrNull(index + 1)   // 更早的一条（视觉更上）
                val newer = ordered.getOrNull(index - 1)   // 更新的（时间更新、视觉更下）

                // 组内第一条（时间最早、视觉最上）：决定昵称与粘连圆角的顶边
                val isGroupTop = older == null || !sameGroup(older, message)
                // 组内最后一条（时间最新、视觉最下）：气泡在此收尾并长出朝向头像的小尾巴
                val isGroupBottom = newer == null || !sameGroup(newer, message)

                val animateEnter = remember(message.msgId) { consumeFreshMessage(message.msgId) }
                MessageRow(
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = MessagePlacementSpec,
                        fadeOutSpec = MessageFadeOutSpec
                    ),
                    message = message,
                    isGroupTop = isGroupTop,
                    isGroupBottom = isGroupBottom,
                    showSenderName = isGroup && !message.isOutgoing && isGroupTop,
                    myAvatarUrl = myAvatarUrl,
                    animateEntry = animateEnter,
                    highlighted = message.msgId == highlightMsgId,
                    onResend = { onResend(message) },
                    onImageClick = onImageClick,
                    onVideoClick = onVideoClick,
                    onStickerClick = onStickerClick,
                    settings = settings,
                    onEditClick = { onEditClick(message) },
                    menuTrigger = menuTrigger,
                    swipeQuoteEnabled = swipeQuoteEnabled && !selectionMode,
                    onSwipeQuote = { onSwipeQuote(message) },
                    menuConfig = menuConfig,
                    canModerate = canModerate,
                    messageMenuHandlers = messageMenuHandlers,
                    onQuoteClick = onQuoteClick,
                    onButtonClick = onButtonClick,
                    onDownloadSplit = onDownloadSplit,
                    selectionMode = selectionMode,
                    selected = message.msgId in selectedIds,
                    onToggleSelect = { onToggleSelection(message) },
                    onBoundsChanged = if (isMx) { msgId, anchor ->
                        val prev = avatarAnchors[msgId]
                        if (prev == null ||
                            kotlin.math.abs(prev.topPx - anchor.topPx) > 0.5f ||
                            kotlin.math.abs(prev.bottomPx - anchor.bottomPx) > 0.5f
                        ) {
                            avatarAnchors[msgId] = anchor
                        }
                    } else null,
                    roleLabel = when {
                        isGroup && !message.isOutgoing && groupOwnerId.isNotBlank() &&
                                message.sender.id == groupOwnerId -> "群主"
                        isGroup && !message.isOutgoing && message.sender.id in groupAdminIds -> "管理员"
                        else -> null
                    },
                    onOpenPost = onOpenPost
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
                            AppLoadingIndicator(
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

        if (isMx) {
            val openProfile = LocalOpenUserProfile.current
            val openBotProfile = LocalOpenBotProfile.current
            FloatingAvatarsLayer(
                listState = listState,
                items = floatingItems,
                anchors = avatarAnchors,
                composerHeightPx = composerHeightPx,
                myAvatarUrl = myAvatarUrl,
                showMyAvatar = settings.showMyAvatar,
                onAvatarClick = { msg ->
                    if (msg.isOutgoing) return@FloatingAvatarsLayer
                    if (msg.sender.type == 3) {
                        openBotProfile(msg.sender.id, msg.sender.name, msg.sender.avatarUrl)
                    } else {
                        openProfile(msg.sender.id, msg.sender.name, msg.sender.avatarUrl)
                    }
                },
                // 群聊长按悬浮头像直接 @ 对方，与行内头像、长按消息保持一致
                onAvatarLongClick = { msg ->
                    if (!msg.isOutgoing && messageMenuHandlers.canMention) {
                        messageMenuHandlers.onMention(msg)
                    }
                },
                modifier = Modifier.matchParentSize()
            )
        }

        // 回到底部（最新消息）：翻看更早消息离开底部时出现在右下角
        val motion = LocalMotionConfig.current
        AnimatedVisibility(
            visible = showJumpToBottom,
            enter = fadeIn(Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate)) +
                slideInVertically(Motion.tweenSpec(220, motion, Motion.EmphasizedDecelerate)) { it / 2 },
            exit = fadeOut(Motion.tweenSpec(140, motion, Motion.EmphasizedAccelerate)) +
                slideOutVertically(Motion.tweenSpec(160, motion, Motion.EmphasizedAccelerate)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 14.dp)
        ) {
            UnoGlassFab(
                onClick = {
                    scope.launch { listState.animateScrollToItem(index = 0) }
                },
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "回到底部",
                modifier = Modifier.unoTrackBounds(jumpFabBounds),
                size = 48.dp,
                surfaceAlpha = 0.58f
            )
        }
    }
}

/** 同一个人的消息，且间隔不超过 3 分钟，才算同一条气泡组 */
private const val GROUP_WINDOW_MS = 3 * 60 * 1000L

private fun sameGroup(a: ChatMessage, b: ChatMessage): Boolean =
    !a.isRecalled && !b.isRecalled &&
            a.contentType != MessageType.TIP && b.contentType != MessageType.TIP &&
            a.isOutgoing == b.isOutgoing &&
            a.sender.id == b.sender.id &&
            a.sender.name == b.sender.name &&
            kotlin.math.abs(a.sendTimestampMs - b.sendTimestampMs) <= GROUP_WINDOW_MS

/** 系统提示消息：参照 Murexide 的 TipContent，居中半透明圆角胶囊、小号文字 */
@Composable
private fun TipMessageNotice(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colors.surfaceContainerHigh.copy(alpha = 0.6f),
            contentColor = colors.onSurface
        ) {
            Text(
                text = text,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

/** 撤回提示：居中的淡色胶囊，头像嵌在胶囊左端成为整体，不割裂。 */
@Composable
private fun RecalledNotice(
    text: String,
    avatarUrl: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.onSurfaceVariant.copy(alpha = 0.10f))
            .padding(start = 5.dp, end = 14.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 头像嵌在胶囊内部左侧，尺寸与胶囊高度相当
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (avatarUrl.isNotBlank()) {
                RemoteAvatar(url = avatarUrl, size = 22.dp)
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = colors.onSurfaceVariant.copy(alpha = 0.85f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MessageRow(
    modifier: Modifier = Modifier,
    message: ChatMessage,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    showSenderName: Boolean,
    myAvatarUrl: String,
    animateEntry: Boolean,
    highlighted: Boolean,
    menuTrigger: String,
    swipeQuoteEnabled: Boolean,
    onSwipeQuote: () -> Unit,
    onResend: () -> Unit,
    onImageClick: (String) -> Unit,
    onVideoClick: (String) -> Unit,
    onStickerClick: (ChatMessage) -> Unit,
    settings: BubbleSettings,
    onEditClick: () -> Unit,
    menuConfig: MenuConfig,
    canModerate: Boolean,
    messageMenuHandlers: MessageMenuHandlers,
    onQuoteClick: (String) -> Unit,
    onButtonClick: (MessageButton, ChatMessage) -> Unit,
    roleLabel: String? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onDownloadSplit: suspend (ChatMessage, (String) -> Unit) -> Result<com.uno.yhchat.data.network.splitfile.SplitFileController.SplitDownloadResult> = { _, _ -> Result.failure(IllegalStateException("分块下载不可用")) },
    onBoundsChanged: ((String, FloatingAvatarAnchor) -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    val isUno = LocalBubbleStyle.current == BubbleStyle.UNO
    val isMx = LocalBubbleStyle.current == BubbleStyle.MX
    val openProfile = LocalOpenUserProfile.current
    val openBotProfile = LocalOpenBotProfile.current
    // Uno 原创气泡带三角尾巴，头像贴底与尾巴对齐才连成一体；
    // 经典风格没有尾巴，头像沿用垂直居中
    val rowAlignment = if (isUno) Alignment.Bottom else Alignment.CenterVertically

    // 已撤回：居中胶囊，头像嵌在胶囊左端，与提示是一体的
    if (message.isRecalled) {
        val recallTime = formatBubbleTime(message.sendTimestampMs)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            RecalledNotice(
                text = if (outgoing) {
                    "你 在 $recallTime 撤回了一条消息"
                } else {
                    "${message.sender.name.ifBlank { "对方" }} 在 $recallTime 撤回了一条消息"
                },
                avatarUrl = (if (outgoing) {
                    myAvatarUrl.takeIf { it.isNotBlank() } ?: message.sender.avatarUrl
                } else {
                    message.sender.avatarUrl
                })
            )
        }
        return
    }

    // 系统提示消息（群管理操作、进群提示等，contentType=9）：
    // 对齐 Murexide 的做法，居中显示为半透明小胶囊，不带头像、昵称与操作菜单。
    if (message.contentType == MessageType.TIP) {
        TipMessageNotice(text = message.content.text)
        return
    }

    // 对齐 Murexide：新消息入场用 220ms FastOutSlowIn 补间，从下方 10dp 淡入；
    // 只播放一次（fresh 标记被消费），重开会话或主题重组都不会重播抖动。
    val enterProgress = remember(message.msgId) {
        Animatable(if (animateEntry) 0f else 1f)
    }
    LaunchedEffect(message.msgId) {
        if (enterProgress.value < 1f) {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        }
    }
    val enterSlidePx = with(LocalDensity.current) { 10.dp.toPx() }
    // 引用跳转命中后的高亮闪烁：淡入后由 VM 定时清除
    val highlightAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(280),
        label = "message-highlight"
    )

    // 左滑引用（对齐 Canary）：只做纯视觉位移，不改变测量、无通栏底色；
    // 静止时外观与原始完全一致，左滑时气泡跟手移动，露出空白即触发引用。
    val swipeOffsetX = remember(message.msgId) { Animatable(0f) }
    val swipeScope = rememberCoroutineScope()
    val currentSwipeQuote by rememberUpdatedState(onSwipeQuote)
    val density = LocalDensity.current
    val swipeRevealPx = with(density) { 72.dp.toPx() }
    val swipeTriggerPx = swipeRevealPx * 0.6f
    LaunchedEffect(message.msgId) {
        if (swipeOffsetX.value != 0f) swipeOffsetX.snapTo(0f)
    }
    val currentBoundsChanged by rememberUpdatedState(onBoundsChanged)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = if (isGroupTop) 8.dp else 2.dp)
            .graphicsLayer {
                val progress = enterProgress.value
                translationX = swipeOffsetX.value
                alpha = progress
                translationY = (1f - progress) * enterSlidePx
            }
            .clip(RoundedCornerShape(12.dp))
            .background(colors.primary.copy(alpha = 0.16f * highlightAlpha))
            .then(
                if (currentBoundsChanged != null) Modifier.onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    currentBoundsChanged?.invoke(
                        message.msgId,
                        FloatingAvatarAnchor(pos.y, pos.y + coords.size.height)
                    )
                } else Modifier
            ),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = rowAlignment
    ) {
        if (!outgoing) {
            // Murexide 风格：行内头像交给悬浮层，但保留 44dp 头像槽，气泡不会压到头像上
            if (isMx) Spacer(Modifier.width(AvatarSize + 8.dp))
            // Uno 风格：每条消息旁都带头像；经典风格只在组首显示，其余留等宽占位
            else if (isUno || isGroupTop) {
                InlineAvatar(
                    url = message.sender.avatarUrl,
                    label = message.sender.name,
                    modifier = Modifier.padding(end = if (isUno) 6.dp else 8.dp),
                    onClick = {
                        if (message.sender.type == 3) {
                            openBotProfile(
                                message.sender.id,
                                message.sender.name,
                                message.sender.avatarUrl
                            )
                        } else {
                            openProfile(
                                message.sender.id,
                                message.sender.name,
                                message.sender.avatarUrl
                            )
                        }
                    },
                    // 群聊长按头像直接 @ 对方（对齐长按消息 @TA）
                    onLongClick = if (messageMenuHandlers.canMention) {
                        { messageMenuHandlers.onMention(message) }
                    } else null
                )
            } else {
                Spacer(Modifier.width(AvatarSize + 8.dp))
            }
        }

        // 自己消息的处理中 / 失败标记，贴在气泡左侧
        if (outgoing) {
            when {
                message.isSending -> AppLoadingIndicator(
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

        Box(
            modifier = Modifier
                .then(
                    if (swipeQuoteEnabled) {
                        Modifier.pointerInput(message.msgId) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, dragAmount ->
                                    val candidate =
                                        (swipeOffsetX.value + dragAmount).coerceIn(-swipeRevealPx, 0f)
                                    if (candidate != swipeOffsetX.value) change.consume()
                                    swipeScope.launch { swipeOffsetX.snapTo(candidate) }
                                },
                                onDragEnd = {
                                    swipeScope.launch {
                                        val triggered = swipeOffsetX.value <= -swipeTriggerPx
                                        swipeOffsetX.animateTo(0f, tween(180))
                                        if (triggered) currentSwipeQuote()
                                    }
                                },
                                onDragCancel = {
                                    swipeScope.launch { swipeOffsetX.animateTo(0f, tween(180)) }
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            MessageBubble(
                message = message,
                isGroupTop = isGroupTop,
                isGroupBottom = isGroupBottom,
                showSenderName = showSenderName,
                myAvatarUrl = myAvatarUrl,
                menuTrigger = menuTrigger,
                onImageClick = onImageClick,
                onStickerClick = onStickerClick,
                settings = settings,
                onEditClick = onEditClick,
                menuConfig = menuConfig,
                canModerate = canModerate,
                messageMenuHandlers = messageMenuHandlers,
                onQuoteClick = onQuoteClick,
                onButtonClick = onButtonClick,
                roleLabel = roleLabel,
                selectionMode = selectionMode,
                selected = selected,
                onToggleSelect = onToggleSelect,
                onOpenPost = onOpenPost,
                onVideoClick = onVideoClick,
                onDownloadSplit = onDownloadSplit
            )
        }

        if (outgoing) {
            // 「显示我的头像」关闭时完全隐藏，不留空位（对齐 Murexide）
            if (settings.showMyAvatar) {
                // Murexide 风格：行内头像交给悬浮层，留 44dp 头像槽避免气泡与头像重叠
                if (isMx) Spacer(Modifier.width(AvatarSize + 8.dp))
                // Uno 风格：自己的头像每条都带；经典风格只在组首显示
                else if (isUno || isGroupTop) {
                    InlineAvatar(
                        url = myAvatarUrl.takeIf { it.isNotBlank() }
                            ?: message.sender.avatarUrl,
                        label = "我",
                        modifier = Modifier.padding(start = if (isUno) 6.dp else 8.dp)
                    )
                } else {
                    Spacer(Modifier.width(AvatarSize + 8.dp))
                }
            }
        }
    }
}

/**
 * Uno 原创行内头像：有地址显示真实头像（保留动态头像能力），
 * 无地址时用「珊瑚红（对方）/ 紫色（自己）+ 名字首字」兜底。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun InlineAvatar(
    url: String,
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    // 无头像时不再用彩色底 + 首字，改为中性默认人形图标；
    // 有地址则正常加载真实头像（RemoteAvatar 已处理动态头像与失败兜底）。
    Box(
        modifier = modifier
            .size(AvatarSize)
            .clip(CircleShape)
            .background(colors.surfaceContainerHighest)
            .then(
                if (onClick != null || onLongClick != null) {
                    Modifier.combinedClickable(
                        onClick = { onClick?.invoke() },
                        onLongClick = { onLongClick?.invoke() }
                    )
                } else Modifier
            ),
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
    myAvatarUrl: String,
    menuTrigger: String,
    onImageClick: (String) -> Unit,
    onStickerClick: (ChatMessage) -> Unit,
    settings: BubbleSettings,
    onEditClick: () -> Unit,
    menuConfig: MenuConfig,
    canModerate: Boolean,
    messageMenuHandlers: MessageMenuHandlers,
    onQuoteClick: (String) -> Unit,
    onButtonClick: (MessageButton, ChatMessage) -> Unit,
    roleLabel: String? = null,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onVideoClick: (String) -> Unit = {},
    onDownloadSplit: suspend (ChatMessage, (String) -> Unit) -> Result<com.uno.yhchat.data.network.splitfile.SplitFileController.SplitDownloadResult> = { _, _ -> Result.failure(IllegalStateException("分块下载不可用")) }
) {
    val baseColors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing
    // 解析按钮（按行），在正文下方渲染；非法结构已被解析层过滤
    val buttonRows = remember(message.content.buttons) { parseMessageButtons(message.content.buttons) }
    val linkUriHandler = LocalUriHandler.current
    val openExternalReader = LocalOpenExternalReader.current
    // 链接点击：云湖文章走内置详情、主流平台走免登录阅读页、其余走系统浏览器
    val handleLinkClick: (String) -> Unit = { url ->
        val articleId = parseArticleId(url)
        when {
            articleId != null -> onOpenPost(articleId)
            openExternalReader != null && ExternalContentParserRepository.isSupportedShareUrl(url) ->
                openExternalReader(url)
            else -> runCatching { linkUriHandler.openUri(url) }
        }
    }
    // 菜单展开状态由气泡自身持有：经典样式用 DropdownMenu 锚定；Mochi 样式用窗口级横排菜单
    var showMenu by remember(message.msgId) { mutableStateOf(false) }
    // Mochi 横排编辑菜单需要气泡在窗口里的位置作为弹出锚点
    var bubbleBoundsInWindow by remember(message.msgId) { mutableStateOf(Rect.Zero) }
    // 文件下载安全提示：点文件气泡的下载按钮后确认再下载
    var showDownloadWarning by remember(message.msgId) { mutableStateOf(false) }
    val downloadScope = rememberCoroutineScope()
    var downloadState by remember(message.msgId) { mutableStateOf<FileDownloadState>(FileDownloadState.Idle) }
    // 两种风格的核心差异：经典用淡紫容器色，Uno 原创用实心主色气泡
    val isUno = LocalBubbleStyle.current == BubbleStyle.UNO
    val isMx = LocalBubbleStyle.current == BubbleStyle.MX
    val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp
    val dynamicMaxWidth = (screenWidthDp * settings.maxWidth).coerceIn(200.dp, 420.dp)
    val bubblePaddingDp = settings.padding.dp

    // 表情（7）也带图，按图片渲染；图片和表情都能点开看大图
    val isImage = message.contentType == MessageType.IMAGE ||
            (message.contentType == MessageType.EXPRESSION &&
                    message.content.imageUrl.isNotBlank())
    val isMarkdown = message.contentType == MessageType.MARKDOWN
    val isHtml = message.contentType == MessageType.HTML
    val isPost = message.contentType == MessageType.POST
    // 文章消息长按：用 mochi 富预览舞台浮起并自动加载全文（对齐 Canary）；其余消息沿用原菜单
    val usePostPreview = isPost && !selectionMode && !message.isRecalled
    val postPreviewId = message.content.postId.toLongOrNull()
        ?: message.content.postId.toIntOrNull()?.toLong() ?: 0L
    val postMochiItems = if (usePostPreview) {
        val postCallbacks = MessageMenuCallbacks(
            onQuote = { messageMenuHandlers.onQuote(message) },
            onMention = { messageMenuHandlers.onMention(message) },
            onCopy = { messageMenuHandlers.onCopy(message) },
            onEdit = { messageMenuHandlers.onEdit(message) },
            onRecall = { messageMenuHandlers.onRecall(message) },
            onSelect = { messageMenuHandlers.onSelect(message) },
            onRepeat = { messageMenuHandlers.onRepeat(message) }
        )
        messageActions(message, postCallbacks, canModerate, messageMenuHandlers.canMention, menuConfig.order)
            .map { action ->
                MochiItem(
                    label = action.label,
                    destructive = action.destructive,
                    divider = action.destructive,
                    icon = { tint ->
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = action.onClick
                )
            }
    } else {
        emptyList()
    }
    // Mochi 样式：横排玻璃胶囊编辑菜单（文章消息保持长按预览菜单，不受样式切换影响）
    val useMochiEditMenu = menuConfig.style == "mochi" && !selectionMode && !usePostPreview
    val mochiEditItems: ImmutableList<MochiEditMenuItem> = remember(
        useMochiEditMenu, message, menuConfig.order, canModerate, messageMenuHandlers
    ) {
        if (!useMochiEditMenu) return@remember persistentListOf()
        val callbacks = MessageMenuCallbacks(
            onQuote = { messageMenuHandlers.onQuote(message) },
            onMention = { messageMenuHandlers.onMention(message) },
            onCopy = { messageMenuHandlers.onCopy(message) },
            onEdit = { messageMenuHandlers.onEdit(message) },
            onRecall = { messageMenuHandlers.onRecall(message) },
            onSelect = { messageMenuHandlers.onSelect(message) },
            onRepeat = { messageMenuHandlers.onRepeat(message) }
        )
        messageActions(message, callbacks, canModerate, messageMenuHandlers.canMention, menuConfig.order)
            .map { action ->
                MochiEditMenuItem(
                    label = action.label,
                    destructive = action.destructive
                ) {
                    action.onClick()
                    showMenu = false
                }
            }
            .toPersistentList()
    }
    val isVideo = message.contentType == MessageType.VIDEO && message.content.videoUrl.isNotBlank()
    val isFile = message.contentType == MessageType.FILE &&
            (message.content.fileUrl.isNotBlank() || message.content.fileName.isNotBlank())
    // Yunhu-rickkobe 分块文本清单：展示为可点击的分块文件卡片，而非裸 JSON
    val isRickkobeManifest = message.contentType == MessageType.TEXT &&
            com.uno.yhchat.data.network.splitfile.RickkobeSplitProtocol.parse(message.content.text) != null
    val isA2ui = message.contentType == MessageType.A2UI || message.contentType == MessageType.FORM
    val isMedia = isImage || isVideo

    // 经典风格：18dp 大圆角 + 组内粘连 + 仅组底收直角画四分之一圆尾巴。
    // Uno 原创：单侧收角的卡片式气泡（左下/右下 4dp），每条独立、带三角尾巴与柔和阴影——
    // 造型来自 DeepSeek 建议，颜色改用 Uno 主题语义色以自适应深浅色。
    // RoundedCornerShape 参数顺序：(topStart, topEnd, bottomEnd, bottomStart)
    val bubbleShape = resolveBubbleShape(
        isUno = isUno,
        outgoing = outgoing,
        isGroupTop = isGroupTop,
        isGroupBottom = isGroupBottom,
        isImage = isMedia,
        cornerRadius = settings.cornerRadius,
        mx = isMx
    )
    // Uno 每条非媒体消息都带三角尾巴；Telegram / Murexide 只有组底才有尾巴
    val hasTail = !isMedia && (isUno || isGroupBottom)
    val isDayTheme = baseColors.background.luminance() > 0.5f
    val avatarUrlForTheme = if (outgoing) {
        myAvatarUrl.takeIf { it.isNotBlank() } ?: message.sender.avatarUrl
    } else {
        message.sender.avatarUrl
    }

    // 「跟随头像配色」：用发送者头像主色生成一套独立的 Material 配色，仅作用于本气泡
    AvatarBubbleTheme(
        avatarUrl = avatarUrlForTheme,
        enabled = settings.avatarTheme,
        isDay = isDayTheme
    ) {
    val colors = MaterialTheme.colorScheme
    val palette = resolveBubblePalette(
        colors = colors,
        isDay = isDayTheme,
        isUno = isUno,
        outgoing = outgoing,
        opacity = settings.opacity,
        mx = isMx
    )
    val bubbleColor = palette.background
    val textColor = palette.content
    // Uno 柔和阴影：对方淡黑、自己主色调，对应 0dp/1.5dp 的轻投影
    val shadowColor = if (outgoing) colors.primary.copy(alpha = 0.28f)
    else Color.Black.copy(alpha = 0.08f)

    val bubbleContent: @Composable () -> Unit = {
            Surface(
                color = bubbleColor,
                shape = bubbleShape,
                modifier = Modifier
                    .then(
                        if (isUno) Modifier.shadow(
                            elevation = 2.dp,
                            shape = bubbleShape,
                            ambientColor = shadowColor,
                            spotColor = shadowColor
                        ) else Modifier
                    )
                    // HTML 富卡片（如频道邀请）需要更宽才能放下「图片 + 文字」横向布局，
                    // 普通气泡仍用 272dp，避免窄屏下大片留白。
                    .widthIn(
                        max = if (isHtml) HtmlBubbleMaxWidth.coerceAtLeast(dynamicMaxWidth)
                        else if (isMx) (dynamicMaxWidth - AvatarSize - 24.dp).coerceAtLeast(160.dp)
                        else dynamicMaxWidth
                    )
                    // Mochi 横排菜单按气泡窗口坐标定位
                    .then(
                        if (useMochiEditMenu) Modifier.onGloballyPositioned {
                            bubbleBoundsInWindow = it.boundsInWindow()
                        } else Modifier
                    )
                    .combinedClickable(
                        // 触发方式可配置：单击或长按气泡本体弹出操作菜单（对齐 Murexide）
                        // 多选模式下点击/长按都切换选中状态
                        onClick = {
                            if (selectionMode) onToggleSelect()
                            else if (menuTrigger == "single_click") showMenu = true
                        },
                        onLongClick = {
                            if (selectionMode) onToggleSelect()
                            else if (menuTrigger != "single_click" && !usePostPreview) showMenu = true
                        }
                    )
            ) {
                Column {
                    if (selectionMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Icon(
                                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (selected) "已选择" else "未选择",
                                tint = if (selected) {
                                    if (outgoing) colors.onPrimary else colors.primary
                                } else {
                                    textColor.copy(alpha = 0.55f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    // Material3 DropdownMenu 挂在气泡内作为锚点，动画/定位/点外关闭都由 MD3 处理
                    if (!useMochiEditMenu) {
                        MessageMenuDropdown(
                            message = message,
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            menuConfig = menuConfig,
                            canModerate = canModerate,
                            handlers = messageMenuHandlers
                        )
                    }
                    if (showDownloadWarning) {
                        val context = LocalContext.current
                        val fileName = message.content.fileName.ifBlank { "文件" }
                        FileDownloadWarningDialog(
                            fileName = fileName,
                            isApk = fileName.endsWith(".apk", ignoreCase = true),
                            onDismiss = { showDownloadWarning = false },
                            onConfirm = {
                                showDownloadWarning = false
                                downloadScope.launch {
                                    if (com.uno.yhchat.data.network.splitfile.SplitFileController.isSplitAnchor(message)) {
                                        downloadState = FileDownloadState.Downloading("读取分块清单…", 0f)
                                        onDownloadSplit(message) { status ->
                                            downloadState = FileDownloadState.Downloading(status)
                                        }.onSuccess { result ->
                                            downloadState = FileDownloadState.Done(result.uri)
                                            UnoToast.show("已还原并保存：${result.fileName}")
                                        }.onFailure { error ->
                                            downloadState = FileDownloadState.Failed("分块下载失败，点击重试")
                                            UnoToast.show(
                                                "分块下载失败：${error.message ?: "未知错误"}",
                                                durationMillis = 3500L
                                            )
                                        }
                                    } else {
                                        downloadState = FileDownloadState.Downloading("准备下载…", 0f)
                                        startFileDownload(
                                            context = context,
                                            rawUrl = message.content.fileUrl,
                                            fileName = fileName,
                                            expectedSize = message.content.fileSize
                                        ) { fraction ->
                                            downloadState = FileDownloadState.Downloading("下载中…", fraction)
                                        }?.let { uri ->
                                            downloadState = FileDownloadState.Done(uri)
                                        } ?: run {
                                            downloadState = FileDownloadState.Failed("下载失败，点击重试")
                                        }
                                    }
                                }
                            }
                        )
                    }
                    // 发送者名称 + 用户标签（仅群聊组首显示）；TextBubble 内部不再重复绘制名称
                    if (showSenderName && settings.showSender) {
                        SenderHeader(
                            name = message.sender.name.ifBlank { "对方" },
                            isBot = message.sender.type == 3,
                            roleLabel = roleLabel,
                            tags = message.sender.tags,
                            showTags = settings.showTags,
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp)
                        )
                    }
                    // 机器人指令名角标：如 "/帮助"，对齐 Murexide 指令消息展示
                    if (message.cmdName.isNotBlank()) {
                        Text(
                            text = "/${message.cmdName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.65f),
                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        )
                    }
                    // 引用卡片：有引用文本或引用图片时才显示，贴着气泡顶部
                    if (message.quoteMsgText.isNotBlank() || message.quoteImageUrl.isNotBlank()) {
                        QuoteCard(
                            quoteText = message.quoteMsgText,
                            quoteImageUrl = message.quoteImageUrl,
                            contentColor = textColor,
                            // 自己的实心气泡用正文色派生的柔和强调条，
                            // 对方气泡用主色，深色下是一条淡紫引号条而不是刺眼白条
                            accentColor = if (outgoing) {
                                textColor.copy(alpha = 0.65f)
                            } else {
                                colors.primary
                            },
                            onClick = {
                                if (message.quoteMsgId.isNotBlank()) onQuoteClick(message.quoteMsgId)
                            }
                        )
                    }

                    if (isVideo) {
                        VideoBubble(
                            message = message,
                            shape = bubbleShape,
                            bubbleColor = bubbleColor,
                            contentColor = textColor,
                            onVideoClick = onVideoClick
                        )
                    } else if (isImage) {
                        val stickerLike = isStickerMessage(message)
                        ImageBubble(
                            message = message,
                            shape = bubbleShape,
                            bubbleColor = bubbleColor,
                            contentColor = textColor,
                            isSticker = stickerLike,
                            onImageClick = { url ->
                                // 对方发来的表情：点击查看单个表情详情 + 表情包合集；其余仍看大图
                                if (!outgoing && stickerLike) onStickerClick(message)
                                else onImageClick(url)
                            }
                        )
                    } else if (isMarkdown) {
                        MarkdownBubble(
                            text = message.content.text,
                            padding = bubblePaddingDp,
                            textColor = textColor,
                            linkColor = if (outgoing) textColor else colors.primary,
                            contentColor = textColor,
                            onImageClick = onImageClick
                        )
                    } else if (isHtml) {
                        // HTML 消息（contentType 8）：canary htmltext 引擎渲染全部标签，
                        // 图片带 Referer、链接可点、深浅色自适应。
                        val uriHandler = LocalUriHandler.current
                        HtmlTextMessage(
                            html = message.content.text,
                            modifier = Modifier.padding(horizontal = bubblePaddingDp, vertical = bubblePaddingDp * 0.8f),
                            color = textColor,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp, lineHeight = 20.sp
                            ),
                            onUriClick = { url -> runCatching { uriHandler.openUri(url) } },
                            onImageClick = onImageClick
                        )
                    } else if (isPost) {
                        // 文章消息（contentType 6）：参照 Murexide 的 PostCard，
                        // 展示标题 + 摘要 + 可点击的「查看文章详情」。
                        PostBubble(
                            postId = message.content.postId.toLongOrNull()
                                ?: message.content.postId.toIntOrNull()?.toLong() ?: 0L,
                            title = message.content.postTitle,
                            summary = message.content.postContent,
                            contentColor = textColor,
                            accentColor = if (outgoing) textColor else colors.primary,
                            onOpenPost = onOpenPost
                        )
                    } else if (isFile) {
                        val context = LocalContext.current
                        val fileName = message.content.fileName.ifBlank { "文件" }
                        FileBubble(
                            message = message,
                            contentColor = textColor,
                            accentColor = if (outgoing) textColor else colors.primary,
                            state = downloadState,
                            onDownloadClick = { showDownloadWarning = true },
                            onOpenClick = { uri -> UnoFileDownloader.open(context, uri, fileName) }
                        )
                    } else if (isRickkobeManifest) {
                        val context = LocalContext.current
                        val manifest = com.uno.yhchat.data.network.splitfile.RickkobeSplitProtocol
                            .parse(message.content.text)?.manifest
                        val splitFileName = manifest?.name ?: "分块文件"
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(textColor.copy(alpha = 0.08f))
                                .clickable { showDownloadWarning = true }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = splitFileName,
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "分块文件 · ${manifest?.count ?: "?"} 块 · 点击还原",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (outgoing) textColor.copy(alpha = 0.75f) else colors.primary
                            )
                        }
                        downloadState.let { state ->
                            when (state) {
                                is FileDownloadState.Downloading -> Text(
                                    text = state.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                                is FileDownloadState.Done -> Text(
                                    text = "已下载 · 点击打开",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .clickable { UnoFileDownloader.open(context, state.uri, splitFileName) }
                                )
                                is FileDownloadState.Failed -> Text(
                                    text = state.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.error,
                                    modifier = Modifier
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                        .clickable { showDownloadWarning = true }
                                )
                                FileDownloadState.Idle -> Unit
                            }
                        }
                    } else if (isA2ui) {
                        BotInstructionBubble(
                            raw = message.content.text.ifBlank {
                                message.content.buttons.ifBlank { message.content.formJson }
                            },
                            contentColor = textColor,
                            accentColor = if (outgoing) textColor else colors.primary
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
                                outgoing && isMx -> textColor.copy(alpha = 0.7f)
                                outgoing && isUno -> colors.onPrimary.copy(alpha = 0.7f)
                                outgoing -> colors.onPrimaryContainer.copy(alpha = 0.6f)
                                else -> colors.onSurfaceVariant.copy(alpha = 0.7f)
                            },
                            showSenderName = false,
                            showTime = settings.showTime,
                            padding = bubblePaddingDp,
                            fillWidth = message.quoteMsgText.isNotBlank() ||
                                    message.quoteImageUrl.isNotBlank(),
                            onOpenPost = onOpenPost,
                            onOpenLink = handleLinkClick
                        )
                    }

                    // 多平台链接预览卡片：文本/Markdown/HTML 消息自动解析主流平台分享链接
                    if (!selectionMode && !message.isRecalled &&
                        (message.contentType == MessageType.TEXT || isMarkdown || isHtml)
                    ) {
                        MessageLinkPreviewSection(
                            content = message.content.text,
                            isMarkdown = isMarkdown || isHtml,
                            isMine = outgoing,
                            isSelectionMode = selectionMode,
                            onSelectionClick = onToggleSelect,
                            onOpenUrl = handleLinkClick,
                            bottomClearance = if (buttonRows.isEmpty()) 4.dp else 0.dp,
                            contentColor = textColor,
                            accentColor = if (outgoing) textColor.copy(alpha = 0.65f) else colors.primary
                        )
                    }

                    // 消息按钮：解析 content.buttons，按行渲染可点击按钮
                    if (buttonRows.isNotEmpty()) {
                        MessageButtonGroup(
                            rows = buttonRows,
                            contentColor = textColor,
                            accentColor = if (outgoing) textColor else colors.primary,
                            onButtonClick = { button -> onButtonClick(button, message) }
                        )
                    }

                    // 富文本角标 + 时间：markdown 标「MD」、HTML 标「</>」，都在右下角显示发送时间
                    if (isMarkdown || isHtml) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (settings.showTime) {
                                Text(
                                    text = formatBubbleTime(message.sendTimestampMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = textColor.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                            Text(
                                text = if (isHtml) "</>" else "MD",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = textColor.copy(alpha = 0.55f),
                                modifier = Modifier.padding(end = 12.dp, bottom = 6.dp)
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
                                    .padding(start = 8.dp, end = 12.dp, bottom = 4.dp)
                                    .clickable(onClick = onEditClick)
                            )
                        }
                    }
                }
            }
            // Mochi 样式：窗口级横排玻璃胶囊菜单，按气泡窗口坐标弹出，支持点击/长按触发
            if (useMochiEditMenu) {
                MochiEditMenu(
                    visible = showMenu,
                    onDismissRequest = { showMenu = false },
                    anchorBoundsInWindow = bubbleBoundsInWindow,
                    items = mochiEditItems,
                    colors = unoMochiEditMenuColors()
                )
            }
    }

    Row(verticalAlignment = Alignment.Bottom) {
        // 靠头像一侧的尾巴：Uno 为三角、经典为四分之一圆；没有尾巴时用 12dp 空位对齐
        if (!outgoing) {
            when {
                !hasTail -> Spacer(Modifier.width(12.dp))
                isMx -> BubbleTail(color = bubbleColor, isMine = false)
                isUno -> TriangleTail(color = bubbleColor, isMine = false)
                else -> TelegramTail(color = bubbleColor, isMine = false)
            }
        }

        if (usePostPreview) {
            UnoMochiContextMenu(
                items = postMochiItems,
                shape = bubbleShape,
                cornerRadius = settings.cornerRadius.dp,
                onPreviewClick = { if (postPreviewId > 0L) onOpenPost(postPreviewId) },
                preview = {
                    ArticlePreviewPlatter(
                        postId = postPreviewId,
                        fallbackTitle = message.content.postTitle,
                        fallbackContent = message.content.postContent
                    )
                },
                content = bubbleContent
            )
        } else {
            bubbleContent()
        }


        // outgoing：头像在右，尾巴画在气泡右侧
        if (outgoing) {
            when {
                !hasTail -> Spacer(Modifier.width(12.dp))
                isMx -> BubbleTail(color = bubbleColor, isMine = true)
                isUno -> TriangleTail(color = bubbleColor, isMine = true)
                else -> TelegramTail(color = bubbleColor, isMine = true)
            }
        }
    }
    }
}

/** 发送者名称 + 用户标签（颜色来自协议 tag.color） */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SenderHeader(
    name: String,
    isBot: Boolean,
    tags: List<SenderTag>,
    showTags: Boolean,
    roleLabel: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = modifier.padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (roleLabel != null) {
            // 群主标识用主题第三色，跟随种子色与动态取色
            val roleColor = if (roleLabel == "群主") colors.tertiary else colors.primary
            SenderTagChip(
                text = roleLabel,
                containerColor = roleColor.copy(alpha = 0.2f),
                contentColor = lerp(roleColor, colors.onSurface, 0.25f)
            )
        }
        if (isBot) {
            SenderTagChip(
                text = "机器人",
                containerColor = colors.primary.copy(alpha = 0.2f),
                contentColor = colors.primary
            )
        }
        if (showTags) {
            tags.forEach { tag ->
                if (tag.text.isBlank()) return@forEach
                val tagColor = runCatching {
                    Color(android.graphics.Color.parseColor(tag.color))
                }.getOrNull() ?: return@forEach
                SenderTagChip(
                    text = tag.text,
                    containerColor = tagColor.copy(alpha = 0.2f),
                    contentColor = lerp(tagColor, colors.onSurface, 0.5f)
                )
            }
        }
    }
}

@Composable
private fun SenderTagChip(
    text: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(shape = RoundedCornerShape(50), color = containerColor) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/**
 * Uno 原创气泡的三角尾巴：一个贴在气泡底部、尖端朝向头像的小三角形。
 * 用 Canvas 直接填充，不影响气泡本身的圆角（DeepSeek 建议的 drawBehind/Canvas 思路）。
 * isMine=false 尖朝左（对方气泡在右侧绘制端），isMine=true 尖朝右。
 */
@Composable
private fun TriangleTail(color: Color, isMine: Boolean) {
    Canvas(modifier = Modifier.size(width = 7.dp, height = 13.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (isMine) {
                // 尖朝右：竖边贴在左侧（靠气泡），顶点在右侧中部偏下
                moveTo(0f, h * 0.18f)
                lineTo(w, h * 0.52f)
                lineTo(0f, h * 0.92f)
            } else {
                // 尖朝左：竖边贴在右侧（靠气泡），顶点在左侧中部偏下
                moveTo(w, h * 0.18f)
                lineTo(0f, h * 0.52f)
                lineTo(w, h * 0.92f)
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
 * Telegram 风格气泡尾巴：贴在气泡底部、朝向头像一侧的弯曲尖角。
 * 一条边与气泡侧边齐平，另一条边用二次贝塞尔向内凹，尖端朝下——Telegram 标志性小勾。
 * isMine=false 尖朝左（对方），isMine=true 尖朝右（自己）。
 */
@Composable
private fun TelegramTail(color: Color, isMine: Boolean) {
    Canvas(modifier = Modifier.size(width = 10.dp, height = 11.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (isMine) {
                // 尖朝右：右边缘竖直，左边缘向内凹
                moveTo(w, 0f)
                lineTo(w, h)
                quadraticBezierTo(w * 0.15f, h * 0.5f, 0f, 0f)
            } else {
                // 尖朝左：左边缘竖直，右边缘向内凹
                moveTo(0f, 0f)
                lineTo(0f, h)
                quadraticBezierTo(w * 0.85f, h * 0.5f, w, 0f)
            }
            close()
        }
        drawPath(path = path, color = color)
    }
}

/**
 * 引用消息卡片：
 * 左侧圆角强调条 + 引用文本（最多两行）+ 可选的引用图片缩略图。
 * 强调条不给纯色满高（深色气泡上会变成刺眼白条），改用圆角、上下内缩的短条；
 * 卡片自身带一层极细描边，与气泡主体拉开层次但不抢视线。
 */
@Composable
private fun QuoteCard(
    quoteText: String,
    quoteImageUrl: String,
    contentColor: Color,
    accentColor: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(10.dp)
    val thumb = remember(quoteImageUrl) {
        quoteImageUrl.takeIf { it.isNotBlank() }?.let { avatarImageUrl(it, sizePx = 120) }
    }

    Row(
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 10.dp)
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(contentColor.copy(alpha = 0.15f))
            .border(
                width = 0.5.dp,
                color = contentColor.copy(alpha = 0.10f),
                shape = shape
            )
            .clickable(onClick = onClick)
    ) {
        // 强调条：圆角 + 上下内缩，像引号而不是分割线
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .padding(vertical = 7.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accentColor)
        )
        Row(
            modifier = Modifier.padding(start = 9.dp, end = 10.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumb != null) {
                AsyncImage(
                    model = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                if (quoteText.isNotBlank()) Spacer(Modifier.width(9.dp))
            }
            if (quoteText.isNotBlank()) {
                Text(
                    text = quoteText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    ),
                    color = contentColor.copy(alpha = 0.82f),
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
    showSenderName: Boolean,
    showTime: Boolean = true,
    padding: androidx.compose.ui.unit.Dp = 12.dp,
    fillWidth: Boolean = false,
    onOpenPost: (Long) -> Unit = {},
    onOpenLink: ((String) -> Unit)? = null
) {
    val timeText = remember(message.sendTimestampMs, showTime) {
        if (showTime) formatBubbleTime(message.sendTimestampMs) else ""
    }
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
        reserveWidthSp = reserveSp,
        onPostClick = onOpenPost,
        onOpenLink = onOpenLink
    )

    // 带引用时气泡宽度已由引用卡片撑满，正文也铺满整宽，
    // 时间戳才会落在气泡右下角，而不是卡在文字末尾
    Box(
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .padding(horizontal = padding, vertical = padding * 0.75f)
    ) {
        Column {
            if (showSenderName) {
                Text(
                    text = message.sender.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 5.dp)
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

        }

        if (showTime) {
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
}

@Composable
private fun ImageBubble(
    message: ChatMessage,
    shape: RoundedCornerShape,
    bubbleColor: Color,
    contentColor: Color,
    isSticker: Boolean = false,
    onImageClick: (String) -> Unit
) {
    val raw = message.content.imageUrl.ifBlank { message.content.stickerUrl }
    // 表情图片通常是 CDN key（sticker/xxx），不能按普通图片补 https:// 前缀
    val url = remember(raw, isSticker) {
        if (isSticker) stickerImageUrl(raw) else avatarImageUrl(raw, sizePx = 480)
    }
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
                    .clickable { onImageClick(if (isSticker) (url ?: raw) else raw) }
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
 * 视频气泡：用 Coil 的 VideoFrameDecoder 显示视频首帧，中央叠加播放按钮，
 * 点击回调由外层打开全屏播放器。
 */
@Composable
private fun VideoBubble(
    message: ChatMessage,
    shape: RoundedCornerShape,
    bubbleColor: Color,
    contentColor: Color,
    onVideoClick: (String) -> Unit
) {
    val raw = message.content.videoUrl
    val thumbUrl = remember(raw) { videoDisplayUrl(raw) }
    val timeText = remember(message.sendTimestampMs) { formatBubbleTime(message.sendTimestampMs) }
    if (thumbUrl.isNotBlank()) {
        Box {
            AsyncImage(
                model = thumbUrl,
                contentDescription = "视频",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .clip(shape)
                    .clickable { onVideoClick(raw) }
            )
            // 中央播放按钮
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { onVideoClick(raw) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "播放视频",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
            // 左下角「视频」标签 + 右下角时间
            Text(
                text = "视频",
                style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = timeText,
                style = TextStyle(fontSize = 10.sp, lineHeight = 16.sp),
                color = contentColor.copy(alpha = 0.8f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(bubbleColor.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    } else {
        Text(
            text = "[视频]",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
}

/**
 * Markdown 富文本气泡：用 mikepenz multiplatform-markdown-renderer 渲染常规内容，
 * 并把 HTML `<details>/<summary>` 折叠块抽出来用 Compose 原生可展开卡片渲染
 * （渲染器不识别 HTML 标签，否则只会当普通文本/降级提示显示）。
 *
 * 颜色全部走参数派生（气泡正文色），深浅色、两种气泡风格都能自适应；
 * 字号压缩到气泡友好尺寸，避免默认 bodyLarge/display 撑破窄气泡。
 */
/**
 * 文章消息卡片：Mochi/MD3e 风格 —— 顶部「文章」类别标签、加粗标题、
 * 摘要（最多 4 行）、细分隔线与「查看文章详情 →」入口行。
 * 颜色全部由气泡配色参数派生，深浅色与两种气泡风格自适应。
 */
@Composable
private fun PostBubble(
    postId: Long,
    title: String,
    summary: String,
    contentColor: Color,
    accentColor: Color,
    onOpenPost: (Long) -> Unit
) {
    val clickable = postId > 0L
    Column(
        modifier = Modifier
            .widthIn(max = 264.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (clickable) Modifier.clickable { onOpenPost(postId) } else Modifier
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // 类别标签行：文档小图标 +「文章」
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "文章",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = accentColor
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = title.ifBlank { "文章" },
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (summary.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = summary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                ),
                color = contentColor.copy(alpha = 0.85f)
            )
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(
            color = contentColor.copy(alpha = 0.14f),
            thickness = 0.5.dp
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (clickable) "查看文章详情" else "文章暂无详情",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = accentColor,
                modifier = Modifier.weight(1f)
            )
            if (clickable) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.8f),
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
internal fun MarkdownBubble(
    text: String,
    padding: androidx.compose.ui.unit.Dp = 11.dp,
    textColor: Color,
    linkColor: Color,
    contentColor: Color,
    onImageClick: (String) -> Unit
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
    val colors = markdownColor(
        text = textColor,
        codeBackground = contentColor.copy(alpha = 0.10f),
        inlineCodeBackground = contentColor.copy(alpha = 0.10f),
        dividerColor = contentColor.copy(alpha = 0.25f),
        tableBackground = contentColor.copy(alpha = 0.04f)
    )

    // 按 <details> 块切分：普通 markdown 段 + 折叠段
    val parts = remember(text) { parseMarkdownParts(text) }
    Column(
        modifier = Modifier
            .wrapContentSize()
            .padding(horizontal = padding, vertical = padding * 0.8f)
    ) {
        parts.forEachIndexed { index, part ->
            // 折叠块上下留一点呼吸，避免和其它段落贴死
            if (index > 0) Spacer(Modifier.height(6.dp))
            when (part) {
                is MdPart.Text -> LatexMarkdown(
                    content = part.markdown,
                    colors = colors,
                    typography = typography,
                    imageTransformer = CoilImageTransformer
                )

                is MdPart.Details -> MarkdownDetailsBlock(
                    summary = part.summary,
                    body = part.body,
                    initiallyOpen = part.open,
                    textColor = textColor,
                    linkColor = linkColor,
                    contentColor = contentColor,
                    typography = typography,
                    colors = colors
                )

                is MdPart.Image -> {
                    val url = remember(part.url) { avatarImageUrl(part.url, sizePx = 720) }
                    if (url != null) {
                        AsyncImage(
                            model = url,
                            contentDescription = part.alt.ifBlank { "图片" },
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(squircleShape(12.dp))
                                .clickable { onImageClick(part.url) }
                        )
                    }
                }
            }
        }
    }
}

/** Markdown 文本的一个片段：普通文本 / HTML 折叠块 / 图片 */
private sealed interface MdPart {
    data class Text(val markdown: String) : MdPart
    data class Details(val summary: String, val body: String, val open: Boolean) : MdPart
    data class Image(val alt: String, val url: String) : MdPart
}

/** `<details open>` 里的 open 表示默认展开 */
private val DETAILS_BLOCK_REGEX = Regex(
    """<details\b([^>]*)>\s*<summary>(.*?)</summary>(.*?)</details>""",
    RegexOption.DOT_MATCHES_ALL
)

/** Markdown 图片语法 ![alt](url) */
private val MD_IMAGE_REGEX = Regex("""!\[([^\]]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""")

/** 统一的 token：details 块或图片，带区间与解析结果 */
private sealed interface MdToken {
    val range: IntRange
    data class Details(override val range: IntRange, val m: MatchResult) : MdToken
    data class Image(override val range: IntRange, val alt: String, val url: String) : MdToken
}
/** 服务端在不支持折叠时附带的降级提示行，支持后就不再显示 */
private val FOLD_FALLBACK_HINT = "不支持折叠元素加载"

/**
 * 把 markdown 文本拆成普通段与折叠段。
 * 无 `<details>` 时原样返回单个文本段，保证零额外开销与行为不变。
 */
private fun parseMarkdownParts(raw: String): List<MdPart> {
    // 收集两类 token：折叠块 + 图片，按出现位置排序后统一切分
    val tokens = buildList<MdToken> {
        DETAILS_BLOCK_REGEX.findAll(raw).forEach { add(MdToken.Details(it.range, it)) }
        MD_IMAGE_REGEX.findAll(raw).forEach { m ->
            add(MdToken.Image(m.range, m.groupValues[1], m.groupValues[2]))
        }
    }.sortedBy { it.range.first }

    if (tokens.isEmpty()) return listOf(MdPart.Text(stripFoldHint(raw)))

    val parts = mutableListOf<MdPart>()
    var cursor = 0
    for (token in tokens) {
        val leading = stripFoldHint(raw.substring(cursor, token.range.first)).trim()
        if (leading.isNotBlank()) parts += MdPart.Text(leading)

        when (token) {
            is MdToken.Details -> {
                val m = token.m
                val open = m.groupValues[1].contains("open", ignoreCase = true)
                val summary = m.groupValues[2].trim().ifBlank { "详细信息" }
                val body = preserveLineBreaks(stripFoldHint(m.groupValues[3]).trim())
                parts += MdPart.Details(summary = summary, body = body, open = open)
            }

            is MdToken.Image -> parts += MdPart.Image(token.alt, token.url)
        }
        cursor = token.range.last + 1
    }
    val trailing = stripFoldHint(raw.substring(cursor)).trim()
    if (trailing.isNotBlank()) parts += MdPart.Text(trailing)
    return parts.ifEmpty { listOf(MdPart.Text("")) }
}

/** 过滤降级提示行：`> #### \`您当前使用的客户端不支持折叠元素加载...\`` */
private fun stripFoldHint(raw: String): String = buildString {
    raw.lineSequence().forEachIndexed { index, line ->
        if (line.contains(FOLD_FALLBACK_HINT)) return@forEachIndexed
        if (index > 0) append('\n')
        append(line)
    }
}

/**
 * 折叠正文里像「· xxx」「- xxx」这类明细需要逐行展示，但 Markdown 默认把软换行
 * 折叠成空格。这里给「非结构化」行补两个行尾空格，转成 markdown 硬换行；
 * 已是标题/列表/引用/代码块的行原样保留，避免破坏其语义。
 */
private fun preserveLineBreaks(body: String): String {
    if (body.isBlank()) return body
    val lines = body.lines()
    return buildString {
        lines.forEachIndexed { index, line ->
            append(line)
            val isLast = index == lines.lastIndex
            // 结构化行交由 markdown 自身排版，不强行加硬换行
            val structured = line.trimStart().let {
                it.startsWith("#") || it.startsWith("-") || it.startsWith("*") ||
                        it.startsWith(">") || it.startsWith("```") ||
                        Regex("^\\d+\\.").containsMatchIn(it)
            }
            if (!isLast && !structured && line.isNotBlank()) append("  ")
            if (!isLast) append('\n')
        }
    }
}

/**
 * `<details>` 折叠块：点击标题栏展开/收起，内容仍是 markdown。
 * 用箭头的轻量旋转 + 垂直展开，符合克制无回弹的动效语汇。
 */
@Composable
private fun MarkdownDetailsBlock(
    summary: String,
    body: String,
    initiallyOpen: Boolean,
    textColor: Color,
    linkColor: Color,
    contentColor: Color,
    typography: MarkdownTypography,
    colors: MarkdownColors
) {
    var expanded by remember { mutableStateOf(initiallyOpen) }
    val motion = LocalMotionConfig.current
    val arrow by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = Motion.spring(motion),
        label = "details-arrow"
    )

    Surface(
        shape = squircleShape(12.dp),
        color = contentColor.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(12.dp))
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = linkColor,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer(rotationZ = arrow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = linkColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    HorizontalDivider(
                        color = contentColor.copy(alpha = 0.18f),
                        thickness = 0.5.dp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    if (body.isNotBlank()) {
                        LatexMarkdown(
                            content = body,
                            colors = colors,
                            typography = typography,
                            imageTransformer = CoilImageTransformer
                        )
                    }
                }
            }
        }
    }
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

/**
 * 消息按钮组：解析后的按钮按行排布（一行可多个并排）。
 * 样式是轻量描边胶囊，颜色从气泡正文色派生，深浅色/两种气泡风格自适应。
 */
@Composable
internal fun MessageButtonGroup(
    rows: List<ButtonRow>,
    contentColor: Color,
    accentColor: Color,
    onButtonClick: (MessageButton) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        HorizontalDivider(
            color = contentColor.copy(alpha = 0.18f),
            thickness = 0.5.dp,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        rows.forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.buttons.forEach { button ->
                    MessageButtonChip(
                        button = button,
                        contentColor = contentColor,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f),
                        onClick = { onButtonClick(button) }
                    )
                }
            }
        }
    }
}

/** 单个按钮胶囊：描边 + 淡填充，点击态轻微加深 */
@Composable
private fun MessageButtonChip(
    button: MessageButton,
    contentColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        text = button.text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        ),
        color = accentColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .clip(squircleShape(12.dp))
            .background(contentColor.copy(alpha = 0.06f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), squircleShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 7.dp)
    )
}

// ------------------------------------------------------------
// 输入栏：无边框文本区 + 36dp 圆按钮
// ------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatInputBar(
    modifier: Modifier = Modifier,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onSend: () -> Unit,
    onSendWithFormat: (Int) -> Unit,
    onPickMedia: () -> Unit,
    onPickFile: () -> Unit = {},
    onExpressionClick: () -> Unit,
    showInstructionButton: Boolean = false,
    instructionOpen: Boolean = false,
    expressionOpen: Boolean = false,
    selectedInstruction: UnoInstruction? = null,
    onToggleInstructions: () -> Unit = {},
    onClearInstruction: () -> Unit = {},
    quote: QuoteTarget? = null,
    onCancelQuote: () -> Unit = {},
    editingTarget: String? = null,
    onCancelEdit: () -> Unit = {},
    isUploading: Boolean,
    uploadProgress: Float,
    myAvatarUrl: String = "",
    isLargeScreen: Boolean = false,
    hazeState: dev.chrisbanes.haze.HazeState,
    liquidBackdrop: com.kyant.backdrop.Backdrop? = null,
    focusRequester: FocusRequester? = null,
    focusToken: Int = 0,
    metaballBounds: MutableState<Rect?>? = null
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val hasText = value.text.isNotEmpty()
    val isEditing = editingTarget != null
    // 有引用/编辑/指令提示条时，输入胶囊与上方提示条连通：顶部圆角收平、贴合无断层
    val hasCompanion = quote != null || isEditing || selectedInstruction != null
    val glassBackdrop = LocalLiquidGlassBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    // 无输入时点加号弹出媒体选择菜单（图片 / 视频）
    var showMediaMenu by remember { mutableStateOf(false) }
    // 长按发送按钮弹出格式菜单（文本 / Markdown / HTML）
    var showFormatMenu by remember { mutableStateOf(false) }

    LaunchedEffect(focusToken) {
        if (focusToken > 0) focusRequester?.requestFocus()
    }

    // 整体悬浮胶囊 + 引用/编辑提示条共用同一块液态玻璃与统一圆角弧度，
    // 避免提示条是不透明色块、与下方玻璃输入框割裂。
    // glassControl 双库方案：开玻璃走 backdrop 折射，关玻璃走 haze 毛玻璃，
    // 采样源都是外部消息区，不会自引用。
    val motion = LocalMotionConfig.current
    // 提示条出现/收起时顶部间距同步过渡，玻璃胶囊高度平滑变化
    val companionTopPad by animateDpAsState(
        targetValue = if (hasCompanion) 0.dp else 8.dp,
        animationSpec = Motion.tweenSpec(200, motion, Motion.EmphasizedDecelerate),
        label = "companionTopPad"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isLargeScreen) Modifier.widthIn(max = 900.dp) else Modifier)
            .padding(horizontal = 12.dp)
            .padding(top = companionTopPad, bottom = 8.dp)
            .let { if (metaballBounds != null) it.unoTrackBounds(metaballBounds) else it }
            .glassControl(
                shape = RoundedCornerShape(28.dp),
                liquidBackdrop = glassBackdrop,
                hazeState = hazeState,
                useGlassBar = glassEnabled,
                isInteractive = false
            )
            // 与 MX 一致：整块胶囊仅一条极细外描边，内部不再叠第二层边框/底色
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
    ) {
        // 引用 / 编辑 / 指令提示条：与输入行同处一块玻璃内，仅用细分割线区分层次
        AnimatedVisibility(
            visible = hasCompanion,
            enter = fadeIn(Motion.tweenSpec(150, motion, Motion.EmphasizedDecelerate)) +
                expandVertically(Motion.tweenSpec(200, motion, Motion.EmphasizedDecelerate), expandFrom = Alignment.Top),
            exit = fadeOut(Motion.tweenSpec(120, motion, Motion.EmphasizedAccelerate)) +
                shrinkVertically(Motion.tweenSpec(160, motion, Motion.EmphasizedAccelerate), shrinkTowards = Alignment.Top)
        ) {
            if (selectedInstruction != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Code,
                        contentDescription = null,
                        tint = colors.tertiary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "/${selectedInstruction.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedInstruction.hintText.ifBlank { "使用该指令发送消息" },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onClearInstruction),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "取消指令",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isEditing) Icons.Default.Edit else Icons.Default.Share,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditing) "编辑消息" else "引用 ${quote?.senderName.orEmpty()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary
                    )
                    Text(
                        text = if (isEditing) editingTarget.orEmpty() else quote?.preview.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "取消",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable(onClick = { if (isEditing) onCancelEdit() else onCancelQuote() })
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 14.dp),
                thickness = 0.5.dp,
                color = colors.outlineVariant.copy(alpha = 0.35f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
        // 文本区：整块玻璃胶囊直接承载输入，无内层底色与描边；
        // 单行与按钮等高，多行自动增高并保持底部对齐。
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                color = colors.onSurface
            ),
            cursorBrush = SolidColor(colors.primary),
            maxLines = 5,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp, max = 132.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .padding(horizontal = 10.dp, vertical = 9.dp),
            decorationBox = { innerTextField ->
                Box(contentAlignment = Alignment.TopStart) {
                    if (value.text.isEmpty()) {
                        Text(
                            text = selectedInstruction?.hintText?.takeIf { it.isNotBlank() }
                                ?: selectedInstruction?.defaultText?.takeIf { it.isNotBlank() }
                                ?: "输入消息…",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                            color = colors.onSurfaceVariant.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        )

        // 指令入口（群聊 / 机器人私聊，编辑态隐藏）：与表情/发送同排同尺寸
        if (showInstructionButton) {
            val instructionTint by animateColorAsState(
                targetValue = if (instructionOpen || selectedInstruction != null) {
                    colors.primary
                } else colors.onSurfaceVariant,
                animationSpec = Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate),
                label = "instructionTint"
            )
            MochiPressIcon(
                imageVector = Icons.Default.Code,
                contentDescription = "指令",
                tint = instructionTint,
                onClick = onToggleInstructions
            )
        }

        // 表情入口：与指令/发送同排同尺寸，展开态仅图标染主题色
        val expressionTint by animateColorAsState(
            targetValue = if (expressionOpen) colors.primary else colors.onSurfaceVariant,
            animationSpec = Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate),
            label = "expressionTint"
        )
        MochiPressIcon(
            imageVector = Icons.Default.Face,
            contentDescription = "表情",
            tint = expressionTint,
            onClick = onExpressionClick
        )

        // 发送 / 加号按钮：未输入时点按弹出图片/视频/文件；输入后短按直接发纯文本、长按选格式发送。
        val composerGlass = LocalLiquidGlassEnabled.current && liquidBackdrop != null
        if (hasText) {
            val formatTypes = listOf(MessageType.TEXT, MessageType.MARKDOWN, MessageType.HTML)
            val formatItems = listOf(
                MochiItem("文本"),
                MochiItem("Markdown"),
                MochiItem("HTML")
            )
            MochiPopoverBox(
                expanded = showFormatMenu,
                onExpandedChange = { expanded ->
                    if (expanded) focusManager.clearFocus()
                    showFormatMenu = expanded
                },
                popover = {
                    UnoPopupMenuList(
                        items = formatItems,
                        onSelect = { index ->
                            showFormatMenu = false
                            formatTypes.getOrNull(index)?.let(onSendWithFormat)
                        }
                    )
                },
                width = 168.dp,
                align = MochiAlign.End,
                anchorCornerRadius = 20.dp,
                contentPadding = PaddingValues(6.dp),
                colors = unoMochiPopoverColors(),
                anchor = {
                    // 与表情/指令一致：纯图标触控区 + Mochi 按压动画，不再叠玻璃/主色圆底盘
                    MochiPressIcon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "发送",
                        tint = colors.primary,
                        onClick = onSend,
                        onLongClick = {
                            focusManager.clearFocus()
                            showFormatMenu = true
                        }
                    )
                }
            )
        } else {
            val mediaItems = persistentListOf(
                MochiItem("媒体", icon = { Icon(Icons.Default.PermMedia, null, tint = it, modifier = Modifier.size(20.dp)) }),
                MochiItem("文件", icon = { Icon(Icons.Default.InsertDriveFile, null, tint = it, modifier = Modifier.size(20.dp)) })
            )
            UnoDropdownMenu(
                // 不再套玻璃圆底盘：与表情/指令一致的纯图标按钮，
                // 弹层本身保留 Mochi 的形变弹出与按住滑选动画
                modifier = Modifier,
                expanded = showMediaMenu,
                onExpandedChange = { expanded ->
                    showMediaMenu = expanded
                    if (expanded) {
                        // 先收起键盘，避免 mochi 弹出层按窗口高度误判方向向下弹出被键盘挡住。
                        focusManager.clearFocus()
                    }
                },
                items = mediaItems,
                onItemClick = { index ->
                    showMediaMenu = false
                    when (index) {
                        0 -> onPickMedia()
                        1 -> onPickFile()
                    }
                },
                enabled = !isUploading,
                selectedIndex = -1,
                colors = unoMochiDropdownColors(
                    buttonColor = Color.Transparent,
                    buttonContentColor = colors.onSurface
                ),
                behavior = MochiDropdownDefaults.behavior(
                    trigger = MochiTrigger.Press,
                    openMode = MochiOpenMode.Cover,
                    align = MochiAlign.End
                ),
                menuWidth = 176.dp,
                buttonMinWidth = 40.dp,
                buttonMinHeight = 40.dp,
                buttonCornerRadius = 20.dp,
                buttonContent = {
                    if (isUploading) {
                        AppLoadingIndicator(
                            color = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "添加媒体或文件",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            )
        }
    }
    }
}

// ------------------------------------------------------------
// 输入栏 Mochi 按压图标：40dp 圆形触控区，无底盘不肥大
// ------------------------------------------------------------

/**
 * Mochi 手感按压图标按钮：与 Mochi 按钮一致的按压节奏——
 * 按下轻微缩小、松开弹性回弹；纯图标无底盘，保持整排协调。
 */
@Composable
private fun MochiPressIcon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 22.dp,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val motion = LocalMotionConfig.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = if (pressed) {
            Motion.tweenSpec(90, motion, Motion.EmphasizedAccelerate)
        } else {
            Motion.springBouncy(motion)
        },
        label = "mochiPressIconScale"
    )
    Box(
        modifier = modifier
            .size(40.dp)
            .scale(scale)
            .clip(CircleShape)
            .pointerInput(imageVector, onClick, onLongClick) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                    onLongPress = onLongClick?.let { action -> { action() } }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

// ------------------------------------------------------------
// 消息操作菜单：可自定义圆角 / 模糊 / 液态玻璃 / 选项排行
// ------------------------------------------------------------

/** 消息菜单外观与排序配置（来自设置页，替代原 canary/murexide 二选一） */
private data class MenuConfig(
    val cornerDp: Float = 16f,
    val blur: Float = 1f,
    val glass: Boolean = true,
    val order: String = "quote,mention,copy,edit,repeat,select,recall",
    // "uno" = 经典竖排下拉菜单；"mochi" = mochi 横向玻璃胶囊编辑菜单
    val style: String = "uno"
)

/** 菜单动作回调集合 */
private data class MessageMenuCallbacks(
    val onQuote: () -> Unit,
    val onMention: () -> Unit,
    val onCopy: () -> Unit,
    val onEdit: () -> Unit,
    val onRecall: () -> Unit,
    val onSelect: () -> Unit,
    val onRepeat: () -> Unit
)

/** 一条菜单动作的定义：key + 图标 + 文案 + 是否危险色。 */
private data class MenuAction(
    val key: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: String,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/** 菜单全部可选动作的展示元信息（供设置页排序与预览共用） */
internal val MENU_ACTION_META: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, String>> = listOf(
    Triple("quote", Icons.Default.Share, "引用"),
    Triple("mention", Icons.Default.Person, "@TA"),
    Triple("copy", Icons.Default.Create, "复制"),
    Triple("edit", Icons.Default.Edit, "编辑"),
    Triple("repeat", Icons.Default.Add, "+1"),
    Triple("select", Icons.Default.Checklist, "多选"),
    Triple("recall", Icons.AutoMirrored.Filled.ArrowBack, "撤回")
)

/** 按用户设置的排行对动作排序；未列出的动作按默认顺序排在后面。 */
internal fun sortMenuOrder(order: String): List<String> {
    val preferred = order.split(",").map { it.trim() }.filter { it.isNotBlank() }
    val all = MENU_ACTION_META.map { it.first }
    return preferred.distinct() + all.filter { it !in preferred }
}

/**
 * 根据消息能力与我的权限算出可用动作列表，并按用户设置的排行排序。
 * @param canModerate 我在本群是否管理员/群主——是则可撤回他人（成员/机器人）消息
 */
private fun messageActions(
    message: ChatMessage,
    c: MessageMenuCallbacks,
    canModerate: Boolean,
    canMention: Boolean,
    order: String
): List<MenuAction> {
    val actions = mutableListOf<MenuAction>()
    actions += MenuAction("quote", Icons.Default.Share, "引用", onClick = c.onQuote)
    if (canMention && !message.isOutgoing && message.sender.name.isNotBlank() &&
        message.contentType != MessageType.TIP && !message.isRecalled
    ) {
        actions += MenuAction("mention", Icons.Default.Person, "@TA", onClick = c.onMention)
    }
    if (message.content.text.isNotBlank()) {
        actions += MenuAction("copy", Icons.Default.Create, "复制", onClick = c.onCopy)
    }
    // 编辑仅支持自己的文本 / Markdown / HTML 消息（管理员不能改他人消息）
    if (message.isOutgoing && MessageType.isEditable(message.contentType)) {
        actions += MenuAction("edit", Icons.Default.Edit, "编辑", onClick = c.onEdit)
    }
    if (!message.isRecalled && message.contentType != MessageType.TIP) {
        actions += MenuAction("repeat", Icons.Default.Add, "+1", onClick = c.onRepeat)
    }
    // 撤回：自己的消息始终可撤；群管理员/群主还能撤回成员与机器人的消息
    // 多选：进入多选模式并生成聊天长截图（对齐 Murexide 的截图入口）
    actions += MenuAction("select", Icons.Default.Checklist, "多选", onClick = c.onSelect)
    if (message.isOutgoing || canModerate) {
        actions += MenuAction(
            "recall",
            Icons.AutoMirrored.Filled.ArrowBack,
            "撤回",
            destructive = true,
            onClick = c.onRecall
        )
    }
    val rank = sortMenuOrder(order)
    return actions.sortedBy { rank.indexOf(it.key).let { i -> if (i < 0) rank.size else i } }
}

/** 消息菜单动作：由会话页提供具体行为（引用/复制/编辑/撤回） */
private data class MessageMenuHandlers(
    val onQuote: (ChatMessage) -> Unit,
    val onMention: (ChatMessage) -> Unit,
    val canMention: Boolean = false,
    val onCopy: (ChatMessage) -> Unit,
    val onEdit: (ChatMessage) -> Unit,
    val onRecall: (ChatMessage) -> Unit,
    val onSelect: (ChatMessage) -> Unit,
    val onRepeat: (ChatMessage) -> Unit
)

/**
 * 消息操作菜单：可自定义圆角 / 模糊 / 液态玻璃 / 选项排行。
 * - 菜单挂在气泡内，由 MD3 负责锚定、边界处理、缩放淡入淡出与点外/返回键关闭；
 * - 点击菜单项后先执行动作再收起，收起动画由 DropdownMenu 自己完成；
 * - 开启液态玻璃时按自定义模糊度用 Haze 采样消息区，叠加半透明底色与描边；
 *   关闭时退回普通 surfaceContainerHigh 卡片。
 */
@Composable
private fun MessageMenuDropdown(
    message: ChatMessage,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    menuConfig: MenuConfig,
    canModerate: Boolean,
    handlers: MessageMenuHandlers
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(menuConfig.cornerDp.dp)

    val callbacks = MessageMenuCallbacks(
        onQuote = { handlers.onQuote(message); onDismissRequest() },
        onMention = { handlers.onMention(message); onDismissRequest() },
        onCopy = { handlers.onCopy(message); onDismissRequest() },
        onEdit = { handlers.onEdit(message); onDismissRequest() },
        onRecall = { handlers.onRecall(message); onDismissRequest() },
        onSelect = { handlers.onSelect(message); onDismissRequest() },
        onRepeat = { handlers.onRepeat(message); onDismissRequest() }
    )
    val actions = messageActions(message, callbacks, canModerate, handlers.canMention, menuConfig.order)

    var menuModifier = Modifier.widthIn(min = 184.dp)
    if (menuConfig.glass) menuModifier = menuModifier.menuGlassBackground(shape, menuConfig.blur)

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = menuModifier,
        shape = shape,
        containerColor = if (menuConfig.glass) Color.Transparent else colors.surfaceContainerHigh,
        tonalElevation = if (menuConfig.glass) 0.dp else 2.dp,
        shadowElevation = 8.dp,
        border = if (menuConfig.glass) null else BorderStroke(
            0.5.dp,
            colors.outlineVariant.copy(alpha = 0.45f)
        )
    ) {
        actions.forEachIndexed { index, action ->
            if (index > 0) {
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.35f))
            }
            DropdownMenuItem(
                text = {
                    Text(
                        text = action.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (action.destructive) colors.error else colors.onSurface
                    )
                },
                onClick = action.onClick,
                leadingIcon = {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        tint = if (action.destructive) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            )
        }
    }
}

/** 液态玻璃菜单背景：按自定义模糊度用 Haze 模糊消息区 + 半透明底色 + 描边，裁成菜单形状 */
@Composable
private fun Modifier.menuGlassBackground(
    shape: RoundedCornerShape,
    blurMultiplier: Float
): Modifier {
    val hazeState = LocalHazeState.current ?: return this
    val colors = MaterialTheme.colorScheme
    val style = HazeMaterials.thin().then {
        blurRadius(32.dp * blurMultiplier)
        noiseFactor(0f)
    }
    return this
        .clip(shape)
        .materialBlur(state = hazeState, style = style)
        .background(colors.surfaceContainer.copy(alpha = 0.58f))
        .materialOutline(shape)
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
