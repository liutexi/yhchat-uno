// ============================================================
// Uno — PostDetailScreen.kt
// 文章详情页（MD3e 风格）：作者信息 + Markdown 正文 + 点赞。
// 数据来源 POST /v1/community/posts/post-detail，点赞 post-like。
// ============================================================
package com.uno.yhchat.ui.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.PostItem
import com.uno.yhchat.data.model.PostIdRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.RemoteAvatar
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
    var post by remember { mutableStateOf<PostItem?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var liked by remember { mutableStateOf(false) }
    var likeNum by remember { mutableStateOf(0) }
    var likeBusy by remember { mutableStateOf(false) }

    LaunchedEffect(postId) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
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
        } catch (e: SessionExpiredException) {
            onBack()
            onSessionExpired()
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun toggleLike() {
        if (likeBusy) return
        scope.launch {
            likeBusy = true
            val prevLiked = liked
            val prevNum = likeNum
            // 乐观更新
            liked = !prevLiked
            likeNum = if (prevLiked) (prevNum - 1).coerceAtLeast(0) else prevNum + 1
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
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

    Column(modifier = modifier.fillMaxSize().background(colors.background)) {
        // 顶栏
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(colors.surfaceContainerHigh)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = colors.onSurface, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "文章",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))

        when {
            loading -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }

            error != null -> {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "加载失败", color = colors.error)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = onBack) { Text("返回") }
                    }
                }
            }

            post != null -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    val p = post!!
                    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                        Text(
                            p.title.ifBlank { "(无标题)" },
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RemoteAvatar(url = p.senderAvatar, size = 40.dp, contentDescription = p.senderNickname)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    p.senderNickname.ifBlank { "匿名作者" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface
                                )
                                Text(
                                    p.createTimeText.ifBlank { formatPostTime(p.createTime) },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))

                    // Markdown 正文
                    val bodyStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 15.sp,
                        lineHeight = 23.sp
                    )
                    val typography = markdownTypography(
                        h1 = bodyStyle.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                        h2 = bodyStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        h3 = bodyStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                        h4 = bodyStyle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        text = bodyStyle,
                        paragraph = bodyStyle,
                        bullet = bodyStyle,
                        ordered = bodyStyle,
                        list = bodyStyle,
                        quote = bodyStyle.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                        code = bodyStyle.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                        inlineCode = bodyStyle.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    )
                    val mdColors = markdownColor(
                        text = colors.onSurface,
                        codeBackground = colors.surfaceContainerHigh,
                        inlineCodeBackground = colors.surfaceContainerHigh,
                        dividerColor = colors.outlineVariant
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Markdown(
                            content = p.content,
                            colors = mdColors,
                            typography = typography
                        )
                    }
                    Spacer(Modifier.height(24.dp))
                }

                // 底部点赞栏
                Surface(
                    color = colors.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (liked) {
                            Button(onClick = ::toggleLike, enabled = !likeBusy) {
                                Icon(Icons.Default.Favorite, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("$likeNum")
                            }
                        } else {
                            OutlinedButton(onClick = ::toggleLike, enabled = !likeBusy) {
                                Icon(Icons.Default.Favorite, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("$likeNum")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatPostTime(seconds: Long): String {
    if (seconds <= 0) return ""
    val s = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    return s.format(java.util.Date(seconds * 1000))
}
