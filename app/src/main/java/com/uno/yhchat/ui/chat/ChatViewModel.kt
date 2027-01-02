// ============================================================
// Uno — ChatViewModel.kt
// 单会话消息：拉取历史（POST /v1/msg/list-message-by-seq）+ 发送（POST /v1/msg/send-message）
// 都是 Protobuf 二进制。发送用乐观更新：先本地插入"发送中"，回执后补 msgSeq。
// 实时：订阅 WebSocketManager 的推送，按 chatId 过滤后合并进当前会话。
// ============================================================
package com.uno.yhchat.ui.chat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.BoardItem
import com.uno.yhchat.data.model.BoardPanelState
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.ContactGroup
import com.uno.yhchat.data.model.EditRecordRequest
import com.uno.yhchat.data.model.GroupInstructionListRequest
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import com.uno.yhchat.data.model.UnoInstruction
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.BoardRepository
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.QiniuUploader
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.WebSocketManager
import com.uno.yhchat.data.network.splitfile.SplitFileController
import com.uno.yhchat.proto.AddressBookListRequest
import com.uno.yhchat.proto.ButtonReportRequest
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.GetBotInstructionRequest
import com.uno.yhchat.proto.GroupBotListRequest
import com.uno.yhchat.proto.GroupInfoRequest
import com.uno.yhchat.proto.GroupInfoResponse
import com.uno.yhchat.proto.ListMsgBySeqRequest
import com.uno.yhchat.proto.ListMsgRequest
import com.uno.yhchat.proto.MsgSendRequest
import com.uno.yhchat.proto.RecallMsg
import com.uno.yhchat.ui.theme.resolveBackgroundUrl
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class ChatViewModel(
    private val tokenDataStore: TokenDataStore,
    private val chatId: String,
    private val chatType: Int
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val messages: List<ChatMessage> = emptyList(),
        val error: String? = null,
        val sessionExpired: Boolean = false,
        /** 当前登录用户头像，用于自己发出的消息的悬浮头像 */
        val myAvatarUrl: String = "",
        /** 正在加载更早的历史消息 */
        val isLoadingMore: Boolean = false,
        /** 是否还有更早的消息可加载 */
        val hasMore: Boolean = true,
        /** 刚发出的消息 id，用于触发「顶上去」滚动 + 入场动画 */
        val lastSentMsgId: String? = null,
        /** 刚收到的对方新消息 id：用户已在底部时自动把消息顶上去 */
        val lastIncomingMsgId: String? = null,
        /** 正在上传图片 */
        val isUploadingImage: Boolean = false,
        /** 图片上传进度 0..1 */
        val uploadProgress: Float = 0f,
        /** 聊天背景图 URL（特定会话优先，回退全局） */
        val chatBackgroundUrl: String? = null,
        /** 一次性提示（上传失败等） */
        val toast: String? = null,
        /** 点击引用要跳转到的消息 id（一次性，UI 消费后置空） */
        val jumpToMsgId: String? = null,
        /** 跳转目标消息 id，用于高亮闪烁（一次性） */
        val highlightMsgId: String? = null,
        /** 我在当前群的权限等级：0 普通 / 2 管理员 / 100 群主；决定能否撤回他人消息 */
        val myRole: Int = 0,
        /** 群成员数量（仅群聊加载，0 表示尚未获取到） */
        val groupMemberCount: Long = 0L,
        /** 群主 ID（用于在消息昵称旁显示「群主」标签） */
        val groupOwnerId: String = "",
        /** 管理员 ID 集合（用于在消息昵称旁显示「管理员」标签） */
        val groupAdminIds: Set<String> = emptySet(),
        /** 群 / 机器人看板面板状态（顶栏展开箭头 + BoardPanel） */
        val boardPanel: BoardPanelState = BoardPanelState(),
        /** 当前会话可用指令（群聊 / 机器人私聊） */
        val instructions: List<UnoInstruction> = emptyList(),
        val instructionsLoading: Boolean = false,
        val instructionsError: String? = null
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    /** 防止滚动到顶时重复触发加载更多 */
    private val loadingMoreGuard = AtomicBoolean(false)

    /** 新到达/新发送、尚未播放入场动画的消息 ID（对齐 Murexide freshMessageIds） */
    private val freshMessageIds = mutableSetOf<String>()

    /** 消息气泡组合时消费一次入场动画标记 */
    fun consumeFreshMessage(msgId: String): Boolean = freshMessageIds.remove(msgId)

    init {
        observeRealtime()
        loadMyAvatar()
        if (chatType == 2) {
            loadMyRole()
            loadGroupMemberCount()
        }
        if (chatType == 2 || chatType == 3) {
            loadBoard()
            loadInstructions()
        }
    }

    // ------------------------------------------------------------
    // 指令列表：群聊合并权限列表 + bot-list 详情；机器人私聊取 instruction/list
    // ------------------------------------------------------------

    /** 手动重试加载指令（面板内「重试」按钮） */
    fun loadInstructions() {
        _uiState.update { it.copy(instructionsLoading = true, instructionsError = null) }
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()
                val result = if (chatType == 2) {
                    loadGroupInstructions(token)
                } else {
                    loadBotInstructions(token)
                }
                result.onSuccess { list ->
                    _uiState.update {
                        it.copy(instructions = list, instructionsLoading = false, instructionsError = null)
                    }
                }.onFailure { e ->
                    if (e is SessionExpiredException) {
                        _uiState.update { it.copy(sessionExpired = true, instructionsLoading = false) }
                    } else {
                        _uiState.update {
                            it.copy(
                                instructionsLoading = false,
                                instructionsError = e.message?.takeIf { msg -> msg.isNotBlank() }
                                    ?: "获取指令失败"
                            )
                        }
                    }
                }
            } catch (e: SessionExpiredException) {
                _uiState.update { it.copy(sessionExpired = true, instructionsLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        instructionsLoading = false,
                        instructionsError = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "获取指令失败"
                    )
                }
            }
        }
    }

    private suspend fun loadGroupInstructions(token: String): Result<List<UnoInstruction>> =
        coroutineScope {
            // 权限列表（JSON）决定 auth 与排序，bot-list（Protobuf）提供 type/hint/default/form。
            val pendingDetails = async {
                val body = GroupBotListRequest.newBuilder()
                    .setGroupId(chatId)
                    .build()
                    .toByteArray()
                    .toRequestBody(PROTO_MEDIA_TYPE)
                val response = ApiClient.apiService.getGroupBots(token, body)
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
                val bytes = response.body()?.bytes() ?: throw IOException("群机器人响应为空")
                ProtoDecoder.decodeGroupBotInstructions(bytes).getOrThrow()
            }
            val rules = runCatching {
                val response = ApiClient.apiService.getGroupInstructionList(
                    token,
                    GroupInstructionListRequest(chatId)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
                val body = response.body() ?: throw IOException("群指令响应为空")
                if (body.code != 1 && body.code != 0) {
                    throw java.io.IOException(body.msg.ifBlank { "获取群指令权限失败" })
                }
                body.data?.instructions.orEmpty()
            }
            val details = runCatching { pendingDetails.await() }
            val merged = linkedMapOf<Long, UnoInstruction>()
            rules.getOrNull().orEmpty().forEach { item ->
                merged[item.id] = UnoInstruction(
                    id = item.id,
                    name = item.name,
                    desc = item.desc,
                    botId = item.botId,
                    botName = item.botName,
                    auth = item.auth,
                    sort = item.sort
                )
            }
            details.getOrNull().orEmpty().forEach { item ->
                val rule = merged[item.id]
                merged[item.id] = item.copy(
                    auth = rule?.auth ?: item.auth,
                    name = item.name.ifBlank { rule?.name.orEmpty() },
                    desc = item.desc.ifBlank { rule?.desc.orEmpty() },
                    botId = item.botId.ifBlank { rule?.botId.orEmpty() },
                    botName = item.botName.ifBlank { rule?.botName.orEmpty() }
                )
            }
            val failure = details.exceptionOrNull() ?: rules.exceptionOrNull()
            if (merged.isEmpty() && failure != null) {
                Result.failure(failure)
            } else {
                Result.success(merged.values.sortedBy { it.sort })
            }
        }

    private suspend fun loadBotInstructions(token: String): Result<List<UnoInstruction>> = runCatching {
        val body = GetBotInstructionRequest.newBuilder()
            .setBotId(chatId)
            .build()
            .toByteArray()
            .toRequestBody(PROTO_MEDIA_TYPE)
        val response = ApiClient.apiService.getBotInstructions(token, body)
        if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
        if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
        val bytes = response.body()?.bytes() ?: throw IOException("机器人指令响应为空")
        ProtoDecoder.decodeBotInstructions(bytes).getOrThrow()
    }

    /** 加载群 / 机器人看板（GET 语义的 POST /v1/bot/board），失败静默忽略 */
    private fun loadBoard() {
        _uiState.update { it.copy(boardPanel = it.boardPanel.copy(isLoading = true)) }
        viewModelScope.launch {
            val token = tokenDataStore.tokenFlow.firstOrNull()
            if (token.isNullOrBlank()) {
                _uiState.update { it.copy(boardPanel = it.boardPanel.copy(isLoaded = true, isLoading = false)) }
                return@launch
            }
            BoardRepository.getBoard(token, chatId, chatType)
                .onSuccess { boards ->
                    _uiState.update {
                        it.copy(
                            boardPanel = it.boardPanel.copy(
                                boards = boards,
                                isLoaded = true,
                                isLoading = false
                            )
                        )
                    }
                }
                .onFailure {
                    _uiState.update {
                        it.copy(boardPanel = it.boardPanel.copy(isLoaded = true, isLoading = false))
                    }
                }
        }
    }

    /** 看板 WS 实时更新：按 botId 覆盖或追加，按更新时间倒序 */
    private fun applyBoardUpdate(event: WebSocketManager.WsEvent.BoardUpdate) {
        if (event.chatId.isNotBlank() && event.chatId != chatId) return
        _uiState.update { state ->
            val item = BoardItem(
                botId = event.botId,
                botName = event.botName,
                content = event.content,
                contentType = event.contentType,
                lastUpdateTime = event.lastUpdateTime
            )
            val updated = if (state.boardPanel.boards.any { it.botId == event.botId }) {
                state.boardPanel.boards.map { if (it.botId == event.botId) item else it }
            } else {
                state.boardPanel.boards + item
            }.filter { it.content.isNotBlank() }
                .sortedByDescending { it.lastUpdateTime }
            state.copy(boardPanel = state.boardPanel.copy(boards = updated, isLoaded = true))
        }
    }

    /** 顶栏展开 / 收起看板 */
    fun toggleBoard() {
        _uiState.update {
            it.copy(boardPanel = it.boardPanel.copy(isExpanded = !it.boardPanel.isExpanded))
        }
    }

    /** 拉取自己的头像：自己发出的消息本地构造时没有 sender 头像，用它兜底。 */
    private fun loadMyAvatar() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
                val response = ApiClient.apiService.getUserInfo(token)
                if (!response.isSuccessful) return@launch
                val bytes = response.body()?.bytes() ?: return@launch
                val avatar = ProtoDecoder.decodeUserInfo(bytes).getOrThrow().avatarUrl
                if (avatar.isBlank()) return@launch
                _uiState.update { state ->
                    // 顺手把已加载 / 待发送的空头像 outgoing 消息回填上
                    state.copy(
                        myAvatarUrl = avatar,
                        messages = state.messages.map { msg ->
                            if (msg.isOutgoing && msg.sender.avatarUrl.isBlank()) {
                                msg.copy(sender = msg.sender.copy(avatarUrl = avatar))
                            } else msg
                        }
                    )
                }
            } catch (_: Exception) {
                // 头像拉取失败不影响聊天主流程，悬浮头像会用空图兜底
            }
        }
    }

    /**
     * 拉取我在当前群的权限等级（群主 100 / 管理员 2 / 普通 0）。
     * 通讯录「我加入的群聊」分组带 permission_level，据此判断能否撤回他人消息。
     * 失败时保持普通成员（0），不影响聊天主流程。
     */
    private fun loadMyRole() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
                val body = AddressBookListRequest.newBuilder()
                    .build()
                    .toByteArray()
                    .toRequestBody(PROTO_MEDIA_TYPE)
                val response = ApiClient.apiService.getAddressBookList(token, body)
                if (!response.isSuccessful) return@launch
                val bytes = response.body()?.bytes() ?: return@launch
                val groups: List<ContactGroup> = ProtoDecoder.decodeAddressBook(bytes)
                    .getOrDefault(emptyList())
                // 通讯录只给「我加入的群聊」带权限，按 chatId 精确匹配取我的角色
                val role = groups.flatMap { it.contacts }
                    .firstOrNull { it.chatId == chatId && it.chatType == 2 }
                    ?.permissionLevel ?: 0
                _uiState.update { it.copy(myRole = role) }
            } catch (_: Exception) {
                // 权限拉取失败：按普通成员处理，仅能撤回自己的消息
            }
        }
    }

    /**
     * 拉取当前群的人数，仅用于会话顶栏展示「群聊 · 共XX人」。
     * 失败静默忽略，不影响聊天主流程。
     */
    private fun loadGroupMemberCount() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
                val payload = GroupInfoRequest.newBuilder()
                    .setGroupId(chatId)
                    .build()
                    .toByteArray()
                    .toRequestBody(PROTO_MEDIA_TYPE)
                val response = ApiClient.apiService.getGroupInfo(token, payload)
                if (!response.isSuccessful) return@launch
                val bytes = response.body()?.bytes() ?: return@launch
                val parsed = GroupInfoResponse.parseFrom(bytes)
                val code = parsed.header.codeValue
                if (code != 0 && code != 1) return@launch
                val data = parsed.data
                val member = data.member
                val ownerId = data.owner
                val adminIds = data.adminList.toSet()
                _uiState.update {
                    it.copy(
                        groupMemberCount = if (member > 0) member else it.groupMemberCount,
                        groupOwnerId = ownerId,
                        groupAdminIds = adminIds
                    )
                }
            } catch (_: Exception) {
                // 群人数加载失败：顶栏只显示「群聊」
            }
        }
    }

    // ------------------------------------------------------------
    // 实时推送
    // ------------------------------------------------------------

    private fun observeRealtime() {
        viewModelScope.launch {
            WebSocketManager.getInstance().events.collect { event ->
                when (event) {
                    is WebSocketManager.WsEvent.NewMessage ->
                        if (event.message.chatId == chatId) upsert(event.message)

                    is WebSocketManager.WsEvent.MessageEdited ->
                        if (event.message.chatId == chatId) upsert(event.message)

                    is WebSocketManager.WsEvent.StreamContent ->
                        if (event.chatId.isBlank() || event.chatId == chatId) {
                            appendStream(event.msgId, event.content)
                        }

                    is WebSocketManager.WsEvent.MessageRecalled ->
                        if (event.chatId == chatId) markRecalled(event.msgId)

                    is WebSocketManager.WsEvent.BoardUpdate -> applyBoardUpdate(event)

                    else -> Unit
                }
            }
        }
    }

    /** 新消息 / 编辑：同 msgId 覆盖（自己发出的消息会带回服务端 seq），否则追加 */
    private fun upsert(message: ChatMessage) {
        _uiState.update { state ->
            val list = state.messages.toMutableList()
            val index = list.indexOfFirst { it.msgId == message.msgId }
            var incomingId: String? = null
            if (index >= 0) {
                val old = list[index]
                // 编辑推送的 WS 帧可能不带完整发送者信息：直接覆盖会把“自己发的消息”翻成左侧“对方”，
                // 所以只在推送带了发送者 ID 时才替换发送者与方向，否则沿用本地已有值。
                val hasSender = message.sender.id.isNotBlank()
                list[index] = message.copy(
                    sender = if (hasSender) message.sender else old.sender,
                    direction = if (hasSender) message.direction else old.direction,
                    contentType = message.contentType.takeIf { it > 0 } ?: old.contentType,
                    msgSeq = message.msgSeq.takeIf { it > 0 } ?: old.msgSeq,
                    isSending = false,
                    isFailed = false,
                    quoteMsgId = message.quoteMsgId.ifBlank { old.quoteMsgId },
                    quoteMsgText = message.quoteMsgText.ifBlank { old.quoteMsgText },
                    quoteImageUrl = message.quoteImageUrl.ifBlank { old.quoteImageUrl }
                )
            } else {
                list.add(message)
                freshMessageIds.add(message.msgId)
                // 仅对方发来的新消息才顶上去，自己的消息由 lastSentMsgId 处理
                if (!message.isOutgoing) incomingId = message.msgId
            }
            // 新消息 msgSeq 通常最大，直接追加即可保持有序；只有在顺序真的被打乱时才全量排序。
            // 编辑推送（index >= 0）通常 seq 不变，跳过排序可避免主线程 O(n log n) 开销。
            val needsSort = if (index >= 0) {
                val seq = list[index].msgSeq
                (index > 0 && list[index - 1].msgSeq > seq) ||
                        (index < list.lastIndex && seq > list[index + 1].msgSeq)
            } else {
                list.size >= 2 && list[list.size - 2].msgSeq > list[list.size - 1].msgSeq
            }
            val sorted = if (needsSort) list.sortedBy { it.msgSeq } else list
            state.copy(
                messages = sorted,
                lastIncomingMsgId = incomingId ?: state.lastIncomingMsgId
            )
        }
    }

    private fun appendStream(msgId: String, content: String) {
        if (content.isEmpty()) return
        _uiState.update { state ->
            val index = state.messages.indexOfFirst { it.msgId == msgId }
            val messages = if (index >= 0) {
                // 流式追加可能每秒数十次，原位替换避免 mapIndexed 的整表遍历与临时对象
                val list = state.messages.toMutableList()
                val old = list[index]
                list[index] = old.copy(content = old.content.copy(text = old.content.text + content))
                list
            } else {
                state.messages + ChatMessage(
                    msgId = msgId,
                    chatId = chatId,
                    direction = "left",
                    contentType = 1,
                    content = MessageContent(text = content),
                    sendTimestampMs = System.currentTimeMillis(),
                    msgSeq = Long.MAX_VALUE
                )
            }
            state.copy(messages = messages)
        }
    }

    private fun markRecalled(msgId: String) {
        _uiState.update { state ->
            val index = state.messages.indexOfFirst { it.msgId == msgId && !it.isRecalled }
            if (index < 0) return@update state
            val list = state.messages.toMutableList()
            // WS 只推 msgId，没有撤回时间，用当前时间作标记；
            // 历史消息的撤回时间由 ProtoDecoder 从字段8还原。
            list[index] = list[index].copy(
                recallTimestampMs = System.currentTimeMillis(),
                isSending = false,
                isFailed = false
            )
            state.copy(messages = list)
        }
    }

    /** 拉最近一页消息（msg_start = 0，服务端返回最新的一批） */
    fun loadMessages() {
        // 重新进入会话时清掉残留的新消息标记，避免打开会话重播入场动画（抽搐）
        freshMessageIds.clear()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = ListMsgBySeqRequest.newBuilder()
                    .setMsgStart(0L)
                    .setChatTypeValue(chatType)
                    .setChatId(chatId)
                    .build()

                val response = ApiClient.apiService.listMessageBySeq(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes()
                    ?: throw IOException("消息响应为空")

                val messages = ProtoDecoder.decodeMessageList(bytes)
                    .getOrThrow()
                    // 服务端顺序不保证，按 seq 升序重排（老 → 新）
                    .sortedBy { it.msgSeq }

                _uiState.update { state ->
                    // 拉取期间 WS 可能已经推来更新的消息，别被这次快照冲掉
                    val loadedIds = messages.mapTo(HashSet()) { it.msgId }
                    val maxSeq = messages.maxOfOrNull { it.msgSeq } ?: 0L
                    val extra = state.messages.filter {
                        it.msgId !in loadedIds &&
                                (it.isSending || it.isFailed || it.msgSeq > maxSeq)
                    }
                    val avatar = state.myAvatarUrl
                    state.copy(
                        isLoading = false,
                        messages = (messages + extra)
                            .distinctBy { m -> m.msgId }
                            .map { msg ->
                                if (avatar.isNotBlank() && msg.isOutgoing && msg.sender.avatarUrl.isBlank()) {
                                    msg.copy(sender = msg.sender.copy(avatarUrl = avatar))
                                } else msg
                            }
                            .sortedBy { m -> m.msgSeq },
                        error = null
                    )
                }
            } catch (e: SessionExpiredException) {
                handleSessionExpired()
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(isLoading = false, error = "网络连接失败，请稍后重试")
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = e.message ?: "加载消息失败")
                }
            }
        }
    }

    /** 加载聊天背景：特定会话优先，未设置则回退全局（chatId=all）。 */
    fun loadChatBackground() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull() ?: return@launch
                val resp = ApiClient.apiService.getChatBackgroundList(token)
                val body = resp.body()
                if (!resp.isSuccessful || body == null || !body.isSuccess) return@launch
                val list = body.data?.list ?: return@launch
                // 特定会话背景优先，否则用全局背景
                val url = list.find { it.chatId == chatId }?.imgUrl?.ifBlank { null }
                    ?: list.find { it.chatId == "all" }?.imgUrl?.ifBlank { null }
                _uiState.update { it.copy(chatBackgroundUrl = resolveBackgroundUrl(url)) }
            } catch (_: Exception) {
                // 背景加载失败不影响聊天，静默忽略
            }
        }
    }

    /**
     * 加载更早的历史消息（向上滑到列表顶部时触发）。
     * 以当前最旧一条的 msgId 为游标，从服务端拉取更早的一页，去重后 prepend 到列表头部。
     * loadOlderMessages 的游标推进逻辑。
     */
    /** 按游标向前拉取一页更早的消息（老→新），供分块传输收集散落在历史消息里的块 */
    suspend fun fetchOlderMessagesPage(cursorMsgId: String?): List<ChatMessage> {
        val token = tokenDataStore.tokenFlow.firstOrNull()
        if (token.isNullOrBlank()) throw SessionExpiredException()
        val payload = ListMsgRequest.newBuilder()
            .setMsgCount(PAGE_SIZE.toLong())
            .setMsgId(cursorMsgId.orEmpty())
            .setChatType(chatType.toLong())
            .setChatId(chatId)
            .build()
        val response = ApiClient.apiService.listMessage(
            token,
            payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
        )
        if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
        if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
        val bytes = response.body()?.bytes() ?: throw IOException("消息响应为空")
        return ProtoDecoder.decodeMessageList(bytes).getOrThrow().sortedBy { it.msgSeq }
    }

    /** 点击分块清单后下载还原：初始消息 + 按需翻页，成功后可点击打开 */
    suspend fun downloadSplitFile(
        anchor: ChatMessage,
        context: Context,
        onStatus: (String) -> Unit = {}
    ): Result<SplitFileController.SplitDownloadResult> = SplitFileController.downloadSplit(
        context = context.applicationContext,
        anchor = anchor,
        initialMessages = _uiState.value.messages,
        loadPage = { cursor -> fetchOlderMessagesPage(cursor) },
        onStatus = onStatus
    )

    fun loadOlderMessages() {
        if (!loadingMoreGuard.compareAndSet(false, true)) return
        val current = _uiState.value
        if (!current.hasMore || current.messages.isEmpty()) {
            loadingMoreGuard.set(false)
            return
        }
        // messages 按 msgSeq 升序（老→新），最旧的一条在头部，作为拉取游标
        val anchorId = current.messages.firstOrNull()?.msgId.orEmpty()
        if (anchorId.isBlank()) {
            loadingMoreGuard.set(false)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = ListMsgRequest.newBuilder()
                    .setMsgCount(PAGE_SIZE.toLong())
                    .setMsgId(anchorId)
                    .setChatType(chatType.toLong())
                    .setChatId(chatId)
                    .build()

                val response = ApiClient.apiService.listMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes() ?: throw IOException("消息响应为空")
                val older = ProtoDecoder.decodeMessageList(bytes).getOrThrow()

                _uiState.update { state ->
                    val known = state.messages.mapTo(HashSet()) { it.msgId }
                    val avatar = state.myAvatarUrl
                    val newOnes = older
                        .filter { it.msgId.isNotBlank() && it.msgId !in known }
                        .map { msg ->
                            if (avatar.isNotBlank() && msg.isOutgoing && msg.sender.avatarUrl.isBlank()) {
                                msg.copy(sender = msg.sender.copy(avatarUrl = avatar))
                            } else msg
                        }
                        .sortedBy { it.msgSeq }

                    state.copy(
                        messages = newOnes + state.messages,
                        // 拉满一页且确实有新消息，才认为还有更多；否则停止，避免无效重复请求
                        hasMore = older.size >= PAGE_SIZE && newOnes.isNotEmpty(),
                        isLoadingMore = false,
                        error = null
                    )
                }
            } catch (e: SessionExpiredException) {
                _uiState.update { it.copy(isLoadingMore = false) }
                handleSessionExpired()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingMore = false) }
            } finally {
                loadingMoreGuard.set(false)
            }
        }
    }

    /**
     * 发送文本消息；quote 非空时作为引用消息发出（parent_id = 被引用消息 id）。
     * 纯空格消息也允许发送：只拦截真正的空串，普通文本仍去掉首尾空白。
     */
    fun sendText(
        text: String,
        quote: QuoteTarget? = null,
        contentType: Int = CONTENT_TYPE_TEXT,
        instructionId: Long? = null
    ) {
        if (text.isEmpty()) return
        val body = if (text.isBlank()) text else text.trim()

        val msgId = UUID.randomUUID().toString().replace("-", "")
        val pending = ChatMessage(
            msgId = msgId,
            chatId = chatId,
            sender = Sender(type = 1, avatarUrl = _uiState.value.myAvatarUrl),
            direction = "right",
            contentType = contentType,
            content = MessageContent(text = body),
            quoteMsgId = quote?.msgId.orEmpty(),
            quoteMsgText = quote?.preview.orEmpty(),
            quoteImageUrl = quote?.imageUrl.orEmpty(),
            sendTimestampMs = System.currentTimeMillis(),
            // 本地消息排到最后，服务端回 seq 后再校准
            msgSeq = Long.MAX_VALUE,
            isSending = true
        )

        freshMessageIds.add(msgId)
        _uiState.update {
            it.copy(messages = it.messages + pending, lastSentMsgId = msgId)
        }
        dispatch(
            msgId = msgId,
            text = body,
            quoteMsgId = quote?.msgId,
            quoteText = quote?.preview,
            quoteImageUrl = quote?.imageUrl,
            contentType = contentType,
            instructionId = instructionId
        )
    }

    /**
     * 发送自定义输入指令表单：content_type=5 + content.form_json + instruction_id。
     * displayText 仅用于本地乐观气泡展示，不写入表单请求体。
     */
    fun sendFormMessage(formJson: String, displayText: String, instructionId: Long) {
        if (formJson.isBlank()) return
        val msgId = UUID.randomUUID().toString().replace("-", "")
        val pending = ChatMessage(
            msgId = msgId,
            chatId = chatId,
            sender = Sender(type = 1, avatarUrl = _uiState.value.myAvatarUrl),
            direction = "right",
            contentType = CONTENT_TYPE_FORM,
            content = MessageContent(text = displayText),
            sendTimestampMs = System.currentTimeMillis(),
            msgSeq = Long.MAX_VALUE,
            isSending = true
        )
        freshMessageIds.add(msgId)
        _uiState.update {
            it.copy(messages = it.messages + pending, lastSentMsgId = msgId)
        }
        dispatch(
            msgId = msgId,
            text = "",
            contentType = CONTENT_TYPE_FORM,
            instructionId = instructionId,
            formJson = formJson
        )
    }

    // ------------------------------------------------------------
    // 编辑 / 撤回 / 引用定位
    // ------------------------------------------------------------

    /**
     * 编辑自己发出的文本消息：复用 MsgSendRequest，msg_id 填原消息 id。
     * 乐观更新本地文本与 edit 时间；失败回滚到原文。
     */
    fun editMessage(msgId: String, newText: String, contentType: Int? = null) {
        if (newText.isEmpty()) return
        val body = if (newText.isBlank()) newText else newText.trim()
        viewModelScope.launch {
            val original = _uiState.value.messages.firstOrNull { it.msgId == msgId }
                ?: return@launch
            // 先本地更新，界面立即显示新文本 +「已编辑」
            updateMessage(msgId) {
                it.copy(
                    content = it.content.copy(text = body),
                    contentType = contentType ?: it.contentType,
                    editTimestampMs = System.currentTimeMillis()
                )
            }
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(contentType ?: original.contentType)
                    .setContent(Content.newBuilder().setText(body).build())
                    .build()

                val response = ApiClient.apiService.editMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
                val bytes = response.body()?.bytes() ?: throw IOException("编辑响应为空")
                ProtoDecoder.decodeCommonResponse(bytes).getOrThrow()
            } catch (e: SessionExpiredException) {
                updateMessage(msgId) {
                    it.copy(
                        content = original.content,
                        contentType = original.contentType,
                        editTimestampMs = original.editTimestampMs
                    )
                }
                handleSessionExpired()
            } catch (e: Exception) {
                updateMessage(msgId) {
                    it.copy(
                        content = original.content,
                        contentType = original.contentType,
                        editTimestampMs = original.editTimestampMs
                    )
                }
                _uiState.update { it.copy(toast = "编辑失败：${e.message ?: "未知错误"}") }
            }
        }
    }

    /** 撤回自己发出的消息：RecallMsg(msg_id)。成功后本地标记，失败给出提示。 */
    fun recallMessage(msgId: String) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = RecallMsg.newBuilder()
                    .addMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .build()

                val response = ApiClient.apiService.recallMsg(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
                val bytes = response.body()?.bytes() ?: throw IOException("撤回响应为空")
                ProtoDecoder.decodeCommonResponse(bytes).getOrThrow()
                // WS 也会推回撤回事件，这里先本地同步一次，界面立即变化
                markRecalled(msgId)
            } catch (e: SessionExpiredException) {
                handleSessionExpired()
            } catch (e: Exception) {
                _uiState.update { it.copy(toast = "撤回失败：${e.message ?: "未知错误"}") }
            }
        }
    }

    /**
     * 按钮点击上报：POST /v1/msg/button-report。
     * 静默处理——成功无提示，失败给一条短 toast；不改变消息列表状态。
     */
    fun reportButton(msgId: String, senderId: String, value: String) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = ButtonReportRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatTypeValue(chatType)
                    .setChatId(chatId)
                    .setSenderId(senderId)
                    .setValue(value)
                    .build()

                val response = ApiClient.apiService.reportButton(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")
                val bytes = response.body()?.bytes() ?: throw IOException("上报响应为空")
                ProtoDecoder.decodeCommonResponse(bytes).getOrThrow()
            } catch (e: SessionExpiredException) {
                handleSessionExpired()
            } catch (e: Exception) {
                _uiState.update { it.copy(toast = "按钮操作失败：${e.message ?: "未知错误"}") }
            }
        }
    }

    /** 点击引用：请求定位到被引用消息（一次性事件，UI 消费后清空） */
    fun jumpToMessage(msgId: String) {
        if (msgId.isBlank()) return
        _uiState.update { it.copy(jumpToMsgId = msgId, highlightMsgId = msgId) }
    }

    /** UI 已处理跳转定位，清空一次性事件 */
    fun consumeJump() {
        _uiState.update { it.copy(jumpToMsgId = null) }
    }

    /** UI 高亮动画结束后清空 */
    fun consumeHighlight() {
        _uiState.update { it.copy(highlightMsgId = null) }
    }

    /**
     * 选媒体后发送：先上传七牛拿到 key，再按 mime 作为图片或视频消息发出。
     * 图片走 chat-68 桶，视频走 chat68-video 桶。
     */
    fun sendImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingImage = true, uploadProgress = 0f, toast = null) }
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val isVideo = isVideoUri(context, uri)
                val appCtx = context.applicationContext
                val result = if (isVideo) {
                    QiniuUploader.uploadVideo(appCtx, uri, token) { p ->
                        _uiState.update { it.copy(uploadProgress = p) }
                    }
                } else {
                    QiniuUploader.uploadImage(appCtx, uri, token) { p ->
                        _uiState.update { it.copy(uploadProgress = p) }
                    }
                }

                val msgId = UUID.randomUUID().toString().replace("-", "")
                val pending = ChatMessage(
                    msgId = msgId,
                    chatId = chatId,
                    sender = Sender(type = 1, avatarUrl = _uiState.value.myAvatarUrl),
                    direction = "right",
                    contentType = if (isVideo) CONTENT_TYPE_VIDEO else CONTENT_TYPE_IMAGE,
                    content = if (isVideo) {
                        MessageContent(videoUrl = result.url)
                    } else {
                        MessageContent(imageUrl = result.url)
                    },
                    sendTimestampMs = System.currentTimeMillis(),
                    msgSeq = Long.MAX_VALUE,
                    isSending = true
                )
                freshMessageIds.add(msgId)
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        uploadProgress = 0f,
                        messages = it.messages + pending,
                        lastSentMsgId = msgId
                    )
                }
                if (isVideo) dispatchVideo(msgId, result.key) else dispatchImage(msgId, result.key)
            } catch (e: SessionExpiredException) {
                _uiState.update {
                    it.copy(isUploadingImage = false, uploadProgress = 0f, toast = "登录已过期")
                }
                handleSessionExpired()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        uploadProgress = 0f,
                        toast = "发送失败：${e.message ?: "未知错误"}"
                    )
                }
            }
        }
    }

    /** 选文件后发送：上传七牛 chat68-file 桶，再以 contentType=4 发出文件消息。 */
    fun sendFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingImage = true, uploadProgress = 0f, toast = null) }
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val settings = com.uno.yhchat.UnoApplication.instance.settingsDataStore
                val splitEnabled = settings.splitUploadEnabledFlow.firstOrNull() ?: true
                val chunkMib = settings.splitChunkMibFlow.firstOrNull() ?: 32f
                val thresholdMb = settings.splitThresholdMbFlow.firstOrNull() ?: 40f
                val appCtx = context.applicationContext
                val fileSize = QiniuUploader.fileSize(appCtx, uri)
                // 超过阈值且开启分块上传 → 走分块协议，发出 `.splitfiles` 清单文件
                val useSplit = splitEnabled && fileSize > (thresholdMb * 1024 * 1024).toLong()
                val fileName: String
                val fileKey: String
                val fileUrl: String
                val sizeForMessage: Long
                if (useSplit) {
                    val split = com.uno.yhchat.data.network.splitfile.SplitFileUploader.uploadSplit(
                        context = appCtx,
                        uri = uri,
                        userToken = token,
                        chunkSize = (chunkMib * 1024 * 1024).toLong()
                    ) { p ->
                        _uiState.update { it.copy(uploadProgress = p.fraction) }
                    }
                    fileName = split.manifestFileName
                    fileKey = split.manifestKey
                    fileUrl = split.manifestUrl
                    sizeForMessage = QiniuUploader.fileSize(appCtx, uri)
                } else {
                    val result = QiniuUploader.uploadFile(appCtx, uri, token) { p ->
                        _uiState.update { it.copy(uploadProgress = p) }
                    }
                    fileName = result.fileName
                    fileKey = result.key
                    fileUrl = result.url
                    sizeForMessage = result.size
                }
                val msgId = UUID.randomUUID().toString().replace("-", "")
                val pending = ChatMessage(
                    msgId = msgId,
                    chatId = chatId,
                    sender = Sender(type = 1, avatarUrl = _uiState.value.myAvatarUrl),
                    direction = "right",
                    contentType = CONTENT_TYPE_FILE,
                    content = MessageContent(
                        fileName = fileName,
                        fileUrl = fileUrl,
                        fileSize = sizeForMessage
                    ),
                    sendTimestampMs = System.currentTimeMillis(),
                    msgSeq = Long.MAX_VALUE,
                    isSending = true
                )
                freshMessageIds.add(msgId)
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        uploadProgress = 0f,
                        messages = it.messages + pending,
                        lastSentMsgId = msgId
                    )
                }
                dispatchFile(msgId, fileKey, fileName, sizeForMessage)
            } catch (e: SessionExpiredException) {
                _uiState.update {
                    it.copy(isUploadingImage = false, uploadProgress = 0f, toast = "登录已过期")
                }
                handleSessionExpired()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isUploadingImage = false,
                        uploadProgress = 0f,
                        toast = "发送失败：${e.message ?: "未知错误"}"
                    )
                }
            }
        }
    }

    /** 判断 Uri 是否为视频：优先 mime，其次文件扩展名。 */
    private fun isVideoUri(context: Context, uri: Uri): Boolean {
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime.startsWith("video/", ignoreCase = true)) return true
        return context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (!c.moveToFirst()) false
            else {
                val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                val display = if (idx >= 0) c.getString(idx).orEmpty() else ""
                display.substringAfterLast('.', "").lowercase() in setOf(
                    "mp4", "avi", "mov", "mkv", "flv", "wmv", "3gp"
                )
            }
        } ?: false
    }

    /**
     * 直接发送云湖图片表情：图片已在云湖 CDN 上，无需上传。
     * @param key 发送用的图片 key（如 sticker/xxx.jpg）
     * @param displayUrl 本地展示用的完整 URL（可空，空则用 key 交给 CDN 拼接）
     */
    fun sendStickerImage(key: String, displayUrl: String) {
        val imageKey = com.uno.yhchat.data.model.stickerImageKey(key.ifBlank { displayUrl })
        if (imageKey.isBlank()) return
        val msgId = UUID.randomUUID().toString().replace("-", "")
        val pending = ChatMessage(
            msgId = msgId,
            chatId = chatId,
            sender = Sender(type = 1, avatarUrl = _uiState.value.myAvatarUrl),
            direction = "right",
            contentType = CONTENT_TYPE_IMAGE,
            content = MessageContent(imageUrl = displayUrl.ifBlank { imageKey }),
            sendTimestampMs = System.currentTimeMillis(),
            msgSeq = Long.MAX_VALUE,
            isSending = true
        )
        freshMessageIds.add(msgId)
        _uiState.update {
            it.copy(messages = it.messages + pending, lastSentMsgId = msgId)
        }
        dispatchImage(msgId, imageKey)
    }

    /** 消费一次 toast（UI 显示后置空） */
    fun consumeToast() {
        _uiState.update { it.copy(toast = null) }
    }

    /** 失败的自己消息重发 */
    fun resend(message: ChatMessage) {
        if (message.isSending) return
        updateMessage(message.msgId) { it.copy(isSending = true, isFailed = false) }
        dispatch(message.msgId, message.content.text, contentType = message.contentType)
    }

    private fun dispatch(
        msgId: String,
        text: String,
        quoteMsgId: String? = null,
        quoteText: String? = null,
        quoteImageUrl: String? = null,
        contentType: Int = CONTENT_TYPE_TEXT,
        instructionId: Long? = null,
        formJson: String? = null
    ) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                // 引用：parent_id=被引用消息 id；引用文本/缩略图放进 Content 的
                // parent(字段8)/parent_img_url(字段16)。服务端会据此下发，
                // 历史与 WS 才能解析出引用卡片（此前只发 parent_id 导致引用不显示）。
                val contentBuilder = Content.newBuilder().setText(text)
                if (!quoteText.isNullOrBlank()) contentBuilder.setParent(quoteText)
                if (!quoteImageUrl.isNullOrBlank()) contentBuilder.setParentImgUrl(quoteImageUrl)
                if (!formJson.isNullOrBlank()) contentBuilder.setFormJson(formJson)
                val builder = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(contentType)
                    .setContent(contentBuilder.build())
                if (!quoteMsgId.isNullOrBlank()) builder.setParentId(quoteMsgId)
                instructionId?.let(builder::setInstructionId)
                val payload = builder.build()

                val response = ApiClient.apiService.sendMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes()
                    ?: throw IOException("发送响应为空")

                val seq = ProtoDecoder.decodeMsgSend(bytes).getOrThrow()
                updateMessage(msgId) {
                    it.copy(msgSeq = seq, isSending = false, isFailed = false)
                }
            } catch (e: SessionExpiredException) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
                handleSessionExpired()
            } catch (e: Exception) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
            }
        }
    }

    /** 发送图片消息：Content 字段 9（接收协议里的 sticker_url / 发送协议里的 image）= 七牛 key，content_type = 2 */
    private fun dispatchImage(msgId: String, imageKey: String) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(CONTENT_TYPE_IMAGE)
                    .setContent(Content.newBuilder().setStickerUrl(imageKey).build())
                    .build()

                val response = ApiClient.apiService.sendMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes() ?: throw IOException("发送响应为空")
                val seq = ProtoDecoder.decodeMsgSend(bytes).getOrThrow()
                updateMessage(msgId) { it.copy(msgSeq = seq, isSending = false, isFailed = false) }
            } catch (e: SessionExpiredException) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
                handleSessionExpired()
            } catch (e: Exception) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
            }
        }
    }

    /**
     * 发送文件消息：content.file_name(4) / file_url(5) / file_size(18)，content_type = 4。
     * file_url 填七牛 key，展示端由 fileDisplayUrl 拼文件 CDN 域名。
     */
    private fun dispatchFile(msgId: String, fileKey: String, fileName: String, fileSize: Long) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val contentBuilder = Content.newBuilder()
                    .setFileName(fileName)
                    .setFileUrl(fileKey)
                    .setFileSize(fileSize)
                val payload = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(CONTENT_TYPE_FILE)
                    .setContent(contentBuilder.build())
                    .build()

                val response = ApiClient.apiService.sendMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes() ?: throw IOException("发送响应为空")
                val seq = ProtoDecoder.decodeMsgSend(bytes).getOrThrow()
                updateMessage(msgId) { it.copy(msgSeq = seq, isSending = false, isFailed = false) }
            } catch (e: SessionExpiredException) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
                handleSessionExpired()
            } catch (e: Exception) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
            }
        }
    }

    /** 发送视频消息：Content 字段 19（video_url）= 七牛 key，content_type = 10 */
    private fun dispatchVideo(msgId: String, videoKey: String) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(CONTENT_TYPE_VIDEO)
                    .setContent(Content.newBuilder().setVideoUrl(videoKey).build())
                    .build()

                val response = ApiClient.apiService.sendMessage(
                    token,
                    payload.toByteArray().toRequestBody(PROTO_MEDIA_TYPE)
                )
                if (response.code() == 401 || response.code() == 403) throw SessionExpiredException()
                if (!response.isSuccessful) throw IOException("HTTP ${response.code()}")

                val bytes = response.body()?.bytes() ?: throw IOException("发送响应为空")
                val seq = ProtoDecoder.decodeMsgSend(bytes).getOrThrow()
                updateMessage(msgId) { it.copy(msgSeq = seq, isSending = false, isFailed = false) }
            } catch (e: SessionExpiredException) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
                handleSessionExpired()
            } catch (e: Exception) {
                updateMessage(msgId) { it.copy(isSending = false, isFailed = true) }
            }
        }
    }

    private fun updateMessage(msgId: String, block: (ChatMessage) -> ChatMessage) {
        _uiState.update { state ->
            val index = state.messages.indexOfFirst { it.msgId == msgId }
            if (index < 0) return@update state
            val list = state.messages.toMutableList()
            list[index] = block(list[index])
            state.copy(messages = list)
        }
    }

    private fun handleSessionExpired() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.update { it.copy(isLoading = false, sessionExpired = true) }
        }
    }

    // ------------------------------------------------------------
    // 编辑历史：POST /v1/msg/list-message-edit-record（JSON）
    // contentOld 是转义 JSON 字符串（如 {"text":"旧内容"}），二次解析取 text。
    // ------------------------------------------------------------
    suspend fun loadEditHistory(msgId: String): List<EditHistoryEntry> {
        val token = tokenDataStore.tokenFlow.firstOrNull() ?: return emptyList()
        return try {
            val response = ApiClient.apiService.listMessageEditRecord(
                token,
                EditRecordRequest(msgId = msgId)
            )
            if (!response.isSuccessful) return emptyList()
            val items = response.body()?.data?.list.orEmpty()
            items.map { item ->
                // contentOld 是转义后的 JSON；字段名兼容官方 snake_case 与客户端 camelCase。
                val obj = runCatching {
                    Json.parseToJsonElement(item.contentOld).jsonObject
                }.getOrNull()
                // 单个字段类型异常不能拖垮整条历史，逐字段兜底
                fun field(vararg names: String): String = names.firstNotNullOfOrNull { name ->
                    runCatching {
                        obj?.get(name)?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    }.getOrNull()
                }.orEmpty()
                // buttons 可能是「JSON 字符串」也可能是「数组对象」，两种形态都兼容
                val buttonsRaw = runCatching {
                    when (val el = obj?.get("buttons")) {
                        null -> ""
                        is kotlinx.serialization.json.JsonPrimitive -> el.content
                        else -> el.toString()   // JsonArray / JsonObject → 直接给 parseMessageButtons
                    }
                }.getOrDefault("")
                EditHistoryEntry(
                    contentType = item.contentType,
                    text = field("text"),
                    imageUrl = field("imageUrl", "image_url"),
                    expressionId = field("expressionId", "expression_id"),
                    buttons = parseMessageButtons(buttonsRaw),
                    timeMs = item.msgTime
                )
            }.sortedBy { it.timeMs }   // 按编辑时间升序：最早的版本排在最前（版本 1 = 最早）
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        /** ContentType.CONTENT_TYPE_TEXT */
        const val CONTENT_TYPE_TEXT = 1

        /** ContentType.CONTENT_TYPE_IMAGE */
        const val CONTENT_TYPE_IMAGE = 2

        /** ContentType.CONTENT_TYPE_FILE */
        const val CONTENT_TYPE_FILE = 4
        /** ContentType.CONTENT_TYPE_FORM —— 自定义输入指令表单 */
        const val CONTENT_TYPE_FORM = 5

        /** ContentType.CONTENT_TYPE_VIDEO */
        const val CONTENT_TYPE_VIDEO = 10

        /** ContentType.CONTENT_TYPE_TIP —— 撤回后原地变成一条提示 */
        const val CONTENT_TYPE_TIP = 9

        /** 每次加载更早历史消息的条数 */
        const val PAGE_SIZE = 50

        val PROTO_MEDIA_TYPE = "application/x-protobuf".toMediaType()
    }
}

/**
 * 一条编辑历史：编辑「之前」的消息快照。
 *
 * [contentType] 用云湖 ContentType 枚举值，[text]/[imageUrl]/[expressionId] 等
 * 从 contentOld（转义 JSON）里按类型提取，供弹窗按消息类型还原展示。
 */
data class EditHistoryEntry(
    val contentType: Int = 1,
    val text: String = "",
    val imageUrl: String = "",
    val expressionId: String = "",
    val buttons: List<ButtonRow> = emptyList(),
    val timeMs: Long = 0L
)

/**
 * 长按消息后待引用的目标（输入框上方的引用条展示用）。
 * [preview] 优先取文本，无文本时展示「[图片]」。
 */
data class QuoteTarget(
    val msgId: String,
    val senderName: String,
    val text: String,
    val imageUrl: String = ""
) {
    val preview: String get() = text.ifBlank { if (imageUrl.isNotBlank()) "[图片]" else "" }
}
