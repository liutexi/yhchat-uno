// ============================================================
// Uno — FileAndBotBubbles.kt
// 文件类型消息（contentType=4）与机器人指令 / A2UI 消息（contentType=5/14）的渲染。
// 文件气泡：MD3e/Mochi 风格文件卡片（扩展名徽章 + 文件名/大小 + 底部操作条 + 下载进度）；
// APK 下载前弹出「安全风险提示」，确认后由 OkHttp 直下到公共下载目录。
// ============================================================
package com.uno.yhchat.ui.chat
import com.uno.yhchat.ui.common.UnoMochiDialog
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.network.UnoFileDownloader
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole



/** 文件消息下载状态：驱动卡片底部操作条与进度显示 */
internal sealed interface FileDownloadState {
    data object Idle : FileDownloadState
    data class Downloading(val label: String, val fraction: Float = -1f) : FileDownloadState
    data class Done(val uri: Uri) : FileDownloadState
    data class Failed(val reason: String) : FileDownloadState
}

/** 文件消息气泡：MD3e/Mochi 风格文件卡片，整卡可点，含下载进度与已下载打开态 */
@Composable
internal fun FileBubble(
    message: ChatMessage,
    contentColor: Color,
    accentColor: Color,
    state: FileDownloadState = FileDownloadState.Idle,
    onDownloadClick: () -> Unit,
    onOpenClick: (Uri) -> Unit = {}
) {
    val name = message.content.fileName.ifBlank { "文件" }
    val ext = remember(name) { fileExtensionLabel(name) }
    val sizeText = remember(message.content.fileSize) {
        formatFileSize(message.content.fileSize)
    }
    val outline = contentColor.copy(alpha = 0.14f)
    val badgeBg = accentColor.copy(alpha = 0.16f)

    Column(
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .widthIn(max = 288.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(contentColor.copy(alpha = 0.08f))
            .border(0.75.dp, outline, RoundedCornerShape(20.dp))
            .clickable(enabled = state !is FileDownloadState.Downloading) {
                when (state) {
                    is FileDownloadState.Done -> onOpenClick(state.uri)
                    else -> onDownloadClick()
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 扩展名徽章：由气泡强调色派生的柔和容器，深浅色与两种气泡风格都自适应
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = ext,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = accentColor,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp
                    ),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = sizeText.ifBlank { "文件" },
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = contentColor.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }
        HorizontalDivider(thickness = 0.75.dp, color = outline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (actionIcon, actionText, actionColor) = when (state) {
                is FileDownloadState.Downloading -> Triple(
                    Icons.Default.Download,
                    state.label,
                    accentColor
                )
                is FileDownloadState.Done -> Triple(
                    Icons.Default.CheckCircle,
                    "已下载 · 点击打开",
                    accentColor
                )
                is FileDownloadState.Failed -> Triple(
                    Icons.Default.Refresh,
                    "下载失败 · 点击重试",
                    contentColor.copy(alpha = 0.8f)
                )
                FileDownloadState.Idle -> Triple(
                    Icons.Default.Download,
                    "下载文件",
                    accentColor
                )
            }
            Icon(
                actionIcon,
                contentDescription = null,
                tint = actionColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = actionColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (state is FileDownloadState.Downloading && state.fraction >= 0f) {
                Text(
                    text = "${(state.fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                    color = accentColor
                )
            } else if (state is FileDownloadState.Idle) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        if (state is FileDownloadState.Downloading && state.fraction >= 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(outline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(state.fraction.coerceIn(0f, 1f))
                        .height(3.dp)
                        .background(accentColor)
                )
            }
        }
    }
}

/** 下载 APK 前的安全风险提示弹窗 */
@Composable
internal fun FileDownloadWarningDialog(
    fileName: String,
    isApk: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val ext = remember(fileName) { fileExtensionLabel(fileName) }

    UnoMochiDialog(
        visible = true,
        onDismiss = onDismiss,
        title = "安全风险提示",
        actions = persistentListOf(
            MochiDialogAction("取消下载", MochiDialogActionRole.Cancel),
            MochiDialogAction("继续下载", MochiDialogActionRole.Destructive) { onConfirm() }
        ),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isApk) {
                        "您即将下载应用安装包(APK)。请仅从官方或可信渠道下载安装。"
                    } else {
                        "您即将下载文件。请仅从官方或可信渠道下载，注意核对文件来源。"
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
                    color = colors.onSurface
                )
                Text(
                    text = if (isApk) {
                        "来源不明的安装包可能导致隐私泄露、恶意扣费、病毒木马感染或系统损坏。请谨慎下载。"
                    } else {
                        "来源不明的文件可能包含恶意内容，导致隐私泄露或系统损坏。请谨慎下载。"
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
                    color = colors.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerLowest)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(colors.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = colors.primary
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    )
}

/** 下载普通文件到公共 Downloads/Uno 目录，返回已保存文件的 Uri */
internal suspend fun startFileDownload(
    context: Context,
    rawUrl: String,
    fileName: String,
    expectedSize: Long = 0L,
    onProgress: (Float) -> Unit = {}
): Uri? = UnoFileDownloader.downloadWithToast(
    context = context,
    rawUrl = rawUrl,
    fileName = fileName,
    expectedSize = expectedSize,
    onProgress = onProgress
)

private fun fileExtensionLabel(name: String): String {
    val ext = name.substringAfterLast('.', "").trim().uppercase()
    return if (ext.isNotBlank() && ext.length <= 5 && ext.matches(Regex("[A-Z0-9]+"))) ext else "FILE"
}

/** A2UI / 表单机器人指令消息：从 JSON 里尽力提取标题与正文，配合消息按钮渲染 */
@Composable
internal fun BotInstructionBubble(
    raw: String,
    contentColor: Color,
    accentColor: Color
) {
    val text = remember(raw) { extractA2uiText(raw) }
    if (text.isBlank()) {
        Text(
            text = "[机器人指令消息]",
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
            color = contentColor.copy(alpha = 0.7f),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    } else {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

private val a2uiJson = Json { isLenient = true; ignoreUnknownKeys = true }

/** 递归提取 A2UI JSON 里的可读文本（text / title / label / description / value） */
private fun extractA2uiText(raw: String): String {
    if (raw.isBlank()) return ""
    val element = runCatching { a2uiJson.parseToJsonElement(raw) }.getOrNull() ?: return raw.trim()
    val chunks = mutableListOf<String>()
    collectText(element, chunks)
    return chunks.joinToString("\n").trim()
}

private fun collectText(element: JsonElement, out: MutableList<String>) {
    when (element) {
        is JsonObject -> {
            for (key in listOf("text", "title", "label", "description", "content", "value")) {
                val v = element[key]?.jsonPrimitive?.content?.trim()
                if (!v.isNullOrBlank() && v.length < 2000 && !v.startsWith("{")) {
                    out += v
                    break
                }
            }
            if (out.isEmpty() || element.containsKey("components") || element.containsKey("children")) {
                element.values.forEach { collectText(it, out) }
            }
        }
        is JsonArray -> element.forEach { collectText(it, out) }
        else -> Unit
    }
}

private fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    bytes < 1024L * 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    else -> "%.2f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
}

