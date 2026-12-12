// ============================================================
// Uno — LiquidGlass.kt
// 液态玻璃：基于 Kyant0 Backdrop（1.0.5，匹配 Kotlin 2.3.0 / Compose 1.10）。
// 提供 Modifier.liquidGlass：开启时用 drawBackdrop 叠加模糊 / 鲜艳度 / 透镜折射，
// 关闭或无 backdrop 时退化为普通描边 + 背景，保证低版本与性能模式下可用。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow

/** 全局液态玻璃开关（默认开启；backdrop 内部对低版本系统自动降级为纯色）。 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }

/** 当前页面共享的 Backdrop，由页面用 rememberLayerBackdrop 创建并向下提供。 */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * 液态玻璃 Modifier。
 *
 * @param enabled 是否启用玻璃效果，关闭时退化为描边 + 纯色背景
 * @param backdrop 页面提供的 Backdrop（通常为 rememberLayerBackdrop）
 * @param shape 玻璃形状
 * @param surfaceColor 表面底色
 * @param blurRadius 背景模糊半径
 * @param lensHeight/lensAmount 透镜折射强度，>0 时生效
 */
@Composable
fun Modifier.liquidGlass(
    enabled: Boolean,
    backdrop: Backdrop?,
    shape: Shape,
    surfaceColor: Color,
    blurRadius: Dp = 6.dp,
    lensHeight: Dp = 0.dp,
    lensAmount: Dp = 0.dp
): Modifier {
    if (!enabled || backdrop == null) {
        return this
            .clip(shape)
            .background(surfaceColor)
            .border(1.dp, MaterialColors.glassOutline(), shape)
    }

    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blurRadius.toPx())
            if (lensHeight > 0.dp && lensAmount > 0.dp) {
                lens(lensHeight.toPx(), lensAmount.toPx())
            }
        },
        highlight = null,
        shadow = { Shadow(radius = 3.dp, alpha = 0.08f) },
        innerShadow = null,
        onDrawSurface = {
            drawRect(surfaceColor)
        }
    )
}

/** 玻璃描边色，避免直接依赖 MaterialTheme 以保持本文件职责单一。 */
private object MaterialColors {
    @Composable
    fun glassOutline(): Color =
        androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
}
