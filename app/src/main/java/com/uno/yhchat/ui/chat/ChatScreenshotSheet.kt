// ============================================================
// Uno — ChatScreenshotSheet.kt
// 聊天消息生成长图：参照 Murexide 的 ScreenshotBottomSheet。
// 选中消息 → 预览长图 → 可隐藏发送者/我的信息/会话信息/图片 → 保存或分享。
// ============================================================
package com.uno.yhchat.ui.chat

import android.Manifest
import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.LocalImageLoader
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.stickerImageUrl
import com.uno.yhchat.ui.chat.htmltext.HtmlTextMessage
import com.uno.yhchat.ui.common.RemoteAvatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CancellationException

private const val SHOT_TAG = "ChatScreenshotSheet"

private enum class ShotAction { SAVE, SHARE }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreenshotSheet(
    messages: List<ChatMessage>,
    chatName: String,
    chatId: String,
    chatAvatar: String,
    chatType: Int,
    ownerId: String,
    adminIds: Set<String>,
    isUno: Boolean,
    bubbleOpacity: Float,
    isDay: Boolean,
    myAvatarUrl: String,
    backgroundUrl: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colorScheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val shapes = MaterialTheme.shapes

    var screenshotView by remember { mutableStateOf<View?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<ShotAction?>(null) }

    // 截图隐藏项统一持久化到设置（设置 → 控制 → 截图设置可管理）
    val settings = remember { UnoApplication.instance.settingsDataStore }
    val hideSenderInfo by settings.screenshotHideSenderInfoFlow.collectAsState(initial = false)
    val hideMyInfo by settings.screenshotHideMyInfoFlow.collectAsState(initial = false)
    val hideSessionInfo by settings.screenshotHideSessionInfoFlow.collectAsState(initial = false)
    val hideImages by settings.screenshotHideImagesFlow.collectAsState(initial = false)

    val imageLoader = remember(context) {
        Coil.imageLoader(context).newBuilder()
            .memoryCache(null)
            .allowHardware(false)
            .crossfade(false)
            .build()
    }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.shutdown() }
    }

    fun performAction(action: ShotAction) {
        if (busy) return
        scope.launch {
            busy = true
            try {
                val bitmap = withContext(Dispatchers.Main) {
                    val view = screenshotView ?: error("截图视图尚未准备好")
                    check(view.width > 0 && view.height > 0) { "截图视图尚未完成布局" }
                    val captured = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    view.draw(Canvas(captured))
                    captured
                }
                val ok = try {
                    when (action) {
                        ShotAction.SAVE -> saveBitmapToGallery(context, bitmap)
                        ShotAction.SHARE -> shareBitmap(context, bitmap)
                    }
                } finally {
                    bitmap.recycle()
                }
                if (ok) onDismiss()
            } catch (e: OutOfMemoryError) {
                Log.e(SHOT_TAG, "OOM while rendering screenshot", e)
                Toast.makeText(context, "截图生成失败：内存不足，请减少截图消息数量后重试", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(SHOT_TAG, "Failed to render screenshot", e)
                Toast.makeText(
                    context,
                    "截图生成失败：${e.message?.takeIf { it.isNotBlank() } ?: "未知错误"}",
                    Toast.LENGTH_LONG
                ).show()
            } finally {
                busy = false
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingAction
        pendingAction = null
        if (granted && action != null) performAction(action)
        else if (action != null) Toast.makeText(context, "需要存储权限才能保存截图", Toast.LENGTH_SHORT).show()
    }

    fun requestAction(action: ShotAction) {
        val needPermission = action == ShotAction.SAVE &&
                Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
        if (needPermission) {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            performAction(action)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "生成截图",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "已选 ${messages.size} 条消息",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                androidx.compose.material3.TextButton(onClick = onDismiss) { Text("关闭") }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = hideSenderInfo,
                    onClick = { scope.launch { settings.setScreenshotHideSenderInfo(!hideSenderInfo) } },
                    label = { Text("隐藏发送者信息") }
                )
                FilterChip(
                    selected = hideMyInfo,
                    onClick = { scope.launch { settings.setScreenshotHideMyInfo(!hideMyInfo) } },
                    label = { Text("隐藏我的信息") }
                )
                FilterChip(
                    selected = hideSessionInfo,
                    onClick = { scope.launch { settings.setScreenshotHideSessionInfo(!hideSessionInfo) } },
                    label = { Text("隐藏会话信息") }
                )
                FilterChip(
                    selected = hideImages,
                    onClick = { scope.launch { settings.setScreenshotHideImages(!hideImages) } },
                    label = { Text("隐藏图片") }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                AndroidView(
                    factory = { ctx ->
                        ComposeView(ctx).apply {
                            setContent {
                                MaterialTheme(
                                    colorScheme = colorScheme,
                                    typography = typography,
                                    shapes = shapes
                                ) {
                                    CompositionLocalProvider(
                                        LocalImageLoader provides imageLoader
                                    ) {
                                        ScreenshotContent(
                                            messages = messages,
                                            chatName = chatName,
                                            chatId = chatId,
                                            chatAvatar = chatAvatar,
                                            hideSenderInfo = hideSenderInfo,
                                            hideMyInfo = hideMyInfo,
                                            hideSessionInfo = hideSessionInfo,
                                            hideImages = hideImages,
                                            isGroup = chatType == 2,
                                            ownerId = ownerId,
                                            adminIds = adminIds,
                                            isUno = isUno,
                                            bubbleOpacity = bubbleOpacity,
                                            isDay = isDay,
                                            myAvatarUrl = myAvatarUrl,
                                            backgroundUrl = backgroundUrl
                                        )
                                    }
                                }
                            }
                            screenshotView = this
                        }
                    },
                    modifier = Modifier.fillMaxWidth().wrapContentHeight()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { requestAction(ShotAction.SAVE) },
                    enabled = !busy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(46.dp)
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("保存图片")
                }
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = { requestAction(ShotAction.SHARE) },
                    enabled = !busy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.height(46.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("分享")
                }
            }
        }
    }
}

@Composable
private fun ScreenshotContent(
    messages: List<ChatMessage>,
    chatName: String,
    chatId: String,
    chatAvatar: String,
    hideSenderInfo: Boolean,
    hideMyInfo: Boolean,
    hideSessionInfo: Boolean,
    hideImages: Boolean,
    isGroup: Boolean,
    ownerId: String,
    adminIds: Set<String>,
    isUno: Boolean,
    bubbleOpacity: Float,
    isDay: Boolean,
    myAvatarUrl: String,
    backgroundUrl: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val anonymousCache = remember { mutableMapOf<String, String>() }
    val anonymousCounter = remember { intArrayOf(0) }
    val localImageLoader = LocalImageLoader.current

    fun displayName(message: ChatMessage): String {
        if (message.isOutgoing) return "我"
        if (!hideSenderInfo) return message.sender.name.ifBlank { message.sender.id.ifBlank { "对方" } }
        val cacheKey = message.sender.id.ifBlank { message.sender.name.ifBlank { "unknown" } }
        return anonymousCache.getOrPut(cacheKey) {
            anonymousCounter[0]++
            "用户${anonymousCounter[0]}"
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(20.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (!backgroundUrl.isNullOrBlank()) {
                AsyncImage(
                    model = backgroundUrl,
                    contentDescription = null,
                    imageLoader = localImageLoader,
                    contentScale = ContentScale.Crop,
                    alpha = 0.28f,
                    modifier = Modifier.matchParentSize()
                )
            }
        Column(
            modifier = Modifier.padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 会话头部
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (hideSessionInfo) {
                    Surface(
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = colors.surfaceContainerHigh
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    RemoteAvatar(
                        url = chatAvatar,
                        size = 36.dp,
                        contentDescription = chatName.takeIf { it.isNotBlank() }
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = if (hideSessionInfo) "会话" else chatName.ifBlank { "会话" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!hideSessionInfo) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "ID:$chatId",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface.copy(alpha = 0.6f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (backgroundUrl.isNullOrBlank()) colors.surface else colors.surface.copy(alpha = 0.42f))
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                messages.forEach { message ->
                    ScreenshotMessageRow(
                        message = message,
                        displayName = { displayName(message) },
                        hideSenderInfo = hideSenderInfo,
                        hideMyInfo = hideMyInfo,
                        hideImages = hideImages,
                        isGroup = isGroup,
                        ownerId = ownerId,
                        adminIds = adminIds,
                        isUno = isUno,
                        bubbleOpacity = bubbleOpacity,
                        isDay = isDay,
                        myAvatarUrl = myAvatarUrl
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "由 Uno 生成",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurface.copy(alpha = 0.45f)
                )
            }
        }
        }
    }
}

@Composable
private fun ScreenshotMessageRow(
    message: ChatMessage,
    displayName: () -> String,
    hideSenderInfo: Boolean,
    hideMyInfo: Boolean,
    hideImages: Boolean,
    isGroup: Boolean,
    ownerId: String,
    adminIds: Set<String>,
    isUno: Boolean,
    bubbleOpacity: Float,
    isDay: Boolean,
    myAvatarUrl: String
) {
    val colors = MaterialTheme.colorScheme
    val outgoing = message.isOutgoing

    // 撤回 / 系统提示：居中胶囊
    if (message.isRecalled || message.contentType == 9) {
        val text = if (message.isRecalled) {
            "${if (outgoing) "你" else displayName()} 撤回了一条消息"
        } else {
            message.content.text
        }
        Box(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerHigh.copy(alpha = 0.6f),
                contentColor = colors.onSurface
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    val palette = resolveBubblePalette(colors, isDay, isUno, outgoing, bubbleOpacity)
    val showAvatar = if (outgoing) !hideMyInfo else !hideSenderInfo
    val roleLabel = if (isGroup && !outgoing) when {
        ownerId.isNotBlank() && message.sender.id == ownerId -> "群主"
        message.sender.id in adminIds -> "管理员"
        else -> null
    } else null

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!outgoing && showAvatar) {
            RemoteAvatar(
                url = message.sender.avatarUrl,
                size = 34.dp,
                contentDescription = displayName()
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.widthIn(max = 280.dp),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start
        ) {
            if (!outgoing && !hideSenderInfo) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Text(
                        text = displayName(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    roleLabel?.let { role ->
                        ShotTagChip(
                            text = role,
                            color = if (role == "群主") Color(0xFFF5A524) else colors.primary
                        )
                    }
                    if (message.sender.type == 3) {
                        ShotTagChip(text = "机器人", color = colors.primary)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = palette.background,
                contentColor = palette.content
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                    if (message.quoteMsgText.isNotBlank()) {
                        Surface(
                            color = palette.content.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = "引用：${message.quoteMsgText}",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = palette.content.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                    ScreenshotBubbleContent(
                        message = message,
                        contentColor = palette.content,
                        hideImages = hideImages
                    )
                    if (message.sendTimestampMs > 0L) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = shotTime(message.sendTimestampMs),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.content.copy(alpha = 0.6f),
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }
            }
        }
        if (outgoing && showAvatar) {
            Spacer(Modifier.width(8.dp))
            RemoteAvatar(
                url = myAvatarUrl.ifBlank { message.sender.avatarUrl },
                size = 34.dp,
                contentDescription = "我"
            )
        }
    }
}

@Composable
private fun ShotTagChip(text: String, color: Color) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.20f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = lerp(color, colors.onSurface, 0.25f),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ScreenshotBubbleContent(
    message: ChatMessage,
    contentColor: Color,
    hideImages: Boolean
) {
    val textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp)
    when (message.contentType) {
        2, 7 -> {
            val raw = message.content.imageUrl.ifBlank { message.content.stickerUrl }
            if (hideImages || raw.isBlank()) {
                Text("[图片已隐藏]", style = textStyle, color = contentColor)
            } else {
                val full = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                    raw
                } else {
                    stickerImageUrl(raw) ?: raw
                }
                AsyncImage(
                    model = full,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .widthIn(max = 220.dp)
                        .heightIn(max = 260.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
        }

        3 -> {
            if (hideImages) {
                Text(message.content.text, style = textStyle, color = contentColor)
            } else {
                MarkdownBubble(
                    text = message.content.text,
                    textColor = contentColor,
                    linkColor = contentColor,
                    contentColor = contentColor,
                    onImageClick = {}
                )
            }
        }

        8 -> {
            val uriHandler = LocalUriHandler.current
            HtmlTextMessage(
                html = message.content.text,
                color = contentColor,
                style = textStyle,
                onUriClick = { url -> runCatching { uriHandler.openUri(url) } },
                onImageClick = {}
            )
        }

        4 -> Text(
            text = "[文件] ${message.content.fileName.ifBlank { "文件" }}",
            style = textStyle,
            color = contentColor
        )

        10 -> Text("[视频]", style = textStyle, color = contentColor)

        6 -> Column {
            Text(
                text = message.content.postTitle.ifBlank { "文章" },
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor
            )
            if (message.content.postContent.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.content.postContent,
                    style = textStyle,
                    color = contentColor.copy(alpha = 0.9f),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "点击查看文章详情",
                style = MaterialTheme.typography.bodySmall,
                color = contentColor
            )
        }

        5, 14 -> Text(
            text = message.content.text.ifBlank { message.content.buttons }.ifBlank { "机器人指令" },
            style = textStyle,
            color = contentColor
        )

        else -> Text(
            text = message.content.text.ifBlank { "[空消息]" },
            style = textStyle,
            color = contentColor
        )
    }
}

private fun shotTime(timestampMs: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestampMs))

private suspend fun saveBitmapToMediaStore(
    context: Context,
    bitmap: Bitmap,
    filenamePrefix: String
): Result<Uri> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    var insertedUri: Uri? = null
    try {
        val filename = "${filenamePrefix}_${System.currentTimeMillis()}.webp"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/webp")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Uno")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore 插入失败")
        insertedUri = uri
        resolver.openOutputStream(uri)?.use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.WEBP, 90, stream)) {
                throw IOException("图片压缩失败")
            }
            stream.flush()
        } ?: throw IOException("无法打开输出流")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            if (resolver.update(uri, done, null, null) <= 0) {
                throw IOException("发布图片失败")
            }
        }
        Result.success(uri)
    } catch (e: Exception) {
        insertedUri?.let { uri -> runCatching { resolver.delete(uri, null, null) } }
        if (e is CancellationException) throw e
        Log.e(SHOT_TAG, "Failed to save screenshot", e)
        Result.failure(e)
    }
}

private suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    val result = saveBitmapToMediaStore(context, bitmap, "uno_screenshot")
    return withContext(Dispatchers.Main) {
        if (result.isSuccess) {
            Toast.makeText(context, "截图已保存到相册", Toast.LENGTH_SHORT).show()
            true
        } else {
            Toast.makeText(
                context,
                "保存失败：${result.exceptionOrNull()?.message ?: "未知错误"}",
                Toast.LENGTH_LONG
            ).show()
            false
        }
    }
}

private suspend fun shareBitmap(context: Context, bitmap: Bitmap): Boolean {
    val file = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "shared_screenshots")
            if (!dir.exists() && !dir.mkdirs()) throw IOException("无法创建缓存目录")
            val f = File(dir, "chat_share_${System.currentTimeMillis()}.webp")
            f.outputStream().use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.WEBP, 90, stream)) {
                    throw IOException("图片压缩失败")
                }
                stream.flush()
            }
            Result.success(f)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }.getOrElse { error ->
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "分享失败：${error.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
        }
        return false
    }

    return withContext(Dispatchers.Main) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/webp"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "分享截图").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            file.delete()
            Toast.makeText(context, "分享失败：${e.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
            false
        }
    }
}
