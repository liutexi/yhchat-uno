// ============================================================
// Uno — ExpressionPicker.kt
// 云湖内联表情选择面板：底部弹层，网格展示 assets/fengtwemoji 里的表情，
// 点击后把 [.表情名] 追加到输入框（不关闭面板，可连续点选）。
// 支持搜索、最近使用、退格、发送，参考主流 IM 的表情面板交互。
// ============================================================
package com.uno.yhchat.ui.chat

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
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
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import kotlinx.coroutines.launch

private data class ExpressionItem(val code: String, val fileName: String)

/**
 * 表情选择面板（真实 IM 体验）：
 * - 点表情只追加、不关闭，可连续选择；
 * - 顶部搜索框实时过滤；
 * - 「最近使用」分组置顶（持久化）；
 * - 底部提供退格 / 发送，输入框有内容时发送键高亮。
 *
 * @param onPick 选中的表情代码，形如 [.笑哭]
 */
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
    // 主分页：内联表情 / 云湖表情 / 表情市场
    var mainTab by remember { mutableStateOf(0) }

    val context = LocalContext.current
    val dataStore = remember { UnoApplication.instance.settingsDataStore }
    val scope = rememberCoroutineScope()

    val allItems = remember(context) {
        runCatching {
            context.assets.list("fengtwemoji")
                ?.filter { it.endsWith(".svg", ignoreCase = true) }
                ?.map { file ->
                    ExpressionItem(
                        code = normalizeExpression(file.removeSuffix(".svg")),
                        fileName = file
                    )
                }
                ?.sortedBy { it.code }
        }.getOrDefault(emptyList()) ?: emptyList()
    }

    var query by remember { mutableStateOf("") }
    val recentCodes by rememberRecentExpressions()

    val filtered = remember(allItems, query) {
        val q = query.trim()
        if (q.isEmpty()) allItems
        else allItems.filter { it.code.contains(q, ignoreCase = true) }
    }
    val recentItems = remember(allItems, recentCodes) {
        val byCode = allItems.associateBy { it.code }
        recentCodes.mapNotNull { byCode[it] }
    }

    // Material 3 Expressive：面板从底部弹簧升起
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
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onDismiss),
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
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 拖拽指示条
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // 主分页：内联表情 / 云湖表情 / 表情市场
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    val tabs = listOf("表情", "云湖", "市场")
                    tabs.forEachIndexed { index, label ->
                        val selected = mainTab == index
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold
                            else androidx.compose.ui.text.font.FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clickable { mainTab = index }
                        )
                    }
                }

                if (mainTab == 1) {
                    StickerCloudTab(sendSticker = onSendSticker, toast = onToast)
                } else if (mainTab == 2) {
                    StickerMarketTab(sendSticker = onSendSticker, toast = onToast)
                } else {
                // 搜索框
                ExpressionSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    onClear = {
                        if (query.isNotEmpty()) query = "" else onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                )

                val colors = MaterialTheme.colorScheme

                // 最近使用 + 全部分区（搜索时只显示结果）
                AnimatedVisibility(
                    visible = query.isBlank() && recentItems.isNotEmpty(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SectionHeader(
                            title = "最近使用",
                            actionText = "清空",
                            onAction = { scope.launch { dataStore.clearRecentExpressions() } }
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            recentItems.forEach { item ->
                                ExpressionCell(
                                    item = item,
                                    showLabel = false,
                                    onClick = {
                                        onPick(item.code)
                                        scope.launch { dataStore.addRecentExpression(item.code) }
                                    }
                                )
                            }
                        }
                    }
                }

                SectionHeader(
                    title = if (query.isBlank()) "全部表情" else "搜索结果 · ${filtered.size}",
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                )

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 60.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(232.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { it.fileName }) { item ->
                        ExpressionCell(
                            item = item,
                            showLabel = true,
                            onClick = {
                                onPick(item.code)
                                scope.launch { dataStore.addRecentExpression(item.code) }
                            }
                        )
                    }
                }

                // 底部工具条：退格 + 发送（输入有内容时发送键高亮）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceContainerHigh)
                            .clickable(onClick = onBackspace),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "退格",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (hasInput) colors.primary else colors.surfaceContainerHigh)
                            .clickable(enabled = hasInput, onClick = onSend)
                            .padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "发送",
                                tint = if (hasInput) colors.onPrimary else colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "发送",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (hasInput) colors.onPrimary else colors.onSurfaceVariant
                            )
                        }
                    }
                }
                } // end else (本地表情)
            }
        }
    }
}

@Composable
private fun rememberRecentExpressions(): State<List<String>> =
    UnoApplication.instance.settingsDataStore.recentExpressionsFlow
        .collectAsState(initial = emptyList())

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
                modifier = Modifier.clickable(onClick = onAction)
            )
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
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = "搜索表情",
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = "搜索表情名称",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                inner()
            }
        )
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "清除搜索",
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(onClick = onClear)
            )
        }
    }
}

@Composable
private fun ExpressionCell(
    item: ExpressionItem,
    showLabel: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val model = remember(context, item.fileName) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/fengtwemoji/${Uri.encode(item.fileName)}")
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(true)
            .build()
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AsyncImage(
            model = model,
            contentDescription = item.code,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(38.dp)
        )
        if (showLabel) {
            Text(
                text = item.code,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}