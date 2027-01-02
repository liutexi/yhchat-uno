// ============================================================
// Uno — GroupInfoScreen.kt
// 群聊详情/设置页：点顶栏「更多」进入，POST v1/group/info 加载。
// 视觉与个人名片统一为 MD3e：滚动联动顶栏 + 大圆角分组卡 + 真实字段优先；
// 半屏弹层使用 Mochi 列表 / 输入框组件，对话框使用 Mochi 确认弹窗。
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.GroupTagData
import com.uno.yhchat.data.model.GroupTagListRequest
import com.uno.yhchat.data.model.InviteGroupRequest
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.AddressBookListRequest
import com.uno.yhchat.proto.GroupBotListRequest
import com.uno.yhchat.proto.GroupBotListResponse
import com.uno.yhchat.proto.GroupInfoRequest
import com.uno.yhchat.proto.GroupInfoResponse
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.GlassPageScaffold
import com.uno.yhchat.ui.common.LinkifiedText
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.ScrollMotionBackButton
import com.uno.yhchat.ui.common.ScrollMotionScaffold
import com.uno.yhchat.ui.common.UnoConfirmDialog
import com.uno.yhchat.ui.common.UnoMochiSheet
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.rememberPageScrollState
import com.uno.yhchat.ui.common.settingsSquircleShape
import com.uno.yhchat.ui.common.squircleShape
import com.uno.yhchat.ui.common.unoMochiListColors
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow

private val GroupCardRadius = 28.dp
private val GroupActionRadius = 28.dp

@Composable
fun GroupInfoScreen(
    groupId: String,
    fallbackName: String = "",
    fallbackAvatar: String = "",
    fromAdd: Boolean = false,
    applyRemark: String = "",
    onApplied: () -> Unit = {},
    onSessionExpired: () -> Unit = {},
    onOpenProfile: (userId: String, name: String, avatarUrl: String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit,
    onExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var info by remember { mutableStateOf<GroupInfoResponse.GroupInfoData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showMembersSheet by remember { mutableStateOf(false) }
    var showInviteSheet by remember { mutableStateOf(false) }
    var showBotsSheet by remember { mutableStateOf(false) }
    var showTagsSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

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

    if (loading || error != null) {
        GlassPageScaffold(title = "群聊详情", onBack = onBack, modifier = modifier) {
            AnimatedContent(
                modifier = Modifier.fillMaxSize(),
                targetState = if (loading) 0 else 2,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "group-info-state"
            ) { state ->
                if (state == 0) {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        AppLoadingIndicator(color = colors.primary, modifier = Modifier.size(32.dp))
                    }
                } else {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(error ?: "加载失败", color = colors.error, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            MochiButton(
                                onClick = onBack,
                                style = MochiButtonStyle.Tonal
                            ) { Text("返回") }
                        }
                    }
                }
            }
        }
    } else {
        GroupInfoContent(
            groupId = groupId,
            name = name,
            avatar = avatar,
            info = info,
            fromAdd = fromAdd,
            applyRemark = applyRemark,
            onApplied = onApplied,
            onSessionExpired = onSessionExpired,
            onBack = onBack,
            onOpenMembers = { showMembersSheet = true },
            onInvite = { showInviteSheet = true },
            onOpenBots = { showBotsSheet = true },
            onOpenTags = { showTagsSheet = true },
            onShare = { showShareSheet = true },
            onExit = { showExitDialog = true },
            modifier = modifier
        )
    }

    UnoConfirmDialog(
        visible = showExitDialog,
        onDismiss = { showExitDialog = false },
        title = "退出群聊",
        message = "确定要退出「$name」吗？",
        confirmLabel = "退出",
        onConfirm = onExit,
        destructive = true
    )

    InviteGroupSheet(
        visible = showInviteSheet,
        groupId = groupId,
        groupName = name,
        onDismiss = { showInviteSheet = false },
        onSessionExpired = onSessionExpired
    )
    GroupBotsSheet(
        visible = showBotsSheet,
        groupId = groupId,
        onDismiss = { showBotsSheet = false },
        onSessionExpired = onSessionExpired
    )
    GroupTagsSheet(
        visible = showTagsSheet,
        groupId = groupId,
        onDismiss = { showTagsSheet = false },
        onSessionExpired = onSessionExpired
    )
    GroupShareSheet(
        visible = showShareSheet,
        groupId = groupId,
        groupName = name,
        avatarUrl = avatar,
        onDismiss = { showShareSheet = false },
        onSessionExpired = onSessionExpired
    )
    GroupMembersSheet(
        visible = showMembersSheet,
        groupId = groupId,
        groupName = name,
        memberCount = info?.member ?: 0L,
        onOpenProfile = onOpenProfile,
        onInvite = { showInviteSheet = true },
        onDismiss = { showMembersSheet = false },
        onSessionExpired = onSessionExpired
    )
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
    onOpenMembers: () -> Unit,
    onInvite: () -> Unit,
    onOpenBots: () -> Unit,
    onOpenTags: () -> Unit,
    onShare: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val headerThreshold = with(density) { 128.dp.toPx() }
    val headerGone by remember { derivedStateOf { scrollState.value > headerThreshold } }
    val page = rememberPageScrollState()
    val displayName = name.ifBlank { "群聊" }

    fun copy(value: String) {
        clipboard.setText(AnnotatedString(value))
        UnoToast.show("已复制")
    }

    val member = info?.member ?: 0L
    val owner = info?.owner.orEmpty()
    val category = info?.categoryName.orEmpty()
    val groupCode = info?.groupCode.orEmpty()
    val noDisturb = info?.doNotDisturb == 1
    val myNickname = info?.myGroupNickname?.takeIf { it.isNotBlank() }
    val intro = info?.introduction?.trim()?.takeIf { it.isNotBlank() }

    ScrollMotionScaffold(
        scrollState = scrollState,
        page = page,
        modifier = modifier,
        barHiddenEnabled = { headerGone },
        bar = {
            ScrollMotionBackButton(onBack)
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
                .padding(top = 64.dp, bottom = 24.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 主视觉卡：头像 + 群名 + 可复制群号 + 简介，全在一张卡里
            val cardShape = squircleShape(GroupCardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), cardShape)
                    .clip(cardShape)
                    .background(colors.surfaceContainerLow)
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHighest),
                        contentAlignment = Alignment.Center
                    ) {
                        if (avatar.isNotBlank()) {
                            RemoteAvatar(url = avatar, size = 76.dp, contentDescription = displayName)
                        } else {
                            Icon(
                                Icons.Default.People,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .clip(squircleShape(8.dp))
                                .clickable { copy(groupId) }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "群号 $groupId",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "复制群号",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (category.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .align(Alignment.Top)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainerHigh)
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "分享群聊",
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                if (intro != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(top = 18.dp),
                        thickness = 0.5.dp,
                        color = colors.outlineVariant.copy(alpha = 0.5f)
                    )
                    LinkifiedText(
                        text = intro,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 14.dp)
                    )
                }
            }

            // 快捷操作：三张等高卡片，点击进对应 Mochi 半屏弹层
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GroupQuickAction(
                    icon = Icons.Default.PersonAdd,
                    label = "邀请好友",
                    onClick = onInvite,
                    modifier = Modifier.weight(1f)
                )
                GroupQuickAction(
                    icon = Icons.Default.SmartToy,
                    label = "群机器人",
                    onClick = onOpenBots,
                    modifier = Modifier.weight(1f)
                )
                GroupQuickAction(
                    icon = Icons.Default.Label,
                    label = "群标签",
                    onClick = onOpenTags,
                    modifier = Modifier.weight(1f)
                )
            }

            // 群信息：一整组拼接卡，无装饰图标列，只展示真实字段
            val infoRows = buildList {
                if (member > 0L) {
                    add(
                        GroupInfoField(
                            label = "群成员",
                            value = "${member} 人",
                            copyValue = null,
                            onClick = onOpenMembers,
                            showArrow = true
                        )
                    )
                }
                if (owner.isNotBlank()) add(GroupInfoField("群主", owner, owner))
                if (myNickname != null) add(GroupInfoField("我的群昵称", myNickname, null))
                if (category.isNotBlank()) add(GroupInfoField("分类", category, null))
                add(GroupInfoField("群聊 ID", groupId, groupId))
                if (groupCode.isNotBlank()) add(GroupInfoField("群口令", groupCode, groupCode))
                add(GroupInfoField("免打扰", if (noDisturb) "已开启" else "已关闭", null))
            }
            val groupShape = settingsSquircleShape(isTop = true, isBottom = true, corner = GroupCardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, colors.outlineVariant.copy(alpha = 0.5f), groupShape)
                    .clip(groupShape)
                    .background(colors.surfaceContainerLow)
            ) {
                infoRows.forEachIndexed { index, field ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 18.dp),
                            thickness = 0.5.dp,
                            color = colors.outlineVariant.copy(alpha = 0.5f)
                        )
                    }
                    GroupInfoRow(
                        label = field.label,
                        value = field.value,
                        onClick = field.copyValue?.let { v -> { copy(v) } } ?: field.onClick,
                        showArrow = field.showArrow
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
                    onSessionExpired = onSessionExpired,
                    shape = squircleShape(GroupActionRadius),
                    height = 56.dp
                )
            } else {
                androidx.compose.material3.OutlinedButton(
                    onClick = onExit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .border(1.dp, colors.error.copy(alpha = 0.55f), squircleShape(GroupActionRadius)),
                    shape = squircleShape(GroupActionRadius),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.error)
                ) {
                    Icon(Icons.Default.ExitToApp, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("退出群聊")
                }
            }
        }
    }
}

private data class GroupInfoField(
    val label: String,
    val value: String,
    val copyValue: String?,
    val onClick: (() -> Unit)? = null,
    val showArrow: Boolean = false
)

@Composable
private fun GroupQuickAction(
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
            .background(colors.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun GroupInfoRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    showArrow: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.4f)
        )
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = if (showArrow) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Default.ContentCopy,
                contentDescription = if (showArrow) "查看" else "复制",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(if (showArrow) 18.dp else 15.dp)
            )
        }
    }
}

@Composable
private fun InviteGroupSheet(
    visible: Boolean,
    groupId: String,
    groupName: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val listColors = unoMochiListColors()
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
    UnoMochiSheet(visible = visible, onDismiss = onDismiss, initialDetent = MochiSheetDetent.Medium) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.9f).navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            GroupSheetHeader(title = "邀请进群", subtitle = groupName, onDismiss = onDismiss)
            MochiTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = "搜索好友或机器人",
                leading = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                colors = fieldColors
            )
            Spacer(Modifier.height(10.dp))
            when {
                loading -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
                error != null -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
                    Text(error.orEmpty(), color = colors.error, textAlign = TextAlign.Center)
                }
                filtered.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), Alignment.Center) {
                    Text("没有可邀请的好友或机器人", color = colors.onSurfaceVariant)
                }
                else -> LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(filtered, key = { "${it.chatType}:${it.chatId}" }) { contact ->
                        val invited = contact.chatId in invitedIds
                        MochiListRow(
                            title = contact.name.ifBlank { contact.chatId },
                            subtitle = if (contact.chatType == 3) "机器人 · ${contact.chatId}" else "用户 · ${contact.chatId}",
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leadingSize = 44.dp,
                            leading = {
                                RemoteAvatar(url = contact.avatarUrl, size = 44.dp, contentDescription = contact.name)
                            },
                            trailing = {
                                if (invitingId == contact.chatId) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.primary)
                                } else {
                                    Text(
                                        text = if (invited) "已邀请" else "邀请",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (invited) colors.onSurfaceVariant else colors.primary
                                    )
                                }
                            },
                            enabled = !invited && invitingId == null,
                            onClick = {
                                invitingId = contact.chatId
                                scope.launch {
                                    try {
                                        val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                                        if (token.isNullOrBlank()) throw SessionExpiredException()
                                        val resp = ApiClient.apiService.inviteToGroup(
                                            token, InviteGroupRequest(contact.chatId, contact.chatType, groupId)
                                        )
                                        if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
                                        if (!resp.isSuccessful || resp.body()?.isSuccess != true) {
                                            throw IllegalStateException(resp.body()?.msg ?: "邀请失败")
                                        }
                                        invitedIds = invitedIds + contact.chatId
                                        UnoToast.show("已邀请${contact.name.ifBlank { contact.chatId }}")
                                    } catch (e: SessionExpiredException) { onSessionExpired(); onDismiss() }
                                    catch (e: Exception) { UnoToast.show(e.message ?: "邀请失败") }
                                    finally { invitingId = null }
                                }
                            },
                            colors = listColors
                        )
                    }
                }
            }
        }
    }
}

/** 群机器人列表弹层：POST /v1/group/bot-list (protobuf) */
@Composable
private fun GroupBotsSheet(
    visible: Boolean,
    groupId: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val listColors = unoMochiListColors()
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

    UnoMochiSheet(
        visible = visible,
        onDismiss = onDismiss,
        initialDetent = MochiSheetDetent.Large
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
                ) { CircularProgressIndicator(color = colors.primary) }

                error != null -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.error, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }

                bots.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { Text("群内暂无机器人", color = colors.onSurfaceVariant) }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                ) {
                    items(bots, key = { it.botId }) { bot ->
                        MochiListRow(
                            title = bot.name.ifBlank { bot.botId.ifBlank { "机器人" } },
                            subtitle = buildString {
                                append("机器人 · ${bot.botId}")
                                if (bot.isStop == 1) append(" · 已停用")
                                if (bot.introduction.isNotBlank()) append("\n${bot.introduction}")
                            },
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leadingSize = 46.dp,
                            leading = {
                                RemoteAvatar(
                                    url = bot.avatarUrl,
                                    size = 46.dp,
                                    contentDescription = bot.name.takeIf { it.isNotBlank() }
                                )
                            },
                            onClick = {
                                if (bot.botId.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(bot.botId))
                                    UnoToast.show("已复制机器人 ID")
                                }
                            },
                            colors = listColors
                        )
                    }
                }
            }
        }
    }
}

/** 群标签列表弹层：POST /v1/group-tag/list (JSON) */
@Composable
private fun GroupTagsSheet(
    visible: Boolean,
    groupId: String,
    onDismiss: () -> Unit,
    onSessionExpired: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val listColors = unoMochiListColors()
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

    UnoMochiSheet(
        visible = visible,
        onDismiss = onDismiss,
        initialDetent = MochiSheetDetent.Large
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
                ) { CircularProgressIndicator(color = colors.primary) }

                error != null -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.error, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { reloadKey++ }) { Text("重试") }
                    }
                }

                tags.isEmpty() -> Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { Text("暂无群标签", color = colors.onSurfaceVariant) }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                ) {
                    items(tags, key = { "${it.id}:${it.tag}" }) { tag ->
                        val tagColor = runCatching {
                            Color(android.graphics.Color.parseColor(tag.color))
                        }.getOrNull() ?: colors.primary
                        MochiListRow(
                            title = tag.tag.ifBlank { "标签" },
                            subtitle = tag.desc.ifBlank { null },
                            leading = {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(tagColor)
                                )
                            },
                            value = if (tag.id > 0L) "ID ${tag.id}" else null,
                            colors = listColors
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun GroupSheetHeader(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        MochiButton(onClick = onDismiss, style = MochiButtonStyle.Text) {
            Text("关闭")
        }
    }
}
