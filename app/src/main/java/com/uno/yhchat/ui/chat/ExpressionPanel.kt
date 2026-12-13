// ============================================================
// Uno — ExpressionPanel.kt
// 内联表情面板（canary 新版风格）：
// · 嵌在输入栏上方展开，半透明背景透出聊天壁纸，不是 Dialog 遮罩。
// · 顶部图标 Tab：设置(齿轮) / 表情(笑脸) / 收藏(爱心) / 市场(商店)，
//   选中项下方一条短下划线指示。
// · 表情页：最近使用 + 所有表情（系统 emoji 网格，一行 8 个）。
// · 收藏页：云湖个人收藏 + 表情包；市场页：第三方目录；设置：表情包管理。
// ============================================================
package com.uno.yhchat.ui.chat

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerPackData
import kotlinx.coroutines.launch

private enum class EmojiTab { EMOJI, FAVORITE, MARKET }

/**
 * 内联表情面板。
 * @param onPickEmoji 点击系统 emoji（追加到输入框）
 * @param onSendSticker 点击云湖图片表情（直接发图片消息）
 */
@Composable
fun ExpressionPanel(
    onPickEmoji: (String) -> Unit,
    onSendSticker: SendSticker,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(EmojiTab.EMOJI) }
    var showManager by remember { mutableStateOf(false) }

    var expressions by remember { mutableStateOf<List<ExpressionItemData>>(emptyList()) }
    var packs by remember { mutableStateOf<List<StickerPackData>>(emptyList()) }
    fun reloadCloud() {
        scope.launch {
            expressions = repo.listExpressions()
            packs = repo.listPacks()
        }
    }
    LaunchedEffectOnce { reloadCloud() }

    // 最近使用的 emoji（复用 DataStore，存 emoji 字符）
    val recent by UnoApplication.instance.settingsDataStore.recentExpressionsFlow
        .collectAsState(initial = emptyList())

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 340.dp)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // 顶部图标 Tab + 下划线指示
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 设置（齿轮）——不是 Tab，点击进管理
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showManager = true },
                contentAlignment = Alignment.Center
            ) {
                        androidx.compose.material3.IconButton(onClick = { showManager = true }) {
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
                EmojiTab.EMOJI -> EmojiPage(
                    recent = recent,
                    onPick = { emoji ->
                        onPickEmoji(emoji)
                        scope.launch {
                            UnoApplication.instance.settingsDataStore.addRecentExpression(emoji)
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

/** 表情页：最近使用（一行）+ 所有表情（8 列网格） */
@Composable
private fun EmojiPage(
    recent: List<String>,
    onPick: (String) -> Unit,
    onClearRecent: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().heightIn(max = 270.dp)) {
        if (recent.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近使用", fontSize = 12.sp, color = colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("清空", fontSize = 11.sp, color = colors.primary,
                    modifier = Modifier.clickable(onClick = onClearRecent))
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(recent, key = { it }) { emoji ->
                    EmojiCell(emoji) { onPick(emoji) }
                }
            }
        }
        Text("所有表情", fontSize = 12.sp, color = colors.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 4.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(8),
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(ALL_EMOJIS, key = { it }) { emoji ->
                EmojiCell(emoji) { onPick(emoji) }
            }
        }
    }
}

@Composable
private fun EmojiCell(emoji: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(emoji, fontSize = 26.sp)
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
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/** 只执行一次的 LaunchedEffect */
@Composable
private fun LaunchedEffectOnce(block: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { block() }
}
