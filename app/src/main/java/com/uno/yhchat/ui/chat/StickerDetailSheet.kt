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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StickerDetailSheet(
    message: ChatMessage,
    onDismiss: () -> Unit,
    onViewImage: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
    // 添加到个人表情收藏 / 收藏表情包的状态
    var addingToFavorites by remember { mutableStateOf(false) }
    var addedToFavorites by remember { mutableStateOf(false) }
    var savingPack by remember { mutableStateOf(false) }
    var packSaved by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        pack = null
        author = null
        expression = null
        fromCollection = false
        addedToFavorites = false
        packSaved = false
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
            // 2) 个人收藏表情（expression_id 是字符串 ID）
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
            // 4) 判断当前表情是否在个人收藏、当前表情包是否已收藏
            if (expression == null && key.isNotBlank()) {
                expression = repo.listExpressions().firstOrNull { expr ->
                    stickerImageKey(expr.url.ifBlank { expr.urlOriginal }) == key
                }
            }
            val currentPackId = pack?.id ?: 0L
            if (currentPackId > 0L) {
                packSaved = repo.listPacks().any { it.id == currentPackId }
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
    val sourceLabel = when {
        currentPack != null -> "表情包"
        currentExpression != null -> "个人收藏"
        loading -> "加载中"
        else -> "表情"
    }
    val detailId = when {
        content.stickerItemId > 0 -> content.stickerItemId.toString()
        stickerItem != null -> stickerItem.id.toString()
        currentExpression != null -> currentExpression.id.toString()
        else -> ""
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.surfaceContainerLow,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(colors.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 6.dp, bottom = 22.dp)
                .navigationBarsPadding()
        ) {
            // 头部英雄区：表情预览 + 名称 + 来源徽章
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(squircleShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.18f),
                                colors.tertiary.copy(alpha = 0.08f),
                                colors.surfaceContainerHigh.copy(alpha = 0.55f)
                            )
                        )
                    )
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), squircleShape(28.dp))
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .clip(squircleShape(30.dp))
                            .background(colors.surfaceContainerLowest.copy(alpha = 0.55f))
                            .border(
                                0.5.dp,
                                colors.outlineVariant.copy(alpha = 0.35f),
                                squircleShape(30.dp)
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
                            Text("?", color = colors.onSurfaceVariant, fontSize = 28.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = itemName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroBadge(sourceLabel, emphasized = true)
                        if (detailId.isNotBlank()) HeroBadge("ID $detailId")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (loading) {
                LoadingCard()
            } else {
                StickerSection(title = "表情详情", icon = Icons.Default.Image) {
                    InfoRow("名称", itemName)
                    InfoRow("表情 ID", detailId.ifBlank { "—" })
                    InfoRow("图片 key", key.ifBlank { "—" }, singleLine = true)
                    if (currentExpression != null) {
                        InfoRow("收藏时间", formatStickerTime(currentExpression.createTime))
                        if (currentExpression.createBy.isNotBlank()) {
                            InfoRow("收藏者 ID", currentExpression.createBy, singleLine = true)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                StickerSection(title = "表情包合集", icon = Icons.Default.Folder) {
                    if (currentPack != null) {
                        val cover = remember(currentPack.stickerItems) {
                            packItems.firstOrNull()?.url?.let { stickerImageUrl(it) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PackCover(cover = cover, name = currentPack.name)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentPack.name.ifBlank { "未命名表情包" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Person,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stickerAuthorLabel(currentPack, currentAuthor),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatChip("${packItems.size} 个表情")
                            if (currentPack.userCount > 0) StatChip("${currentPack.userCount} 人使用")
                            if (currentPack.hot > 0) StatChip("热度 ${currentPack.hot}")
                        }
                        if (currentPack.id > 0L) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (savingPack || packSaved) return@OutlinedButton
                                    scope.launch {
                                        savingPack = true
                                        val ok = runCatching { repo.addPack(currentPack.id) }.getOrDefault(false)
                                        savingPack = false
                                        if (ok) {
                                            packSaved = true
                                            Toast.makeText(context, "已收藏表情包", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(context, "收藏失败", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                enabled = !savingPack && !packSaved,
                                shape = squircleShape(14.dp),
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Icon(
                                    if (packSaved) Icons.Default.Check else Icons.Default.Favorite,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when {
                                        packSaved -> "已收藏表情包"
                                        savingPack -> "收藏中…"
                                        else -> "收藏表情包"
                                    }
                                )
                            }
                        }
                        if (currentPack.createTime > 0 || currentPack.updateTime > 0) {
                            Spacer(Modifier.height(10.dp))
                            if (currentPack.createTime > 0) {
                                InfoRow("创建时间", formatStickerTime(currentPack.createTime))
                            }
                            if (currentPack.updateTime > 0) {
                                InfoRow("更新时间", formatStickerTime(currentPack.updateTime))
                            }
                        }
                        if (fromCollection) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "从你收藏的表情包中匹配到",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (packItems.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "合集内表情",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${packItems.size} 个",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                packItems.forEach { item ->
                                    val selected = item.id == stickerItem?.id ||
                                            (key.isNotBlank() && stickerImageKey(item.url) == key)
                                    PackItemCell(item = item, selected = selected)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = if (currentExpression != null) {
                                "这是个人收藏的表情，不属于任何表情包合集。"
                            } else {
                                "未找到所属表情包：对方可能使用了未收藏的表情包，或这只是一张普通图片表情。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        if (error != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "详情加载失败：$error",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { reloadKey++ }) { Text("重试") }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                val savedToFavorites = addedToFavorites || currentExpression != null
                Button(
                    onClick = {
                        val url = previewUrl ?: return@Button
                        if (addingToFavorites || savedToFavorites) return@Button
                        scope.launch {
                            addingToFavorites = true
                            val ok = runCatching { repo.addExpression(url) }.getOrDefault(false)
                            addingToFavorites = false
                            if (ok) {
                                addedToFavorites = true
                                Toast.makeText(context, "已添加到我的表情", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "添加失败", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    enabled = !addingToFavorites && !savedToFavorites && previewUrl != null,
                    shape = squircleShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(
                        if (savedToFavorites) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            savedToFavorites -> "已在表情收藏"
                            addingToFavorites -> "添加中…"
                            else -> "添加表情"
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (previewUrl != null) {
                        OutlinedButton(
                            onClick = { onViewImage(previewUrl) },
                            shape = squircleShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(
                                Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("查看大图")
                        }
                    }
                    Button(
                        onClick = onDismiss,
                        shape = squircleShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) { Text("关闭") }
                }
            }
        }
    }
}

@Composable
private fun HeroBadge(text: String, emphasized: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (emphasized) colors.primary.copy(alpha = 0.16f)
                else colors.surfaceContainerHighest.copy(alpha = 0.8f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (emphasized) FontWeight.SemiBold else FontWeight.Normal,
            color = if (emphasized) colors.primary else colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun StickerSection(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerHigh.copy(alpha = 0.55f))
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.4f), shape)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
        }
        Spacer(Modifier.height(12.dp))
        content()
    }
}

@Composable
private fun InfoRow(
    label: String,
    value: String,
    singleLine: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(78.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = if (singleLine) 1 else 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StatChip(text: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainerHighest.copy(alpha = 0.85f))
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun PackCover(cover: String?, name: String) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(18.dp)
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(shape)
            .background(colors.surfaceContainerHighest)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.4f), shape)
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = name.take(1).ifBlank { "包" },
                color = colors.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun PackItemCell(
    item: StickerItemData,
    selected: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val url = stickerImageUrl(item.url)
    val shape = squircleShape(18.dp)
    Column(
        modifier = Modifier.width(62.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(shape)
                .background(
                    if (selected) colors.primary.copy(alpha = 0.14f)
                    else colors.surfaceContainerHighest
                )
                .border(
                    width = if (selected) 1.5.dp else 0.5.dp,
                    color = if (selected) colors.primary
                    else colors.outlineVariant.copy(alpha = 0.4f),
                    shape = shape
                )
                .padding(6.dp),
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
        Spacer(Modifier.height(3.dp))
        Text(
            text = item.name.ifBlank { "表情" },
            fontSize = 10.sp,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun LoadingCard() {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(squircleShape(24.dp))
            .background(colors.surfaceContainerHigh.copy(alpha = 0.55f))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = colors.primary
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "正在加载表情详情…",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
    }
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
