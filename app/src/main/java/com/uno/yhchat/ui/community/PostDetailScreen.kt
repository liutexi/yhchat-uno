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

import android.widget.Toast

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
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
import com.uno.yhchat.ui.common.CoilImageTransformer
import com.uno.yhchat.ui.common.LatexMarkdown
import com.uno.yhchat.ui.common.GlassPageScaffold
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@Composable
fun PostDetailScreen(
    postId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current

    var post by remember { mutableStateOf<PostItem?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var liked by remember { mutableStateOf(false) }
    var likeNum by remember { mutableStateOf(0) }
    var likeBusy by remember { mutableStateOf(false) }
    var collected by remember { mutableStateOf(false) }
    var collectNum by remember { mutableStateOf(0) }
    var collectBusy by remember { mutableStateOf(false) }
    var showRewardDialog by remember { mutableStateOf(false) }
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

    val comments = remember { mutableStateListOf<CommentItem>() }
    var commentsLoading by remember { mutableStateOf(false) }
    var commentText by remember { mutableStateOf("") }
    var sendingComment by remember { mutableStateOf(false) }
    val listState = remember { androidx.compose.foundation.lazy.LazyListState() }

    suspend fun requireToken(): String {
        val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
        if (token.isNullOrBlank()) throw SessionExpiredException()
        return token
    }

    // 加载文章详情
    LaunchedEffect(postId) {
        loading = true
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
            post = p
            liked = p.isLiked == 1
            likeNum = p.likeNum
            collected = p.isCollected == 1
            collectNum = p.collectNum
            rewardAmount = p.amountNum
        } catch (e: SessionExpiredException) {
            onBack()
            onSessionExpired()
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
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

    LaunchedEffect(postId) { loadComments() }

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
                Toast.makeText(context, "投币成功", Toast.LENGTH_SHORT).show()
            } catch (e: SessionExpiredException) {
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                Toast.makeText(context, e.message ?: "投币失败", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, e.message ?: "一键三连失败", Toast.LENGTH_SHORT).show()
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

    Box(modifier = modifier.fillMaxSize()) {
    GlassPageScaffold(
        title = "文章",
        onBack = onBack,
        applyBottomInset = false,
        modifier = Modifier.fillMaxSize(),
        bottomBar = if (post != null) {
            {
                PostActionBar(
                    liked = liked,
                    likeNum = likeNum,
                    rewardAmount = rewardAmount,
                    collected = collected,
                    collectNum = collectNum,
                    commentText = commentText,
                    onCommentTextChange = { commentText = it },
                    onSendComment = ::sendComment,
                    sendingComment = sendingComment,
                    onLikeClick = ::togglePostLike,
                    onLikeLongClick = ::tripleAction,
                    onRewardClick = { showRewardDialog = true },
                    onCollectClick = ::toggleCollect,
                    onShareClick = {
                        val shareText = buildString {
                            append(post!!.title.ifBlank { "云湖社区文章" })
                            append("\nhttps://www.yhchat.com/c/p/${post!!.id}")
                        }
                        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching { context.startActivity(android.content.Intent.createChooser(intent, "分享文章")) }
                    }
                )
            }
        } else null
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
                LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                    item { ArticleHeader(post!!, colors) }
                    item {
                        ArticleBody(post!!, colors)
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
                            CommentRow(comment = comment, onLike = { toggleCommentLike(comment) })
                        }
                    }
                    item { Spacer(Modifier.height(88.dp)) }
                }
            }
        }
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
    if (showRewardDialog) {
        RewardDialog(
            busy = rewardBusy,
            onDismiss = { showRewardDialog = false },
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
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                        modifier = Modifier.fillMaxWidth()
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

@Composable
private fun RewardDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onReward: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    val presets = listOf(0.1, 0.5, 1.0, 2.0, 5.0, 10.0)
    val amount = amountText.toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("投币支持作者") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("感谢作者的精彩内容，给予一些支持吧", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                presets.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { value ->
                            FilterChip(
                                onClick = { amountText = value.toString() },
                                selected = amount == value,
                                label = { Text("$value 币") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) amountText = it },
                    label = { Text("自定义金额") },
                    suffix = { Text("币") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (amount != null) onReward(amount) }, enabled = amount != null && amount > 0 && !busy) {
                Text(if (busy) "投币中…" else "确认投币")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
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
private fun ArticleHeader(post: PostItem, colors: androidx.compose.material3.ColorScheme) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
            post.title.ifBlank { "(无标题)" },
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
private fun ArticleBody(post: PostItem, colors: androidx.compose.material3.ColorScheme) {
    val bodyStyle = TextStyle(fontSize = 15.sp, lineHeight = 23.sp)
    val typography = markdownTypography(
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
    val mdColors = markdownColor(
        text = colors.onSurface,
        codeBackground = colors.surfaceContainerHigh,
        inlineCodeBackground = colors.surfaceContainerHigh,
        dividerColor = colors.outlineVariant
    )
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        LatexMarkdown(
            content = post.content,
            colors = mdColors,
            typography = typography,
            imageTransformer = CoilImageTransformer
        )
    }
}

@Composable
private fun CommentRow(comment: CommentItem, onLike: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val liked = comment.isLiked == 1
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
            Text(comment.content, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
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

private fun formatPostTime(seconds: Long): String {
    if (seconds <= 0) return ""
    val s = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    return s.format(java.util.Date(seconds * 1000))
}
