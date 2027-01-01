package com.uno.yhchat.ui.share

import android.widget.Toast
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.kyant.shapes.Capsule
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.AddressBookListRequest
import com.uno.yhchat.ui.common.RemoteAvatar
import com.uno.yhchat.ui.theme.materialOutline
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import androidx.compose.animation.core.animateDpAsState

private const val MAX_TARGETS = 10
private val TAB_LABELS = listOf("好友", "群聊", "机器人")

/** 独立「发送至」页面：多选好友 / 群聊 / 机器人（最多 10 个），发送文章、文本或外部文件 */
@Composable
fun ShareSendScreen(
    payload: SharePayload,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var contacts by remember { mutableStateOf<List<Contact>>(emptyList()) }
    val selected = remember { mutableStateListOf<Contact>() }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) throw SessionExpiredException()
            val body = AddressBookListRequest.newBuilder().build()
                .toByteArray()
                .toRequestBody("application/x-protobuf".toMediaType())
            val resp = ApiClient.apiService.getAddressBookList(token, body)
            if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
            val bytes = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
            contacts = ProtoDecoder.decodeAddressBook(bytes).getOrThrow()
                .flatMap { it.contacts }
                .distinctBy { it.chatType to it.chatId }
        } catch (e: SessionExpiredException) {
            onSessionExpired()
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载联系人失败"
        } finally {
            loading = false
        }
    }

    val currentType = selectedTab + 1
    val filtered = remember(contacts, query, currentType) {
        val kw = query.trim()
        contacts.filter { it.chatType == currentType }
            .filter { kw.isBlank() || it.name.contains(kw, true) || it.chatId.contains(kw, true) }
    }

    fun toggle(contact: Contact) {
        val key = contact.chatType to contact.chatId
        val idx = selected.indexOfFirst { it.chatType to it.chatId == key }
        if (idx >= 0) selected.removeAt(idx)
        else if (selected.size < MAX_TARGETS) selected.add(contact)
        else Toast.makeText(context, "最多选择 $MAX_TARGETS 个会话", Toast.LENGTH_SHORT).show()
    }

    fun submit() {
        if (sending || selected.isEmpty()) return
        sending = true
        scope.launch {
            var ok = 0
            var expired = false
            try {
                val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                for (target in selected) {
                    val result = sendSharePayload(context, token, target, payload) { text ->
                        progressText = text
                    }
                    if (result.isSuccess) ok++
                    else {
                        val e = result.exceptionOrNull()
                        if (e is SessionExpiredException) {
                            expired = true
                            break
                        }
                    }
                }
            } catch (e: SessionExpiredException) {
                expired = true
            } finally {
                sending = false
                progressText = null
            }
            if (expired) {
                onSessionExpired()
            } else {
                Toast.makeText(
                    context,
                    if (ok == selected.size) "已发送给 $ok 个会话"
                    else "已发送 $ok / ${selected.size} 个会话",
                    Toast.LENGTH_SHORT
                ).show()
                if (ok > 0) onDone() else error = "发送失败，请重试"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // 顶栏：返回 / 发送至 / 发送按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "返回",
                    tint = colors.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = "发送至",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .height(44.dp)
                    .clip(Capsule())
                    .background(
                        if (selected.isEmpty() || sending) colors.primary.copy(alpha = 0.38f)
                        else colors.primary
                    )
                    .then(
                        if (selected.isNotEmpty() && !sending) Modifier.clickable { submit() }
                        else Modifier
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (sending) "发送中…" else "发送 (${selected.size}/$MAX_TARGETS)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onPrimary
                )
            }
        }

        // 好友 / 群聊 / 机器人 胶囊滑块
        SharePillTabRow(
            selected = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        // 搜索
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceContainer)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "搜索${TAB_LABELS[selectedTab]}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = TextStyle(fontSize = 16.sp, color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "清空",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { query = "" }
                        .padding(6.dp)
                )
            }
        }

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
                    Text(error.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { reloadKey++ }) { Text("重试") }
                }
            }

            filtered.isEmpty() -> Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isBlank()) "暂无${TAB_LABELS[selectedTab]}" else "没有匹配的联系人",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)
            ) {
                items(filtered, key = { "${it.chatType}:${it.chatId}" }) { contact ->
                    val key = contact.chatType to contact.chatId
                    val checked = selected.any { it.chatType to it.chatId == key }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toggle(contact) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(if (checked) colors.primary else Color.Transparent)
                                .border(
                                    1.5.dp,
                                    if (checked) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.7f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (checked) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        RemoteAvatar(
                            url = contact.avatarUrl,
                            size = 48.dp,
                            contentDescription = contact.name
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = contact.name.ifBlank { contact.chatId },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        progressText?.let { text ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerHigh)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = colors.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                }
            }
        }
    }
}

@Composable
private fun SharePillTabRow(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isLight = colors.background.luminance() > 0.5f
    val containerColor = if (isLight) Color(0xFFFAFAFA).copy(alpha = 0.72f) else Color(0xFF121212).copy(alpha = 0.72f)
    val markerColor = if (isLight) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(Capsule())
            .background(containerColor)
            .materialOutline(Capsule()),
        contentAlignment = Alignment.CenterStart
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val tabWidthPx = constraints.maxWidth.toFloat() / TAB_LABELS.size
        val markerWidth = with(density) { (tabWidthPx - 8.dp.toPx()).coerceAtLeast(0f).toDp() }
        val markerOffset by animateDpAsState(
            targetValue = with(density) { (selected * tabWidthPx + 4.dp.toPx()).toDp() },
            animationSpec = spring(dampingRatio = 1f, stiffness = 340f),
            label = "share_tab_indicator"
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = markerOffset)
                .size(width = markerWidth, height = 44.dp)
                .clip(Capsule())
                .background(markerColor)
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            TAB_LABELS.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(Capsule())
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (selected == index) colors.primary else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}
