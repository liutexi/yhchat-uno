// ============================================================
// Uno — StickerPackDetailScreen.kt
// 独立的表情包详情页：从「神必设置」输入表情包 ID 或后续入口进入。
// 展示合集信息、作者、统计、收藏表情包、合集内表情网格与单个表情收藏。
// ============================================================
package com.uno.yhchat.ui.chat

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.StickerAuthorData
import com.uno.yhchat.data.model.StickerItemData
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.stickerImageKey
import com.uno.yhchat.data.model.stickerImageUrl
import com.uno.yhchat.ui.common.GlassPageScaffold
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StickerPackDetailScreen(
    packId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { UnoApplication.instance.stickerRepository }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var pack by remember { mutableStateOf<StickerPackData?>(null) }
    var author by remember { mutableStateOf<StickerAuthorData?>(null) }
    var packSaved by remember { mutableStateOf(false) }
    var savingPack by remember { mutableStateOf(false) }
    var addedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedItem by remember { mutableStateOf<StickerItemData?>(null) }
    var addingKey by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(packId, reloadKey) {
        loading = true
        error = null
        pack = null
        author = null
        packSaved = false
        try {
            if (packId <= 0L) throw IllegalStateException("表情包 ID 无效")
            val detail = repo.packDetailWithAuthor(packId)
            if (detail == null) {
                throw IllegalStateException("表情包不存在或加载失败")
            }
            val loadedPack = detail.stickerPack
            pack = loadedPack
            author = detail.user
            packSaved = repo.listPacks().any { it.id == loadedPack.id }
            addedKeys = repo.listExpressions().mapTo(mutableSetOf()) { expr ->
                stickerImageKey(expr.url.ifBlank { expr.urlOriginal })
            }
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun addExpression(item: StickerItemData) {
        val key = stickerImageKey(item.url)
        val url = stickerImageUrl(item.url) ?: return
        if (key.isBlank() || addingKey != null) return
        scope.launch {
            addingKey = key
            val ok = runCatching { repo.addExpression(url) }.getOrDefault(false)
            addingKey = null
            if (ok) {
                addedKeys = addedKeys + key
                Toast.makeText(context, "已添加到我的表情", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "添加失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    GlassPageScaffold(
        title = pack?.name?.takeIf { it.isNotBlank() } ?: "表情包详情",
        onBack = onBack,
        modifier = modifier
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp)
                ) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = { reloadKey++ }) { Text("重试") }
                }
            }

            else -> {
                val currentPack = pack ?: return@GlassPageScaffold
                val items = currentPack.stickerItems.filter { it.delFlag == 0 }
                val cover = remember(items) { items.firstOrNull()?.url?.let { stickerImageUrl(it) } }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp)
                        .padding(top = 6.dp, bottom = 30.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 头部渐变主卡
                    val heroShape = squircleShape(28.dp)
                    Surface(
                        shape = heroShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), heroShape)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            colors.primary.copy(alpha = 0.22f),
                                            colors.tertiary.copy(alpha = 0.10f),
                                            colors.surfaceContainerLow
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(96.dp)
                                        .clip(squircleShape(26.dp))
                                        .background(colors.surfaceContainerHigh)
                                        .border(
                                            0.5.dp,
                                            colors.outlineVariant.copy(alpha = 0.4f),
                                            squircleShape(26.dp)
                                        )
                                        .padding(8.dp),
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
                                        Text("?", color = colors.onSurfaceVariant, fontSize = 30.sp)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = currentPack.name.ifBlank { "未命名表情包" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                val authorData = author
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!authorData?.avatarUrl.isNullOrBlank()) {
                                        RemoteAvatar(
                                            url = authorData?.avatarUrl.orEmpty(),
                                            size = 20.dp,
                                            contentDescription = authorData?.nickname
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    } else {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = stickerPackAuthorLabel(currentPack, authorData),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PackStatPill("${items.size} 个表情")
                                    if (currentPack.userCount > 0) PackStatPill("${currentPack.userCount} 人使用")
                                    if (currentPack.hot > 0) PackStatPill("热度 ${currentPack.hot}")
                                    PackStatPill("ID ${currentPack.id}")
                                }
                            }
                        }
                    }

                    // 收藏表情包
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
                        shape = squircleShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(
                            if (packSaved) Icons.Default.Check else Icons.Default.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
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

                    // 合集内表情
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "合集内表情",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${items.size} 个",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (items.isEmpty()) {
                        Text(
                            text = "这个表情包里还没有表情",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        items.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { item ->
                                    val key = stickerImageKey(item.url)
                                    val added = key in addedKeys
                                    PackStickerCell(
                                        item = item,
                                        added = added,
                                        adding = addingKey == key,
                                        onClick = { selectedItem = item },
                                        onAddClick = { addExpression(item) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(4 - rowItems.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    // 基本信息
                    val infoShape = squircleShape(20.dp)
                    Surface(
                        shape = infoShape,
                        color = colors.surfaceContainerHigh.copy(alpha = 0.85f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), infoShape)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PackInfoRow("表情包 ID", currentPack.id.toString())
                            if (currentPack.createBy.isNotBlank()) {
                                PackInfoRow("创建者 ID", currentPack.createBy)
                            }
                            if (currentPack.uuid.isNotBlank()) {
                                PackInfoRow("UUID", currentPack.uuid)
                            }
                            if (currentPack.createTime > 0) {
                                PackInfoRow("创建时间", formatPackTime(currentPack.createTime))
                            }
                            if (currentPack.updateTime > 0) {
                                PackInfoRow("更新时间", formatPackTime(currentPack.updateTime))
                            }
                        }
                    }
                }
            }
        }
    }

    // 单个表情预览 + 添加表情
    selectedItem?.let { item ->
        val key = stickerImageKey(item.url)
        val url = stickerImageUrl(item.url)
        val added = key in addedKeys
        AlertDialog(
            onDismissRequest = { selectedItem = null },
            title = { Text(item.name.ifBlank { "表情" }) },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(160.dp)
                            .clip(squircleShape(24.dp))
                            .background(colors.surfaceContainerHigh)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (url != null) {
                            AsyncImage(
                                model = url,
                                contentDescription = item.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("?", color = colors.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "表情 ID: ${item.id}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { addExpression(item) },
                    enabled = !added && addingKey != key
                ) {
                    Text(
                        when {
                            added -> "已在表情收藏"
                            addingKey == key -> "添加中…"
                            else -> "添加表情"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedItem = null }) { Text("关闭") }
            },
            containerColor = colors.surfaceContainerHigh,
            shape = squircleShape(28.dp)
        )
    }
}

@Composable
private fun PackStatPill(text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = colors.surfaceContainerHigh.copy(alpha = 0.75f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun PackStickerCell(
    item: StickerItemData,
    added: Boolean,
    adding: Boolean,
    onClick: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(18.dp)
    val url = remember(item.url) { stickerImageUrl(item.url) }
    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(colors.surfaceContainerHigh.copy(alpha = 0.85f))
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
                .clickable(onClick = onClick)
                .padding(7.dp),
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
            // 右下角小按钮：直接加入个人表情收藏
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (added) colors.primary else colors.surfaceContainerHighest)
                    .clickable(enabled = !added && !adding, onClick = onAddClick),
                contentAlignment = Alignment.Center
            ) {
                when {
                    adding -> CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp
                    )
                    added -> Icon(
                        Icons.Default.Check,
                        contentDescription = "已添加",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    else -> Icon(
                        Icons.Default.Add,
                        contentDescription = "添加表情",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.name.ifBlank { "表情" },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PackInfoRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(80.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun stickerPackAuthorLabel(pack: StickerPackData, author: StickerAuthorData?): String {
    if (author != null) {
        val name = author.nickname.takeIf { it.isNotBlank() }
            ?: author.userId.takeIf { it.isNotBlank() }
        if (name != null) return name
    }
    return pack.createBy.takeIf { it.isNotBlank() } ?: "未知作者"
}

private fun formatPackTime(value: Long): String {
    val ms = if (value < 10_000_000_000L) value * 1000 else value
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
}
