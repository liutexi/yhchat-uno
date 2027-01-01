package com.uno.yhchat.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSegmentedDefaults

/** Uno 配色的 mochi 分段滑块：拖动选中块即可滑选；开启液态玻璃时轨道走玻璃材质。 */
@Composable
fun UnoSegmentedControl(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    items: ImmutableList<String>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    height: Dp = 48.dp
) {
    val scheme = MaterialTheme.colorScheme
    val glassEnabled = LocalLiquidGlassEnabled.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val fallbackHazeState = rememberHazeState()
    val hazeState = LocalHazeState.current ?: fallbackHazeState
    val useGlass = glassEnabled && backdrop != null
    val shape = RoundedCornerShape(height / 2)
    MochiSegmentedControl(
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        items = items,
        modifier = modifier.then(
            if (useGlass) {
                Modifier
                    .glassControl(
                        shape = shape,
                        liquidBackdrop = backdrop,
                        hazeState = hazeState,
                        useGlassBar = true,
                        surfaceAlpha = 0.22f,
                        staticHighlightAlpha = 0.45f
                    )
                    .clip(shape)
            } else {
                Modifier
            }
        ),
        enabled = enabled,
        colors = if (useGlass) {
            MochiSegmentedDefaults.colors(
                track = Color.Transparent,
                thumb = scheme.surfaceContainerHighest.copy(alpha = 0.55f),
                selectedContent = scheme.onSurface,
                content = scheme.onSurfaceVariant
            )
        } else {
            MochiSegmentedDefaults.colors(
                track = scheme.surfaceContainerHigh,
                thumb = scheme.surfaceContainerHighest,
                selectedContent = scheme.onSurface,
                content = scheme.onSurfaceVariant
            )
        },
        behavior = MochiSegmentedDefaults.behavior(height = height)
    )
}
