// ============================================================
// Uno — WebSocketManager.kt
// 基于 OkHttp WebSocket 的实时消息通道。
// 参考 Yhchat_MD3 的 WebSocketService：
//  1) 连接 wss://chat-ws-go.jwzhd.com/ws（BuildConfig.YHCHAT_WS_BASE 占位）
//  2) onOpen 后发送 JSON 登录帧：{seq, cmd:"login", data:{userId,token,platform,deviceId}}
//  3) 文本帧为 JSON 控制消息；二进制帧为 Protobuf 业务消息（用 ProtoDecoder 解码）
//  4) 心跳 + 断线指数退避重连
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class WebSocketManager(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)   // 长连接禁用读超时，靠心跳保活
        .pingInterval(30, TimeUnit.SECONDS) // OkHttp 自动 ping/pong
        .retryOnConnectionFailure(true)
        .build()
) {
    companion object {
        private const val PLATFORM = "android"
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Volatile private var webSocket: WebSocket? = null
    @Volatile private var isConnected = false
    @Volatile private var shouldReconnect = true
    private var reconnectJob: Job? = null
    private var reconnectAttempts = 0

    // 当前登录凭证（连接时传入）
    private var userId: String = ""
    private var token: String = ""
    private var deviceId: String = ""

    // ---------------- 对外暴露的事件流 ----------------

    private val _messages = MutableSharedFlow<WsEvent>(extraBufferCapacity = 100)
    val messages: SharedFlow<WsEvent> = _messages.asSharedFlow()

    private val _connectionState = MutableSharedFlow<WsState>(replay = 1, extraBufferCapacity = 4)
    val connectionState: SharedFlow<WsState> = _connectionState.asSharedFlow()

    /** 建立连接。userId/token 来自登录成功后 DataStore 中的值 */
    fun connect(userId: String, token: String, deviceId: String = "") {
        this.userId = userId
        this.token = token
        this.deviceId = deviceId.ifEmpty { UUID.randomUUID().toString().replace("-", "") }
        shouldReconnect = true
        openSocket()
    }

    private fun openSocket() {
        val request = Request.Builder()
            .url(BuildConfig.YHCHAT_WS_BASE)   // wss://chat-ws-go.jwzhd.com/ws 占位
            .build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: okhttp3.Response) {
                isConnected = true
                reconnectAttempts = 0
                sendLoginFrame(ws)
                scope.launch { _connectionState.emit(WsState.Connected) }
            }

            override fun onMessage(ws: WebSocket, text: String) {
                // 文本帧：JSON 控制消息（连接确认、心跳 ack、系统通知等）
                handleTextFrame(text)
            }

            override fun onMessage(ws: WebSocket, bytes: ByteString) {
                // 二进制帧：Protobuf 业务消息，交由 ProtoDecoder 解码
                runCatching { ProtoDecoder.decodeMessageList(bytes.toByteArray()) }
                    .onSuccess { result ->
                        result.onSuccess { list ->
                            // 一帧可能包含多条消息，整批一次性投递（NewMessages 接收的是 List）
                            if (list.isNotEmpty()) {
                                scope.launch { _messages.emit(WsEvent.NewMessages(list)) }
                            }
                        }
                    }
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: okhttp3.Response?) {
                isConnected = false
                scope.launch { _connectionState.emit(WsState.Error(t.message ?: "WebSocket 失败")) }
                scheduleReconnect()
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                isConnected = false
                scope.launch { _connectionState.emit(WsState.Disconnected) }
                scheduleReconnect()
            }
        })
    }

    /** 登录帧：JSON 格式，参考 Yhchat_MD3 的 cmd=login 报文 */
    private fun sendLoginFrame(ws: WebSocket) {
        val payload = JSONObject().apply {
            put("userId", userId)
            put("token", token)
            put("platform", PLATFORM)
            put("deviceId", deviceId)
        }
        val frame = JSONObject().apply {
            put("seq", UUID.randomUUID().toString().replace("-", ""))
            put("cmd", "login")
            put("data", payload)
        }
        ws.send(frame.toString())
    }

    /** 处理文本控制帧：把原始 JSON 透出，UI/上层可按需解析 */
    private fun handleTextFrame(text: String) {
        runCatching {
            val json = JSONObject(text)
            val cmd = json.optString("cmd", "")
            scope.launch { _messages.emit(WsEvent.RawText(cmd, text)) }
        }
    }

    /** 指数退避重连（2s → 4s → 8s … 上限 30s） */
    private fun scheduleReconnect() {
        if (!shouldReconnect || reconnectJob?.isActive == true) return
        val attempt = ++reconnectAttempts
        val delayMs = (2000L * (1L shl minOf(attempt - 1, 4))).coerceAtMost(30_000L)
        reconnectJob = scope.launch {
            delay(delayMs)
            if (shouldReconnect && !isConnected) openSocket()
        }
    }

    /** 主动断开（退出登录时调用），不再重连 */
    fun disconnect() {
        shouldReconnect = false
        reconnectJob?.cancel()
        webSocket?.close(1000, "bye")
        webSocket = null
        isConnected = false
    }

    /** WebSocket 事件（供 UI/Repository 收集） */
    sealed interface WsEvent {
        data class NewMessages(val messages: List<com.uno.yhchat.data.model.ChatMessage>) : WsEvent
        data class RawText(val cmd: String, val raw: String) : WsEvent
    }

    /** 连接状态 */
    sealed interface WsState {
        data object Connected : WsState
        data object Disconnected : WsState
        data class Error(val message: String) : WsState
    }
}
