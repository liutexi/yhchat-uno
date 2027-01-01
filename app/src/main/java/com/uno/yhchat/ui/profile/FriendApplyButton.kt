// ============================================================
// Uno — FriendApplyButton.kt
// 资料主页上的「加好友 / 加入群聊 / 添加机器人」按钮。
// 走 POST /v1/friend/apply，按服务端 code 反馈结果。
// ============================================================
package com.uno.yhchat.ui.profile

import com.uno.yhchat.ui.common.UnoToast

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.FriendApplyRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * 资料主页的添加按钮。
 *
 * @param chatId 目标 ID（用户/群聊/机器人 ID）
 * @param chatType 1=用户 2=群聊 3=机器人
 * @param label 按钮文案，如「加好友」「加入群聊」「添加机器人」
 * @param remark 申请备注（可选，来自添加会话页）
 * @param onApplied 申请成功后回调（刷新通讯录/会话列表）
 * @param onBack 成功后返回
 * @param onSessionExpired Token 失效回调
 */
@Composable
fun FriendApplyButton(
    chatId: String,
    chatType: Int,
    label: String,
    icon: ImageVector = Icons.Default.PersonAdd,
    remark: String = "",
    onApplied: () -> Unit = {},
    onBack: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    modifier: Modifier = Modifier,
    shape: Shape = squircleShape(16.dp),
    height: androidx.compose.ui.unit.Dp = 52.dp
) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        if (error != null) {
            Text(
                text = error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        Button(
            onClick = {
                if (loading) return@Button
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                        if (token.isNullOrBlank()) throw SessionExpiredException()

                        val resp = ApiClient.apiService.applyFriend(
                            token,
                            FriendApplyRequest(chatId = chatId, chatType = chatType, remark = remark.trim())
                        )
                        if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                        val body = resp.body()
                        if (!resp.isSuccessful || body == null) {
                            error = "发送申请失败（HTTP ${resp.code()}）"
                            return@launch
                        }
                        when {
                            body.isSuccess -> {
                                UnoToast.show("已发送添加申请")
                                onApplied()
                                onBack()
                            }
                            body.code == -9 -> error = "您已添加过对方"
                            body.code == -1 -> error = "对象不存在，请检查 ID"
                            else -> error = body.msg.takeIf { it.isNotBlank() }
                                ?: "发送申请失败（code=${body.code}）"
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
            },
            enabled = !loading,
            shape = shape,
            modifier = Modifier.fillMaxWidth().heightIn(min = height),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            )
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.onPrimary
                )
            } else {
                Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(label)
            }
        }
    }
}
