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

// ---- 表面容器层级（深色，从背景 #141218 逐级提亮）----
val UnoSurfaceDim = Color(0xFF141218)
val UnoSurfaceBright = Color(0xFF3B383E)
val UnoSurfaceContainerLowest = Color(0xFF0F0D13)
val UnoSurfaceContainerLow = Color(0xFF1D1B20)
val UnoSurfaceContainer = Color(0xFF211F26)
val UnoSurfaceContainerHigh = Color(0xFF2B2930)
val UnoSurfaceContainerHighest = Color(0xFF36343B)

// ---- 描边 / 分割线 ----
val UnoOutline = Color(0xFF938F99)
val UnoOutlineVariant = Color(0xFF49454F)

// ---- 错误 ----
val UnoError = Color(0xFFF2B8B5)
val UnoOnError = Color(0xFF601410)
val UnoErrorContainer = Color(0xFF8C1D18)
val UnoOnErrorContainer = Color(0xFFF9DEDC)

// ---- 浅色（M3 baseline 紫，Light 模式取值） ----
val UnoLightPrimary = Color(0xFF6750A4)
val UnoLightOnPrimary = Color(0xFFFFFFFF)
val UnoLightPrimaryContainer = Color(0xFFEADDFF)
val UnoLightOnPrimaryContainer = Color(0xFF21005D)

val UnoLightSecondary = Color(0xFF625B71)
val UnoLightOnSecondary = Color(0xFFFFFFFF)
val UnoLightSecondaryContainer = Color(0xFFE8DEF8)
val UnoLightOnSecondaryContainer = Color(0xFF1D192B)

val UnoLightTertiary = Color(0xFF7D5260)
val UnoLightOnTertiary = Color(0xFFFFFFFF)

val UnoLightBackground = Color(0xFFFEF7FF)
val UnoLightOnBackground = Color(0xFF1D1B20)
val UnoLightSurface = Color(0xFFFEF7FF)
val UnoLightOnSurface = Color(0xFF1D1B20)
val UnoLightSurfaceVariant = Color(0xFFE7E0EC)
val UnoLightOnSurfaceVariant = Color(0xFF49454F)

// ---- 表面容器层级（浅色）----
val UnoLightSurfaceDim = Color(0xFFDED8E1)
val UnoLightSurfaceBright = Color(0xFFFEF7FF)
val UnoLightSurfaceContainerLowest = Color(0xFFFFFFFF)
val UnoLightSurfaceContainerLow = Color(0xFFF7F2FA)
val UnoLightSurfaceContainer = Color(0xFFF3EDF7)
val UnoLightSurfaceContainerHigh = Color(0xFFECE6F0)
val UnoLightSurfaceContainerHighest = Color(0xFFE6E0E9)

val UnoLightOutline = Color(0xFF79747E)
val UnoLightOutlineVariant = Color(0xFFCAC4D0)

val UnoLightError = Color(0xFFB3261E)
val UnoLightOnError = Color(0xFFFFFFFF)
val UnoLightErrorContainer = Color(0xFFF9DEDC)
val UnoLightOnErrorContainer = Color(0xFF410E0B)
