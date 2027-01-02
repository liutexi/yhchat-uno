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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.UnoMochiDialog
import com.uno.yhchat.ui.common.UnoToast
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiCounterText
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.pageBackgroundColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole

@Composable
fun MineScreen(
    onLoggedOut: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCoinRecords: (Double) -> Unit = {},
    onEditProfile: (String, String) -> Unit = { _, _ -> },
    profileRefreshToken: Int = 0,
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
    val scope = rememberCoroutineScope()
    var showInviteCodeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onLoggedOut()
    }

    LaunchedEffect(profileRefreshToken) {
        if (profileRefreshToken > 0) viewModel.load()
    }

    val glassEnabled = LocalLiquidGlassEnabled.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val mineBackdrop = rememberLayerBackdrop {
        drawRect(colors.background)
        drawContent()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            MineHeader(
                onOpenSettings = onOpenSettings,
                glassEnabled = glassEnabled,
                backdrop = mineBackdrop,
                hazeState = hazeState
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(if (glassEnabled) Modifier.layerBackdrop(mineBackdrop) else Modifier)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .materialSource(hazeState)
            ) {
                when {
                    state.profile != null -> MineContent(
                        profile = state.profile!!,
                        onOpenCoinRecords = onOpenCoinRecords,
                        onEditProfile = {
                            onEditProfile(state.profile!!.name, state.profile!!.avatarUrl)
                        },
                        onChangeInviteCode = { showInviteCodeDialog = true }
                    )

                    state.isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppLoadingIndicator(
                            color = colors.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    else -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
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

                Spacer(Modifier.height(128.dp))
            }

            if (showInviteCodeDialog) {
                InviteCodeDialog(
                    currentCode = state.profile?.invitationCode.orEmpty(),
                    onDismiss = { showInviteCodeDialog = false },
                    onChange = viewModel::changeInviteCode
                )
            }
        }
    }
}

@Composable
private fun InviteCodeDialog(
    currentCode: String,
    onDismiss: () -> Unit,
    onChange: suspend (String) -> Result<Unit>
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf(currentCode) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val trimmed = code.trim()
    val canSave = !saving && trimmed.isNotBlank() && trimmed != currentCode

    UnoMochiDialog(
        visible = true,
        onDismiss = { if (!saving) onDismiss() },
        title = "修改邀请码",
        dismissOnOutsideTap = !saving,
        actions = persistentListOf(
            MochiDialogAction("取消", MochiDialogActionRole.Cancel),
            MochiDialogAction(
                label = if (saving) "保存中" else "保存",
                role = MochiDialogActionRole.Primary,
                enabled = canSave
            ) {
                saving = true
                error = null
                scope.launch {
                    onChange(trimmed)
                        .onSuccess {
                            UnoToast.show("邀请码已修改")
                            onDismiss()
                        }
                        .onFailure { e ->
                            error = e.message ?: "修改邀请码失败"
                            saving = false
                        }
                }
            }
        ),
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "当前邀请码：${currentCode.ifBlank { "未设置" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; error = null },
                    label = { Text("新邀请码") },
                    singleLine = true,
                    enabled = !saving,
                    isError = error != null,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
                    )
                }
            }
        }
    )
}

@Composable
private fun MineHeader(
    onOpenSettings: () -> Unit,
    glassEnabled: Boolean,
    backdrop: Backdrop?,
    hazeState: HazeState
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "我的",
            fontSize = 24.sp,
            fontWeight = FontWeight.Normal,
            color = colors.onSurface
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = backdrop,
                    hazeState = hazeState,
                    useGlassBar = glassEnabled,
                    staticHighlightAlpha = 0.55f
                )
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "设置",
                tint = colors.primary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun MineContent(
    profile: UserInfo,
    onOpenCoinRecords: (Double) -> Unit,
    onEditProfile: () -> Unit,
    onChangeInviteCode: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ProfileCard(
            profile = profile,
            onEdit = onEditProfile,
            onOpenCoinRecords = { onOpenCoinRecords(profile.coin) }
        )
        ActivityOverviewCard(
            onlineDay = profile.onlineDay,
            continuousOnlineDay = profile.continuousOnlineDay
        )
        AccountInfoSection(profile = profile, onChangeInviteCode = onChangeInviteCode)
    }
}

@Composable
private fun ProfileCard(
    profile: UserInfo,
    onEdit: () -> Unit,
    onOpenCoinRecords: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isVip = profile.isVip || profile.vipStatus == 1

    Surface(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    RemoteAvatar(
                        url = profile.avatarUrl,
                        size = 68.dp,
                        contentDescription = profile.name.ifBlank { "头像" },
                        modifier = Modifier.clickable(onClick = onEdit)
                    )
                    Surface(
                        shape = CircleShape,
                        color = colors.primaryContainer,
                        modifier = Modifier
                            .size(24.dp)
                            .offset(x = 2.dp, y = 2.dp)
                            .clickable(onClick = onEdit)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "编辑资料",
                                modifier = Modifier.size(14.dp),
                                tint = colors.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name.ifBlank { "云湖用户" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "ID: ${profile.id.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (profile.introduction.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = profile.introduction,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "编辑资料",
                    modifier = Modifier.size(22.dp),
                    tint = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStat(
                    icon = Icons.Outlined.Verified,
                    label = "用户等级",
                    value = if (isVip) "会员" else "普通用户",
                    modifier = Modifier.weight(1f)
                )
                ProfileStat(
                    icon = Icons.Outlined.MonetizationOn,
                    label = "金币",
                    value = formatCoin(profile.coin),
                    counter = true,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCoinRecords
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    counter: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerHigh,
        onClick = onClick ?: {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.primary
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
                val valueStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                if (counter) {
                    MochiCounterText(
                        text = value,
                        direction = 0,
                        style = valueStyle,
                        color = colors.onSurface
                    )
                } else {
                    MochiBlurText(
                        text = value,
                        style = valueStyle,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityOverviewCard(onlineDay: Int, continuousOnlineDay: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(14.dp),
                color = colors.tertiaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                        tint = colors.onTertiaryContainer
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActivityMetric(
                    label = "在线天数",
                    value = onlineDay,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.height(34.dp),
                    color = colors.outlineVariant
                )
                ActivityMetric(
                    label = "连续在线",
                    value = continuousOnlineDay,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ActivityMetric(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "$value 天",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun AccountInfoSection(profile: UserInfo, onChangeInviteCode: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var showFullPhone by remember { mutableStateOf(false) }
    var showFullEmail by remember { mutableStateOf(false) }

    Text(
        text = "账号信息",
        style = MaterialTheme.typography.titleSmall,
        color = colors.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
    )
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AccountInfoRow(
            icon = Icons.Outlined.Phone,
            title = "手机号",
            subtitle = profile.phone.let {
                if (it.isBlank()) "未绑定" else if (showFullPhone) it else maskPhone(it)
            },
            trailing = {
                if (profile.phone.isNotBlank()) {
                    Icon(
                        imageVector = if (showFullPhone) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            onClick = { showFullPhone = !showFullPhone }
        )
        AccountInfoRow(
            icon = Icons.Outlined.Email,
            title = "邮箱",
            subtitle = profile.email.let {
                if (it.isBlank()) "未绑定" else if (showFullEmail) it else maskEmail(it)
            },
            trailing = {
                if (profile.email.isNotBlank()) {
                    Icon(
                        imageVector = if (showFullEmail) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            },
            onClick = { showFullEmail = !showFullEmail }
        )
        AccountInfoRow(
            icon = Icons.Outlined.CardGiftcard,
            title = "邀请码",
            subtitle = profile.invitationCode.ifBlank { "未设置" },
            trailing = {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(24.dp)
                )
            },
            onClick = onChangeInviteCode
        )
    }
}

@Composable
private fun AccountInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainer,
        onClick = onClick ?: {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}

private fun maskPhone(phone: String): String =
    if (phone.length >= 2) phone.first() + "*".repeat(phone.length - 2) + phone.last() else phone

private fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    return if (at > 0) "*".repeat(at) + email.substring(at) else "*".repeat(email.length)
}

private fun formatCoin(coin: Double): String =
    if (coin % 1.0 == 0.0) coin.toLong().toString() else String.format("%.2f", coin)
