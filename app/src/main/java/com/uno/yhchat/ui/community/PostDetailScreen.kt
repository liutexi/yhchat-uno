// ============================================================
// Uno — PostDetailScreen.kt
// 文章详情页（MD3e 风格）：作者信息 + Markdown 正文 + 点赞 + 评论区。
//   文章详情  POST /v1/community/posts/post-detail
//   文章点赞  POST /v1/community/posts/post-like
//   评论列表  POST /v1/community/comment/comment-list
//   发送评论  POST /v1/community/comment/comment
//   评论点赞  POST /v1/community/comment/comment-like
// ============================================================
package com.uno.yhchat.ui.community

import com.uno.yhchat.ui.common.UnoMochiSheet
import ui.feice.mochi.basic.MochiSheetDetent

import com.uno.yhchat.ui.common.UnoIconDropdownMenu
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.unoMochiDropdownColors

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.CommentItem
import com.uno.yhchat.data.model.CommentLikeRequest
import com.uno.yhchat.data.model.CommentListRequest
import com.uno.yhchat.data.model.CommentSendRequest
import com.uno.yhchat.data.model.PostIdRequest
import com.uno.yhchat.data.model.RewardPostRequest
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.chat.URL_REGEX
import com.uno.yhchat.ui.chat.parseArticleId
import com.uno.yhchat.ui.common.CoilImageTransformer
import com.uno.yhchat.ui.common.CommentImageTransformer
import com.uno.yhchat.ui.common.LatexMarkdown
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.LocalPageScroll
import com.uno.yhchat.ui.common.pageScroll
import com.uno.yhchat.ui.common.rememberPageScrollState
import com.uno.yhchat.ui.common.rememberScrollProgress
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.theme.materialSource
import dev.chrisbanes.haze.rememberHazeState
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import com.mikepenz.markdown.model.MarkdownState
import com.mikepenz.markdown.model.rememberMarkdownState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    postId: Long,
    onBack: () -> Unit,
    onSharePost: (PostItem) -> Unit = {},
    onOpenPost: (Long) -> Unit = {},
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    // 社区列表进入时已预填详情缓存，直接用列表中的完整正文秒开，再后台静默刷新
    val cachedPost = remember(postId) { PostDetailCache.get(postId) }
    var post by remember(postId) { mutableStateOf(cachedPost) }
    var loading by remember(postId) { mutableStateOf(cachedPost == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var liked by remember { mutableStateOf(false) }
    var likeNum by remember { mutableStateOf(0) }
    var likeBusy by remember { mutableStateOf(false) }
    var collected by remember { mutableStateOf(false) }
    var collectNum by remember { mutableStateOf(0) }
    var collectBusy by remember { mutableStateOf(false) }
    var showRewardDialog by remember { mutableStateOf(false) }
    val commentFocusRequester = remember { FocusRequester() }
    var rewardAmount by remember { mutableStateOf(0.0) }
    var rewardBusy by remember { mutableStateOf(false) }
    var tripleBusy by remember { mutableStateOf(false) }
    var tripleAnimToken by remember { mutableIntStateOf(0) }
    var showTripleAnim by remember { mutableStateOf(false) }
    val tripleAlpha by animateFloatAsState(
        targetValue = if (showTripleAnim) 1f else 0f,
        animationSpec = tween(220),
        label = "triple_anim_alpha"
    )

    LaunchedEffect(tripleAnimToken) {
        if (tripleAnimToken > 0) {
            showTripleAnim = true
            delay(2200)
            showTripleAnim = false
        }
    }

    val comments = remember(postId) { mutableStateListOf<CommentItem>() }
    var commentsLoading by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    var sendingComment by remember { mutableStateOf(false) }
    val listState = remember { androidx.compose.foundation.lazy.LazyListState() }

    suspend fun requireToken(): String {
        val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
        if (token.isNullOrBlank()) throw SessionExpiredException()
        return token
    }

    // 加载评论
    fun loadComments() {
        if (commentsLoading) return
        commentsLoading = true
        scope.launch {
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.getCommentList(
                    token, CommentListRequest(postId = postId, size = 30, page = 1)
                )
                val body = resp.body()
                if (resp.isSuccessful && body?.code == 1) {
                    comments.clear()
                    comments.addAll(body.data?.comments.orEmpty())
                }
            } catch (_: Exception) {
            } finally {
                commentsLoading = false
            }
        }
    }

    // 加载文章详情：命中缓存时立即显示正文；评论与详情刷新延后到首帧之后，避免抢占首屏
    LaunchedEffect(postId) {
        val cached = cachedPost
        if (cached != null) {
            post = cached
            loading = false
            liked = cached.isLiked == 1
            likeNum = cached.likeNum
            collected = cached.isCollected == 1
            collectNum = cached.collectNum
            rewardAmount = cached.amountNum
            PostMarkdownCache.prewarm(postId, cached.content)
            delay(120)
            loadComments()
        } else {
            loading = true
        }
        error = null
        try {
            val token = requireToken()
            val resp = ApiClient.apiService.getPostDetail(token, PostIdRequest(id = postId))
            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
            val body = resp.body()
            if (!resp.isSuccessful || body == null || body.code != 1) {
                throw IllegalStateException(body?.msg?.takeIf { it.isNotBlank() } ?: "加载文章失败")
            }
            val p = body.data?.post ?: throw IllegalStateException("文章不存在")
            PostDetailCache.put(p)
            // 后台预解析 AST：未命中缓存时在设置 post 前完成，首帧直接渲染无二次解析
            if (PostMarkdownCache.getState(p.id, p.content) == null) {
                PostMarkdownCache.ensureParsed(p.id, p.content)
            }
            val sameBody = post?.content == p.content
            if (!sameBody) post = p
            post?.commentNum = p.commentNum
            liked = p.isLiked == 1
            likeNum = p.likeNum
            collected = p.isCollected == 1
            collectNum = p.collectNum
            rewardAmount = p.amountNum
            if (cached == null) loadComments()
        } catch (e: SessionExpiredException) {
            onBack()
            onSessionExpired()
        } catch (e: Exception) {
            // 已有缓存正文时不因刷新失败而覆盖成错误页
            if (post == null) error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun togglePostLike() {
        if (likeBusy) return
        scope.launch {
            likeBusy = true
            val prevLiked = liked
            val prevNum = likeNum
            liked = !prevLiked
            likeNum = if (prevLiked) (prevNum - 1).coerceAtLeast(0) else prevNum + 1
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.likePost(token, PostIdRequest(id = postId))
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "操作失败")
                }
            } catch (e: SessionExpiredException) {
                liked = prevLiked
                likeNum = prevNum
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                liked = prevLiked
                likeNum = prevNum
            } finally {
                likeBusy = false
            }
        }
    }

    fun toggleCollect() {
        if (collectBusy) return
        scope.launch {
            collectBusy = true
            val prevCollected = collected
            val prevNum = collectNum
            collected = !prevCollected
            collectNum = if (prevCollected) (prevNum - 1).coerceAtLeast(0) else prevNum + 1
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.collectPost(token, PostIdRequest(id = postId))
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "操作失败")
                }
            } catch (e: SessionExpiredException) {
                collected = prevCollected
                collectNum = prevNum
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                collected = prevCollected
                collectNum = prevNum
            } finally {
                collectBusy = false
            }
        }
    }

    fun rewardPost(amount: Double) {
        if (rewardBusy || amount <= 0) return
        scope.launch {
            rewardBusy = true
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.rewardPost(
                    token, RewardPostRequest(postId, amount)
                )
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "投币失败")
                }
                rewardAmount += amount
                showRewardDialog = false
                UnoToast.show("投币成功")
            } catch (e: SessionExpiredException) {
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                UnoToast.show(e.message ?: "投币失败")
            } finally {
                rewardBusy = false
            }
        }
    }

    fun tripleAction() {
        if (tripleBusy) return
        tripleAnimToken++
        scope.launch {
            tripleBusy = true
            val token = try {
                requireToken()
            } catch (e: SessionExpiredException) {
                onBack()
                onSessionExpired()
                tripleBusy = false
                return@launch
            }
            val prevLiked = liked
            val prevLikeNum = likeNum
            val prevCollected = collected
            val prevCollectNum = collectNum
            val prevReward = rewardAmount
            if (!prevLiked) {
                liked = true
                likeNum = prevLikeNum + 1
            }
            if (!prevCollected) {
                collected = true
                collectNum = prevCollectNum + 1
            }
            rewardAmount = prevReward + 2.0
            try {
                if (!prevLiked) {
                    val resp = ApiClient.apiService.likePost(token, PostIdRequest(id = postId))
                    if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                    val body = resp.body()
                    if (!resp.isSuccessful || body == null || body.code != 1) {
                        throw IllegalStateException(body?.msg ?: "点赞失败")
                    }
                }
                if (!prevCollected) {
                    val resp = ApiClient.apiService.collectPost(token, PostIdRequest(id = postId))
                    if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                    val body = resp.body()
                    if (!resp.isSuccessful || body == null || body.code != 1) {
                        throw IllegalStateException(body?.msg ?: "收藏失败")
                    }
                }
                val resp = ApiClient.apiService.rewardPost(token, RewardPostRequest(postId, 2.0))
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "投币失败")
                }
            } catch (e: SessionExpiredException) {
                liked = prevLiked
                likeNum = prevLikeNum
                collected = prevCollected
                collectNum = prevCollectNum
                rewardAmount = prevReward
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                liked = prevLiked
                likeNum = prevLikeNum
                collected = prevCollected
                collectNum = prevCollectNum
                rewardAmount = prevReward
                UnoToast.show(e.message ?: "一键三连失败")
            } finally {
                tripleBusy = false
            }
        }
    }

    fun toggleCommentLike(comment: CommentItem) {
        scope.launch {
            val prevLiked = comment.isLiked == 1
            val prevNum = comment.likeNum
            comment.isLiked = if (prevLiked) 0 else 1
            comment.likeNum = if (prevLiked) (prevNum - 1).coerceAtLeast(0) else prevNum + 1
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.likeComment(token, CommentLikeRequest(id = comment.id))
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "操作失败")
                }
            } catch (e: SessionExpiredException) {
                comment.isLiked = if (prevLiked) 1 else 0
                comment.likeNum = prevNum
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                comment.isLiked = if (prevLiked) 1 else 0
                comment.likeNum = prevNum
            }
        }
    }

    fun sendComment() {
        val text = commentText.trim()
        if (text.isBlank() || sendingComment) return
        scope.launch {
            sendingComment = true
            try {
                val token = requireToken()
                val resp = ApiClient.apiService.sendComment(
                    token, CommentSendRequest(postId = postId, commentId = 0L, content = text)
                )
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null || body.code != 1) {
                    throw IllegalStateException(body?.msg ?: "发送失败")
                }
                commentText = ""
                loadComments()
                post?.let { it.commentNum = it.commentNum + 1 }
            } catch (e: SessionExpiredException) {
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
            } finally {
                sendingComment = false
            }
        }
    }

    fun sharePost() {
        post?.let(onSharePost)
    }

    val hazeState = rememberHazeState()
    val liquidEnabled = LocalLiquidGlassEnabled.current
    val liquidBackdrop = if (liquidEnabled) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else null
    val pageScroll = rememberPageScrollState()
    val barHidden = rememberScrollProgress(away = 64.dp, page = pageScroll)

    CompositionLocalProvider(
        LocalLiquidGlassBackdrop provides liquidBackdrop,
        LocalHazeState provides hazeState,
        LocalPageScroll provides pageScroll
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .nestedScroll(pageScroll.scrollWatcher)
    ) {
        // 正文铺满全屏并作为 backdrop 源，顶栏/底栏悬浮叠在正文之上，滚动时正文从玻璃按钮后透出
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (liquidBackdrop != null) {
                        Modifier.layerBackdrop(liquidBackdrop).materialSource(hazeState)
                    } else Modifier
                )
        ) {
        Column(modifier = Modifier.fillMaxSize()) {
            when {
            loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            error != null -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error ?: "加载失败", color = colors.error)
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = onBack) { Text("返回") }
                }
            }

            post != null -> {
                // 正文 + 评论区（同一滚动容器）
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .pageScroll(listState)
                ) {
                    item { Spacer(Modifier.statusBarsPadding().height(64.dp)) }
                    item { ArticleHeader(post!!, colors) }
                    item(key = "body_${postId}_${post!!.content.hashCode()}") {
                        ArticleBody(postId, post!!.content, colors)
                        Spacer(Modifier.height(8.dp))
                    }
                    item {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
                        Spacer(Modifier.height(8.dp))
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("评论", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                            Spacer(Modifier.width(8.dp))
                            Text("${comments.size}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        }
                    }
                    if (commentsLoading && comments.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), color = colors.primary)
                            }
                        }
                    } else if (comments.isEmpty()) {
                        item {
                            Text(
                                "还没有评论，来说点什么吧",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp)
                            )
                        }
                    } else {
                        items(comments, key = { it.id }) { comment ->
                            CommentRow(
                                comment = comment,
                                onLike = { toggleCommentLike(comment) },
                                onOpenPost = onOpenPost
                            )
                        }
                    }
                    item { Spacer(Modifier.height(88.dp)) }
                }
            }
        }
        }
        }

        // 悬浮顶栏：叠在正文之上，无遮罩，玻璃按钮采样正文 backdrop
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
            ArticleTopBar(
                title = post?.title.orEmpty(),
                shareUrl = "https://www.yhchat.com/c/p/$postId",
                hidden = barHidden,
                onBack = onBack,
                onShare = ::sharePost
            )
        }

        // 悬浮底栏：同样叠在正文之上，玻璃胶囊透出正文
        if (post != null) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                PostActionBar(
                    liked = liked,
                    likeNum = likeNum,
                    rewardAmount = rewardAmount,
                    collected = collected,
                    collectNum = collectNum,
                    commentNum = post?.commentNum ?: comments.size,
                    commentFocusRequester = commentFocusRequester,
                    commentText = commentText,
                    onCommentTextChange = { commentText = it },
                    onSendComment = ::sendComment,
                    sendingComment = sendingComment,
                    onLikeClick = ::togglePostLike,
                    onLikeLongClick = ::tripleAction,
                    onRewardClick = { showRewardDialog = true },
                    onCollectClick = ::toggleCollect,
                    onShareClick = ::sharePost
                )
            }
        }

        if (tripleAnimToken > 0 && tripleAlpha > 0.01f) {
            AsyncImage(
                model = com.uno.yhchat.R.raw.coin22_triple,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 108.dp)
                    .size(width = 104.dp, height = 144.dp)
                    .graphicsLayer { alpha = tripleAlpha }
            )
        }
    }
    }
    UnoMochiSheet(
        visible = showRewardDialog,
        onDismiss = { showRewardDialog = false },
        initialDetent = MochiSheetDetent.Medium
    ) {
        RewardSheet(
            busy = rewardBusy,
            onReward = { rewardPost(it) }
        )
    }
}

@Composable
private fun PostActionBar(
    liked: Boolean,
    likeNum: Int,
    rewardAmount: Double,
    collected: Boolean,
    collectNum: Int,
    commentNum: Int,
    commentFocusRequester: FocusRequester,
    commentText: String,
    onCommentTextChange: (String) -> Unit,
    onSendComment: () -> Unit,
    sendingComment: Boolean,
    onLikeClick: () -> Unit,
    onLikeLongClick: () -> Unit,
    onRewardClick: () -> Unit,
    onCollectClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val liquidEnabled = LocalLiquidGlassEnabled.current
    val liquidBackdrop = LocalLiquidGlassBackdrop.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val glassActive = liquidEnabled && liquidBackdrop != null
    val pillShape = RoundedCornerShape(26.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .background(if (liquidEnabled) Color.Transparent else colors.background)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!liquidEnabled) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (commentText.isEmpty()) {
                            Text("说点什么…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = commentText,
                            onValueChange = onCommentTextChange,
                            textStyle = TextStyle(fontSize = 15.sp, color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary),
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth().focusRequester(commentFocusRequester)
                        )
                    }
                    if (commentText.isNotBlank()) {
                        IconButton(
                            onClick = onSendComment,
                            enabled = !sendingComment,
                            modifier = Modifier.size(32.dp)
                        ) {
                            if (sendingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.primary)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, "发送", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                InlineAction(
                    icon = if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    count = likeNum,
                    tint = if (liked) colors.primary else colors.onSurface,
                    onClick = onLikeClick,
                    onLongClick = onLikeLongClick
                )
                Spacer(Modifier.width(10.dp))
                InlineAction(
                    icon = if (collected) Icons.Default.Star else Icons.Outlined.StarOutline,
                    count = collectNum,
                    tint = if (collected) colors.primary else colors.onSurface,
                    onClick = onCollectClick
                )
                Spacer(Modifier.width(10.dp))
                InlineAction(
                    icon = Icons.AutoMirrored.Filled.Comment,
                    count = commentNum,
                    tint = colors.onSurface,
                    onClick = { commentFocusRequester.requestFocus() }
                )
            } else {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .glassControl(
                            shape = pillShape,
                            liquidBackdrop = liquidBackdrop,
                            hazeState = hazeState,
                            useGlassBar = glassActive,
                            isInteractive = false,
                            surfaceAlpha = 0.72f,
                            staticHighlightAlpha = 0.5f
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (commentText.isEmpty()) {
                            Text("写评论…", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        BasicTextField(
                            value = commentText,
                            onValueChange = onCommentTextChange,
                            textStyle = TextStyle(fontSize = 15.sp, color = colors.onSurface),
                            cursorBrush = SolidColor(colors.primary),
                            maxLines = 1,
                            modifier = Modifier.fillMaxWidth().focusRequester(commentFocusRequester)
                        )
                    }
                    if (commentText.isNotBlank()) {
                        IconButton(
                            onClick = onSendComment,
                            enabled = !sendingComment,
                            modifier = Modifier.size(32.dp)
                        ) {
                            if (sendingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.primary)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, "发送", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .height(52.dp)
                        .glassControl(
                            shape = pillShape,
                            liquidBackdrop = liquidBackdrop,
                            hazeState = hazeState,
                            useGlassBar = glassActive,
                            isInteractive = false,
                            surfaceAlpha = 0.72f,
                            staticHighlightAlpha = 0.5f
                        )
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ActionButton(
                        icon = if (liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        count = likeNum,
                        tint = if (liked) colors.primary else colors.onSurfaceVariant,
                        onClick = onLikeClick,
                        onLongClick = onLikeLongClick
                    )
                    ActionButton(
                        icon = Icons.Default.MonetizationOn,
                        count = null,
                        label = if (rewardAmount > 0) String.format("%.1f", rewardAmount) else "投币",
                        tint = if (rewardAmount > 0) colors.primary else colors.onSurfaceVariant,
                        onClick = onRewardClick
                    )
                    ActionButton(
                        icon = if (collected) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        count = collectNum,
                        tint = if (collected) colors.primary else colors.onSurfaceVariant,
                        onClick = onCollectClick
                    )
                    ActionButton(
                        icon = Icons.Default.Share,
                        count = null,
                        tint = colors.onSurfaceVariant,
                        onClick = onShareClick
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineAction(
    icon: ImageVector,
    count: Int,
    tint: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(23.dp))
        Text(
            text = if (count >= 10000) "${count / 10000}w" else "$count",
            style = MaterialTheme.typography.titleSmall,
            color = tint,
            maxLines = 1
        )
    }
}

@Composable
private fun RewardSheet(
    busy: Boolean,
    onReward: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    val presets = listOf(0.1, 0.5, 1.0, 2.0, 5.0, 10.0)
    val amount = amountText.toDoubleOrNull()
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(horizontal = 20.dp, vertical = 4.dp)
    ) {
        Text("投币支持作者", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
        Spacer(Modifier.height(6.dp))
        Text(
            "感谢作者的精彩内容，给予一些支持吧",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        presets.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { value ->
                    val selected = amount == value
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
                            .clickable { amountText = value.toString() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$value 币",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) colors.onPrimaryContainer else colors.onSurface
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surfaceContainerHigh)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = amountText,
                onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) amountText = it },
                textStyle = TextStyle(fontSize = 16.sp, color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                singleLine = true,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (amountText.isEmpty()) {
                            Text("自定义金额", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                        }
                        inner()
                    }
                }
            )
            Spacer(Modifier.width(8.dp))
            Text("币", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = { if (amount != null) onReward(amount) },
            enabled = amount != null && amount > 0 && !busy,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(if (busy) "投币中…" else "确认投币")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    count: Int? = null,
    label: String? = null,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .width(46.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
                } else {
                    Modifier.clickable(onClick = onClick)
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        val text = label ?: count?.let { if (it >= 10000) "${it / 10000}w" else "$it" }
        if (text != null) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ArticleTopBar(
    title: String,
    shareUrl: String,
    hidden: com.uno.yhchat.ui.common.ScrollProgress,
    onBack: () -> Unit,
    onShare: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    val liquidEnabled = LocalLiquidGlassEnabled.current
    val liquidBackdrop = LocalLiquidGlassBackdrop.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val glassActive = liquidEnabled && liquidBackdrop != null
    val hidePx = with(LocalDensity.current) { 80.dp.toPx() }
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp)
            .graphicsLayer {
                val p = hidden.value
                translationY = -hidePx * p
                alpha = 1f - p
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    useGlassBar = glassActive,
                    isInteractive = true,
                    surfaceAlpha = if (glassActive) 0.24f else 0.85f,
                    staticHighlightAlpha = 0.6f
                )
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = colors.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title.ifBlank { "文章" },
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        UnoIconDropdownMenu(
            expanded = menuExpanded,
            onExpandedChange = { menuExpanded = it },
            items = persistentListOf(
                MochiItem("分享文章"),
                MochiItem("复制链接")
            ),
            onItemClick = { index ->
                menuExpanded = false
                if (index == 0) {
                    onShare()
                } else {
                    clipboard.setText(AnnotatedString(shareUrl))
                    UnoToast.show("已复制链接")
                }
            },
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    useGlassBar = glassActive,
                    isInteractive = true,
                    surfaceAlpha = if (glassActive) 0.24f else 0.85f,
                    staticHighlightAlpha = 0.6f
                ),
            colors = unoMochiDropdownColors(
                buttonColor = if (glassActive) Color.Transparent else colors.surfaceContainer.copy(alpha = 0.85f),
                buttonContentColor = colors.onSurface
            ),
            behavior = MochiDropdownDefaults.iconBehavior(
                openMode = MochiOpenMode.Detach,
                align = MochiAlign.End
            ),
            size = 48.dp,
            menuWidth = 176.dp
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "更多",
                tint = colors.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
private fun ArticleHeader(post: PostItem, colors: androidx.compose.material3.ColorScheme) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        MochiBlurRevealText(
            text = post.title.ifBlank { "(无标题)" },
            visible = true,
            // 标题可能很长，按行渐显避免逐字符测量与每帧 O(N) 切片遍历拖慢首屏
            unit = MochiBlurRevealUnit.Line,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface
        )
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteAvatar(url = post.senderAvatar, size = 42.dp, contentDescription = post.senderNickname)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(post.senderNickname.ifBlank { "匿名作者" }, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
                Text(
                    post.createTimeText.ifBlank { formatPostTime(post.createTime) },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            if (post.contentType == 2) {
                Surface(color = colors.primaryContainer, shape = CircleShape) {
                    Text(
                        "MD", style = MaterialTheme.typography.labelSmall, color = colors.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun ArticleBody(
    postId: Long,
    content: String,
    colors: androidx.compose.material3.ColorScheme
) {
    // 缓存 MarkdownState 与排版参数，避免点赞/输入评论等状态变化触发正文重新解析与重组
    val markdownState = remember(postId, content) { PostMarkdownCache.stateFor(postId, content) }
    val typography = articleMarkdownTypography()
    val mdColors = articleMarkdownColors(colors)
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        LatexMarkdown(
            content = content,
            colors = mdColors,
            typography = typography,
            imageTransformer = CoilImageTransformer,
            markdownState = markdownState
        )
    }
}

@Composable
private fun articleMarkdownTypography(): com.mikepenz.markdown.model.MarkdownTypography {
    val bodyStyle = TextStyle(fontSize = 15.sp, lineHeight = 23.sp)
    return markdownTypography(
        h1 = bodyStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
        h2 = bodyStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
        h3 = bodyStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
        h4 = bodyStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
        h5 = bodyStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        h6 = bodyStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        text = bodyStyle,
        paragraph = bodyStyle,
        bullet = bodyStyle,
        ordered = bodyStyle,
        list = bodyStyle,
        quote = bodyStyle.copy(fontStyle = FontStyle.Italic),
        code = bodyStyle.copy(fontFamily = FontFamily.Monospace),
        inlineCode = bodyStyle.copy(fontFamily = FontFamily.Monospace),
        table = bodyStyle.copy(fontSize = 13.sp)
    )
}

@Composable
private fun articleMarkdownColors(colors: androidx.compose.material3.ColorScheme): com.mikepenz.markdown.model.MarkdownColors =
    markdownColor(
        text = colors.onSurface,
        codeBackground = colors.surfaceContainerHigh,
        inlineCodeBackground = colors.surfaceContainerHigh,
        dividerColor = colors.outlineVariant
    )

@Composable
private fun commentMarkdownTypography(): com.mikepenz.markdown.model.MarkdownTypography {
    val commentStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp)
    return markdownTypography(
        h1 = commentStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
        h2 = commentStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        h3 = commentStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
        h4 = commentStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        h5 = commentStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        h6 = commentStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
        text = commentStyle,
        paragraph = commentStyle,
        bullet = commentStyle,
        ordered = commentStyle,
        list = commentStyle,
        quote = commentStyle.copy(fontStyle = FontStyle.Italic),
        code = commentStyle.copy(fontFamily = FontFamily.Monospace),
        inlineCode = commentStyle.copy(fontFamily = FontFamily.Monospace),
        table = commentStyle.copy(fontSize = 12.sp)
    )
}

private val COMMENT_MARKDOWN = Regex(
    """!\[|\[[^\]]+\]\(|`|\*\*|__|^#{1,6}\s|^>\s|^\s*[-*+]\s|^\s*\d+\.\s""",
    RegexOption.MULTILINE
)

@Composable
private fun CommentRow(
    comment: CommentItem,
    onLike: () -> Unit,
    onOpenPost: (Long) -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val liked = comment.isLiked == 1
    val hasMarkdown = remember(comment.content) { COMMENT_MARKDOWN.containsMatchIn(comment.content) }
    // 评论区链接统一走本处理器：云湖文章 deep link 在应用内打开，其余交给系统浏览器
    val defaultUriHandler = LocalUriHandler.current
    val commentUriHandler = remember(onOpenPost, defaultUriHandler) {
        object : UriHandler {
            override fun openUri(uri: String) {
                val articleId = parseArticleId(uri)
                if (articleId != null) {
                    onOpenPost(articleId)
                    return
                }
                val normalized = if (uri.startsWith("www.", ignoreCase = true)) "https://$uri" else uri
                runCatching { defaultUriHandler.openUri(normalized) }
            }
        }
    }
    val linkColor = colors.primary
    val linkStyles = remember(linkColor) {
        TextLinkStyles(style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    }
    CompositionLocalProvider(LocalUriHandler provides commentUriHandler) {
    val commentTypography = commentMarkdownTypography()
    val commentColors = articleMarkdownColors(colors)
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        RemoteAvatar(url = comment.senderAvatar, size = 36.dp, contentDescription = comment.senderNickname)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    comment.senderNickname.ifBlank { "匿名" },
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    comment.createTimeText.ifBlank { formatPostTime(comment.createTime) },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            if (hasMarkdown) {
                LatexMarkdown(
                    content = remember(comment.content) { linkifyBareUrlsInMarkdown(comment.content) },
                    colors = commentColors,
                    typography = commentTypography,
                    imageTransformer = CommentImageTransformer,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val annotated = remember(comment.content, linkStyles) {
                    buildCommentAnnotatedString(comment.content, linkStyles)
                }
                Text(annotated, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onLike)
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (liked) Icons.Default.Favorite else Icons.Default.ThumbUp,
                        null,
                        tint = if (liked) colors.error else colors.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (comment.likeNum > 0) "${comment.likeNum}" else "赞",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liked) colors.error else colors.onSurfaceVariant
                    )
                }
                if (comment.repliesNum > 0) {
                    Spacer(Modifier.width(14.dp))
                    Text("${comment.repliesNum} 条回复", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
        }
    }
    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.25f), modifier = Modifier.padding(start = 66.dp))
    }
}

/** URL 末尾常跟中文句号/逗号，去掉被链接正则一并吞掉的句读 */
private fun trimmedUrlEnd(text: String, start: Int, rawEnd: Int): Int {
    var end = rawEnd
    while (end > start && text[end - 1] in ".,;!?") end--
    return end
}

/** 纯文本评论中的裸链接渲染为可点击链接（主题色 + 下划线） */
private fun buildCommentAnnotatedString(
    text: String,
    linkStyles: TextLinkStyles
): AnnotatedString = buildAnnotatedString {
    var last = 0
    URL_REGEX.findAll(text).forEach { match ->
        val start = match.range.first
        val end = trimmedUrlEnd(text, start, match.range.last + 1)
        if (end <= start) return@forEach
        val url = text.substring(start, end)
        append(text.substring(last, start))
        val linkStart = length
        append(url)
        addLink(LinkAnnotation.Url(url, linkStyles), linkStart, length)
        last = end
    }
    append(text.substring(last))
}

/** Markdown 评论中把裸链接补成 [url](url)，跳过已写成 Markdown 链接、尖括号或行内代码里的地址 */
private fun linkifyBareUrlsInMarkdown(text: String): String {
    if (text.contains("```")) return text
    val sb = StringBuilder(text.length)
    var last = 0
    URL_REGEX.findAll(text).forEach { match ->
        val start = match.range.first
        val end = trimmedUrlEnd(text, start, match.range.last + 1)
        if (end <= start) return@forEach
        val before = text.substring(0, start)
        val alreadyLinked = before.endsWith("](") || before.endsWith("<")
        val inInlineCode = before.count { it == '`' } % 2 == 1
        if (alreadyLinked || inInlineCode) return@forEach
        val url = text.substring(start, end)
        sb.append(text, last, start)
        sb.append('[').append(url).append("](").append(url).append(')')
        last = end
    }
    sb.append(text, last, text.length)
    return sb.toString()
}

private fun formatPostTime(seconds: Long): String {
    if (seconds <= 0) return ""
    val s = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    return s.format(java.util.Date(seconds * 1000))
}
