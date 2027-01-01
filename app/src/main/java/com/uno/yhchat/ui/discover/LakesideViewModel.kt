// ============================================================
// Uno — LakesideViewModel.kt
// 湖畔首页：栏目（推荐 / 群聊 / 社区 / 产品）、搜索、游标翻页与卡片详情。
// 接口参照《云湖湖畔 API 开发指南 1.6.41》。
// ============================================================
package com.uno.yhchat.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.LakesideCard
import com.uno.yhchat.data.model.LakesideIdRequest
import com.uno.yhchat.data.model.LakesideListRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class LakesideViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    data class UiState(
        val tab: Int = TAB_ALL,
        val keyword: String = "",
        val cards: List<LakesideCard> = emptyList(),
        val nextCursor: String = "",
        val isLoading: Boolean = false,
        val isLoadingMore: Boolean = false,
        val isRefreshing: Boolean = false,
        val error: String? = null,
        val detailCard: LakesideCard? = null,
        val detailLoading: Boolean = false,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var seq = 0

    init {
        load(reset = true)
    }

    fun selectTab(tab: Int) {
        if (_uiState.value.tab == tab) return
        _uiState.value = _uiState.value.copy(tab = tab)
        load(reset = true)
    }

    fun onKeywordChange(text: String) {
        _uiState.value = _uiState.value.copy(keyword = text)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(350)
            load(reset = true)
        }
    }

    fun clearKeyword() = onKeywordChange("")

    fun refresh() = load(reset = true, refreshing = true)

    fun loadMore() {
        val state = _uiState.value
        if (state.nextCursor.isBlank() || state.isLoading || state.isLoadingMore || state.isRefreshing) return
        load(reset = false)
    }

    fun openDetail(id: String) {
        if (id.isBlank()) return
        viewModelScope.launch {
            val token = token() ?: return@launch
            _uiState.value = _uiState.value.copy(detailLoading = true, detailCard = null)
            runCatching {
                ApiClient.apiService.getLakesideDetail(token, LakesideIdRequest(id))
            }.onSuccess { resp ->
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession(); return@launch
                }
                val body = resp.body()
                if (resp.isSuccessful && body?.code == 1 && body.data != null) {
                    _uiState.value = _uiState.value.copy(detailCard = body.data, detailLoading = false)
                } else {
                    if (body?.code == -101) expireSession()
                    _uiState.value = _uiState.value.copy(detailCard = null, detailLoading = false)
                }
            }.onFailure {
                _uiState.value = _uiState.value.copy(detailCard = null, detailLoading = false)
            }
        }
    }

    fun dismissDetail() {
        _uiState.value = _uiState.value.copy(detailCard = null, detailLoading = false)
    }

    private fun load(reset: Boolean, refreshing: Boolean = false) {
        loadJob?.cancel()
        val currentSeq = ++seq
        val state = _uiState.value
        val cursor = if (reset) "" else state.nextCursor
        val request = LakesideListRequest(
            tab = state.tab,
            cursor = cursor,
            size = 20,
            excludeCommunity = false,
            keyword = state.keyword
        )
        _uiState.value = state.copy(
            isLoading = reset && !refreshing,
            isLoadingMore = !reset,
            isRefreshing = refreshing,
            error = if (reset) null else state.error
        )
        loadJob = viewModelScope.launch {
            val token = token() ?: run {
                if (currentSeq == seq) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false, isLoadingMore = false, isRefreshing = false
                    )
                }
                return@launch
            }
            runCatching {
                ApiClient.apiService.getLakesideList(token, request.toJsonObject())
            }.onSuccess { resp ->
                if (currentSeq != seq) return@launch
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession(); return@launch
                }
                val body = resp.body()
                if (resp.isSuccessful && body?.code == 1) {
                    val data = body.data
                    val incoming = data?.list.orEmpty()
                    val next = data?.nextCursor.orEmpty()
                        .takeIf { it.isNotBlank() && it != cursor }
                        .orEmpty()
                    val merged = if (reset) incoming else (_uiState.value.cards + incoming)
                        .distinctBy { it.id }
                    _uiState.value = _uiState.value.copy(
                        cards = merged,
                        nextCursor = next,
                        isLoading = false,
                        isLoadingMore = false,
                        isRefreshing = false,
                        error = null
                    )
                } else {
                    if (body?.code == -101) expireSession()
                    _uiState.value = _uiState.value.copy(
                        isLoading = false, isLoadingMore = false, isRefreshing = false,
                        error = body?.msg?.takeIf { it.isNotBlank() } ?: "加载失败"
                    )
                }
            }.onFailure {
                if (currentSeq != seq) return@launch
                _uiState.value = _uiState.value.copy(
                    isLoading = false, isLoadingMore = false, isRefreshing = false,
                    error = it.message ?: "网络异常"
                )
            }
        }
    }

    private suspend fun token(): String? {
        val token = tokenDataStore.tokenFlow.firstOrNull()
        if (token.isNullOrBlank()) {
            expireSession()
            return null
        }
        return token
    }

    private suspend fun expireSession() {
        tokenDataStore.clear()
        _uiState.value = _uiState.value.copy(sessionExpired = true)
    }

    companion object {
        const val TAB_ALL = 0
        const val TAB_GROUP = 1
        const val TAB_COMMUNITY = 2
        const val TAB_PRODUCT = 3

        val TAB_LABELS = listOf("推荐", "群聊", "社区", "产品")
    }
}
