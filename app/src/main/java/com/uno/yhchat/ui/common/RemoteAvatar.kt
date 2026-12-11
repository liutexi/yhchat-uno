package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter

/**
 * 圆形远程头像。
 *
 * 三层叠加，保证任何状态下都有合理的视觉：
 * 1. 底图：加载中 → 骨架圆；失败 / 无地址 → 纯灰圆；
 * 2. 图片：AsyncImage 自己负责加载与绘制，成功后自然盖住底图；
 * 3. 角标等由调用方在外层叠加。
 *
 * 不依赖 painter 状态去"切换"显示，避免状态没回调时白屏。
 */
@Composable
fun RemoteAvatar(
    url: String,
    size: Dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    // 头像取原始文件：GIF / Animated WebP 才能动起来（imageView2 会压成静态首帧）
    val model = remember(url) { avatarOriginalUrl(url) }

    var loaded by remember(url) { mutableStateOf(false) }
    var failed by remember(url) { mutableStateOf(false) }

    Box(modifier = modifier.size(size)) {
        if (!loaded) {
            if (failed || model == null) {
                // 兜底：纯灰圆，不放首字也不放图标
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                )
            } else {
                SkeletonCircle(size = size)
            }
        }

        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onState = { state ->
                    when (state) {
                        is AsyncImagePainter.State.Success -> loaded = true
                        is AsyncImagePainter.State.Error -> failed = true
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}
