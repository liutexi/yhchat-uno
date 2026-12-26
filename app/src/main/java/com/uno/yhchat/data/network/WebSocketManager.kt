// ============================================================
// Uno — WebSocketManager.kt
// 云湖实时通道（wss://chat-ws-go.jwzhd.com/ws）。
//
// 协议（对齐官方客户端）：
//   1) onOpen 后发 JSON 登录帧：{seq, cmd:"login", data:{userId,token,platform,deviceId}}
//   2) 每 15s 发 {seq, cmd:"heartbeat"}，收到 heartbeat_ack 才算活着；
//      超过 45s 没回执就判定假死并重连
//   3) 二进制帧先用 HeartbeatAck 解出 INFO.cmd，再按 cmd 解 push_message /
//      edit_message / stream_message
//   4) 断线指数退避重连（1s → 2s → 4s … 上限 30s），connect 超时 10s
//
// 单例：整个进程只保留一条连接，UI 通过 events / state 两个流消费。
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.BuildConfig
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import com.uno.yhchat.proto.ws.BotBoardMessage
import com.uno.yhchat.proto.ws.EditMessage
import com.uno.yhchat.proto.ws.HeartbeatAck
import com.uno.yhchat.proto.ws.PushMessage
import com.uno.yhchat.proto.ws.StreamMessage
import com.uno.yhchat.proto.ws.WsMsg
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class WebSocketManager private constructor() {

    companion object {
        private const val PLATFORM = "android"
        private const val HEARTBEAT_INTERVAL_MS = 15_000L
        private const val HEARTBEAT_TIMEOUT_MS = 45_000L
        private const val CONNECT_TIMEOUT_MS = 10_000L

        @Volatile
        private var instance: WebSocketManager? = null

        fun getInstance(): WebSocketManager =
            instance ?: synchronized(this) {
                instance ?: WebSocketManager().also { instance = it }
            }
    }

    // 复用 API 层的连接池；readTimeout=0 是长连接的前提，靠心跳判活
    private val client: OkHttpClient by lazy {
        ApiClient.okHttp().newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .pingInterval(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var socket: WebSocket? = null
    @Volatile private var connected = false
    @Volatile private var lastAckAt = 0L

    /** 每次建连自增：旧连接的回调一律丢弃，避免老连接把新连接踢掉 */
    @Volatile private var generation = 0
    @Volatile private var shouldRun = false

    private var reconnectJob: Job? = null
    private var heartbeatJob: Job? = null
    private var watchdogJob: Job? = null
    private var attempts = 0

    private var userId: String = ""
    private var token: String = ""
    private var deviceId: String = ""

    private val _state = MutableStateFlow<WsState>(WsState.Disconnected)
    val state: StateFlow<WsState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<WsEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<WsEvent> = _events.asSharedFlow()

    // ------------------------------------------------------------
    // 连接管理
    // ------------------------------------------------------------

    /** 建立/更新连接；凭证没变且已在跑就什么都不做 */
    @Synchronized
    fun connect(userId: String, token: String, deviceId: String) {
        if (token.isBlank()) return
        val same = shouldRun && this.userId == userId && this.token == token &&
                this.deviceId == deviceId
        if (same) return
        this.userId = userId
        this.token = token
        this.deviceId = deviceId
        shouldRun = true
        attempts = 0
        restart()
    }

    /** 主动断开（退出登录 / 关闭实时消息），不再重连 */
    @Synchronized
    fun disconnect() {
        shouldRun = false
        generation++          // 让所有在途回调失效
        attempts = 0
        reconnectJob?.cancel()
        reconnectJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        stopHeartbeat()
        runCatching { socket?.close(1000, "bye") }
        socket = null
        connected = false
        _state.value = WsState.Disconnected
    }

    private fun restart() {
        generation++
        reconnectJob?.cancel()
        reconnectJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        stopHeartbeat()
        runCatching { socket?.cancel() }
        socket = null
        connected = false
        openSocket()
    }

    private fun openSocket() {
        if (!shouldRun) return
        val gen = ++generation
        _state.value = WsState.Connecting

        val request = Request.Builder()
            .url(BuildConfig.YHCHAT_WS_BASE)
            .build()

        socket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (gen != generation) {
                    webSocket.close(1000, "stale")
                    return
                }
                connected = true
                attempts = 0
                lastAckAt = System.currentTimeMillis()
                watchdogJob?.cancel()
                _state.value = WsState.Connected
                sendLogin(webSocket)
                startHeartbeat()
                _events.tryEmit(WsEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (gen != generation) return
                handleText(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                if (gen != generation) return
                handleBinary(bytes.toByteArray())
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                // 交给 onClosed 统一处理
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (gen != generation) return
                onLost("连接已关闭（$code）")
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (gen != generation) return
                onLost(t.message ?: "网络异常")
            }
        })

        // 有些网络下 TCP 能连上但 TLS/升级握手一直挂着，这里兜一个超时
        watchdogJob = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            if (gen == generation && !connected) {
                generation++
                runCatching { socket?.cancel() }
                socket = null
                _state.value = WsState.Failed("连接超时")
                scheduleReconnect()
            }
        }
    }

    @Synchronized
    private fun onLost(reason: String) {
        generation++
        connected = false
        watchdogJob?.cancel()
        stopHeartbeat()
        socket = null
        _state.value = WsState.Failed(reason)
        _events.tryEmit(WsEvent.Disconnected)
        scheduleReconnect()
    }

    @Synchronized
    private fun scheduleReconnect() {
        if (!shouldRun || connected) return
        if (reconnectJob?.isActive == true) return
        val attempt = ++attempts
        // 1s、2s、4s、8s、16s，之后固定 30s
        val wait = (1_000L shl minOf(attempt - 1, 5)).coerceAtMost(30_000L)
        reconnectJob = scope.launch {
            delay(wait)
            if (shouldRun && !connected) openSocket()
        }
    }

    // ------------------------------------------------------------
    // 控制帧：登录 / 心跳
    // ------------------------------------------------------------

    private fun sendLogin(ws: WebSocket) {
        val frame = JSONObject().apply {
            put("seq", UUID.randomUUID().toString())
            put("cmd", "login")
            put(
                "data", JSONObject().apply {
                    put("userId", userId)
                    put("token", token)
                    put("platform", PLATFORM)
                    put("deviceId", deviceId)
                }
            )
        }
        ws.send(frame.toString())
    }

    private fun sendHeartbeat() {
        val frame = JSONObject().apply {
            put("seq", UUID.randomUUID().toString())
            put("cmd", "heartbeat")
            put("data", JSONObject())
        }
        socket?.send(frame.toString())
    }

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && connected) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (!connected) break
                if (System.currentTimeMillis() - lastAckAt > HEARTBEAT_TIMEOUT_MS) {
                    // 半开连接：发得出、收不到，主动掐掉重连
                    generation++
                    runCatching { socket?.cancel() }
                    socket = null
                    connected = false
                    stopHeartbeat()
                    _state.value = WsState.Failed("心跳超时")
                    _events.tryEmit(WsEvent.Disconnected)
                    scheduleReconnect()
                    break
                }
                sendHeartbeat()
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    // ------------------------------------------------------------
    // 数据帧解析
    // ------------------------------------------------------------

    private fun handleText(text: String) {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (json.optString("cmd")) {
            "heartbeat_ack" -> lastAckAt = System.currentTimeMillis()
            "invite_apply" -> _events.tryEmit(WsEvent.InviteApply)
        }
    }

    private fun handleBinary(bytes: ByteArray) {
        val cmd = runCatching { HeartbeatAck.parseFrom(bytes).info?.cmd }.getOrNull().orEmpty()
        when (cmd) {
            "heartbeat_ack" -> lastAckAt = System.currentTimeMillis()

            "push_message" -> {
                val msg = runCatching { PushMessage.parseFrom(bytes).data?.msg }.getOrNull()
                if (msg != null) publish(msg, edited = false)
            }

            "edit_message" -> {
                val msg = runCatching { EditMessage.parseFrom(bytes).data?.msg }.getOrNull()
                if (msg != null) publish(msg, edited = true)
            }

            "stream_message" -> {
                val data = runCatching { StreamMessage.parseFrom(bytes).data?.msg }.getOrNull()
                if (data != null && data.msgId.isNotBlank()) {
                    _events.tryEmit(
                        WsEvent.StreamContent(
                            chatId = data.chatId,
                            msgId = data.msgId,
                            content = data.content
                        )
                    )
                }
            }

            "bot_board_message" -> {
                val board = runCatching {
                    BotBoardMessage.parseFrom(bytes).data?.board
                }.getOrNull()
                if (board != null) {
                    _events.tryEmit(
                        WsEvent.BoardUpdate(
                            chatId = board.chatId,
                            chatType = board.chatType,
                            botId = board.botId,
                            botName = board.botName,
                            content = board.content,
                            contentType = board.contentType,
                            lastUpdateTime = board.lastUpdateTime
                        )
                    )
                }
            }
        }
    }

    private fun publish(msg: WsMsg, edited: Boolean) {
        val message = msg.toChatMessage(userId)
        if (message.msgId.isBlank()) return
        when {
            msg.deleteTime > 0 -> _events.tryEmit(
                WsEvent.MessageRecalled(
                    chatId = message.chatId,
                    msgId = message.msgId,
                    actorName = msg.sender?.name.orEmpty()
                )
            )

            edited || msg.editTime > 0 -> _events.tryEmit(WsEvent.MessageEdited(message))
            else -> _events.tryEmit(WsEvent.NewMessage(message))
        }
    }

    private fun WsMsg.toChatMessage(selfId: String): ChatMessage {
        val senderId = sender?.chatId.orEmpty()
        val body = content
        return ChatMessage(
            msgId = msgId,
            chatId = chatId,
            sender = Sender(
                id = senderId,
                name = sender?.name.orEmpty(),
                avatarUrl = sender?.avatarUrl.orEmpty(),
                type = sender?.chatType ?: 1,
                tags = sender?.tagList.orEmpty().map {
                    com.uno.yhchat.data.model.SenderTag(id = it.id, text = it.text, color = it.color)
                }
            ),
            // 自己的消息 WS 也会推回来，用发送者 ID 判断左右
            direction = if (selfId.isNotEmpty() && senderId == selfId) "right" else "left",
            contentType = contentType,
            content = MessageContent(
                text = body?.text.orEmpty(),
                buttons = body?.buttons.orEmpty(),
                // 表情消息只有 sticker_url，同样按图片渲染
                imageUrl = body?.imageUrl?.takeIf { it.isNotBlank() }
                    ?: body?.stickerUrl.orEmpty(),
                fileName = body?.fileName.orEmpty(),
                fileUrl = body?.fileUrl.orEmpty(),
                fileSize = body?.fileSize ?: 0L,
                audioUrl = body?.audioUrl.orEmpty(),
                videoUrl = body?.videoUrl.orEmpty(),
                stickerUrl = body?.stickerUrl.orEmpty(),
                expressionId = body?.expressionId.orEmpty(),
                stickerItemId = body?.stickerItemId ?: 0L,
                stickerPackId = body?.stickerPackId ?: 0L,
                postId = body?.postId.orEmpty(),
                postTitle = body?.postTitle.orEmpty(),
                postContent = body?.postContent.orEmpty(),
                postContentType = body?.postContentType.orEmpty()
            ),
            // 引用信息：WS 帧里字段名与官方一致，直接读取
            quoteMsgId = quoteMsgId,
            quoteMsgText = body?.quoteMsgText.orEmpty(),
            quoteImageUrl = body?.quoteImageUrl.orEmpty(),
            cmdName = instruction?.name?.takeIf { it.isNotBlank() }.orEmpty(),
            sendTimestampMs = timestamp.takeIf { it > 0 } ?: System.currentTimeMillis(),
            msgSeq = msgSeq,
            editTimestampMs = editTime,
            recallTimestampMs = deleteTime
        )
    }

    // ------------------------------------------------------------
    // 对外事件
    // ------------------------------------------------------------

    sealed interface WsEvent {
        data object Connected : WsEvent
        data object Disconnected : WsEvent
        data object InviteApply : WsEvent
        data class NewMessage(val message: ChatMessage) : WsEvent
        data class MessageEdited(val message: ChatMessage) : WsEvent
        data class MessageRecalled(
            val chatId: String,
            val msgId: String,
            val actorName: String
        ) : WsEvent

        data class StreamContent(
            val chatId: String,
            val msgId: String,
            val content: String
        ) : WsEvent

        /** 机器人看板实时更新（bot_board_message） */
        data class BoardUpdate(
            val chatId: String,
            val chatType: Int,
            val botId: String,
            val botName: String,
            val content: String,
            val contentType: Int,
            val lastUpdateTime: Long
        ) : WsEvent
    }

    sealed interface WsState {
        data object Disconnected : WsState
        data object Connecting : WsState
        data object Connected : WsState
        data class Failed(val reason: String) : WsState
    }
}
