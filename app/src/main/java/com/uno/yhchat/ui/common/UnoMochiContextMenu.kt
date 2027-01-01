package com.uno.yhchat.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiDropdownBehavior
import ui.feice.mochi.basic.MochiDropdownColors
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiEditMenuColors
import ui.feice.mochi.basic.MochiEditMenuDefaults
import ui.feice.mochi.basic.MochiItem

/**
 * Uno 配色的 mochi 长按预览菜单：长按浮起 + 模糊背景 + 形变预览舞台，
 * 配色跟随 Uno 主题，深浅色与动态配色都能自适应。
 *
 * 传 [preview] 时浮起的是更大的预览内容，点击预览可打开完整内容；
 * 不传时直接浮起 [content] 本身。
 */
@Composable
fun UnoMochiContextMenu(
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    cornerRadius: Dp = 20.dp,
    colors: MochiDropdownColors = unoMochiDropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    blurBackdrop: Boolean = true,
    previewCornerRadius: Dp = 24.dp,
    onPreviewClick: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    MochiContextMenu(
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        shape = shape,
        cornerRadius = cornerRadius,
        colors = colors,
        behavior = behavior,
        menuWidth = menuWidth,
        blurBackdrop = blurBackdrop,
        previewCornerRadius = previewCornerRadius,
        onPreviewClick = onPreviewClick,
        preview = preview,
        content = content
    )
}

/** Uno 配色的 mochi 横向编辑菜单（消息菜单的 Mochi 样式）：玻璃胶囊跟随主题深浅色 */
@Composable
fun unoMochiEditMenuColors(): MochiEditMenuColors {
    val scheme = MaterialTheme.colorScheme
    return MochiEditMenuDefaults.colors(
        container = scheme.surfaceContainerHigh,
        content = scheme.onSurface,
        destructive = scheme.error,
        highlight = scheme.onSurface.copy(alpha = 0.09f),
        divider = scheme.outlineVariant.copy(alpha = 0.42f),
        shadow = Color.Black.copy(alpha = 0.24f),
        border = Color.Transparent
    )
}
