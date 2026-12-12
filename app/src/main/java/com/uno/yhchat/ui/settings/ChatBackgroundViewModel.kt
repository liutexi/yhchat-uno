// ============================================================
// Uno — ChatBackgroundViewModel.kt
// 聊天背景设置：云端背景列表 + 七牛上传 + 设置/删除背景。
// 接口对齐 v1/chat-background/list|edit，上传复用 QiniuUploader。
// ============================================================
package com.uno.yhchat.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.ChatBackground
import com.uno.yhchat.data.model.SetChatBackgroundRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.QiniuUploader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

data class ChatBackgroundUiState(
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val backgrounds: List<ChatBackground> = emptyList(),
    val toast: String? = null
)

class ChatBackgroundViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(ChatBackgroundUiState())
    val uiState: StateFlow<ChatBackgroundUiState> = _uiState.asStateFlow()

    private val api = ApiClient.apiService
    private val tokenStore = UnoApplication.instance.tokenDataStore

    fun consumeToast() {
        _uiState.value = _uiState.value.copy(toast = null)
    }

    /** 加载背景配置列表 */
    fun loadBackgrounds() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            try {
                val token = tokenStore.tokenFlow.firstOrNull().orEmpty()
                val resp = api.getChatBackgroundList(token)
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        backgrounds = body.data?.list ?: emptyList()
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        toast = body?.msg?.ifBlank { "加载失败" } ?: "加载失败"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    toast = "加载失败：${e.message ?: "网络错误"}"
                )
            }
        }
    }

    /** 选图 → 七牛上传 → 设置为指定 chatId 的背景 */
    fun uploadAndSet(context: Context, uri: Uri, chatId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploading = true)
            try {
                val token = tokenStore.tokenFlow.firstOrNull().orEmpty()
                if (token.isBlank()) {
                    _uiState.value = _uiState.value.copy(isUploading = false, toast = "未登录")
                    return@launch
                }
                val userId = tokenStore.userIdFlow.firstOrNull().orEmpty()

                // 1) 上传到七牛，拿到文件 key
                val result = QiniuUploader.uploadImage(context.applicationContext, uri, token)
                // 2) 用 key 设置背景
                val req = SetChatBackgroundRequest(userId = userId, chatId = chatId, url = result.key)
                val resp = api.setChatBackground(token, req)
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.isSuccess) {
                    _uiState.value = _uiState.value.copy(isUploading = false, toast = "背景已设置")
                    loadBackgrounds()
                } else {
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        toast = body?.msg?.ifBlank { "设置失败" } ?: "设置失败"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isUploading = false,
                    toast = "设置失败：${e.message ?: "网络错误"}"
                )
            }
        }
    }

    /** 删除背景：edit 时传空 url */
    fun deleteBackground(chatId: String) {
        viewModelScope.launch {
            try {
                val token = tokenStore.tokenFlow.firstOrNull().orEmpty()
                val userId = tokenStore.userIdFlow.firstOrNull().orEmpty()
                val req = SetChatBackgroundRequest(userId = userId, chatId = chatId, url = "")
                val resp = api.setChatBackground(token, req)
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.isSuccess) {
                    _uiState.value = _uiState.value.copy(toast = "已恢复默认")
                    loadBackgrounds()
                } else {
                    _uiState.value = _uiState.value.copy(toast = "删除失败")
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(toast = "删除失败：${e.message ?: "网络错误"}")
            }
        }
    }
}
