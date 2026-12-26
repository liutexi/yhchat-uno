// ============================================================
// Uno — CertificationBadge.kt
// 官方 / 地区 / 认证会话徽标：叠在头像右下角的小圆标。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 认证徽标：
 * 1 = 官方认证（绿色）、2 = 地区认证（蓝色）、其它 >0 = 已认证（灰色）。
 */
@Composable
fun CertificationBadge(
    level: Int,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    if (level <= 0) return
    val (badgeColor, label) = when (level) {
        1 -> Color(0xFF2FB344) to "官方认证"
        2 -> Color(0xFF3B82F6) to "地区认证"
        else -> Color(0xFF8A8A8A) to "已认证"
    }
    val outline = MaterialTheme.colorScheme.surfaceContainerLow
    Box(
        modifier = modifier
            .size(size)
            .background(badgeColor, CircleShape)
            .border(1.5.dp, outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = label,
            tint = Color.White,
            modifier = Modifier.size(size * 0.62f)
        )
    }
}
