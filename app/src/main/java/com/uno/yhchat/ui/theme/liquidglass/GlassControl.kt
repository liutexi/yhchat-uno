// ============================================================
// Uno — GlassControl.kt
// 玻璃控件统一入口（双库）：
//   - 开液态玻璃 → backdrop 折射玻璃（vibrancy + blur + lens + 交互高光）
//   - 关液态玻璃 → haze 毛玻璃（HazeMaterials.thin + 32dp 模糊）
// 无论开关如何，控件始终是玻璃材质，不再退化为纯色。
// ============================================================
package com.uno.yhchat.ui.theme.liquidglass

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
import com.uno.yhchat.ui.theme.LocalLiquidGlassBlur
import com.uno.yhchat.ui.theme.materialBlur
import com.uno.yhchat.ui.theme.materialOutline
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 给玻璃控件（按钮、顶栏等）应用统一玻璃材质。
 *
 * @param shape 控件形状
 * @param liquidBackdrop 液态玻璃采样源；为 null 时走 haze 毛玻璃
 * @param hazeState 毛玻璃采样状态，与页面的 materialSource 配对
 * @param useGlassBar 是否启用液态玻璃（关闭时走 haze 毛玻璃）
 * @param isInteractive 是否带按下/拖拽交互高光
 */
@Composable
fun Modifier.glassControl(
    shape: Shape,
    liquidBackdrop: Backdrop? = null,
    hazeState: HazeState,
    useGlassBar: Boolean,
    isInteractive: Boolean = true,
    surfaceAlpha: Float = 0.6f
): Modifier =
    if (useGlassBar && liquidBackdrop != null) {
        val liquidGlassBlur = LocalLiquidGlassBlur.current
        val color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = surfaceAlpha)
        val animationScope = rememberCoroutineScope()
        val interactiveHighlight = remember(animationScope) {
            InteractiveHighlight(animationScope = animationScope)
        }
        drawBackdrop(
            backdrop = liquidBackdrop,
            highlight = null,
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
        // 液态玻璃关闭：用 haze 做真正的毛玻璃（32dp 模糊），而不是纯色
        val style = HazeMaterials.thin().then {
            blurRadius(32.dp)
            noiseFactor(0f)
        }
        materialOutline(shape)
            .clip(shape)
            .materialBlur(
                state = hazeState,
                style = style
            )
    }
