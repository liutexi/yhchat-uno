// ============================================================
// Uno — RealtimeController.kt
// 把「登录凭证」与「实时消息开关」接到 WebSocketManager 上。
//
// 生命周期跟随进程：Application 启动时 start() 一次，之后靠三条流驱动：
//   token  变化 → 登录 / 退出登录
//   userId 变化 → 重新鉴权
//   开关   变化 → 建连 / 断开
// deviceId 只在首次启动生成并落盘一次，避免每次重组都换设备身份。
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.data.local.SettingsDataStore
import com.uno.yhchat.data.local.TokenDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.UUID

class RealtimeController(
    private val tokenDataStore: TokenDataStore,
    private val settingsDataStore: SettingsDataStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            // 设备 ID 注册一次后固定复用，登录接口也用同一个
            val deviceId = tokenDataStore.deviceIdFlow.firstOrNull()
                ?: UUID.randomUUID().toString().replace("-", "").also {
                    tokenDataStore.saveDeviceId(it)
                }

            combine(
                tokenDataStore.tokenFlow,
                tokenDataStore.userIdFlow,
                settingsDataStore.wsEnabledFlow
            ) { token, userId, enabled ->
                Triple(token, userId.orEmpty(), enabled)
            }
                .distinctUntilChanged()
                .collect { (token, userId, enabled) ->
                    val ws = WebSocketManager.getInstance()
                    if (!enabled || token.isNullOrBlank()) {
                        ws.disconnect()
                    } else {
                        ws.connect(userId = userId, token = token, deviceId = deviceId)
                    }
                }
        }
    }
}
