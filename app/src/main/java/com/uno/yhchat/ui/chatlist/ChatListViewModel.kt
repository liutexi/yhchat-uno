// ============================================================
// Uno — ChatListViewModel.kt
// 会话列表：POST /v1/conversation/list（Protobuf）
// 只做「拉一次、展示、下拉重试」，不做分页与增量 md5。
// ============================================================
package com.uno.yhchat.ui.chatlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.ConversationListRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class ChatListViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = false,
        val items: List<Conversation> = emptyList(),
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /** 退出登录：清掉本地凭证，UI 收到 sessionExpired 后回登录页 */
    fun logout() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.value = UiState(sessionExpired = true)
        }
    }

    /** 拉取会话列表（首次进入、下拉刷新、失败重试都走这里） */
    fun refresh() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }

                // md5 传空 = 全量拉取
                val body = ConversationListRequest.newBuilder()
                    .build()
                    .toByteArray()
                    .toRequestBody("application/x-protobuf".toMediaType())

                val response = ApiClient.apiService.getConversationList(token, body)
                if (response.code() == 401 || response.code() == 403) {
                    throw SessionExpiredException()
                }
                if (!response.isSuccessful) {
                    // 保留已有列表，只在顶部提示错误
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = "获取会话失败（HTTP ${response.code()}）"
                    )
                    return@launch
                }
                val bytes = response.body()?.bytes()
                    ?: throw IllegalStateException("会话列表响应为空")

                val conversations = ProtoDecoder.decodeConversationList(bytes).getOrThrow()
                _uiState.value = UiState(items = conversations)
            } catch (e: SessionExpiredException) {
                // Token 失效：清掉本地凭证，交给 UI 跳回登录页
                tokenDataStore.clear()
                _uiState.value = UiState(sessionExpired = true)
            } catch (e: IOException) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "网络连接失败，请检查网络后重试"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message ?: "获取会话列表失败"
                )
            }
        }
    }
}
