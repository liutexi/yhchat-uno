package com.uno.yhchat.ui.share

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.unoMochiShareSheetColors
import com.uno.yhchat.ui.theme.LocalUnoMochiScheme
import com.uno.yhchat.ui.theme.unoMochiColorScheme
import com.uno.yhchat.ui.theme.unoThemeController
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiShareAction
import ui.feice.mochi.basic.MochiShareContact
import ui.feice.mochi.basic.MochiSharePreview
import ui.feice.mochi.basic.MochiShareSheet
import ui.feice.mochi.basic.MochiShareSheetDefaults
import ui.feice.mochi.basic.MochiShareTarget
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.theme.MochiHostTheme
import ui.feice.mochi.theme.defaultMotionScheme
import ui.feice.mochi.theme.defaultShapes
import ui.feice.mochi.theme.defaultTextStyles

private const val MAX_QUICK_CONTACTS = 12

/**
 * Uno 的分享面板：基于 mochi 的 MochiShareSheet，半屏可拉全屏。
 * 第一排是近期联系人（点击即发送），下方是「发送至多个会话 / 复制 / 系统分享」等操作，
 * 并支持 mochi 的「编辑操作…」收藏与排序（持久化在设置里）。
 */
@Composable
fun UnoMochiShareSheet(
    visible: Boolean,
    payload: SharePayload?,
    onDismiss: () -> Unit,
    onOpenMultiSelect: () -> Unit,
    onDone: () -> Unit,
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberMochiSheetState(
        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
        initial = MochiSheetDetent.Large
    )
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnOpenMultiSelect by rememberUpdatedState(onOpenMultiSelect)
    val currentOnDone by rememberUpdatedState(onDone)
    val currentOnSessionExpired by rememberUpdatedState(onSessionExpired)

    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    var sending by remember { mutableStateOf(false) }
    var suppressDismiss by remember { mutableStateOf(false) }

    val savedOrder by UnoApplication.instance.settingsDataStore.shareActionOrderFlow
        .collectAsState(initial = "")

    LaunchedEffect(visible) {
        if (visible) {
            suppressDismiss = false
            sheetState.show()
            var opened = false
            snapshotFlow { sheetState.isVisible }.collect { shown ->
                if (shown) opened = true
                else if (opened) {
                    if (!suppressDismiss) currentOnDismiss()
                    cancel()
                }
            }
        } else {
            sheetState.hide()
        }
    }

    LaunchedEffect(visible, payload) {
        if (!visible || payload == null) return@LaunchedEffect
        try {
            contacts = loadShareContacts()
        } catch (e: SessionExpiredException) {
            currentOnSessionExpired()
        } catch (_: Exception) {
            contacts = emptyList()
        }
    }

    fun sendTo(contact: Contact) {
        val current = payload ?: return
        if (sending) return
        sending = true
        scope.launch {
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                    ?: throw SessionExpiredException()
                val result = sendSharePayload(context, token, contact, current)
                if (result.isSuccess) {
                    UnoToast.show("已发送给 ${contact.name.ifBlank { contact.chatId }}")
                    sheetState.hide()
                    currentOnDone()
                } else {
                    val e = result.exceptionOrNull()
                    if (e is SessionExpiredException) currentOnSessionExpired()
                    else UnoToast.show("发送失败：${e?.message ?: "未知错误"}")
                }
            } catch (e: SessionExpiredException) {
                currentOnSessionExpired()
            } catch (e: Exception) {
                UnoToast.show("发送失败：${e.message ?: "未知错误"}")
            } finally {
                sending = false
            }
        }
    }

    fun openMultiSelect() {
        suppressDismiss = true
        sheetState.hide()
        scope.launch {
            delay(300)
            currentOnOpenMultiSelect()
        }
    }

    fun copyContent() {
        val current = payload ?: return
        val text = when (current) {
            is SharePayload.Post -> "https://www.yhchat.com/c/p/${current.post.id}"
            is SharePayload.Text -> current.text
            is SharePayload.Files -> current.items.joinToString("\n") { it.fileName }
        }
        if (text.isBlank()) return
        clipboard.setText(AnnotatedString(text))
        UnoToast.show("已复制")
    }

    fun shareToSystem() {
        val current = payload ?: return
        scope.launch {
            try {
                systemSharePayload(context, current)
            } catch (e: Exception) {
                UnoToast.show("分享失败：${e.message ?: "未知错误"}")
            }
        }
    }

    val currentSendTo by rememberUpdatedState(::sendTo)
    val currentOpenMultiSelect by rememberUpdatedState(::openMultiSelect)
    val currentCopyContent by rememberUpdatedState(::copyContent)
    val currentShareToSystem by rememberUpdatedState(::shareToSystem)

    val preview = remember(payload) { buildSharePreview(payload) }
    val quickContacts: ImmutableList<MochiShareContact> = remember(contacts) {
        contacts.take(MAX_QUICK_CONTACTS).map { contact ->
            MochiShareContact(
                id = "${contact.chatType}:${contact.chatId}",
                name = contact.name.ifBlank { contact.chatId },
                channelLabel = channelLabel(contact.chatType),
                avatar = {
                    RemoteAvatar(
                        url = contact.avatarUrl,
                        size = MochiShareSheetDefaults.ContactAvatarSize,
                        contentDescription = contact.name
                    )
                },
                onClick = { currentSendTo(contact) }
            )
        }.toImmutableList()
    }
    val targets: ImmutableList<MochiShareTarget> = remember(payload) {
        persistentTargets(
            onMultiSelect = { currentOpenMultiSelect() },
            onSystemShare = { currentShareToSystem() }
        )
    }
    val baseActions = remember(payload) {
        buildShareBaseActions(
            payload = payload,
            onMultiSelect = { currentOpenMultiSelect() },
            onCopy = { currentCopyContent() },
            onSystemShare = { currentShareToSystem() }
        )
    }
    val pinnedIds = remember(savedOrder) {
        savedOrder.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }
    val actions = remember(baseActions, pinnedIds) {
        val byId = baseActions.associateBy { it.id }
        val pinned = pinnedIds.mapNotNull { byId[it] }.map { it.copy(pinned = true) }
        val rest = baseActions.filter { it.id !in pinnedIds }
        (pinned + rest).toImmutableList()
    }

    // MochiShareSheet 的浮层走 InWindowOverlay，独立窗口可能丢失 Uno 根节点的
    // LocalMochiColorScheme 而回退到库内置的浅色默认配色（深色下出现白卡片和白关闭按钮）。
    // 这里显式把 Uno 当前生效的 Mochi 配色重新提供一遍。
    val unoScheme = LocalUnoMochiScheme.current
    val fallbackDark = when (com.uno.yhchat.data.local.SettingsDataStore.cachedThemeMode) {
        com.uno.yhchat.ui.theme.ThemeMode.LIGHT -> false
        com.uno.yhchat.ui.theme.ThemeMode.SYSTEM ->
            androidx.compose.foundation.isSystemInDarkTheme()
        else -> true
    }
    val fallbackScheme = unoMochiColorScheme(
        controller = unoThemeController(),
        dark = fallbackDark
    )
    val effectiveScheme = unoScheme ?: fallbackScheme
    MochiHostTheme(
        colors = effectiveScheme,
        textStyles = defaultTextStyles(),
        shapes = defaultShapes(),
        motionScheme = defaultMotionScheme(),
        contentColor = MaterialTheme.colorScheme.onSurface,
        textStyle = MaterialTheme.typography.bodyLarge
    ) {
        MochiShareSheet(
            state = sheetState,
            preview = preview,
            modifier = modifier,
            contacts = quickContacts,
            targets = targets,
            actions = actions,
            onActionsOrderChange = { updated ->
                val order = updated.filter { it.pinned }.joinToString(",") { it.id }
                scope.launch {
                    UnoApplication.instance.settingsDataStore.setShareActionOrder(order)
                }
            },
            dismissOnSelect = false,
            colors = unoMochiShareSheetColors()
        )
    }
}

private fun persistentTargets(
    onMultiSelect: () -> Unit,
    onSystemShare: () -> Unit
): ImmutableList<MochiShareTarget> = listOf(
    MochiShareTarget(
        id = "multi",
        label = "多选会话",
        icon = {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        },
        onClick = onMultiSelect
    ),
    MochiShareTarget(
        id = "system",
        label = "系统分享",
        icon = {
            Icon(
                Icons.Default.Share,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp)
            )
        },
        onClick = onSystemShare
    )
).toImmutableList()

private fun buildShareBaseActions(
    payload: SharePayload?,
    onMultiSelect: () -> Unit,
    onCopy: () -> Unit,
    onSystemShare: () -> Unit
): List<MochiShareAction> {
    val copyLabel = when (payload) {
        is SharePayload.Post -> "复制文章链接"
        is SharePayload.Files -> "复制文件名称"
        else -> "复制文本"
    }
    return listOf(
        MochiShareAction(
            id = "multi",
            label = "发送至多个会话",
            subtitle = "最多可选择 10 个好友、群聊或机器人",
            group = 0,
            icon = { tint -> ShareActionIcon(Icons.AutoMirrored.Filled.Send, tint) },
            onClick = onMultiSelect
        ),
        MochiShareAction(
            id = "copy",
            label = copyLabel,
            subtitle = sharePreview(payload).second,
            group = 0,
            icon = { tint -> ShareActionIcon(Icons.Default.ContentCopy, tint) },
            onClick = onCopy
        ),
        MochiShareAction(
            id = "system",
            label = "系统分享",
            subtitle = "通过其他应用分享",
            group = 1,
            icon = { tint -> ShareActionIcon(Icons.Default.Share, tint) },
            onClick = onSystemShare
        )
    )
}

@Composable
private fun ShareActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
}

private fun buildSharePreview(payload: SharePayload?): MochiSharePreview {
    val (title, subtitle) = sharePreview(payload)
    val thumb: @Composable () -> Unit = {
        // 文章用主题色提亮图标，其余保持中性色
        val (vector, tint) = when (payload) {
            is SharePayload.Post ->
                Icons.Default.Description to MaterialTheme.colorScheme.primary
            is SharePayload.Files ->
                Icons.Default.Folder to MaterialTheme.colorScheme.onSurfaceVariant
            else ->
                Icons.Default.TextFields to MaterialTheme.colorScheme.onSurfaceVariant
        }
        Icon(
            vector,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
    return MochiSharePreview(
        title = title,
        subtitle = subtitle,
        thumbnail = thumb
    )
}

private fun sharePreview(payload: SharePayload?): Pair<String, String?> = when (payload) {
    null -> "分享" to null
    is SharePayload.Post -> {
        val post = payload.post
        val summary = post.content
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("!?\\[([^]]*)]\\([^)]*\\)"), "$1")
            .replace(Regex("[#>*`_~\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(80)
        (post.title.ifBlank { "云湖文章" }) to summary.ifBlank { "https://www.yhchat.com/c/p/${post.id}" }
    }
    is SharePayload.Text -> {
        val text = payload.text.trim().replace('\n', ' ')
        "分享文本" to text.take(80).ifBlank { null }
    }
    is SharePayload.Files -> {
        val items = payload.items
        val title = if (items.size == 1) {
            items.first().fileName.ifBlank { "文件" }
        } else {
            "${items.size} 个文件"
        }
        val total = items.sumOf { it.size }
        val subtitle = if (total > 0) formatShareSize(total) else items.firstOrNull()?.mimeType
        title to subtitle
    }
}

private fun formatShareSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 * 1024 -> "%.1f GB".format(bytes / (1024.0 * 1024 * 1024))
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

private fun channelLabel(chatType: Int): String = when (chatType) {
    2 -> "群聊"
    3 -> "机器人"
    else -> "好友"
}
