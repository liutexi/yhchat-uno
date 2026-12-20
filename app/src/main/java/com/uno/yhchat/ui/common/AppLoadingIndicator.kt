// ============================================================
// Uno — AppLoadingIndicator.kt
// 全局统一加载圈：按设置里选的样式渲染。
//   morph    = MD3 Expressive 形变（默认，Uno 原有）
//   circular = Material3 标准环形
//   dots     = 三点跳动
// 各页面统一走这里，样式切换全局生效。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.uno.yhchat.UnoApplication

/** 加载圈样式取值 */
object LoadingStyle {
    const val MORPH = "morph"
    const val CIRCULAR = "circular"
    const val DOTS = "dots"
}

val LoadingStyleOptions = listOf(
    LoadingStyle.MORPH to "形变（MD3 Expressive）",
    LoadingStyle.CIRCULAR to "标准环形",
    LoadingStyle.DOTS to "三点跳动"
)

/** 读取全局加载圈样式设置 */
@Composable
fun rememberLoadingStyle(): String {
    val flow = remember { UnoApplication.instance.settingsDataStore.loadingStyleFlow }
    return flow.collectAsState(initial = LoadingStyle.MORPH).value
}

/**
 * 全局加载圈。读取设置里的样式；也可传 style 覆盖（用于设置页预览）。
 */
@Composable
fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = Color.Transparent,
    style: String? = null
) {
    val effectiveStyle = style ?: rememberLoadingStyle()
    when (effectiveStyle) {
        LoadingStyle.CIRCULAR -> CircularProgressIndicator(
            modifier = modifier,
            color = color,
            strokeWidth = 3.dp
        )

        LoadingStyle.DOTS -> DotsLoadingIndicator(modifier = modifier, color = color)

        else -> MorphLoadingIndicator(
            modifier = modifier,
            color = color,
            containerColor = containerColor
        )
    }
}

/** 三点跳动加载动画 */
@Composable
private fun DotsLoadingIndicator(modifier: Modifier = Modifier, color: Color) {
    val transition = rememberInfiniteTransition(label = "dots-loading")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(480, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(offsetMillis = index * 140)
                ),
                label = "dot-$index"
            )
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
                    .graphicsLayer { this.alpha = alpha }
            )
        }
    }
}
