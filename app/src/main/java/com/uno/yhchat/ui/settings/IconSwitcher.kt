// ============================================================
// Uno — IconSwitcher.kt
// 桌面图标配色与明暗切换：通过 PackageManager 启停 activity-alias 实现。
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

    /** 图标明暗：跟随系统（-night 资源自动切换）/ 固定浅色 / 固定深色 */
    const val TONE_FOLLOW = "follow"
    const val TONE_LIGHT = "light"
    const val TONE_DARK = "dark"

    private val COLORS = listOf(
        SYSTEM to "System",
        BLUE to "Blue",
        CYAN to "Cyan",
        GREEN to "Green",
        ORANGE to "Orange",
        RED to "Red"
    )

    /** 全部合法的配色值，设置页做校验用 */
    val ALL = COLORS.map { it.first }

    /** 全部合法的明暗值 */
    val TONES = listOf(TONE_FOLLOW, TONE_LIGHT, TONE_DARK)

    /**
     * 切换到指定配色 + 明暗的图标：先启用目标，再禁用其余。
     * task 根是 MainActivity 而非 alias，禁用 alias 不会杀进程。
     * @return 是否成功（任何一项抛异常都算失败）
     */
    fun switch(
        context: Context,
        colorKey: String,
        toneKey: String = TONE_FOLLOW
    ): Boolean {
        val pkg = context.packageName
        val color = colorKey.takeIf { it in ALL } ?: SYSTEM
        val tone = toneKey.takeIf { it in TONES } ?: TONE_FOLLOW
        val target = aliasName(color, tone)
        return runCatching {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(
                ComponentName(pkg, "$pkg.$target"),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            allAliasNames().filter { it != target }.forEach { aliasName ->
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg.$aliasName"),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.isSuccess
    }

    private fun aliasName(color: String, tone: String): String {
        val cap = COLORS.firstOrNull { it.first == color }?.second ?: "System"
        return when (tone) {
            TONE_LIGHT -> "Alias${cap}Light"
            TONE_DARK -> "Alias${cap}Dark"
            else -> "Alias$cap"
        }
    }

    private fun allAliasNames(): List<String> =
        COLORS.flatMap { (_, cap) ->
            listOf("Alias$cap", "Alias${cap}Light", "Alias${cap}Dark")
        }
}
