// ============================================================
// Uno — ChatBackgroundScreen.kt
// 聊天背景设置：列表（当前/全局/其他）+ 右上角上传 + 删除。
// chatId="all" 表示全局背景；特定会话背景优先级更高。
// ============================================================
package com.uno.yhchat.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.uno.yhchat.data.model.ChatBackground
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatBackgroundScreen(
    chatId: String,
    chatName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val viewModel: ChatBackgroundViewModel = viewModel()
    val state by viewModel.uiState.collectAsState()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> if (uri != null) viewModel.uploadAndSet(context, uri, chatId) }

    LaunchedEffect(Unit) { viewModel.loadBackgrounds() }
    LaunchedEffect(state.toast) {
        state.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    var deleteTarget by remember { mutableStateOf<ChatBackground?>(null) }

    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = colors.onBackground,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "聊天背景",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onBackground
                    )
                    Text(
                        text = if (chatId == "all") "全局背景" else chatName,
                        fontSize = 12.sp,
                        color = colors.onSurfaceVariant
                    )
                }
                IconButton(onClick = { picker.launch("image/*") }) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "上传背景",
                        tint = colors.onBackground
                    )
                }
            }

            if (state.isLoading && state.backgrounds.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    MorphLoadingIndicator(color = colors.primary, modifier = Modifier.size(36.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(16.dp)
                ) {
                    val current = state.backgrounds.find { it.chatId == chatId }
                    val global = state.backgrounds.find { it.chatId == "all" }
                    val others = state.backgrounds.filter { it.chatId != chatId && it.chatId != "all" }

                    if (current != null) {
                        item {
                            SectionTitle("当前背景")
                            BackgroundCard(current) { deleteTarget = it }
                        }
                    }
                    if (global != null && chatId != "all") {
                        item {
                            SectionTitle("全局背景")
                            BackgroundCard(global) { deleteTarget = it }
                        }
                    }
                    if (others.isNotEmpty()) {
                        item { SectionTitle("其他聊天背景") }
                        items(others, key = { it.id }) { bg ->
                            BackgroundCard(bg) { deleteTarget = it }
                        }
                    }
                    if (current == null && global == null && others.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 80.dp), Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("暂无背景", color = colors.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "点击右上角上传一张图片作为背景",
                                        fontSize = 12.sp,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isUploading) {
            LinearProgressIndicator(
                color = colors.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
            )
        }
    }

    deleteTarget?.let { bg ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除背景") },
            text = { Text("确定删除这个聊天背景吗？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteBackground(bg.chatId)
                    deleteTarget = null
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun BackgroundCard(bg: ChatBackground, onDelete: (ChatBackground) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = bg.imgUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceContainerHighest)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (bg.chatId == "all") "全部聊天" else bg.chatId,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatTime(bg.createTime),
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            IconButton(onClick = { onDelete(bg) }) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = colors.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return ""
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    } catch (e: Exception) {
        ""
    }
}
