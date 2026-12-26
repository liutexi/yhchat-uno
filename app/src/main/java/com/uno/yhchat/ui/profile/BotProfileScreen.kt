// ============================================================
// Uno — BotProfileScreen.kt
// 机器人资料页：点机器人头像进入，POST v1/bot/bot-info 加载。
// 视觉遵循项目 MD3e：语义色 + 分段圆角卡 + 纯色图标 + 克制留白。
// ============================================================
package com.uno.yhchat.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.BotInfoRequest
import com.uno.yhchat.proto.BotInfoResponse
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

@Composable
fun BotProfileScreen(
    botId: String,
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
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<BotInfoResponse.BotInfoData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(botId) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val req = BotInfoRequest.newBuilder().setId(botId).build()
                .toByteArray().toRequestBody("application/x-protobuf".toMediaType())
            val resp = ApiClient.apiService.getBotInfo(token, req)
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val body = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
            val parsed = BotInfoResponse.parseFrom(body)
            val code = parsed.header.codeValue
            if (code != 0 && code != 1) {
                throw IllegalStateException(parsed.header.message.takeIf { it.isNotBlank() } ?: "获取机器人信息失败")
            }
            info = parsed.data
        } catch (e: SessionExpiredException) {
            error = "登录已过期"
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val name = info?.name?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "机器人" }
    val avatar = info?.avatarUrl?.takeIf { it.isNotBlank() } ?: fallbackAvatar

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onBack),
                    Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回", tint = colors.onSurface,
                        modifier = Modifier.size(22.dp))
                }
                Text(
                    "机器人资料", fontSize = 17.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    color = colors.onSurface, modifier = Modifier.padding(start = 6.dp)
                )
            }

            AnimatedContent(
                targetState = when {
                    loading -> 0
                    error != null -> 2
                    else -> 1
                },
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "bot-profile-state"
            ) { state ->
                when (state) {
                    0 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }
                    2 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败", color = colors.error, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(onClick = onBack) { Text("返回") }
                        }
                    }
                    else -> BotProfileContent(
                        botId = botId,
                        name = name,
                        avatar = avatar,
                        info = info,
                        fromAdd = fromAdd,
                        applyRemark = applyRemark,
                        onApplied = onApplied,
                        onSessionExpired = onSessionExpired,
                        onBack = onBack,
                        onSendMessage = onSendMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun BotProfileContent(
    botId: String,
    name: String,
    avatar: String,
    info: BotInfoResponse.BotInfoData?,
    fromAdd: Boolean,
    applyRemark: String,
    onApplied: () -> Unit,
    onSessionExpired: () -> Unit,
    onBack: () -> Unit,
    onSendMessage: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 主卡：头像 + 名称 + 机器人标识
        Surface(
            shape = squircleShape(28.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), squircleShape(28.dp))
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(colors.primaryContainer),
                    Alignment.Center
                ) {
                    if (avatar.isNotBlank()) {
                        RemoteAvatar(url = avatar, size = 72.dp, contentDescription = name)
                    } else {
                        Icon(Icons.Default.SmartToy, null, tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(40.dp))
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Surface(color = colors.primaryContainer, shape = squircleShape(10.dp)) {
                        Text("机器人", style = MaterialTheme.typography.labelMedium,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
        }

        // 资料分段卡
        val headcount = info?.headcount ?: 0
        val createBy = info?.createBy.orEmpty()
        val createTime = info?.createTime ?: 0L
        val dateText = if (createTime > 0) {
            java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(java.util.Date(createTime * 1000))
        } else ""
        Column {
            InfoRow(Icons.Default.CopyAll, "机器人 ID", botId,
                isTop = true, isBottom = false,
                onClick = { clipboard.setText(AnnotatedString(botId)) })
            InfoRow(Icons.Default.People, "使用人数", "$headcount 人",
                isTop = false, isBottom = false)
            if (createBy.isNotBlank()) {
                InfoRow(Icons.Default.SmartToy, "创建者", createBy,
                    isTop = false, isBottom = false)
            }
            if (dateText.isNotBlank()) {
                InfoRow(Icons.Default.CopyAll, "创建时间", dateText,
                    isTop = false, isBottom = true)
            } else {
                InfoRow(Icons.Default.CopyAll, "创建时间", "—",
                    isTop = false, isBottom = true)
            }
        }

        // 简介
        val intro = info?.introduction?.takeIf { it.isNotBlank() }
        if (intro != null) {
            MxGroupHeaderSimple("简介")
            Surface(
                shape = squircleShape(20.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(intro, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface,
                    modifier = Modifier.padding(16.dp))
            }
        }

        if (fromAdd) {
            FriendApplyButton(
                chatId = botId,
                chatType = 3,
                label = "添加机器人",
                icon = Icons.Default.SmartToy,
                remark = applyRemark,
                onApplied = onApplied,
                onBack = onBack,
                onSessionExpired = onSessionExpired
            )
        } else {
            FilledTonalButton(
                onClick = onSendMessage,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = squircleShape(16.dp)
            ) { Text("发消息") }
        }
    }
}

@Composable
private fun MxGroupHeaderSimple(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp)
    )
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    isTop: Boolean,
    isBottom: Boolean,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = settingsSquircleShape(isTop = isTop, isBottom = isBottom)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant, modifier = Modifier.width(80.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
