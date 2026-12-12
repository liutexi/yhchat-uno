// ============================================================
// Uno — SettingsScreen.kt
// 「设置」页：外观 / 存储 / 关于，分组卡片式，与「我的」同一套 M3E 版式。
// 只放真的能生效的项，未实现的统一标「开发中」，不做假开关。
// ============================================================
package com.uno.yhchat.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.imageLoader
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.WebSocketManager
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val PROJECT_URL = "https://github.com/liutexi/yhchat-uno"

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imageLoader = remember { context.imageLoader }
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val themeMode by settings.themeModeFlow.collectAsState(initial = ThemeMode.DARK)
    val wsEnabled by settings.wsEnabledFlow.collectAsState(initial = true)
    val iconColor by settings.iconColorFlow.collectAsState(initial = IconSwitcher.SYSTEM)
    val bubbleStyle by settings.bubbleStyleFlow.collectAsState(initial = BubbleStyle.UNO)
    val chatBgPath by settings.chatBackgroundPathFlow.collectAsState(initial = "")
    // 连接状态直接读单例的 StateFlow，开关一改这里立刻能看到「正在连接 / 已连接」
    val wsState by WebSocketManager.getInstance().state.collectAsState()
    var showThemeDialog by remember { mutableStateOf(false) }
    var showIconDialog by remember { mutableStateOf(false) }
    var showBubbleDialog by remember { mutableStateOf(false) }
    var showBgDialog by remember { mutableStateOf(false) }

    // 选聊天背景图：复制到 App 内部固定文件，避免相册原图被删后失效
    val bgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val dest = File(context.filesDir, "chat_bg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        } ?: return@withContext false
                        true
                    } catch (e: Exception) {
                        false
                    }
                }
                if (ok) {
                    settings.setChatBackgroundPath(File(context.filesDir, "chat_bg").absolutePath)
                    Toast.makeText(context, "聊天背景已更新", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "设置背景失败", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // ---------- 顶栏 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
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
            Spacer(Modifier.size(4.dp))
            Text(
                text = "设置",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            SectionLabel("外观")
            GroupCard {
                SettingRow(
                    title = "主题",
                    value = themeModeLabel(themeMode),
                    onClick = { showThemeDialog = true }
                )
                RowSeparator()
                SettingRow(
                    title = "气泡风格",
                    value = bubbleStyleLabel(bubbleStyle),
                    onClick = { showBubbleDialog = true }
                )
                RowSeparator()
                SettingRow(
                    title = "图标配色",
                    value = iconColorLabel(iconColor),
                    onClick = { showIconDialog = true }
                )
                RowSeparator()
                SettingRow(
                    title = "聊天背景",
                    value = if (chatBgPath.isNotEmpty()) "已自定义" else "默认",
                    onClick = { showBgDialog = true }
                )
                RowSeparator()
                SettingRow(title = "字体大小", value = "跟随系统")
            }

            SectionLabel("消息")
            GroupCard {
                SwitchRow(
                    title = "实时消息",
                    description = wsStatusText(wsEnabled, wsState),
                    checked = wsEnabled,
                    onCheckedChange = { enabled ->
                        scope.launch { settings.setWsEnabled(enabled) }
                    }
                )
            }

            SectionLabel("存储")
            GroupCard {
                SettingRow(
                    title = "清除图片缓存",
                    onClick = {
                        imageLoader.memoryCache?.clear()
                        scope.launch {
                            imageLoader.diskCache?.clear()
                            Toast.makeText(context, "已清除图片缓存", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            SectionLabel("关于")
            GroupCard {
                SettingRow(title = "版本", value = BuildConfig.VERSION_NAME)
                RowSeparator()
                SettingRow(
                    title = "项目主页",
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(PROJECT_URL))
                            )
                        }
                    }
                )
                RowSeparator()
                SettingRow(title = "消息通知", value = "开发中")
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("主题") },
            text = {
                Column {
                    ThemeOption(
                        label = "跟随系统",
                        selected = themeMode == ThemeMode.SYSTEM,
                        onSelect = {
                            showThemeDialog = false
                            scope.launch { settings.setThemeMode(ThemeMode.SYSTEM) }
                        }
                    )
                    ThemeOption(
                        label = "浅色",
                        selected = themeMode == ThemeMode.LIGHT,
                        onSelect = {
                            showThemeDialog = false
                            scope.launch { settings.setThemeMode(ThemeMode.LIGHT) }
                        }
                    )
                    ThemeOption(
                        label = "深色",
                        selected = themeMode == ThemeMode.DARK,
                        onSelect = {
                            showThemeDialog = false
                            scope.launch { settings.setThemeMode(ThemeMode.DARK) }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("取消") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    if (showBubbleDialog) {
        AlertDialog(
            onDismissRequest = { showBubbleDialog = false },
            title = { Text("气泡风格") },
            text = {
                Column {
                    Text(
                        text = "切换后进入任意会话即可看到效果。经典为圆润大圆角 + 悬浮头像；Uno 原创为单侧收角卡片 + 三角尾巴 + 行内头像。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    BubbleStyleOption(
                        label = "Uno 原创",
                        description = "单侧收角卡片 · 三角尾巴 · 行内头像",
                        selected = bubbleStyle == BubbleStyle.UNO,
                        onSelect = {
                            showBubbleDialog = false
                            scope.launch { settings.setBubbleStyle(BubbleStyle.UNO) }
                        }
                    )
                    BubbleStyleOption(
                        label = "经典",
                        description = "大圆角 · 粘连 · 小尾巴（Murexide 风格）",
                        selected = bubbleStyle == BubbleStyle.CLASSIC,
                        onSelect = {
                            showBubbleDialog = false
                            scope.launch { settings.setBubbleStyle(BubbleStyle.CLASSIC) }
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showBubbleDialog = false }) { Text("取消") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    if (showIconDialog) {
        AlertDialog(
            onDismissRequest = { showIconDialog = false },
            title = { Text("图标配色") },
            text = {
                // 必须用一个 Column 包住说明文字和选项列表——AlertDialog 的 text 插槽
                // 里并列多个 composable 会互相重叠（截图中文字叠在一起就是这个原因）
                Column {
                    Text(
                        text = "「跟随系统」会随壁纸取色（需系统开启主题图标）；其余为固定配色。切换后桌面图标会短暂刷新。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    ICON_COLORS.forEach { (key, label, argb) ->
                        IconColorOption(
                            label = label,
                            argb = argb,
                            selected = iconColor == key,
                            onSelect = {
                                showIconDialog = false
                                IconSwitcher.switch(context, key)
                                scope.launch { settings.setIconColor(key) }
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showIconDialog = false }) { Text("取消") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }

    if (showBgDialog) {
        AlertDialog(
            onDismissRequest = { showBgDialog = false },
            title = { Text("聊天背景") },
            text = {
                Column {
                    if (chatBgPath.isNotEmpty()) {
                        AsyncImage(
                            model = File(chatBgPath),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        text = "选一张图片作为所有聊天的背景，图片会保存到本机。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showBgDialog = false
                    bgPicker.launch("image/*")
                }) { Text("选择图片") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBgDialog = false
                    scope.launch { settings.setChatBackgroundPath("") }
                }) { Text("恢复默认") }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

/** 图标配色候选项：key、名称、色值（ARGB 长整型）。system 用主色紫表示。 */
private val ICON_COLORS = listOf(
    Triple(IconSwitcher.SYSTEM, "跟随系统（动态取色）", 0xFF6750A4.toInt()),
    Triple(IconSwitcher.BLUE, "蓝色", 0xFF3B6EA8.toInt()),
    Triple(IconSwitcher.CYAN, "青色", 0xFF007B83.toInt()),
    Triple(IconSwitcher.GREEN, "绿色", 0xFF4A7C3F.toInt()),
    Triple(IconSwitcher.ORANGE, "橙色", 0xFFB2651A.toInt()),
    Triple(IconSwitcher.RED, "红色", 0xFFB3261E.toInt())
)

private fun iconColorLabel(key: String): String = when (key) {
    IconSwitcher.BLUE -> "蓝色"
    IconSwitcher.CYAN -> "青色"
    IconSwitcher.GREEN -> "绿色"
    IconSwitcher.ORANGE -> "橙色"
    IconSwitcher.RED -> "红色"
    else -> "跟随系统"
}

@Composable
private fun IconColorOption(
    label: String,
    argb: Int,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(10.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(androidx.compose.ui.graphics.Color(argb), androidx.compose.foundation.shape.CircleShape)
                .then(
                    if (selected) Modifier.border(
                        2.dp,
                        colors.primary,
                        androidx.compose.foundation.shape.CircleShape
                    ) else Modifier
                )
        )
        Spacer(Modifier.size(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface
        )
    }
}

@Composable
private fun ThemeOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun themeModeLabel(mode: String): String = when (mode) {
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.SYSTEM -> "跟随系统"
    else -> "深色"
}

private fun bubbleStyleLabel(style: String): String = when (style) {
    BubbleStyle.CLASSIC -> "经典"
    else -> "Uno 原创"
}

@Composable
private fun BubbleStyleOption(
    label: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Spacer(Modifier.size(10.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 开关下面那行小字：把连接状态说清楚，不做「假开关」 */
private fun wsStatusText(enabled: Boolean, state: WebSocketManager.WsState): String = when {
    !enabled -> "已关闭，只在下拉刷新时更新"
    state is WebSocketManager.WsState.Connected -> "已连接，新消息会自动推送"
    state is WebSocketManager.WsState.Connecting -> "正在连接…"
    state is WebSocketManager.WsState.Failed -> "未连接（${state.reason}）"
    else -> "未连接"
}

@Composable
private fun SwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onBackground
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.size(12.dp))
        Switch(
            checked = checked,
            // 点击整行已经处理，Switch 只做视觉，避免一次点击触发两次
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.outline,
                uncheckedTrackColor = colors.surfaceContainerHighest,
                uncheckedBorderColor = colors.outlineVariant
            )
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 6.dp)
    )
}

/** 分组卡片：圆角 24dp 的 surfaceContainerLow，与「我的」页保持一致 */
@Composable
private fun GroupCard(content: @Composable () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun SettingRow(
    title: String,
    value: String = "",
    onClick: (() -> Unit)? = null,
    titleColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onBackground
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = titleColor
        )
        Spacer(Modifier.weight(1f))
        if (value.isNotEmpty()) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Spacer(Modifier.size(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RowSeparator() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        modifier = Modifier.padding(start = 18.dp)
    )
}
