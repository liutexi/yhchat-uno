// ============================================================
// Uno — LoginViewModel.kt
// 登录逻辑：参考 Yhchat_MD3 的真实登录流程
//  1) 生成/复用 deviceId（DataStore 持久化）
//  2) 调用 POST /v1/user/email-login（占位 API）
//  3) 成功后把 Token 存入 DataStore
//  4) 暴露登录成功状态，由 UI 跳转并连接 WebSocket
// ============================================================
package com.uno.yhchat.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.EmailLoginRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.UUID

class LoginViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    // 登录 UI 状态
    sealed interface LoginState {
        data object Idle : LoginState
        data object Loading : LoginState
        data object Success : LoginState
        data class Error(val message: String) : LoginState
    }

    private val _state = MutableStateFlow<LoginState>(LoginState.Idle)
    val state: StateFlow<LoginState> = _state.asStateFlow()

    /**
     * 邮箱密码登录。
     * @param account 账号（邮箱）
     * @param password 密码
     */
    fun login(account: String, password: String) {
        if (account.isBlank() || password.isBlank()) {
            _state.value = LoginState.Error("账号或密码不能为空")
            return
        }
        viewModelScope.launch {
            _state.value = LoginState.Loading
            runCatching {
                // 1) 复用已保存的 deviceId，没有则生成一个（登录设备标识）
                val deviceId = tokenDataStore.deviceIdFlow.firstOrNull()
                    ?: UUID.randomUUID().toString().replace("-", "").also {
                        tokenDataStore.saveDeviceId(it)
                    }

                // 2) 真实登录请求（Base URL 为 YHCHAT_API_BASE 占位）
                val response = ApiClient.apiService.emailLogin(
                    EmailLoginRequest(
                        email = account.trim(),
                        password = password,
                        deviceId = deviceId
                    )
                )
                val body = response.body()
                if (!response.isSuccessful || body == null || !body.isSuccess) {
                    throw IllegalStateException(body?.msg?.ifBlank { "登录失败" } ?: "网络请求失败")
                }
                val token = body.data?.token
                    ?: throw IllegalStateException("登录响应缺少 Token")

                // 3) 持久化 Token —— 供后续 WebSocket 鉴权与业务接口使用
                tokenDataStore.saveToken(token)
            }.onSuccess {
                _state.value = LoginState.Success
            }.onFailure { e ->
                _state.value = LoginState.Error(e.message ?: "登录失败，请稍后重试")
            }
        }
    }

    /** 清除错误提示，避免返回页面后残留 */
    fun resetState() {
        _state.value = LoginState.Idle
    }
}
