// Uno — OnboardingScreen.kt
package com.uno.yhchat.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.uno.yhchat.R
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.ui.common.canUseBiometric
import com.uno.yhchat.ui.common.canUseNfc
import com.uno.yhchat.ui.theme.ThemeColorOptions
import com.uno.yhchat.ui.theme.themeColorSeed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ThumbUp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

private data class OnboardingPage(
    val eyebrow: String,
    val title: String,
    val description: String,
    val features: List<String>
)

private val onboardingPages = listOf(
    OnboardingPage(
        eyebrow = "云湖第三方客户端",
        title = "欢迎使用\nUno",
        description = "液态玻璃、机器人看板、LaTeX 公式与流式回复，把云湖的更多可能装进一屏。",
        features = listOf("液态玻璃", "机器人看板", "LaTeX 公式")
    ),
    OnboardingPage(
        eyebrow = "聊天",
        title = "消息，一屏掌握",
        description = "流式回复、Markdown 与 LaTeX、引用编辑撤回、分块文件与聊天截图，都更顺手。",
        features = listOf("流式消息", "分块传输", "消息菜单")
    ),
    OnboardingPage(
        eyebrow = "聊天技巧",
        title = "长按更顺手",
        description = "长按消息即可 @群成员或机器人，自定义菜单、引用、编辑与撤回，都在指尖完成。",
        features = listOf("长按 @", "自定义菜单", "引用撤回")
    ),
    OnboardingPage(
        eyebrow = "社区与发现",
        title = "发现更多同好",
        description = "在社区刷帖、评论和点赞，到发现页找喜欢的机器人与群组，看板信息一屏尽览。",
        features = listOf("社区帖子", "机器人看板", "发现群组")
    ),
    OnboardingPage(
        eyebrow = "社区互动",
        title = "长按一键三连",
        description = "社区里长按点赞，自动点赞、投 2 币并收藏，还有 22 娘投币动画；表情包广场也随时能逛。",
        features = listOf("一键三连", "投币动画", "表情广场")
    ),
    OnboardingPage(
        eyebrow = "外观",
        title = "外观由你定义",
        description = "应用内自由切换深浅色图标，控制页可预览并调整启动动画，配色与弹窗同步跟随。",
        features = listOf("深浅色图标", "启动动画", "主题配色")
    ),
    OnboardingPage(
        eyebrow = "个性化",
        title = "按你的方式使用",
        description = "主题取色、全局聊天背景、液态玻璃、指纹与 NFC 解锁，设置里都能找到。",
        features = listOf("主题取色", "全局背景", "应用锁")
    ),
    OnboardingPage(
        eyebrow = "初始偏好",
        title = "先按你的习惯来",
        description = "选好常用功能，之后随时可以在设置里调整。",
        features = emptyList()
    )
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val currentPage = pagerState.currentPage
    val isLastPage = currentPage == onboardingPages.lastIndex

    BackHandler(enabled = currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(currentPage - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            SkipButton(
                visible = !isLastPage,
                onClick = onFinish
            )
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            if (page == onboardingPages.lastIndex) {
                OnboardingPreferencesContent(pagerState = pagerState)
            } else {
                OnboardingPageContent(
                    index = page,
                    page = onboardingPages[page],
                    pagerState = pagerState
                )
            }
        }

        PageIndicator(
            count = onboardingPages.size,
            current = currentPage,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviousButton(
                visible = currentPage > 0,
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(currentPage - 1)
                    }
                }
            )
            Button(
                onClick = {
                    if (isLastPage) {
                        onFinish()
                    } else {
                        scope.launch {
                            pagerState.animateScrollToPage(currentPage + 1)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp),
                shape = CircleShape
            ) {
                AnimatedContent(
                    targetState = isLastPage,
                    transitionSpec = {
                        (fadeIn(tween(durationMillis = 200)) +
                                scaleIn(initialScale = 0.9f)) togetherWith
                                (fadeOut(tween(durationMillis = 120)) +
                                        scaleOut(targetScale = 0.9f))
                    },
                    label = "primary_button_label"
                ) { last ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (last) "开始使用" else "下一步",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = if (last) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SkipButton(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 200)),
        exit = fadeOut(tween(durationMillis = 150))
    ) {
        TextButton(onClick = onClick) {
            Text("跳过")
        }
    }
}

@Composable
private fun PreviousButton(
    visible: Boolean,
    onClick: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(durationMillis = 220)) +
                scaleIn(
                    initialScale = 0.8f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) +
                expandHorizontally(
                    animationSpec = tween(durationMillis = 240),
                    expandFrom = Alignment.End
                ),
        exit = fadeOut(tween(durationMillis = 150)) +
                scaleOut(
                    targetScale = 0.8f,
                    animationSpec = tween(durationMillis = 150)
                ) +
                shrinkHorizontally(
                    animationSpec = tween(durationMillis = 200),
                    shrinkTowards = Alignment.End
                )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(
                onClick = onClick,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "上一步")
            }
            Spacer(Modifier.width(12.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnboardingPageContent(
    index: Int,
    page: OnboardingPage,
    pagerState: PagerState
) {
    val pageOffset = ((pagerState.currentPage - index) + pagerState.currentPageOffsetFraction).absoluteValue
    val isNearby = pageOffset < 0.98f
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(isNearby) {
        if (isNearby) {
            reveal.snapTo(0f)
            reveal.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 900,
                    easing = FastOutSlowInEasing
                )
            )
        } else {
            reveal.snapTo(0f)
        }
    }

    val progressValue = reveal.value

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clipToBounds(),
            contentAlignment = Alignment.Center
        ) {
            OnboardingHero(
                index = index,
                progress = progressValue,
                modifier = Modifier.graphicsLayer {
                    val progress = elementProgress(progressValue, 0)
                    alpha = progress
                    translationY = (1f - progress) * 24.dp.toPx()
                }
            )
        }
        Text(
            text = page.eyebrow,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.graphicsLayer {
                val progress = elementProgress(progressValue, 1)
                alpha = progress
                translationY = (1f - progress) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = page.title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer {
                val progress = elementProgress(progressValue, 2)
                alpha = progress
                translationY = (1f - progress) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = page.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                val progress = elementProgress(progressValue, 3)
                alpha = progress
                translationY = (1f - progress) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(18.dp))
        OnboardingFeatures(
            features = page.features,
            modifier = Modifier.graphicsLayer {
                val progress = elementProgress(progressValue, 4)
                alpha = progress
                translationY = (1f - progress) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OnboardingPreferencesContent(pagerState: PagerState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val pageIndex = onboardingPages.lastIndex
    val pageOffset = ((pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction).absoluteValue
    val isNearby = pageOffset < 0.98f
    val reveal = remember { Animatable(0f) }

    LaunchedEffect(isNearby) {
        if (isNearby) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, animationSpec = tween(900, easing = FastOutSlowInEasing))
        } else {
            reveal.snapTo(0f)
        }
    }
    val progress = reveal.value

    val liquidGlass by settings.liquidGlassEnabledFlow.collectAsState(initial = false)
    val fingerprint by settings.fingerprintUnlockFlow.collectAsState(initial = false)
    val nfc by settings.nfcUnlockFlow.collectAsState(initial = false)
    val backgroundScope by settings.backgroundScopeFlow.collectAsState(initial = "chats")
    val themeColor by settings.themeColorFlow.collectAsState(initial = "default")
    val motionIntensity by settings.motionIntensityFlow.collectAsState(initial = 1f)
    val biometricSupported = remember { canUseBiometric(context) }
    val nfcSupported = remember { canUseNfc(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            text = onboardingPages[pageIndex].eyebrow,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.graphicsLayer {
                alpha = elementProgress(progress, 1)
                translationY = (1f - elementProgress(progress, 1)) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = onboardingPages[pageIndex].title,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer {
                alpha = elementProgress(progress, 2)
                translationY = (1f - elementProgress(progress, 2)) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = onboardingPages[pageIndex].description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.graphicsLayer {
                alpha = elementProgress(progress, 3)
                translationY = (1f - elementProgress(progress, 3)) * 18.dp.toPx()
            }
        )
        Spacer(Modifier.height(24.dp))

        val items = listOf(
            PreferenceItem(
                icon = Icons.Default.Palette,
                title = "液态玻璃",
                subtitle = if (liquidGlass) "已开启 · 透出壁纸与折射质感" else "关闭 · 使用克制纯色材质",
                checked = liquidGlass,
                enabled = true
            ) { scope.launch { settings.setLiquidGlassEnabled(it) } },
            PreferenceItem(
                icon = Icons.Default.Image,
                title = "全局聊天背景",
                subtitle = if (backgroundScope == "all") "已开启 · 背景应用到所有页面" else "关闭 · 背景仅用于聊天页",
                checked = backgroundScope == "all",
                enabled = true
            ) { scope.launch { settings.setBackgroundScope(if (it) "all" else "chats") } },
            PreferenceItem(
                icon = Icons.Default.Fingerprint,
                title = "指纹解锁",
                subtitle = when {
                    !biometricSupported -> "此设备未录入指纹或不支持生物识别"
                    fingerprint -> "已开启 · 启动 Uno 时需验证指纹"
                    else -> "开启后，每次启动需验证指纹"
                },
                checked = fingerprint,
                enabled = biometricSupported
            ) { scope.launch { settings.setFingerprintUnlock(it) } },
            PreferenceItem(
                icon = Icons.Default.Nfc,
                title = "NFC 卡片解锁",
                subtitle = when {
                    !nfcSupported -> "此设备不支持或未开启 NFC"
                    nfc -> "已开启 · 录入卡片后贴卡即可解锁"
                    else -> "录入交通卡等卡片，贴卡即可解锁"
                },
                checked = nfc,
                enabled = nfcSupported
            ) { scope.launch { settings.setNfcUnlock(it) } }
        )

        Column(
            modifier = Modifier.fillMaxWidth().graphicsLayer {
                alpha = elementProgress(progress, 4)
                translationY = (1f - elementProgress(progress, 4)) * 18.dp.toPx()
            },
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.forEach { item ->
                PreferenceRow(item)
            }
            OnboardingThemeColorCard(
                current = themeColor,
                onSelect = { scope.launch { settings.setThemeColor(it) } }
            )
            OnboardingMotionCard(
                current = motionIntensity,
                onSelect = { scope.launch { settings.setMotionIntensity(it) } }
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun OnboardingThemeColorCard(
    current: String,
    onSelect: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("主题色", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                text = ThemeColorOptions.firstOrNull { it.first == current }?.second.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ThemeColorOptions.forEach { (key, label) ->
                    val selected = key == current
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(themeColorSeed(key))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) colors.onSurface else colors.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = label,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingMotionCard(
    current: Float,
    onSelect: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val options = listOf(0f to "关闭", 0.5f to "舒缓", 1f to "标准", 1.5f to "浓郁")
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("动效强度", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(
                text = options.firstOrNull { it.first == current }?.second.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (value, label) ->
                    val selected = value == current
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primary else colors.surfaceContainerHighest)
                            .clickable { onSelect(value) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.onPrimary else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private data class PreferenceItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val checked: Boolean,
    val enabled: Boolean,
    val onChange: (Boolean) -> Unit
)

@Composable
private fun PreferenceRow(item: PreferenceItem) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = item.enabled) { item.onChange(!item.checked) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = if (item.enabled && item.checked) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (item.enabled) colors.onSurface else colors.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = item.checked && item.enabled,
                onCheckedChange = { if (item.enabled) item.onChange(it) },
                enabled = item.enabled
            )
        }
    }
}

private fun elementProgress(progress: Float, index: Int): Float {
    val start = index * 0.08f
    return ((progress - start) / 0.6f).coerceIn(0f, 1f)
}

private fun stagedProgress(progress: Float, delay: Float, duration: Float): Float {
    return ((progress - delay) / duration).coerceIn(0f, 1f)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingFeatures(
    features: List<String>,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        features.forEach { feature ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
            ) {
                Text(
                    text = feature,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun PageIndicator(
    count: Int,
    current: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { index ->
            val selected = index == current
            val width by animateDpAsState(
                targetValue = if (selected) 28.dp else 8.dp,
                label = "page_indicator_width"
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

@Composable
private fun OnboardingHero(
    index: Int,
    progress: Float,
    modifier: Modifier = Modifier
) {
    when (index) {
        0 -> WelcomeHero(progress, modifier)
        1 -> ChatHero(progress, modifier)
        2 -> MessageActionsHero(progress, modifier)
        3 -> DiscoverHero(progress, modifier)
        4 -> TripleActionHero(progress, modifier)
        5 -> AppearanceHero(progress, modifier)
        else -> PersonalizeHero(progress, modifier)
    }
}

@Composable
private fun HeroStage(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.size(300.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-14).dp, y = 14.dp)
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 6.dp, y = (-12).dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
        )
        content()
    }
}

@Composable
private fun WelcomeHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val backProgress = stagedProgress(progress, 0.04f, 0.42f)
    val frontProgress = stagedProgress(progress, 0.16f, 0.42f)
    val firstBadgeProgress = stagedProgress(progress, 0.34f, 0.38f)
    val secondBadgeProgress = stagedProgress(progress, 0.46f, 0.38f)
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(172.dp)
                .graphicsLayer {
                    alpha = backProgress
                    rotationZ = lerp(-18f, -8f, backProgress)
                    scaleX = lerp(0.7f, 1f, backProgress)
                    scaleY = lerp(0.7f, 1f, backProgress)
                }
                .clip(RoundedCornerShape(50.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
        )
        Box(
            modifier = Modifier
                .size(158.dp)
                .graphicsLayer {
                    alpha = frontProgress
                    scaleX = lerp(0.78f, 1f, frontProgress)
                    scaleY = lerp(0.78f, 1f, frontProgress)
                }
                .clip(RoundedCornerShape(46.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.mipmap.uno_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(112.dp)
                    .clip(RoundedCornerShape(32.dp)),
                contentScale = ContentScale.Crop
            )
        }
        FloatingIconBadge(
            icon = Icons.Default.ChatBubbleOutline,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = 38.dp, y = 62.dp)
                .graphicsLayer {
                    alpha = firstBadgeProgress
                    translationX = lerp(-28.dp.toPx(), 0f, firstBadgeProgress)
                    translationY = lerp(18.dp.toPx(), 0f, firstBadgeProgress)
                    scaleX = lerp(0.6f, 1f, firstBadgeProgress)
                    scaleY = lerp(0.6f, 1f, firstBadgeProgress)
                }
        )
        FloatingIconBadge(
            icon = Icons.Default.Palette,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = (-34).dp, y = (-66).dp)
                .graphicsLayer {
                    alpha = secondBadgeProgress
                    translationX = lerp(28.dp.toPx(), 0f, secondBadgeProgress)
                    translationY = lerp(18.dp.toPx(), 0f, secondBadgeProgress)
                    scaleX = lerp(0.6f, 1f, secondBadgeProgress)
                    scaleY = lerp(0.6f, 1f, secondBadgeProgress)
                }
        )
    }
}

@Composable
private fun FloatingIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ChatHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val firstProgress = stagedProgress(progress, 0.14f, 0.36f)
    val secondProgress = stagedProgress(progress, 0.28f, 0.36f)
    val thirdProgress = stagedProgress(progress, 0.42f, 0.36f)
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        )
        Column(
            modifier = Modifier.width(196.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ChatBubbleRow(
                icon = Icons.Default.Person,
                fromMe = false,
                bubbleWidth = 118.dp,
                modifier = Modifier.graphicsLayer {
                    alpha = firstProgress
                    translationX = lerp(-32.dp.toPx(), 0f, firstProgress)
                    translationY = lerp(16.dp.toPx(), 0f, firstProgress)
                    scaleX = lerp(0.86f, 1f, firstProgress)
                    scaleY = lerp(0.86f, 1f, firstProgress)
                }
            )
            ChatBubbleRow(
                icon = Icons.Default.ChatBubbleOutline,
                fromMe = true,
                bubbleWidth = 138.dp,
                modifier = Modifier.graphicsLayer {
                    alpha = secondProgress
                    translationX = lerp(32.dp.toPx(), 0f, secondProgress)
                    translationY = lerp(16.dp.toPx(), 0f, secondProgress)
                    scaleX = lerp(0.86f, 1f, secondProgress)
                    scaleY = lerp(0.86f, 1f, secondProgress)
                }
            )
            ChatBubbleRow(
                icon = Icons.Default.Person,
                fromMe = false,
                bubbleWidth = 96.dp,
                modifier = Modifier.graphicsLayer {
                    alpha = thirdProgress
                    translationX = lerp(-32.dp.toPx(), 0f, thirdProgress)
                    translationY = lerp(16.dp.toPx(), 0f, thirdProgress)
                    scaleX = lerp(0.86f, 1f, thirdProgress)
                    scaleY = lerp(0.86f, 1f, thirdProgress)
                }
            )
        }
    }
}

@Composable
private fun ChatBubbleRow(
    icon: ImageVector,
    fromMe: Boolean,
    bubbleWidth: Dp,
    modifier: Modifier = Modifier
) {
    val bubbleColor = if (fromMe) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val contentColor = if (fromMe) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (fromMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!fromMe) {
            ChatAvatar(icon)
            Spacer(Modifier.width(8.dp))
        }
        Box(
            modifier = Modifier
                .width(bubbleWidth)
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(bubbleColor),
            contentAlignment = Alignment.Center
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(52.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = 0.8f))
                )
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(contentColor.copy(alpha = 0.45f))
                )
            }
        }
        if (fromMe) {
            Spacer(Modifier.width(8.dp))
            ChatAvatar(icon)
        }
    }
}

@Composable
private fun ChatAvatar(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
private fun DiscoverHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val firstProgress = stagedProgress(progress, 0.12f, 0.4f)
    val secondProgress = stagedProgress(progress, 0.22f, 0.4f)
    val thirdProgress = stagedProgress(progress, 0.32f, 0.4f)
    val fourthProgress = stagedProgress(progress, 0.42f, 0.4f)
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        )
        Column(
            modifier = Modifier.width(184.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DiscoverTile(
                    icon = Icons.Default.Forum,
                    label = "社区",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = firstProgress
                            scaleX = lerp(0.7f, 1f, firstProgress)
                            scaleY = lerp(0.7f, 1f, firstProgress)
                            rotationZ = lerp(-6f, 0f, firstProgress)
                            translationY = lerp(18.dp.toPx(), 0f, firstProgress)
                        }
                )
                DiscoverTile(
                    icon = Icons.Default.Explore,
                    label = "发现",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = secondProgress
                            scaleX = lerp(0.7f, 1f, secondProgress)
                            scaleY = lerp(0.7f, 1f, secondProgress)
                            rotationZ = lerp(6f, 0f, secondProgress)
                            translationY = lerp(18.dp.toPx(), 0f, secondProgress)
                        }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DiscoverTile(
                    icon = Icons.Default.Groups,
                    label = "群组",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = thirdProgress
                            scaleX = lerp(0.7f, 1f, thirdProgress)
                            scaleY = lerp(0.7f, 1f, thirdProgress)
                            rotationZ = lerp(-6f, 0f, thirdProgress)
                            translationY = lerp(18.dp.toPx(), 0f, thirdProgress)
                        }
                )
                DiscoverTile(
                    icon = Icons.Default.SmartToy,
                    label = "机器人",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer {
                            alpha = fourthProgress
                            scaleX = lerp(0.7f, 1f, fourthProgress)
                            scaleY = lerp(0.7f, 1f, fourthProgress)
                            rotationZ = lerp(6f, 0f, fourthProgress)
                            translationY = lerp(18.dp.toPx(), 0f, fourthProgress)
                        }
                )
            }
        }
    }
}

@Composable
private fun DiscoverTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(86.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(containerColor),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(30.dp),
            tint = contentColor
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = contentColor
        )
    }
}

@Composable
private fun PersonalizeHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val firstSwatch = stagedProgress(progress, 0.1f, 0.35f)
    val secondSwatch = stagedProgress(progress, 0.18f, 0.35f)
    val thirdSwatch = stagedProgress(progress, 0.26f, 0.35f)
    val fourthSwatch = stagedProgress(progress, 0.34f, 0.35f)
    val firstRow = stagedProgress(progress, 0.4f, 0.35f)
    val secondRow = stagedProgress(progress, 0.5f, 0.35f)
    val lockToggle = stagedProgress(progress, 0.58f, 0.3f)
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        )
        Column(
            modifier = Modifier.width(180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ColorSwatch(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.graphicsLayer {
                        alpha = firstSwatch
                        translationY = lerp(-22.dp.toPx(), 0f, firstSwatch)
                        scaleX = lerp(0.3f, 1f, firstSwatch)
                        scaleY = lerp(0.3f, 1f, firstSwatch)
                    }
                )
                ColorSwatch(
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.graphicsLayer {
                        alpha = secondSwatch
                        translationY = lerp(-22.dp.toPx(), 0f, secondSwatch)
                        scaleX = lerp(0.3f, 1f, secondSwatch)
                        scaleY = lerp(0.3f, 1f, secondSwatch)
                    }
                )
                ColorSwatch(
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.graphicsLayer {
                        alpha = thirdSwatch
                        translationY = lerp(-22.dp.toPx(), 0f, thirdSwatch)
                        scaleX = lerp(0.3f, 1f, thirdSwatch)
                        scaleY = lerp(0.3f, 1f, thirdSwatch)
                    }
                )
                ColorSwatch(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.graphicsLayer {
                        alpha = fourthSwatch
                        translationY = lerp(-22.dp.toPx(), 0f, fourthSwatch)
                        scaleX = lerp(0.3f, 1f, fourthSwatch)
                        scaleY = lerp(0.3f, 1f, fourthSwatch)
                    }
                )
            }
            SettingPreviewRow(
                icon = Icons.Default.Lock,
                label = "应用锁",
                toggleProgress = lockToggle,
                modifier = Modifier.graphicsLayer {
                    alpha = firstRow
                    translationY = (1f - firstRow) * 16.dp.toPx()
                }
            )
            SettingPreviewRow(
                icon = Icons.Default.Nfc,
                label = "NFC 解锁",
                toggleProgress = 0f,
                modifier = Modifier.graphicsLayer {
                    alpha = secondRow
                    translationY = (1f - secondRow) * 16.dp.toPx()
                }
            )
        }
    }
}

@Composable
private fun ColorSwatch(
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun SettingPreviewRow(
    icon: ImageVector,
    label: String,
    toggleProgress: Float,
    modifier: Modifier = Modifier
) {
    val trackColor = lerpColor(
        MaterialTheme.colorScheme.surfaceVariant,
        MaterialTheme.colorScheme.primary,
        toggleProgress
    )
    val thumbColor = lerpColor(
        MaterialTheme.colorScheme.onSurfaceVariant,
        MaterialTheme.colorScheme.onPrimary,
        toggleProgress
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = lerpColor(
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    MaterialTheme.colorScheme.primary,
                    toggleProgress
                )
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(24.dp)
                    .clip(CircleShape)
                    .background(trackColor)
                    .padding(3.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            translationX = toggleProgress * 16.dp.toPx()
                        }
                        .clip(CircleShape)
                        .background(thumbColor)
                )
            }
        }
    }
}

@Composable
private fun MessageActionsHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val firstAvatar = stagedProgress(progress, 0.1f, 0.35f)
    val secondAvatar = stagedProgress(progress, 0.18f, 0.35f)
    val thirdAvatar = stagedProgress(progress, 0.26f, 0.35f)
    val mentionRow = stagedProgress(progress, 0.4f, 0.35f)
    val actionRow = stagedProgress(progress, 0.5f, 0.35f)
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
        )
        Column(
            modifier = Modifier.width(180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroMentionAvatar(
                    icon = Icons.Default.Person,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.graphicsLayer {
                        alpha = firstAvatar
                        translationY = lerp(-22.dp.toPx(), 0f, firstAvatar)
                        scaleX = lerp(0.3f, 1f, firstAvatar)
                        scaleY = lerp(0.3f, 1f, firstAvatar)
                    }
                )
                HeroMentionAvatar(
                    icon = Icons.Default.SmartToy,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.graphicsLayer {
                        alpha = secondAvatar
                        translationY = lerp(-22.dp.toPx(), 0f, secondAvatar)
                        scaleX = lerp(0.3f, 1f, secondAvatar)
                        scaleY = lerp(0.3f, 1f, secondAvatar)
                    }
                )
                HeroMentionAvatar(
                    icon = Icons.Default.Groups,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.graphicsLayer {
                        alpha = thirdAvatar
                        translationY = lerp(-22.dp.toPx(), 0f, thirdAvatar)
                        scaleX = lerp(0.3f, 1f, thirdAvatar)
                        scaleY = lerp(0.3f, 1f, thirdAvatar)
                    }
                )
            }
            PreviewActionRow(
                icon = Icons.Default.Person,
                label = "长按 @ 成员",
                confirmed = true,
                modifier = Modifier.graphicsLayer {
                    alpha = mentionRow
                    translationY = (1f - mentionRow) * 16.dp.toPx()
                }
            )
            PreviewActionRow(
                icon = Icons.Default.FormatQuote,
                label = "引用 · 撤回",
                confirmed = false,
                modifier = Modifier.graphicsLayer {
                    alpha = actionRow
                    translationY = (1f - actionRow) * 16.dp.toPx()
                }
            )
        }
    }
}

@Composable
private fun HeroMentionAvatar(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = contentColor
        )
    }
}

@Composable
private fun PreviewActionRow(
    icon: ImageVector,
    label: String,
    confirmed: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerHighest
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (confirmed) colors.primary else colors.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (confirmed) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = colors.onPrimary
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(Icons.Default.FormatQuote, Icons.Default.Delete).forEach {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = it,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = colors.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripleActionHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val likeProgress = stagedProgress(progress, 0.1f, 0.35f)
    val coinProgress = stagedProgress(progress, 0.18f, 0.35f)
    val collectProgress = stagedProgress(progress, 0.26f, 0.35f)
    val firstRow = stagedProgress(progress, 0.4f, 0.35f)
    val secondRow = stagedProgress(progress, 0.5f, 0.35f)
    val coinAnim = stagedProgress(progress, 0.55f, 0.35f)
    val colors = MaterialTheme.colorScheme
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(colors.surfaceContainer)
        )
        AsyncImage(
            model = com.uno.yhchat.R.raw.coin22_triple,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-4).dp, y = 0.dp)
                .size(width = 80.dp, height = 110.dp)
                .graphicsLayer {
                    alpha = coinAnim
                    translationY = (1f - coinAnim) * 16.dp.toPx()
                }
        )
        Column(
            modifier = Modifier.width(180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TripleActionCircle(
                    icon = Icons.Default.ThumbUp,
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    modifier = Modifier.graphicsLayer {
                        alpha = likeProgress
                        translationY = lerp(-22.dp.toPx(), 0f, likeProgress)
                        scaleX = lerp(0.3f, 1f, likeProgress)
                        scaleY = lerp(0.3f, 1f, likeProgress)
                    }
                )
                Box {
                    TripleActionCircle(
                        icon = Icons.Default.MonetizationOn,
                        containerColor = colors.tertiary,
                        contentColor = colors.onTertiary,
                        modifier = Modifier.graphicsLayer {
                            alpha = coinProgress
                            translationY = lerp(-22.dp.toPx(), 0f, coinProgress)
                            scaleX = lerp(0.3f, 1f, coinProgress)
                            scaleY = lerp(0.3f, 1f, coinProgress)
                        }
                    )
                    Text(
                        text = "×2",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onPrimary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-4).dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                            .graphicsLayer { alpha = coinProgress }
                    )
                }
                TripleActionCircle(
                    icon = Icons.Default.Favorite,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.graphicsLayer {
                        alpha = collectProgress
                        translationY = lerp(-22.dp.toPx(), 0f, collectProgress)
                        scaleX = lerp(0.3f, 1f, collectProgress)
                        scaleY = lerp(0.3f, 1f, collectProgress)
                    }
                )
            }
            SettingPreviewRow(
                icon = Icons.Default.ThumbUp,
                label = "点赞 · 投币",
                toggleProgress = likeProgress,
                modifier = Modifier.graphicsLayer {
                    alpha = firstRow
                    translationY = (1f - firstRow) * 16.dp.toPx()
                }
            )
            SettingPreviewRow(
                icon = Icons.Default.Favorite,
                label = "自动收藏",
                toggleProgress = collectProgress,
                modifier = Modifier.graphicsLayer {
                    alpha = secondRow
                    translationY = (1f - secondRow) * 16.dp.toPx()
                }
            )
        }
    }
}

@Composable
private fun TripleActionCircle(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(21.dp),
            tint = contentColor
        )
    }
}

@Composable
private fun AppearanceHero(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val firstIcon = stagedProgress(progress, 0.1f, 0.35f)
    val secondIcon = stagedProgress(progress, 0.18f, 0.35f)
    val thirdIcon = stagedProgress(progress, 0.26f, 0.35f)
    val fourthIcon = stagedProgress(progress, 0.34f, 0.35f)
    val firstRow = stagedProgress(progress, 0.4f, 0.35f)
    val secondRow = stagedProgress(progress, 0.5f, 0.35f)
    val colors = MaterialTheme.colorScheme
    HeroStage(modifier = modifier) {
        Box(
            modifier = Modifier
                .size(228.dp)
                .clip(RoundedCornerShape(56.dp))
                .background(colors.surfaceContainer)
        )
        Column(
            modifier = Modifier.width(180.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeroIconTile(
                    dark = false,
                    selected = false,
                    modifier = Modifier.graphicsLayer {
                        alpha = firstIcon
                        translationY = lerp(-22.dp.toPx(), 0f, firstIcon)
                        scaleX = lerp(0.3f, 1f, firstIcon)
                        scaleY = lerp(0.3f, 1f, firstIcon)
                    }
                )
                HeroIconTile(
                    dark = true,
                    selected = false,
                    modifier = Modifier.graphicsLayer {
                        alpha = secondIcon
                        translationY = lerp(-22.dp.toPx(), 0f, secondIcon)
                        scaleX = lerp(0.3f, 1f, secondIcon)
                        scaleY = lerp(0.3f, 1f, secondIcon)
                    }
                )
                HeroIconTile(
                    dark = true,
                    selected = true,
                    modifier = Modifier.graphicsLayer {
                        alpha = thirdIcon
                        translationY = lerp(-22.dp.toPx(), 0f, thirdIcon)
                        scaleX = lerp(0.3f, 1f, thirdIcon)
                        scaleY = lerp(0.3f, 1f, thirdIcon)
                    }
                )
                HeroIconTile(
                    dark = false,
                    selected = false,
                    modifier = Modifier.graphicsLayer {
                        alpha = fourthIcon
                        translationY = lerp(-22.dp.toPx(), 0f, fourthIcon)
                        scaleX = lerp(0.3f, 1f, fourthIcon)
                        scaleY = lerp(0.3f, 1f, fourthIcon)
                    }
                )
            }
            SettingPreviewRow(
                icon = Icons.Default.Palette,
                label = "深浅色图标",
                toggleProgress = 1f,
                modifier = Modifier.graphicsLayer {
                    alpha = firstRow
                    translationY = (1f - firstRow) * 16.dp.toPx()
                }
            )
            SettingPreviewRow(
                icon = Icons.Default.PlayArrow,
                label = "启动动画",
                toggleProgress = 0.65f,
                modifier = Modifier.graphicsLayer {
                    alpha = secondRow
                    translationY = (1f - secondRow) * 16.dp.toPx()
                }
            )
        }
    }
}

@Composable
private fun HeroIconTile(
    dark: Boolean,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (dark) colors.primaryContainer else colors.surfaceContainerHighest)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) colors.primary else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.mipmap.uno_logo),
            contentDescription = null,
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp)),
            contentScale = ContentScale.Crop
        )
    }
}
