// ============================================================
// Uno — GroupInfoScreen.kt
// 群聊详情/设置页：点顶栏「更多」进入，POST v1/group/info 加载。
// 视觉遵循项目 MD3e：语义色 + 分段圆角卡 + 纯色图标 + 克制留白。
// ============================================================
package com.uno.yhchat.ui.profile

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Label
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.uno.yhchat.data.model.GroupTagData
import com.uno.yhchat.data.model.GroupTagListRequest
import com.uno.yhchat.proto.GroupBotListRequest
import com.uno.yhchat.proto.GroupBotListResponse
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
    var showBotsSheet by remember { mutableStateOf(false) }
    var showTagsSheet by remember { mutableStateOf(false) }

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
                        onOpenBots = { showBotsSheet = true },
                        onOpenTags = { showTagsSheet = true },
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
    if (showBotsSheet) {
        GroupBotsSheet(
            groupId = groupId,
            onDismiss = { showBotsSheet = false },
            onSessionExpired = onSessionExpired
        )
    }
    if (showTagsSheet) {
        GroupTagsSheet(
            groupId = groupId,
            onDismiss = { showTagsSheet = false },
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

@OptIn(ExperimentalLayoutApi::class)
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
    onOpenBots: () -> Unit,
    onOpenTags: () -> Unit,
    onExit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current

    fun copy(value: String) {
        clipboard.setText(AnnotatedString(value))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    val member = info?.member ?: 0L
    val owner = info?.owner.orEmpty()
    val category = info?.categoryName.orEmpty()
    val groupCode = info?.groupCode.orEmpty()
    val noDisturb = info?.doNotDisturb == 1
    val myNickname = info?.myGroupNickname?.takeIf { it.isNotBlank() }
    val intro = info?.introduction?.takeIf { it.isNotBlank() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 主视觉区：渐变底 + 头像 + 群名 + 信息胶囊
        val heroShape = squircleShape(30.dp)
        Surface(
            shape = heroShape,
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), heroShape)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.24f),
                                colors.tertiary.copy(alpha = 0.12f),
                                colors.surfaceContainerLow
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                            .border(2.dp, colors.primary.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatar.isNotBlank()) {
                            RemoteAvatar(url = avatar, size = 84.dp, contentDescription = name)
                        } else {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = name,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colors.surfaceContainerHigh.copy(alpha = 0.78f)
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable { copy(groupId) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "群号 $groupId",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.CopyAll,
                                contentDescription = "复制群号",
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HeroInfoPill(Icons.Default.People, "群成员 $member 人")
                        if (category.isNotBlank()) HeroInfoPill(Icons.Default.LocalOffer, category)
                        if (groupCode.isNotBlank()) HeroInfoPill(Icons.Default.CopyAll, "群口令 $groupCode")
                        HeroInfoPill(
                            Icons.Default.NotificationsOff,
                            if (noDisturb) "已开启免打扰" else "未开启免打扰"
                        )
                    }
                }
            }
        }

        // 快捷功能区
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionTile(
                icon = Icons.Default.PersonAdd,
                label = "邀请好友",
                onClick = onInvite,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Default.SmartToy,
                label = "群机器人",
                onClick = onOpenBots,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Default.Label,
                label = "群标签",
                onClick = onOpenTags,
                modifier = Modifier.weight(1f)
            )
        }

        // 群信息列表
        SectionLabel("群信息")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoRow(Icons.Default.People, "群成员", "${member} 人")
            if (owner.isNotBlank()) {
                InfoRow(Icons.Default.Person, "群主", owner, onClick = { copy(owner) })
            }
            InfoRow(Icons.Default.Info, "我的群昵称", myNickname ?: "未设置")
            if (category.isNotBlank()) {
                InfoRow(Icons.Default.LocalOffer, "分类", category)
            }
            InfoRow(Icons.Default.CopyAll, "群聊 ID", groupId, onClick = { copy(groupId) })
            if (groupCode.isNotBlank()) {
                InfoRow(Icons.Default.CopyAll, "群口令", groupCode, onClick = { copy(groupCode) })
            }
            InfoRow(
                Icons.Default.NotificationsOff,
                "免打扰",
                if (noDisturb) "已开启" else "已关闭"
            )
        }

        // 群简介
        if (intro != null) {
            SectionLabel("群简介")
            val introShape = squircleShape(22.dp)
            Surface(
                shape = introShape,
                color = colors.surfaceContainerHigh.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), introShape)
            ) {
                Text(
                    text = intro,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    color = colors.onSurface,
                    modifier = Modifier.padding(16.dp)
                )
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
                shape = squircleShape(18.dp),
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
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun HeroInfoPill(icon: ImageVector, text: String) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = colors.surfaceContainerHigh.copy(alpha = 0.72f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerHigh.copy(alpha = 0.85f))
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurface
        )
    }
}

@Composable
private fun InfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerHigh.copy(alpha = 0.85f))
            .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.width(78.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = colors.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}


/** 群机器人列表弹层：POST /v1/group/bot-list (protobuf) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupBotsSheet(
    groupId: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboard = LocalClipboardManager.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var bots by remember { mutableStateOf<List<GroupBotListResponse.Bot>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val body = GroupBotListRequest.newBuilder()
                .setGroupId(groupId)
                .build()
                .toByteArray()
                .toRequestBody("application/x-protobuf".toMediaType())
            val resp = ApiClient.apiService.getGroupBots(token, body)
            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val bytes = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
            val parsed = GroupBotListResponse.parseFrom(bytes)
            if (parsed.status.codeValue != 1) {
                throw IllegalStateException(
                    parsed.status.message.takeIf { it.isNotBlank() } ?: "获取群机器人失败"
                )
            }
            bots = parsed.botList
        } catch (e: SessionExpiredException) {
            onSessionExpired()
            onDismiss()
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            GroupSheetHeader(
                title = "群机器人",
                subtitle = "共 ${bots.size} 个机器人",
                onDismiss = onDismiss
            )
            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                error != null -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }

                bots.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("群内暂无机器人", color = colors.onSurfaceVariant)
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                ) {
                    items(bots, key = { it.botId }) { bot ->
                        val shape = squircleShape(18.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colors.surfaceContainerHigh.copy(alpha = 0.8f))
                                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
                                .clickable {
                                    if (bot.botId.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(bot.botId))
                                        Toast.makeText(context, "已复制机器人 ID", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RemoteAvatar(
                                url = bot.avatarUrl,
                                size = 46.dp,
                                contentDescription = bot.name.takeIf { it.isNotBlank() }
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = bot.name.ifBlank { bot.botId.ifBlank { "机器人" } },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (bot.isStop == 1) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "已停用",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.error
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "机器人 · ${bot.botId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (bot.introduction.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = bot.introduction,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 群标签列表弹层：POST /v1/group-tag/list (JSON) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupTagsSheet(
    groupId: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tags by remember { mutableStateOf<List<GroupTagData>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val resp = ApiClient.apiService.getGroupTags(
                token,
                GroupTagListRequest(groupId = groupId)
            )
            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val body = resp.body() ?: throw IllegalStateException("响应为空")
            if (!body.isSuccess) {
                throw IllegalStateException(body.msg.takeIf { it.isNotBlank() } ?: "获取群标签失败")
            }
            tags = body.data?.list.orEmpty().sortedBy { it.sort }
        } catch (e: SessionExpiredException) {
            onSessionExpired()
            onDismiss()
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            GroupSheetHeader(
                title = "群标签",
                subtitle = "共 ${tags.size} 个标签",
                onDismiss = onDismiss
            )
            when {
                loading -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                error != null -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = error.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }

                tags.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("暂无群标签", color = colors.onSurfaceVariant)
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                ) {
                    items(tags, key = { "${it.id}:${it.tag}" }) { tag ->
                        val shape = squircleShape(18.dp)
                        val tagColor = runCatching {
                            Color(android.graphics.Color.parseColor(tag.color))
                        }.getOrNull() ?: colors.primary
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colors.surfaceContainerHigh.copy(alpha = 0.8f))
                                .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.45f), shape)
                                .padding(14.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = tagColor.copy(alpha = 0.20f)
                                ) {
                                    Text(
                                        text = tag.tag.ifBlank { "标签" },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (tag.id > 0L) {
                                    Text(
                                        text = "ID ${tag.id}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            if (tag.desc.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = tag.desc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupSheetHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        TextButton(onClick = onDismiss) { Text("关闭") }
    }
}
