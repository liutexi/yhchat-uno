// ============================================================
// Uno — Theme.kt
// Material 3 Expressive 风格：紫色深色主题，强制 Dark。
// 只用官方 material3 组件，不依赖第三方主题库。
// ============================================================
package com.uno.yhchat.ui.theme

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
 * 主题色板：key → 种子色。default 保留 Uno 原生紫，其余用 buildCustomColorScheme 派生整套配色。
 * 参照 Murexide 的色板组织，颜色取各色的代表性主色。
 */
private val ThemeColorSeeds: Map<String, Color> = mapOf(
    "purple" to Color(0xFF6750A4),
    "blue" to Color(0xFF3B6FD4),
    "green" to Color(0xFF2E8B57),
    "orange" to Color(0xFFE07B39),
    "red" to Color(0xFFD3443C),
    "teal" to Color(0xFF00897B),
    "pink" to Color(0xFFD1588A),
    "indigo" to Color(0xFF3F51B5),
    "brown" to Color(0xFF795548),
    "gray" to Color(0xFF607D8B)
)

/** 色板展示顺序（default 放首位） */
val ThemeColorOptions: List<Pair<String, String>> = listOf(
    "default" to "默认紫",
    "purple" to "紫色",
    "blue" to "蓝色",
    "green" to "绿色",
    "orange" to "橙色",
    "red" to "红色",
    "teal" to "青色",
    "pink" to "粉色",
    "indigo" to "靛蓝",
    "brown" to "棕色",
    "gray" to "灰色"
)

/** 主题色对应的主色（用于预览圆点/角标），default 用 Uno 原生紫 */
fun themeColorSeed(key: String): Color = ThemeColorSeeds[key] ?: UnoLightPrimary

/** 按主题色 + 深浅模式生成目标配色 */
internal fun themeColorScheme(colorKey: String, dark: Boolean): ColorScheme {
    val base = if (dark) UnoColorScheme else UnoLightColorScheme
    val seed = ThemeColorSeeds[colorKey] ?: return base
    return buildCustomColorScheme(base = base, customColor = seed, isDay = !dark)
}

/**
 * 主题切换柔和过渡：用单个进度动画在「起始配色」和「目标配色」间插值。
 * Uno 的两套配色是稳定单例，故用引用相等判断是否发生变化。
 */
@Composable
private fun animateColorScheme(target: ColorScheme, durationMs: Int): ColorScheme {
    var from by remember { mutableStateOf(target) }
    var to by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target) {
        if (target !== to) {
            // 若上一次动画未结束，from 取当前插值结果，避免跳变
            if (progress.value < 1f) from = lerpColorScheme(from, to, progress.value)
            to = target
            progress.snapTo(0f)
            if (durationMs <= 0) {
                progress.snapTo(1f)
                from = target
            } else {
                progress.animateTo(1f, animationSpec = tween(durationMs))
                from = target
            }
        }
    }

    val fraction = progress.value
    return if (fraction >= 1f) to else lerpColorScheme(from, to, fraction)
}

/** 逐字段线性插值两套配色（Color 分量 lerp）。 */
private fun lerpColorScheme(a: ColorScheme, b: ColorScheme, f: Float): ColorScheme = a.copy(
    primary = lerp(a.primary, b.primary, f),
    onPrimary = lerp(a.onPrimary, b.onPrimary, f),
    primaryContainer = lerp(a.primaryContainer, b.primaryContainer, f),
    onPrimaryContainer = lerp(a.onPrimaryContainer, b.onPrimaryContainer, f),
    inversePrimary = lerp(a.inversePrimary, b.inversePrimary, f),
    secondary = lerp(a.secondary, b.secondary, f),
    onSecondary = lerp(a.onSecondary, b.onSecondary, f),
    secondaryContainer = lerp(a.secondaryContainer, b.secondaryContainer, f),
    onSecondaryContainer = lerp(a.onSecondaryContainer, b.onSecondaryContainer, f),
    tertiary = lerp(a.tertiary, b.tertiary, f),
    onTertiary = lerp(a.onTertiary, b.onTertiary, f),
    tertiaryContainer = lerp(a.tertiaryContainer, b.tertiaryContainer, f),
    onTertiaryContainer = lerp(a.onTertiaryContainer, b.onTertiaryContainer, f),
    background = lerp(a.background, b.background, f),
    onBackground = lerp(a.onBackground, b.onBackground, f),
    surface = lerp(a.surface, b.surface, f),
    onSurface = lerp(a.onSurface, b.onSurface, f),
    surfaceVariant = lerp(a.surfaceVariant, b.surfaceVariant, f),
    onSurfaceVariant = lerp(a.onSurfaceVariant, b.onSurfaceVariant, f),
    surfaceTint = lerp(a.surfaceTint, b.surfaceTint, f),
    inverseSurface = lerp(a.inverseSurface, b.inverseSurface, f),
    inverseOnSurface = lerp(a.inverseOnSurface, b.inverseOnSurface, f),
    error = lerp(a.error, b.error, f),
    onError = lerp(a.onError, b.onError, f),
    errorContainer = lerp(a.errorContainer, b.errorContainer, f),
    onErrorContainer = lerp(a.onErrorContainer, b.onErrorContainer, f),
    outline = lerp(a.outline, b.outline, f),
    outlineVariant = lerp(a.outlineVariant, b.outlineVariant, f),
    scrim = lerp(a.scrim, b.scrim, f),
    surfaceDim = lerp(a.surfaceDim, b.surfaceDim, f),
    surfaceBright = lerp(a.surfaceBright, b.surfaceBright, f),
    surfaceContainerLowest = lerp(a.surfaceContainerLowest, b.surfaceContainerLowest, f),
    surfaceContainerLow = lerp(a.surfaceContainerLow, b.surfaceContainerLow, f),
    surfaceContainer = lerp(a.surfaceContainer, b.surfaceContainer, f),
    surfaceContainerHigh = lerp(a.surfaceContainerHigh, b.surfaceContainerHigh, f),
    surfaceContainerHighest = lerp(a.surfaceContainerHighest, b.surfaceContainerHighest, f)
)

/**
 * Uno 应用主题。
 *
 * @param themeMode "dark"（默认）/ "light" / "system"，来自设置页，持久化在 DataStore。
 * @param glassBlur 液态玻璃模糊强度倍率，来自设置页；0=不模糊，1=标准，2=强。
 * @param fontFamily 自定义字体；null = 系统字体。
 * @param fontScale 字体大小倍率；1f = 标准。
 * @param themeTransitionMs 深/浅色切换过渡时长（毫秒）；0 = 立即切换。
 */
@Composable
fun UnoTheme(
    themeMode: String = ThemeMode.DARK,
    glassBlur: Float = 1f,
    fontFamily: FontFamily? = null,
    fontScale: Float = 1f,
    themeTransitionMs: Int = 420,
    themeColor: String = "default",
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> true
    }
    // 注意：自定义主题色每次调用 themeColorScheme 都会 new 一个 ColorScheme；
    // 若 key 不稳定，animateColorScheme 的 LaunchedEffect(target) 会在每帧重组时重启动画，
    // 造成整棵界面树无限动画/消息抽搐。这里按主题色 + 深浅模式缓存目标配色，保证引用稳定。
    val targetScheme = remember(themeColor, dark) { themeColorScheme(themeColor, dark) }
    // 深/浅色切换时对整套配色做插值，柔和过渡而非瞬间跳变
    val colorScheme = animateColorScheme(targetScheme, themeTransitionMs)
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
        typography = remember(fontFamily, fontScale) { unoTypography(fontFamily, fontScale) },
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

/**
 * 按主题模式取 Uno 的配色方案（供设置页做深/浅色预览时局部套用）。
 * SYSTEM 在此按「深色」近似；真正的系统跟随仍由 UnoTheme 处理。
 */
internal fun unoColorSchemeFor(themeMode: String): ColorScheme =
    if (themeMode == ThemeMode.LIGHT) UnoLightColorScheme else UnoColorScheme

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
