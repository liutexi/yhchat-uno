// ============================================================
// Uno — IconSwitcher.kt
// 桌面图标配色切换：通过 PackageManager 启停 activity-alias 实现。
//
// 不闪退的关键（两点配合）：
//   1) 所有 alias 的 targetActivity 是透明的 LaunchActivity，它拉起真正的
//      MainActivity 后结束自己。所以运行时任务栈根是 MainActivity（永远启用），
//      不是会被禁用的 alias——禁 alias 就不会杀进程。
//   2) 切换顺序：先启用目标 alias，再禁用其余，全部带 DONT_KILL_APP。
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
     * 切换到指定配色的图标：先启用目标，再禁用其余。
     * task 根是 MainActivity 而非 alias，禁用 alias 不会杀进程。
     * @return 是否成功（任何一项抛异常都算失败）
     */
    fun switch(context: Context, key: String): Boolean {
        val pkg = context.packageName
        val target = key.takeIf { it in ALL } ?: SYSTEM
        return runCatching {
            val pm = context.packageManager
            // 先启用目标，保证桌面至少有一个可用入口
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.${aliasOf(target)}"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            // 再禁用其余
            ALIASES.filter { it.first != target }.forEach { (_, aliasName) ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg.$aliasName"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.isSuccess
    }

    private fun aliasOf(key: String): String =
        ALIASES.firstOrNull { it.first == key }?.second ?: "AliasSystem"
}
