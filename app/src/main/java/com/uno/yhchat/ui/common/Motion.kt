// ============================================================
// Uno — Motion.kt
// 全应用的转场语汇，只在这里定义，页面里不再各写各的 tween。
//
// 两条铁律：
//  1) 有层级的推进（会话列表 → 聊天、我的 → 设置）用 shared axis / 容器变换：
//     位移克制，靠弹簧回弹 + 缩放 + 淡入说明层级，不做整屏横推。
//  2) 同层级的内容切换（底部 Tab、登录方式）用 fade through + 轻微缩放，
//     不给方向感，只给"内容被替换"的呼吸感。
//
// Material 3 Expressive：进场用带阻尼弹簧（轻微回弹、落点更稳），退场干脆；
// 列表项交错进入、按压微缩放，都走这里统一的弹簧规格。
//
// 动效强度由 MotionConfig 统一控制（0=关闭 / 1=标准 / 1.5=浓郁）：
// 位移、回弹、时长都按 intensity 缩放；关闭时所有转场瞬时完成。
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
 * - intensity = 1：标准（Material 3 Expressive 默认）
 * - intensity = 1.5：浓郁（位移更大、回弹更明显）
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

    private const val EXIT_MS = 200
    private const val FADE_IN_MS = 150
    private const val FADE_OUT_MS = 90

    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    // ---------------- 强度驱动的规格工厂 ----------------

    /** 把基准时长按强度缩放；关闭时返回 0。强度越高时长略长、更有存在感。 */
    fun duration(baseMs: Int, config: MotionConfig = MotionConfig.Default): Int =
        if (!config.enabled) 0 else (baseMs * (0.65f + 0.35f * config.intensity)).roundToInt()

    /** 标准弹簧：强度越高阻尼越低（回弹更明显）、刚度越高（落点更快）。 */
    fun spring(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = (0.9f / k).coerceIn(0.45f, 1f),
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium * k
        )
    }

    /** 弹性弹簧：用于气泡、按钮、表情面板等小元素。 */
    fun springBouncy(config: MotionConfig = MotionConfig.Default): FiniteAnimationSpec<Float> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = (0.6f / k).coerceIn(0.35f, 1f),
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium * k
        )
    }

    /** 位移专用弹簧（像素单位），规格与标准弹簧一致。 */
    private fun springPx(config: MotionConfig): FiniteAnimationSpec<IntOffset> {
        if (!config.enabled) return snap(0)
        val k = config.intensity
        return spring(
            dampingRatio = (0.9f / k).coerceIn(0.45f, 1f),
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

    // ---------------- 层级推进（shared axis X + 缩放） ----------------

    /**
     * Expressive 页面进场：从 [distance] 处滑入 + 缩小回正 + 淡入，弹簧收尾。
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
        ) + scaleIn(
            animationSpec = spring(config),
            initialScale = 1f - (0.04f * config.intensity).coerceAtMost(0.12f)
        ) + fadeIn(
            initialAlpha = 0.3f,
            animationSpec = spring(config)
        )
    }

    /** Expressive 页面退场：反向小幅让位 + 轻微缩小淡出，补间干脆。 */
    fun exit(
        forward: Boolean,
        distance: Int,
        config: MotionConfig = MotionConfig.Default
    ): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val to = if (forward) -(distance / 3) else distance / 3
        return slideOutHorizontally(
            animationSpec = tweenSpec(EXIT_MS, config, EmphasizedAccelerate),
            targetOffsetX = { to }
        ) + scaleOut(
            animationSpec = tweenSpec(EXIT_MS, config, EmphasizedAccelerate),
            targetScale = 1f - (0.02f * config.intensity).coerceAtMost(0.06f)
        ) + fadeOut(
            animationSpec = tweenSpec(EXIT_MS, config, EmphasizedAccelerate)
        )
    }

    // ---------------- 同层级切换（fade through + 呼吸缩放） ----------------

    /** 新内容先淡入后轻微放大落位；接在旧内容退场后，避免文字叠加发虚 */
    fun fadeThroughIn(config: MotionConfig = MotionConfig.Default): EnterTransition {
        if (!config.enabled) return EnterTransition.None
        return scaleIn(
            animationSpec = spring(config),
            initialScale = 1f - (0.06f * config.intensity).coerceAtMost(0.15f)
        ) + fadeIn(
            animationSpec = tween(
                durationMillis = duration(FADE_IN_MS, config),
                delayMillis = (duration(FADE_OUT_MS, config) - 30).coerceAtLeast(0),
                easing = EmphasizedDecelerate
            )
        )
    }

    fun fadeThroughOut(config: MotionConfig = MotionConfig.Default): ExitTransition {
        if (!config.enabled) return ExitTransition.None
        val spec = tweenSpec<Float>(FADE_OUT_MS, config, EmphasizedAccelerate)
        return fadeOut(animationSpec = spec) + scaleOut(
            animationSpec = spec,
            targetScale = 1f - (0.03f * config.intensity).coerceAtMost(0.08f)
        )
    }

    // ---------------- 底部 Tab 推进（方向感知横滑） ----------------

    /**
     * Tab 内容进场：沿 [forward] 方向横滑推进。
     * 方向感知横滑推进：目标 tab 索引变大向左推进、变小向右回退。
     * Uno 版叠加 expressive 弹簧 + 轻微淡入，位移幅度随动效强度缩放。
     *
     * @param forward true=新页从左向右推进方向（目标在右侧索引），false=回退方向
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
     * Tab 内容退场：用短补间快速让位，不跟进场一起拉长弹簧。
     * 会话 / 通讯录都是重型列表，若退场页长时间留在合成树里会造成切换掉帧；
     * 这里让旧页在 ~120ms 内淡出并小幅让位，尽量缩短两页同屏时间。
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
