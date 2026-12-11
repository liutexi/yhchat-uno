// ============================================================
// Uno — LaunchActivity.kt
// 桌面图标的透明启动中转。
//
// 背景：切换桌面图标必须用 activity-alias + setComponentEnabledSetting。
// 如果直接把 MainActivity 当 alias 的 target，切换时禁用「当前正在使用的
// 那个 alias」会导致 Android 直接杀掉应用进程——表现就是闪退。
//
// 解法：所有 alias 的 targetActivity 都指向这个透明的 LaunchActivity。
// 它在 onCreate 里立刻拉起真正的 MainActivity 并结束自己。这样正在运行的
// 任务栈根是 MainActivity（不是 alias），切换图标时禁用任何 alias 都不会
// 杀掉进程，实现无感切换。
// ============================================================
package com.uno.yhchat

import android.app.Activity
import android.content.Intent
import android.os.Bundle

class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(this, MainActivity::class.java)
        // 透传从桌面图标点进来时携带的 intent（action/data/extras），保持行为一致
        intent.action = this.intent?.action
        this.intent?.data?.let { intent.data = it }
        this.intent?.extras?.let { intent.putExtras(it) }
        startActivity(intent)
        finish()
        // 无转场动画，避免中转 Activity 造成肉眼可见的闪一下
        overridePendingTransition(0, 0)
    }
}
