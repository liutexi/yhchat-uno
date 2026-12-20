// ============================================================
// Uno — AddConversationScreen.kt
// 「添加会话」全屏页面：
// · 顶部返回 + 标题，渐变主视觉区。
// · 分段选择要添加的类型：用户 / 群聊 / 机器人（对应 chatType 1/2/3）。
// · 输入对方 ID + 可选申请备注 → POST /v1/friend/apply。
//   一个接口同时支持添加用户/群聊/机器人，服务端按 chatType 分流。
// · 按响应 code 反馈：1 成功、-1 对象不存在、-9 已添加过。
// ============================================================
package com.uno.yhchat.ui.chatlist

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.FriendApplyRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * 添加会话（添加好友 / 加群 / 添加机器人）全屏页面。
 *
 * @param onBack 返回
 * @param onApplied 申请成功后的回调（刷新通讯录/会话列表）
 * @param onSessionExpired Token 失效时通知外层回登录页
 */
@Composable
fun AddConversationScreen(
    onBack: () -> Unit,
    onApplied: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val remarkFocusRequester = remember { FocusRequester() }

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
        scope.launch {
            loading = true
            error = null
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val resp = ApiClient.apiService.applyFriend(
                    token,
                    FriendApplyRequest(chatId = target, chatType = chatType, remark = remark.trim())
                )
                if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                val body = resp.body()
                if (!resp.isSuccessful || body == null) {
                    error = "发送申请失败（HTTP ${resp.code()}）"
                    return@launch
                }
                when {
                    body.isSuccess -> {
                        Toast.makeText(context, "已发送添加${typeName}申请", Toast.LENGTH_SHORT).show()
                        onApplied()
                        onBack()
                    }

                    body.code == -9 -> error = "您已添加过对方"

                    body.code == -1 -> error = "$typeName 不存在，请检查 ID"

                    else -> error = body.msg.takeIf { it.isNotBlank() } ?: "发送申请失败（code=${body.code}）"
                }
            } catch (e: SessionExpiredException) {
                onBack()
                onSessionExpired()
            } catch (e: Exception) {
                error = e.message?.takeIf { it.isNotBlank() } ?: "发送申请失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 顶栏：圆形返回 + 标题
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh)
                        .clickable(enabled = !loading, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "添加会话",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 主视觉区
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(squircleShape(28.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        colors.primary.copy(alpha = 0.20f),
                                        colors.tertiary.copy(alpha = 0.10f),
                                        colors.surfaceContainerLow.copy(alpha = 0.55f)
                                    )
                                )
                            )
                            .border(
                                0.5.dp,
                                colors.outlineVariant.copy(alpha = 0.40f),
                                squircleShape(28.dp)
                            )
                            .padding(20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(squircleShape(22.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(colors.primary, colors.tertiary)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "添加新朋友",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "输入 ID 发送申请，对方通过后即可开始聊天",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    lineHeight = MaterialTheme.typography.bodySmall.lineHeight
                                )
                            }
                        }
                    }

                    // 类型选择
                    Column {
                        SectionTitle("添加类型")
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TypeOption(
                                selected = chatType == 1,
                                label = "用户",
                                icon = Icons.Default.Person,
                                enabled = !loading,
                                onClick = { chatType = 1; error = null },
                                modifier = Modifier.weight(1f)
                            )
                            TypeOption(
                                selected = chatType == 2,
                                label = "群聊",
                                icon = Icons.AutoMirrored.Filled.List,
                                enabled = !loading,
                                onClick = { chatType = 2; error = null },
                                modifier = Modifier.weight(1f)
                            )
                            TypeOption(
                                selected = chatType == 3,
                                label = "机器人",
                                icon = Icons.Default.SmartToy,
                                enabled = !loading,
                                onClick = { chatType = 3; error = null },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 申请信息
                    Column {
                        SectionTitle("申请信息")
                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = idInput,
                            onValueChange = { idInput = it; error = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("${typeName} ID") },
                            placeholder = { Text("输入${typeName} ID") },
                            leadingIcon = {
                                Icon(typeIcon, contentDescription = null)
                            },
                            trailingIcon = if (idInput.isNotEmpty() && !loading) {
                                {
                                    IconButton(onClick = { idInput = ""; error = null }) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "清空",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            } else null,
                            supportingText = { Text(idHint) },
                            singleLine = true,
                            shape = squircleShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = { remarkFocusRequester.requestFocus() }
                            ),
                            enabled = !loading
                        )

                        Spacer(Modifier.height(10.dp))

                        OutlinedTextField(
                            value = remark,
                            onValueChange = { remark = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(remarkFocusRequester),
                            label = { Text("申请备注（可选）") },
                            placeholder = { Text("给对方留一句话") },
                            leadingIcon = {
                                Icon(Icons.Default.Edit, contentDescription = null)
                            },
                            supportingText = {
                                Text(
                                    text = "${remark.length} 字",
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.End
                                )
                            },
                            singleLine = true,
                            shape = squircleShape(18.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    if (canSubmit) submit()
                                }
                            ),
                            enabled = !loading
                        )
                    }

                    // 错误提示
                    AnimatedVisibility(
                        visible = error != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        val message = error.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(squircleShape(16.dp))
                                .background(colors.errorContainer.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // 提交按钮
                    Button(
                        onClick = ::submit,
                        enabled = canSubmit,
                        shape = squircleShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary,
                            disabledContainerColor = colors.surfaceContainerHigh,
                            disabledContentColor = colors.onSurfaceVariant
                        )
                    ) {
                        if (loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (loading) "发送中…" else "发送申请",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = "对方通过申请后，即可开始聊天",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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

@Composable
private fun TypeOption(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(20.dp)
    val background by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer
        else colors.surfaceContainerLow,
        animationSpec = tween(180),
        label = "type-bg"
    )
    val iconBackground by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.22f)
        else colors.surfaceContainerHigh,
        animationSpec = tween(180),
        label = "type-icon-bg"
    )
    Column(
        modifier = modifier
            .height(84.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (selected) 1.5.dp else 0.5.dp,
                color = if (selected) colors.primary
                else colors.outlineVariant.copy(alpha = 0.5f),
                shape = shape
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(iconBackground),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface
        )
    }
}
