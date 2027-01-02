// ============================================================
// Uno — GroupShareSheet.kt
// 群聊分享半屏面板：POST v1/share/create 生成官方二维码卡片与分享链接，
// 提供群聊二维码（可保存/分享图片）、外部分享链接、云湖内链与系统外部分享。
// 视觉与 GroupInfoScreen 其余弹层保持一致（UnoMochiSheet + MochiListRow）。
// ============================================================
package com.uno.yhchat.ui.profile

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.CreateShareData
import com.uno.yhchat.data.model.CreateShareRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.buildGroupShareCard
import com.uno.yhchat.ui.common.UnoMochiSheet
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import java.io.File
import java.io.FileOutputStream

/** 云湖内链：与 yhchat_md3 / UnifiedLinkHandler 的 chat-add 协议一致。 */
internal fun groupYunhuLink(groupId: String): String =
    "yunhu://chat-add?id=$groupId&type=group"

/** 外部分享链接：服务端 shareUrl 可能是带尾斜杠的域名前缀，也可能是完整地址。 */
internal fun groupExternalShareUrl(data: CreateShareData): String {
    val base = data.shareUrl.ifBlank { "https://yhfx.jwznb.com/" }.trimEnd('/')
    return "$base/share?key=${data.key}&ts=${data.ts}"
}

@Composable
internal fun GroupShareSheet(
    visible: Boolean,
    groupId: String,
    groupName: String,
    avatarUrl: String = "",
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var share by remember { mutableStateOf<CreateShareData?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var cardBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var cardGenerating by remember { mutableStateOf(false) }
    // 控制页可自定义名片背景，所有群聊分享实时生效
    val bgRaw by UnoApplication.instance.settingsDataStore.groupShareCardBgFlow.collectAsState(initial = "")
    val themeColors = colors.primaryContainer.toArgb() to colors.secondaryContainer.toArgb()

    fun loadShare() {
        scope.launch {
            loading = true
            error = null
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val resp = ApiClient.apiService.createShare(
                    token,
                    CreateShareRequest(chatId = groupId, chatType = 2, chatName = groupName)
                )
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
                val body = resp.body() ?: throw IllegalStateException("响应为空")
                if (!body.isSuccess) throw IllegalStateException(body.msg.ifBlank { "创建分享链接失败" })
                share = body.data ?: throw IllegalStateException("分享数据为空")
            } catch (e: SessionExpiredException) {
                onSessionExpired()
                onDismiss()
            } catch (e: Exception) {
                error = e.message?.takeIf { it.isNotBlank() } ?: "创建分享链接失败"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(visible, reloadKey) {
        if (visible && share == null && !loading) loadShare()
    }

    fun copy(text: String, label: String) {
        clipboard.setText(AnnotatedString(text))
        UnoToast.show("已复制$label")
    }

    val externalUrl = share?.let { groupExternalShareUrl(it) }.orEmpty()
    val yunhuLink = groupYunhuLink(groupId)
    val qrContent = externalUrl.ifBlank { yunhuLink }

    // 统一合成群聊二维码名片（动态头像取首帧 + 控制页自定义背景）
    LaunchedEffect(visible, reloadKey, qrContent, avatarUrl, groupName, groupId, bgRaw, themeColors) {
        if (!visible || qrContent.isBlank()) return@LaunchedEffect
        cardGenerating = true
        cardBitmap = buildGroupShareCard(
            context = context,
            groupName = groupName,
            groupId = groupId,
            avatarUrl = avatarUrl,
            qrContent = qrContent,
            themeColors = themeColors
        )
        cardGenerating = false
    }

    val shareText = buildString {
        append("加入云湖群聊【$groupName】\n")
        if (externalUrl.isNotBlank()) append("$externalUrl\n")
        append("群 ID: $groupId")
    }

    fun openSystemShare(text: String, title: String) {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, title))
        }.onFailure { UnoToast.show("无法打开系统分享") }
    }

    fun handleQrBitmap(action: suspend (Bitmap) -> Boolean, successMessage: String) {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val bitmap = cardBitmap ?: buildGroupShareCard(
                    context = context,
                    groupName = groupName,
                    groupId = groupId,
                    avatarUrl = avatarUrl,
                    qrContent = qrContent,
                    themeColors = themeColors
                )
                when {
                    bitmap == null -> UnoToast.show("名片生成失败")
                    action(bitmap) -> UnoToast.show(successMessage)
                    else -> UnoToast.show("操作失败")
                }
            } catch (e: Exception) {
                UnoToast.show(e.message?.takeIf { it.isNotBlank() } ?: "操作失败")
            } finally {
                busy = false
            }
        }
    }

    UnoMochiSheet(
        visible = visible,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            GroupSheetHeader(title = "分享群聊", subtitle = groupName, onDismiss = onDismiss)

            when {
                loading && share == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = colors.primary,
                            strokeWidth = 3.dp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "正在生成群聊二维码…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                error != null && share == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.QrCode2,
                            contentDescription = null,
                            tint = colors.error,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = error ?: "生成失败",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onDismiss) { Text("关闭") }
                            MochiButton(onClick = { reloadKey++ }, style = MochiButtonStyle.Tonal) {
                                Text("重试")
                            }
                        }
                    }
                }

                else -> {
                    // 群聊二维码名片：头像 + 群名 + 群 ID + 大二维码 + 扫码提示
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(squircleShape(24.dp))
                            .background(colors.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        val bitmap = cardBitmap
                        when {
                            bitmap != null -> {
                                androidx.compose.foundation.Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = "群聊二维码名片",
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            cardGenerating -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 64.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        color = colors.primary,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "正在生成二维码名片…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }

                            else -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        Icons.Default.QrCode2,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "名片生成失败",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(onClick = { reloadKey++ }) { Text("重试") }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 名片操作：保存图片 / 分享图片（统一使用同一张名片格式）
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { handleQrBitmap({ saveGroupQrToGallery(context, it) }, "群分享名片已保存到相册") },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("保存名片")
                        }
                        OutlinedButton(
                            onClick = { handleQrBitmap({ shareGroupQrImage(context, it) }, "已打开图片分享") },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.IosShare, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("分享名片")
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(squircleShape(20.dp))
                            .background(colors.surfaceContainerHigh)
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        if (externalUrl.isNotBlank()) {
                            ShareLinkRow(
                                label = "分享链接",
                                subtitle = "外部分享 · 可在浏览器打开",
                                value = externalUrl,
                                onCopy = { copy(externalUrl, "分享链接") }
                            )
                            androidx.compose.material3.HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                thickness = 0.5.dp,
                                color = colors.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        ShareLinkRow(
                            label = "云湖内链",
                            subtitle = "云湖客户端内直接打开",
                            value = yunhuLink,
                            onCopy = { copy(yunhuLink, "云湖内链") }
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    MochiButton(
                        onClick = {
                            if (cardBitmap != null) {
                                handleQrBitmap(
                                    { shareGroupQrImage(context, it, shareText) },
                                    "已打开外部分享"
                                )
                            } else {
                                openSystemShare(shareText, "分享到")
                            }
                        },
                        style = MochiButtonStyle.Filled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("外部分享")
                    }

                    if (loading) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "正在刷新分享链接…",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ShareLinkRow(
    label: String,
    subtitle: String,
    value: String,
    onCopy: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Default.ContentCopy,
            contentDescription = "复制",
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

/** 保存群分享名片到系统相册 Pictures/Uno。 */
private suspend fun saveGroupQrToGallery(context: Context, bitmap: Bitmap): Boolean =
    withContext(Dispatchers.IO) {
        runCatching {
            val displayName = "Uno_群分享名片_${System.currentTimeMillis()}.png"
            val values = android.content.ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Uno")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return@runCatching false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

/** 通过 FileProvider 分享群名片图片（可附带邀请文案），不写入相册。 */
private suspend fun shareGroupQrImage(
    context: Context,
    bitmap: Bitmap,
    extraText: String = ""
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, "shared_screenshots").apply { mkdirs() }
        val file = File(dir, "uno_group_card_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (extraText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, extraText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main) {
            context.startActivity(Intent.createChooser(intent, "分享群聊名片"))
        }
        true
    }.getOrDefault(false)
}
