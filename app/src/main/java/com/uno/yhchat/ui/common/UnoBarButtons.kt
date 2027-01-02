package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiButtonColors
import ui.feice.mochi.basic.MochiItem

/** Uno 顶栏按钮配色：跟随 Uno 主题，浮起容器底色 + 细描边 + 按压光斑。 */
@Composable
fun unoBarButtonColors(): MochiButtonColors {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalLiquidGlassEnabled.current
    val container = if (glass) scheme.surfaceContainer.copy(alpha = 0.24f) else scheme.surfaceContainerHigh
    return MochiButtonColors(
        container = container,
        content = scheme.onSurface,
        outline = scheme.outlineVariant.copy(alpha = 0.4f),
        pressedContainer = Color.Transparent,
        glow = Color.White.copy(alpha = 0.18f),
        disabledContainer = container,
        disabledContent = scheme.onSurface.copy(alpha = 0.38f)
    )
}

/** 透明底栏按钮配色：配合 Uno 的 glassControl 使用，只保留 mochi 的按压形变与光斑。 */
@Composable
fun unoTransparentBarButtonColors(): MochiButtonColors {
    val scheme = MaterialTheme.colorScheme
    return MochiButtonColors(
        container = Color.Transparent,
        content = scheme.onSurface,
        outline = Color.Transparent,
        pressedContainer = Color.Transparent,
        glow = Color.White.copy(alpha = 0.18f),
        disabledContainer = Color.Transparent,
        disabledContent = scheme.onSurface.copy(alpha = 0.38f)
    )
}

/**
 * 液态玻璃 + Mochi 共享顶部按钮：既保留 Uno 的 backdrop 折射玻璃外形，
 * 又让按钮本体走 MochiBarIconButton 的按压形变与 navId 跨页共享动画。
 */
@Composable
fun UnoSharedGlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    liquidBackdrop: Backdrop?,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    enabled: Boolean = true,
    navId: String = "uno.shared.back",
    contentKey: Any? = "back",
    surfaceAlpha: Float = 0.26f,
    iconSize: Dp = 21.dp
) {
    val resolvedHaze = hazeState ?: LocalHazeState.current ?: rememberHazeState()
    val glassActive = LocalLiquidGlassEnabled.current && liquidBackdrop != null
    UnoBarIconButton(
        onClick = onClick,
        modifier = modifier
            .size(size)
            .glassControl(
                shape = CircleShape,
                liquidBackdrop = liquidBackdrop,
                hazeState = resolvedHaze,
                useGlassBar = glassActive,
                isInteractive = false,
                surfaceAlpha = surfaceAlpha,
                staticHighlightAlpha = 0.55f
            ),
        enabled = enabled,
        navId = navId,
        contentKey = contentKey,
        colors = unoTransparentBarButtonColors()
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** 共享顶栏返回按钮：mochi 的 44dp 栏按钮 + 按压形变，navId 为跨页共享预留。 */
@Composable
fun UnoBarBackButton(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    navId: String? = "uno.back",
    colors: MochiButtonColors = unoBarButtonColors()
) {
    val buttonColors = colors
    MochiBarIconButton(
        onClick = onBack,
        modifier = modifier,
        enabled = enabled,
        colors = buttonColors,
        navId = navId,
        contentKey = "back"
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "返回",
            tint = buttonColors.content,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
fun UnoBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    navId: String? = null,
    contentKey: Any? = null,
    colors: MochiButtonColors = unoBarButtonColors(),
    content: @Composable () -> Unit
) {
    MochiBarIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        navId = navId,
        contentKey = contentKey,
        content = content
    )
}

@Composable
fun UnoBarButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    navId: String? = null,
    colors: MochiButtonColors = unoBarButtonColors()
) {
    MochiBarButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
        navId = navId
    )
}

@Composable
fun RowScope.UnoBarGroup(
    modifier: Modifier = Modifier,
    navId: String? = null,
    colors: MochiButtonColors = unoBarButtonColors(),
    content: @Composable RowScope.() -> Unit
) {
    MochiBarGroup(
        modifier = modifier,
        colors = colors,
        navId = navId,
        content = content
    )
}

@Composable
fun RowScope.UnoBarGroupItem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    navId: String? = null,
    contentKey: Any? = null,
    content: @Composable () -> Unit
) {
    MochiBarGroupItem(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        navId = navId,
        contentKey = contentKey,
        content = content
    )
}

@Composable
fun UnoBarIconDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    navId: String? = null,
    contentKey: Any? = null,
    colors: MochiButtonColors = unoBarButtonColors(),
    icon: @Composable () -> Unit
) {
    MochiBarIconDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        navId = navId,
        contentKey = contentKey,
        icon = icon
    )
}
