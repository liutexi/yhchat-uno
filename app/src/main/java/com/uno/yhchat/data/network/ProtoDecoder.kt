// ============================================================
// Uno — ProtoDecoder.kt
// Protobuf 解码：把服务器返回的二进制字节流转成领域模型。
// 生成类来自 app/src/main/proto/yhchat.proto（package com.uno.yhchat.proto）
// ============================================================
package com.uno.yhchat.data.network

import com.google.protobuf.InvalidProtocolBufferException
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.model.ContactGroup
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.data.model.MessageContent
import com.uno.yhchat.data.model.Sender
import com.uno.yhchat.data.model.SenderTag
import com.uno.yhchat.data.model.UnoInstruction
import com.uno.yhchat.data.model.UserInfo
import com.uno.yhchat.proto.AddressBookListResponse
import com.uno.yhchat.proto.BotInstructionListResponse
import com.uno.yhchat.proto.GroupBotListResponse
import com.uno.yhchat.proto.CommonResponse
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.ConversationListResponse
import com.uno.yhchat.proto.GetSelfMedal
import com.uno.yhchat.proto.GetUserResponse
import com.uno.yhchat.proto.ListMsgResponse
import com.uno.yhchat.proto.MsgSendResponse
import com.uno.yhchat.proto.Sender as SenderProto
import com.uno.yhchat.proto.UserInfo as UserInfoProto

/** 用户详情补充数据：在线天数 + 勋章（供「我的」页使用） */
data class UserExtras(
    val id: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val medals: List<String> = emptyList(),
    val onlineDay: Int = 0,
    val continuousOnlineDay: Int = 0,
    val isVip: Boolean = false,
    val vipStatus: Int = 0,
    val ipGeo: String = "",
    val introduction: String = "",
    val gender: Int = 0,
    val city: String = "",
    val registerTime: String = ""
)

object ProtoDecoder {

    /**
     * 解码 POST /v1/user/get-user 的响应体 → 在线天数 + 勋章
     */
    fun decodeUserDetail(bytes: ByteArray): Result<UserExtras> = runCatching {
        val response = GetUserResponse.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1 && header.codeValue != 0) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "获取用户详情失败（code=${header.codeValue}）"
            )
        }
        val d = response.data
        UserExtras(
            id = d.id,
            name = d.name,
            avatarUrl = d.avatarUrl,
            medals = d.medalList.map { it.name }.filter { it.isNotBlank() },
            onlineDay = d.onlineDay,
            continuousOnlineDay = d.continuousOnlineDay,
            isVip = d.isVip,
            vipStatus = d.vipStatusValue,
            ipGeo = d.ipGeo,
            introduction = d.profileInfo.introduction,
            gender = d.profileInfo.gender,
            city = d.profileInfo.city,
            registerTime = d.registerTime
        )
    }

    /**
     * 解码 POST /v1/user/medal 的响应体 → 勋章名列表（get-user 失败时的兜底）
     */
    fun decodeSelfMedal(bytes: ByteArray): Result<List<String>> = runCatching {
        val response = GetSelfMedal.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        response.medalList.map { it.name }.filter { it.isNotBlank() }
    }

    /**
     * 解码 GET /v1/user/info 的响应体 → UserInfo
     * @param bytes 响应体字节数组
     */
    fun decodeUserInfo(bytes: ByteArray): Result<UserInfo> = runCatching {
        val response = UserInfoProto.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "获取用户信息失败（code=${header.codeValue}）"
            )
        }
        val d = response.data
        UserInfo(
            id = d.id,
            name = d.name,
            avatarUrl = d.avatarUrl,
            phone = d.phone,
            email = d.email,
            isVip = d.isVip,
            vipStatus = d.vipStatusValue,
            vipExpiredTimestamp = d.vipExpiredTimestamp,
            coin = d.coin,
            invitationCode = d.invitationCode
        )
    }

    /**
     * 解码 POST /v1/msg/list-message-by-seq 的响应体 → 消息列表
     */
    fun decodeMessageList(bytes: ByteArray): Result<List<ChatMessage>> = runCatching {
        val response = ListMsgResponse.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "拉取消息失败（code=${header.codeValue}）"
            )
        }
        response.dataList.map { it.toChatMessage() }
    }

    /**
     * 解码只返回 CommonResponse（header）的接口：编辑消息 / 撤回消息。
     * code=1 视为成功，code=2 登录过期，其它失败。
     */
    fun decodeCommonResponse(bytes: ByteArray): Result<Unit> = runCatching {
        val header = CommonResponse.parseFrom(bytes).header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1 && header.codeValue != 0) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "操作失败（code=${header.codeValue}）"
            )
        }
    }

    /**
     * 解码 POST /v1/msg/send-message 的响应体 → 服务端分配的消息序号
     */
    fun decodeMsgSend(bytes: ByteArray): Result<Long> = runCatching {
        val response = MsgSendResponse.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "发送失败（code=${header.codeValue}）"
            )
        }
        response.sequence
    }

    /** ListMsgResponse.MsgData → ChatMessage 领域模型 */
    private fun ListMsgResponse.MsgData.toChatMessage(): ChatMessage = ChatMessage(
        msgId = msgId,
        sender = sender.toSender(),
        direction = direction,
        contentType = contentType.number,
        content = content.toMessageContent(),
        // 引用：quote_msg_id 在 MsgData 字段 9；引用文本/图片在本协议 Content 里
        // 被命名为 parent / parentImgUrl（字段号 8/16 与官方 quote_msg_text/
        // quote_image_url 一致，wire 兼容，服务端下发的值就落在这两个字段）。
        quoteMsgId = quoteMsgId,
        quoteMsgText = content.parent,
        quoteImageUrl = content.parentImgUrl,
        cmdName = cmd?.name?.takeIf { it.isNotBlank() }.orEmpty(),
        sendTimestampMs = sendTimestampMs,
        msgSeq = msgSeq,
        editTimestampMs = editTimestamp,
        recallTimestampMs = recallTimestamp
    )

    private fun SenderProto.toSender(): Sender = Sender(
        id = senderId,
        name = senderNickname,
        avatarUrl = senderAvatarUrl,
        type = senderTypeValue,
        tags = tagList.map { SenderTag(id = it.id, text = it.text, color = it.color) }
    )

    private fun Content.toMessageContent(): MessageContent {
        val sticker = stickerUrl
        return MessageContent(
            text = text,
            buttons = buttons,
            formJson = formJson,
            // 表情消息可能只有 sticker_url，与 image_url 合并成可展示地址
            imageUrl = imageUrl.ifBlank { sticker },
            fileName = fileName,
            fileUrl = fileUrl,
            fileSize = fileSize,
            audioUrl = audioUrl,
            videoUrl = videoUrl,
            stickerUrl = sticker,
            expressionId = expressionId,
            stickerItemId = stickerItemId,
            stickerPackId = stickerPackId,
            postId = postId,
            postTitle = postTitle,
            postContent = postContent,
            postContentType = postContentType,
            postImageUrls = postImageUrlList
        )
    }

    /**
     * 解码 POST /v1/conversation/list 的响应体 → 会话列表（按最后消息时间倒序）
     */
    fun decodeConversationList(bytes: ByteArray): Result<List<Conversation>> = runCatching {
        val response = ConversationListResponse.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "获取会话列表失败（code=${header.codeValue}）"
            )
        }
        response.dataList
            .map { it.toConversation() }
            .sortedByDescending { it.lastMessageTime }
    }

    /** ConversationListResponse.Data → Conversation 领域模型 */
    private fun ConversationListResponse.Data.toConversation(): Conversation = Conversation(
        chatId = chatId,
        chatType = chatTypeValue,
        // 群/好友可能设了备注，优先展示备注名
        name = remark.takeIf { it.isNotBlank() } ?: name,
        avatarUrl = avatarUrl,
        lastMessage = chatContent,
        // send_timestamp 是秒，timestamp_ms 是毫秒；优先用消息发送时间
        lastMessageTime = if (sendTimestamp > 0) sendTimestamp * 1000 else timestampMs,
        unreadCount = unreadMsg,
        isAt = at,
        isDoNotDisturb = doNotDisturb,
        certificationLevel = certificationLevel
    )

    /**
     * 解码 POST /v1/friend/address-book-list 的响应体 → 通讯录分组列表
     * 服务端按「用户 / 我加入的群聊 / 机器人」分组返回；这里保留分组结构，
     * 并按标题推断 chatType 供 UI 区分图标与跳转。
     */
    fun decodeAddressBook(bytes: ByteArray): Result<List<ContactGroup>> = runCatching {
        val response = AddressBookListResponse.parseFrom(bytes)
        val header = response.header
        if (header.codeValue == 2) throw SessionExpiredException()
        if (header.codeValue != 1) {
            throw IllegalStateException(
                header.message.takeIf { it.isNotBlank() } ?: "获取通讯录失败（code=${header.codeValue}）"
            )
        }
        response.dataList.map { group ->
            val inferredType = when {
                group.listName.contains("群") -> 2
                group.listName.contains("机器人") || group.listName.contains("bot", true) -> 3
                else -> 1
            }
            ContactGroup(
                title = group.listName.ifBlank { "联系人" },
                contacts = group.dataList.map { c ->
                    Contact(
                        chatId = c.chatId,
                        chatType = inferredType,
                        name = c.name,
                        avatarUrl = c.avatarUrl,
                        permissionLevel = c.permissionLevel,
                        isDoNotDisturb = c.noDisturb
                    )
                }
            )
        }.filter { it.contacts.isNotEmpty() }
    }

    /**
     * 解码 POST /v1/group/bot-list 中的指令列表 → UnoInstruction。
     * 提供指令类型、提示文字、默认文字与表单 JSON（与权限列表按 id 合并）。
     */
    fun decodeGroupBotInstructions(bytes: ByteArray): Result<List<UnoInstruction>> = runCatching {
        val response = GroupBotListResponse.parseFrom(bytes)
        val status = response.status
        if (status.codeValue == 2) throw SessionExpiredException()
        if (status.codeValue != 1 && status.codeValue != 0) {
            throw IllegalStateException(
                status.message.takeIf { it.isNotBlank() } ?: "获取群指令失败（code=${status.codeValue}）"
            )
        }
        response.instructionList.map { item ->
            UnoInstruction(
                id = item.id,
                name = item.name,
                desc = item.desc,
                botId = item.botId,
                botName = item.botName,
                type = item.type,
                hintText = item.hintText,
                defaultText = item.defaultText,
                form = item.form,
                sort = item.sort.toInt()
            )
        }
    }

    /**
     * 解码 POST /v1/instruction/list 的响应体 → 机器人私聊指令列表。
     */
    fun decodeBotInstructions(bytes: ByteArray): Result<List<UnoInstruction>> = runCatching {
        val response = BotInstructionListResponse.parseFrom(bytes)
        val status = response.status
        if (status.code == 2L) throw SessionExpiredException()
        if (status.code != 1L && status.code != 0L) {
            throw IllegalStateException(
                status.msg.takeIf { it.isNotBlank() } ?: "获取机器人指令失败（code=${status.code}）"
            )
        }
        response.dataList.map { item ->
            UnoInstruction(
                id = item.commandId.toLong(),
                name = item.commandName,
                desc = item.commandDescription,
                botId = item.botId,
                type = item.instructionType.toInt(),
                defaultText = item.defaultText,
                form = item.botSettingsJson
            )
        }
    }

    /** 工具：判断解析失败是否因为字节流非法 */
    fun isInvalidProto(e: Throwable): Boolean = e is InvalidProtocolBufferException
}
