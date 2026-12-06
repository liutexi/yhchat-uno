// ============================================================
// Uno — Color.kt
// 设计规范：强制 Dark Mode，极简几何，小圆角
// 所有颜色集中在此定义，UI 各层只引用这里的语义色
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.ui.graphics.Color

// ---- 规范色板（严格对应设计文档） ----
val UnoBackground = Color(0xFF0F172A)      // 背景底色：深蓝黑
val UnoPrimary = Color(0xFF2FB8C6)         // 主高亮：极光青（按钮、发送气泡）
val UnoError = Color(0xFFFF5E5E)           // 强调色：珊瑚红（未读红点、错误提示）
val UnoTextPrimary = Color(0xFFFFFFFF)     // 文字主色
val UnoTextSecondary = Color(0xFF94A3B8)   // 次要文字
val UnoSurface = Color(0xFF1E293B)         // 输入框 / 卡片 / 接收气泡背景

// ---- 语义扩展色（由规范色派生，保证整体协调） ----
val UnoPrimaryDim = Color(0xFF1F7D88)      // 主色的按压态
val UnoOnPrimary = Color(0xFF000000)       // 主色之上的文字/图标：黑色
val UnoDivider = Color(0xFF334155)         // 分割线
val UnoOverlay = Color(0x99000000)         // 遮罩层
