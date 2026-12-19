// ============================================================
// Uno — StickerDetailSheet.kt
// 聊天里点击对方发来的表情：底部弹层展示单个表情详情 + 所属表情包合集信息。
// 优先用消息里的 sticker_pack_id / sticker_item_id / expression_id；
// 老消息或缺字段时用图片 key 在「我收藏的表情包 / 个人收藏」里反查。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerAuthorData
import com.uno.yhchat.data.model.StickerItemData
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.stickerImageKey
import com.uno.yhchat.data.model.stickerImageUrl
import com.uno.yhchat.ui.common.squircleShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StickerDetailSheet(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onViewImage: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val repo = remember { UnoApplication.instance.stickerRepository }
    val content = message.content
    val key = stickerImageKey(content.imageUrl.ifBlank { content.stickerUrl })

    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var pack by remember { mutableStateOf<StickerPackData?>(null) }
    var author by remember { mutableStateOf<StickerAuthorData?>(null) }
    var expression by remember { mutableStateOf<ExpressionItemData?>(null) }
    var fromCollection by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        pack = null
        author = null
        expression = null
        fromCollection = false
        try {
            // 1) 消息自带表情包 ID：直接查合集详情（含作者）
            if (content.stickerPackId > 0) {
                val detail = repo.packDetailWithAuthor(content.stickerPackId)
                if (detail != null) {
                    pack = detail.stickerPack
                    author = detail.user
                } else {
                    error = "表情包详情加载失败"
                }
            }
            // 2) 个人收藏表情（表情 15 字段是字符串 ID）
            if (content.expressionId.isNotBlank() && content.expressionId != "0") {
                expression = repo.listExpressions().firstOrNull { expr ->
                    expr.id.toString() == content.expressionId ||
                            (key.isNotBlank() &&
                                    stickerImageKey(expr.url.ifBlank { expr.urlOriginal }) == key)
                }
            }
            // 3) 缺字段（旧消息/图片形式表情）：在我收藏的表情包里按表情 ID 或图片 key 反查
            if (pack == null && key.isNotBlank()) {
                val packs = repo.listPacks()
                val matched = packs.firstOrNull { p ->
                    p.stickerItems.any { item ->
                        item.delFlag == 0 && (
                                (content.stickerItemId > 0 && item.id == content.stickerItemId) ||
                                        stickerImageKey(item.url) == key
                                )
                    }
                }
                if (matched != null) {
                    pack = matched
                    fromCollection = true
                    error = null
                    if (content.stickerPackId <= 0) {
                        val detail = repo.packDetailWithAuthor(matched.id)
                        if (detail != null) {
                            pack = detail.stickerPack
                            author = detail.user
                        }
                    }
                }
            }
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val currentPack = pack
    val currentAuthor = author
    val currentExpression = expression
    val stickerItem: StickerItemData? = remember(currentPack, content.stickerItemId, key) {
        currentPack?.stickerItems?.firstOrNull { content.stickerItemId > 0 && it.id == content.stickerItemId }
            ?: currentPack?.stickerItems?.firstOrNull {
                it.delFlag == 0 && key.isNotBlank() && stickerImageKey(it.url) == key
            }
    }
    val previewUrl = stickerImageUrl(key)
        ?: stickerItem?.url?.let { stickerImageUrl(it) }
    val itemName = stickerItem?.name?.takeIf { it.isNotBlank() } ?: when {
        currentExpression != null -> "个人收藏表情"
        content.stickerItemId > 0 -> "表情 #${content.stickerItemId}"
        else -> "表情"
    }
    val packItems = currentPack?.stickerItems?.filter { it.delFlag == 0 }.orEmpty()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            // 头部：表情预览 + 名称 + 来源
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(squircleShape(24.dp))
                        .background(colors.surfaceContainerHighest)
                        .border(
                            0.5.dp,
                            colors.outlineVariant.copy(alpha = 0.5f),
                            squircleShape(24.dp)
                        )
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (previewUrl != null) {
                        AsyncImage(
                            model = previewUrl,
                            contentDescription = itemName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text("?", color = colors.onSurfaceVariant, fontSize = 26.sp)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = itemName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            currentPack != null -> "来自表情包「${currentPack.name.ifBlank { "未命名" }}」"
                            currentExpression != null -> "来自个人收藏表情"
                            loading -> "正在查找所属表情包…"
                            else -> "未找到所属表情包"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "正在加载表情详情…",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            // 单个表情详情
            DetailSection("表情详情") {
                DetailRow("名称", itemName)
                DetailRow(
                    "表情 ID",
                    when {
                        content.stickerItemId > 0 -> content.stickerItemId.toString()
                        stickerItem != null -> stickerItem.id.toString()
                        currentExpression != null -> currentExpression.id.toString()
                        else -> "—"
                    }
                )
                DetailRow("图片 key", key.ifBlank { "—" }, singleLine = true)
                if (currentExpression != null) {
                    DetailRow("收藏时间", formatStickerTime(currentExpression.createTime))
                    if (currentExpression.createBy.isNotBlank()) {
                        DetailRow("收藏者 ID", currentExpression.createBy, singleLine = true)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 表情包合集信息
            DetailSection("表情包合集") {
                if (currentPack != null) {
                    val cover = remember(currentPack.stickerItems) {
                        packItems.firstOrNull()?.url?.let { stickerImageUrl(it) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(squircleShape(16.dp))
                                .background(colors.surfaceContainerHighest)
                                .padding(5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cover != null) {
                                AsyncImage(
                                    model = cover,
                                    contentDescription = currentPack.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    currentPack.name.take(1).ifBlank { "包" },
                                    color = colors.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                currentPack.name.ifBlank { "未命名表情包" },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                stickerAuthorLabel(currentPack, currentAuthor),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatChip("${packItems.size} 个表情")
                        if (currentPack.userCount > 0) StatChip("${currentPack.userCount} 人使用")
                        if (currentPack.hot > 0) StatChip("热度 ${currentPack.hot}")
                    }
                    if (currentPack.createTime > 0) {
                        Spacer(Modifier.height(8.dp))
                        DetailRow("创建时间", formatStickerTime(currentPack.createTime))
                    }
                    if (currentPack.updateTime > 0) {
                        DetailRow("更新时间", formatStickerTime(currentPack.updateTime))
                    }
                    if (fromCollection) {
                        Text(
                            "从你收藏的表情包中匹配到",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (packItems.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "合集内表情（${packItems.size}）",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            packItems.forEach { item ->
                                val url = stickerImageUrl(item.url)
                                val selected = item.id == stickerItem?.id ||
                                        (key.isNotBlank() && stickerImageKey(item.url) == key)
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(64.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(squircleShape(14.dp))
                                            .background(
                                                if (selected) colors.primaryContainer
                                                else colors.surfaceContainerHighest
                                            )
                                            .border(
                                                if (selected) 1.5.dp else 0.5.dp,
                                                if (selected) colors.primary
                                                else colors.outlineVariant.copy(alpha = 0.5f),
                                                squircleShape(14.dp)
                                            )
                                            .padding(5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (url != null) {
                                            AsyncImage(
                                                model = url,
                                                contentDescription = item.name.ifBlank { "表情" },
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text("?", color = colors.onSurfaceVariant)
                                        }
                                    }
                                    Text(
                                        item.name.ifBlank { "表情" },
                                        fontSize = 10.sp,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                } else if (!loading) {
                    if (currentExpression != null) {
                        Text(
                            "这是个人收藏的表情，不属于任何表情包合集。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    } else {
                        Text(
                            "未找到所属表情包：对方可能使用了未收藏的表情包，或这只是一张普通图片表情。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                if (error != null && currentPack == null) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "详情加载失败：$error",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (previewUrl != null) {
                    OutlinedButton(
                        onClick = { onViewImage(previewUrl) },
                        shape = squircleShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("查看大图") }
                }
                Button(
                    onClick = onDismiss,
                    shape = squircleShape(16.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("关闭") }
            }
        }
    }
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(22.dp))
            .background(colors.surfaceContainerHigh.copy(alpha = 0.65f))
            .padding(16.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    singleLine: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = if (singleLine) 1 else 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

private fun stickerAuthorLabel(
    pack: StickerPackData,
    author: StickerAuthorData?
): String {
    val nickname = author?.nickname?.takeIf { it.isNotBlank() }
    val uid = author?.userId?.takeIf { it.isNotBlank() }
        ?: author?.id?.takeIf { it != 0L }?.toString()
        ?: pack.createBy.takeIf { it.isNotBlank() }
    return when {
        nickname != null && uid != null -> "作者：$nickname（ID $uid）"
        nickname != null -> "作者：$nickname"
        uid != null -> "作者 ID：$uid"
        else -> "作者未知"
    }
}

private fun formatStickerTime(value: Long): String {
    if (value <= 0) return "未知"
    val ms = if (value < 1_000_000_000_000L) value * 1000L else value
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    } catch (_: Exception) {
        "未知"
    }
}
