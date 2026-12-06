// ============================================================
// Uno — MineScreen.kt
// 「我的」页：M3E 版式——大标题 + 实心资料卡 + 彩色统计块 + 分组信息卡。
// 数据来源：GET /v1/user/info（Protobuf）
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.RemoteAvatar

/** 「我的」的三种面貌，驱动 Crossfade */
private enum class MinePhase { Loading, Profile, Error }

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
        // ---------- 大标题 + 圆形图标按钮 ----------
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 18.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "我的",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Spacer(Modifier.weight(1f))
            RoundIconButton(
                icon = Icons.Default.Settings,
                contentDescription = "设置",
                onClick = onOpenSettings
            )
            Spacer(Modifier.width(4.dp))
            RoundIconButton(
                icon = Icons.Default.Refresh,
                contentDescription = "刷新",
                onClick = viewModel::load
            )
        }

        // 三种面貌之间淡入淡出：转圈不会"啪"地一下被内容顶掉
        Crossfade(
            targetState = when {
                state.profile != null -> MinePhase.Profile
                state.isLoading -> MinePhase.Loading
                else -> MinePhase.Error
            },
            animationSpec = tween(220, easing = Motion.EmphasizedDecelerate),
            label = "mine-phase"
        ) { phase ->
        when (phase) {
            MinePhase.Profile -> ProfileBody(
                profile = state.profile!!,
                onLogout = { showLogoutDialog = true }
            )

            MinePhase.Loading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(24.dp)
                )
            }

            MinePhase.Error -> Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 60.dp),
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
        }

        Spacer(Modifier.height(28.dp))
    }
}

/** 圆形 tonal 图标按钮：M3E 里最常见的次级操作样式 */
@Composable
private fun RoundIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 有数据时的主体：资料卡 + 统计块 + 信息卡 + 退出按钮 */
@Composable
private fun ProfileBody(profile: UserInfo, onLogout: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(24.dp)

    // ---------- 资料卡 ----------
    Surface(
        color = colors.surfaceContainerLow,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteAvatar(
                url = profile.avatarUrl,
                size = 64.dp,
                contentDescription = profile.name.takeIf { it.isNotBlank() }
            )

            Spacer(Modifier.width(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name.ifBlank { "云湖用户" },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (profile.isVip) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = if (profile.vipStatus == 2) "VIP 已过期" else "VIP",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Text(
                    text = "ID ${profile.id}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // ---------- 统计块：金币 / 邀请码 ----------
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard(
            label = "金币",
            value = formatCoin(profile.coin),
            container = colors.primaryContainer,
            onContainer = colors.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "邀请码",
            value = profile.invitationCode.ifBlank { "—" },
            container = colors.secondaryContainer,
            onContainer = colors.onSecondaryContainer,
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(10.dp))

    // ---------- 信息卡 ----------
    Surface(
        color = colors.surfaceContainerLow,
        shape = cardShape,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column {
            InfoRow(title = "邮箱", value = profile.email.ifBlank { "未绑定" })
            RowDivider()
            InfoRow(title = "手机号", value = maskPhone(profile.phone).ifBlank { "未绑定" })
            RowDivider()
            InfoRow(title = "版本", value = BuildConfig.VERSION_NAME)
        }
    }

    Spacer(Modifier.height(20.dp))

    // ---------- 退出登录 ----------
    Button(
        onClick = onLogout,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.errorContainer,
            contentColor = colors.onErrorContainer
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(48.dp)
    ) {
        Text(
            text = "退出登录",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    container: androidx.compose.ui.graphics.Color,
    onContainer: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        contentColor = onContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = onContainer.copy(alpha = 0.75f)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        modifier = Modifier.padding(start = 18.dp)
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
