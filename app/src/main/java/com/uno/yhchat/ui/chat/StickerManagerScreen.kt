// ============================================================
// Uno — StickerManagerScreen.kt
// 表情包管理页（完整页面，非弹窗）：
// · 顶部返回栏 + 标题；创建表情包；我的表情包列表（重命名/删除/移除收藏）；
//   个人表情收藏列表（置顶/删除）。走 StickerRepository，失败只提示。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.stickerImageUrl
import kotlinx.coroutines.launch

@Composable
fun StickerManagerScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repo = remember { UnoApplication.instance.stickerRepository }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val toast: (String) -> Unit = { msg ->
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    var packs by remember { mutableStateOf<List<StickerPackData>>(emptyList()) }
    var expressions by remember { mutableStateOf<List<ExpressionItemData>>(emptyList()) }
    var createName by remember { mutableStateOf("") }
    var editingPack by remember { mutableStateOf<StickerPackData?>(null) }
    var renameText by remember { mutableStateOf("") }
    var showRename by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            packs = repo.listPacks()
            expressions = repo.listExpressions()
        }
    }
    LaunchedEffect(Unit) { reload() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // 顶栏：返回 + 标题
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, "返回",
                    tint = colors.onSurface, modifier = Modifier.size(22.dp)
                )
            }
            Text(
                "表情包管理", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                color = colors.onSurface, modifier = Modifier.padding(start = 6.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                horizontal = 16.dp, vertical = 8.dp
            )
        ) {
            // 创建表情包
            item {
                SectionTitle("创建表情包")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = createName,
                        onValueChange = { createName = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.weight(1f).height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceContainerHigh)
                            .padding(horizontal = 14.dp),
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxSize(), Alignment.CenterStart) {
                                if (createName.isEmpty()) Text(
                                    "输入新表情包名称", fontSize = 14.sp,
                                    color = colors.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                                inner()
                            }
                        }
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.height(44.dp).clip(RoundedCornerShape(12.dp))
                            .background(colors.primary)
                            .clickable {
                                val name = createName.trim()
                                if (name.isEmpty()) return@clickable
                                createName = ""
                                scope.launch {
                                    toast(if (repo.createPack(name) != null) "已创建" else "创建失败")
                                    reload()
                                }
                            }
                            .padding(horizontal = 18.dp),
                        Alignment.Center
                    ) {
                        Text("创建", color = colors.onPrimary, fontSize = 14.sp,
                            fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            // 我的表情包
            item { SectionTitle("我的表情包 · ${packs.size}") }
            if (packs.isEmpty()) {
                item {
                    EmptyHint("还没有收藏的表情包，去表情市场逛逛吧")
                    Spacer(Modifier.height(20.dp))
                }
            } else {
                items(packs, key = { "pack-${it.id}" }) { pack ->
                    PackRow(
                        pack = pack,
                        onRename = {
                            editingPack = pack
                            renameText = pack.name
                            showRename = true
                        },
                        onDelete = {
                            scope.launch {
                                toast(if (repo.deletePack(pack.id)) "已删除表情包" else "删除失败：仅创建者可删除")
                                reload()
                            }
                        },
                        onRemoveFavorite = {
                            scope.launch {
                                toast(if (repo.removePack(pack.id)) "已移除收藏" else "移除失败")
                                reload()
                            }
                        }
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f), thickness = 0.5.dp)
                }
            }

            // 个人表情收藏
            item {
                Spacer(Modifier.height(20.dp))
                SectionTitle("我的表情收藏 · ${expressions.size}")
            }
            if (expressions.isEmpty()) {
                item { EmptyHint("还没有收藏表情，长按聊天里的图片可添加") }
            } else {
                items(expressions, key = { "expr-${it.id}" }) { expr ->
                    ExpressionRow(
                        expr = expr,
                        onTop = {
                            scope.launch {
                                toast(if (repo.toppingExpression(expr.id)) "已置顶" else "置顶失败")
                                reload()
                            }
                        },
                        onDelete = {
                            scope.launch {
                                toast(if (repo.deleteExpression(expr.id)) "已删除" else "删除失败")
                                reload()
                            }
                        }
                    )
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f), thickness = 0.5.dp)
                }
            }
        }
    }

    if (showRename && editingPack != null) {
        RenameDialog(
            name = renameText,
            onNameChange = { renameText = it },
            onConfirm = {
                showRename = false
                val pack = editingPack
                editingPack = null
                if (pack != null && renameText.isNotBlank()) {
                    scope.launch {
                        toast(if (repo.renamePack(pack.id, renameText.trim())) "已重命名" else "仅创建者可重命名")
                        reload()
                    }
                }
            },
            onDismiss = { showRename = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun EmptyHint(text: String) {
    Box(Modifier.fillMaxWidth().height(72.dp), Alignment.Center) {
        Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PackRow(
    pack: StickerPackData,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onRemoveFavorite: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val preview = pack.stickerItems.firstOrNull { it.delFlag == 0 }?.url?.let { stickerImageUrl(it) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (preview != null) {
            AsyncImage(
                model = preview, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerLowest)
            )
        } else {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(colors.primaryContainer),
                Alignment.Center
            ) {
                Text(pack.name.take(1).ifBlank { "包" }, color = colors.onPrimaryContainer,
                    fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(pack.name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${pack.stickerItems.size} 个表情 · ${pack.userCount} 人使用",
                fontSize = 11.sp, color = colors.onSurfaceVariant)
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Text("重命名", fontSize = 12.sp, color = colors.primary,
                    modifier = Modifier.clickable(onClick = onRename))
                Spacer(Modifier.width(14.dp))
                Text("删除", fontSize = 12.sp, color = colors.error,
                    modifier = Modifier.clickable(onClick = onDelete))
                Spacer(Modifier.width(14.dp))
                Text("移除收藏", fontSize = 12.sp, color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onRemoveFavorite))
            }
        }
    }
}

@Composable
private fun ExpressionRow(
    expr: ExpressionItemData,
    onTop: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val url = stickerImageUrl(expr.url.ifBlank { expr.urlOriginal })
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (url != null) {
            AsyncImage(
                model = url, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerLowest)
            )
        } else {
            Box(Modifier.size(48.dp), Alignment.Center) { Text("🖼") }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("表情 #${expr.id}", fontSize = 14.sp)
            Text("来自 ${expr.createBy}", fontSize = 11.sp, color = colors.onSurfaceVariant)
            Row(modifier = Modifier.padding(top = 6.dp)) {
                Text("置顶", fontSize = 12.sp, color = colors.primary,
                    modifier = Modifier.clickable(onClick = onTop))
                Spacer(Modifier.width(14.dp))
                Text("删除", fontSize = 12.sp, color = colors.error,
                    modifier = Modifier.clickable(onClick = onDelete))
            }
        }
    }
}

@Composable
private fun RenameDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainerHigh).padding(20.dp)
        ) {
            Text("重命名表情包", fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                color = colors.onSurface)
            Spacer(Modifier.height(14.dp))
            BasicTextField(
                value = name, onValueChange = onNameChange, singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerHigh).padding(horizontal = 12.dp),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize(), Alignment.CenterStart) { inner() }
                }
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.End) {
                Text("取消", fontSize = 14.sp, color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp))
                Spacer(Modifier.width(12.dp))
                Text("确定", fontSize = 14.sp, color = colors.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onConfirm).padding(8.dp))
            }
        }
    }
}
