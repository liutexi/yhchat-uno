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
// MD3 Expressive：进场用带阻尼弹簧（轻微回弹、落点更稳），退场干脆；
// 列表项交错进入、按压微缩放，都走这里统一的弹簧规格。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

object Motion {

    private const val ENTER_MS = 280
    private const val EXIT_MS = 200
    private const val FADE_IN_MS = 150
    private const val FADE_OUT_MS = 90

    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    // ---------------- 弹簧规格（MD3 Expressive 核心） ----------------

    /** 标准弹簧：进场默认，稳、带极轻回弹 */
    val Spring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
    )

    /** 更有弹性的弹簧：气泡、按钮、表情面板等小元素 */
    val SpringBouncy: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 0.6f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
    )

    /** 平缓弹簧：大块内容位移，避免过冲 */
    val SpringGentle: FiniteAnimationSpec<Float> = spring(
        dampingRatio = 1f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessLow
    )

    /** 位移专用弹簧（IntOffset 像素单位） */
    private val SpringPx: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = 0.9f,
        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
    )

    // ---------------- 层级推进（shared axis X + 缩放） ----------------

    /**
     * Expressive 页面进场：从 [distance] 处滑入 + 缩小回正 + 淡入，弹簧收尾。
     * [forward] = true 新页从右侧来；false 从左侧回退。
     */
    fun enter(forward: Boolean, distance: Int): EnterTransition {
        val from = if (forward) distance else -distance
        return slideInHorizontally(
            animationSpec = SpringPx,
            initialOffsetX = { from }
        ) + scaleIn(
            animationSpec = Spring,
            initialScale = 0.96f
        ) + fadeIn(
            initialAlpha = 0.3f,
            animationSpec = Spring
        )
    }

    /** Expressive 页面退场：反向小幅让位 + 轻微缩小淡出，弹簧驱动。 */
    fun exit(forward: Boolean, distance: Int): ExitTransition {
        val to = if (forward) -(distance / 3) else distance / 3
        return slideOutHorizontally(
            animationSpec = tween(EXIT_MS, easing = EmphasizedAccelerate),
            targetOffsetX = { to }
        ) + scaleOut(
            animationSpec = tween(EXIT_MS, easing = EmphasizedAccelerate),
            targetScale = 0.98f
        ) + fadeOut(
            animationSpec = tween(EXIT_MS, easing = EmphasizedAccelerate)
        )
    }

    // ---------------- 同层级切换（fade through + 呼吸缩放） ----------------

    /** 新内容先淡入后轻微放大落位；接在旧内容退场后，避免文字叠加发虚 */
    fun fadeThroughIn(): EnterTransition = scaleIn(
        animationSpec = spring(
            dampingRatio = 0.9f,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        initialScale = 0.94f
    ) + fadeIn(
        animationSpec = tween(
            FADE_IN_MS,
            delayMillis = FADE_OUT_MS - 30,
            easing = EmphasizedDecelerate
        )
    )

    fun fadeThroughOut(): ExitTransition = fadeOut(
        animationSpec = tween(FADE_OUT_MS, easing = EmphasizedAccelerate)
    ) + scaleOut(
        animationSpec = tween(FADE_OUT_MS, easing = EmphasizedAccelerate),
        targetScale = 0.97f
    )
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
