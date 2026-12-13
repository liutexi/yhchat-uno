// ============================================================
// Uno — StickerCenter.kt
// 表情中心：表情面板里的「云湖表情 / 表情市场」两个网络 Tab。
// · 云湖表情：个人收藏 + 我的表情包（切换包），点击直接发图片消息；
//   提供创建包 / 收藏 / 重命名 / 删除 / 移除表情等管理操作。
// · 表情市场：第三方目录 yhsticker.us.ci 按名称/作者搜索、看包详情、
//   预览表情并发送、收藏到云湖、AI 自然语言查找。
// 所有网络调用走 StickerRepository，失败只提示不崩。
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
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
import com.uno.yhchat.data.model.stickerImageUrl
import kotlinx.coroutines.launch

/** 发送一张云湖图片表情：key 用于投递，url 用于本地展示 */
typealias SendSticker = (key: String, url: String) -> Unit

@Composable
fun StickerCloudTab(
    sendSticker: SendSticker,
    toast: (String) -> Unit
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()

    var expressions by remember { mutableStateOf<List<ExpressionItemData>>(emptyList()) }
    var packs by remember { mutableStateOf<List<StickerPackData>>(emptyList()) }
    var selectedPackId by remember { mutableStateOf<Long?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            expressions = repo.listExpressions()
            packs = repo.listPacks()
        }
    }
    LaunchedEffect(Unit) { reload() }

    val currentPack = packs.firstOrNull { it.id == selectedPackId }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 顶部操作行：个人收藏 / 表情包 分段 + 创建/刷新
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionChip("个人收藏", selectedPackId == null) { selectedPackId = null }
            Spacer(Modifier.width(6.dp))
            SectionChip("我的表情包", currentPack != null) { packs.firstOrNull()?.let { selectedPackId = it.id } }
            Spacer(Modifier.weight(1f))
            Text(
                "＋创建",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                modifier = Modifier.clickable { showCreateDialog = true }
            )
            Spacer(Modifier.width(10.dp))
            Text("刷新", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                modifier = Modifier.clickable { reload() })
        }

        if (currentPack != null) {
            // 表情包横向选择条
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(packs, key = { it.id }) { pack ->
                    Text(
                        text = pack.name,
                        fontSize = 12.sp,
                        color = if (pack.id == currentPack.id)
                            MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (pack.id == currentPack.id) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            .clickable { selectedPackId = pack.id }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            // 包内表情
            StickerGrid(
                items = currentPack.stickerItems.map { it.id to stickerImageUrl(it.url) },
                emptyText = "这个表情包还没有表情",
                sendSticker = { key, url -> sendSticker(key, url) },
                onLongItem = { pair ->
                    scope.launch {
                        if (repo.removeSticker(pair.first)) { toast("已移除表情"); reload() }
                        else toast("移除失败：仅创建者可操作")
                    }
                }
            )
            // 包管理操作
            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Text("重命名", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                    modifier = Modifier.clickable { showCreateDialog = true /* 复用输入，见下 */ })
                Spacer(Modifier.width(16.dp))
                Text("删除此包", color = MaterialTheme.colorScheme.error, fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        scope.launch {
                            if (repo.deletePack(currentPack.id)) { toast("已删除"); selectedPackId = null; reload() }
                            else toast("删除失败：仅创建者可操作")
                        }
                    })
            }
        } else {
            // 个人表情收藏
            StickerGrid(
                items = expressions.map { it.id to stickerImageUrl(it.url.ifBlank { it.urlOriginal }) },
                emptyText = "还没有收藏表情，去表情市场逛逛吧",
                sendSticker = { key, url -> sendSticker(key, url) },
                onLongItem = { pair ->
                    scope.launch {
                        if (repo.deleteExpression(pair.first)) { toast("已删除"); reload() }
                        else toast("删除失败")
                    }
                }
            )
        }
    }

    if (showCreateDialog) {
        TextInputDialog(
            title = if (currentPack != null) "重命名表情包" else "创建表情包",
            hint = "输入表情包名称",
            onConfirm = { text ->
                showCreateDialog = false
                if (text.isBlank()) return@TextInputDialog
                scope.launch {
                    if (currentPack != null) {
                        if (repo.renamePack(currentPack.id, text)) { toast("已重命名"); reload() }
                        else toast("重命名失败：仅创建者可操作")
                    } else {
                        val id = repo.createPack(text)
                        if (id != null) { toast("已创建"); selectedPackId = id; reload() }
                        else toast("创建失败")
                    }
                }
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

/** 云湖图片网格：点击发送，长按删除/移除 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StickerGrid(
    items: List<Pair<Long, String?>>,
    emptyText: String,
    sendSticker: SendSticker,
    onLongItem: ((Pair<Long, String?>) -> Unit)? = null
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxWidth().height(120.dp), Alignment.Center) {
            Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 64.dp),
        modifier = Modifier.fillMaxWidth().height(200.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(items, key = { it.first }) { item ->
            val url = item.second
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = "表情",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .combinedClickable(
                            onClick = { sendSticker(com.uno.yhchat.data.model.stickerImageKey(url), url) },
                            onLongClick = { onLongItem?.invoke(item) }
                        )
                )
            }
        }
    }
}

@Composable
private fun SectionChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

// ==================== 表情市场 ====================

@Composable
fun StickerMarketTab(
    sendSticker: SendSticker,
    toast: (String) -> Unit
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var packs by remember { mutableStateOf<List<DirectoryPack>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var openedPack by remember { mutableStateOf<DirectoryPack?>(null) }
    var packStickers by remember { mutableStateOf<List<DirectorySticker>>(emptyList()) }
    var aiMode by remember { mutableStateOf(false) }
    var aiPrompt by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }
    var aiBusy by remember { mutableStateOf(false) }

    fun search() {
        scope.launch {
            searching = true
            val q = query.trim()
            val result = if (q.isEmpty()) repo.directoryPacks()
            else repo.directoryPacks(name = q)
            packs = result.getOrElse { _ ->
                toast("搜索失败：网络错误")
                com.uno.yhchat.data.model.DirectoryPackList()
            }.data
            searching = false
        }
    }
    LaunchedEffect(Unit) { search() }

    fun openPack(pack: DirectoryPack) {
        openedPack = pack
        scope.launch {
            packStickers = repo.directoryPackStickers(pack.id)
                .getOrElse { _ ->
                    toast("加载表情失败")
                    com.uno.yhchat.data.model.DirectoryStickerList()
                }.data
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        // 搜索 + AI 切换
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                decorationBox = { inner ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("搜索表情包名称 / 作者", fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                            inner()
                        }
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            Text(if (aiMode) "目录" else "AI找", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                modifier = Modifier.clickable { aiMode = !aiMode })
        }

        if (aiMode) {
            AiFindPanel(
                prompt = aiPrompt, answer = aiAnswer, busy = aiBusy,
                onPromptChange = { aiPrompt = it },
                onAsk = {
                    scope.launch {
                        aiBusy = true
                        val models = repo.aiModels().getOrNull()?.models.orEmpty()
                        val model = models.firstOrNull()?.id.orEmpty()
                        if (model.isBlank()) {
                            aiAnswer = "当前没有可用的 AI 模型"; aiBusy = false; return@launch
                        }
                        val data = repo.aiChat(model, aiPrompt.trim()).getOrNull()
                        aiAnswer = data?.message?.takeIf { it.isNotBlank() } ?: "查找失败，请稍后再试"
                        aiBusy = false
                    }
                }
            )
            return@Column
        }

        if (openedPack != null) {
            // 包详情：表情网格 + 收藏到云湖
            val pack = openedPack!!
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text("‹ 返回", color = MaterialTheme.colorScheme.primary, fontSize = 13.sp,
                    modifier = Modifier.clickable { openedPack = null })
                Spacer(Modifier.width(10.dp))
                Text(pack.name, fontSize = 14.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text("收藏", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val ok = repo.addPack(pack.id)
                            toast(if (ok) "已收藏到云湖表情包" else "收藏失败")
                        }
                    })
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 64.dp),
                modifier = Modifier.fillMaxWidth().height(220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(packStickers, key = { it.id }) { st ->
                    AsyncImage(
                        model = st.url,
                        contentDescription = st.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .clickable { sendSticker(com.uno.yhchat.data.model.stickerImageKey(st.url), st.url) }
                    )
                }
            }
        } else {
            Text("搜索结果 · ${packs.size}", fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                items(packs, key = { it.id }) { pack ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clickable { openPack(pack) }
                            .padding(vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            Alignment.Center
                        ) {
                            Text(pack.name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(pack.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pack.author.name.ifBlank { "未知作者" }} · ${pack.stickerCount} 个表情",
                                fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (searching) {
            Text("加载中…", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun AiFindPanel(
    prompt: String,
    answer: String,
    busy: Boolean,
    onPromptChange: (String) -> Unit,
    onAsk: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = prompt,
                onValueChange = onPromptChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                decorationBox = { inner ->
                    if (prompt.isEmpty()) Text("描述你想要的表情，如「猫猫崩溃」", fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    inner()
                }
            )
            Spacer(Modifier.width(8.dp))
            Text(if (busy) "查找中" else "查找", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp,
                modifier = Modifier.clickable(enabled = !busy && prompt.isNotBlank(), onClick = onAsk))
        }
        if (answer.isNotBlank()) {
            Text(answer, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}

/** 简单文本输入对话框（创建/重命名表情包） */
@Composable
fun TextInputDialog(
    title: String,
    hint: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf("") }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(20.dp)
        ) {
            Text(title, fontSize = 16.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(12.dp),
                decorationBox = { inner ->
                    if (text.isEmpty()) Text(hint, fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                    inner()
                }
            )
            Spacer(Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
                Spacer(Modifier.width(12.dp))
                Text("确定", color = MaterialTheme.colorScheme.primary, fontSize = 14.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    modifier = Modifier.clickable { onConfirm(text) }.padding(8.dp))
            }
        }
    }
}
