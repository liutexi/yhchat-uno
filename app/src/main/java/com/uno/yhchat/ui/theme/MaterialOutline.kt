// ============================================================
// Uno — MaterialOutline.kt
// 玻璃/卡片描边与"液态高光"轮廓。
// 实现参考 Kyant 的 AndroidLiquidGlass（Apache-2.0）。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.emptyBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.highlight.Highlight

/** 轮廓样式：描边 / 液态高光 / 无。 */
enum class MaterialOutline {
    STROKE, LIQUID, NONE
}

val LocalMaterialOutline = staticCompositionLocalOf { MaterialOutline.STROKE }

/** 是否启用高级材质（液态轮廓）。低端设备可关闭，退化为普通描边。 */
val LocalAdvancedMaterialsEnabled = staticCompositionLocalOf { true }

@Composable
fun Modifier.materialOutline(shape: Shape): Modifier = when (LocalMaterialOutline.current) {
    MaterialOutline.STROKE -> border(
        width = 1.dp,
        color = MaterialTheme.colorScheme.surfaceBright,
        shape = shape
    )

    MaterialOutline.LIQUID -> if (LocalAdvancedMaterialsEnabled.current) {
        drawBackdrop(
            backdrop = emptyBackdrop(),
            shape = { shape },
            effects = {},
            highlight = { Highlight.Default },
            shadow = null,
            onDrawBackdrop = {}
        )
    } else {
        this
    }

    MaterialOutline.NONE -> this
}
