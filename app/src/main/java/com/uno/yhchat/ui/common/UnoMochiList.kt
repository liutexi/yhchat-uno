package com.uno.yhchat.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import ui.feice.mochi.list.MochiListColors
import ui.feice.mochi.list.MochiListDefaults

/** Uno 配色的 mochi 分组列表：跟随主题，深浅色自适应。 */
@Composable
fun unoMochiListColors(): MochiListColors {
    val scheme = MaterialTheme.colorScheme
    return MochiListDefaults.colors(
        container = scheme.surfaceContainerLow,
        content = scheme.onSurface,
        secondary = scheme.onSurfaceVariant,
        divider = scheme.outlineVariant.copy(alpha = 0.42f),
        highlight = scheme.onSurface.copy(alpha = 0.06f),
        accent = scheme.primary,
        destructive = scheme.error,
        chevron = scheme.onSurfaceVariant.copy(alpha = 0.6f)
    )
}
