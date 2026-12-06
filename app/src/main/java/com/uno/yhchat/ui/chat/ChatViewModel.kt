// ============================================================
// Uno — ChatViewModel.kt
// 聊天界面状态：
//  - 用 Mock 数据填充消息列表（后续任务接入 WebSocket 实时消息）
//  - 发送消息时追加到底部并标记为发送方（靠右、极光青气泡）
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.lifecycle.ViewModel
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ChatViewModel : ViewModel() {

    private val _messages = MutableStateFlow(mockMessages())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    /** 会话标题（Mock） */
    val conversationTitle: String = "云湖测试群"

    /**
     * 发送消息：构造一条 direction="right" 的消息追加到底部。
     * 后续接入 WebSocket 后，可在此调用 ApiClient.sendMessage 发送 protobuf 报文。
     */
    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val message = ChatMessage(
            msgId = "local-${System.currentTimeMillis()}",
            sender = Sender(id = "me", name = "我"),
            direction = "right",           // 发送方：靠右
            contentType = 1,               // CONTENT_TYPE_TEXT
            content = MessageContent(text = trimmed),
            sendTimestampMs = System.currentTimeMillis(),
            isSending = true
        )
        _messages.value = _messages.value + message
    }

    /** Mock 初始数据：几条接收/发送消息，体现左右气泡布局 */
    private fun mockMessages(): List<ChatMessage> = listOf(
        ChatMessage(
            msgId = "mock-1",
            sender = Sender(id = "u1", name = "星河间"),
            direction = "left",
            content = MessageContent(text = "欢迎使用 Uno for Yhchat 👋"),
            sendTimestampMs = System.currentTimeMillis() - 300_000
        ),
        ChatMessage(
            msgId = "mock-2",
            sender = Sender(id = "u2", name = "Kauid"),
            direction = "left",
            content = MessageContent(text = "极简、轻量、无广告，这才是客户端该有的样子。"),
            sendTimestampMs = System.currentTimeMillis() - 240_000
        ),
        ChatMessage(
            msgId = "mock-3",
            sender = Sender(id = "me", name = "我"),
            direction = "right",
            content = MessageContent(text = "收到，先跑通登录和消息链路。"),
            sendTimestampMs = System.currentTimeMillis() - 180_000
        ),
        ChatMessage(
            msgId = "mock-4",
            sender = Sender(id = "u1", name = "星河间"),
            direction = "left",
            content = MessageContent(text = "WebSocket 实时同步已经在路上，稍等后续版本。"),
            sendTimestampMs = System.currentTimeMillis() - 120_000
        )
    )
}
