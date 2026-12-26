// ============================================================
// Uno — FileAndBotBubbles.kt
// 文件类型消息（contentType=4）与机器人指令 / A2UI 消息（contentType=5/14）的渲染。
// 文件气泡：扩展名徽章 + 文件名/大小 + 圆形下载按钮；
// APK 下载前弹出「安全风险提示」，确认后交由系统 DownloadManager 下载。
// ============================================================
package com.uno.yhchat.ui.chat

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.ui.common.fileDisplayUrl
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 文件消息气泡：扩展名徽章 + 文件名/大小 + 圆形下载按钮 */
@Composable
internal fun FileBubble(
    message: ChatMessage,
    contentColor: Color,
    accentColor: Color,
    onDownloadClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val name = message.content.fileName.ifBlank { "文件" }
    val ext = remember(name) { fileExtensionLabel(name) }
    val sizeText = remember(message.content.fileSize) {
        formatFileSize(message.content.fileSize)
    }

    Row(
        modifier = Modifier
            .padding(horizontal = 10.dp, vertical = 9.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(contentColor.copy(alpha = 0.07f))
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 扩展名徽章：深色方块 + 主题色扩展名
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceContainerLowest.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = ext,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.5.sp
                ),
                color = accentColor.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = sizeText.ifBlank { "点击下载" },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = contentColor.copy(alpha = 0.62f)
            )
        }
        Spacer(Modifier.width(10.dp))
        // 圆形下载按钮：深色圆底 + 主题色箭头
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerLowest.copy(alpha = 0.7f))
                .clickable(onClick = onDownloadClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Download,
                contentDescription = "下载",
                tint = accentColor,
                modifier = Modifier.size(24.dp)
            )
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

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerHigh,
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.errorContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = colors.onErrorContainer,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "安全风险提示",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 21.sp),
                        color = colors.onSurface
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (isApk) {
                        "您即将下载应用安装包(APK)。请仅从官方或可信渠道下载安装。"
                    } else {
                        "您即将下载文件。请仅从官方或可信渠道下载，注意核对文件来源。"
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
                    color = colors.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (isApk) {
                        "来源不明的安装包可能导致隐私泄露、恶意扣费、病毒木马感染或系统损坏。请谨慎下载。"
                    } else {
                        "来源不明的文件可能包含恶意内容，导致隐私泄露或系统损坏。请谨慎下载。"
                    },
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 23.sp),
                    color = colors.onSurface
                )
                Spacer(Modifier.height(20.dp))
                // 文件卡片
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
                            .background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ext,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                            color = colors.onSurfaceVariant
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
                Spacer(Modifier.height(24.dp))
                Row {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.surfaceContainerHighest)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("取消下载", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(colors.onErrorContainer)
                            .clickable(onClick = onConfirm),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "继续下载",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.errorContainer
                        )
                    }
                }
            }
        }
    }
}

/** 交由系统 DownloadManager 下载到公共 Downloads 目录 */
internal fun startFileDownload(context: Context, rawUrl: String, fileName: String) {
    val url = fileDisplayUrl(rawUrl)
    if (url.isBlank()) {
        Toast.makeText(context, "文件地址无效", Toast.LENGTH_SHORT).show()
        return
    }
    val safeName = fileName.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "download" }
    val request = DownloadManager.Request(Uri.parse(url))
        .setTitle(safeName)
        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        .addRequestHeader("Referer", "https://myapp.jwznb.com")
    runCatching {
        request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    }.onFailure {
        Toast.makeText(context, "开始下载失败：${it.message ?: "未知错误"}", Toast.LENGTH_SHORT).show()
    }
}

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
