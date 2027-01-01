// ============================================================
// Uno — AuthRepository.kt
// 登录 / 注册共用的凭证收尾逻辑：复用 deviceId、校验 Token、
// 落库并解析 userId，避免登录页与注册页各自维护一套。
// ============================================================
package com.uno.yhchat.ui.login

import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.util.UUID

object AuthRepository {

    /** 复用已保存的 deviceId，没有则生成（登录 / 注册设备标识） */
    suspend fun ensureDeviceId(tokenDataStore: TokenDataStore): String =
        tokenDataStore.deviceIdFlow.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().replace("-", "").also {
                tokenDataStore.saveDeviceId(it)
            }

    /**
     * 统一收尾：验证 token（可选）→ 保存 → 返回 userId。
     * @param requireVerify Token 登录必须校验通过；刚签发的 token 校验失败可容忍
     */
    suspend fun completeLogin(
        tokenDataStore: TokenDataStore,
        token: String,
        requireVerify: Boolean
    ): String {
        val profile = runCatching { fetchProfile(token) }.getOrElse { e ->
            if (requireVerify) throw e else null
        }
        val userId = profile?.id?.takeIf { it.isNotBlank() } ?: "user_${token.takeLast(8)}"
        tokenDataStore.saveToken(token, userId)
        return userId
    }

    /** 用 token 拉取用户资料（Protobuf 响应），同时充当 token 有效性校验 */
    private suspend fun fetchProfile(token: String) = withContext(Dispatchers.IO) {
        val response = ApiClient.apiService.getUserInfo(token)
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw IllegalStateException(
                when (response.code()) {
                    401, 403 -> "Token 已失效或权限不足"
                    else -> "无法验证 Token（HTTP ${response.code()}）"
                }
            )
        }
        ProtoDecoder.decodeUserInfo(body.bytes()).getOrThrow()
    }
}
