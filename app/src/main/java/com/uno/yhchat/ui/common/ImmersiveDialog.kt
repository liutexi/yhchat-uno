// ============================================================
// Uno — ImmersiveDialog.kt
// 沉浸式全屏 Dialog：让 Dialog 真正铺满屏幕（含状态栏/导航栏区域），
// 隐藏系统栏，避免全屏看图/看视频时顶部露出背后的页面内容。
// ============================================================
package com.uno.yhchat.ui.common

import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * 在 Dialog 内容里调用：把 **Dialog 自己的窗口** 设为沉浸式全屏。
 * 关键：必须拿 Dialog 的 window（经 DialogWindowProvider），不能用 Activity 的 window，
 * 否则只是把背后的 Activity 设成沉浸式，Dialog 照样在状态栏下方、顶部露出背后内容。
 */
@Composable
fun ImmersiveDialogEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = findDialogWindow(view)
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
            // 只恢复 Dialog 自己的窗口，不动背后的 Activity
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

/** 从 Compose 视图向上找 Dialog 的窗口提供者，拿到 Dialog 真正的 Window。 */
private fun findDialogWindow(view: View): Window? {
    var current: View? = view
    while (current != null) {
        val provider = current as? DialogWindowProvider
        if (provider != null) return provider.window
        current = current.parent as? View
    }
    return null
}
