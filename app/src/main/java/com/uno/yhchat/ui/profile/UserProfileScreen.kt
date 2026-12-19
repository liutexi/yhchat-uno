// ============================================================
// Uno — UserProfileScreen.kt
// 他人主页：点击聊天里的头像进入。
// 数据来自 POST /v1/user/get-user（按 userId 查任意用户）。
// 视觉：紧凑横向「个人名片」卡片（头像+在线点 / 昵称+身份标签 /
// ID+地区 / 等级胶囊 / 勋章 / 发消息），深浅色自适应。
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                    "个人名片", fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = squircleShape(28.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左：头像（白色描边光环 + 右下在线绿点）
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .shadow(8.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.12f))
                        .clip(CircleShape)
                        .background(colors.surface)
                        .border(3.dp, colors.surface, CircleShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteAvatar(
                        url = avatar,
                        size = 84.dp,
                        contentDescription = name.ifBlank { "用户" }
                    )
                    // 在线绿点
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF4CAF50))
                            .border(2.5.dp, colors.surfaceContainerLow, CircleShape)
                    )
                }

                Spacer(Modifier.width(14.dp))

                // 右：昵称 / ID·地区 / 等级徽章 / 勋章 / 发消息
                Column(modifier = Modifier.weight(1f)) {
                    // 昵称 + 身份标签
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name.ifBlank { "云湖用户" },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(8.dp))
                        IdentityTag(detail)
                    }

                    Spacer(Modifier.height(8.dp))

                    // ID + 地区
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("ID: $userId", fontSize = 13.sp, color = colors.onSurfaceVariant)
                        val region = listOfNotNull(
                            detail?.ipGeo?.takeIf { it.isNotBlank() },
                            detail?.city?.takeIf { it.isNotBlank() }
                        ).distinct().joinToString(" ")
                        if (region.isNotBlank()) {
                            Spacer(Modifier.width(18.dp))
                            Text("地区: $region", fontSize = 13.sp, color = colors.onSurfaceVariant)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // 等级胶囊 + 勋章框（同行）
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelBadge(onlineDay = detail?.onlineDay ?: 0)
                        Spacer(Modifier.width(8.dp))
                        MedalBadge(medals = detail?.medals.orEmpty(), modifier = Modifier.weight(1f))
                    }

                    Spacer(Modifier.height(12.dp))

                    // 发消息按钮
                    Button(
                        onClick = onSendMessage,
                        modifier = Modifier
                            .align(Alignment.End)
                            .height(44.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF3F7BFF),
                            contentColor = Color.White
                        )
                    ) {
                        Text("发消息", fontSize = 15.sp, modifier = Modifier.padding(horizontal = 14.dp))
                    }
                }
            }
        }
    }
}

/** 昵称旁的身份标签：VIP 金色，普通用户橙色「用户」 */
@Composable
private fun IdentityTag(detail: UserExtras?) {
    val isVip = detail?.isVip == true || (detail?.vipStatus ?: 0) > 0
    val (bg, fg, text) = if (isVip) {
        Triple(Color(0xFFFFF2B8), Color(0xFF7A5A00), "VIP")
    } else {
        Triple(Color(0xFFFFE0A6), Color(0xFF7A5A00), "用户")
    }
    Surface(color = bg, shape = squircleShape(10.dp)) {
        Text(
            text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

/** 蓝色描边等级胶囊：用在线天数近似「等级」 */
@Composable
private fun LevelBadge(onlineDay: Int) {
    val blue = Color(0xFF3F7BFF)
    Surface(
        color = Color(0xFFEAF2FF),
        shape = squircleShape(12.dp),
        modifier = Modifier.border(1.dp, blue.copy(alpha = 0.35f), squircleShape(12.dp))
    ) {
        Text(
            "$onlineDay 天用户", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = blue,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            maxLines = 1
        )
    }
}

/** 勋章行：三个彩色圆点 + 勋章名 */
@Composable
private fun MedalBadge(medals: List<String>, modifier: Modifier = Modifier) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val label = medals.firstOrNull()?.takeIf { it.isNotBlank() } ?: "其他用户"
    Surface(
        color = Color.Transparent,
        shape = squircleShape(12.dp),
        modifier = modifier.border(1.dp, outline, squircleShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("勋章:", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1)
            Spacer(Modifier.width(8.dp))
            listOf(Color(0xFFFFA726), Color(0xFF42A5F5), Color(0xFF66BB6A)).forEach { c ->
                Box(
                    Modifier.size(11.dp).clip(CircleShape).background(c)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1)
        }
    }
}
