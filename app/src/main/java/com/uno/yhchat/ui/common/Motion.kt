// ============================================================
// Uno — Motion.kt
// 全应用的转场语汇，只在这里定义，页面里不再各写各的 tween。
//
// 两条铁律：
//  1) 有层级 / 有方向感的推进（会话进出、设置进出、底部 Tab）统一用方向感知
//     整屏推进：进场滑入 + 淡入，退场快速淡出让位，重列表也不掉帧。
//  2) 同层级的内容切换（登录方式、面板四态）用淡入淡出，不给方向感，
//     只给"内容被替换"的干净过渡。
//
// 动效风格由 MotionConfig 统一描述：预设、转场方向、缓动曲线、进场/退场/Tab
// 时长、位移距离、弹簧参数、按压缩放与触感，均可在「设置 → 动画」中自定义。
// 关闭时所有转场瞬时完成。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/** 动效预设：关闭 / 克制 / 标准 / 灵动 / 自定义 */
@Serializable
enum class MotionPreset {
    OFF, GENTLE, STANDARD, LIVELY, CUSTOM;

    val label: String
        get() = when (this) {
            OFF -> "关闭"
            GENTLE -> "克制"
            STANDARD -> "标准"
            LIVELY -> "灵动"
            CUSTOM -> "自定义"
        }
}

/** 页面 / 弹层转场方向 */
@Serializable
enum class MotionTransition {
    SLIDE_H, FADE, SLIDE_V, SCALE;

    val label: String
        get() = when (this) {
            SLIDE_H -> "横向平推"
            FADE -> "淡入淡出"
            SLIDE_V -> "纵向推入"
            SCALE -> "缩放淡入"
        }
}

/** 缓动曲线 */
@Serializable
enum class MotionEasing {
    EMPHASIZED, STANDARD, SNAPPY, LINEAR;

    val label: String
        get() = when (this) {
            EMPHASIZED -> "强调减速"
            STANDARD -> "标准平滑"
            SNAPPY -> "利落快切"
            LINEAR -> "线性"
        }
}

/**
 * 动效配置。
 * 第一参数保留 intensity 以兼容旧调用方 MotionConfig(1f)；
 * 其余字段均有默认值，设置页通过 JSON 持久化完整配置。
 */
@Serializable
data class MotionConfig(
    val intensity: Float = 1f,
    val preset: MotionPreset = MotionPreset.STANDARD,
    val transition: MotionTransition = MotionTransition.SLIDE_H,
    val easing: MotionEasing = MotionEasing.EMPHASIZED,
    val enterMs: Int = 120,
    val exitMs: Int = 110,
    val tabMs: Int = 100,
    val distanceDp: Int = 24,
    val dampingRatio: Float = 1f,
    val stiffnessScale: Float = 1f,
    val pressScale: Float = 0.94f,
    val haptics: Boolean = true
) {
    val enabled: Boolean get() = preset != MotionPreset.OFF && intensity > 0.01f

    companion object {
        val Default = MotionConfig()

        /** 由预设生成一套完整配置（只改预设时用） */
        fun fromPreset(preset: MotionPreset, current: MotionConfig = Default): MotionConfig =
            when (preset) {
                MotionPreset.OFF -> current.copy(preset = preset, intensity = 0f)
                MotionPreset.GENTLE -> current.copy(
                    preset = preset, intensity = 0.85f, transition = MotionTransition.SLIDE_H,
                    easing = MotionEasing.EMPHASIZED, enterMs = 100, exitMs = 90,
                    tabMs = 85, distanceDp = 14, dampingRatio = 1f, stiffnessScale = 0.85f,
                    pressScale = 0.97f, haptics = true
                )
                MotionPreset.STANDARD -> current.copy(
                    preset = preset, intensity = 1f, transition = MotionTransition.SLIDE_H,
                    easing = MotionEasing.EMPHASIZED, enterMs = 120, exitMs = 110,
                    tabMs = 100, distanceDp = 24, dampingRatio = 1f, stiffnessScale = 1f,
                    pressScale = 0.94f, haptics = true
                )
                MotionPreset.LIVELY -> current.copy(
                    preset = preset, intensity = 1.25f, transition = MotionTransition.SLIDE_H,
                    easing = MotionEasing.STANDARD, enterMs = 180, exitMs = 150,
                    tabMs = 140, distanceDp = 36, dampingRatio = 0.82f, stiffnessScale = 1.25f,
                    pressScale = 0.90f, haptics = true
                )
                MotionPreset.CUSTOM -> current.copy(preset = preset)
            }
    }
}

/** 全局动效配置，由主题层从设置读取后向下提供。 */
val LocalMotionConfig = staticCompositionLocalOf { MotionConfig.Default }

object Motion {

    private const val FADE_IN_MS = 180
    private const val FADE_OUT_MS = 120

    // Material 3 emphasized：进场减速、退场加速，干净利落不拖尾。
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val SnappyEasing: Easing = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)

    // ---------------- 强度驱动的规格工厂 ----------------

    /** 按当前缓动偏好取进场减速曲线。 */
    fun decelerate(config: MotionConfig = MotionConfig.Default): Easing = when (config.easing) {
        MotionEasing.EMPHASIZED -> EmphasizedDecelerate
        MotionEasing.STANDARD -> StandardEasing
        MotionEasing.SNAPPY -> SnappyEasing
        MotionEasing.LINEAR -> LinearEasing
    }

    /** 按当前缓动偏好取退场加速曲线。 */
    fun accelerate(config: MotionConfig = MotionConfig.Default): Easing = when (config.easing) {
        MotionEasing.EMPHASIZED -> EmphasizedAccelerate
        MotionEasing.STANDARD -> StandardEasing
        MotionEasing.SNAPPY -> SnappyEasing
        MotionEasing.LINEAR -> LinearEasing
    }

    /** 把基准时长按强度缩放；关闭时返回 0。 */
    fun duration(baseMs: Int, config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (baseMs * (0.75f + 0.25f * config.intensity)).roundToInt()

    /** 页面进场时长（ms），直接由配置控制。 */
    fun enterMs(config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (config.enterMs * config.intensity).roundToInt().coerceAtLeast(1)

    /** 页面退场时长（ms）。 */
    fun exitMs(config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (config.exitMs * config.intensity).roundToInt().coerceAtLeast(1)

    /** Tab 切换时长（ms）。 */
    fun tabMs(config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (config.tabMs * config.intensity).roundToInt().coerceAtLeast(1)

    /** 层级推进位移（px），由 distanceDp 与强度共同决定。 */
    @Composable
    fun pushDistancePx(config: MotionConfig = MotionConfig.Default): Int {
        val density = LocalDensity.current
        return remember(density, config.distanceDp, config.intensity) {
            with(density) { (config.distanceDp * config.intensity).dp.roundToPx() }
        }
    }

    /** 自定义弹簧：受阻尼、刚度倍率与动效开关控制。 */
    fun spring(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        return spring(
            dampingRatio = config.dampingRatio.coerceIn(0.4f, 1.5f),
            stiffness = (androidx.compose.animation.core.Spring.StiffnessMedium * config.stiffnessScale)
                .coerceIn(60f, 4000f)
        )
    }

    /** 柔和弹簧：用于气泡、按钮、表情面板等小元素。 */
    fun springBouncy(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        return spring(
            dampingRatio = (config.dampingRatio * 0.92f).coerceIn(0.4f, 1.5f),
            stiffness = (androidx.compose.animation.core.Spring.StiffnessMedium * config.stiffnessScale)
                .coerceIn(60f, 4000f)
        )
    }

    /** 位移专用弹簧（像素单位）。 */
    private fun springPx(config: MotionConfig): FiniteAnimationSpec<IntOffset> {
        if (!config.enabled) return snap(0)
        return spring(
            dampingRatio = config.dampingRatio.coerceIn(0.4f, 1.5f),
            stiffness = (androidx.compose.animation.core.Spring.StiffnessMedium * config.stiffnessScale)
                .coerceIn(60f, 4000f)
        )
    }

    /** 通用补间规格，供页面里自建的 fade / expand 动画复用统一时长与曲线。 */
    fun <T> tweenSpec(
        baseMs: Int,
        config: MotionConfig = MotionConfig.Default,
        easing: Easing = decelerate(config)
    ): FiniteAnimationSpec<T> = tween(
        durationMillis = duration(baseMs, config),
        easing = easing
    )

    // ---------------- 层级推进（方向感知） ----------------

    /**
     * 进场：按 [config.transition] 从 [distance] 处推进 + 淡入。
     * [forward] = true 新页从右侧/下方来；false 从左侧/上方回退。
     */
    fun enter(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val from = (distance * config.intensity).roundToInt()
        val fade = fadeIn(
            initialAlpha = 0.4f,
            animationSpec = tweenSpec<Float>(FADE_IN_MS, config, decelerate(config))
        )
        return when (config.transition) {
            MotionTransition.FADE -> fade
            MotionTransition.SLIDE_V -> slideInVertically(
                animationSpec = springPx(config),
                initialOffsetY = { if (forward) from else -from }
            ) + fade
            MotionTransition.SCALE -> scaleIn(
                initialScale = 0.94f,
                animationSpec = tweenSpec<Float>(config.enterMs, config, decelerate(config))
            ) + fade
            MotionTransition.SLIDE_H -> slideInHorizontally(
                animationSpec = springPx(config),
                initialOffsetX = { if (forward) from else -from }
            ) + fade
        }
    }

    /** 退场：按转场方向小幅让位 + 淡出。 */
    fun exit(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val to = if (forward) -(distance / 3) else distance / 3
        val spec = tweenSpec<IntOffset>(config.exitMs, config, accelerate(config))
        val fade = fadeOut(animationSpec = tweenSpec<Float>(config.exitMs, config, accelerate(config)))
        return when (config.transition) {
            MotionTransition.FADE -> fade
            MotionTransition.SLIDE_V -> slideOutVertically(
                animationSpec = spec,
                targetOffsetY = { if (forward) -to else to }
            ) + fade
            MotionTransition.SCALE -> scaleOut(
                targetScale = 0.96f,
                animationSpec = tweenSpec<Float>(config.exitMs, config, accelerate(config))
            ) + fade
            MotionTransition.SLIDE_H -> slideOutHorizontally(
                animationSpec = spec,
                targetOffsetX = { to }
            ) + fade
        }
    }

    // ---------------- 同层级切换（淡入淡出） ----------------

    /** 新内容在旧内容退场后淡入；不带缩放呼吸，过渡更干净。 */
    fun fadeThroughIn(config: MotionConfig = MotionConfig.Default): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        return fadeIn(
            animationSpec = tween(
                durationMillis = duration(FADE_IN_MS, config),
                delayMillis = (duration(FADE_OUT_MS, config) - 30).coerceAtLeast(0),
                easing = decelerate(config)
            )
        )
    }

    fun fadeThroughOut(config: MotionConfig = MotionConfig.Default): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        return fadeOut(
            animationSpec = tweenSpec<Float>(FADE_OUT_MS, config, accelerate(config))
        )
    }

    // ---------------- 底部 Tab 推进（方向感知） ----------------

    fun tabPushIn(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val from = (distance * config.intensity).roundToInt()
        val fade = fadeIn(
            initialAlpha = 0.5f,
            animationSpec = tweenSpec<Float>(FADE_IN_MS, config, decelerate(config))
        )
        return when (config.transition) {
            MotionTransition.FADE -> fade
            MotionTransition.SLIDE_V -> slideInVertically(
                animationSpec = springPx(config),
                initialOffsetY = { if (forward) from else -from }
            ) + fade
            MotionTransition.SCALE -> scaleIn(
                initialScale = 0.96f,
                animationSpec = tweenSpec<Float>(config.tabMs, config, decelerate(config))
            ) + fade
            MotionTransition.SLIDE_H -> slideInHorizontally(
                animationSpec = springPx(config),
                initialOffsetX = { if (forward) from else -from }
            ) + fade
        }
    }

    /** 底部 Tab 专用快速进场：固定补间、位移更短，避免重型列表长时间重叠绘制。 */
    fun tabSwitchIn(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val factor = when (config.transition) {
            MotionTransition.FADE -> 0f
            else -> 0.28f
        }
        val from = (distance * factor * config.intensity).roundToInt()
        return when (config.transition) {
            MotionTransition.SCALE -> scaleIn(
                initialScale = 0.97f,
                animationSpec = tween(tabMs(config), easing = decelerate(config))
            )
            else -> slideInHorizontally(
                animationSpec = tween(tabMs(config), easing = decelerate(config)),
                initialOffsetX = { if (forward) from else -from }
            )
        }
    }

    /** 底部 Tab 专用快速退场。 */
    fun tabSwitchOut(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val factor = when (config.transition) {
            MotionTransition.FADE -> 0f
            else -> 0.12f
        }
        val to = (distance * factor * config.intensity).roundToInt()
        return slideOutHorizontally(
            animationSpec = tween((tabMs(config) * 0.8f).roundToInt(), easing = accelerate(config)),
            targetOffsetX = { if (forward) -to else to }
        )
    }

    /** Tab 内容退场：短补间快速让位并小幅淡出。 */
    fun tabPushOut(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val factor = when (config.transition) {
            MotionTransition.FADE -> 0f
            else -> 0.22f
        }
        val to = (distance * factor * config.intensity).roundToInt()
        val spec = tweenSpec<IntOffset>((exitMs(config) * 0.6f).roundToInt(), config, accelerate(config))
        return when (config.transition) {
            MotionTransition.FADE -> fadeOut(
                animationSpec = tweenSpec<Float>((exitMs(config) * 0.7f).roundToInt(), config, accelerate(config))
            )
            MotionTransition.SCALE -> scaleOut(
                targetScale = 0.97f,
                animationSpec = tweenSpec<Float>((exitMs(config) * 0.7f).roundToInt(), config, accelerate(config))
            ) + fadeOut(
                animationSpec = tweenSpec<Float>((exitMs(config) * 0.7f).roundToInt(), config, accelerate(config))
            )
            else -> slideOutHorizontally(
                animationSpec = spec,
                targetOffsetX = { if (forward) -to else to }
            ) + fadeOut(
                animationSpec = tweenSpec<Float>((exitMs(config) * 0.7f).roundToInt(), config, accelerate(config))
            )
        }
    }
}

/**
 * shared axis 的默认位移幅度。
 * 24dp 在 6 寸屏上刚好能被眼睛捕捉到方向，又不至于让人盯着页面"飞过去"。
 */
@Composable
fun rememberPagePushPx(): Int {
    val density = LocalDensity.current
    return remember(density) { with(density) { 24.dp.roundToPx() } }
}
