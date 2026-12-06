package com.uno.yhchat.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/**
 * 骨架屏占位圆。
 *
 * 底色是中性灰，上面叠一道横向扫过的微光，用于头像加载中/加载失败的占位。
 * 不使用文字或图标，避免出现"首字"这种突兀的兜底。
 *
 * @param size 直径
 */
@Composable
fun SkeletonCircle(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val base = colors.surfaceContainerHighest
    // 扫光高光：暗色主题下用极低透明度的白，亮色主题下用极低透明度的黑
    val highlight = if (colors.surface.relativeLuminance() > 0.5f) {
        Color.Black.copy(alpha = 0.05f)
    } else {
        Color.White.copy(alpha = 0.07f)
    }

    val transition = rememberInfiniteTransition(label = "skeleton")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton-sweep"
    )

    Canvas(modifier = modifier.size(size).clip(CircleShape)) {
        val w = this.size.width
        drawRect(color = base)

        // 扫光条：宽约 0.9 个直径，从左侧完全在外滑到右侧完全在外
        val sweep = w * 0.9f
        val startX = -sweep + (w + sweep * 2) * progress
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent, highlight, Color.Transparent),
                start = Offset(startX, 0f),
                end = Offset(startX + sweep, 0f)
            )
        )
    }
}

private fun Color.relativeLuminance(): Float = 0.299f * red + 0.587f * green + 0.114f * blue
