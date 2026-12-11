// ============================================================
// Uno — MineScreen.kt
// 「我的」页：原创「身份名片」版式 —— 紫色封面 + 悬浮头像
// + 账户数据条 + 图标信息列表。不参考第三方项目。
// 数据来源：GET /v1/user/info（Protobuf）
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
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
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.ui.common.RemoteAvatar

@Composable
fun MineScreen(
    onLoggedOut: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MineViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: MineViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    var showLogoutDialog by remember { mutableStateOf(false) }

    // 登录失效 / 主动退出后回登录页
    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onLoggedOut()
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出登录") },
            text = { Text("将清除本机登录凭证，下次打开需要重新登录。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        viewModel.logout()
                    }
                ) {
                    Text("退出", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("取消")
                }
            },
            containerColor = colors.surfaceContainerHigh
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .verticalScroll(rememberScrollState())
    ) {
        // 封面 + 悬浮身份区（任何状态都在，加载时显示占位）
        ProfileHero(
            profile = state.profile,
            onOpenSettings = onOpenSettings,
            onRefresh = viewModel::load
        )

        when {
            state.profile != null -> ProfileBody(
                profile = state.profile!!,
                onLogout = { showLogoutDialog = true }
            )

            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp)
                )
            }

            else -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.error ?: "加载失败",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = viewModel::load) { Text("重试") }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

// ------------------------------------------------------------
// 封面 + 悬浮身份区：紫色实心底 + 克制同心圆装饰，头像骑在封面下沿。
// ------------------------------------------------------------
@Composable
private fun ProfileHero(
    profile: UserInfo?,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val coverColor = colors.primaryContainer
    val onCover = colors.onPrimaryContainer

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        // ---------- 封面 ----------
        Surface(
            color = coverColor,
            shape = RoundedCornerShape(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            Box {
                // 同心圆装饰（描边圆，不用渐变/发光）
                Box(
                    modifier = Modifier
                        .size(190.dp)
                        .clip(CircleShape)
                        .border(1.dp, onCover.copy(alpha = 0.20f), CircleShape)
                        .align(Alignment.TopEnd)
                        .offset(x = 42.dp, y = -62.dp)
                )
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .clip(CircleShape)
                        .border(1.dp, onCover.copy(alpha = 0.16f), CircleShape)
                        .align(Alignment.TopEnd)
                        .offset(x = 14.dp, y = -26.dp)
                )
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(1.dp, onCover.copy(alpha = 0.12f), CircleShape)
                        .align(Alignment.TopEnd)
                        .offset(x = -8.dp, y = 6.dp)
                )

                // 封面顶栏：标题 + 圆形图标按钮
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "我的",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = onCover
                    )
                    Spacer(Modifier.weight(1f))
                    CoverIconButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "设置",
                        tint = onCover,
                        onClick = onOpenSettings
                    )
                    Spacer(Modifier.width(6.dp))
                    CoverIconButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "刷新",
                        tint = onCover,
                        onClick = onRefresh
                    )
                }
            }
        }

        // ---------- 悬浮身份区 ----------
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp)
                .offset(y = 34.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // 头像 + 背景色描边环
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(colors.background),
                contentAlignment = Alignment.Center
            ) {
                RemoteAvatar(
                    url = profile?.avatarUrl.orEmpty(),
                    size = 72.dp,
                    contentDescription = profile?.name?.takeIf { it.isNotBlank() } ?: "头像"
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile?.name?.takeIf { it.isNotBlank() } ?: "云湖用户",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile?.isVip == true) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = colors.primary,
                            contentColor = colors.onPrimary,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (profile.vipStatus == 2) "VIP 已过期" else "VIP",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = profile?.id?.let { "ID $it" } ?: "正在加载资料…",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // 给悬浮出封面的头像留出空间
    Spacer(Modifier.height(46.dp))
}

/** 封面上的半透明圆形图标按钮 */
@Composable
private fun CoverIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

// ------------------------------------------------------------
// 数据区：账户数据条 + 图标信息列表 + 弱化退出按钮。
// ------------------------------------------------------------
@Composable
private fun ProfileBody(profile: UserInfo, onLogout: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    // ---------- 账户数据条 ----------
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatCell(
                label = "金币",
                value = formatCoin(profile.coin),
                valueColor = colors.primary,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(34.dp)
                    .background(colors.outlineVariant.copy(alpha = 0.6f))
            )
            StatCell(
                label = "邀请码",
                value = profile.invitationCode.ifBlank { "—" },
                valueColor = colors.tertiary,
                modifier = Modifier.weight(1f)
            )
        }
    }

    Spacer(Modifier.height(10.dp))

    // ---------- 图标信息列表 ----------
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column {
            InfoRow(
                icon = Icons.Default.Email,
                title = "邮箱",
                value = profile.email.ifBlank { "未绑定" }
            )
            InfoDivider()
            InfoRow(
                icon = Icons.Default.Lock,
                title = "手机号",
                value = maskPhone(profile.phone).ifBlank { "未绑定" }
            )
            InfoDivider()
            InfoRow(
                icon = Icons.Default.Info,
                title = "版本",
                value = BuildConfig.VERSION_NAME
            )
        }
    }

    Spacer(Modifier.height(18.dp))

    // ---------- 退出登录（描边弱化）----------
    OutlinedButton(
        onClick = onLogout,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.65f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = "退出登录",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
        modifier = Modifier.padding(start = 50.dp)
    )
}

/** 手机号打码：138****8000；长度不够就原样返回 */
private fun maskPhone(phone: String): String {
    if (phone.length < 7) return phone
    return phone.replaceRange(3, phone.length - 4, "****")
}

/** 金币：整数不带小数点，小数保留两位 */
private fun formatCoin(coin: Double): String =
    if (coin % 1.0 == 0.0) coin.toLong().toString() else String.format("%.2f", coin)
