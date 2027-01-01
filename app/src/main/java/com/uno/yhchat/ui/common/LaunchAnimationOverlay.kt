// ============================================================
// Uno — LaunchAnimationOverlay.kt
// 应用启动动画：缩放 / 淡入 / 上滑 / 无动画，时长可在「控制 → 启动动画」调整。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit

/**
 * 全屏启动动画叠加层。
 * 播放完毕后回调 [onFinished]，由调用方将其从组合中移除。
 */
@Composable
fun LaunchAnimationOverlay(
    style: String,
    durationMs: Float,
    onFinished: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val progress = remember { Animatable(0f) }
    val heightPx = remember { intArrayOf(0) }

    LaunchedEffect(style, durationMs) {
        if (style == "none" || durationMs <= 0f) {
            onFinished()
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs.roundToInt().coerceAtLeast(1),
                easing = FastOutSlowInEasing
            )
        )
        onFinished()
    }

    val p = progress.value.coerceIn(0f, 1f)
    val alpha = when (style) {
        "fade" -> 1f - p
        "slide_up" -> 1f - p * 0.9f
        "scale" -> (1f - p).coerceAtLeast(0f)
        else -> 1f - p
    }
    val scale = if (style == "scale") 0.82f + 0.36f * p else 1f
    val translationY = if (style == "slide_up") {
        val h = heightPx[0].toFloat()
        if (h > 0f) -h * p else -900f * p
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { heightPx[0] = it.height }
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                this.translationY = translationY
            }
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.background,
                        colors.surfaceContainerLow,
                        colors.background
                    )
                )
            )
            // 播放期间吞掉触摸事件，避免误触到底下界面
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            BrandLogo(size = 88.dp)
            Spacer(Modifier.height(18.dp))
            MochiBlurRevealText(
                text = "Uno",
                visible = true,
                unit = MochiBlurRevealUnit.Character,
                staggerMillis = 70,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp
                ),
                color = colors.onSurface
            )
            Spacer(Modifier.height(4.dp))
            MochiBlurRevealText(
                text = "for Yhchat",
                visible = true,
                unit = MochiBlurRevealUnit.Character,
                staggerMillis = 36,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}
