// ============================================================
// Uno — GlassSwitch.kt
// 液态玻璃开关：轨道与滑块都用局部 backdrop 折射。
//   开 → backdrop（vibrancy + blur + lens 折射 + 高光）
//   关 → haze 毛玻璃 / 纯色兜底
// 局部 backdrop：录制层与采样层是「兄弟节点」，采样层在 z 序之上，
// 因此不会自引用递归（开关嵌在列表里，不能复用页面级 backdrop）。
// ============================================================
package com.uno.yhchat.ui.theme.liquidglass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBlur
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.materialBlur
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.rememberHazeState

/**
 * 液态玻璃开关。
 *
 * 轨道是一枚 52×32dp 的胶囊，滑块是一颗 26dp 的玻璃球，
 * 两者都通过局部 backdrop 做 vibrancy + blur + lens 折射。
 * 点击由外层（Row）负责时传 onCheckedChange = null，开关本身不拦截点击。
 */
@Composable
fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val glassEnabled = LocalLiquidGlassEnabled.current
    val motionConfig = LocalMotionConfig.current
    val blurScale = LocalLiquidGlassBlur.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()

    val trackShape = RoundedCornerShape(50)
    val trackWidth = 52.dp
    val trackHeight = 32.dp
    val thumbSize = 26.dp
    val padding = 3.dp

    // 滑块位移：受全局动效强度控制（0=瞬时，1=标准，1.5=浓郁回弹）
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = Motion.spring(motionConfig),
        label = "glassSwitchThumb"
    )

    // 轨道渐变色：作为折射的「内容源」，让 lens 有可扭曲的层次
    val trackColors = if (checked) {
        listOf(colors.primary, colors.tertiary, colors.primary)
    } else {
        listOf(
            colors.surfaceContainerHighest,
            colors.surfaceContainerHigh,
            colors.surfaceContainerHighest
        )
    }
    val thumbBase = if (checked) colors.primaryContainer else colors.outline

    // 轨道的局部 backdrop（录制层在采样层之下，兄弟节点，避免自引用）
    val trackBackdrop = rememberLayerBackdrop {
        drawRect(
            brush = Brush.linearGradient(
                colors = trackColors,
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
    }
    // 滑块的局部 backdrop
    val thumbBackdrop = rememberLayerBackdrop {
        drawRect(thumbBase)
    }

    Box(
        modifier = modifier
            .size(trackWidth, trackHeight)
            .clip(trackShape)
            .clickable(enabled = onCheckedChange != null) { onCheckedChange?.invoke(!checked) }
    ) {
        // ---- 轨道录制层 ----
        Box(
            Modifier
                .matchParentSize()
                .layerBackdrop(trackBackdrop)
                .background(
                    brush = Brush.linearGradient(
                        colors = trackColors,
                        start = Offset.Zero,
                        end = Offset(trackWidth.value, trackHeight.value)
                    ),
                    shape = trackShape
                )
        )

        // ---- 轨道玻璃采样层 ----
        if (glassEnabled) {
            Box(
                Modifier.matchParentSize().drawBackdrop(
                    backdrop = trackBackdrop,
                    shape = { trackShape },
                    effects = {
                        vibrancy()
                        blur(1.dp.toPx() * blurScale)
                        lens(10.dp.toPx(), 18.dp.toPx())
                    },
                    onDrawSurface = {
                        drawRect(Color.White.copy(alpha = if (checked) 0.10f else 0.16f))
                    }
                )
            )
        } else {
            // 关闭液态玻璃：haze 毛玻璃（与 glassControl 关态一致）
            Box(
                Modifier
                    .matchParentSize()
                    .clip(trackShape)
                    .materialBlur(
                        state = hazeState,
                        style = HazeMaterials.thin()
                    )
                    .background(
                        if (checked) colors.primary.copy(alpha = 0.9f)
                        else colors.surfaceContainerHighest.copy(alpha = 0.9f),
                        trackShape
                    )
            )
        }

        // ---- 滑块（玻璃球）----
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = padding + (trackWidth - thumbSize - padding * 2) * progress)
                .size(thumbSize)
                .clip(CircleShape)
        ) {
            if (glassEnabled) {
                Box(
                    Modifier
                        .matchParentSize()
                        .layerBackdrop(thumbBackdrop)
                        .background(thumbBase, CircleShape)
                )
                Box(
                    Modifier.matchParentSize().drawBackdrop(
                        backdrop = thumbBackdrop,
                        shape = { CircleShape },
                        effects = {
                            vibrancy()
                            lens(5.dp.toPx(), 10.dp.toPx())
                        },
                        onDrawSurface = {
                            drawRect(Color.White.copy(alpha = 0.34f))
                        }
                    )
                )
            } else {
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            if (checked) colors.onPrimary else colors.outline,
                            CircleShape
                        )
                )
            }
        }
    }
}
