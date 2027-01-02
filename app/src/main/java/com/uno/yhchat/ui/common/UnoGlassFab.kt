// ============================================================
// Uno — UnoGlassFab.kt
// 统一的液态玻璃悬浮按钮：Uno 的 backdrop 折射玻璃 + Mochi 按压手感
// （按下轻缩、松开弹簧回弹 + 轻触感），关闭液态玻璃时退化为半透明圆形按钮。
// 必须挂在 backdrop 录制层之外，避免自引用递归。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

/**
 * 液态玻璃悬浮按钮。
 *
 * @param backdrop 采样源；为 null 时自动退化为半透明表面
 * @param size 按钮直径，默认 56dp
 * @param surfaceAlpha 玻璃表面不透明度（0~1）
 * @param tint 图标颜色，默认主题 primary
 */
@Composable
fun UnoGlassFab(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    enabled: Boolean = true,
    size: Dp = 56.dp,
    surfaceAlpha: Float = 0.34f,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    val glassEnabled = LocalLiquidGlassEnabled.current
    val motion = LocalMotionConfig.current
    val resolvedHaze = hazeState ?: LocalHazeState.current ?: rememberHazeState()
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && motion.enabled) motion.pressScale.coerceIn(0.8f, 1f) else 1f,
        animationSpec = Motion.springBouncy(motion),
        label = "unoGlassFabPress"
    )

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .glassControl(
                shape = CircleShape,
                liquidBackdrop = backdrop,
                hazeState = resolvedHaze,
                useGlassBar = glassEnabled,
                isInteractive = false,
                surfaceAlpha = surfaceAlpha,
                staticHighlightAlpha = 0.55f
            )
            .pointerInput(enabled, motion.enabled, motion.haptics) {
                detectTapGestures(
                    onPress = {
                        if (!enabled) return@detectTapGestures
                        pressed = true
                        if (motion.haptics) {
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        }
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { if (enabled) onClick() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.38f),
            modifier = Modifier.size(size * 0.44f)
        )
    }
}
