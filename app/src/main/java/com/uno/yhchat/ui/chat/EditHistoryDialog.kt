// ============================================================
// Uno — EditHistoryDialog.kt
// 编辑历史弹窗（MD3e 风格）：
// · squircle 大圆角容器，克制淡入 + 8dp 上移，无缩放回弹。
// · 顶部图标 + 标题 + 版本数 + 关闭；时间线式版本卡片。
// · 每条历史标注「编辑前的消息类型」并按类型还原内容：
//   文本（含表情/链接）、图片缩略图、表情、其它类型占位。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.avatarImageUrl
import com.uno.yhchat.ui.common.squircleShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 云湖 ContentType —— 仅列出需要在编辑历史里区分展示的类型 */
private object EHType {
    const val TEXT = 1
    const val IMAGE = 2
    const val MARKDOWN = 3
    const val FILE = 4
    const val FORM = 5
    const val POST = 6
    const val EXPRESSION = 7
    const val HTML = 8
    const val TIP = 9
    const val VIDEO = 10
    const val AUDIO = 11
    const val LIVE_VIDEO = 12
    const val LIVE_AUDIO = 13
    const val A2UI = 14
}

/** 编辑前消息的中文类型名 */
private fun ehTypeLabel(type: Int): String = when (type) {
    EHType.TEXT -> "文本"
    EHType.IMAGE -> "图片"
    EHType.MARKDOWN -> "Markdown"
    EHType.FILE -> "文件"
    EHType.FORM -> "表单"
    EHType.POST -> "帖子"
    EHType.EXPRESSION -> "表情"
    EHType.HTML -> "网页"
    EHType.TIP -> "提示"
    EHType.VIDEO -> "视频"
    EHType.AUDIO -> "语音"
    EHType.LIVE_VIDEO -> "直播"
    EHType.LIVE_AUDIO -> "语音直播"
    EHType.A2UI -> "卡片"
    else -> "未知类型"
}

/**
 * 编辑历史弹窗。
 *
 * @param entries 编辑历史条目（编辑前的消息快照）
 * @param loading 是否正在加载
 * @param onDismiss 关闭回调
 * @param onImageClick 点击编辑前图片时看大图
 * @param onButtonClick 点击编辑前消息自带的按钮（打开链接/复制/上报）
 */
@Composable
fun EditHistoryDialog(
    entries: List<EditHistoryEntry>,
    loading: Boolean,
    onDismiss: () -> Unit,
    onImageClick: (String) -> Unit = {},
    onButtonClick: (MessageButton) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionConfig.current

    // 克制进场：淡入 + 8dp 上移，无缩放回弹（与全局动效语汇一致）
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = Motion.spring(motion),
        label = "edit-history-entry"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = squircleShape(28.dp),
                color = colors.surfaceContainerHigh,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .wrapContentHeight()
                    .graphicsLayer {
                        alpha = progress
                        translationY = (1f - progress) * 8.dp.toPx()
                    }
            ) {
                Column {
                    EditHistoryHeader(count = entries.size, onClose = onDismiss)

                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.5f),
                        thickness = 0.5.dp
                    )

                    when {
                        loading -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            MorphLoadingIndicator(
                                color = colors.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        entries.isEmpty() -> EmptyHistoryHint()

                        else -> Column(
                            modifier = Modifier
                                .heightIn(max = 460.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            entries.forEachIndexed { index, entry ->
                                EditHistoryItem(
                                    version = index + 1,
                                    entry = entry,
                                    isLast = index == entries.lastIndex,
                                    onImageClick = onImageClick,
                                    onButtonClick = onButtonClick
                                )
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp)
                    ) {
                        Text("关闭")
                    }
                }
            }
        }
    }
}

@Composable
private fun EditHistoryHeader(count: Int, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 18.dp, end = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(squircleShape(13.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "编辑历史",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                ),
                color = colors.onSurface
            )
            Text(
                text = if (count > 0) "共 $count 个历史版本" else "该消息暂无历史版本",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "关闭",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyHistoryHint() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "暂无编辑历史",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 单个版本条目：左侧时间线徽章 + 右侧内容卡片 */
@Composable
private fun EditHistoryItem(
    version: Int,
    entry: EditHistoryEntry,
    isLast: Boolean,
    onImageClick: (String) -> Unit,
    onButtonClick: (MessageButton) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth()) {
        // 时间线轨道：版本圆点 + 下方连接线
        Column(
            modifier = Modifier.width(30.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.primary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$version",
                    color = colors.onPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(28.dp)
                        .background(colors.primary.copy(alpha = 0.3f))
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        // 内容卡片
        Surface(
            shape = squircleShape(16.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 12.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "第 $version 版",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        ),
                        color = colors.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    // 编辑前消息类型标签 —— 核心：能看出这一版编辑前是什么类型
                    Surface(
                        shape = squircleShape(7.dp),
                        color = colors.secondaryContainer
                    ) {
                        Text(
                            text = ehTypeLabel(entry.contentType),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = colors.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatHistoryTime(entry.timeMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = colors.onSurfaceVariant
                    )
                }

                Spacer(Modifier.height(8.dp))

                EditHistoryContent(
                    entry = entry,
                    onImageClick = onImageClick,
                    onButtonClick = onButtonClick
                )
            }
        }
    }
}

/** 按编辑前的消息类型还原内容 + 展示该版本自带的按钮 */
@Composable
private fun EditHistoryContent(
    entry: EditHistoryEntry,
    onImageClick: (String) -> Unit,
    onButtonClick: (MessageButton) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column {
    when {
        // 图片：显示缩略图，点击看大图
        entry.contentType == EHType.IMAGE && entry.imageUrl.isNotBlank() -> {
            val url = remember(entry.imageUrl) { avatarImageUrl(entry.imageUrl, sizePx = 480) }
            if (url != null) {
                AsyncImage(
                    model = url,
                    contentDescription = "编辑前的图片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .heightIn(max = 200.dp)
                        .clip(squircleShape(12.dp))
                        .clickable { onImageClick(entry.imageUrl) }
                )
            } else {
                Text("[图片]", color = colors.onSurface, fontSize = 14.sp)
            }
        }

        // 表情：文本为空但有表情 ID 时给出可读占位
        entry.contentType == EHType.EXPRESSION &&
                entry.text.isBlank() && entry.expressionId.isNotBlank() -> {
            Text(
                text = "[表情] ${entry.expressionId}",
                color = colors.onSurface,
                fontSize = 14.sp
            )
        }

        // 文本类（文本 / Markdown / 提示 / 表情带文本等）：复用表情与链接渲染
        entry.text.isNotBlank() -> {
            val (annotated, inline) = rememberMessageAnnotatedString(
                text = entry.text,
                linkColor = colors.primary
            )
            BasicText(
                text = annotated,
                inlineContent = inline,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = colors.onSurface
                )
            )
        }

        // 其它类型（文件 / 视频 / 语音等）：只给类型占位，避免空白
        else -> {
            Text(
                text = "[${ehTypeLabel(entry.contentType)}]",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant
                )
            )
        }
    }

    // 编辑前消息自带的按钮：点击可打开链接/复制/上报（用原消息信息发请求）
    if (entry.buttons.isNotEmpty()) {
        MessageButtonGroup(
            rows = entry.buttons,
            contentColor = colors.onSurface,
            accentColor = colors.primary,
            onButtonClick = onButtonClick
        )
    }
    }
}

private fun formatHistoryTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(timestampMs))
}
