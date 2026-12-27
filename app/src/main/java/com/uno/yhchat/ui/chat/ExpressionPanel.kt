// ============================================================
// Uno — ExpressionPanel.kt
// 内联表情面板（canary 新版风格）：
// · 嵌在输入栏上方展开，半透明背景透出聊天壁纸，不是 Dialog 遮罩。
// · 顶部图标 Tab：设置(齿轮) / 表情(笑脸) / 收藏(爱心) / 市场(商店)，
//   选中项下方一条短下划线指示。
// · 表情页：assets/fengtwemoji 的 SVG 表情——最近使用 + 全部（一行 8 个），
//   点击追加 [.表情名] 代码到输入框（云湖表情体系，非系统 emoji）。
// · 收藏页：云湖个人收藏 + 表情包；市场页：第三方目录；设置：表情包管理。
// ============================================================
package com.uno.yhchat.ui.chat

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.kyant.backdrop.Backdrop
import dev.chrisbanes.haze.HazeState
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerPackData
import kotlinx.coroutines.launch

private enum class EmojiTab { EMOJI, FAVORITE, MARKET }

/** 一个内置 SVG 表情 */
private data class SvgExpression(val code: String, val fileName: String)

/**
 * 内联表情面板。
 * @param onPickExpression 点击内置 SVG 表情，追加 [.表情名] 代码到输入框
 * @param onSendSticker 点击云湖图片表情（直接发图片消息）
 */
@Composable
fun ExpressionPanel(
    onPickExpression: (String) -> Unit,
    onSendSticker: SendSticker,
    onToast: (String) -> Unit,
    onOpenManager: () -> Unit,
    onDismiss: () -> Unit,
    liquidBackdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    liquidGlassEnabled: Boolean = false
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(EmojiTab.EMOJI) }

    // ---- 内置 SVG 表情 ----
    val allExpressions = remember(context) {
        runCatching {
            context.assets.list("fengtwemoji")
                ?.filter { it.endsWith(".svg", ignoreCase = true) }
                ?.map { file -> SvgExpression(normalizeExpression(file.removeSuffix(".svg")), file) }
                ?.sortedBy { it.code }
        }.getOrNull() ?: emptyList()
    }
    var query by remember { mutableStateOf("") }
    val filteredExpressions = remember(allExpressions, query) {
        val q = query.trim()
        if (q.isEmpty()) allExpressions
        else allExpressions.filter { it.code.contains(q, ignoreCase = true) }
    }
    // 最近使用：复用 DataStore，存的是 [.xxx] code
    val recent by UnoApplication.instance.settingsDataStore.recentExpressionsFlow
        .collectAsState(initial = emptyList())
    val recentItems = remember(allExpressions, recent) {
        val byCode = allExpressions.associateBy { it.code }
        recent.mapNotNull { byCode[it] }
    }

    // ---- 云湖表情数据 ----
    var expressions by remember { mutableStateOf<List<ExpressionItemData>>(emptyList()) }
    var packs by remember { mutableStateOf<List<StickerPackData>>(emptyList()) }
    fun reloadCloud() {
        scope.launch {
            expressions = repo.listExpressions()
            packs = repo.listPacks()
        }
    }
    LaunchedEffect(Unit) { reloadCloud() }

    val panelShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 340.dp)
            .then(
                if (hazeState != null) {
                    Modifier.glassControl(
                        shape = panelShape,
                        liquidBackdrop = liquidBackdrop,
                        hazeState = hazeState,
                        useGlassBar = liquidGlassEnabled,
                        isInteractive = false
                    )
                } else {
                    Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                }
            )
            .clip(panelShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // 顶部图标 Tab + 下划线指示
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clickable(onClick = onOpenManager),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.IconButton(onClick = onOpenManager) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "表情包管理",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            EmojiTabChip(
                icon = Icons.Default.Face,
                label = "表情",
                selected = tab == EmojiTab.EMOJI,
                onClick = { tab = EmojiTab.EMOJI }
            )
            EmojiTabChip(
                icon = Icons.Default.FavoriteBorder,
                label = "收藏",
                selected = tab == EmojiTab.FAVORITE,
                onClick = { tab = EmojiTab.FAVORITE }
            )
            EmojiTabChip(
                icon = Icons.Default.Storefront,
                label = "市场",
                selected = tab == EmojiTab.MARKET,
                onClick = { tab = EmojiTab.MARKET }
            )
            Spacer(Modifier.weight(1f))
            Text(
                "收起", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp,
                modifier = Modifier.clickable(onClick = onDismiss)
            )
        }

        Spacer(Modifier.height(6.dp))

        AnimatedContent(
            targetState = tab,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "emoji-tab-content"
        ) { current ->
            when (current) {
                EmojiTab.EMOJI -> SvgExpressionPage(
                    query = query,
                    onQueryChange = { query = it },
                    filtered = filteredExpressions,
                    recentItems = recentItems,
                    onPick = { code ->
                        onPickExpression(code)
                        scope.launch {
                            UnoApplication.instance.settingsDataStore.addRecentExpression(code)
                        }
                    },
                    onClearRecent = {
                        scope.launch { UnoApplication.instance.settingsDataStore.clearRecentExpressions() }
                    }
                )

                EmojiTab.FAVORITE -> FavoritePage(
                    expressions = expressions,
                    packs = packs,
                    sendSticker = onSendSticker,
                    onDeleteExpression = { id ->
                        scope.launch {
                            onToast(if (repo.deleteExpression(id)) "已删除表情" else "删除失败")
                            reloadCloud()
                        }
                    },
                    onRemoveSticker = { id ->
                        scope.launch {
                            onToast(if (repo.removeSticker(id)) "已移除表情" else "仅创建者可移除")
                            reloadCloud()
                        }
                    }
                )

                EmojiTab.MARKET -> StickerMarketPage(
                    sendSticker = onSendSticker,
                    toast = onToast
                )
            }
        }
    }
}

@Composable
private fun EmojiTabChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val color = if (selected) colors.primary else colors.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(3.dp))
        Box(
            Modifier
                .width(if (selected) 22.dp else 0.dp)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(colors.primary)
        )
    }
}

/** 表情页：搜索框 + 最近使用 + 全部 SVG 表情（8 列网格） */
@Composable
private fun SvgExpressionPage(
    query: String,
    onQueryChange: (String) -> Unit,
    filtered: List<SvgExpression>,
    recentItems: List<SvgExpression>,
    onPick: (String) -> Unit,
    onClearRecent: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 268.dp)) {
        // 搜索框
        Row(
            modifier = Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(19.dp))
                .background(colors.surfaceContainerHigh).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, "搜索表情", tint = colors.onSurfaceVariant,
                modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("搜索表情", fontSize = 13.sp,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                    inner()
                }
            )
        }

        Spacer(Modifier.height(6.dp))
        if (query.isBlank() && recentItems.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近使用", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("清空", fontSize = 11.sp, color = colors.primary,
                    modifier = Modifier.clickable(onClick = onClearRecent))
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(recentItems, key = { it.fileName }) { item ->
                    SvgExpressionCell(item) { onPick(item.code) }
                }
            }
        }

        Text(
            if (query.isBlank()) "所有表情" else "搜索结果 · ${filtered.size}",
            fontSize = 12.sp, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(filtered, key = { it.fileName }) { item ->
                SvgExpressionCell(item) { onPick(item.code) }
            }
        }
    }
}

@Composable
private fun SvgExpressionCell(item: SvgExpression, onClick: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val model = remember(context, item.fileName) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/fengtwemoji/${Uri.encode(item.fileName)}")
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(true)
            .build()
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = model,
            contentDescription = item.code,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(36.dp)
        )
    }
}

/** 收藏页：个人收藏 + 我的表情包（横向包选择） */
@Composable
private fun FavoritePage(
    expressions: List<ExpressionItemData>,
    packs: List<StickerPackData>,
    sendSticker: SendSticker,
    onDeleteExpression: (Long) -> Unit,
    onRemoveSticker: (Long) -> Unit
) {
    var selectedPackId by remember { mutableStateOf<Long?>(null) }
    val currentPack = packs.firstOrNull { it.id == selectedPackId }

    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp)) {
        if (packs.isNotEmpty()) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    PackChip("我的收藏", selectedPackId == null) { selectedPackId = null }
                }
                items(packs, key = { it.id }) { pack ->
                    PackChip(pack.name, pack.id == selectedPackId) { selectedPackId = pack.id }
                }
            }
        }
        if (currentPack != null) {
            StickerImageGrid(
                items = currentPack.toGridItems(),
                emptyText = "该表情包暂无内容",
                sendSticker = sendSticker,
                onLongItem = { onRemoveSticker(it.id) }
            )
        } else {
            StickerImageGrid(
                items = expressions.toGridItems(),
                emptyText = "暂无收藏表情\n长按聊天里的图片可添加到收藏",
                sendSticker = sendSticker,
                onLongItem = { onDeleteExpression(it.id) }
            )
        }
    }
}

@Composable
private fun PackChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        color = if (selected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}
