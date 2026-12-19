// ============================================================
// Uno — AddConversationDialog.kt
// 「添加会话」弹窗（MD3e 风格）：
// · 分段选择要添加的类型：用户 / 群聊 / 机器人（对应 chatType 1/2/3）。
// · 输入对方 ID + 可选申请备注 → POST /v1/friend/apply。
//   一个接口同时支持添加用户/群聊/机器人，服务端按 chatType 分流。
// · 按响应 code 反馈：1 成功、-1 对象不存在、-9 已添加过。
// ============================================================
package com.uno.yhchat.ui.chatlist

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.FriendApplyRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * 添加会话（添加好友 / 加群 / 添加机器人）弹窗。
 *
 * @param onDismiss 关闭弹窗
 * @param onApplied 申请成功后的回调（可用来刷新通讯录/会话列表），默认空
 * @param onSessionExpired Token 失效时通知外层回登录页
 */
@Composable
fun AddConversationDialog(
    onDismiss: () -> Unit,
    onApplied: () -> Unit = {},
    onSessionExpired: () -> Unit = {}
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
                        onDismiss()
                    }

                    body.code == -9 -> error = "您已添加过对方"

                    body.code == -1 -> error = "$typeName 不存在，请检查 ID"

                    else -> error = body.msg.takeIf { it.isNotBlank() } ?: "发送申请失败（code=${body.code}）"
                }
            } catch (e: SessionExpiredException) {
                onDismiss()
                onSessionExpired()
            } catch (e: Exception) {
                error = e.message?.takeIf { it.isNotBlank() } ?: "发送申请失败，请稍后重试"
            } finally {
                loading = false
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 40.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = squircleShape(28.dp),
                color = colors.surfaceContainerHigh,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .wrapContentHeight()
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
                    // 顶部标题
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "添加会话",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, "关闭", tint = colors.onSurfaceVariant)
                        }
                    }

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

                    Spacer(Modifier.height(12.dp))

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

                    Spacer(Modifier.height(10.dp))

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
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    HorizontalDivider(
                        color = colors.outlineVariant.copy(alpha = 0.5f),
                        thickness = 0.5.dp
                    )
                    Spacer(Modifier.height(14.dp))

                    // 底部操作
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text("取消", color = colors.onSurfaceVariant)
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = ::submit,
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
                    }
                }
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
