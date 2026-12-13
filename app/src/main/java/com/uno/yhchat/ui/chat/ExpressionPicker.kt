// ============================================================
// Uno — ExpressionPicker.kt
// 表情面板（canary 风格）：
// · 一个横向 Pager 承载所有表情源——默认表情 / 我的收藏 / 各表情包 / 表情市场，
//   顶部胶囊 Tab 条（表情包用包内首图作圆形图标），左右连续滑动，视觉统一不割裂。
// · 左侧设置按钮进入表情包管理；默认表情页底部保留退格 / 发送工具条。
// · 图片表情点击直接发图片消息；内联表情 [.xxx] 追加到输入框可连选。
// ============================================================
package com.uno.yhchat.ui.chat

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.stickerImageUrl
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import kotlinx.coroutines.launch

private data class ExpressionItem(val code: String, val fileName: String)

/** Pager 的一个表情源页面 */
private sealed interface PickerTab {
    data object Default : PickerTab          // 内置 [.xxx] 表情
    data object Favorites : PickerTab        // 云湖个人收藏
    data class Pack(val pack: StickerPackData) : PickerTab
    data object Market : PickerTab           // 第三方表情市场
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExpressionPickerDialog(
    hasInput: Boolean,
    onPick: (String) -> Unit,
    onBackspace: () -> Unit,
    onSend: () -> Unit,
    onSendSticker: SendSticker,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { UnoApplication.instance.stickerRepository }

    // ---- 内置表情数据 ----
    val allItems = remember(context) {
        runCatching {
            context.assets.list("fengtwemoji")
                ?.filter { it.endsWith(".svg", ignoreCase = true) }
                ?.map { file ->
                    ExpressionItem(normalizeExpression(file.removeSuffix(".svg")), file)
                }
                ?.sortedBy { it.code }
        }.getOrNull() ?: emptyList()
    }
    var query by remember { mutableStateOf("") }
    val recentCodes by rememberRecentExpressions()
    val filtered = remember(allItems, query) {
        val q = query.trim()
        if (q.isEmpty()) allItems else allItems.filter { it.code.contains(q, ignoreCase = true) }
    }
    val recentItems = remember(allItems, recentCodes) {
        val byCode = allItems.associateBy { it.code }
        recentCodes.mapNotNull { byCode[it] }
    }

    // ---- 云湖表情数据 ----
    var expressions by remember { mutableStateOf<List<ExpressionItemData>>(emptyList()) }
    var packs by remember { mutableStateOf<List<StickerPackData>>(emptyList()) }
    var showManager by remember { mutableStateOf(false) }

    fun reloadCloud() {
        scope.launch {
            expressions = repo.listExpressions()
            packs = repo.listPacks()
        }
    }
    LaunchedEffect(Unit) { reloadCloud() }

    // 页面：默认 / 收藏 / 各表情包 / 市场
    val tabs = remember(packs) {
        buildList<PickerTab> {
            add(PickerTab.Default)
            add(PickerTab.Favorites)
            packs.forEach { add(PickerTab.Pack(it)) }
            add(PickerTab.Market)
        }
    }
    val pagerState = rememberPagerState(initialPage = 0) { tabs.size }

    // 面板升起动画（克制）
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val motionConfig = LocalMotionConfig.current
    val entry by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = Motion.springBouncy(motionConfig),
        label = "expression-panel-entry"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize().clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = entry
                        translationY = (1f - entry) * 160f
                    }
                    .widthIn(max = 600.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = false) { }
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp)
                    .padding(top = 10.dp, bottom = 10.dp)
            ) {
                // 拖拽指示条
                Box(
                    Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // 顶部：设置按钮 + 胶囊 Tab 条
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showManager = true }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Default.Settings, contentDescription = "表情包管理",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    PickerTabRow(
                        tabs = tabs,
                        selected = pagerState.currentPage,
                        onSelect = { index ->
                            scope.launch { pagerState.animateScrollToPage(index) }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 内容：统一 Pager，连续滑动
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                ) {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        when (val tab = tabs[page]) {
                            PickerTab.Default -> DefaultExpressionPage(
                                query = query,
                                onQueryChange = { query = it },
                                filtered = filtered,
                                recentItems = recentItems,
                                onPick = { code ->
                                    onPick(code)
                                    scope.launch { UnoApplication.instance.settingsDataStore.addRecentExpression(code) }
                                },
                                onClearRecent = {
                                    scope.launch { UnoApplication.instance.settingsDataStore.clearRecentExpressions() }
                                }
                            )

                            PickerTab.Favorites -> StickerImageGrid(
                                items = expressions.toGridItems(),
                                emptyText = "暂无收藏表情\n长按聊天里的图片可添加到收藏",
                                sendSticker = { k, u ->
                                    onSendSticker(k, u)
                                    onDismiss()
                                },
                                onLongItem = { item ->
                                    scope.launch {
                                        onToast(if (repo.deleteExpression(item.id)) "已删除表情" else "删除失败")
                                        reloadCloud()
                                    }
                                }
                            )

                            is PickerTab.Pack -> StickerImageGrid(
                                items = tab.pack.toGridItems(),
                                emptyText = "该表情包暂无内容",
                                sendSticker = { k, u ->
                                    onSendSticker(k, u)
                                    onDismiss()
                                },
                                onLongItem = { item ->
                                    scope.launch {
                                        onToast(if (repo.removeSticker(item.id)) "已移除表情" else "仅创建者可移除")
                                        reloadCloud()
                                    }
                                },
                                showName = true
                            )

                            PickerTab.Market -> StickerMarketPage(
                                sendSticker = { k, u ->
                                    onSendSticker(k, u)
                                    onDismiss()
                                },
                                toast = onToast
                            )
                        }
                    }
                }

                // 底部工具条：仅内置表情页需要（退格 / 发送）
                if (pagerState.currentPage == 0) {
                    InputToolbar(
                        hasInput = hasInput,
                        onBackspace = onBackspace,
                        onSend = onSend
                    )
                }
            }
        }
    }

    if (showManager) {
        StickerManagerDialog(
            expressions = expressions,
            packs = packs,
            onChanged = { reloadCloud() },
            toast = onToast,
            onDismiss = { showManager = false }
        )
    }
}

// ---------------- 胶囊 Tab 条 ----------------

@Composable
private fun PickerTabRow(
    tabs: List<PickerTab>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    LaunchedEffect(selected) {
        if (selected in tabs.indices) {
            runCatching { listState.animateScrollToItem(selected) }
        }
    }
    LazyRow(
        state = listState,
        modifier = modifier.height(44.dp),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(tabs) { index, tab ->
            PickerTabChip(
                tab = tab,
                active = selected == index,
                onClick = { onSelect(index) }
            )
        }
    }
}

@Composable
private fun PickerTabChip(
    tab: PickerTab,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val container = if (active) colors.primaryContainer else colors.surfaceContainerHigh
    val content = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = container,
        modifier = Modifier.height(38.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (tab) {
                PickerTab.Default -> TabText("默认", content)
                PickerTab.Favorites -> TabText("收藏", content)
                PickerTab.Market -> TabText("市场", content)
                is PickerTab.Pack -> {
                    val preview = tab.pack.stickerItems.firstOrNull { it.delFlag == 0 }?.url
                    val previewUrl = preview?.let { stickerImageUrl(it) }
                    if (previewUrl != null) {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = tab.pack.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(26.dp).clip(CircleShape)
                        )
                    } else {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(content.copy(alpha = 0.2f)),
                            Alignment.Center
                        ) {
                            Text(tab.pack.name.take(1).ifBlank { "包" }, color = content,
                                fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabText(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
}

// ---------------- 内置表情页 ----------------

@Composable
private fun DefaultExpressionPage(
    query: String,
    onQueryChange: (String) -> Unit,
    filtered: List<ExpressionItem>,
    recentItems: List<ExpressionItem>,
    onPick: (String) -> Unit,
    onClearRecent: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxSize()) {
        ExpressionSearchBar(
            query = query,
            onQueryChange = onQueryChange,
            onClear = { if (query.isNotEmpty()) onQueryChange("") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp)
        )
        if (query.isBlank() && recentItems.isNotEmpty()) {
            SectionHeader(
                title = "最近使用", actionText = "清空", onAction = onClearRecent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                recentItems.take(8).forEach { item ->
                    ExpressionCell(item = item, showLabel = false, onClick = { onPick(item.code) })
                }
            }
        }
        Text(
            if (query.isBlank()) "全部表情" else "搜索结果 · ${filtered.size}",
            style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 48.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(filtered, key = { it.fileName }) { item ->
                ExpressionCell(item = item, showLabel = false, onClick = { onPick(item.code) })
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        if (actionText != null && onAction != null) {
            Text(actionText, style = MaterialTheme.typography.labelSmall, color = colors.primary,
                modifier = Modifier.clickable(onClick = onAction))
        }
    }
}

@Composable
private fun ExpressionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
            .background(colors.surfaceContainerHigh).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, "搜索表情", tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query, onValueChange = onQueryChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("搜索表情", style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                inner()
            }
        )
        if (query.isNotEmpty()) {
            Icon(Icons.AutoMirrored.Filled.Backspace, "清除", tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp).clickable(onClick = onClear))
        }
    }
}

@Composable
private fun ExpressionCell(
    item: ExpressionItem,
    showLabel: Boolean,
    onClick: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val model = remember(context, item.fileName) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/fengtwemoji/${Uri.encode(item.fileName)}")
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(true)
            .build()
    }
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AsyncImage(
            model = model, contentDescription = item.code, contentScale = ContentScale.Fit,
            modifier = Modifier.size(38.dp)
        )
        if (showLabel) {
            Text(item.code, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        }
    }
}

// ---------------- 底部工具条 ----------------

@Composable
private fun InputToolbar(
    hasInput: Boolean,
    onBackspace: () -> Unit,
    onSend: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceContainerHigh).clickable(onClick = onBackspace),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Filled.Backspace, "退格", tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
                .background(if (hasInput) colors.primary else colors.surfaceContainerHigh)
                .clickable(enabled = hasInput, onClick = onSend).padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.Send, "发送",
                    tint = if (hasInput) colors.onPrimary else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("发送", style = MaterialTheme.typography.labelLarge,
                    color = if (hasInput) colors.onPrimary else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun rememberRecentExpressions(): State<List<String>> =
    UnoApplication.instance.settingsDataStore.recentExpressionsFlow
        .collectAsState(initial = emptyList())
