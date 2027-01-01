// ============================================================
// Uno — AddConversationScreen.kt
// 「添加会话」全屏页面（Mochi 组件重构）：
// · 主视觉分组卡片 + Mochi 文字渐显标题。
// · Mochi 分段控件选择用户 / 群聊 / 机器人（chatType 1/2/3）。
// · Mochi 输入框填写 ID + 可选申请备注 → 进入对应资料主页，
//   由主页上的添加按钮发送申请。
// ============================================================
package com.uno.yhchat.ui.chatlist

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uno.yhchat.ui.common.GlassPageScaffold
import com.uno.yhchat.ui.common.UnoSegmentedControl
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.theme.MochiTheme

/**
 * 添加会话（添加好友 / 加群 / 添加机器人）全屏页面。
 * 输入 ID 后点「查看资料」，先进入对应资料主页（用户/群聊/机器人），
 * 由主页上的「加好友 / 加入群聊 / 添加机器人」按钮发送申请。
 *
 * @param onBack 返回
 * @param onOpenProfile 打开对应资料主页：(chatType 1/2/3, 目标 ID, 申请备注)
 * @param onSessionExpired Token 失效时通知外层回登录页
 */
@Composable
fun AddConversationScreen(
    onBack: () -> Unit,
    onOpenProfile: (Int, String, String) -> Unit = { _, _, _ -> },
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val remarkFocusRequester = remember { FocusRequester() }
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

    var chatType by rememberSaveable { mutableStateOf(1) } // 1=用户 2=群聊 3=机器人
    var idInput by rememberSaveable { mutableStateOf("") }
    var remark by rememberSaveable { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val typeName = when (chatType) {
        2 -> "群聊"
        3 -> "机器人"
        else -> "用户"
    }
    val typeIcon: ImageVector = when (chatType) {
        2 -> Icons.AutoMirrored.Filled.List
        3 -> Icons.Default.SmartToy
        else -> Icons.Default.Person
    }
    val idHint = when (chatType) {
        2 -> "群聊 ID 可在群聊资料页查看"
        3 -> "机器人 ID 可在机器人资料页查看"
        else -> "用户 ID 可在对方个人主页查看"
    }
    val canSubmit = !loading && idInput.isNotBlank()

    fun submit() {
        val target = idInput.trim()
        if (target.isBlank()) {
            error = "请输入${typeName} ID"
            return
        }
        error = null
        focusManager.clearFocus()
        onOpenProfile(chatType, target, remark.trim())
    }

    GlassPageScaffold(
        title = "添加会话",
        onBack = onBack,
        backEnabled = !loading,
        modifier = modifier.imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)
                )
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 主视觉分组卡片：Mochi 连续圆角 + 主题色渐变徽章
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiTheme.shapes.largeIncreased)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.18f),
                                    colors.tertiary.copy(alpha = 0.10f),
                                    colors.surfaceContainerLow
                                )
                            )
                        )
                        .border(
                            0.5.dp,
                            colors.outlineVariant.copy(alpha = 0.38f),
                            MochiTheme.shapes.largeIncreased
                        )
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(MochiTheme.shapes.large)
                            .background(
                                Brush.linearGradient(listOf(colors.primary, colors.tertiary))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            typeIcon,
                            contentDescription = null,
                            tint = colors.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MochiBlurRevealText(
                            text = "添加新朋友",
                            visible = true,
                            unit = MochiBlurRevealUnit.Word,
                            staggerMillis = 40,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = colors.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "输入 ID 查看对方资料，确认后即可发送添加申请",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                // 类型选择：Mochi 分段滑块
                Column {
                    SectionTitle("添加类型")
                    Spacer(Modifier.height(10.dp))
                    UnoSegmentedControl(
                        selectedIndex = chatType - 1,
                        onSelect = { chatType = it + 1; error = null },
                        items = persistentListOf("用户", "群聊", "机器人"),
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // 申请信息：Mochi 输入框
                Column {
                    SectionTitle("申请信息")
                    Spacer(Modifier.height(10.dp))
                    MochiTextField(
                        value = idInput,
                        onValueChange = { idInput = it; error = null },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "输入${typeName} ID",
                        supportingText = idHint,
                        error = error,
                        leading = { Icon(typeIcon, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { remarkFocusRequester.requestFocus() }
                        ),
                        enabled = !loading,
                        colors = fieldColors
                    )
                    Spacer(Modifier.height(12.dp))
                    MochiTextField(
                        value = remark,
                        onValueChange = { remark = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(remarkFocusRequester),
                        placeholder = "给对方留一句话（可选）",
                        supportingText = "${remark.length} 字",
                        clearButton = false,
                        leading = { Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(20.dp)) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                if (canSubmit) submit()
                            }
                        ),
                        enabled = !loading,
                        colors = fieldColors
                    )
                }

                // 错误提示：Mochi 内容变换显隐
                MochiBlurVisibility(visible = error != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(squircleShape(16.dp))
                            .background(colors.errorContainer.copy(alpha = 0.55f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 提交按钮：Mochi 按压形变 + 文字渐显
                MochiButton(
                    onClick = ::submit,
                    enabled = canSubmit,
                    style = MochiButtonStyle.Filled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    MochiBlurText(
                        text = "查看${typeName}资料",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Text(
                    text = "进入资料主页后，可确认信息并发送添加申请",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp)
    )
}
