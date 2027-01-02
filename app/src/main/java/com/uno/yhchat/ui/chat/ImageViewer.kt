// ============================================================
// Uno — ImageViewer.kt
// 全屏图片查看：双指缩放、拖动边界约束、双击定位放大、单击关闭。
// 参照 Murexide MediaViewer：分级加载高清、加载失败提示、保存图片到相册。
// 用 Dialog 而不是新页面，返回栈不动，退出聊天页也不会留下残留页面。
// ============================================================
package com.uno.yhchat.ui.chat

import com.uno.yhchat.ui.common.QrCodeDecoder
import com.uno.yhchat.ui.common.QrScanResult
import com.uno.yhchat.ui.common.UnoToast
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.ImmersiveDialogEffect
import com.uno.yhchat.ui.common.avatarOriginalUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 全屏图片查看。
 *
 * @param rawUrl 原始图片地址（未加缩放参数）
 */
@Composable
fun ImageViewerDialog(
    rawUrl: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val screenWidthPx = with(density) { 1080f.dp.roundToPx() }
    val screenHeightPx = with(density) { 1920f.dp.roundToPx() }

    val baseUrl = remember(rawUrl) { avatarOriginalUrl(rawUrl) ?: rawUrl }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    var fittedSize by remember { mutableStateOf(Size.Zero) }
    var controlsVisible by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var qrResults by remember { mutableStateOf<List<QrScanResult>>(emptyList()) }
    var qrScannedUrl by remember { mutableStateOf<String?>(null) }
    var showQrSheet by remember { mutableStateOf(false) }
    var qrScanning by remember { mutableStateOf(false) }

    // 分级加载：缩放越大请求越高清的图；切换档位后延迟稳定，避免频繁请求
    var tier by remember { mutableIntStateOf(1) }
    LaunchedEffect(scale) {
        val targetTier = when {
            scale <= 1.4f -> 1
            scale <= 2.8f -> 2
            else -> 3
        }
        if (targetTier == tier) return@LaunchedEffect
        delay(250)
        tier = targetTier
    }
    val sizePx = when (tier) {
        1 -> screenWidthPx.coerceAtLeast(720)
        2 -> (screenWidthPx * 2).coerceAtLeast(1440)
        else -> (screenWidthPx * 3).coerceAtLeast(2160)
    }
    // mode 1 = 等比缩放（不裁剪），避免查看器把图片裁成正方形
    val imageUrl = remember(baseUrl, sizePx) {
        if (baseUrl.contains("?")) baseUrl else "$baseUrl?imageView2/1/w/$sizePx"
    }

    // 失败后重试：换原图无缩放参数
    var forceOriginal by remember { mutableStateOf(false) }
    val modelUrl = if (forceOriginal) baseUrl else imageUrl

    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }

    // 根据容器与图片宽高比算出 ContentScale.Fit 后的实际显示尺寸（用于边界约束）
    var intrinsic by remember { mutableStateOf(Size.Zero) }
    LaunchedEffect(intrinsic, containerSize) {
        if (intrinsic.width <= 0f || intrinsic.height <= 0f ||
            containerSize.width <= 0f || containerSize.height <= 0f
        ) {
            fittedSize = containerSize
            return@LaunchedEffect
        }
        val imageAspect = intrinsic.width / intrinsic.height
        val containerAspect = containerSize.width / containerSize.height
        fittedSize = if (imageAspect > containerAspect) {
            Size(containerSize.width, containerSize.width / imageAspect)
        } else {
            Size(containerSize.height * imageAspect, containerSize.height)
        }
    }

    // 打开瞬间手指还没抬起，避免这一下把刚弹出的窗口又关掉
    val openedAt = remember { System.currentTimeMillis() }

    fun resetZoom() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        if (newScale <= 1f) {
            resetZoom()
        } else {
            val bounded = boundImageOffset(
                fittedSize = fittedSize,
                scale = newScale,
                desiredOffset = Offset(offsetX + panChange.x, offsetY + panChange.y)
            )
            scale = newScale
            offsetX = bounded.x
            offsetY = bounded.y
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        ImmersiveDialogEffect()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { containerSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .transformable(state = transformState, canPan = { scale > 1.02f })
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (System.currentTimeMillis() - openedAt > 250L) {
                                controlsVisible = !controlsVisible
                                if (!controlsVisible && scale <= 1.02f) onDismiss()
                            }
                        },
                        onDoubleTap = { tapOffset ->
                            if (scale > 1f) {
                                resetZoom()
                            } else {
                                val targetScale = 2.5f
                                val cx = tapOffset.x - containerSize.width / 2f
                                val cy = tapOffset.y - containerSize.height / 2f
                                val bounded = boundImageOffset(
                                    fittedSize = fittedSize,
                                    scale = targetScale,
                                    desiredOffset = Offset(
                                        -cx * (targetScale - 1f),
                                        -cy * (targetScale - 1f)
                                    )
                                )
                                scale = targetScale
                                offsetX = bounded.x
                                offsetY = bounded.y
                            }
                        }
                    )
                }
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(modelUrl)
                    .size(sizePx)
                    .build(),
                contentDescription = "查看大图",
                contentScale = ContentScale.Fit,
                onState = { state ->
                    loading = state is AsyncImagePainter.State.Loading
                    failed = state is AsyncImagePainter.State.Error
                    if (state is AsyncImagePainter.State.Success) {
                        val size = state.painter.intrinsicSize
                        if (size.width > 0f && size.height > 0f) intrinsic = size
                        // 自动识别对方发来的图片中的二维码（对齐并增强 Murexide MediaViewer）：
                        // 先扫已加载的 Drawable（零额外流量）；若显示图被分级缩放导致漏识，
                        // 再后台补一次原图高清解码，兼顾速度与识别率，不阻塞主线程。
                        val drawable = (state.result as? coil.request.SuccessResult)?.drawable
                        if (drawable != null && qrScannedUrl != modelUrl && qrResults.isEmpty()) {
                            qrScannedUrl = modelUrl
                            qrScanning = true
                            scope.launch {
                                try {
                                    var decoded = QrCodeDecoder.decodeFromDrawable(drawable)
                                    if (decoded.isEmpty()) {
                                        decoded = QrCodeDecoder.decodeFromUrl(context, baseUrl)
                                    }
                                    if (decoded.isNotEmpty()) qrResults = decoded
                                } finally {
                                    qrScanning = false
                                }
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )

            if (loading) {
                AppLoadingIndicator(
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(32.dp)
                )
            }

            if (failed) {
                Box(
                    modifier = Modifier.align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.material3.Button(
                        onClick = {
                            if (!forceOriginal) {
                                forceOriginal = true
                            } else {
                                onDismiss()
                            }
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.15f),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (!forceOriginal) "加载失败，点此重试" else "无法加载，点此关闭")
                    }
                }
            }

            // 二维码识别结果提示胶囊：识别到单个可跳转链接时点击直达，否则打开结果列表
            val singleQrUrl = qrResults.singleOrNull()?.navigableUrl
            AnimatedVisibility(
                visible = qrResults.isNotEmpty() && controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 32.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f))
                        .clickable {
                            if (singleQrUrl != null) {
                                runCatching { uriHandler.openUri(singleQrUrl) }
                                    .onFailure { UnoToast.show("无法打开该链接") }
                            } else {
                                showQrSheet = true
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            singleQrUrl != null -> "识别到二维码 · 点击跳转"
                            qrResults.size > 1 -> "识别到 ${qrResults.size} 个二维码 · 点击查看"
                            else -> "识别到二维码 · 点击查看"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // 顶部操作栏：关闭 / 缩放倍数 / 识别二维码 / 复制图片链接 / 保存
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .padding(top = 24.dp)
                ) {
                    // 关闭
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f))
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Default.Close, "关闭",
                                tint = Color.White, modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // 缩放百分比
                    Text(
                        text = "${(scale * 100).roundToInt()}%",
                        color = Color.White.copy(alpha = 0.9f),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.Center)
                    )

                    // 右侧操作：识别二维码 / 复制图片链接 / 保存
                    Row(
                        modifier = Modifier.align(Alignment.CenterEnd),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                        ) {
                            IconButton(
                                onClick = {
                                    if (qrResults.isNotEmpty()) {
                                        showQrSheet = true
                                        return@IconButton
                                    }
                                    if (qrScanning) return@IconButton
                                    qrScanning = true
                                    scope.launch {
                                        try {
                                            // 用无缩放参数的原图识别，最大化保留二维码细节
                                            val decoded = QrCodeDecoder.decodeFromUrl(context, baseUrl)
                                            if (decoded.isEmpty()) {
                                                UnoToast.show("未识别到二维码")
                                            } else {
                                                qrResults = decoded
                                                showQrSheet = true
                                            }
                                        } finally {
                                            qrScanning = false
                                        }
                                    }
                                },
                                enabled = !failed
                            ) {
                                Icon(
                                    Icons.Default.QrCode2, "识别二维码",
                                    tint = Color.White.copy(alpha = if (qrScanning) 0.4f else 1f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                        ) {
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(baseUrl))
                                    UnoToast.show("已复制图片链接")
                                }
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy, "复制图片链接",
                                    tint = Color.White, modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.35f))
                        ) {
                            IconButton(
                                onClick = {
                                    if (saving) return@IconButton
                                    scope.launch {
                                        saving = true
                                        val ok = saveImageToGallery(context, modelUrl)
                                        UnoToast.show(if (ok) "已保存到相册" else "保存失败")
                                        saving = false
                                    }
                                },
                                enabled = !saving && !failed
                            ) {
                                Icon(
                                    Icons.Default.Download, "保存",
                                    tint = Color.White.copy(alpha = if (saving) 0.4f else 1f),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrSheet && qrResults.isNotEmpty()) {
        QrCodeResultSheet(
            results = qrResults,
            onDismiss = { showQrSheet = false },
            onOpen = { url ->
                showQrSheet = false
                runCatching { uriHandler.openUri(url) }
                    .onFailure { UnoToast.show("无法打开该链接") }
            },
            onCopy = { text ->
                clipboard.setText(AnnotatedString(text))
                UnoToast.show("已复制到剪贴板")
            }
        )
    }
}

/** 二维码识别结果列表：展示原文、复制与打开链接（对齐 Murexide QrCodeResultSheet）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QrCodeResultSheet(
    results: List<QrScanResult>,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onCopy: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = colors.primary)
                Text(
                    text = if (results.size > 1) "识别到 ${results.size} 个二维码" else "二维码识别结果",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }
            results.forEachIndexed { index, qr ->
                if (index > 0) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                Surface(
                    color = colors.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            text = qr.rawText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onCopy(qr.rawText) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("复制")
                    }
                    qr.navigableUrl?.let { url ->
                        OutlinedButton(onClick = { onOpen(url) }, modifier = Modifier.weight(1f)) {
                            Text("打开链接")
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** 拖动边界：把位移限制在图片放大后超出视口的一半范围内，避免图片被拖飞。 */
private fun boundImageOffset(fittedSize: Size, scale: Float, desiredOffset: Offset): Offset {
    val width = if (fittedSize.width > 0f) fittedSize.width else return Offset.Zero
    val height = if (fittedSize.height > 0f) fittedSize.height else return Offset.Zero
    val maxX = ((width * scale) - width) / 2f
    val maxY = ((height * scale) - height) / 2f
    return Offset(
        x = desiredOffset.x.coerceIn(-maxX, maxX),
        y = desiredOffset.y.coerceIn(-maxY, maxY)
    )
}

/** 借全局 ImageLoader（带 Referer）下载并保存图片到相册，Android 10+ 无需存储权限。 */
private suspend fun saveImageToGallery(context: Context, url: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val request = ImageRequest.Builder(context).data(url).build()
        // Coil.imageLoader 走 UnoApplication 的全局 ImageLoader（带 Referer）
        val result = coil.Coil.imageLoader(context).execute(request)
        val drawable = (result as? coil.request.SuccessResult)?.drawable ?: return@withContext false
        val bitmap: Bitmap = when (drawable) {
            is BitmapDrawable -> drawable.bitmap
            else -> {
                val b = Bitmap.createBitmap(
                    drawable.intrinsicWidth.coerceAtLeast(1),
                    drawable.intrinsicHeight.coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                val canvas = android.graphics.Canvas(b)
                drawable.setBounds(0, 0, b.width, b.height)
                drawable.draw(canvas)
                b
            }
        }
        val displayName = "Uno_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Uno"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        } ?: return@withContext false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        resolver.update(uri, values, null, null)
        true
    }.getOrDefault(false)
}
