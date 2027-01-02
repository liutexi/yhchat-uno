// ============================================================
// Uno — UserProfileScreen.kt
// 他人名片：MD3e 风格，大圆角分组卡 + 明确字级 + 真实字段优先。
// 只展示服务端确实返回的内容，不做装饰性图标行与占位文案。
// ============================================================
package com.uno.yhchat.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.UserExtras
import com.uno.yhchat.proto.GetUserRequest
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.GlassPageScaffold
import com.uno.yhchat.ui.common.LinkifiedText
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.ScrollMotionBackButton
import com.uno.yhchat.ui.common.ScrollMotionScaffold
import com.uno.yhchat.ui.common.UnoButton
import com.uno.yhchat.ui.common.UnoButtonStyle
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.matchedGeometry
import com.uno.yhchat.ui.common.matchedGeometryAnchor
import com.uno.yhchat.ui.common.rememberAnchorDockProgress
import com.uno.yhchat.ui.common.rememberPageScrollState
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

private object ProfileNameAnchor

private val ProfileCardRadius = 28.dp
private val ProfileActionRadius = 28.dp

@Composable
fun UserProfileScreen(
    userId: String,
    fallbackName: String = "",
    fallbackAvatar: String = "",
    fromAdd: Boolean = false,
    applyRemark: String = "",
    onApplied: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var detail by remember { mutableStateOf<UserExtras?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(userId) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val req = GetUserRequest.newBuilder().setId(userId).build()
                .toByteArray().toRequestBody("application/x-protobuf".toMediaType())
            val resp = ApiClient.apiService.getUserDetail(token, req)
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val body = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
            detail = ProtoDecoder.decodeUserDetail(body).getOrThrow()
        } catch (e: SessionExpiredException) {
            error = "登录已过期"
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val name = detail?.name?.takeIf { it.isNotBlank() } ?: fallbackName
    val avatar = detail?.avatarUrl?.takeIf { it.isNotBlank() } ?: fallbackAvatar

    if (loading || error != null) {
        GlassPageScaffold(title = "个人名片", onBack = onBack, modifier = modifier) {
            AnimatedContent(
                modifier = Modifier.fillMaxSize(),
                targetState = if (loading) 0 else 2,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "profile-state"
            ) { state ->
                if (state == 0) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }
                } else {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败", color = colors.error, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = onBack) { Text("返回") }
                        }
                    }
                }
            }
        }
    } else {
        ProfileMotionContent(
            userId = userId,
            name = name,
            avatar = avatar,
            detail = detail,
            fromAdd = fromAdd,
            applyRemark = applyRemark,
            onApplied = onApplied,
            onSessionExpired = onSessionExpired,
            onBack = onBack,
            onSendMessage = onSendMessage,
            modifier = modifier
        )
    }
}

@Composable
private fun ProfileMotionContent(
    userId: String,
    name: String,
    avatar: String,
    detail: UserExtras?,
    fromAdd: Boolean,
    applyRemark: String,
    onApplied: () -> Unit,
    onSessionExpired: () -> Unit,
    onBack: () -> Unit,
    onSendMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val headerThreshold = with(density) { 128.dp.toPx() }
    val headerGone by remember { derivedStateOf { scrollState.value > headerThreshold } }
    val displayName = name.ifBlank { "云湖用户" }
    val page = rememberPageScrollState()
    val nameDock = rememberAnchorDockProgress(ProfileNameAnchor, page = page)

    ScrollMotionScaffold(
        scrollState = scrollState,
        page = page,
        modifier = modifier,
        barHiddenEnabled = { headerGone },
        bar = {
            ScrollMotionBackButton(onBack)
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .matchedGeometry(ProfileNameAnchor, nameDock)
            )
        }
    ) {
        val medals = detail?.medals.orEmpty().filter { it.isNotBlank() }
        val region = listOfNotNull(
            detail?.ipGeo?.takeIf { it.isNotBlank() },
            detail?.city?.takeIf { it.isNotBlank() }
        ).distinct().joinToString(" · ")
        val intro = detail?.introduction?.trim()?.takeIf { it.isNotBlank() }
        val gender = when (detail?.gender) {
            1 -> "男"
            2 -> "女"
            3 -> "其他"
            else -> ""
        }
        val onlineDay = detail?.onlineDay ?: 0
        val continuousDay = detail?.continuousOnlineDay ?: 0
        val isVip = detail?.isVip == true || (detail?.vipStatus ?: 0) > 0

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(top = 64.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 名片区：头像、名字、ID、简介，全在一张主卡里
            val cardShape = squircleShape(ProfileCardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), cardShape)
                    .clip(cardShape)
                    .background(colors.surfaceContainerLow)
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        RemoteAvatar(url = avatar, size = 88.dp, contentDescription = displayName)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .matchedGeometryAnchor(ProfileNameAnchor)
                                .graphicsLayer { alpha = 0f }
                        )
                        Spacer(Modifier.height(4.dp))
                        IdRow(userId = userId)
                    }
                    if (isVip) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(squircleShape(10.dp))
                                .background(colors.primaryContainer)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "VIP",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimaryContainer
                            )
                        }
                    }
                }
                if (intro != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 18.dp),
                        thickness = 0.5.dp,
                        color = colors.outlineVariant.copy(alpha = 0.5f)
                    )
                    LinkifiedText(
                        text = intro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }
            }

            // 活跃数据：只展示真实有值的指标，大数字 + 小标签
            val stats = buildList {
                add("在线天数" to onlineDay.toString())
                if (continuousDay > 0) add("连续在线" to continuousDay.toString())
                if (medals.isNotEmpty()) add("勋章" to medals.size.toString())
            }
            if (onlineDay > 0 || continuousDay > 0 || medals.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    stats.forEach { (label, value) ->
                        ProfileStat(
                            label = label,
                            value = value,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 资料详情：一整组拼接卡，无图标列，只有有值条目
            val infoRows = buildList {
                if (gender.isNotBlank()) add("性别" to gender)
                if (region.isNotBlank()) add("地区" to region)
                val registerTime = detail?.registerTime?.trim().orEmpty()
                if (registerTime.isNotBlank()) add("注册时间" to registerTime)
            }
            if (infoRows.isNotEmpty()) {
                val groupShape = settingsSquircleShape(isTop = true, isBottom = true, corner = ProfileCardRadius)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), groupShape)
                        .clip(groupShape)
                        .background(colors.surfaceContainerLow)
                ) {
                    infoRows.forEachIndexed { index, (label, value) ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                thickness = 0.5.dp,
                                color = colors.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = value,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }
            }

            // 勋章：有就横排展示，没有不占位
            if (medals.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "勋章",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        medals.forEach { medal ->
                            Box(
                                modifier = Modifier
                                    .clip(squircleShape(12.dp))
                                    .background(colors.surfaceContainerHigh)
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = medal,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (fromAdd) {
                FriendApplyButton(
                    chatId = userId,
                    chatType = 1,
                    label = "加好友",
                    icon = Icons.Default.PersonAdd,
                    remark = applyRemark,
                    onApplied = onApplied,
                    onBack = onBack,
                    onSessionExpired = onSessionExpired,
                    shape = squircleShape(ProfileActionRadius),
                    height = 56.dp
                )
            } else {
                UnoButton(
                    text = "发消息",
                    icon = Icons.Default.Email,
                    onClick = onSendMessage,
                    style = UnoButtonStyle.Filled,
                    shape = squircleShape(ProfileActionRadius),
                    height = 56.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun IdRow(userId: String) {
    val clipboard = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .clip(squircleShape(8.dp))
            .clickable {
                clipboard.setText(AnnotatedString(userId))
                UnoToast.show("已复制 ID")
            }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "ID: $userId",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Default.ContentCopy,
            contentDescription = "复制 ID",
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun ProfileStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}
