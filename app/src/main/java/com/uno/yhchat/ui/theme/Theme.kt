// ============================================================
// Uno — Theme.kt
// Material 3 Expressive 风格，支持跟随系统 / 浅色 / 深色。
// ============================================================
package com.uno.yhchat.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import ui.feice.mochi.theme.LocalMochiTonalSurfaces
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.defaultMotionScheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

/** 把 Uno 当前生效的 Mochi 配色显式挂到根节点，供独立浮层（如 InWindowOverlay）透传使用 */
val LocalUnoMochiScheme = staticCompositionLocalOf<MochiColorScheme?> { null }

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
// fontScale 按比例缩放字号与行高，实现全局字体大小调节。
private fun unoTypography(fontFamily: FontFamily?, fontScale: Float): Typography {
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
    // 逐样式应用字体 + 缩放字号/行高
    fun TextStyle.applyAll(): TextStyle = copy(
        fontFamily = fontFamily ?: this.fontFamily,
        fontSize = fontSize * fontScale,
        lineHeight = lineHeight * fontScale
    )
    return base.copy(
        displayLarge = base.displayLarge.applyAll(),
        displayMedium = base.displayMedium.applyAll(),
        displaySmall = base.displaySmall.applyAll(),
        headlineLarge = base.headlineLarge.applyAll(),
        headlineMedium = base.headlineMedium.applyAll(),
        headlineSmall = base.headlineSmall.applyAll(),
        titleLarge = base.titleLarge.applyAll(),
        titleMedium = base.titleMedium.applyAll(),
        titleSmall = base.titleSmall.applyAll(),
        bodyLarge = base.bodyLarge.applyAll(),
        bodyMedium = base.bodyMedium.applyAll(),
        bodySmall = base.bodySmall.applyAll(),
        labelLarge = base.labelLarge.applyAll(),
        labelMedium = base.labelMedium.applyAll(),
        labelSmall = base.labelSmall.applyAll()
    )
}

/**
 * Uno 应用主题。
 *
 * @param themeMode "dark"（默认）/ "light" / "system"，来自设置页，持久化在 DataStore。
 * @param glassBlur 液态玻璃模糊强度倍率，来自设置页；0=不模糊，1=标准，2=强。
 * @param fontFamily 自定义字体；null = 系统字体。
 * @param fontScale 字体大小倍率；1f = 标准。
 * @param themeTransitionMs 深/浅色切换过渡时长（毫秒）；0 = 立即切换。
 * @param themeSeedColor 自定义主题种子色（ARGB Long）；0 = Uno 内置紫色配色。
 * @param paletteStyle Mochi 配色风格（TonalSpot / Expressive / Vibrant / Content / Fidelity / Neutral）。
 * @param useWallpaper 是否优先取系统壁纸主色（Android 12+ Monet）。
 * @param contrastLevel 对比度调节（-0.5 ~ 1.0，0 为标准）。
 * @param pureBlackDark 深色模式下使用纯黑背景。
 * @param tonalSurfaces 浅色模式下表面带主题色调。
 */
@Composable
fun UnoTheme(
    themeMode: String = ThemeMode.DARK,
    glassBlur: Float = 1f,
    fontFamily: FontFamily? = null,
    fontScale: Float = 1f,
    themeTransitionMs: Int = 420,
    themeSeedColor: Long = UNO_DEFAULT_SEED_COLOR,
    paletteStyle: String = UNO_DEFAULT_PALETTE_STYLE,
    useWallpaper: Boolean = false,
    contrastLevel: Double = 0.0,
    pureBlackDark: Boolean = false,
    tonalSurfaces: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    val controller = unoThemeController(
        seedColor = themeSeedColor,
        paletteStyle = paletteStyle,
        useWallpaper = useWallpaper,
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark,
        tonalSurfaces = tonalSurfaces
    )
    val mochiScheme = unoMochiColorScheme(controller, dark)
    val colorScheme = mochiScheme.toUnoMaterialColorScheme()
    // 直接按当前 dark 计算配色：不经过任何中间动画状态，避免揭示动画/插值动画
    // 捕获异常时把旧深浅色画面永久冻结，导致切换「看起来没反应」。
    LaunchedEffect(themeMode, dark) {
        android.util.Log.d(
            "UnoTheme",
            "themeMode=$themeMode dark=$dark bg=#${Integer.toHexString(colorScheme.background.toArgb())}"
        )
    }
    // 普通材质毛玻璃（haze）在 API<31 的降级截图缓存，按主题生命周期保持
    val legacyBlurRegistry = remember { LegacyBlurRegistry() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // 全页边到边：状态栏 / 导航栏透明，让全局背景与页面底色一直铺到屏幕边缘，
            // 同时主题级的深浅图标适配保留（浅色主题深色图标，深色主题浅色图标）
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            // 浅色主题下状态栏图标要变深，否则白底白字看不见
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    val typography = remember(fontFamily, fontScale) { unoTypography(fontFamily, fontScale) }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = UnoShapes,
        typography = typography,
        content = {
            // 把 Mochi 主题令牌挂到 Uno 根部，所有 Mochi 组件跟随 Uno 主题色与深浅色
            MochiHostTheme(
                colors = mochiScheme,
                textStyles = defaultTextStyles(),
                shapes = defaultShapes(),
                motionScheme = defaultMotionScheme(),
                contentColor = colorScheme.onBackground,
                textStyle = typography.bodyLarge
            ) {
                // 液态玻璃材质：轮廓样式、模糊倍率、高级材质开关
                CompositionLocalProvider(
                    // 根节点没有 Surface，这里统一提供内容色，避免深色下默认黑字
                    LocalContentColor provides colorScheme.onBackground,
                    LocalMaterialOutline provides MaterialOutline.STROKE,
                    LocalAdvancedMaterialsEnabled provides true,
                    LocalLegacyBlurRegistry provides legacyBlurRegistry,
                    LocalLiquidGlassBlur provides glassBlur,
                    LocalMochiTonalSurfaces provides tonalSurfaces,
                    LocalUnoMochiScheme provides mochiScheme
                ) {
                    content()
                }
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
    /** Murexide：四分之一圆尾巴 + 组内粘连 + 悬浮头像 */
    const val MX = "mx"
}
