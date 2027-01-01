// ============================================================
// Uno — ChatBackgroundScreen.kt
// 聊天背景设置：列表（当前/全局/其他）+ 右上角上传 + 删除。
// chatId="all" 表示全局背景；特定会话背景优先级更高。
// ============================================================
package com.uno.yhchat.ui.settings
import com.uno.yhchat.ui.common.UnoConfirmDialog
import com.uno.yhchat.ui.common.UnoBarBackButton
import com.uno.yhchat.ui.common.UnoToast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_OPACITY
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_BLUR
import com.uno.yhchat.ui.theme.MAX_CHAT_BACKGROUND_BLUR_DP
import com.uno.yhchat.ui.common.AppLoadingIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatBackground
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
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
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val coroutineScope = rememberCoroutineScope()
    val scope by settings.backgroundScopeFlow.collectAsState(initial = "chats")
    val opacity by settings.chatBackgroundOpacityFlow.collectAsState(initial = DEFAULT_CHAT_BACKGROUND_OPACITY)
    val blur by settings.chatBackgroundBlurFlow.collectAsState(initial = DEFAULT_CHAT_BACKGROUND_BLUR)
    var selectedScope by remember(scope) { mutableStateOf(scope) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) viewModel.uploadAndSet(context, uri, chatId, selectedScope)
    }

    LaunchedEffect(Unit) { viewModel.loadBackgrounds() }
    LaunchedEffect(state.toast) {
        state.toast?.let {
            UnoToast.show(it)
            viewModel.consumeToast()
        }
    }

    var deleteTarget by remember { mutableStateOf<ChatBackground?>(null) }

    Box(modifier = modifier.fillMaxSize().background(pageBackgroundColor())) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                // 避开状态栏 / 手势区，标题不再被灵动岛与状态图标压住
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            // 顶栏
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = 4.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnoBarBackButton(onBack = onBack, navId = "uno.chat.background.back")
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

            // 应用范围选择：仅聊天页 / 所有页面（会话列表、社区等）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.surfaceContainerHigh)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val options = listOf("chats" to "仅聊天页", "all" to "所有页面")
                options.forEach { (key, label) ->
                    val selected = selectedScope == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) colors.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable {
                                selectedScope = key
                                viewModel.setScope(key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = if (selectedScope == "all") "上传后背景将应用到会话列表、社区、通讯录等所有页面"
                else "上传后背景仅在聊天消息页显示",
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )

            // 背景通透度：0% 隐藏背景，100% 清晰显示；全局作用于聊天页、全局页面与设置预览
            MxSliderRow(
                title = "背景通透度",
                value = opacity,
                valueRange = 0f..1f,
                steps = 9,
                valueLabel = "${(opacity * 100).roundToInt()}%",
                description = "数值越高，聊天背景越清晰；0% 隐藏背景",
                isTop = true,
                isBottom = false,
                onValueChange = { coroutineScope.launch { settings.setChatBackgroundOpacity(it) } }
            )
            // 背景模糊度：0~40 dp，与 Murexide 一致；作用于所有页面与预览
            MxSliderRow(
                title = "背景模糊度",
                value = blur,
                valueRange = 0f..MAX_CHAT_BACKGROUND_BLUR_DP,
                steps = 39,
                valueLabel = if (blur <= 0f) "关闭" else "${blur.roundToInt()} dp",
                description = "数值越高，背景越柔焦；0 关闭模糊",
                isTop = false,
                isBottom = true,
                onValueChange = { coroutineScope.launch { settings.setChatBackgroundBlur(it) } }
            )

            if (state.isLoading && state.backgrounds.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(36.dp))
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val current = state.backgrounds.find { it.chatId == chatId }
                    val global = state.backgrounds.find { it.chatId == "all" }
                    val others = state.backgrounds.filter { it.chatId != chatId && it.chatId != "all" }

                    if (current != null) {
                        item {
                            SectionTitle("当前背景")
                            BackgroundCard(current, isCurrent = true) { deleteTarget = it }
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

    UnoConfirmDialog(
        visible = deleteTarget != null,
        onDismiss = { deleteTarget = null },
        title = "删除背景",
        message = "确定删除这个聊天背景吗？",
        confirmLabel = "删除",
        onConfirm = { deleteTarget?.let { viewModel.deleteBackground(it.chatId) } },
        destructive = true
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun BackgroundCard(
    bg: ChatBackground,
    isCurrent: Boolean = false,
    onDelete: (ChatBackground) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = resolveBackgroundUrl(bg.imgUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceContainerHighest)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (bg.chatId == "all") "全部聊天" else bg.chatId,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        if (isCurrent) append("使用中 · ")
                        append(formatTime(bg.createTime))
                    },
                    fontSize = 12.sp,
                    color = if (isCurrent) colors.primary else colors.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onDelete(bg) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainerHighest)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = colors.error.copy(alpha = 0.8f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun formatTime(value: Long): String {
    if (value <= 0) return ""
    // 后端 createTime 是秒级时间戳（约 1.7e9）；早先误当毫秒解析成 1970 年。
    // 小于 1e12 的一律视为秒，补成毫秒再格式化。
    val ms = if (value < 1_000_000_000_000L) value * 1000L else value
    return try {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(ms))
    } catch (e: Exception) {
        ""
    }
}
