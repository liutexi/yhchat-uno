// ============================================================
// Uno — AddConversationScreen.kt
// 「添加会话」全屏页面（MD3e 风格）：
// · 顶部返回 + 标题，方向感知整屏平推进入。
// · 分段选择要添加的类型：用户 / 群聊 / 机器人（对应 chatType 1/2/3）。
// · 输入对方 ID + 可选申请备注 → POST /v1/friend/apply。
//   一个接口同时支持添加用户/群聊/机器人，服务端按 chatType 分流。
// · 按响应 code 反馈：1 成功、-1 对象不存在、-9 已添加过。
// ============================================================
package com.uno.yhchat.ui.chatlist

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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

    fun submit() {
        val target = idInput.trim()
        if (target.isBlank()) {
            error = "请输入对方 ID"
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            // 避让状态栏与左右挖孔，避免顶栏与系统栏/灵动岛重叠
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
    ) {
        // 顶栏：圆形玻璃感返回 + 标题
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
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack, "返回",
                    tint = colors.onSurface, modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = "添加会话",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface
            )
        }

        HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                Text(
                    text = "添加类型",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "选择要添加的对象类型，输入对方 ID 发送申请",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )

                Spacer(Modifier.height(14.dp))

                // 类型分段
                Row(modifier = Modifier.fillMaxWidth()) {
                    TypeChip(
                        selected = chatType == 1,
                        label = "用户",
                        icon = Icons.Default.Person,
                        onClick = { chatType = 1; error = null },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TypeChip(
                        selected = chatType == 2,
                        label = "群聊",
                        icon = Icons.AutoMirrored.Filled.List,
                        onClick = { chatType = 2; error = null },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TypeChip(
                        selected = chatType == 3,
                        label = "机器人",
                        icon = Icons.Default.Build,
                        onClick = { chatType = 3; error = null },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(20.dp))

                // ID 输入
                OutlinedTextField(
                    value = idInput,
                    onValueChange = { idInput = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("${typeName} ID") },
                    placeholder = { Text("输入对方 ID") },
                    singleLine = true,
                    shape = squircleShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    enabled = !loading
                )

                Spacer(Modifier.height(12.dp))

                // 申请备注（可选）
                OutlinedTextField(
                    value = remark,
                    onValueChange = { remark = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("申请备注（可选）") },
                    placeholder = { Text("给对方留一句话") },
                    singleLine = true,
                    shape = squircleShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    enabled = !loading
                )

                // 错误提示
                error?.let { msg ->
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(28.dp))

                // 提交按钮
                Button(
                    onClick = ::submit,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    enabled = !loading && idInput.isNotBlank()
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (loading) "发送中…" else "发送申请")
                }

                Spacer(Modifier.height(16.dp))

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

@Composable
private fun TypeChip(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        modifier = modifier
    )
}
