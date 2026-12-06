// ============================================================
// Uno — SendButton.kt
// 极简发送按钮：极光青底 + 黑色发送图标 + 4dp 小圆角
// 可用于聊天输入栏；登录按钮在 LoginScreen 中按规范使用无圆角样式
// ============================================================
package com.uno.yhchat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.uno.yhchat.ui.theme.UnoOnPrimary
import com.uno.yhchat.ui.theme.UnoPrimary

/**
 * 极简发送按钮。
 * @param enabled 是否可点击；禁用时降低透明度
 * @param onClick 点击回调
 */
@Composable
fun SendButton(
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(RoundedCornerShape(4.dp))        // 极小圆角，符合极简几何规范
            .background(if (enabled) UnoPrimary else UnoPrimary.copy(alpha = 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "发送",
            tint = UnoOnPrimary,                    // 黑色图标
            modifier = Modifier.size(20.dp)
        )
    }
}
