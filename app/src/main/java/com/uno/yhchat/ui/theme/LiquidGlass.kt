// ============================================================
// Uno — LiquidGlass.kt
// 液态玻璃核心：基于 Kyant0 Backdrop（1.0.5，匹配 Kotlin 2.3.0 / Compose 1.10）。
// 实现参考 Kyant 的 AndroidLiquidGlass（Apache-2.0）。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.shadow.Shadow
import dev.chrisbanes.haze.HazeState

/** 全局液态玻璃开关（由 Theme 从设置读取后提供）。 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { false }

/**
 * 全局毛玻璃采样状态（haze）。在主题层创建并全局提供，
 * 页面内容根节点用 materialSource(hazeState) 标记采样源，
 * 玻璃控件用 glassControl(hazeState = hazeState) 消费模糊。
 */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

/** 液态玻璃模糊强度倍率。用 compositionLocalOf：值变化需触发玻璃组件重组重绘。 */
val LocalLiquidGlassBlur = compositionLocalOf { 1f }

/** 当前页面共享的 Backdrop，由页面用 rememberLayerBackdrop 创建并向下提供。 */
val LocalLiquidGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private const val DEFAULT_MINIMUM_TEXT_CONTRAST = 4.5f

private data class LiquidGlassContrastContext(
    val glassColor: Color,
    val backgroundColor: Color,
    val minimumContrast: Float,
)

private val LocalLiquidGlassContrastContext =
    compositionLocalOf<LiquidGlassContrastContext?> { null }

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
        return materialOutline(shape).clip(shape).background(surfaceColor)
    }

    // 全局模糊倍率：0 = 不模糊，1 = 标准，2 = 强；与导航胶囊共用同一设置
    val blurScale = LocalLiquidGlassBlur.current
    val effectiveBlur = blurRadius * blurScale
    return materialOutline(shape).drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            if (effectiveBlur > 0.dp) {
                blur(effectiveBlur.toPx())
            }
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

/** 玻璃内容色：对比度不足时自动切换黑白，保证文字始终可读。 */
internal fun liquidGlassContentColor(
    preferredColor: Color,
    glassColor: Color,
    backgroundColor: Color,
    minimumContrast: Float = DEFAULT_MINIMUM_TEXT_CONTRAST,
): Color {
    val visibleGlassColor = glassColor.compositeOver(backgroundColor)
    if (contrastRatio(preferredColor, visibleGlassColor) >= minimumContrast) {
        return preferredColor
    }

    val blackContrast = contrastRatio(Color.Black, visibleGlassColor)
    val whiteContrast = contrastRatio(Color.White, visibleGlassColor)
    return if (blackContrast >= whiteContrast) Color.Black else Color.White
}

private fun contrastRatio(foreground: Color, background: Color): Float {
    val visibleForeground = foreground.compositeOver(background)
    val lighter = maxOf(visibleForeground.luminance(), background.luminance())
    val darker = minOf(visibleForeground.luminance(), background.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}

/** 玻璃表面内取自适应中性色，玻璃外则用原色。 */
@Composable
internal fun resolvedLiquidGlassContentColor(fallbackColor: Color): Color {
    val context = LocalLiquidGlassContrastContext.current ?: return fallbackColor
    return liquidGlassContentColor(
        preferredColor = fallbackColor,
        glassColor = context.glassColor,
        backgroundColor = context.backgroundColor,
        minimumContrast = context.minimumContrast,
    )
}

/** 玻璃描边色（给未启用玻璃时的极简描边用）。 */
@Composable
internal fun glassOutlineColor(): Color =
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
