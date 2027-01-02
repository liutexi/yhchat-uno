// ============================================================
// Uno — GroupMembersSheet.kt
// 群成员列表全屏页：POST v1/group/list-member（protobuf）
// 支持关键词搜索（防抖）、分页加载、身份徽章、点击进入成员资料页。
// 全屏覆盖（Dialog usePlatformDefaultWidth=false），顶部返回栏 + 搜索 + 列表。
// ============================================================
package com.uno.yhchat.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.GroupMemberListRequest
import com.uno.yhchat.proto.GroupMemberListResponse
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.unoMochiListColors
import com.uno.yhchat.ui.common.UnoBarBackButton
import com.uno.yhchat.ui.common.UnoGlassFab
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import kotlin.math.max

private const val MEMBER_PAGE_SIZE = 50
/** 单次成员请求超时：接口偶发卡顿时尽快给出可重试的错误，而不是转圈 30 秒 */
private const val MEMBER_FETCH_TIMEOUT_MS = 15_000L

/** 成员页内容状态：切换时用 fadeThrough 过渡，不生硬跳变 */
private enum class MembersScreenState { Loading, Error, Empty, List }

@Composable
internal fun GroupMembersSheet(
    visible: Boolean,
    groupId: String,
    groupName: String,
    memberCount: Long = 0L,
    onOpenProfile: (userId: String, name: String, avatarUrl: String) -> Unit,
    onInvite: () -> Unit,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    // 全屏页转场与主屏其他整页（资料页 / 群详情页）一致：方向感知横滑 + 淡入淡出。
    // Dialog 在退场动画播完后再卸载，避免打开/关闭时闪现闪退。
    val motionConfig = LocalMotionConfig.current
    val slidePx = with(LocalDensity.current) {
        LocalConfiguration.current.screenWidthDp.dp.toPx()
    }.toInt()
    var dialogShown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) dialogShown = true
    }
    if (dialogShown) {
        LaunchedEffect(visible) {
            if (!visible) {
                delay(Motion.duration(240, motionConfig).toLong())
                dialogShown = false
            }
        }

    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val listColors = unoMochiListColors()
    val fieldColors = MochiTextFieldDefaults.colors(
        container = colors.surfaceContainerHigh,
        content = colors.onSurface,
        placeholder = colors.onSurfaceVariant.copy(alpha = 0.72f),
        cursor = colors.primary,
        icon = colors.onSurfaceVariant,
        error = colors.error,
        errorContainer = colors.errorContainer.copy(alpha = 0.45f),
        supporting = colors.onSurfaceVariant
    )

    var query by remember { mutableStateOf("") }
    var effectiveQuery by remember { mutableStateOf("") }
    var members by remember { mutableStateOf<List<GroupMemberListResponse.Member>>(emptyList()) }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    fun fetchPage(targetPage: Int, keywords: String) {
        if (targetPage == 1) {
            loading = true
            error = null
            hasMore = true
        } else {
            if (loadingMore || !hasMore || loading) return
            loadingMore = true
        }
        scope.launch {
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val data = GroupMemberListRequest.Data.newBuilder()
                    .setSize(MEMBER_PAGE_SIZE)
                    .setPage(targetPage)
                    .build()
                val builder = GroupMemberListRequest.newBuilder()
                    .setGroupId(groupId)
                    .setData(data)
                if (keywords.isNotBlank()) builder.setKeywords(keywords)
                val body = builder.build().toByteArray()
                    .toRequestBody("application/x-protobuf".toMediaType())
                val resp = withTimeout(MEMBER_FETCH_TIMEOUT_MS) {
                    ApiClient.apiService.listGroupMembers(token, body)
                }
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
                val bytes = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
                val parsed = GroupMemberListResponse.parseFrom(bytes)
                val code = parsed.status.codeValue
                if (code != 0 && code != 1) {
                    throw IllegalStateException(
                        parsed.status.message.takeIf { it.isNotBlank() } ?: "获取群成员失败"
                    )
                }
                val incoming = parsed.userList.filter { it.userInfo.userId.isNotBlank() }
                members = if (targetPage == 1) {
                    incoming.distinctBy { it.userInfo.userId }
                } else {
                    (members + incoming).distinctBy { it.userInfo.userId }
                }
                page = targetPage
                // 服务端返回不足一页即认为没有更多
                hasMore = incoming.size >= MEMBER_PAGE_SIZE
                error = null
            } catch (e: SessionExpiredException) {
                onSessionExpired()
                onDismiss()
            } catch (e: Exception) {
                if (targetPage == 1) {
                    error = e.message?.takeIf { it.isNotBlank() } ?: "加载群成员失败"
                } else {
                    UnoToast.show(e.message?.takeIf { it.isNotBlank() } ?: "加载更多失败")
                }
            } finally {
                loading = false
                loadingMore = false
            }
        }
    }

    // 搜索防抖：仅在输入变化后才重新请求，避免打开面板时重复发起首屏请求
    LaunchedEffect(query) {
        val snapshot = query
        delay(250)
        if (snapshot != effectiveQuery) {
            effectiveQuery = snapshot
        }
    }

    // 首屏 / 搜索关键词变化：回到顶部并请求第一页
    LaunchedEffect(groupId, effectiveQuery) {
        listState.scrollToItem(0)
        fetchPage(1, effectiveQuery)
    }

    // 滚动到底部前 5 项自动加载下一页
    LaunchedEffect(listState, hasMore, loading, loadingMore, members.size) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to info.totalItemsCount
        }.collect { (lastVisible, total) ->
            if (hasMore && !loading && !loadingMore && total > 0 && lastVisible >= total - 5) {
                fetchPage(page + 1, effectiveQuery)
            }
        }
    }

    // 服务端搜索不支持时，再做一次本地过滤兜底
    val visibleMembers = remember(members, effectiveQuery) {
        if (effectiveQuery.isBlank()) members
        else members.filter {
            it.userInfo.name.contains(effectiveQuery, true) ||
                it.userInfo.userId.contains(effectiveQuery, true)
        }
    }
    val total = if (memberCount > 0L) max(memberCount.toInt(), visibleMembers.size) else visibleMembers.size
    val subtitle = if (memberCount > 0L) "$groupName · 共 ${memberCount} 位成员" else groupName
    val loadedLabel = when {
        loadingMore -> "正在加载更多…"
        hasMore && memberCount > 0L && visibleMembers.size < total -> "已加载 ${visibleMembers.size} / 共 $total 位成员"
        else -> "共 $total 位成员"
    }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = Motion.tabPushIn(true, slidePx, motionConfig),
                exit = Motion.tabPushOut(true, slidePx, motionConfig)
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
            Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 16.dp)
            ) {
                // 顶栏：返回 + 标题 + 邀请成员
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UnoBarBackButton(onBack = onDismiss, navId = "uno.shared.back")
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "群成员",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.height(6.dp))

                MochiTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "搜索群成员昵称或 ID",
                    leading = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    colors = fieldColors
                )
                Spacer(Modifier.height(8.dp))

                Text(
                    text = loadedLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f)
                )
                Spacer(Modifier.height(6.dp))

                // 加载 / 错误 / 空态 / 列表：切换时 fadeThrough 过渡，避免生硬跳变
                val screenState = when {
                    loading -> MembersScreenState.Loading
                    error != null -> MembersScreenState.Error
                    visibleMembers.isEmpty() -> MembersScreenState.Empty
                    else -> MembersScreenState.List
                }
                AnimatedContent(
                    targetState = screenState,
                    transitionSpec = {
                        Motion.fadeThroughIn(motionConfig) togetherWith
                            Motion.fadeThroughOut(motionConfig)
                    },
                    label = "members-state",
                    modifier = Modifier.weight(1f)
                ) { target ->
                    when (target) {
                        MembersScreenState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = colors.primary)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "正在加载群成员…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        MembersScreenState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = error.orEmpty(),
                                    color = colors.error,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(Modifier.height(12.dp))
                                MochiButton(
                                    onClick = { fetchPage(1, effectiveQuery) },
                                    style = MochiButtonStyle.Tonal
                                ) { Text("重试") }
                            }
                        }
                        MembersScreenState.Empty -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            Text(
                                text = if (effectiveQuery.isNotBlank()) "没有匹配的成员" else "暂无群成员",
                                color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        MembersScreenState.List -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(visibleMembers, key = { it.userInfo.userId }) { member ->
                                val info = member.userInfo
                                MochiListRow(
                                    title = info.name.ifBlank { info.userId },
                                    subtitle = "ID: ${info.userId}",
                                    leadingStyle = MochiListLeadingStyle.Tile,
                                    leadingSize = 44.dp,
                                    leading = {
                                        RemoteAvatar(
                                            url = info.avatarUrl,
                                            size = 44.dp,
                                            contentDescription = info.name
                                        )
                                    },
                                    trailing = { MemberRoleBadges(member) },
                                    onClick = {
                                        if (info.userId.isNotBlank()) {
                                            onOpenProfile(info.userId, info.name, info.avatarUrl)
                                        } else {
                                            UnoToast.show("无法查看该成员")
                                        }
                                    },
                                    colors = listColors
                                )
                            }
                            if (loadingMore) {
                                item {
                                    Box(
                                        Modifier.fillMaxWidth().padding(12.dp),
                                        Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(22.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // 右下角液态玻璃悬浮按钮：邀请成员
            UnoGlassFab(
                onClick = onInvite,
                icon = Icons.Default.Add,
                contentDescription = "邀请成员",
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp),
                size = 56.dp,
                surfaceAlpha = 0.36f
            )
            }
        }
    }
}
    }
}

@Composable
private fun MemberRoleBadges(member: GroupMemberListResponse.Member) {
    val colors = MaterialTheme.colorScheme
    val role = when (member.permissionLevel) {
        100 -> "群主"
        2 -> "管理员"
        else -> null
    }
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (role != null) {
            MemberBadge(text = role, container = colors.primaryContainer, content = colors.onPrimaryContainer)
        }
        if (member.userInfo.isVip == 1) {
            MemberBadge(text = "VIP", container = colors.tertiaryContainer, content = colors.onTertiaryContainer)
        }
        if (member.isGag == 1) {
            MemberBadge(text = "禁言", container = colors.errorContainer, content = colors.onErrorContainer)
        }
    }
}

@Composable
private fun MemberBadge(text: String, container: Color, content: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = content,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    )
}
