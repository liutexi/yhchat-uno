// ============================================================
// Uno — StickerCenter.kt
// 表情中心的「内容页」组件，配合 ExpressionPicker 的 HorizontalPager 使用：
// · StickerImageGrid：云湖图片网格（收藏 / 表情包共用），铺满、4 列、可长按删除。
// · StickerMarketPage：第三方目录市场（搜索 / 包列表 / 包详情 / AI 查找），铺满。
// · StickerManagerDialog：表情包管理（创建 / 重命名 / 删除 / 收藏 / 移除表情）。
// 网络走 StickerRepository；失败只提示不崩。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.DirectoryPack
import com.uno.yhchat.data.model.DirectorySticker
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.stickerImageKey
import com.uno.yhchat.data.model.stickerImageUrl
import kotlinx.coroutines.launch

/** 发送一张云湖图片表情：key 用于投递，url 用于本地展示 */
typealias SendSticker = (key: String, url: String) -> Unit

/** 网格里的一项：稳定 id + 可展示 url + 名称（可空） */
data class StickerGridItem(val id: Long, val url: String?, val name: String = "")

/** 云湖图片表情集合 → 网格项 */
fun List<ExpressionItemData>.toGridItems(): List<StickerGridItem> =
    map { StickerGridItem(it.id, stickerImageUrl(it.url.ifBlank { it.urlOriginal }), "") }

fun StickerPackData.toGridItems(): List<StickerGridItem> =
    stickerItems.filter { it.delFlag == 0 }.map {
        StickerGridItem(it.id, stickerImageUrl(it.url), it.name)
    }

/**
 * 云湖图片网格：铺满父容器，4 列；点击发送，长按回调（用于删除 / 移除）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StickerImageGrid(
    items: List<StickerGridItem>,
    emptyText: String,
    sendSticker: SendSticker,
    onLongItem: ((StickerGridItem) -> Unit)? = null,
    showName: Boolean = false
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.id }) { item ->
            val url = item.url
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.combinedClickable(
                    onClick = { if (url != null) sendSticker(stickerImageKey(url), url) },
                    onLongClick = { onLongItem?.invoke(item) }
                )
            ) {
                if (url != null) {
                    AsyncImage(
                        model = url,
                        contentDescription = item.name.ifBlank { "表情" },
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    )
                } else {
                    Box(
                        Modifier.size(72.dp).clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                        Alignment.Center
                    ) {
                        Text("?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (showName && item.name.isNotBlank()) {
                    Text(
                        item.name, fontSize = 10.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(top = 3.dp)
                    )
                }
            }
        }
    }
}

// ==================== 表情市场页 ====================

@Composable
fun StickerMarketPage(
    sendSticker: SendSticker,
    toast: (String) -> Unit
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var packs by remember { mutableStateOf<List<DirectoryPack>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var openedPack by remember { mutableStateOf<DirectoryPack?>(null) }
    var packStickers by remember { mutableStateOf<List<DirectorySticker>>(emptyList()) }
    var aiMode by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }
    var aiBusy by remember { mutableStateOf(false) }

    fun search() {
        scope.launch {
            loading = true
            val q = query.trim()
            val result = if (q.isEmpty()) repo.directoryPacks()
            else repo.directoryPacks(name = q)
            packs = result.getOrElse { _ ->
                com.uno.yhchat.data.model.DirectoryPackList()
            }.data
            loading = false
        }
    }
    LaunchedEffect(Unit) { search() }

    fun openPack(pack: DirectoryPack) {
        openedPack = pack
        scope.launch {
            packStickers = repo.directoryPackStickers(pack.id)
                .getOrElse {
                    toast("该表情包暂未收录预览")
                    com.uno.yhchat.data.model.DirectoryStickerList()
                }.data
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部搜索条 + AI 切换（市场页唯一固定的头部，其余与主面板一致）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp),
                decorationBox = { inner ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text(
                                if (aiMode) "描述你想要的表情…" else "搜索表情包 / 作者",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                            inner()
                        }
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (openedPack != null) "返回" else if (aiMode) "目录" else "AI找",
                color = MaterialTheme.colorScheme.primary, fontSize = 13.sp,
                modifier = Modifier.clickable {
                    when {
                        openedPack != null -> openedPack = null
                        else -> aiMode = !aiMode
                    }
                }
            )
        }

        when {
            aiMode && openedPack == null -> {
                AiFindPanel(
                    prompt = query, answer = aiAnswer, busy = aiBusy,
                    onAsk = {
                        scope.launch {
                            aiBusy = true
                            val model = repo.aiModels().getOrNull()?.models?.firstOrNull()?.id.orEmpty()
                            if (model.isBlank()) {
                                aiAnswer = "当前没有可用的 AI 模型"; aiBusy = false; return@launch
                            }
                            aiAnswer = repo.aiChat(model, query.trim()).getOrNull()
                                ?.message?.takeIf { it.isNotBlank() } ?: "查找失败，请稍后再试"
                            aiBusy = false
                        }
                    }
                )
            }

            openedPack != null -> {
                val pack = openedPack!!
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(pack.name, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("收藏", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                        modifier = Modifier.clickable {
                            scope.launch {
                                toast(if (repo.addPack(pack.id)) "已收藏到云湖表情包" else "收藏失败")
                            }
                        })
                }
                StickerImageGrid(
                    items = packStickers.map {
                        StickerGridItem(it.id, it.url, it.name)
                    },
                    emptyText = "该表情包暂无可预览的表情",
                    sendSticker = sendSticker
                )
            }

            else -> {
                Text(
                    if (loading) "搜索中…" else "搜索结果 · ${packs.size}",
                    fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(packs, key = { it.id }) { pack ->
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .clickable { openPack(pack) }
                                .padding(10.dp)
                        ) {
                            Box(
                                Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                Alignment.Center
                            ) {
                                Text(pack.name.take(1).ifBlank { "包" },
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(pack.name, fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 6.dp))
                            Text("${pack.author.name.ifBlank { "未知作者" }} · ${pack.stickerCount}",
                                fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiFindPanel(
    prompt: String,
    answer: String,
    busy: Boolean,
    onAsk: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Text("用一句话描述你想找的表情包，AI 会帮你检索目录。",
            fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (busy) "查找中…" else "点击右上角「查找」开始",
            color = MaterialTheme.colorScheme.primary, fontSize = 13.sp,
            modifier = Modifier.clickable(enabled = !busy && prompt.isNotBlank(), onClick = onAsk)
        )
        if (answer.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(answer, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

// ==================== 表情包管理弹层 ====================

@Composable
fun StickerManagerDialog(
    expressions: List<ExpressionItemData>,
    packs: List<StickerPackData>,
    onChanged: () -> Unit,
    toast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()
    var createName by remember { mutableStateOf("") }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(20.dp)
        ) {
            Text("表情包管理", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(14.dp))

            // 创建表情包
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    value = createName,
                    onValueChange = { createName = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
                    decorationBox = { inner ->
                        if (createName.isEmpty()) Text("新表情包名称", fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                        inner()
                    }
                )
                Spacer(Modifier.width(8.dp))
                Text("创建", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp,
                    modifier = Modifier.clickable {
                        val name = createName.trim()
                        if (name.isEmpty()) return@clickable
                        createName = ""
                        scope.launch {
                            toast(if (repo.createPack(name) != null) "已创建" else "创建失败")
                            onChanged()
                        }
                    })
            }

            Spacer(Modifier.height(16.dp))
            Text("我的表情包（长按包内表情可移除；仅创建者可管理）",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(packs, key = { it.id }) { pack ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pack.name, fontSize = 13.sp, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("重命名", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    toast(if (repo.renamePack(pack.id, pack.name)) "已重命名" else "仅创建者可重命名")
                                    onChanged()
                                }
                            })
                        Spacer(Modifier.width(10.dp))
                        Text("移除收藏", color = MaterialTheme.colorScheme.error, fontSize = 12.sp,
                            modifier = Modifier.clickable {
                                scope.launch {
                                    toast(if (repo.removePack(pack.id)) "已移除收藏" else "移除失败")
                                    onChanged()
                                }
                            })
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("完成", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onDismiss))
            }
        }
    }
}
