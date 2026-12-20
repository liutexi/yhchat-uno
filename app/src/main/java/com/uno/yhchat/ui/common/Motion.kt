// ============================================================
// Uno — Motion.kt
// 全应用的转场语汇，只在这里定义，页面里不再各写各的 tween。
//
// 两条铁律：
//  1) 有层级 / 有方向感的推进（会话进出、设置进出、底部 Tab）统一用 mx 式
//     整屏方向感知横滑：进场滑入 + 淡入，退场快速淡出让位，重列表也不掉帧。
//  2) 同层级的内容切换（登录方式）用淡入淡出，不给方向感，
//     只给"内容被替换"的干净过渡。
//
// 动效风格：克制、自然、无回弹、无缩放。与 canary / murexide 的原生 Material
// 观感一致——只有方向感知的位移与淡入淡出，不做弹性回弹与呼吸缩放这类花活。
//
// 动效强度由 MotionConfig 统一控制（0=关闭 / 1=标准 / 1.5=浓郁）：
// 位移与时长按 intensity 缩放；关闭时所有转场瞬时完成。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 动效配置。
 * - intensity = 0：关闭所有动画（瞬时切换，保留功能无延迟）
 * - intensity = 1：标准（克制、无回弹）
 * - intensity = 1.5：浓郁（位移更大、时长略长）
 */
data class MotionConfig(val intensity: Float = 1f) {
    val enabled: Boolean get() = intensity > 0.01f

    companion object {
        val Default = MotionConfig(1f)
    }
}

/** 全局动效强度，由主题层从设置读取后向下提供。 */
val LocalMotionConfig = staticCompositionLocalOf { MotionConfig.Default }

object Motion {

    private const val EXIT_MS = 180
    private const val FADE_IN_MS = 180
    private const val FADE_OUT_MS = 120
    private const val TAB_SWITCH_MS = 160   // 底部 Tab 切换：比页面平推更短，减少重型列表重叠绘制

    // Material 3 emphasized：进场减速、退场加速，干净利落不拖尾。
    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    // ---------------- 强度驱动的规格工厂 ----------------

    /** 把基准时长按强度缩放；关闭时返回 0。 */
    fun duration(baseMs: Int, config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (baseMs * (0.75f + 0.25f * config.intensity)).roundToInt()

    /**
     * 标准弹簧：临界阻尼（无回弹），落点稳、过渡自然。
     * 强度只影响刚度——越高越快，不改变"不回弹"的手感。
     */
    fun spring(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = 1f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium * k
        )
    }

    /**
     * 柔和弹簧：用于气泡、按钮、表情面板等小元素。
     * 阻尼 0.92f，仅有极轻微的落点缓冲，不做明显弹性回弹。
     */
    fun springBouncy(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = 0.92f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium * k
        )
    }

    /** 位移专用弹簧（像素单位），规格与标准弹簧一致：临界阻尼，无回弹。 */
    private fun springPx(config: MotionConfig): FiniteAnimationSpec<IntOffset> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = 1f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium * k
        )
    }

    /** 通用补间规格，供页面里自建的 fade / expand 动画复用统一时长。 */
    fun <T> tweenSpec(
        baseMs: Int,
        config: MotionConfig = MotionConfig.Default,
        easing: Easing
    ): FiniteAnimationSpec<T> = tween(
        durationMillis = duration(baseMs, config),
        easing = easing
    )

    // ---------------- 层级推进（方向感知横滑 + 淡入淡出） ----------------

    /**
     * 进场：从 [distance] 处平滑滑入 + 淡入，无缩放。
     * [forward] = true 新页从右侧来；false 从左侧回退。
     */
    fun enter(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val from = (distance * config.intensity).roundToInt()
        return slideInHorizontally(
            animationSpec = springPx(config),
            initialOffsetX = { from }
        ) + fadeIn(
            initialAlpha = 0.4f,
            animationSpec = tweenSpec(FADE_IN_MS, config, EmphasizedDecelerate)
        )
    }

    /** 退场：反向小幅让位 + 淡出，补间干脆，不缩放。 */
    fun exit(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val to = if (forward) -(distance / 3) else distance / 3
        val spec = tweenSpec<IntOffset>(EXIT_MS, config, EmphasizedAccelerate)
        return slideOutHorizontally(
            animationSpec = spec,
            targetOffsetX = { to }
        ) + fadeOut(animationSpec = tweenSpec(EXIT_MS, config, EmphasizedAccelerate))
    }

    // ---------------- 同层级切换（淡入淡出） ----------------

    /** 新内容在旧内容退场后淡入；不带缩放呼吸，过渡更干净。 */
    fun fadeThroughIn(config: MotionConfig = MotionConfig.Default): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        return fadeIn(
            animationSpec = tween(
                durationMillis = duration(FADE_IN_MS, config),
                delayMillis = (duration(FADE_OUT_MS, config) - 30).coerceAtLeast(0),
                easing = EmphasizedDecelerate
            )
        )
    }

    fun fadeThroughOut(config: MotionConfig = MotionConfig.Default): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        return fadeOut(
            animationSpec = tweenSpec<Float>(FADE_OUT_MS, config, EmphasizedAccelerate)
        )
    }

    // ---------------- 底部 Tab 推进（方向感知横滑） ----------------

    /**
     * Tab 内容进场：沿 [forward] 方向平滑横滑推进 + 淡入，无缩放无回弹。
     *
     * @param forward true=目标在右侧索引的推进方向，false=回退方向
     * @param distance 横滑距离（px），由调用方按屏宽计算
     */
    fun tabPushIn(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val from = (distance * config.intensity).roundToInt()
        return slideInHorizontally(
            animationSpec = springPx(config),
            initialOffsetX = { if (forward) from else -from }
        ) + fadeIn(
            initialAlpha = 0.5f,
            animationSpec = tweenSpec(FADE_IN_MS, config, EmphasizedDecelerate)
        )
    }

    /**
     * 底部 Tab 专用快速进场：固定补间、位移更短、不叠淡入。
     * Tab 页都是重型列表，避免弹簧整屏位移造成两页长时间重叠绘制。
     */
    fun tabSwitchIn(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        val from = (distance * 0.28f * config.intensity).roundToInt()
        return slideInHorizontally(
            animationSpec = tween((TAB_SWITCH_MS * config.intensity).roundToInt(), easing = EmphasizedDecelerate),
            initialOffsetX = { if (forward) from else -from }
        )
    }

    /** 底部 Tab 专用快速退场：_old 页在更短时间内让位，且不做淡出混合。 */
    fun tabSwitchOut(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val to = (distance * 0.12f * config.intensity).roundToInt()
        return slideOutHorizontally(
            animationSpec = tween((TAB_SWITCH_MS * 0.8f * config.intensity).roundToInt(), easing = EmphasizedAccelerate),
            targetOffsetX = { if (forward) -to else to }
        )
    }

    /**
     * Tab 内容退场：短补间快速让位。会话 / 通讯录都是重型列表，
     * 让旧页在 ~110ms 内淡出并小幅让位，缩短两页同屏时间。
     */
    fun tabPushOut(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val to = (distance * 0.22f * config.intensity).roundToInt()
        val exitSpec = tweenSpec<IntOffset>((EXIT_MS * 0.6f).toInt(), config, EmphasizedAccelerate)
        return slideOutHorizontally(
            animationSpec = exitSpec,
            targetOffsetX = { if (forward) -to else to }
        ) + fadeOut(
            animationSpec = tweenSpec((FADE_OUT_MS * 0.7f).toInt(), config, EmphasizedAccelerate)
        )
    }
}

/**
 * shared axis 的位移幅度。
 * 24dp 在 6 寸屏上刚好能被眼睛捕捉到方向，又不至于让人盯着页面"飞过去"。
 */
@Composable
fun rememberPagePushPx(): Int {
    val density = LocalDensity.current
    return remember(density) { with(density) { 24.dp.roundToPx() } }
}
