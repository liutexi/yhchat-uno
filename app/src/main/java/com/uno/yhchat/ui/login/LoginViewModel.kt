// ============================================================
// Uno — LoginViewModel.kt
// 登录逻辑，参考 Yhchat_MD3 的 LoginViewModel：
//  1) 邮箱密码登录 → POST /v1/user/email-login
//  2) Token 登录   → 直接用已有 token 拉用户资料做校验（无独立接口）
//  3) 两种方式最后都走 completeLogin：落 Token + 解析 userId
//  4) 成功后暴露 loginSuccess，由 UI 跳转
// ============================================================
package com.uno.yhchat.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.EmailLoginRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class LoginViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    /**
     * 登录 UI 状态。
     * 与 Yhchat_MD3 的 LoginUiState 对齐：统一一个 data class，
     * 而不是 sealed class，方便页面局部更新（只改 error 不清 loading）。
     */
    data class UiState(
        val isLoading: Boolean = false,
        val error: String? = null,
        val loginSuccess: Boolean = false,
        val userId: String = ""
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    // ---------------- 邮箱 + 密码登录 ----------------

    fun loginWithEmail(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            showError("请输入邮箱和密码")
            return
        }
        viewModelScope.launch {
            _uiState.value = UiState(isLoading = true)
            runCatching {
                // 1) 复用已保存的 deviceId，没有则生成（登录设备标识）
                val deviceId = ensureDeviceId()

                // 2) 真实登录请求（Base URL 为 YHCHAT_API_BASE 占位）
                val response = ApiClient.apiService.emailLogin(
                    EmailLoginRequest(
                        email = email.trim(),
                        password = password,
                        deviceId = deviceId
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body == null || !body.isSuccess) {
                    val serverMsg = body?.msg?.takeIf { it.isNotBlank() }
                    throw IllegalStateException(serverMsg ?: "登录失败（HTTP ${response.code()}）")
                }
                val token = body.data?.token?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("登录响应缺少 Token")

                // 3) 落 Token + 解析 userId（拉资料失败不阻断登录）
                completeLogin(token, requireVerify = false)
            }.onFailure { e ->
                _uiState.value = UiState(error = e.message ?: "登录失败，请稍后重试")
            }
        }
    }

    // ---------------- Token 直接登录 ----------------

    /**
     * Token 登录：云湖没有「token 换 token」的接口，
     * 直接把 token 当作已授权凭证，用它拉一次用户资料来验证有效性。
     * 若 token 失效，接口会返回非 2xx 或解析不出用户，此时报错。
     */
    fun loginWithToken(token: String) {
        val trimmed = token.trim()
        if (trimmed.isBlank()) {
            showError("请输入 Token")
            return
        }
        viewModelScope.launch {
            _uiState.value = UiState(isLoading = true)
            runCatching {
                completeLogin(trimmed, requireVerify = true)
            }.onFailure { e ->
                _uiState.value = UiState(error = e.message ?: "Token 登录失败")
            }
        }
    }

    // ---------------- 内部实现 ----------------

    /**
     * 统一收尾：验证 token（可选）→ 保存 → 置成功态。
     * @param requireVerify Token 登录必须校验通过；邮箱登录刚签发 token，校验失败可容忍
     */
    private suspend fun completeLogin(token: String, requireVerify: Boolean) {
        val profile = runCatching { fetchProfile(token) }.getOrElse { e ->
            if (requireVerify) throw e else null
        }

        // 拿不到用户 ID 时用 token 尾部兜底（与 Yhchat_MD3 的兜底策略一致）
        val userId = profile?.id?.takeIf { it.isNotBlank() } ?: "user_${token.takeLast(8)}"

        tokenDataStore.saveToken(token, userId)
        _uiState.value = UiState(loginSuccess = true, userId = userId)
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

    /** 复用或生成 deviceId（登录必需） */
    private suspend fun ensureDeviceId(): String =
        tokenDataStore.deviceIdFlow.firstOrNull()?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().replace("-", "").also {
                tokenDataStore.saveDeviceId(it)
            }

    /** 清除错误提示（切换登录方式 / 修改输入时调用） */
    fun clearError() {
        if (_uiState.value.error != null) {
            _uiState.value = _uiState.value.copy(error = null)
        }
    }

    private fun showError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }
}
