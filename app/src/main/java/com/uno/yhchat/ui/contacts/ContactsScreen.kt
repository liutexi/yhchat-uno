// ============================================================
// Uno — ContactsScreen.kt
// 通讯录界面：搜索框 + 下拉刷新 + 可折叠分组 + 联系人行。
// 视觉风格与会话列表 / 设置页统一（morph 加载动画、卡片圆角）。
// ============================================================
package com.uno.yhchat.ui.contacts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.MorphLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(
    onSessionExpired: () -> Unit = {},
    onOpenChat: (Conversation) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ContactsViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: ContactsViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    // 搜索结果随 groups / query 变化重算
    val groups = remember(state.groups, state.query) { viewModel.filteredGroups() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        // 标题
        Text(
            text = "通讯录",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )

        // 搜索框
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            placeholder = { Text("搜索好友 / 群聊 / 机器人") },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(24.dp)
        )

        val pullState = rememberPullToRefreshState()
        val refreshing = state.isLoading && state.groups.isNotEmpty()
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                PullToRefreshDefaults.IndicatorBox(
                    state = pullState,
                    isRefreshing = refreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                    shape = RoundedCornerShape(16.dp),
                    containerColor = colors.surfaceContainerHigh
                ) {
                    MorphLoadingIndicator(
                        modifier = Modifier.size(28.dp),
                        color = colors.primary
                    )
                }
            }
        ) {
            when {
                // 首次加载：中央 morph 动画
                state.isLoading && state.groups.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        MorphLoadingIndicator(
                            modifier = Modifier.size(44.dp),
                            color = colors.primary
                        )
                    }
                }

                // 错误且无数据：提示 + 重试
                state.error != null && state.groups.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.error ?: "加载失败",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.error
                            )
                            Spacer(Modifier.height(12.dp))
                            TextButton(onClick = viewModel::refresh) {
                                Text("重试")
                            }
                        }
                    }
                }

                // 搜索无结果
                state.query.isNotBlank() && groups.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Text(
                            text = "没有找到相关联系人",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
                    ) {
                        items(groups, key = { it.title }) { group ->
                            ContactGroupSection(
                                group = group,
                                expanded = state.expanded[group.title] ?: true,
                                onToggle = { viewModel.toggleGroup(group.title) },
                                onOpenChat = onOpenChat
                            )
                        }
                        item {
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactGroupSection(
    group: com.uno.yhchat.data.model.ContactGroup,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenChat: (Conversation) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motionConfigLocal = LocalMotionConfig.current
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "group-expand"
    )
    val icon: ImageVector = when {
        group.title.contains("群") -> Icons.AutoMirrored.Filled.List
        group.title.contains("机器人") || group.title.contains("bot", true) -> Icons.Default.Build
        else -> Icons.Default.Person
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        // 分组标题（可折叠）
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onToggle),
            color = colors.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = group.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${group.contacts.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).rotate(rotation)
                )
            }
        }

        // 分组内容：联系人列表
        AnimatedContent(
            targetState = expanded,
            transitionSpec = {
                Motion.fadeThroughIn(motionConfigLocal) togetherWith Motion.fadeThroughOut(motionConfigLocal)
            },
            label = "group-content"
        ) { show ->
            if (show) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column {
                        group.contacts.forEachIndexed { index, contact ->
                            ContactRow(
                                contact = contact,
                                onClick = {
                                    onOpenChat(
                                        Conversation(
                                            chatId = contact.chatId,
                                            chatType = contact.chatType,
                                            name = contact.name,
                                            avatarUrl = contact.avatarUrl,
                                            isDoNotDisturb = contact.isDoNotDisturb
                                        )
                                    )
                                }
                            )
                            if (index < group.contacts.lastIndex) {
                                HorizontalDivider(
                                    color = colors.outlineVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(start = 76.dp)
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
private fun ContactRow(contact: Contact, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteAvatar(
            url = contact.avatarUrl,
            size = 48.dp,
            contentDescription = contact.name
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.name.ifBlank { "未知" },
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "ID: ${contact.chatId}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        // 群权限标签
        when (contact.permissionLevel) {
            100 -> PermissionBadge("群主", colors.primaryContainer, colors.onPrimaryContainer)
            2 -> PermissionBadge("管理员", colors.secondaryContainer, colors.onSecondaryContainer)
        }
    }
}

@Composable
private fun PermissionBadge(text: String, container: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Surface(color = container, shape = MaterialTheme.shapes.small) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = content
        )
    }
}
