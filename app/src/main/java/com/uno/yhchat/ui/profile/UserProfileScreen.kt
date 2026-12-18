// ============================================================
// Uno — UserProfileScreen.kt
// 他人主页：点击聊天里的头像进入。
// 数据来自 POST /v1/user/get-user（按 userId 查任意用户）。
// 展示头像/昵称/ID/VIP/勋章、在线天数、IP属地、简介、注册时间，
// 底部「发消息」按钮回到会话（复用当前会话）。
// ============================================================
package com.uno.yhchat.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.UserExtras
import com.uno.yhchat.proto.GetUserRequest
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

@Composable
fun UserProfileScreen(
    userId: String,
    fallbackName: String = "",
    fallbackAvatar: String = "",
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏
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
                    "个人主页", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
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
                label = "profile-state"
            ) { state ->
                when (state) {
                    0 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        MorphLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }

                    2 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败", color = colors.error, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            FilledTonalButton(onClick = onBack) { Text("返回") }
                        }
                    }

                    else -> ProfileContent(
                        userId = userId,
                        name = name,
                        avatar = avatar,
                        detail = detail,
                        onSendMessage = onSendMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileContent(
    userId: String,
    name: String,
    avatar: String,
    detail: UserExtras?,
    onSendMessage: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // 封面 + 头像 + 昵称
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .background(
                    Brush.linearGradient(
                        listOf(colors.primaryContainer, colors.secondaryContainer, colors.tertiaryContainer)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.offset(y = (-46).dp).size(92.dp).clip(CircleShape).background(colors.background), Alignment.Center) {
                RemoteAvatar(url = avatar, size = 88.dp, contentDescription = name.ifBlank { "用户" })
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = name.ifBlank { "云湖用户" },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("ID: $userId", fontSize = 12.sp, color = colors.onSurfaceVariant)
                if (detail?.isVip == true) {
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = colors.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("VIP", fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            // 勋章
            val medals = detail?.medals.orEmpty()
            if (medals.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
                    medals.take(5).forEach { m ->
                        Surface(
                            color = colors.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.padding(horizontal = 3.dp)
                        ) {
                            Text(m, fontSize = 11.sp, color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            FilledTonalButton(
                onClick = onSendMessage,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Email, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("发消息")
            }
        }

        // 数据条
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
        ) {
            StatCard("在线天数", "${detail?.onlineDay ?: 0}", Modifier.weight(1f))
            StatCard("连续在线", "${detail?.continuousOnlineDay ?: 0}", Modifier.weight(1f))
        }

        // 资料信息
        Spacer(Modifier.height(18.dp))
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            val intro = detail?.introduction?.takeIf { it.isNotBlank() }
            if (intro != null) {
                InfoRow(Icons.Default.Person, "简介", intro)
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
            }
            val loc = listOfNotNull(detail?.ipGeo?.takeIf { it.isNotBlank() },
                detail?.city?.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (loc.isNotBlank()) {
                InfoRow(Icons.Default.LocationOn, "属地", loc)
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.4f))
            }
            val reg = detail?.registerTime?.takeIf { it.isNotBlank() }
            if (reg != null) {
                InfoRow(Icons.Default.Email, "注册时间", reg)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = squircleShape(16.dp),
        color = colors.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold, color = colors.primary)
            Text(label, fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.width(64.dp))
        Text(value, fontSize = 14.sp, color = colors.onSurface, modifier = Modifier.weight(1f))
    }
}
