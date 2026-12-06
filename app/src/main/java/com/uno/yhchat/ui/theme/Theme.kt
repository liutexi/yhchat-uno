// ============================================================
// Uno — Theme.kt
// Material 3 Expressive 风格：紫色深色主题，强制 Dark。
// 只用官方 material3 组件，不依赖第三方主题库。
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val UnoColorScheme = darkColorScheme(
    primary = UnoPrimary,
    onPrimary = UnoOnPrimary,
    primaryContainer = UnoPrimaryContainer,
    onPrimaryContainer = UnoOnPrimaryContainer,

    secondary = UnoSecondary,
    onSecondary = UnoOnSecondary,
    secondaryContainer = UnoSecondaryContainer,
    onSecondaryContainer = UnoOnSecondaryContainer,

    tertiary = UnoTertiary,
    onTertiary = UnoOnTertiary,

    background = UnoBackground,
    onBackground = UnoOnBackground,
    surface = UnoSurface,
    onSurface = UnoOnSurface,
    surfaceVariant = UnoSurfaceVariant,
    onSurfaceVariant = UnoOnSurfaceVariant,

    outline = UnoOutline,
    outlineVariant = UnoOutlineVariant,

    error = UnoError,
    onError = UnoOnError,
    errorContainer = UnoErrorContainer,
    onErrorContainer = UnoOnErrorContainer,
)

// 形状：统一 4dp 小圆角，保持几何感
private val UnoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

// 排版：标题收紧字距、加大字重；正文保持默认
private val UnoTypography = Typography().let { base ->
    base.copy(
        displaySmall = TextStyle(
            fontSize = 40.sp,
            lineHeight = 44.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-1.5).sp
        ),
        headlineSmall = base.headlineSmall.copy(
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.2).sp
        ),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
        labelLarge = base.labelLarge.copy(letterSpacing = 0.sp)
    )
}

/**
 * Uno 应用主题：强制深色，不跟随系统。
 */
@Composable
fun UnoTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = UnoBackground.toArgb()
            window.navigationBarColor = UnoBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = UnoColorScheme,
        shapes = UnoShapes,
        typography = UnoTypography,
        content = content
    )
}
