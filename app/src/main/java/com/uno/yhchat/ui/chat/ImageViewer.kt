// ============================================================
// Uno — ImageViewer.kt
// 全屏图片查看：双指缩放、拖动、双击放大、单击/返回关闭。
// 用 Dialog 而不是新页面，返回栈不动，退出聊天页也不会留下残留页面。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import com.uno.yhchat.ui.common.avatarImageUrl

/**
 * @param rawUrl 原始图片地址（未加缩略参数）
 */
@Composable
fun ImageViewerDialog(
    rawUrl: String,
    onDismiss: () -> Unit
) {
    val url = remember(rawUrl) { avatarImageUrl(rawUrl, sizePx = 1440) ?: rawUrl }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var loading by remember { mutableStateOf(true) }
    // 打开瞬间手指还没抬起，避免这一下把刚弹出的窗口又关掉
    val openedAt = remember { System.currentTimeMillis() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (System.currentTimeMillis() - openedAt > 250) onDismiss()
                        },
                        onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                            } else {
                                scale = 2.5f
                            }
                        }
                    )
                }
                .transformable(
                    state = rememberTransformableState { zoomChange, panChange, _ ->
                        val next = (scale * zoomChange).coerceIn(1f, 5f)
                        // 缩回 1 倍时把位移一起归零，避免图片跑到屏幕外
                        if (next == 1f) {
                            offset = Offset.Zero
                        } else {
                            offset += panChange
                        }
                        scale = next
                    }
                )
        ) {
            AsyncImage(
                model = url,
                contentDescription = "查看大图",
                contentScale = ContentScale.Fit,
                onState = { state -> loading = state is AsyncImagePainter.State.Loading },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y
                    )
            )

            if (loading) {
                CircularProgressIndicator(
                    color = Color.White.copy(alpha = 0.8f),
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(26.dp)
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(8.dp)
                    .size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "关闭",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
