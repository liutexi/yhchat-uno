// ============================================================
// Uno — MineScreen.kt
// 「我的」页：MD3E 深色卡片式布局（深浅色自适应）
//   顶部导航栏 → 用户信息卡 → 数据看板 → 详细信息列表 → 金币入口
// 数据来源：GET /v1/user/info + POST /v1/user/get-user + POST /v1/user/medal
// 标签 = 勋章名（内测用户 / 1000用户…），见 MedalInfo.name
// ============================================================
package com.uno.yhchat.ui.mine

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.theme.materialSource
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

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

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onLoggedOut()
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("退出登录") },
            text = { Text("将清除本机登录凭证，下次打开需要重新登录。") },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logout()
                }) { Text("退出", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text("取消") }
            },
            containerColor = colors.surfaceContainerHigh
        )
    }

    val glassEnabled = LocalLiquidGlassEnabled.current
    // hazeState 由主题层全局提供；缺失时兜底创建，保证设置按钮始终是真毛玻璃
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val mineBackdrop = rememberLayerBackdrop {
        drawRect(colors.background)
        drawContent()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // 顶部导航栏固定在录制层之外，设置按钮的玻璃在其外部采样内容区 backdrop
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            MineHeader(
                onOpenSettings = onOpenSettings,
                glassEnabled = glassEnabled,
                backdrop = mineBackdrop,
                hazeState = hazeState
            )
        }

        // 内容区录制为 backdrop；玻璃按钮在外部采样，避免自引用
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
                .padding(horizontal = 20.dp)
                .materialSource(hazeState)
        ) {
        when {
            state.profile != null -> MineContent(
                profile = state.profile!!,
                onLogout = { showLogoutDialog = true }
            )

            state.isLoading -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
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

        Spacer(Modifier.height(28.dp))
        }
        }
    }
}

// ------------------------------------------------------------
// 2.1 顶部导航栏：左「我的」28dp/400，右圆角方形设置按钮 48×48 / 16dp 圆角
// ------------------------------------------------------------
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
            .padding(top = 10.dp, bottom = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "我的",
            fontSize = 28.sp,
            fontWeight = FontWeight.Normal,
            color = colors.onSurface
        )
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = RoundedCornerShape(16.dp),
                    liquidBackdrop = backdrop,
                    hazeState = hazeState,
                    useGlassBar = glassEnabled
                )
                .clickable(onClick = onOpenSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "设置",
                tint = colors.primary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

// ------------------------------------------------------------
// 内容区：信息卡 → 数据看板 → 列表 → 金币 → 退出
// ------------------------------------------------------------
@Composable
private fun MineContent(profile: UserInfo, onLogout: () -> Unit) {
    ProfileCard(profile = profile)
    Spacer(Modifier.height(16.dp))
    StatsRow(profile = profile)
    Spacer(Modifier.height(16.dp))
    DetailList(profile = profile)
    Spacer(Modifier.height(16.dp))
    CoinCard(coin = profile.coin)
    Spacer(Modifier.height(10.dp))
    TextButton(
        onClick = onLogout,
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Text(
            text = "退出登录",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
        )
    }
}

// ------------------------------------------------------------
// 2.2 用户信息卡：32dp 圆角 / 24dp 内边距，头像 + 编辑笔 + 名称/ID/标签/邮箱
// ------------------------------------------------------------
@Composable
private fun ProfileCard(profile: UserInfo) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(32.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(24.dp),
            verticalAlignment = Alignment.Top
        ) {
            // 头像 + 右下角编辑笔
            Box(modifier = Modifier.size(80.dp)) {
                Surface(
                    color = colors.surfaceContainerHighest,
                    shape = CircleShape,
                    modifier = Modifier.size(80.dp)
                ) {
                    RemoteAvatar(
                        url = profile.avatarUrl,
                        size = 80.dp,
                        contentDescription = profile.name.ifBlank { "头像" }
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .border(3.dp, colors.surfaceContainerLow, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    EditPencil(color = colors.onPrimary, modifier = Modifier.size(14.dp))
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name.ifBlank { "云湖用户" },
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = profile.id.let { if (it.isBlank()) "ID —" else "ID：$it" },
                    fontSize = 14.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )

                // 标签组：勋章名（内测用户 / 1000用户…）
                if (profile.medals.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        profile.medals.take(3).forEach { medal ->
                            BadgeChip(text = medal)
                        }
                    }
                }

                // 绑定邮箱：透明底 + 细描边胶囊
                val email = profile.email
                if (email.isNotBlank()) {
                    Text(
                        text = email,
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(top = 14.dp)
                            .background(Color.Transparent, RoundedCornerShape(999.dp))
                            .border(
                                1.dp,
                                colors.outlineVariant.copy(alpha = 0.5f),
                                RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 13.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

/** 勋章标签：深紫底 + 丁香紫字 + 小人图标 + 全圆角 */
@Composable
private fun BadgeChip(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .background(colors.primaryContainer, RoundedCornerShape(999.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Person,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            fontSize = 12.sp,
            color = colors.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ------------------------------------------------------------
// 2.3 数据看板：双列 12dp，在线天数 / 连续在线
// ------------------------------------------------------------
@Composable
private fun StatsRow(profile: UserInfo) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            icon = Icons.Default.DateRange,
            label = "在线天数",
            value = "${profile.onlineDay} 天",
            modifier = Modifier.weight(1f)
        )
        StatCard(
            icon = Icons.Default.Favorite,
            label = "连续在线",
            value = "${profile.continuousOnlineDay} 天",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
    ) {
        // 裸图标 + 两行文字，与 murexide 的 ProfileStat 一致，不加圆形背景盒
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
                Text(
                    text = value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------
// 2.4 详细信息列表：24dp 圆角卡片，三项 + 极淡分隔线
// ------------------------------------------------------------
@Composable
private fun DetailList(profile: UserInfo) {
    // 手机号 / 邮箱：点击整行切换打码与完整显示（同 yhchat_md3 的 Visibility 切换思路）
    var showFullPhone by remember { mutableStateOf(false) }
    var showFullEmail by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            InfoRow(
                icon = Icons.Default.Person,
                title = "个人信息",
                subtitle = "完善资料，让更多人认识你…",
                trailingText = "编辑",
                onClick = {}
            )
            FaintDivider()
            InfoRow(
                icon = Icons.Default.Phone,
                title = "手机号",
                subtitle = profile.phone.let {
                    if (it.isBlank()) "未绑定"
                    else if (showFullPhone) it else maskPhone(it)
                },
                trailingEye = profile.phone.isNotBlank(),
                eyeOpen = !showFullPhone,
                onClick = { showFullPhone = !showFullPhone }
            )
            FaintDivider()
            InfoRow(
                icon = Icons.Default.Email,
                title = "邮箱",
                subtitle = profile.email.let {
                    if (it.isBlank()) "未绑定"
                    else if (showFullEmail) it else maskEmail(it)
                },
                trailingEye = profile.email.isNotBlank(),
                eyeOpen = !showFullEmail,
                onClick = { showFullEmail = !showFullEmail }
            )
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String? = null,
    trailingEye: Boolean = false,
    eyeOpen: Boolean = true,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 裸图标：不加圆形背景盒，贴近 murexide / yhchat_md3 的设置项样式
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = colors.primary
            )
        } else if (trailingEye) {
            // 睁眼 = 当前打码（点按可看完整）；闭眼 = 当前完整（点按隐藏）
            EyeGlyph(
                color = colors.onSurfaceVariant,
                open = eyeOpen,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun FaintDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 60.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    )
}

// ------------------------------------------------------------
// 2.5 金币入口：独立卡片 + 金币图标 + 数值 + 右箭头
// ------------------------------------------------------------
@Composable
private fun CoinCard(coin: Double) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable {}
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "金币", fontSize = 15.sp, color = colors.onSurface)
                Text(
                    text = "我的金币余额",
                    fontSize = 12.sp,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Text(
                text = formatCoin(coin),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

// ------------------------------------------------------------
// 自绘矢量图形：material-icons-core 精简集没有火焰/闪电/眼睛/金币，
// 用 Canvas 直接绘制，零额外依赖、无版本兼容风险。
// ------------------------------------------------------------

/** 火焰（在线天数） */
@Composable
private fun FlameGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val outer = Path().apply {
            moveTo(w * 0.52f, 0f)
            cubicTo(w * 0.70f, h * 0.28f, w * 0.98f, h * 0.48f, w * 0.88f, h * 0.72f)
            cubicTo(w * 0.80f, h * 0.94f, w * 0.20f, h * 0.94f, w * 0.12f, h * 0.72f)
            cubicTo(w * 0.02f, h * 0.48f, w * 0.30f, h * 0.28f, w * 0.52f, 0f)
            close()
        }
        drawPath(outer, color)
        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.44f)
            cubicTo(w * 0.66f, h * 0.60f, w * 0.68f, h * 0.88f, w * 0.50f, h * 0.90f)
            cubicTo(w * 0.32f, h * 0.88f, w * 0.34f, h * 0.60f, w * 0.50f, h * 0.44f)
            close()
        }
        drawPath(inner, Color.White.copy(alpha = 0.5f))
    }
}

/** 闪电（连续在线） */
@Composable
private fun BoltGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.58f, 0f)
            lineTo(w * 0.14f, h * 0.56f)
            lineTo(w * 0.46f, h * 0.56f)
            lineTo(w * 0.36f, h)
            lineTo(w * 0.86f, h * 0.40f)
            lineTo(w * 0.54f, h * 0.40f)
            close()
        }
        drawPath(p, color)
    }
}

/** 眼睛：睁眼=可点击查看，闭眼=点按隐藏（手机号/邮箱可见性） */
@Composable
private fun EyeGlyph(color: Color, open: Boolean = true, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        drawOval(
            color = color,
            topLeft = Offset(0f, h * 0.30f),
            size = Size(w, h * 0.40f),
            style = Stroke(width = 1.6.dp.toPx())
        )
        if (open) {
            drawCircle(color = color, radius = h * 0.14f, center = Offset(w / 2f, h / 2f))
        } else {
            // 闭眼：一条斜杠表示当前已展开完整信息
            drawLine(
                color = color,
                start = Offset(w * 0.12f, h * 0.88f),
                end = Offset(w * 0.88f, h * 0.12f),
                strokeWidth = 1.8.dp.toPx()
            )
        }
    }
}

/** 编辑笔（头像右下角） */
@Composable
private fun EditPencil(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.10f, h * 0.78f)
            lineTo(w * 0.10f, h * 0.94f)
            lineTo(w * 0.26f, h * 0.94f)
            lineTo(w * 0.88f, h * 0.30f)
            lineTo(w * 0.70f, h * 0.14f)
            close()
        }
        drawPath(p, color)
        val tip = Path().apply {
            moveTo(w * 0.70f, h * 0.14f)
            lineTo(w * 0.88f, h * 0.30f)
            lineTo(w * 0.96f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.06f)
            close()
        }
        drawPath(tip, color)
    }
}

/** 金币（同心圆 + ¥ 线条） */
@Composable
private fun CoinGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = center
        val r = minOf(size.width, size.height) * 0.44f
        drawCircle(color = color, radius = r, center = c, style = Stroke(width = 2.dp.toPx()))
        drawCircle(color = color, radius = r * 0.70f, center = c, style = Stroke(width = 1.dp.toPx()))
        // ¥：两条斜线 + 两横 + 一竖
        val sw = 1.4.dp.toPx()
        drawLine(color, Offset(c.x - r * 0.38f, c.y - r * 0.55f), Offset(c.x, c.y - r * 0.08f), sw)
        drawLine(color, Offset(c.x + r * 0.38f, c.y - r * 0.55f), Offset(c.x, c.y - r * 0.08f), sw)
        drawLine(color, Offset(c.x, c.y - r * 0.08f), Offset(c.x, c.y + r * 0.58f), sw)
        drawLine(color, Offset(c.x - r * 0.36f, c.y + r * 0.02f), Offset(c.x + r * 0.36f, c.y + r * 0.02f), sw)
        drawLine(color, Offset(c.x - r * 0.36f, c.y + r * 0.26f), Offset(c.x + r * 0.36f, c.y + r * 0.26f), sw)
    }
}

// ------------------------------------------------------------
// 工具
// ------------------------------------------------------------

/** 手机号打码：138****8000 */
private fun maskPhone(phone: String): String {
    if (phone.length < 7) return phone
    return phone.replaceRange(3, phone.length - 4, "****")
}

/** 邮箱打码：wan****@example.com */
private fun maskEmail(email: String): String {
    val at = email.indexOf('@')
    if (at <= 1) return email
    val name = email.substring(0, at)
    val domain = email.substring(at)
    val head = name.take(3)
    return "$head****$domain"
}

/** 金币：整数不带小数点，小数保留两位 */
private fun formatCoin(coin: Double): String =
    if (coin % 1.0 == 0.0) coin.toLong().toString() else String.format("%.2f", coin)
