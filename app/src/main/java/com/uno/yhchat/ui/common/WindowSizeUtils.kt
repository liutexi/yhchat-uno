// ============================================================
// Uno — WindowSizeUtils.kt
// 大屏判断：宽屏(≥600dp)、非手表、非圆屏时启用平板布局。
// 参考 md3 的做法，用户可在设置里强制关闭大屏模式。
// ============================================================
package com.uno.yhchat.ui.common

import android.content.res.Configuration
import kotlin.math.min

/** 是否为大屏布局。forcePhone=true 时强制手机布局。 */
internal fun isLargeScreenLayout(
    configuration: Configuration,
    forcePhone: Boolean = false
): Boolean {
    if (forcePhone) return false

    val isWatch =
        (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_WATCH
    if (isWatch) return false
    if (configuration.isScreenRound) return false

    val shortestEdgeDp = min(configuration.screenWidthDp, configuration.screenHeightDp)
    if (shortestEdgeDp in 1..299) return false

    return configuration.screenWidthDp >= 600
}
