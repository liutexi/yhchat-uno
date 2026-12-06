// ============================================================
// Uno — Motion.kt
// 全应用的转场语汇，只在这里定义，页面里不再各写各的 tween。
//
// 两条铁律：
//  1) 有层级的推进（会话列表 → 聊天、我的 → 设置）用 shared axis：
//     位移只有 ~24dp，靠缓动和淡入说明方向，不做整屏横推。
//  2) 同层级的内容切换（底部 Tab、登录方式）只做淡入淡出，不给方向感。
//
// 缓动取自 M3 motion spec 的 emphasized 曲线：
//   decelerate = cubic-bezier(0.05, 0.7, 0.1, 1.0)  进场，尾段贴住减速
//   accelerate = cubic-bezier(0.3, 0, 0.8, 0.15)    退场，一开始就走得快
// 退场时间总是明显短于进场，这样"退出干脆、进入从容"，不会两头都拖着。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

object Motion {

    /** 进场：280ms，位移与淡入同步走完，不拖尾 */
    private const val ENTER_MS = 280

    /** 退场：200ms，比进场短，视觉上"让位"而不是"被推走" */
    private const val EXIT_MS = 200

    /** 同层级切换的淡入，略慢于退场，接在退场后面 */
    private const val FADE_IN_MS = 150
    private const val FADE_OUT_MS = 90

    val EmphasizedDecelerate: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    // ---------------- 层级推进（shared axis X） ----------------

    /**
     * 页面进场：从 [distance] 处滑到 0，同时淡入。
     * [forward] = true 表示新页面从右侧来（下一层），false 表示从左侧回退。
     */
    fun enter(forward: Boolean, distance: Int): EnterTransition {
        val from = if (forward) distance else -distance
        return slideInHorizontally(
            animationSpec = tween(ENTER_MS, easing = EmphasizedDecelerate),
            initialOffsetX = { from }
        ) + fadeIn(
            // 起点给一点透明度：旧页退场只要 200ms，若新页从 0 开始，
            // 中间那几十毫秒屏幕会发黑发空，看着像掉帧
            initialAlpha = 0.25f,
            animationSpec = tween(ENTER_MS, easing = EmphasizedDecelerate)
        )
    }

    /**
     * 页面退场：反向让开 1/3 的位移即可，不要走满整屏。
     * 位移很小 + 短促淡出，看起来像"被盖住"，而不是"被推走"。
     */
    fun exit(forward: Boolean, distance: Int): ExitTransition {
        val to = if (forward) -(distance / 3) else distance / 3
        return slideOutHorizontally(
            animationSpec = tween(EXIT_MS, easing = EmphasizedAccelerate),
            targetOffsetX = { to }
        ) + fadeOut(
            animationSpec = tween(EXIT_MS, easing = EmphasizedAccelerate)
        )
    }

    // ---------------- 同层级切换（fade through） ----------------

    /** 旧内容先走，新内容延迟一点再淡入，避免两层文字叠在一起发虚 */
    fun fadeThroughIn(): EnterTransition = fadeIn(
        animationSpec = tween(FADE_IN_MS, delayMillis = FADE_OUT_MS - 30, easing = EmphasizedDecelerate)
    )

    fun fadeThroughOut(): ExitTransition = fadeOut(
        animationSpec = tween(FADE_OUT_MS, easing = EmphasizedAccelerate)
    )
}

/**
 * shared axis 的位移幅度。
 * 24dp 在 6 寸屏上刚好能被眼睛捕捉到方向，又不至于让人盯着页面"飞过去"。
 * 固定 dp 而不是按屏宽比例，保证大小屏的观感一致。
 */
@Composable
fun rememberPagePushPx(): Int {
    val density = LocalDensity.current
    return remember(density) { with(density) { 24.dp.roundToPx() } }
}
