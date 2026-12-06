// ============================================================
// Uno — ChatViewModel.kt
// 单会话消息：拉取历史（POST /v1/msg/list-message-by-seq）+ 发送（POST /v1/msg/send-message）
// 都是 Protobuf 二进制。发送用乐观更新：先本地插入"发送中"，回执后补 msgSeq。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.ListMsgBySeqRequest
import com.uno.yhchat.proto.MsgSendRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

class ChatViewModel(
    private val tokenDataStore: TokenDataStore,
    private val chatId: String,
    private val chatType: Int
) : ViewModel() {

    data class UiState(
        val isLoading: Boolean = true,
        val messages: List<ChatMessage> = emptyList(),
        val error: String? = null,
        val sessionExpired: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    /** 拉最近一页消息（msg_start = 0，服务端返回最新的一批） */
    fun loadMessages() {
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

                _uiState.update {
                    it.copy(isLoading = false, messages = messages, error = null)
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

    /** 发送文本消息 */
    fun sendText(text: String) {
        val body = text.trim()
        if (body.isEmpty()) return

        val msgId = UUID.randomUUID().toString().replace("-", "")
        val pending = ChatMessage(
            msgId = msgId,
            sender = Sender(type = 1),
            direction = "right",
            contentType = CONTENT_TYPE_TEXT,
            content = MessageContent(text = body),
            sendTimestampMs = System.currentTimeMillis(),
            // 本地消息排到最后，服务端回 seq 后再校准
            msgSeq = Long.MAX_VALUE,
            isSending = true
        )

        _uiState.update { it.copy(messages = it.messages + pending) }
        dispatch(msgId, body)
    }

    /** 失败的自己消息重发 */
    fun resend(message: ChatMessage) {
        if (message.isSending) return
        updateMessage(message.msgId) { it.copy(isSending = true, isFailed = false) }
        dispatch(message.msgId, message.content.text)
    }

    private fun dispatch(msgId: String, text: String) {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.tokenFlow.firstOrNull()
                if (token.isNullOrBlank()) throw SessionExpiredException()

                val payload = MsgSendRequest.newBuilder()
                    .setMsgId(msgId)
                    .setChatId(chatId)
                    .setChatTypeValue(chatType)
                    .setContentTypeValue(CONTENT_TYPE_TEXT)
                    .setContent(Content.newBuilder().setText(text).build())
                    .build()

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

    private fun updateMessage(msgId: String, block: (ChatMessage) -> ChatMessage) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.msgId == msgId) block(it) else it
                }
            )
        }
    }

    private fun handleSessionExpired() {
        viewModelScope.launch {
            tokenDataStore.clear()
            _uiState.update { it.copy(isLoading = false, sessionExpired = true) }
        }
    }

    companion object {
        /** ContentType.CONTENT_TYPE_TEXT */
        const val CONTENT_TYPE_TEXT = 1

        val PROTO_MEDIA_TYPE = "application/x-protobuf".toMediaType()
    }
}
