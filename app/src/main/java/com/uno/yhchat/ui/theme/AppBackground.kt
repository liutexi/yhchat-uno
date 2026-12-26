// ============================================================
// Uno — AppBackground.kt
// 聊天背景「应用范围 = 所有页面」时，给各主页面提供统一的半透明底色，
// 让铺在 MainScreen 最底层的背景图能透出来，同时保证文字可读。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

/** 是否把背景图应用到所有页面（由 MainScreen 根据背景范围 + 背景 URL 提供） */
val LocalAppBackgroundEnabled = compositionLocalOf { false }

/** 页面底色：启用全局背景时半透明透出底图，否则为纯色 */
@Composable
fun pageBackgroundColor(fallback: Color = MaterialTheme.colorScheme.background): Color =
    if (LocalAppBackgroundEnabled.current) fallback.copy(alpha = 0.58f) else fallback
