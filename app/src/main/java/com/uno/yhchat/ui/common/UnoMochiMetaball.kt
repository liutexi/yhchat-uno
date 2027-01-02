package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer

/** 记录某个浮层在根坐标系中的矩形，供 [UnoMetaballLink] 绘制液态颈部。 */
@Composable
fun rememberUnoBounds(): MutableState<Rect?> = remember { mutableStateOf<Rect?>(null) }

/** 挂在浮层上，实时把它的根坐标矩形写入 [state]。 */
fun Modifier.unoTrackBounds(state: MutableState<Rect?>): Modifier =
    this.onGloballyPositioned { state.value = it.boundsInRoot() }

/**
 * 两个相邻浮层之间的融球连接。
 * [primary] / [secondary] 传各自 `boundsInRoot()` 得到的根坐标矩形，
 * [progress] 为 0f..1f 的出现进度（0 时不绘制）。
 * 融球画在浮层下方，只露出两者之间的液态颈部。
 */
@Composable
fun UnoMetaballLink(
    primary: Rect?,
    secondary: Rect?,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    fuse: Dp = 30.dp,
    restGap: Dp = 64.dp,
    primaryCorner: Dp = 34.dp,
    secondaryCorner: Dp = 28.dp
) {
    val renderer = rememberMochiMetaballRenderer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawBehind {
                if (primary == null || secondary == null || progress <= 0.001f) return@drawBehind
                val a = primary.translate(-origin)
                val b = secondary.translate(-origin)
                val proximity = proximityFuse(a, b, restGap = restGap.toPx())
                val fusePx = fuse.toPx() * proximity * progress.coerceIn(0f, 1f)
                if (fusePx <= 0.01f) return@drawBehind
                drawMochiMetaball(
                    renderer = renderer,
                    frame = MochiMetaballFrame(
                        a = MochiBlob(a, primaryCorner.toPx()),
                        b = MochiBlob(b, secondaryCorner.toPx()),
                        fuse = fusePx
                    ),
                    colors = MochiMetaballColors(a = color, b = color, shadow = Color.Transparent),
                    shadow = MochiMetaballShadow.None
                )
            }
    )
}
