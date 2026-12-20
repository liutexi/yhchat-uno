// ============================================================
// Uno — CommunityViewModel.kt
// 社区文章列表：推荐 / 最新两页，分页加载。
//   POST /v1/community/posts/post-list-recommend  （推荐）
//   POST /v1/community/posts/post-list            （最新，按分区）
// ============================================================
package com.uno.yhchat.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.data.model.PostListRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class CommunityViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    companion object {
        const val TAB_RECOMMEND = 0
        const val TAB_LATEST = 1
        const val PAGE_SIZE = 20
    }

    data class UiState(
        val isLoading: Boolean = false,
        val isLoadingMore: Boolean = false,
        val tab: Int = TAB_RECOMMEND,
        val posts: List<PostItem> = emptyList(),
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

    fun switchTab(tab: Int) {
        if (_uiState.value.tab == tab) return
        _uiState.value = _uiState.value.copy(tab = tab, posts = emptyList(), hasMore = true, error = null)
        refresh()
    }

    /** 首次进入 / 下拉刷新 / 切 Tab：从第 1 页重新拉 */
    fun refresh() {
        if (_uiState.value.isLoading) return
        page = 1
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        loadPage(append = false)
    }

    /** 加载下一页 */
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
                val isRecommend = _uiState.value.tab == TAB_RECOMMEND
                val request = PostListRequest(
                    typ = 1,
                    baId = 41,          // 云湖主分区
                    size = PAGE_SIZE,
                    page = page
                )
                val resp = if (isRecommend) {
                    ApiClient.apiService.getRecommendPosts(token, request)
                } else {
                    ApiClient.apiService.getLatestPosts(token, request)
                }
                if (resp.code() == 401 || resp.code() == 403) {
                    tokenDataStore.clear()
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg?.takeIf { it.isNotBlank() }
                        ?: "获取文章失败（HTTP ${resp.code()}）")
                }
                val incoming = body.data?.posts.orEmpty()
                val current = if (append) _uiState.value.posts else emptyList()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    posts = current + incoming,
                    hasMore = incoming.size >= PAGE_SIZE,
                    error = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = e.message?.takeIf { it.isNotBlank() } ?: "获取文章失败"
                )
            }
        }
    }
}
