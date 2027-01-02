package com.uno.yhchat.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import ui.feice.mochi.basic.MochiToastDefaults
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState

/** 全局顶部居中胶囊提示，任意线程 / 任意页面（含非 Compose 代码）都能触发。 */
object UnoToast {
    // Pair(message, durationMillis)
    private val events = MutableSharedFlow<Pair<String, Long>>(extraBufferCapacity = 12)

    @JvmStatic
    fun show(message: String, durationMillis: Long = 2200L) {
        events.tryEmit(message to durationMillis)
    }

    internal fun events(): Flow<Pair<String, Long>> = events
}

@Composable
fun UnoToastHost() {
    val state = rememberMochiToastState()
    val colors = MaterialTheme.colorScheme
    val baseColors = MochiToastDefaults.colors()
    // 深色模式：inverseSurface 会变成浅色，顶部胶囊会发白刺眼；
    // 改用深色高对比表面，与深色页面协调。浅色模式保留反色深色胶囊。
    val isDark = colors.background.luminance() < 0.5f
    val toastColors = remember(
        baseColors,
        isDark,
        colors.inverseSurface,
        colors.inverseOnSurface,
        colors.surfaceContainerHighest,
        colors.onSurface,
        colors.onSurfaceVariant
    ) {
        if (isDark) {
            baseColors.copy(
                container = colors.surfaceContainerHighest,
                content = colors.onSurface,
                secondary = colors.onSurfaceVariant,
                glow = Color.White.copy(alpha = 0.12f)
            )
        } else {
            baseColors.copy(
                container = colors.inverseSurface,
                content = colors.inverseOnSurface,
                secondary = colors.inverseOnSurface.copy(alpha = 0.85f)
            )
        }
    }
    LaunchedEffect(state) {
        UnoToast.events().collect { (message, durationMillis) ->
            val (title, subtitle) = splitToastText(message)
            state.show(title = title, subtitle = subtitle, durationMillis = durationMillis)
        }
    }
    MochiToastHost(state = state, colors = toastColors)
}

private fun splitToastText(message: String): Pair<String, String?> {
    val text = message.trim()
    if (text.isEmpty()) return "" to null
    val lines = text.split('\n', limit = 2)
    if (lines.size == 2) {
        return lines[0].take(24) to lines[1].take(32).ifBlank { null }
    }
    if (text.length <= 20) return text to null
    val cut = (16..minOf(text.length - 1, 24)).firstOrNull { text[it] in "，。：；、,.;: " }
        ?: 20.coerceAtMost(text.length)
    val first = text.substring(0, cut).trim()
    val second = text.substring(cut).trim()
    return first to second.take(32).ifBlank { null }
}
