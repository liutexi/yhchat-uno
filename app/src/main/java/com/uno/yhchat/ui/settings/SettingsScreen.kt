// ============================================================
// Uno — SettingsScreen.kt
// 「设置」：分类主页（账号卡 + 分组入口）+ 独立子页面（外观/消息/存储/关于）。
// 分类卡片风格：图标用主题色圆底、行距更舒展、大屏居中限宽。
// 只放真的能生效的项，未实现的统一标「开发中」，不做假开关。
// ============================================================
package com.uno.yhchat.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.WebSocketManager
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.rememberPagePushPx
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.ThemeMode
import com.uno.yhchat.ui.theme.liquidglass.LiquidBottomTabs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val PROJECT_URL = "https://github.com/liutexi/yhchat-uno"

// 页面 id
private const val PAGE_HOME = 0
private const val PAGE_APPEARANCE = 1
private const val PAGE_MESSAGE = 2
private const val PAGE_STORAGE = 3
private const val PAGE_ABOUT = 4
private const val PAGE_GLASS_PREVIEW = 5
private const val PAGE_BUBBLE_PREVIEW = 6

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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = remember { context.imageLoader }
    val settings = remember { UnoApplication.instance.settingsDataStore }

    // 共享设置值（子页面与对话框共用）
    val themeMode by settings.themeModeFlow.collectAsState(initial = ThemeMode.DARK)
    val wsEnabled by settings.wsEnabledFlow.collectAsState(initial = true)
    val iconColor by settings.iconColorFlow.collectAsState(initial = IconSwitcher.SYSTEM)
    val bubbleStyle by settings.bubbleStyleFlow.collectAsState(initial = BubbleStyle.UNO)
    val largeScreenMode by settings.largeScreenModeFlow.collectAsState(initial = "auto")
    val liquidGlassEnabled by settings.liquidGlassEnabledFlow.collectAsState(initial = false)
    val floatingNavEnabled by settings.floatingNavEnabledFlow.collectAsState(initial = true)
    val motionIntensity by settings.motionIntensityFlow.collectAsState(initial = 1f)
    val glassBlur by settings.glassBlurFlow.collectAsState(initial = 1f)
    val wsState by WebSocketManager.getInstance().state.collectAsState()

    var page by remember { mutableIntStateOf(PAGE_HOME) }

    // WS 连接测试状态（消息子页用）
    var wsTestState by remember { mutableStateOf<WsTestState>(WsTestState.Idle) }

    // 外观页的对话框
    var showThemeDialog by remember { mutableStateOf(false) }
    var showIconDialog by remember { mutableStateOf(false) }

    // 返回键：子页先回主页，主页才退出设置
    androidx.activity.compose.BackHandler(enabled = page != PAGE_HOME) {
        page = PAGE_HOME
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val motionConfig = LocalMotionConfig.current
        val pagePushPx = rememberPagePushPx()
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                // 参考 mx 的层级推进：进子页从右推入、返回则从左回退。
                val forward = targetState > initialState
                Motion.enter(forward, pagePushPx, motionConfig) togetherWith
                    Motion.exit(forward, pagePushPx, motionConfig)
            },
            label = "settings-page"
        ) { current ->
            when (current) {
                PAGE_HOME -> SettingsHomePage(
                    onBack = onBack,
                    onOpenPage = { page = it },
                    onOpenBackground = onOpenBackground
                )

                PAGE_APPEARANCE -> SettingsSubPage(
                    title = "外观",
                    onBack = { page = PAGE_HOME }
                ) {
                    AppearanceContent(
                        themeMode = themeMode,
                        bubbleStyle = bubbleStyle,
                        iconColor = iconColor,
                        largeScreenMode = largeScreenMode,
                        liquidGlassEnabled = liquidGlassEnabled,
                        floatingNavEnabled = floatingNavEnabled,
                        motionIntensity = motionIntensity,
                        onTheme = { showThemeDialog = true },
                        onBubble = { page = PAGE_BUBBLE_PREVIEW },
                        onIcon = { showIconDialog = true },
                        onBackground = { onOpenBackground("all", "全局背景") },
                        onLargeScreen = { enabled ->
                            scope.launch {
                                settings.setLargeScreenMode(if (enabled) "auto" else "phone")
                            }
                        },
                        onLiquidGlass = { enabled ->
                            scope.launch { settings.setLiquidGlassEnabled(enabled) }
                        },
                        onFloatingNav = { enabled ->
                            scope.launch { settings.setFloatingNavEnabled(enabled) }
                        },
                        onMotionIntensity = { value ->
                            scope.launch { settings.setMotionIntensity(value) }
                        },
                        onGlassPreview = { page = PAGE_GLASS_PREVIEW }
                    )
                }

                PAGE_GLASS_PREVIEW -> SettingsSubPage(
                    title = "液态玻璃预览",
                    onBack = { page = PAGE_APPEARANCE }
                ) {
                    GlassPreviewContent(
                        enabled = liquidGlassEnabled,
                        blur = glassBlur,
                        onToggle = { scope.launch { settings.setLiquidGlassEnabled(it) } },
                        onBlurChange = { scope.launch { settings.setGlassBlur(it) } }
                    )
                }

                PAGE_BUBBLE_PREVIEW -> SettingsSubPage(
                    title = "气泡风格预览",
                    onBack = { page = PAGE_APPEARANCE }
                ) {
                    BubblePreviewContent(
                        style = bubbleStyle,
                        onSelect = { scope.launch { settings.setBubbleStyle(it) } }
                    )
                }

                PAGE_MESSAGE -> SettingsSubPage(
                    title = "消息",
                    onBack = { page = PAGE_HOME }
                ) {
                    MessageContent(
                        wsEnabled = wsEnabled,
                        wsState = wsState,
                        onToggle = { scope.launch { settings.setWsEnabled(it) } },
                        testState = wsTestState,
                        onTest = {
                            scope.launch {
                                runWsTest(
                                    tokenDataStore = UnoApplication.instance.tokenDataStore,
                                    enabled = wsEnabled
                                ) { wsTestState = it }
                            }
                        }
                    )
                }

                PAGE_STORAGE -> SettingsSubPage(
                    title = "存储",
                    onBack = { page = PAGE_HOME }
                ) {
                    GroupCard {
                        SettingRow(
                            title = "清除图片缓存",
                            onClick = {
                                imageLoader.memoryCache?.clear()
                                scope.launch {
                                    imageLoader.diskCache?.clear()
                                    Toast.makeText(context, "已清除图片缓存", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }

                PAGE_ABOUT -> SettingsSubPage(
                    title = "关于",
                    onBack = { page = PAGE_HOME }
                ) {
                    GroupCard {
                        SettingRow(title = "版本", value = BuildConfig.VERSION_NAME)
                        RowSeparator()
                        SettingRow(
                            title = "项目主页",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL))
                                    )
                                }
                            }
                        )
                        RowSeparator()
                        SettingRow(title = "消息通知", value = "开发中")
                    }
                }
            }
        }
    }

    // ---------- 对话框（外观页）----------
    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("主题") },
            text = {
                Column {
                    ThemeOption("跟随系统", themeMode == ThemeMode.SYSTEM, {
                        showThemeDialog = false
                        scope.launch { settings.setThemeMode(ThemeMode.SYSTEM) }
                    })
                    ThemeOption("浅色", themeMode == ThemeMode.LIGHT, {
                        showThemeDialog = false
                        scope.launch { settings.setThemeMode(ThemeMode.LIGHT) }
                    })
                    ThemeOption("深色", themeMode == ThemeMode.DARK, {
                        showThemeDialog = false
                        scope.launch { settings.setThemeMode(ThemeMode.DARK) }
                    })
                }
            },
            confirmButton = { TextButton(onClick = { showThemeDialog = false }) { Text("取消") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    if (showIconDialog) {
        AlertDialog(
            onDismissRequest = { showIconDialog = false },
            title = { Text("图标配色") },
            text = {
                Column {
                    Text(
                        text = "「跟随系统」会随壁纸取色（需系统开启主题图标）；其余为固定配色。切换后桌面图标会短暂刷新。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ICON_COLORS.forEach { (key, label, argb) ->
                        IconColorOption(
                            label = label,
                            argb = argb,
                            selected = iconColor == key,
                            onSelect = {
                                showIconDialog = false
                                IconSwitcher.switch(context, key)
                                scope.launch { settings.setIconColor(key) }
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showIconDialog = false }) { Text("取消") } },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

// ------------------------------------------------------------
// 设置主页：账号卡 + 分类入口
// ------------------------------------------------------------

@Composable
private fun SettingsHomePage(
    onBack: () -> Unit,
    onOpenPage: (Int) -> Unit,
    onOpenBackground: (String, String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        SettingsTopBar(title = "设置", onBack = onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                // 搜索框：实时过滤下方分类入口
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    placeholder = { Text("搜索设置") },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp)
                )

                // 命中项：标题或副标题包含搜索词即显示；搜索词为空时全部显示
                val q = searchQuery.trim()
                fun matches(title: String, subtitle: String): Boolean =
                    q.isEmpty() || title.contains(q, true) || subtitle.contains(q, true)

                val showAppearance = matches("外观", "主题、气泡风格、图标配色、动效强度、玻璃模糊、大屏模式")
                val showBackground = matches("聊天背景", "设置全局或单个会话的背景图")
                val showMessage = matches("消息", "WebSocket 连接状态与连接测试")
                val showStorage = matches("存储", "清除图片缓存")
                val showAbout = matches("关于", "版本信息、项目主页")
                val anyMatch = showAppearance || showBackground || showMessage || showStorage || showAbout

                if (showAppearance || showBackground) {
                    SectionLabel("个性化")
                    if (showAppearance) CategoryCard(
                        icon = Icons.Default.Create,
                        title = "外观",
                        subtitle = "主题、气泡风格、动效强度、玻璃模糊、大屏模式",
                        onClick = { onOpenPage(PAGE_APPEARANCE) }
                    )
                    if (showBackground) CategoryCard(
                        icon = Icons.Default.Star,
                        title = "聊天背景",
                        subtitle = "设置全局或单个会话的背景图",
                        onClick = { onOpenBackground("all", "全局背景") }
                    )
                }

                if (showMessage || showStorage) {
                    SectionLabel("功能")
                    if (showMessage) CategoryCard(
                        icon = Icons.Default.Email,
                        title = "消息",
                        subtitle = "WebSocket 连接状态与连接测试",
                        onClick = { onOpenPage(PAGE_MESSAGE) }
                    )
                    if (showStorage) CategoryCard(
                        icon = Icons.Default.Build,
                        title = "存储",
                        subtitle = "清除图片缓存",
                        onClick = { onOpenPage(PAGE_STORAGE) }
                    )
                }

                if (showAbout) {
                    SectionLabel("其他")
                    CategoryCard(
                        icon = Icons.Default.Info,
                        title = "关于",
                        subtitle = "版本信息、项目主页",
                        onClick = { onOpenPage(PAGE_ABOUT) }
                    )
                }

                if (!anyMatch) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("没有找到相关设置", color = colors.onSurfaceVariant)
                    }
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun CategoryCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryContainer.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.size(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        SettingsTopBar(title = title, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth()) {
                content()
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun SettingsTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.size(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

// ------------------------------------------------------------
// 各子页面内容
// ------------------------------------------------------------

@Composable
private fun AppearanceContent(
    themeMode: String,
    bubbleStyle: String,
    iconColor: String,
    largeScreenMode: String,
    liquidGlassEnabled: Boolean,
    floatingNavEnabled: Boolean,
    motionIntensity: Float,
    onTheme: () -> Unit,
    onBubble: () -> Unit,
    onIcon: () -> Unit,
    onBackground: () -> Unit,
    onLargeScreen: (Boolean) -> Unit,
    onLiquidGlass: (Boolean) -> Unit,
    onFloatingNav: (Boolean) -> Unit,
    onMotionIntensity: (Float) -> Unit,
    onGlassPreview: () -> Unit
) {
    SectionLabel("显示")
    GroupCard {
        SettingRow(title = "主题", value = themeModeLabel(themeMode), onClick = onTheme)
        RowSeparator()
        SettingRow(title = "气泡风格", value = bubbleStyleLabel(bubbleStyle), onClick = onBubble)
        RowSeparator()
        SettingRow(title = "图标配色", value = iconColorLabel(iconColor), onClick = onIcon)
        RowSeparator()
        SettingRow(title = "字体大小", value = "跟随系统")
    }

    SectionLabel("材质")
    GroupCard {
        SwitchRow(
            title = "液态玻璃",
            description = if (liquidGlassEnabled) "导航与输入栏使用玻璃折射效果" else "关闭（使用普通纯色材质）",
            checked = liquidGlassEnabled,
            onCheckedChange = onLiquidGlass
        )
        RowSeparator()
        SwitchRow(
            title = "悬浮底栏",
            description = if (floatingNavEnabled) "底栏悬浮于内容之上（带滑动指示器）" else "关闭（使用标准底部导航）",
            checked = floatingNavEnabled,
            onCheckedChange = onFloatingNav
        )
        RowSeparator()
        SettingRow(title = "预览效果", value = "实时查看", onClick = onGlassPreview)
    }

    SectionLabel("动效")
    GroupCard {
        SliderRow(
            title = "动效强度",
            value = motionIntensity,
            valueRange = 0f..1.5f,
            steps = 3,
            valueLabel = motionIntensityLabel(motionIntensity),
            description = "控制页面转场与元素的动画幅度",
            enabled = true,
            onValueChange = onMotionIntensity
        )
    }

    SectionLabel("布局")
    GroupCard {
        SwitchRow(
            title = "大屏模式",
            description = if (largeScreenMode == "auto") "宽屏设备自动使用侧边导航栏" else "始终使用手机底部导航栏",
            checked = largeScreenMode == "auto",
            onCheckedChange = onLargeScreen
        )
    }
    SectionLabel("聊天")
    GroupCard {
        SettingRow(title = "聊天背景", value = "设置全局背景", onClick = onBackground)
    }
}

@Composable
private fun MessageContent(
    wsEnabled: Boolean,
    wsState: WebSocketManager.WsState,
    onToggle: (Boolean) -> Unit,
    testState: WsTestState,
    onTest: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    SectionLabel("接收")
    GroupCard {
        SwitchRow(
            title = "实时消息",
            description = wsStatusText(wsEnabled, wsState),
            checked = wsEnabled,
            onCheckedChange = onToggle
        )
    }

    SectionLabel("连接测试")
    GroupCard {
        // 结果行：根据测试状态显示描述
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = testState !is WsTestState.Testing, onClick = onTest)
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "测试 WebSocket 连接",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = resultText,
                    style = MaterialTheme.typography.bodySmall,
                    color = resultColor
                )
            }
            Spacer(Modifier.size(12.dp))
            if (testState is WsTestState.Testing) {
                MorphLoadingIndicator(
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        RowSeparator()
        SettingRow(title = "服务器", value = BuildConfig.YHCHAT_WS_BASE)
    }
}

// ------------------------------------------------------------
// 对话框选项 + 复用组件（沿用原版式）
// ------------------------------------------------------------

/** 图标配色候选项：key、名称、色值（ARGB 长整型）。system 用主色紫表示。 */
private val ICON_COLORS = listOf(
    Triple(IconSwitcher.SYSTEM, "跟随系统（动态取色）", 0xFF6750A4.toInt()),
    Triple(IconSwitcher.BLUE, "蓝色", 0xFF3B6EA8.toInt()),
    Triple(IconSwitcher.CYAN, "青色", 0xFF007B83.toInt()),
    Triple(IconSwitcher.GREEN, "绿色", 0xFF4A7C3F.toInt()),
    Triple(IconSwitcher.ORANGE, "橙色", 0xFFB2651A.toInt()),
    Triple(IconSwitcher.RED, "红色", 0xFFB3261E.toInt())
)

private fun iconColorLabel(key: String): String = when (key) {
    IconSwitcher.BLUE -> "蓝色"
    IconSwitcher.CYAN -> "青色"
    IconSwitcher.GREEN -> "绿色"
    IconSwitcher.ORANGE -> "橙色"
    IconSwitcher.RED -> "红色"
    else -> "跟随系统"
}

@Composable
private fun IconColorOption(
    label: String,
    argb: Int,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(10.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(androidx.compose.ui.graphics.Color(argb), CircleShape)
                .then(
                    if (selected) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier
                )
        )
        Spacer(Modifier.size(12.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
    }
}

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
    BubbleStyle.CLASSIC -> "经典"
    else -> "Uno 原创"
}

@Composable
private fun BubbleStyleOption(
    label: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(10.dp))
        Column {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun wsStatusText(enabled: Boolean, state: WebSocketManager.WsState): String = when {
    !enabled -> "已关闭，只在下拉刷新时更新"
    state is WebSocketManager.WsState.Connected -> "已连接，新消息会自动推送"
    state is WebSocketManager.WsState.Connecting -> "正在连接…"
    state is WebSocketManager.WsState.Failed -> "未连接（${state.reason}）"
    else -> "未连接"
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Spacer(Modifier.height(2.dp))
            Text(text = description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.size(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.outline,
                uncheckedTrackColor = colors.surfaceContainerHighest,
                uncheckedBorderColor = colors.outlineVariant
            )
        )
    }
}

/** 带数值标签与说明的滑块行，用于动效强度 / 玻璃模糊等连续设置。 */
@Composable
private fun SliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    description: String,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) colors.onBackground else colors.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge,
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
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = androidx.compose.material3.SliderDefaults.colors(
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.surfaceContainerHighest,
                thumbColor = colors.primary,
                disabledActiveTrackColor = colors.surfaceContainerHighest,
                disabledThumbColor = colors.outline
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)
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

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp)
    )
}

@Composable
private fun GroupCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String = "",
    onClick: (() -> Unit)? = null,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = titleColor)
        Spacer(Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(text = value, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) {
            Spacer(Modifier.size(4.dp))
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RowSeparator() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        modifier = Modifier.padding(start = 16.dp)
    )
}

// ------------------------------------------------------------
// 气泡风格预览：用与聊天页一致的形状逻辑，收发各一条示例消息
// ------------------------------------------------------------

@Composable
private fun BubblePreviewContent(style: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isUno = style == BubbleStyle.UNO

    SectionLabel("实时预览")
    GroupCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surfaceContainerLow)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
        ) {
            PreviewBubble(outgoing = false, isUno = isUno, text = "这条消息长什么样，切换风格就能看到～")
            PreviewBubble(outgoing = true, isUno = isUno, text = "嗯，右滑这条是发送方，颜色更深一点")
        }
    }

    SectionLabel("选择风格")
    GroupCard {
        BubbleStyleOption(
            label = "Uno 原创",
            description = "单侧收角卡片 · 三角尾巴 · 实心主色气泡",
            selected = isUno,
            onSelect = { onSelect(BubbleStyle.UNO) }
        )
        RowSeparator()
        BubbleStyleOption(
            label = "经典",
            description = "18dp 大圆角 · 组内粘连 · 淡紫容器色",
            selected = !isUno,
            onSelect = { onSelect(BubbleStyle.CLASSIC) }
        )
    }
}

@Composable
private fun PreviewBubble(outgoing: Boolean, isUno: Boolean, text: String) {
    val colors = MaterialTheme.colorScheme
    val bubbleColor: Color
    val textColor: Color
    val shape: androidx.compose.ui.graphics.Shape
    if (isUno) {
        bubbleColor = if (outgoing) colors.primary else colors.surfaceContainerHigh
        textColor = if (outgoing) colors.onPrimary else colors.onSurface
        // RoundedCornerShape(topStart, topEnd, bottomEnd, bottomStart)
        shape = if (outgoing) RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)
        else RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)
    } else {
        val full = 18.dp
        val inner = 4.5.dp
        bubbleColor = if (outgoing) colors.primaryContainer else colors.surfaceContainerHigh
        textColor = if (outgoing) colors.onPrimaryContainer else colors.onSurface
        shape = RoundedCornerShape(
            topStart = full,
            topEnd = full,
            bottomEnd = if (outgoing) 0.dp else full,
            bottomStart = if (outgoing) full else 0.dp
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) androidx.compose.foundation.layout.Arrangement.End
        else androidx.compose.foundation.layout.Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .clip(shape)
                .background(bubbleColor)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Text(text = text, style = MaterialTheme.typography.bodyMedium, color = textColor)
        }
    }
}

// ------------------------------------------------------------
// 液态玻璃预览：背景层录制为 backdrop，玻璃卡片在其外部采样（避免自引用）
// ------------------------------------------------------------

@Composable
private fun GlassPreviewContent(
    enabled: Boolean,
    blur: Float,
    onToggle: (Boolean) -> Unit,
    onBlurChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // 背景层录制为 backdrop；玻璃底栏在其外部采样同一个实例（避免自引用）
    val glassBackdrop = rememberLayerBackdrop {
        drawRect(colors.surface)
        drawContent()
    }
    var previewTab by remember { mutableIntStateOf(0) }
    val previewIcons = listOf(
        Icons.Default.Email, Icons.Default.Star,
        Icons.Default.Create, Icons.Default.Build, Icons.Default.Info
    )
    val previewLabels = listOf("会话", "发现", "社区", "工具", "关于")

    SectionLabel("开关")
    GroupCard {
        SwitchRow(
            title = "启用液态玻璃",
            description = "开启后导航栏与输入栏显示玻璃折射质感",
            checked = enabled,
            onCheckedChange = onToggle
        )
    }

    SectionLabel("折射模糊")
    GroupCard {
        SliderRow(
            title = "玻璃模糊",
            value = blur,
            valueRange = 0f..2f,
            steps = 4,
            valueLabel = glassBlurLabel(blur),
            description = if (enabled) "拖动实时调节下方玻璃的模糊强度" else "开启液态玻璃后生效",
            enabled = enabled,
            onValueChange = onBlurChange
        )
    }

    SectionLabel("实时预览")
    GroupCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(20.dp))
            ) {
                // 背景层：彩色块作为可采样的背景（录制源）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (enabled) Modifier.layerBackdrop(glassBackdrop) else Modifier)
                        .background(colors.surfaceContainerLow)
                ) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF6750A4))
                            .align(Alignment.TopStart)
                    )
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF00BFA5))
                            .align(Alignment.CenterEnd)
                    )
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF7043))
                            .align(Alignment.BottomCenter)
                    )
                }

                if (enabled) {
                    // 真实液态玻璃底栏：在背景层外部采样 backdrop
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
                                imageVector = previewIcons[index],
                                contentDescription = previewLabels[index],
                                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = previewLabels[index],
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = "已关闭：底栏改为纯色胶囊 + 滑动指示器",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
            Text(
                text = "可左右拖动底部玻璃条切换标签，松手自动吸附。关闭开关可对比效果差异。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}
