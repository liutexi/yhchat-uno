// ============================================================
// Uno — UnoMochiThemeColors.kt
// 以 Mochi 的 ThemeController / 种子色生成 Uno 主题配色，
// 并把 Mochi 主题令牌挂到 Uno 根部，让所有 Mochi 组件与 Material3 同色。
// ============================================================
package com.uno.yhchat.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import ui.feice.mochi.theme.ColorSchemeMode
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.PaletteStyle
import ui.feice.mochi.theme.ThemeController

/** 0L 表示使用 Uno 内置紫色配色，而非用户自定义种子色 */
const val UNO_DEFAULT_SEED_COLOR = 0L
const val UNO_DEFAULT_PALETTE_STYLE = "TonalSpot"

/** 设置页提供的配色风格选项（与 Mochi PaletteStyle 一一对应） */
val UNO_PALETTE_STYLES = listOf(
    "TonalSpot", "Expressive", "Vibrant", "Content", "Fidelity", "Neutral"
)

val UNO_PALETTE_STYLE_LABELS = listOf("柔和", "明快", "鲜艳", "内容", "保真", "中性")

fun unoPaletteStyleOf(name: String): PaletteStyle = when (name) {
    "Expressive" -> PaletteStyle.Expressive
    "Vibrant" -> PaletteStyle.Vibrant
    "Content" -> PaletteStyle.Content
    "Fidelity" -> PaletteStyle.Fidelity
    "Neutral" -> PaletteStyle.Neutral
    else -> PaletteStyle.TonalSpot
}

/** 当前生效的种子色：0L 映射到 Uno 内置紫色 */
fun unoSeedColorOf(seedColor: Long): Color =
    if (seedColor != UNO_DEFAULT_SEED_COLOR) Color(seedColor) else UnoPrimary

/** 根据持久化偏好创建 Mochi 主题控制器（深浅由调用方传入，不取系统深浅以外的状态） */
@Composable
fun unoThemeController(
    seedColor: Long = UNO_DEFAULT_SEED_COLOR,
    paletteStyle: String = UNO_DEFAULT_PALETTE_STYLE,
    useWallpaper: Boolean = false,
    contrastLevel: Double = 0.0,
    pureBlackDark: Boolean = false,
    tonalSurfaces: Boolean = false
): ThemeController = remember(
    seedColor, paletteStyle, useWallpaper, contrastLevel, pureBlackDark, tonalSurfaces
) {
    ThemeController(
        colorSchemeMode = if (useWallpaper) ColorSchemeMode.MonetSystem else ColorSchemeMode.System,
        keyColor = unoSeedColorOf(seedColor),
        paletteStyle = unoPaletteStyleOf(paletteStyle),
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark
    ).apply {
        this.tonalSurfaces = tonalSurfaces
    }
}

/** 按指定深浅生成 Mochi 配色（含壁纸色、对比度、纯黑、带色表面） */
@Composable
fun unoMochiColorScheme(controller: ThemeController, dark: Boolean): MochiColorScheme =
    controller.colorScheme(isDark = dark)

/** 把 Mochi 的 37 个语义色映射到 Material3 ColorScheme */
fun MochiColorScheme.toUnoMaterialColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest
    )
}

/** 按主题模式 / 种子色 / 风格 / 高级参数生成配色（供设置页预览卡局部套用，效果与全局一致） */
@Composable
internal fun unoColorSchemeFor(
    themeMode: String,
    seedColor: Long = UNO_DEFAULT_SEED_COLOR,
    paletteStyle: String = UNO_DEFAULT_PALETTE_STYLE,
    useWallpaper: Boolean = false,
    contrastLevel: Double = 0.0,
    pureBlackDark: Boolean = false,
    tonalSurfaces: Boolean = false
): ColorScheme {
    val controller = unoThemeController(
        seedColor = seedColor,
        paletteStyle = paletteStyle,
        useWallpaper = useWallpaper,
        contrastLevel = contrastLevel,
        pureBlackDark = pureBlackDark,
        tonalSurfaces = tonalSurfaces
    )
    return controller.colorScheme(isDark = themeMode != ThemeMode.LIGHT).toUnoMaterialColorScheme()
}
