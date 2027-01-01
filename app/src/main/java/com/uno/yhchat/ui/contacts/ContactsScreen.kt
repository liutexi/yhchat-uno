// ============================================================
// Uno — ContactsScreen.kt
// 通讯录：搜索框 + 下拉刷新 + mochi 分组列表 + 右侧字母索引条。
// 联系人按姓名拼音首字母分组，行用 MochiListRow，分组卡片用 mochiListSection，
// 索引条用 MochiIndexBar；分组标题可点击折叠/展开；配色跟随 Uno 主题。
// ============================================================
package com.uno.yhchat.ui.contacts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.ContactGroup
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.common.unoMochiListColors
import com.uno.yhchat.ui.theme.pageBackgroundColor
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.list.LocalMochiListItemSpacing
import ui.feice.mochi.list.MochiIndexBar
import ui.feice.mochi.list.MochiIndexBarDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import java.text.Collator
import java.util.Locale

private val INDEX_LABELS = (('A'..'Z').map { it.toString() } + "#").toImmutableList()
private val PINYIN_BOUNDARIES = arrayOf(
    "阿", "八", "擦", "搭", "蛾", "发", "噶", "哈", "击", "喀", "垃", "妈",
    "拿", "啪", "期", "然", "撒", "塌", "挖", "昔", "压", "匝"
)
private val PINYIN_LETTERS = "ABCDEFGHJKLMNPQRSTWXYZ"

private data class ContactLetterSection(
    val letter: String,
    val contacts: List<Contact>
)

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
    val listColors = unoMochiListColors()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var collapsedLetters by remember { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(state.sessionExpired) {
        if (state.sessionExpired) onSessionExpired()
    }

    // 搜索结果随 groups / query 变化重算，再按姓名拼音首字母分组
    val groups = remember(state.groups, state.query) { viewModel.filteredGroups() }
    val sections = remember(groups) { buildContactSections(groups) }
    // 搜索时忽略折叠，保证结果可见
    val collapsed = if (state.query.isNotBlank()) emptySet() else collapsedLetters
    val allCollapsed = sections.isNotEmpty() && collapsed.containsAll(sections.map { it.letter })

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                )
            )
    ) {
        // 标题 + 全部折叠/展开
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "通讯录",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
            if (sections.isNotEmpty()) {
                TextButton(
                    onClick = {
                        collapsedLetters = if (allCollapsed) {
                            emptySet()
                        } else {
                            sections.map { it.letter }.toSet()
                        }
                    }
                ) {
                    Text(
                        text = if (allCollapsed) "全部展开" else "全部折叠",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // 搜索框
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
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
                    AppLoadingIndicator(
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
                        AppLoadingIndicator(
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
                    Box(Modifier.fillMaxSize()) {
                        // 左右等距，右侧空白正好容纳 20dp 的索引条，列表视觉居中
                        CompositionLocalProvider(LocalMochiListItemSpacing provides 0.dp) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = MochiIndexBarDefaults.Width,
                                    end = MochiIndexBarDefaults.Width,
                                    top = 8.dp,
                                    bottom = 32.dp
                                )
                            ) {
                                sections.forEach { section ->
                                    val expanded = section.letter !in collapsed
                                    item(
                                        key = "contact-header-${section.letter}",
                                        contentType = "contact-header"
                                    ) {
                                        ContactSectionHeader(
                                            letter = section.letter,
                                            count = section.contacts.size,
                                            expanded = expanded,
                                            onToggle = {
                                                collapsedLetters = if (expanded) {
                                                    collapsedLetters + section.letter
                                                } else {
                                                    collapsedLetters - section.letter
                                                }
                                            }
                                        )
                                    }
                                    if (expanded) {
                                        mochiListSection(
                                            key = "contact-${section.letter}",
                                            colors = listColors
                                        ) {
                                            rows(
                                                section.contacts,
                                                key = { "${it.chatType}:${it.chatId}" }
                                            ) { contact ->
                                                MochiListRow(
                                                    title = contact.name.ifBlank { "未知" },
                                                    subtitle = "ID: ${contact.chatId}",
                                                    leadingStyle = MochiListLeadingStyle.Tile,
                                                    leadingSize = 44.dp,
                                                    leading = {
                                                        RemoteAvatar(
                                                            url = contact.avatarUrl,
                                                            size = 44.dp,
                                                            contentDescription = contact.name
                                                        )
                                                    },
                                                    trailing = { ContactPermissionBadge(contact.permissionLevel) },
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
                                                    },
                                                    colors = listColors
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (sections.isNotEmpty()) {
                            MochiIndexBar(
                                labels = INDEX_LABELS,
                                onSelect = { index ->
                                    val target = INDEX_LABELS[index]
                                    // 目标字母无联系人时跳到其后最近的一个分组
                                    val resolved = sections.firstOrNull { it.letter == target }
                                        ?: sections.firstOrNull { INDEX_LABELS.indexOf(it.letter) >= index }
                                        ?: sections.last()
                                    // 目标分组被折叠时先展开，再按展开后的位置滚动到它的标题
                                    val nextCollapsed = collapsedLetters - resolved.letter
                                    collapsedLetters = nextCollapsed
                                    val headerIndex = headerIndexOf(sections, nextCollapsed, resolved.letter)
                                    scope.launch { listState.scrollToItem(headerIndex) }
                                },
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 分组标题在 LazyColumn 中的位置：每个分组一个标题项，展开时再占 contacts.size 个行项 */
private fun headerIndexOf(
    sections: List<ContactLetterSection>,
    collapsed: Set<String>,
    letter: String
): Int {
    var index = 0
    for (section in sections) {
        if (section.letter == letter) return index
        index += 1 + if (section.letter in collapsed) 0 else section.contacts.size
    }
    return (index - 1).coerceAtLeast(0)
}

@Composable
private fun ContactSectionHeader(
    letter: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "contact-section-arrow"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = letter,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.7f)
        )
        Spacer(Modifier.weight(1f))
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = if (expanded) "折叠 $letter" else "展开 $letter",
            tint = colors.onSurfaceVariant.copy(alpha = 0.75f),
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer { rotationZ = arrowRotation }
        )
    }
}

private fun buildContactSections(groups: List<ContactGroup>): List<ContactLetterSection> {
    val all = groups.flatMap { it.contacts }
    if (all.isEmpty()) return emptyList()
    val collator = Collator.getInstance(Locale.CHINESE)
    val grouped = all.groupBy { contact ->
        contact.name.ifBlank { contact.chatId }.let { firstLetter(it, collator) }
    }
    return INDEX_LABELS.mapNotNull { letter ->
        val list = grouped[letter]?.sortedWith(
            Comparator { a: Contact, b: Contact ->
                collator.compare(a.name.ifBlank { a.chatId }, b.name.ifBlank { b.chatId })
            }
        )
        if (list.isNullOrEmpty()) null
        else ContactLetterSection(letter, list)
    }
}

/** 汉字按拼音首字母归入 A-Z，标点与数字归入 # */
private fun firstLetter(name: String, collator: Collator): String {
    val first = name.trim().firstOrNull()?.uppercaseChar() ?: return "#"
    if (first in 'A'..'Z') return first.toString()
    if (first in '0'..'9') return "#"
    for (i in PINYIN_BOUNDARIES.indices) {
        if (collator.compare(name, PINYIN_BOUNDARIES[i]) < 0) {
            return PINYIN_LETTERS[i].toString()
        }
    }
    return "Z"
}

@Composable
private fun ContactPermissionBadge(level: Int) {
    val colors = MaterialTheme.colorScheme
    when (level) {
        100 -> PermissionBadge("群主", colors.primaryContainer, colors.onPrimaryContainer)
        2 -> PermissionBadge("管理员", colors.secondaryContainer, colors.onSecondaryContainer)
    }
}

@Composable
private fun PermissionBadge(
    text: String,
    container: Color,
    content: Color
) {
    Surface(color = container, shape = MaterialTheme.shapes.small) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
