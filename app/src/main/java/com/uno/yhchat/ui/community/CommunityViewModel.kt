// ============================================================
// Uno — CommunityViewModel.kt
// 社区：推荐 / 最新 / 板块 / 关注 / 我的，分页加载。
//   POST /v1/community/posts/post-list-recommend  （推荐）
//   POST /v1/community/posts/post-list            （最新 / 板块文章）
//   POST /v1/community/ba/following-ba-list       （板块 / 关注）
//   POST /v1/community/ba/list-by-create          （我创建的板块）
//   POST /v1/community/posts/post-collect-list    （收藏的文章）
//   GET  /v1/community/drafts                     （文章草稿）
// ============================================================
package com.uno.yhchat.ui.community

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.ApiResponse
import com.uno.yhchat.data.model.BaItem
import com.uno.yhchat.data.model.BaListRequest
import com.uno.yhchat.data.model.BoardsByCreateRequest
import com.uno.yhchat.data.model.CollectPostListRequest
import com.uno.yhchat.data.model.FollowBaRequest
import com.uno.yhchat.data.model.PostIdRequest
import com.uno.yhchat.data.model.RewardPostRequest
import com.uno.yhchat.data.model.UnfollowBaRequest
import com.uno.yhchat.data.model.PostDraft
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.data.model.PostListRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.UnoToast
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import retrofit2.Response

class CommunityViewModel(
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    companion object {
        const val TAB_RECOMMEND = 0
        const val TAB_LATEST = 1
        const val TAB_BOARDS = 2
        const val TAB_FOLLOWING = 3
        const val TAB_MINE = 4
        const val PAGE_SIZE = 20

        /** 板块分类：官方板块 / 全部板块（官方 + 用户创建） */
        const val BOARD_CATEGORY_OFFICIAL = 0
        const val BOARD_CATEGORY_ALL = 1
    }

    data class MineData(
        val createdBoards: List<BaItem> = emptyList(),
        val collectedPosts: List<PostItem> = emptyList(),
        val drafts: List<PostDraft> = emptyList()
    )

    data class UiState(
        val isLoading: Boolean = false,
        val isLoadingMore: Boolean = false,
        val tab: Int = TAB_RECOMMEND,
        val posts: List<PostItem> = emptyList(),
        val boards: List<BaItem> = emptyList(),
        val boardCategory: Int = BOARD_CATEGORY_OFFICIAL,
        val followedBoardIds: Set<Long> = emptySet(),
        val mine: MineData = MineData(),
        val openBoard: BaItem? = null,
        val hasMore: Boolean = true,
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var page = 1
    private val followingInFlight = HashSet<Long>()

    init {
        refresh()
    }

    val isBoardTab: Boolean
        get() = _uiState.value.let { it.openBoard == null && (it.tab == TAB_BOARDS || it.tab == TAB_FOLLOWING) }

    fun switchTab(tab: Int) {
        val s = _uiState.value
        if (s.tab == tab && s.openBoard == null) return
        _uiState.value = s.copy(
            tab = tab,
            posts = emptyList(),
            boards = emptyList(),
            openBoard = null,
            hasMore = true,
            error = null
        )
        refresh()
    }

    /** 切换「官方板块 / 全部板块」，重新加载当前板块列表 */
    fun switchBoardCategory(category: Int) {
        val s = _uiState.value
        if (s.tab != TAB_BOARDS || s.boardCategory == category) return
        _uiState.value = s.copy(
            boardCategory = category,
            boards = emptyList(),
            isLoading = true,
            error = null
        )
        page = 1
        loadPage(append = false)
    }

    fun openBoard(board: BaItem) {
        _uiState.value = _uiState.value.copy(
            posts = emptyList(),
            openBoard = board,
            hasMore = true,
            error = null
        )
        refresh()
    }

    fun closeBoard() {
        _uiState.value = _uiState.value.copy(
            posts = emptyList(),
            openBoard = null,
            hasMore = true,
            error = null
        )
        refresh()
    }

    /**
     * 关注 / 取消关注板块：以服务端结果为准，不再只做本地假状态。
     * 请求成功后用服务端关注集合校准状态并给出提示；失败时保持原状并提示具体原因。
     */
    fun toggleFollow(board: BaItem) {
        if (board.id <= 0L) return
        synchronized(followingInFlight) {
            if (!followingInFlight.add(board.id)) return
        }
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val s = _uiState.value
                val wasFollowed = board.isFollowed == 1 || board.id in s.followedBoardIds
                val newFollowed = !wasFollowed
                val resp = if (newFollowed) {
                    ApiClient.apiService.followBa(token, FollowBaRequest(board.id))
                } else {
                    ApiClient.apiService.unfollowBa(token, UnfollowBaRequest(board.id))
                }
                checkBoardResponse(resp, if (newFollowed) "关注失败" else "取消关注失败")
                // 服务端确认成功后再提交 UI 状态，避免「假关注」
                val delta = if (newFollowed) 1 else -1
                fun update(b: BaItem): BaItem = if (b.id == board.id) {
                    b.copy(
                        isFollowed = if (newFollowed) 1 else 0,
                        memberNum = (b.memberNum + delta).coerceAtLeast(0)
                    )
                } else b
                val current = _uiState.value
                val followedIds = current.followedBoardIds.toMutableSet().apply {
                    if (newFollowed) add(board.id) else remove(board.id)
                }
                _uiState.value = current.copy(
                    boards = current.boards.map(::update).let { list ->
                        if (!newFollowed && current.tab == TAB_FOLLOWING) list.filter { it.id != board.id }
                        else list
                    },
                    mine = current.mine.copy(
                        createdBoards = current.mine.createdBoards.map(::update)
                    ),
                    openBoard = current.openBoard?.let(::update),
                    followedBoardIds = followedIds
                )
                UnoToast.show(if (newFollowed) "已关注板块" else "已取消关注")
            } catch (e: SessionExpiredException) {
                tokenDataStore.clear()
                _uiState.value = UiState(sessionExpired = true)
            } catch (e: Exception) {
                UnoToast.show(e.message?.takeIf { it.isNotBlank() } ?: "操作失败，请重试")
            } finally {
                synchronized(followingInFlight) { followingInFlight.remove(board.id) }
            }
        }
    }

    fun togglePostLike(post: PostItem) {
        viewModelScope.launch {
            val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
            val prevLiked = post.isLiked == 1
            val prevNum = post.likeNum
            post.isLiked = if (prevLiked) 0 else 1
            post.likeNum = if (prevLiked) (prevNum - 1).coerceAtLeast(0) else prevNum + 1
            _uiState.value = _uiState.value.copy(posts = _uiState.value.posts.toList())
            try {
                val resp = ApiClient.apiService.likePost(token, PostIdRequest(post.id))
                if (resp.code() == 401 || resp.code() == 403) {
                    tokenDataStore.clear()
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val b = resp.body()
                if (!resp.isSuccessful || b == null || b.code != 1) {
                    throw IllegalStateException(b?.msg ?: "操作失败")
                }
            } catch (_: Exception) {
                post.isLiked = if (prevLiked) 1 else 0
                post.likeNum = prevNum
                _uiState.value = _uiState.value.copy(posts = _uiState.value.posts.toList())
            }
        }
    }

    fun triplePost(post: PostItem) {
        viewModelScope.launch {
            val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
            val prevLiked = post.isLiked == 1
            val prevLikes = post.likeNum
            val prevCollected = post.isCollected == 1
            val prevCollects = post.collectNum
            val prevAmount = post.amountNum
            fun replaceState(updated: PostItem) {
                fun mapList(list: List<PostItem>) = list.map { if (it.id == post.id) updated else it }
                val s = _uiState.value
                _uiState.value = s.copy(
                    posts = mapList(s.posts),
                    mine = s.mine.copy(collectedPosts = mapList(s.mine.collectedPosts))
                )
            }
            replaceState(
                post.copy(
                    isLiked = 1,
                    likeNum = if (prevLiked) prevLikes else prevLikes + 1,
                    isCollected = 1,
                    collectNum = if (prevCollected) prevCollects else prevCollects + 1,
                    amountNum = prevAmount + 2.0
                )
            )
            try {
                if (!prevLiked) {
                    val resp = ApiClient.apiService.likePost(token, PostIdRequest(post.id))
                    if (resp.code() == 401 || resp.code() == 403) {
                        tokenDataStore.clear()
                        _uiState.value = UiState(sessionExpired = true)
                        return@launch
                    }
                    val b = resp.body()
                    if (!resp.isSuccessful || b == null || b.code != 1) throw IllegalStateException(b?.msg ?: "点赞失败")
                }
                if (!prevCollected) {
                    val resp = ApiClient.apiService.collectPost(token, PostIdRequest(post.id))
                    if (resp.code() == 401 || resp.code() == 403) {
                        tokenDataStore.clear()
                        _uiState.value = UiState(sessionExpired = true)
                        return@launch
                    }
                    val b = resp.body()
                    if (!resp.isSuccessful || b == null || b.code != 1) throw IllegalStateException(b?.msg ?: "收藏失败")
                }
                val resp = ApiClient.apiService.rewardPost(token, RewardPostRequest(post.id, 2.0))
                if (resp.code() == 401 || resp.code() == 403) {
                    tokenDataStore.clear()
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val b = resp.body()
                if (!resp.isSuccessful || b == null || b.code != 1) throw IllegalStateException(b?.msg ?: "投币失败")
            } catch (_: Exception) {
                replaceState(post)
            }
        }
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
        if (s.openBoard == null && (s.tab == TAB_BOARDS || s.tab == TAB_FOLLOWING)) return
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
                val s = _uiState.value
                if (s.tab == TAB_MINE && s.openBoard == null) {
                    val userId = tokenDataStore.userIdFlow.firstOrNull().orEmpty()
                    val createdResp = runCatching {
                        ApiClient.apiService.getBoardsByCreate(token, BoardsByCreateRequest(userId))
                    }.getOrNull()
                    val collectResp = runCatching {
                        ApiClient.apiService.getCollectPostList(token, CollectPostListRequest(size = 50, page = 1))
                    }.getOrNull()
                    val draftResp = runCatching {
                        ApiClient.apiService.getDraftList(token)
                    }.getOrNull()
                    if (listOf(createdResp, collectResp, draftResp).any {
                            it?.code() == 401 || it?.code() == 403
                        }) {
                        tokenDataStore.clear()
                        _uiState.value = UiState(sessionExpired = true)
                        return@launch
                    }
                    val mine = MineData(
                        createdBoards = createdResp?.body()?.data?.ba.orEmpty(),
                        collectedPosts = collectResp?.body()?.data?.posts.orEmpty(),
                        drafts = draftResp?.body()?.data?.drafts.orEmpty()
                    )
                    _uiState.value = s.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        mine = mine,
                        hasMore = false,
                        error = null
                    )
                    return@launch
                }
                val boardTab = s.openBoard == null && (s.tab == TAB_BOARDS || s.tab == TAB_FOLLOWING)
                if (boardTab) {
                    val (incoming, followedIds) = loadBoardData(token, s)
                    val current = _uiState.value
                    if (current.sessionExpired) return@launch
                    val calibrated = calibrateFollow(incoming, followedIds)
                    _uiState.value = current.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        boards = if (append) current.boards + calibrated else calibrated,
                        followedBoardIds = followedIds ?: current.followedBoardIds,
                        hasMore = false,
                        error = null
                    )
                    return@launch
                }
                val request = PostListRequest(
                    typ = 1,
                    baId = s.openBoard?.id ?: 41,
                    size = PAGE_SIZE,
                    page = page
                )
                val resp = when {
                    s.openBoard != null -> ApiClient.apiService.getLatestPosts(token, request)
                    s.tab == TAB_RECOMMEND -> ApiClient.apiService.getRecommendPosts(token, request)
                    else -> ApiClient.apiService.getLatestPosts(token, request)
                }
                if (resp.code() == 401 || resp.code() == 403) {
                    tokenDataStore.clear()
                    _uiState.value = UiState(sessionExpired = true)
                    return@launch
                }
                val b = resp.body()
                if (!resp.isSuccessful || b == null || b.code != 1) {
                    throw IllegalStateException(b?.msg?.takeIf { it.isNotBlank() }
                        ?: "获取文章失败（HTTP ${resp.code()}）")
                }
                val body = b.data?.posts.orEmpty()
                val current = if (append) _uiState.value.posts else emptyList()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    posts = current + body,
                    hasMore = body.size >= PAGE_SIZE,
                    error = null
                )
            } catch (e: Exception) {
                if (_uiState.value.sessionExpired) return@launch
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    isLoadingMore = false,
                    error = e.message?.takeIf { it.isNotBlank() } ?: "获取文章失败"
                )
            }
        }
    }

    /** 校验板块接口响应，登录过期时统一抛出会话过期。 */
    private fun <T> checkBoardResponse(resp: Response<ApiResponse<T>>, prefix: String) {
        if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
        val b = resp.body()
        if (!resp.isSuccessful || b == null || b.code != 1) {
            throw IllegalStateException(b?.msg?.takeIf { it.isNotBlank() }
                ?: "$prefix（HTTP ${resp.code()}）")
        }
    }

    private suspend fun loadBaListOrNull(token: String, typ: Int, size: Int): List<BaItem>? {
        val resp = runCatching {
            ApiClient.apiService.getBaList(token, BaListRequest(typ = typ, size = size, page = page))
        }.getOrNull() ?: return null
        if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
        val b = resp.body()
        return if (resp.isSuccessful && b != null && b.code == 1) b.data?.ba else null
    }

    /**
     * 板块列表：typ=1 关注 / typ=2 官方 / typ=4 用户创建。
     * 「全部板块」= 官方 + 用户创建合并去重；同时并发拉取真实关注集合校准 isFollowed。
     */
    private suspend fun loadBoardData(
        token: String,
        s: UiState
    ): Pair<List<BaItem>, Set<Long>?> = coroutineScope {
        val followedDeferred = if (s.tab == TAB_FOLLOWING) null else async {
            loadBaListOrNull(token, typ = 1, size = 100)?.map { it.id }?.toSet()
        }
        val incoming = when {
            s.tab == TAB_FOLLOWING -> {
                val resp = ApiClient.apiService.getBaList(token, BaListRequest(typ = 1, size = 50, page = page))
                checkBoardResponse(resp, "获取板块")
                resp.body()!!.data?.ba.orEmpty()
            }
            s.boardCategory == BOARD_CATEGORY_OFFICIAL -> {
                val resp = ApiClient.apiService.getBaList(token, BaListRequest(typ = 2, size = 50, page = page))
                checkBoardResponse(resp, "获取板块")
                resp.body()!!.data?.ba.orEmpty()
            }
            else -> {
                val officialDeferred = async {
                    val resp = ApiClient.apiService.getBaList(token, BaListRequest(typ = 2, size = 50, page = page))
                    checkBoardResponse(resp, "获取板块")
                    resp.body()!!.data?.ba.orEmpty()
                }
                val createdDeferred = async { loadBaListOrNull(token, typ = 4, size = 50).orEmpty() }
                val official = officialDeferred.await()
                val created = createdDeferred.await()
                val seen = HashSet<Long>()
                (official + created).filter { seen.add(it.id) }
            }
        }
        val followedIds = if (s.tab == TAB_FOLLOWING) incoming.map { it.id }.toSet()
        else followedDeferred?.await()
        incoming to followedIds
    }

    private fun calibrateFollow(items: List<BaItem>, followedIds: Set<Long>?): List<BaItem> =
        if (followedIds == null) items
        else items.map { it.copy(isFollowed = if (it.id in followedIds) 1 else 0) }
}
