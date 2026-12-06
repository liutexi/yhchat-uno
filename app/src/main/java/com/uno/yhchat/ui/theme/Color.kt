// ============================================================
// Uno — Color.kt
// 配色：Material 3 Expressive 紫色（Dark only）
// 深紫黑底 + 淡紫主色，饱和度克制，不用渐变/发光
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.ui.graphics.Color

// ---- 主色（M3 baseline 紫，Dark 模式取值） ----
val UnoPrimary = Color(0xFFD0BCFF)          // 主高亮：淡紫
val UnoOnPrimary = Color(0xFF381E72)        // 主色上的文字/图标：深紫
val UnoPrimaryContainer = Color(0xFF4F378B) // 主色容器：实心紫块
val UnoOnPrimaryContainer = Color(0xFFEADDFF)

// ---- 次色 / 第三色 ----
val UnoSecondary = Color(0xFFCCC2DC)
val UnoOnSecondary = Color(0xFF332D41)
val UnoSecondaryContainer = Color(0xFF4A4458)
val UnoOnSecondaryContainer = Color(0xFFE8DEF8)
val UnoTertiary = Color(0xFFEFB8C8)
val UnoOnTertiary = Color(0xFF492532)

// ---- 背景与表面 ----
val UnoBackground = Color(0xFF141218)       // 背景：深紫黑
val UnoOnBackground = Color(0xFFE6E0E9)
val UnoSurface = Color(0xFF141218)
val UnoOnSurface = Color(0xFFE6E0E9)
val UnoSurfaceVariant = Color(0xFF49454F)   // 输入框 / 卡片
val UnoOnSurfaceVariant = Color(0xFFCAC4D0) // 次要文字

// ---- 描边 / 分割线 ----
val UnoOutline = Color(0xFF938F99)
val UnoOutlineVariant = Color(0xFF49454F)

// ---- 错误 ----
val UnoError = Color(0xFFF2B8B5)
val UnoOnError = Color(0xFF601410)
val UnoErrorContainer = Color(0xFF8C1D18)
val UnoOnErrorContainer = Color(0xFFF9DEDC)
