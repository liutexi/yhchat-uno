// ============================================================
// Uno — BrandLogo.kt
// App 内品牌图标：Material 3 官方 chat 图标 + 主题色填充。
// 取代原先的白底位图——白底在深色主题下会是一块刺眼白方块。
// 底框用 primaryContainer、气泡用 primary，深浅色主题自动协调。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uno.yhchat.R

/**
 * Uno 品牌图标，颜色跟随当前 Material 主题。
 * - 深色主题：primaryContainer 底框 + 淡紫 primary 气泡
 * - 浅色主题：浅紫 primaryContainer 底框 + 深紫 primary 气泡
 * 这样两种主题下都协调，不再有深色底上的白方块。
 *
 * @param size 整体边长；气泡约占 62%，与桌面图标观感一致
 */
@Composable
fun BrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(size)
            .background(colors.primaryContainer, RoundedCornerShape(size * 0.22f)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.ic_uno_chat),
            contentDescription = "Uno",
            modifier = Modifier.size(size * 0.62f),
            // 用主题 primary 给气泡着色；vector 里填的白色会被整体覆盖
            colorFilter = ColorFilter.tint(colors.primary)
        )
    }
}
