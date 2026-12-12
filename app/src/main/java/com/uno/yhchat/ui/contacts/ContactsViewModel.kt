// ============================================================
// Uno — ContactsViewModel.kt
// 通讯录：POST /v1/friend/address-book-list（Protobuf）
// 服务端按「用户 / 我加入的群聊 / 机器人」分组返回；
// 这里负责拉取、搜索过滤与分组展开/收起状态。
// ============================================================
package com.uno.yhchat.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.ContactGroup
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.AddressBookListRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class ContactsViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = false,
        val groups: List<ContactGroup> = emptyList(),
        val query: String = "",
        val expanded: Map<String, Boolean> = emptyMap(),
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    /** 拉取通讯录（首次进入、下拉刷新、失败重试都走这里） */
    fun refresh() {
        if (_uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = _uiState.value.copy(isLoading = false, sessionExpired = true)
                    return@launch
                }

                val body = AddressBookListRequest.newBuilder()
                    .build()
                    .toByteArray()
                    .toRequestBody("application/x-protobuf".toMediaType())

                val response = ApiClient.apiService.getAddressBookList(token, body)
                if (response.code() == 401 || response.code() == 403) {
                    throw SessionExpiredException()
                }
                if (!response.isSuccessful) {
                    throw IllegalStateException("请求失败（HTTP ${response.code()}）")
                }
                val bytes = response.body()?.bytes()
                    ?: throw IllegalStateException("响应为空")

                val result = ProtoDecoder.decodeAddressBook(bytes)
                result.exceptionOrNull()?.let { e ->
                    if (e is SessionExpiredException) throw e
                    throw e
                }
                val groups = result.getOrDefault(emptyList())
                // 默认全部展开
                _uiState.value = UiState(
                    groups = groups,
                    expanded = groups.associate { it.title to true }
                )
            } catch (e: SessionExpiredException) {
                _uiState.value = _uiState.value.copy(isLoading = false, sessionExpired = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.message?.takeIf { it.isNotBlank() } ?: "获取通讯录失败"
                )
            }
        }
    }

    fun onQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(query = query)
    }

    fun toggleGroup(title: String) {
        val current = _uiState.value
        val next = current.expanded.toMutableMap()
        next[title] = !(next[title] ?: true)
        _uiState.value = current.copy(expanded = next)
    }

    /** 按当前搜索词过滤：标题或联系人名/ID 命中即保留 */
    fun filteredGroups(): List<ContactGroup> {
        val state = _uiState.value
        val q = state.query.trim()
        if (q.isEmpty()) return state.groups
        return state.groups.mapNotNull { group ->
            val matched = group.contacts.filter { c ->
                c.name.contains(q, true) || c.chatId.contains(q, true)
            }
            if (matched.isNotEmpty() || group.title.contains(q, true)) {
                group.copy(contacts = if (matched.isNotEmpty()) matched else group.contacts)
            } else null
        }
    }
}
