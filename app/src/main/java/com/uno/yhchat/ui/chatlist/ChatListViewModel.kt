// ============================================================
// Uno — ChatListViewModel.kt
// 会话列表：POST /v1/conversation/list（Protobuf）
// 只做「拉一次、展示、下拉重试」，不做分页与增量 md5。
// 实时：收到 WebSocket 新消息 / 撤回后，合并 300ms 内的多次推送再刷新。
// ============================================================
package com.uno.yhchat.ui.chatlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.StickyItem
import com.uno.yhchat.data.model.StickyOperationRequest
import com.uno.yhchat.data.model.StickyTopRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.WebSocketManager
import com.uno.yhchat.proto.ConversationListRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
        val stickyItems: List<StickyItem> = emptyList(),
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var refreshPending = false

    init {
        refresh()
        observeRealtime()
    }

    /** 推送只用来触发刷新，列表内容仍以服务端为准（未读数、预览文案都在服务端算） */
    private fun observeRealtime() {
        viewModelScope.launch {
            WebSocketManager.getInstance().events.collect { event ->
                when (event) {
                    is WebSocketManager.WsEvent.NewMessage,
                    is WebSocketManager.WsEvent.MessageRecalled -> scheduleRefresh()

                    else -> Unit
                }
            }
        }
    }

    private fun scheduleRefresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(300)
            refresh()
        }
    }

    /** 退出登录：清掉本地凭证，UI 收到 sessionExpired 后回登录页 */
    fun logout() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.value = UiState(sessionExpired = true)
        }
    }

    /** 单独拉取置顶会话；失败静默，保留上次结果 */
    private suspend fun fetchSticky(token: String) {
        runCatching {
            val response = ApiClient.apiService.getStickyList(token)
            if (response.isSuccessful && response.body()?.isSuccess == true) {
                response.body()?.data?.sticky.orEmpty()
            } else {
                null
            }
        }.getOrNull()?.let { sticky ->
            _uiState.value = _uiState.value.copy(stickyItems = sticky)
        }
    }

    /** 取消置顶：成功后在本地移除并重新拉取置顶列表校准顺序 */
    fun unpinSticky(sticky: StickyItem) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val response = ApiClient.apiService.deleteSticky(
                    token,
                    StickyOperationRequest(chatId = sticky.chatId, chatType = sticky.chatType)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                val body = response.body()
                if (!response.isSuccessful || body?.isSuccess != true) {
                    _uiState.value = _uiState.value.copy(
                        error = body?.msg?.takeIf { it.isNotBlank() }
                            ?: "取消置顶失败（HTTP ${response.code()}）"
                    )
                    return@launch
                }
                _uiState.value = _uiState.value.copy(
                    stickyItems = _uiState.value.stickyItems.filterNot { it.id == sticky.id },
                    error = null
                )
                fetchSticky(token)
            } catch (e: SessionExpiredException) {
                tokenDataStore.clear()
                _uiState.value = UiState(sessionExpired = true)
            } catch (e: IOException) {
                _uiState.value = _uiState.value.copy(error = "取消置顶失败：网络连接失败")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "取消置顶失败：${e.message ?: "未知错误"}"
                )
            }
        }
    }

    /** 把某条置顶会话移到最前面（调用 topping，本地先调整顺序再校准） */
    fun topSticky(sticky: StickyItem) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val response = ApiClient.apiService.topSticky(
                    token,
                    StickyTopRequest(id = sticky.id)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                val body = response.body()
                if (!response.isSuccessful || body?.isSuccess != true) {
                    _uiState.value = _uiState.value.copy(
                        error = body?.msg?.takeIf { it.isNotBlank() }
                            ?: "置顶到最前失败（HTTP ${response.code()}）"
                    )
                    return@launch
                }
                val current = _uiState.value
                val target = current.stickyItems.firstOrNull { it.id == sticky.id } ?: sticky
                _uiState.value = current.copy(
                    stickyItems = listOf(target) + current.stickyItems.filterNot { it.id == sticky.id },
                    error = null
                )
                fetchSticky(token)
            } catch (e: SessionExpiredException) {
                tokenDataStore.clear()
                _uiState.value = UiState(sessionExpired = true)
            } catch (e: IOException) {
                _uiState.value = _uiState.value.copy(error = "置顶到最前失败：网络连接失败")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "置顶到最前失败：${e.message ?: "未知错误"}"
                )
            }
        }
    }

    /** 拉取会话列表（首次进入、下拉刷新、失败重试都走这里） */
    fun refresh() {
        if (_uiState.value.isLoading) {
            // 正在拉取时又来推送：记一笔，等这次结束再补一次，避免推送被吞
            refreshPending = true
            return
        }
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
                _uiState.value = UiState(items = conversations, stickyItems = _uiState.value.stickyItems)

                // 置顶会话单独拉：失败不影响普通会话列表
                fetchSticky(token)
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
            } finally {
                if (refreshPending) {
                    refreshPending = false
                    delay(200)
                    refresh()
                }
            }
        }
    }
}
