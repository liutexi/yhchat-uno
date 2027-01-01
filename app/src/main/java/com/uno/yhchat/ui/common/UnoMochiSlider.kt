package com.uno.yhchat.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import ui.feice.mochi.basic.MochiSlider
import ui.feice.mochi.basic.MochiSliderDefaults
import ui.feice.mochi.effect.content.MochiCounterText

/** 全 App 统一的 Mochi 滑块：白色胶囊圆钮 + 主题色填充轨道 + 果冻拉伸。 */
@Composable
fun UnoMochiSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    onDarkMedia: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    MochiSlider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        valueRange = valueRange,
        steps = steps,
        onValueChangeFinished = onValueChangeFinished,
        colors = MochiSliderDefaults.colors(
            activeTrack = if (onDarkMedia) Color.White else scheme.primary,
            inactiveTrack = if (onDarkMedia) Color.White.copy(alpha = 0.28f) else scheme.surfaceContainerHighest,
            thumb = Color.White,
            thumbShadow = Color.Black.copy(alpha = 0.22f),
            tick = if (onDarkMedia) Color.White.copy(alpha = 0.5f) else scheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
    )
}

/** 数字跟随滑块变化时滚动跳动（MochiCounterText），可带 % / dp / ms 等单位。 */
@Composable
fun UnoCounterText(
    text: String,
    modifier: Modifier = Modifier,
    direction: Int = 0,
    color: Color = MaterialTheme.colorScheme.primary,
    style: TextStyle = MaterialTheme.typography.labelLarge
) {
    MochiCounterText(
        text = text,
        direction = direction,
        modifier = modifier,
        color = color,
        style = style
    )
}

/** 根据数值增减方向给数字滚动决定上下方向，跟手不反跳。 */
@Composable
fun rememberCounterDirection(value: Float): Int {
    var last by remember { mutableFloatStateOf(value) }
    val direction = when {
        value > last + 0.0001f -> 1
        value < last - 0.0001f -> -1
        else -> 0
    }
    SideEffect { last = value }
    return direction
}
