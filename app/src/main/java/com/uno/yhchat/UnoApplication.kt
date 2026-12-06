// ============================================================
// Uno — UnoApplication.kt
// 全局 Application：集中持有 TokenDataStore 等单例依赖。
// 任务 1 骨架范围；后续可用依赖注入框架替换。
// ============================================================
package com.uno.yhchat

import android.app.Application
import com.uno.yhchat.data.local.TokenDataStore

class UnoApplication : Application() {

    // lazy：Application 创建时不立即初始化 DataStore，用到时再构建
    val tokenDataStore: TokenDataStore by lazy { TokenDataStore(this) }

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: UnoApplication
            private set
    }
}
