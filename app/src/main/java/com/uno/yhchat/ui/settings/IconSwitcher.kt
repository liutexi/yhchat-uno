// ============================================================
// Uno — IconSwitcher.kt
// 桌面图标配色切换：通过 PackageManager 启停 activity-alias 实现。
// 注意：切换 alias 会导致 Launcher 短暂重建桌面图标（系统行为，无法避免），
//       用 DONT_KILL_APP 保证应用进程不被杀掉。
// ============================================================
package com.uno.yhchat.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

object IconSwitcher {

    /** 图标配色标识，与 SettingsDataStore / 设置页共用 */
    const val SYSTEM = "system"
    const val BLUE = "blue"
    const val CYAN = "cyan"
    const val GREEN = "green"
    const val ORANGE = "orange"
    const val RED = "red"

    private val ALIASES = listOf(
        SYSTEM to "AliasSystem",
        BLUE to "AliasBlue",
        CYAN to "AliasCyan",
        GREEN to "AliasGreen",
        ORANGE to "AliasOrange",
        RED to "AliasRed"
    )

    /** 全部合法的配色值，设置页做校验用 */
    val ALL = ALIASES.map { it.first }

    /**
     * 切换到指定配色的图标：启用目标 alias，禁用其余。
     * @return 是否成功（任何一项抛异常都算失败）
     */
    fun switch(context: Context, key: String): Boolean {
        val pkg = context.packageName
        val target = key.takeIf { it in ALL } ?: SYSTEM
        return runCatching {
            val pm = context.packageManager
            ALIASES.forEach { (k, aliasName) ->
                val state = if (k == target) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg.$aliasName"),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.isSuccess
    }
}
