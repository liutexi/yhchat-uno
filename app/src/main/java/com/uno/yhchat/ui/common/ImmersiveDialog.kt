// ============================================================
// Uno — ImmersiveDialog.kt
// 沉浸式全屏 Dialog：让 Dialog 真正铺满屏幕（含状态栏/导航栏区域），
// 隐藏系统栏，避免全屏看图/看视频时顶部露出背后的页面内容。
// ============================================================
package com.uno.yhchat.ui.common

import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * 在 Dialog 内容里调用：把该 Dialog 的窗口设为沉浸式全屏。
 * 进入时隐藏状态栏/导航栏并允许内容绘制到刘海区域；退出时恢复。
 */
@Composable
fun ImmersiveDialogEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findWindow()
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            WindowCompat.setDecorFitsSystemWindows(window, false)
            // 内容延伸到挖孔/刘海
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            controller.hide(
                WindowInsetsCompat.Type.statusBars() or
                        WindowInsetsCompat.Type.navigationBars()
            )
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                WindowInsetsControllerCompat(window, view).show(
                    WindowInsetsCompat.Type.statusBars() or
                            WindowInsetsCompat.Type.navigationBars()
                )
            }
        }
    }
}

private fun android.content.Context.findWindow(): Window? = when (this) {
    is android.app.Activity -> window
    is android.view.ContextThemeWrapper -> baseContext.findWindow()
    is android.content.ContextWrapper -> baseContext.findWindow()
    else -> null
}
