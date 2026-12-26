// ============================================================
// Uno — GroupInfoScreen.kt
// 群聊详情/设置页：点顶栏「更多」进入，POST v1/group/info 加载。
// 视觉遵循项目 MD3e：语义色 + 分段圆角卡 + 纯色图标 + 克制留白。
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.lazy.items
import android.widget.Toast
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.ui.theme.pageBackgroundColor
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.ContactGroup
import com.uno.yhchat.data.model.InviteGroupRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.AddressBookListRequest
import com.uno.yhchat.proto.GroupInfoRequest
import com.uno.yhchat.proto.GroupInfoResponse
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    groupId: String,
    fallbackName: String = "",
    fallbackAvatar: String = "",
    fromAdd: Boolean = false,
    applyRemark: String = "",
    onApplied: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    onBack: () -> Unit,
    onExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var info by remember { mutableStateOf<GroupInfoResponse.GroupInfoData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showInviteSheet by remember { mutableStateOf(false) }

    LaunchedEffect(groupId) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val req = GroupInfoRequest.newBuilder().setGroupId(groupId).build()
                .toByteArray().toRequestBody("application/x-protobuf".toMediaType())
            val resp = ApiClient.apiService.getGroupInfo(token, req)
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val body = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
            val parsed = GroupInfoResponse.parseFrom(body)
            val code = parsed.header.codeValue
            if (code != 0 && code != 1) {
                throw IllegalStateException(parsed.header.message.takeIf { it.isNotBlank() } ?: "获取群聊信息失败")
            }
            info = parsed.data
        } catch (e: SessionExpiredException) {
            error = "登录已过期"
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val name = info?.name?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "群聊" }
    val avatar = info?.avatarUrl?.takeIf { it.isNotBlank() } ?: fallbackAvatar

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                    "群聊详情", fontSize = 17.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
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
                label = "group-info-state"
            ) { state ->
                when (state) {
                    0 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }
                    2 -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败", color = colors.error, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            androidx.compose.material3.FilledTonalButton(onClick = onBack) { Text("返回") }
                        }
                    }
                    else -> GroupInfoContent(
                        groupId = groupId,
                        name = name,
                        avatar = avatar,
                        info = info,
                        fromAdd = fromAdd,
                        applyRemark = applyRemark,
                        onApplied = onApplied,
                        onSessionExpired = onSessionExpired,
                        onBack = onBack,
                        onInvite = { showInviteSheet = true },
                        onExit = { showExitDialog = true }
                    )
                }
            }
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("退出群聊") },
            text = { Text("确定要退出「$name」吗？") },
            confirmButton = {
                TextButton(onClick = { showExitDialog = false; onExit() }) {
                    Text("退出", color = colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("取消") } },
            containerColor = colors.surfaceContainerHigh,
            shape = squircleShape(28.dp)
        )
    }

    if (showInviteSheet) {
        InviteGroupSheet(
            groupId = groupId,
            groupName = name,
            onDismiss = { showInviteSheet = false },
            onSessionExpired = onSessionExpired
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InviteGroupSheet(
    groupId: String,
    groupName: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var invitingId by remember { mutableStateOf<String?>(null) }
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var invitedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    fun loadContacts() {
        scope.launch {
            loading = true; error = null
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val body = AddressBookListRequest.newBuilder().build().toByteArray()
                    .toRequestBody("application/x-protobuf".toMediaType())
                val response = ApiClient.apiService.getAddressBookList(token, body)
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code()}")
                val bytes = response.body()?.bytes() ?: throw IllegalStateException("响应为空")
                val groups = ProtoDecoder.decodeAddressBook(bytes).getOrThrow()
                contacts = groups.flatMap { group ->
                    group.contacts.filter { it.chatType == 1 || it.chatType == 3 }
                }.distinctBy { it.chatType to it.chatId }
            } catch (e: SessionExpiredException) { onSessionExpired(); onDismiss() }
            catch (e: Exception) { error = e.message ?: "获取联系人失败" }
            finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { loadContacts() }
    val filtered = contacts.filter {
        query.isBlank() || it.name.contains(query, true) || it.chatId.contains(query, true)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState()) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.9f).navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("邀请进群", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    Text(groupName, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索好友或机器人") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)
            )
            Spacer(Modifier.height(10.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { CircularProgressIndicator() }
                error != null -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { Text(error.orEmpty(), color = colors.error, textAlign = TextAlign.Center) }
                filtered.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) { Text("没有可邀请的好友或机器人", color = colors.onSurfaceVariant) }
                else -> androidx.compose.foundation.lazy.LazyColumn(
                    Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { "${it.chatType}:${it.chatId}" }) { contact ->
                        val invited = contact.chatId in invitedIds
                        Row(
                            Modifier.fillMaxWidth().clip(squircleShape(18.dp))
                                .background(colors.surfaceContainerHigh.copy(alpha = 0.7f))
                                .clickable(enabled = !invited && invitingId == null) {
                                    invitingId = contact.chatId
                                    scope.launch {
                                        try {
                                            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                                            if (token.isNullOrBlank()) throw SessionExpiredException()
                                            val resp = ApiClient.apiService.inviteToGroup(token, InviteGroupRequest(contact.chatId, contact.chatType, groupId))
                                            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                                            if (!resp.isSuccessful || resp.body()?.isSuccess != true) throw IllegalStateException(resp.body()?.msg ?: "邀请失败")
                                            invitedIds = invitedIds + contact.chatId
                                            Toast.makeText(context, "已邀请${contact.name.ifBlank { contact.chatId }}", Toast.LENGTH_SHORT).show()
                                        } catch (e: SessionExpiredException) { onSessionExpired(); onDismiss() }
                                        catch (e: Exception) { Toast.makeText(context, e.message ?: "邀请失败", Toast.LENGTH_SHORT).show() }
                                        finally { invitingId = null }
                                    }
                                }
                                .padding(12.dp), verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteAvatar(url = contact.avatarUrl, size = 44.dp, contentDescription = contact.name)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(contact.name.ifBlank { contact.chatId }, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium)
                                Text(if (contact.chatType == 3) "机器人 · ${contact.chatId}" else "用户 · ${contact.chatId}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (invitingId == contact.chatId) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text(if (invited) "已邀请" else "邀请", color = if (invited) colors.onSurfaceVariant else colors.primary, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupInfoContent(
    groupId: String,
    name: String,
    avatar: String,
    info: GroupInfoResponse.GroupInfoData?,
    fromAdd: Boolean,
    applyRemark: String,
    onApplied: () -> Unit,
    onSessionExpired: () -> Unit,
    onBack: () -> Unit,
    onInvite: () -> Unit,
    onExit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current

    fun copy(value: String) { clipboard.setText(AnnotatedString(value)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 主卡：群头像 + 群名 + 群号
        Surface(
            shape = squircleShape(28.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), squircleShape(28.dp))
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(72.dp).clip(CircleShape).background(colors.secondaryContainer),
                    Alignment.Center
                ) {
                    if (avatar.isNotBlank()) {
                        RemoteAvatar(url = avatar, size = 72.dp, contentDescription = name)
                    } else {
                        Icon(Icons.Default.People, null, tint = colors.onSecondaryContainer,
                            modifier = Modifier.size(40.dp))
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text("群号: $groupId", style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 群信息分段卡
        val member = info?.member ?: 0
        val owner = info?.owner.orEmpty()
        val category = info?.categoryName.orEmpty()
        val groupCode = info?.groupCode.orEmpty()
        val noDisturb = info?.doNotDisturb == 1
        Column {
            InfoRow(Icons.Default.PersonAdd, "邀请进群", "邀请好友或机器人", true, false, onClick = onInvite)
            InfoRow(Icons.Default.People, "群成员", "$member 人", false, false)
            if (owner.isNotBlank()) {
                InfoRow(Icons.Default.Person, "群主", owner, false, false)
            }
            if (category.isNotBlank()) {
                InfoRow(Icons.Default.LocalOffer, "分类", category, false, false)
            }
            InfoRow(Icons.Default.NotificationsOff, "免打扰",
                if (noDisturb) "已开启" else "已关闭", false, false)
            InfoRow(Icons.Default.CopyAll, "群聊 ID", groupId, false, false,
                onClick = { copy(groupId) })
            if (groupCode.isNotBlank()) {
                InfoRow(Icons.Default.CopyAll, "群口令", groupCode, false, true,
                    onClick = { copy(groupCode) })
            } else {
                InfoRow(Icons.Default.Info, "我的群昵称",
                    info?.myGroupNickname?.takeIf { it.isNotBlank() } ?: "未设置", false, true)
            }
        }

        // 群简介
        val intro = info?.introduction?.takeIf { it.isNotBlank() }
        if (intro != null) {
            Text("群简介", style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp))
            Surface(
                shape = squircleShape(20.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(intro, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurface, modifier = Modifier.padding(16.dp))
            }
        }

        if (fromAdd) {
            FriendApplyButton(
                chatId = groupId,
                chatType = 2,
                label = "加入群聊",
                icon = Icons.Default.PersonAdd,
                remark = applyRemark,
                onApplied = onApplied,
                onBack = onBack,
                onSessionExpired = onSessionExpired
            )
        } else {
            androidx.compose.material3.OutlinedButton(
                onClick = onExit,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = squircleShape(16.dp),
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.error
                )
            ) {
                Icon(Icons.Default.ExitToApp, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("退出群聊")
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    isTop: Boolean,
    isBottom: Boolean,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = settingsSquircleShape(isTop = isTop, isBottom = isBottom)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurfaceVariant, modifier = Modifier.width(88.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge,
            color = colors.onSurface, modifier = Modifier.weight(1f),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
