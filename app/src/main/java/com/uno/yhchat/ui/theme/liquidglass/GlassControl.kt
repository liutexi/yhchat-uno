// ============================================================
// Uno — GlassControl.kt
// 玻璃控件统一入口（双库）：
//   - 开液态玻璃 → backdrop 折射玻璃（vibrancy + blur + lens + 交互高光）
//   - 关液态玻璃 → 纯色半透明表面（不再使用 Haze）
// 关闭液态玻璃时故意不挂 Haze 消费端：Haze 的源节点不会随子内容自动失效，
// 会话消息这类异步加载的内容会被缓存在首次绘制的空源层里，表现为「消息加载不出来」。
// ============================================================
package com.uno.yhchat.ui.theme.liquidglass

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.uno.yhchat.ui.theme.LocalChatBackgroundOpacity
import com.uno.yhchat.ui.theme.LocalLiquidGlassBlur
import com.uno.yhchat.ui.theme.materialOutline
import dev.chrisbanes.haze.HazeState
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 给玻璃控件（按钮、顶栏等）应用统一玻璃材质。
 *
 * @param shape 控件形状
 * @param liquidBackdrop 液态玻璃采样源；为 null 时退化为纯色半透明表面
 * @param hazeState 保留给旧调用方，关闭液态玻璃后不再使用
 * @param useGlassBar 是否启用液态玻璃（关闭时退化为纯色半透明表面）
 * @param isInteractive 是否带按下/拖拽交互高光
 * @param staticHighlightAlpha 常态静态高光强度（0=无；约 0.5 呈现玻璃边缘反光）
 */
@Composable
fun Modifier.glassControl(
    shape: Shape,
    liquidBackdrop: Backdrop? = null,
    hazeState: HazeState,
    useGlassBar: Boolean,
    isInteractive: Boolean = true,
    surfaceAlpha: Float = 0.6f,
    staticHighlightAlpha: Float = 0f
): Modifier {
    // 背景通透度越高，底图越清晰，玻璃控件（尤其圆形悬浮按钮）容易被背景吞掉。
    // 按通透度自动补一点表面不透明度与边缘高光：圆形按钮补偿更强，胶囊顶栏只轻微补偿。
    val backgroundOpacity = LocalChatBackgroundOpacity.current
    val isFloatingButton = shape == CircleShape
    val effectiveSurfaceAlpha = (surfaceAlpha +
        (1f - surfaceAlpha) * backgroundOpacity * if (isFloatingButton) 0.55f else 0.18f)
        .coerceAtMost(0.92f)
    val effectiveHighlightAlpha = if (isFloatingButton) {
        (staticHighlightAlpha + backgroundOpacity * 0.22f).coerceAtMost(1f)
    } else {
        staticHighlightAlpha
    }
    return if (useGlassBar && liquidBackdrop != null) {
        val liquidGlassBlur = LocalLiquidGlassBlur.current
        val color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = effectiveSurfaceAlpha)
        val animationScope = rememberCoroutineScope()
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(animationScope = animationScope)
        }
        drawBackdrop(
            backdrop = liquidBackdrop,
            highlight = if (effectiveHighlightAlpha > 0f) {
                { Highlight.Default.copy(alpha = effectiveHighlightAlpha) }
            } else {
                null
            },
            shape = { shape },
            effects = {
                vibrancy()
                blur(1.dp.toPx() * liquidGlassBlur)
                lens(16.dp.toPx(), 32.dp.toPx())
            },
            layerBlock = {
                val width = size.width
                val height = size.height
                val progress = interactiveHighlight.pressProgress
                val pressScale = lerp(1f, 1f + 3f.dp.toPx() / size.height, progress)
                val maxOffset = size.minDimension
                val initialDerivative = 0.035f
                val offset = interactiveHighlight.offset
                translationX = (maxOffset * tanh(initialDerivative * offset.x / maxOffset)).toFloat()
                translationY = (maxOffset * tanh(initialDerivative * offset.y / maxOffset)).toFloat()
                val maxDragScale = 3f.dp.toPx() / size.height
                val offsetAngle = atan2(offset.y, offset.x)
                val dragScaleX = maxDragScale * abs(cos(offsetAngle) * offset.x / size.maxDimension) *
                    (width / height).fastCoerceAtMost(1f)
                val dragScaleY = maxDragScale * abs(sin(offsetAngle) * offset.y / size.maxDimension) *
                    (height / width).fastCoerceAtMost(1f)
                scaleX = (pressScale + dragScaleX).coerceAtMost(1.06f)
                scaleY = (pressScale + dragScaleY).coerceAtMost(1.06f)
            },
            onDrawSurface = {
                drawRect(color)
            },
        )
            .materialOutline(shape)
            .then(
                if (isInteractive) {
                    Modifier
                        .then(interactiveHighlight.modifier)
                        .then(interactiveHighlight.gestureModifier)
                } else {
                    Modifier
                }
            )
    } else {
        // 液态玻璃关闭：直接画半透明表面。
        // 不能在这里挂 Haze 模糊：消息区等异步内容被标成 Haze 源后，源层不会随
        // 内容变化自动重录，首屏空列表会被缓存下来，导致消息一直显示不出来。
        materialOutline(shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = effectiveSurfaceAlpha))
    }
}
