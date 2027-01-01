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
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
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

    /**
     * 选图 → 七牛上传 → 设置为指定范围的背景。
     * scope="all" 时设云端 chatId="all"（全局聊天背景）并把展示 URL 存本地，
     * 供 MainScreen 铺到会话列表 / 社区等所有页面；scope="chats" 时按当前 chatId 设置。
     */
    fun uploadAndSet(context: Context, uri: Uri, chatId: String, scope: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUploading = true)
            try {
                val token = tokenStore.tokenFlow.firstOrNull().orEmpty()
                if (token.isBlank()) {
                    _uiState.value = _uiState.value.copy(isUploading = false, toast = "未登录")
                    return@launch
                }
                val userId = tokenStore.userIdFlow.firstOrNull().orEmpty()
                val isGlobal = scope == "all" || chatId == "all"
                val targetChatId = if (isGlobal) "all" else chatId

                // 1) 上传到七牛，拿到文件 key
                val result = QiniuUploader.uploadImage(context.applicationContext, uri, token)
                // 2) 用 key 设置背景
                val req = SetChatBackgroundRequest(userId = userId, chatId = targetChatId, url = result.key)
                val resp = api.setChatBackground(token, req)
                val body = resp.body()
                if (resp.isSuccessful && body != null && body.isSuccess) {
                    val settings = UnoApplication.instance.settingsDataStore
                    settings.setBackgroundScope(if (isGlobal) "all" else scope)
                    if (isGlobal) settings.setAppBackgroundUrl(result.url)
                    _uiState.value = _uiState.value.copy(
                        isUploading = false,
                        toast = if (isGlobal) "已应用到所有页面" else "背景已设置"
                    )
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

    /** 切换应用范围：仅聊天 / 所有页面。切到所有页面时把云端全局背景铺开；切回仅聊天时停用。 */
    fun setScope(scope: String) {
        viewModelScope.launch {
            val settings = UnoApplication.instance.settingsDataStore
            settings.setBackgroundScope(scope)
            if (scope != "all") {
                _uiState.value = _uiState.value.copy(toast = "背景仅应用于聊天页")
                return@launch
            }
            // 切到「所有页面」：优先复用当前已保存的全局背景，否则从云端列表找 chatId="all"
            val token = tokenStore.tokenFlow.firstOrNull().orEmpty()
            val saved = settings.appBackgroundUrlFlow.firstOrNull().orEmpty()
            if (saved.isNotBlank()) {
                _uiState.value = _uiState.value.copy(toast = "已应用到所有页面")
                return@launch
            }
            val list = runCatching {
                api.getChatBackgroundList(token).body()?.data?.list ?: emptyList()
            }.getOrDefault(emptyList())
            val globalUrl = list.firstOrNull { it.chatId == "all" && it.imgUrl.isNotBlank() }?.imgUrl
            settings.setAppBackgroundUrl(resolveBackgroundUrl(globalUrl))
            _uiState.value = _uiState.value.copy(
                toast = if (globalUrl.isNullOrBlank()) "请点右上角上传背景图" else "已应用到所有页面"
            )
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
                    if (chatId == "all") {
                        UnoApplication.instance.settingsDataStore.setAppBackgroundUrl("")
                    }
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
