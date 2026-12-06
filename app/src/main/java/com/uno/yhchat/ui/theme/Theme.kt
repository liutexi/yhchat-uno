// ============================================================
// Uno — Theme.kt
// 注入 Dark Mode 配色到 Material 3 配色方案。
// 关键：本应用强制 Dark Mode，不跟随系统、不提供亮色切换。
// ============================================================
package com.uno.yhchat.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import ui.feice.mochi.theme.Color as MochiColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.darkColorScheme

// Material 3 深色配色方案：把 Uno 规范色注入到各个语义槽位
private val UnoDarkColorScheme = darkColorScheme(
    primary = UnoPrimary,                    // 主高亮：极光青
    onPrimary = UnoOnPrimary,                // 主色上的内容：黑色
    primaryContainer = UnoPrimaryDim,
    onPrimaryContainer = UnoTextPrimary,

    secondary = UnoPrimary,
    onSecondary = UnoOnPrimary,

    error = UnoError,                        // 错误/强调：珊瑚红
    onError = UnoTextPrimary,

    background = UnoBackground,              // 背景底色
    onBackground = UnoTextPrimary,           // 主文字
    surface = UnoSurface,                    // 卡片 / 输入框 / 接收气泡
    onSurface = UnoTextPrimary,
    surfaceVariant = UnoSurface,
    onSurfaceVariant = UnoTextSecondary,     // 次要文字

    outline = UnoDivider,
    outlineVariant = UnoDivider,
    scrim = UnoOverlay,
)

// 形状：极简几何，全局统一 4dp 小圆角，拒绝默认大圆角
private val UnoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

/**
 * Uno 应用主题。
 * @param darkTheme 保留参数以符合 MaterialTheme 习惯，但内部强制 Dark；
 *                  传 false 也会被忽略，确保全局只有深色一种形态。
 * @param content 被主题包裹的 Compose 内容
 */
@Composable
fun UnoTheme(
    darkTheme: Boolean = true, // 强制深色：默认值即为 true，调用方无需关心系统设置
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = UnoBackground.toArgb()
            window.navigationBarColor = UnoBackground.toArgb()
            // 状态栏图标用浅色（深色底需要白色图标）
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = UnoDarkColorScheme,    // 无论 darkTheme 传什么，都只用深色方案
        typography = Typography(),
        shapes = UnoShapes,
        content = content
    )
}

/**
 * Mochi 主题（Material 3 Expressive 配色 + iOS 26 动效）。
 * 只给登录页这类用 mochi 组件的界面使用；聊天页仍走 [UnoTheme]。
 *
 * 颜色用字面量而不是引用 [UnoPrimary]：mochi 的 Color 与 Compose 的 Color
 * 来自不同包，直接写字面量可以避免类型转换问题，取值与 Color.kt 保持一致。
 */
@Composable
fun UnoMochiTheme(content: @Composable () -> Unit) {
    val scheme = remember {
        darkColorScheme(
            keyColor = MochiColor(0xFF2FB8C6),   // 极光青作为种子色
            style = PaletteStyle.Expressive,
            contrastLevel = 0.2
        ).copy(
            primary = MochiColor(0xFF2FB8C6),
            onPrimary = MochiColor(0xFF000000),
            error = MochiColor(0xFFFF5E5E),
            background = MochiColor(0xFF0F172A),
            onBackground = MochiColor(0xFFFFFFFF),
            surface = MochiColor(0xFF0F172A),
            onSurface = MochiColor(0xFFFFFFFF),
            surfaceVariant = MochiColor(0xFF1E293B),
            onSurfaceVariant = MochiColor(0xFF94A3B8),
            outline = MochiColor(0xFF334155),
            outlineVariant = MochiColor(0xFF334155)
        )
    }
    MochiTheme(colors = scheme, content = content)
}
