// ============================================================
// Uno — DiscoverViewModel.kt
// 发现页：机器人广场（轮播 + 机器人列表）、群聊推荐（分类 + 搜索）与表情广场。
// 接口参照 Murexide 的 DiscoverRepository。
// ============================================================
package com.uno.yhchat.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.DiscoverBanner
import com.uno.yhchat.data.model.DiscoverBotItem
import com.uno.yhchat.data.model.DiscoverGroupCategory
import com.uno.yhchat.data.model.DiscoverGroupItem
import com.uno.yhchat.data.model.DiscoverGroupRecommendRequest
import com.uno.yhchat.data.network.ApiClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

class DiscoverViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    companion object {
        const val TAB_BOTS = 0
        const val TAB_GROUPS = 1
        const val TAB_STICKERS = 2
    }

    data class UiState(
        val tab: Int = TAB_BOTS,
        // 机器人广场
        val banners: List<DiscoverBanner> = emptyList(),
        val bots: List<DiscoverBotItem> = emptyList(),
        val isLoadingBots: Boolean = false,
        val isRefreshingBots: Boolean = false,
        val botsError: String? = null,
        // 群聊推荐
        val categories: List<DiscoverGroupCategory> = emptyList(),
        val selectedParent: DiscoverGroupCategory? = null,
        val selectedCategoryId: Int = 0,
        val keyword: String = "",
        val groups: List<DiscoverGroupItem> = emptyList(),
        val isLoadingGroups: Boolean = false,
        val isRefreshingGroups: Boolean = false,
        val groupsError: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var groupsSeq = 0

    init {
        loadBanners()
        loadBots()
        loadCategories()
        loadGroups()
    }

    fun selectTab(tab: Int) {
        if (_uiState.value.tab == tab) return
        _uiState.value = _uiState.value.copy(tab = tab)
    }

    private suspend fun token(): String? {
        val token = tokenDataStore.tokenFlow.firstOrNull()
        if (token.isNullOrBlank()) {
            _uiState.value = _uiState.value.copy(sessionExpired = true)
            return null
        }
        return token
    }

    private suspend fun expireSession() {
        tokenDataStore.clear()
        _uiState.value = _uiState.value.copy(sessionExpired = true)
    }

    private fun emptyJson() = "{}".toRequestBody("application/json".toMediaType())

    fun loadBanners() {
        viewModelScope.launch {
            try {
                val token = token() ?: return@launch
                val resp = ApiClient.apiService.getBotBanners(token, emptyJson())
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession(); return@launch
                }
                val body = resp.body()
                if (resp.isSuccessful && body?.code == 1) {
                    _uiState.value = _uiState.value.copy(
                        banners = body.data?.banners.orEmpty().sortedBy { it.sort }
                    )
                }
            } catch (_: Exception) {
                // 轮播图加载失败不影响机器人列表
            }
        }
    }

    fun loadBots(refresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoadingBots = !refresh && _uiState.value.bots.isEmpty(),
                isRefreshingBots = refresh && _uiState.value.bots.isNotEmpty(),
                botsError = null
            )
            try {
                val token = token() ?: run {
                    _uiState.value = _uiState.value.copy(isLoadingBots = false, isRefreshingBots = false)
                    return@launch
                }
                val resp = ApiClient.apiService.getBotNewList(token, emptyJson())
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession()
                    _uiState.value = _uiState.value.copy(isLoadingBots = false, isRefreshingBots = false)
                    return@launch
                }
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg?.takeIf { it.isNotBlank() }
                        ?: "获取机器人列表失败（HTTP ${resp.code()}）")
                }
                _uiState.value = _uiState.value.copy(
                    bots = body.data?.bots.orEmpty(),
                    isLoadingBots = false,
                    isRefreshingBots = false,
                    botsError = null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingBots = false,
                    isRefreshingBots = false,
                    botsError = e.message?.takeIf { it.isNotBlank() } ?: "获取机器人列表失败"
                )
            }
        }
    }

    fun refreshBots() {
        loadBanners()
        loadBots(refresh = true)
    }

    fun loadCategories() {
        viewModelScope.launch {
            try {
                val token = token() ?: return@launch
                val resp = ApiClient.apiService.getGroupCategories(token)
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession(); return@launch
                }
                val body = resp.body()
                if (resp.isSuccessful && body?.code == 1) {
                    _uiState.value = _uiState.value.copy(
                        categories = body.data?.category.orEmpty()
                    )
                }
            } catch (_: Exception) {
                // 分类加载失败时仍可搜索全部群聊
            }
        }
    }

    fun selectParent(category: DiscoverGroupCategory?) {
        _uiState.value = _uiState.value.copy(
            selectedParent = category,
            selectedCategoryId = category?.id ?: 0
        )
        loadGroups()
    }

    fun selectCategory(categoryId: Int) {
        if (_uiState.value.selectedCategoryId == categoryId) return
        _uiState.value = _uiState.value.copy(selectedCategoryId = categoryId)
        loadGroups()
    }

    fun onKeywordChange(value: String) {
        _uiState.value = _uiState.value.copy(keyword = value)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(300)
            loadGroups()
        }
    }

    fun clearKeyword() {
        searchJob?.cancel()
        _uiState.value = _uiState.value.copy(keyword = "")
        loadGroups()
    }

    fun loadGroups(refresh: Boolean = false) {
        val seq = ++groupsSeq
        val snapshot = _uiState.value
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoadingGroups = !refresh && snapshot.groups.isEmpty(),
                isRefreshingGroups = refresh && snapshot.groups.isNotEmpty(),
                groupsError = null
            )
            try {
                val token = token() ?: run {
                    _uiState.value = _uiState.value.copy(isLoadingGroups = false, isRefreshingGroups = false)
                    return@launch
                }
                val resp = ApiClient.apiService.getRecommendedGroups(
                    token,
                    DiscoverGroupRecommendRequest(
                        categoryId = snapshot.selectedCategoryId,
                        keyword = snapshot.keyword
                    )
                )
                if (resp.code() == 401 || resp.code() == 403) {
                    expireSession()
                    _uiState.value = _uiState.value.copy(isLoadingGroups = false, isRefreshingGroups = false)
                    return@launch
                }
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg?.takeIf { it.isNotBlank() }
                        ?: "获取推荐群聊失败（HTTP ${resp.code()}）")
                }
                if (seq != groupsSeq) return@launch
                _uiState.value = _uiState.value.copy(
                    groups = body.data?.groups.orEmpty(),
                    isLoadingGroups = false,
                    isRefreshingGroups = false,
                    groupsError = null
                )
            } catch (e: Exception) {
                if (seq != groupsSeq) return@launch
                _uiState.value = _uiState.value.copy(
                    isLoadingGroups = false,
                    isRefreshingGroups = false,
                    groupsError = e.message?.takeIf { it.isNotBlank() } ?: "获取推荐群聊失败"
                )
            }
        }
    }

    fun refreshGroups() {
        loadCategories()
        loadGroups(refresh = true)
    }
}
