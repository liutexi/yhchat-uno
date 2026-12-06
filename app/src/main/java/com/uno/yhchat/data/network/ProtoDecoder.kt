// ============================================================
// Uno — ProtoDecoder.kt
// Protobuf 解码：把服务器返回的二进制字节流转成领域模型。
// 生成类来自 app/src/main/proto/yhchat.proto（package com.uno.yhchat.proto）
// ============================================================
package com.uno.yhchat.data.network

import com.google.protobuf.InvalidProtocolBufferException
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.ListMsgResponse
import com.uno.yhchat.proto.Sender as SenderProto
import com.uno.yhchat.proto.UserInfo as UserInfoProto

object ProtoDecoder {

    /**
     * 解码 GET /v1/user/info 的响应体 → UserInfo
     * @param bytes 响应体字节数组
     */
    fun decodeUserInfo(bytes: ByteArray): Result<UserInfo> = runCatching {
        val d = UserInfoProto.parseFrom(bytes).data
        UserInfo(
            id = d.id,
            name = d.name,
            avatarUrl = d.avatarUrl,
            phone = d.phone,
            email = d.email,
            isVip = d.isVip,
            coin = d.coin
        )
    }

    /**
     * 解码 POST /v1/msg/list-message-by-seq 的响应体 → 消息列表
     */
    fun decodeMessageList(bytes: ByteArray): Result<List<ChatMessage>> = runCatching {
        ListMsgResponse.parseFrom(bytes).dataList.map { it.toChatMessage() }
    }

    /** ListMsgResponse.MsgData → ChatMessage 领域模型 */
    private fun ListMsgResponse.MsgData.toChatMessage(): ChatMessage = ChatMessage(
        msgId = msgId,
        sender = sender.toSender(),
        direction = direction,
        contentType = contentType.number,
        content = content.toMessageContent(),
        sendTimestampMs = sendTimestampMs,
        msgSeq = msgSeq
    )

    private fun SenderProto.toSender(): Sender = Sender(
        id = senderId,
        name = senderNickname,
        avatarUrl = senderAvatarUrl,
        type = senderTypeValue
    )

    private fun Content.toMessageContent(): MessageContent = MessageContent(
        text = text,
        imageUrl = imageUrl,
        fileName = fileName,
        fileUrl = fileUrl,
        audioUrl = audioUrl,
        videoUrl = videoUrl
    )

    /** 工具：判断解析失败是否因为字节流非法 */
    fun isInvalidProto(e: Throwable): Boolean = e is InvalidProtocolBufferException
}
