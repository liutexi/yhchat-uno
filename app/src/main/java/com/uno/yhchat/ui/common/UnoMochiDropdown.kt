package com.uno.yhchat.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownBehavior
import ui.feice.mochi.basic.MochiDropdownColors
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPopoverColors
import ui.feice.mochi.basic.MochiPopoverDefaults

/** Uno 配色的 mochi 弹出层：面板跟随主题，按钮底色可由调用方匹配玻璃表面。 */
@Composable
fun unoMochiDropdownColors(
    buttonColor: Color = Color.Transparent,
    buttonContentColor: Color = MaterialTheme.colorScheme.onSurface,
    panelColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
): MochiDropdownColors {
    val scheme = MaterialTheme.colorScheme
    return MochiDropdownDefaults.dropdownColors(
        buttonColor = buttonColor,
        buttonContentColor = buttonContentColor,
        panelColor = panelColor,
        panelContentColor = scheme.onSurface,
        selectedColor = scheme.primaryContainer,
        selectedContentColor = scheme.onPrimaryContainer,
        highlightColor = scheme.onSurface.copy(alpha = 0.09f),
        destructiveColor = scheme.error,
        shadowColor = Color.Black.copy(alpha = 0.24f),
        glowColor = Color.White.copy(alpha = 0.14f)
    )
}

@Composable
fun unoMochiPopoverColors(
    panel: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    anchor: Color = Color.Unspecified,
): MochiPopoverColors = MochiPopoverDefaults.colors(
    panel = panel,
    content = MaterialTheme.colorScheme.onSurface,
    anchor = anchor,
    shadow = Color.Black.copy(alpha = 0.24f)
)

/** 带文字或自定义内容的按钮弹出层，复用 mochi 的形变与按住滑选动画。 */
@Composable
fun UnoDropdownMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = unoMochiDropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(),
    menuWidth: Dp = MochiDropdownDefaults.MenuWidth,
    buttonPadding: androidx.compose.foundation.layout.PaddingValues = MochiDropdownDefaults.ButtonPadding,
    buttonMinWidth: Dp = 0.dp,
    buttonMinHeight: Dp = MochiDropdownDefaults.ButtonMinHeight,
    buttonCornerRadius: Dp = MochiDropdownDefaults.ButtonCornerRadius,
    onClick: (() -> Unit)? = null,
    buttonContent: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    MochiDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        menuWidth = menuWidth,
        buttonPadding = buttonPadding,
        buttonMinWidth = buttonMinWidth,
        buttonMinHeight = buttonMinHeight,
        buttonCornerRadius = buttonCornerRadius,
        onClick = onClick,
        buttonContent = buttonContent
    )
}

/** 圆形图标按钮弹出层，动画与 [UnoDropdownMenu] 一致。 */
@Composable
fun UnoIconDropdownMenu(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: ImmutableList<MochiItem>,
    onItemClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedIndex: Int = -1,
    colors: MochiDropdownColors = unoMochiDropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.iconBehavior(),
    menuWidth: Dp = MochiDropdownDefaults.IconMenuWidth,
    size: Dp = MochiDropdownDefaults.IconButtonSize,
    onClick: (() -> Unit)? = null,
    icon: @Composable () -> Unit
) {
    MochiIconDropdown(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onItemClick,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = selectedIndex,
        colors = colors,
        behavior = behavior,
        menuWidth = menuWidth,
        size = size,
        onClick = onClick,
        icon = icon
    )
}

/** 用于 MochiPopoverBox 内的菜单列表，保持与 Uno 弹出菜单一致的排版。 */
@Composable
fun ColumnScope.UnoPopupMenuList(
    items: List<MochiItem>,
    onSelect: (Int) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    items.forEachIndexed { index, item ->
        if (index > 0 && item.divider) {
            HorizontalDivider(
                color = scheme.outlineVariant.copy(alpha = 0.4f),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }
        val tint = if (item.destructive) scheme.error else scheme.onSurface
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                    item.onClick?.invoke()
                    onSelect(index)
                }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item.icon?.invoke(tint)
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (item.checked) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
