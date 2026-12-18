// ============================================================
// Uno — Theme.kt
// Material 3 Expressive 风格：紫色深色主题，强制 Dark。
// 只用官方 material3 组件，不依赖第三方主题库。
// ============================================================
package com.uno.yhchat.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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

    surfaceDim = UnoSurfaceDim,
    surfaceBright = UnoSurfaceBright,
    surfaceContainerLowest = UnoSurfaceContainerLowest,
    surfaceContainerLow = UnoSurfaceContainerLow,
    surfaceContainer = UnoSurfaceContainer,
    surfaceContainerHigh = UnoSurfaceContainerHigh,
    surfaceContainerHighest = UnoSurfaceContainerHighest,

    error = UnoError,
    onError = UnoOnError,
    errorContainer = UnoErrorContainer,
    onErrorContainer = UnoOnErrorContainer,
)

private val UnoLightColorScheme = lightColorScheme(
    primary = UnoLightPrimary,
    onPrimary = UnoLightOnPrimary,
    primaryContainer = UnoLightPrimaryContainer,
    onPrimaryContainer = UnoLightOnPrimaryContainer,

    secondary = UnoLightSecondary,
    onSecondary = UnoLightOnSecondary,
    secondaryContainer = UnoLightSecondaryContainer,
    onSecondaryContainer = UnoLightOnSecondaryContainer,

    tertiary = UnoLightTertiary,
    onTertiary = UnoLightOnTertiary,

    background = UnoLightBackground,
    onBackground = UnoLightOnBackground,
    surface = UnoLightSurface,
    onSurface = UnoLightOnSurface,
    surfaceVariant = UnoLightSurfaceVariant,
    onSurfaceVariant = UnoLightOnSurfaceVariant,

    outline = UnoLightOutline,
    outlineVariant = UnoLightOutlineVariant,

    surfaceDim = UnoLightSurfaceDim,
    surfaceBright = UnoLightSurfaceBright,
    surfaceContainerLowest = UnoLightSurfaceContainerLowest,
    surfaceContainerLow = UnoLightSurfaceContainerLow,
    surfaceContainer = UnoLightSurfaceContainer,
    surfaceContainerHigh = UnoLightSurfaceContainerHigh,
    surfaceContainerHighest = UnoLightSurfaceContainerHighest,

    error = UnoLightError,
    onError = UnoLightOnError,
    errorContainer = UnoLightErrorContainer,
    onErrorContainer = UnoLightOnErrorContainer,
)

// 形状：统一 4dp 小圆角，保持几何感
private val UnoShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(4.dp),
)

// 排版：标题收紧字距、加大字重；正文保持默认。
// fontFamily 非空时把自定义字体应用到全部 15 个 TextStyle，实现全局换字体。
private fun unoTypography(fontFamily: FontFamily?): Typography {
    val base = Typography().let { base ->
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
    if (fontFamily == null) return base
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = fontFamily),
        displayMedium = base.displayMedium.copy(fontFamily = fontFamily),
        displaySmall = base.displaySmall.copy(fontFamily = fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = fontFamily),
        headlineMedium = base.headlineMedium.copy(fontFamily = fontFamily),
        headlineSmall = base.headlineSmall.copy(fontFamily = fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = fontFamily),
        titleSmall = base.titleSmall.copy(fontFamily = fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = fontFamily),
        labelSmall = base.labelSmall.copy(fontFamily = fontFamily)
    )
}

/**
 * Uno 应用主题。
 *
 * @param themeMode "dark"（默认）/ "light" / "system"，来自设置页，持久化在 DataStore。
 * @param glassBlur 液态玻璃模糊强度倍率，来自设置页；0=不模糊，1=标准，2=强。
 * @param fontFamily 自定义字体；null = 系统字体。
 */
@Composable
fun UnoTheme(
    themeMode: String = ThemeMode.DARK,
    glassBlur: Float = 1f,
    fontFamily: FontFamily? = null,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    val colorScheme = if (dark) UnoColorScheme else UnoLightColorScheme
    // 普通材质毛玻璃（haze）在 API<31 的降级截图缓存，按主题生命周期保持
    val legacyBlurRegistry = remember { LegacyBlurRegistry() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = colorScheme.background.toArgb()
            window.navigationBarColor = colorScheme.background.toArgb()
            // 浅色主题下状态栏图标要变深，否则白底白字看不见
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = UnoShapes,
        typography = remember(fontFamily) { unoTypography(fontFamily) },
        content = {
            // 液态玻璃材质：轮廓样式、模糊倍率、高级材质开关
            CompositionLocalProvider(
                // 根节点没有 Surface，这里统一提供内容色，避免深色下默认黑字
                LocalContentColor provides colorScheme.onBackground,
                LocalMaterialOutline provides MaterialOutline.STROKE,
                LocalAdvancedMaterialsEnabled provides true,
                LocalLegacyBlurRegistry provides legacyBlurRegistry,
                LocalLiquidGlassBlur provides glassBlur
            ) {
                content()
            }
        }
    )
}

/** 主题模式取值，设置页与主题共用，避免各写各的字符串 */
object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"
}

/** 聊天气泡风格取值，设置页与聊天页共用 */
object BubbleStyle {
    /** 经典：18dp 大圆角 + 粘连角 + 小尾巴 + 悬浮头像 */
    const val CLASSIC = "classic"
    /** Uno 原创：单侧收角卡片 + 三角尾巴 + 柔和阴影 + 行内头像（不抄悬浮头像） */
    const val UNO = "uno"
}
