// ============================================================
// Uno — MineViewModel.kt
// 「我的」：GET /v1/user/info（Protobuf），拿到当前登录用户资料。
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.io.IOException

class MineViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val profile: UserInfo? = null,
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** 拉取自身资料（进入页面、点刷新、失败重试） */
    fun load() {
        if (_uiState.value.isLoading && _uiState.value.profile != null) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(isLoading = false, sessionExpired = true)
                    return@launch
                }

                val response = ApiClient.apiService.getUserInfo(token)
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) {
                    _uiState.value = UiState(
                        isLoading = false,
                        error = "加载失败（HTTP ${response.code()}）"
                    )
                    return@launch
                }

                val bytes = response.body()?.bytes()
                    ?: throw IllegalStateException("用户信息响应为空")
                val profile = ProtoDecoder.decodeUserInfo(bytes).getOrThrow()
                _uiState.value = UiState(isLoading = false, profile = profile)
            } catch (e: SessionExpiredException) {
                tokenDataStore.clear()
                _uiState.value = UiState(isLoading = false, sessionExpired = true)
            } catch (e: IOException) {
                _uiState.value = UiState(isLoading = false, error = "网络连接失败，请稍后重试")
            } catch (e: Exception) {
                _uiState.value = UiState(isLoading = false, error = e.message ?: "加载失败")
            }
        }
    }

    /** 退出登录：清本地凭证，UI 收到 sessionExpired 后回登录页 */
    fun logout() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.value = UiState(isLoading = false, sessionExpired = true)
        }
    }
}
