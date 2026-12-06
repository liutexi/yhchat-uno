package com.uno.yhchat.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ============================================================
// 骨架屏占位：圆形（头像）与条状（文字）
// 底色用两层中性灰做轻微纵向渐变，上面一道柔和的横向微光扫过。
// 不使用文字或图标兜底，避免出现"首字"这种突兀的占位。
// ============================================================

/** 头像占位：圆形骨架 */
@Composable
fun SkeletonCircle(
    size: Dp,
    modifier: Modifier = Modifier
) {
    ShimmerSurface(
        modifier = modifier.size(size),
        shape = CircleShape
    )
}

/** 文字占位：圆角条骨架 */
@Composable
fun SkeletonBar(
    width: Dp,
    height: Dp = 12.dp,
    shape: Shape = RoundedCornerShape(4.dp),
    modifier: Modifier = Modifier
) {
    ShimmerSurface(
        modifier = modifier.width(width).height(height),
        shape = shape
    )
}

/** 骨架屏通用绘制：底色渐变 + 扫光 */
@Composable
private fun ShimmerSurface(
    modifier: Modifier,
    shape: Shape
) {
    val colors = MaterialTheme.colorScheme
    // 暗色/亮色主题都能用的两级灰，避免纯平色显得"贴片"
    val baseTop = colors.surfaceContainerHigh
    val baseBottom = colors.surfaceContainerHighest
    val highlight = if (colors.surface.isLight()) {
        Color.Black.copy(alpha = 0.035f)
    } else {
        Color.White.copy(alpha = 0.06f)
    }

    val transition = rememberInfiniteTransition(label = "skeleton")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            // 1.5s 一轮，慢一点更像"呼吸"而不是频闪
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "skeleton-sweep"
    )

    Canvas(modifier = modifier.clip(shape)) {
        drawRect(
            brush = Brush.verticalGradient(listOf(baseTop, baseBottom))
        )

        // 扫光带宽度约为自身宽度的 1.3 倍，两端留大量透明区，出来的是柔光
        val sweep = size.width * 1.3f
        val startX = -sweep + (size.width + sweep) * progress
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.45f to highlight,
                    0.55f to highlight,
                    1.0f to Color.Transparent
                ),
                start = Offset(startX, 0f),
                end = Offset(startX + sweep, 0f)
            )
        )
    }
}

private fun Color.isLight(): Boolean = 0.299f * red + 0.587f * green + 0.114f * blue > 0.5f
