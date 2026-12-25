// ============================================================
// Uno — CoinRecordViewModel.kt
// 金币增减记录：POST /v1/user/gold-coin-increase-decrease-record（分页）
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.CoinRecordItem
import com.uno.yhchat.data.model.CoinRecordRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class CoinRecordViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    companion object {
        const val PAGE_SIZE = 20
    }

    data class UiState(
        val isLoading: Boolean = false,
        val isLoadingMore: Boolean = false,
        val records: List<CoinRecordItem> = emptyList(),
        val total: Int = 0,
        val hasMore: Boolean = true,
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var page = 1

    init {
        refresh()
    }

    fun refresh() {
        if (_uiState.value.isLoading) return
        page = 1
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        loadPage(append = false)
    }

    fun loadMore() {
        val s = _uiState.value
        if (s.isLoading || s.isLoadingMore || !s.hasMore) return
        page++
        _uiState.value = s.copy(isLoadingMore = true)
        loadPage(append = true)
    }

    private fun loadPage(append: Boolean) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) {
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val resp = ApiClient.apiService.getCoinRecords(
                    token,
                    CoinRecordRequest(size = PAGE_SIZE, page = page)
                )
                if (resp.code() == 401 || resp.code() == 403) {
                    tokenDataStore.clear()
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(
                        body?.msg?.takeIf { it.isNotBlank() }
                            ?: "获取金币记录失败（HTTP ${resp.code()}）"
                    )
                }
                val incoming = body.data?.records.orEmpty()
                val current = if (append) _uiState.value.records else emptyList()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    records = current + incoming,
                    total = body.data?.total ?: 0,
                    hasMore = incoming.size >= PAGE_SIZE,
                    error = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = e.message?.takeIf { it.isNotBlank() } ?: "获取金币记录失败"
                )
            }
        }
    }
}
