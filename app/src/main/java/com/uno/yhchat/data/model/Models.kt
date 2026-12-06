// ============================================================
// Uno — Models.kt
// 核心 Data Class：UI / 领域层模型（与 proto 生成类解耦）
// JSON 接口模型用 Kotlinx Serialization；proto 模型由 .proto 生成
// ============================================================
package com.uno.yhchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// ------------------------------------------------------------
// 一、JSON 接口模型（登录 / Token）
// 参考 yhchatAPI/src/api/v1/user.md 的真实请求/响应结构
// ------------------------------------------------------------

/** 邮箱密码登录请求：POST /v1/user/email-login */
@Serializable
data class EmailLoginRequest(
    val email: String,
    val password: String,
    @SerialName("deviceId") val deviceId: String,
    val platform: String = "android"
)

/** 短信验证码登录请求：POST /v1/user/verification-login */
@Serializable
data class VerificationLoginRequest(
    val mobile: String,
    val captcha: String,
    @SerialName("deviceId") val deviceId: String,
    val platform: String = "android"
)

/** 登录响应 data 部分：{ "code":1, "data":{ "token":"..." }, "msg":"success" } */
@Serializable
data class LoginData(
    val token: String = ""
)

/** 通用 JSON 响应包装：兼容 code/msg/data 三段式 */
@Serializable
data class ApiResponse<T>(
    val code: Int = 0,
    val msg: String = "",
    val data: T? = null
) {
    val isSuccess: Boolean get() = code == 1
}

// ------------------------------------------------------------
// 二、领域模型（由 proto 消息映射而来，供 UI 直接使用）
// ------------------------------------------------------------

/** 用户信息：对应 full.proto 的 UserInfo.Data */
data class UserInfo(
    val id: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val phone: String = "",
    val email: String = "",
    val isVip: Boolean = false,
    val coin: Double = 0.0
)

/** 发送者信息：对应 full.proto 的 Sender */
data class Sender(
    val id: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val type: Int = 1
)

/** 消息内容：对应 full.proto 的 Content（只保留 Uno 常用字段） */
data class MessageContent(
    val text: String = "",
    val imageUrl: String = "",
    val fileName: String = "",
    val fileUrl: String = "",
    val audioUrl: String = "",
    val videoUrl: String = ""
)

/** 聊天消息：对应 ListMsgResponse.MsgData，供 ChatScreen 渲染 */
data class ChatMessage(
    val msgId: String = "",
    val sender: Sender = Sender(),
    val direction: String = "left",     // "left" 接收 / "right" 发送
    val contentType: Int = 1,           // ContentType 枚举值，1=文本
    val content: MessageContent = MessageContent(),
    val sendTimestampMs: Long = 0L,
    val msgSeq: Long = 0L,              // proto uint64 在 Java Lite 中映射为 Long
    val isSending: Boolean = false      // 本地发送中的状态（UI 乐观更新用）
) {
    /** 是否为自己发出的消息（靠右、极光青气泡） */
    val isOutgoing: Boolean get() = direction == "right"
}

/** 会话：对应会话列表项（由 last message + chat id 组合） */
data class Conversation(
    val chatId: String = "",
    val chatType: Int = 1,              // ChatType：1=私聊 2=群聊 3=机器人
    val name: String = "",
    val avatarUrl: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,
    val unreadCount: Int = 0,
    val isPinned: Boolean = false
)
