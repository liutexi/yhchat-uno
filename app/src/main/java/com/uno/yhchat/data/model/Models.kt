// ============================================================
// Uno — Models.kt
// 核心 Data Class：UI / 领域层模型（与 proto 生成类解耦）
// JSON 接口模型用 Kotlinx Serialization；proto 模型由 .proto 生成
// ============================================================
package com.uno.yhchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull

/** 兼容服务端把布尔标志下发成数字 1 或字符串 "1" 的情况 */
private object IntOrStringSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("IntOrString", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Int {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeInt()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> el.content.toIntOrNull()
                ?: el.intOrNull
                ?: if (el.content.equals("true", true)) 1 else 0
            else -> 0
        }
    }

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeString(value.toString())
    }
}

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

/** 图形验证码：POST /v1/user/captcha */
@Serializable
data class CaptchaData(
    val b64s: String = "",
    val id: String = ""
)

/** 获取短信验证码：POST /v1/verification/get-verification-code */
@Serializable
data class GetVerificationCodeRequest(
    val mobile: String,
    val code: String,
    val id: String,
    @SerialName("captcha_type") val captchaType: String? = null,
    val x: Int? = null,
    val platform: String = "android"
)

/** 手机号验证码注册：POST /v1/user/verification-register（captcha 为短信验证码） */
@Serializable
data class VerificationRegisterRequest(
    val mobile: String,
    val captcha: String,
    val password: String,
    @SerialName("deviceId") val deviceId: String,
    val platform: String = "android"
)

/** 编辑历史请求：POST /v1/msg/list-message-edit-record */
@Serializable
data class EditRecordRequest(
    @SerialName("msgId") val msgId: String,
    val size: Int = 20,
    val page: Int = 1
)

/** 添加用户/群聊/机器人申请：POST /v1/friend/apply */
@Serializable
data class FriendApplyRequest(
    @SerialName("chatId") val chatId: String,
    @SerialName("chatType") val chatType: Int,   // 1=用户 2=群聊 3=机器人
    @SerialName("remark") val remark: String = ""
)

/** 邀请用户或机器人加入群聊：POST /v1/group/invite */
@Serializable
data class InviteGroupRequest(
    @SerialName("chatId") val chatId: String,
    @SerialName("chatType") val chatType: Int,
    @SerialName("groupId") val groupId: String
)

/** 一条编辑历史记录：contentOld 是被覆盖前的消息内容（转义 JSON 字符串） */
@Serializable
data class EditRecordItem(
    val id: Long = 0L,
    @SerialName("msgId") val msgId: String = "",
    @SerialName("contentType") val contentType: Int = 1,
    @SerialName("contentOld") val contentOld: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("msgTime") val msgTime: Long = 0L
)

/** 编辑历史响应 data：{ list: [...], total: n } */
@Serializable
data class EditRecordData(
    val list: List<EditRecordItem> = emptyList(),
    val total: Int = 0
)

/** 设置聊天背景请求：POST /v1/chat-background/edit */
@Serializable
data class SetChatBackgroundRequest(
    @SerialName("userId") val userId: String,
    @SerialName("chatId") val chatId: String,   // "all" = 全局背景
    @SerialName("url") val url: String          // 七牛返回的文件 key；空串 = 删除
)

/** 一条聊天背景配置 */
@Serializable
data class ChatBackground(
    val id: Long = 0L,
    @SerialName("userId") val userId: String = "",
    @SerialName("chatId") val chatId: String = "",
    @SerialName("imgUrl") val imgUrl: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("updateTime") val updateTime: Long = 0L,
    @SerialName("delFlag") val delFlag: Int = 0
)

/** 背景列表响应 data：{ list: [...] } */
@Serializable
data class ChatBackgroundListData(
    val list: List<ChatBackground> = emptyList()
)

/** 一条置顶会话：POST /v1/sticky/list */
@Serializable
data class StickyItem(
    val id: Long = 0L,
    @SerialName("chatType") val chatType: Int = 1,
    @SerialName("chatId") val chatId: String = "",
    @SerialName("chatName") val chatName: String = "",
    val sort: Long = 0L,
    @SerialName("avatarUrl") val avatarUrl: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("delFlag") val delFlag: Int = 0,
    @SerialName("userId") val userId: String = "",
    @SerialName("certificationLevel") val certificationLevel: Int = 0
)

/** 置顶列表响应 data：{ sticky: [...] } */
@Serializable
data class StickyData(
    val sticky: List<StickyItem> = emptyList()
)

/** 添加 / 取消置顶会话请求：POST /v1/sticky/add、/v1/sticky/delete */
@Serializable
data class StickyOperationRequest(
    val chatId: String,
    val chatType: Int
)

/** 把置顶会话移到最前面请求：POST /v1/sticky/topping */
@Serializable
data class StickyTopRequest(
    val id: Long
)

// ---------------- 编辑个人资料 ----------------

/** 修改头像：POST /v1/user/edit-avatar，url 为完整图片 URL */
@Serializable
data class EditAvatarRequest(
    val url: String
)

/** 修改昵称：POST /v1/user/edit-nickname */
@Serializable
data class EditNicknameRequest(
    val name: String
)

/** 修改邀请码：POST /v1/user/invite/change-user-invite-code */
@Serializable
data class ChangeInviteCodeRequest(
    val code: String
)

/** 修改个人资料：POST /v1/user/save-user-data */
@Serializable
data class SaveUserDataRequest(
    val introduction: String = "",
    val gender: Int = 3,          // 1=男 2=女 3=其他
    val birthday: Long = 0L,
    val province: String = "",
    val city: String = "",
    val district: String = "",
    @SerialName("locationCode") val locationCode: String = ""
)

/** 个人资料内容：get-user-data 的 data.data */
@Serializable
data class UserProfileData(
    val introduction: String = "",
    val gender: Int = 3,
    val birthday: Long = 0L,
    val province: String = "",
    val city: String = "",
    val district: String = "",
    @SerialName("locationCode") val locationCode: String = ""
)

/** get-user-data 响应 data：{ data: UserProfileData } */
@Serializable
data class UserDataWrapper(
    val data: UserProfileData = UserProfileData()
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
    val vipStatus: Int = 0,             // VipStatus：0=未开通 1=有效 2=已过期
    val vipExpiredTimestamp: Long = 0L, // VIP 到期时间（秒）
    val coin: Double = 0.0,
    val invitationCode: String = "",
    // 「我的」页：勋章名即标签（内测用户 / 1000用户…），在线天数来自 get-user
    val medals: List<String> = emptyList(),
    val onlineDay: Int = 0,
    val continuousOnlineDay: Int = 0,
    val introduction: String = "",
    val gender: Int = 0,                // 0=未设置 1=男 2=女 3=其他
    val city: String = "",
    val ipGeo: String = "",
    val registerTime: String = ""
)

/** 发送者信息：对应 full.proto 的 Sender */
data class Sender(
    val id: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val type: Int = 1,
    /** 发送者标签（text + color），群聊内显示在昵称旁 */
    val tags: List<SenderTag> = emptyList()
)

/** 发送者标签：color 为服务端下发的颜色字符串（如 #66CCFF） */
data class SenderTag(
    val id: Long = 0L,
    val text: String = "",
    val color: String = ""
)

/** 消息内容：对应 full.proto 的 Content（只保留 Uno 常用字段） */
data class MessageContent(
    val text: String = "",
    /** 消息附带的按钮（JSON 字符串），本客户端暂不渲染，只用于提示 */
    val buttons: String = "",
    /** 自定义输入指令的表单数据 JSON（content.form_json） */
    val formJson: String = "",
    val imageUrl: String = "",
    val fileName: String = "",
    val fileUrl: String = "",
    /** 文件大小（字节），content.file_size */
    val fileSize: Long = 0L,
    val audioUrl: String = "",
    val videoUrl: String = "",
    /** 表情消息：表情图片 key/URL（协议字段 9） */
    val stickerUrl: String = "",
    /** 个人收藏表情 ID（协议字段 15，字符串） */
    val expressionId: String = "",
    /** 表情包里的单个表情 ID（协议字段 25） */
    val stickerItemId: Long = 0L,
    /** 表情包（合集）ID（协议字段 26） */
    val stickerPackId: Long = 0L,
    /** 文章消息：文章 ID（协议字段 10） */
    val postId: String = "",
    /** 文章标题（协议字段 11） */
    val postTitle: String = "",
    /** 文章摘要（协议字段 12） */
    val postContent: String = "",
    /** 文章内容类型（协议字段 13） */
    val postContentType: String = "",
    /** 文章封面图 URL 列表（协议字段 14） */
    val postImageUrls: List<String> = emptyList()
)

/** 聊天消息：对应 ListMsgResponse.MsgData，供消息列表渲染 */
data class ChatMessage(
    val msgId: String = "",
    /** 所属会话 ID（WebSocket 推送按会话过滤用） */
    val chatId: String = "",
    val sender: Sender = Sender(),
    val direction: String = "left",     // "left" 接收 / "right" 发送
    val contentType: Int = 1,           // ContentType 枚举值，1=文本
    val content: MessageContent = MessageContent(),
    /** 引用消息：被引用消息的 ID（用于点击定位，本客户端仅展示不跳转） */
    val quoteMsgId: String = "",
    /** 引用消息的文本预览（服务端在 content 字段 8 直接带上） */
    val quoteMsgText: String = "",
    /** 引用消息的缩略图直链（content 字段 16） */
    val quoteImageUrl: String = "",
    /** 机器人指令名（如 "/帮助"），非空时气泡内展示指令角标 */
    val cmdName: String = "",
    val sendTimestampMs: Long = 0L,
    val msgSeq: Long = 0L,              // proto uint64 在 Java Lite 中映射为 Long
    /** 最后编辑时间（毫秒），>0 表示消息被编辑过；历史字段12 / WS字段14 */
    val editTimestampMs: Long = 0L,
    /** 撤回时间（毫秒），>0 表示消息已撤回；历史字段8 / WS字段10 */
    val recallTimestampMs: Long = 0L,
    val isSending: Boolean = false,     // 本地发送中的状态（UI 乐观更新用）
    val isFailed: Boolean = false       // 发送失败，等待重试
) {
    /** 是否为自己发出的消息（靠右、极光青气泡） */
    val isOutgoing: Boolean get() = direction == "right"
    /** 是否被编辑过 */
    val isEdited: Boolean get() = editTimestampMs > 0
    /** 是否已撤回 */
    val isRecalled: Boolean get() = recallTimestampMs > 0
}

/** 会话：对应 ConversationListResponse.Data（字段按官方协议映射） */
data class Conversation(
    val chatId: String = "",
    val chatType: Int = 1,              // ChatType：1=私聊 2=群聊 3=机器人
    val name: String = "",
    val avatarUrl: String = "",
    val lastMessage: String = "",
    val lastMessageTime: Long = 0L,     // 最后一条消息时间（毫秒，便于格式化）
    val unreadCount: Int = 0,
    val isPinned: Boolean = false,
    val isAt: Boolean = false,          // 是否被 @
    val isDoNotDisturb: Boolean = false, // 免打扰
    /** 认证等级：0 未认证 / 1 官方认证 / 2 地区认证 / 其它 >0 已认证 */
    val certificationLevel: Int = 0
)

/** 通讯录联系人：好友 / 群聊 / 机器人统一模型 */
data class Contact(
    val chatId: String = "",
    val chatType: Int = 1,              // ChatType：1=用户 2=群聊 3=机器人
    val name: String = "",
    val avatarUrl: String = "",
    val permissionLevel: Int = 0,       // 群权限：群主 100 / 管理员 2
    val isDoNotDisturb: Boolean = false
)

/** 通讯录分组：如「用户」「我加入的群聊」「机器人」 */
data class ContactGroup(
    val title: String = "",
    val contacts: List<Contact> = emptyList()
)

// ------------------------------------------------------------
// 三、社区文章（POST /v1/community/posts/*，JSON）
// ------------------------------------------------------------

/** 文章列表项：推荐 / 最新列表共用 */
@Serializable
data class PostItem(
    val id: Long = 0L,
    @SerialName("baId") val baId: Long = 0L,
    @SerialName("senderId") val senderId: String = "",
    @SerialName("senderNickname") val senderNickname: String = "",
    @SerialName("senderAvatar") val senderAvatar: String = "",
    val title: String = "",
    @SerialName("contentType") val contentType: Int = 1, // 1=文本 2=Markdown
    val content: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("createTimeText") val createTimeText: String = "",
    @SerialName("likeNum") var likeNum: Int = 0,
    @SerialName("commentNum") var commentNum: Int = 0,
    @SerialName("collectNum") val collectNum: Int = 0,
    @SerialName("isLiked") @Serializable(with = IntOrStringSerializer::class) var isLiked: Int = 0,
    @SerialName("isCollected") @Serializable(with = IntOrStringSerializer::class) var isCollected: Int = 0,
    @SerialName("amountNum") val amountNum: Double = 0.0,
    @SerialName("isReward") val isReward: Int = 0,
    @SerialName("isVip") val isVip: Int = 0
)

/** post-list / post-list-recommend 响应 data：{ posts:[...], total } */
@Serializable
data class PostListData(
    val posts: List<PostItem> = emptyList(),
    val total: Int = 0
)

/** post-detail 响应 data：{ post, ba } */
@Serializable
data class PostDetailData(
    val post: PostItem = PostItem()
)

/** 文章列表 / 详情请求（不同接口字段不同，这里给出全部可选字段） */
@Serializable
data class PostListRequest(
    val typ: Int = 1,
    @SerialName("baId") val baId: Long = 41,
    val size: Int = 20,
    val page: Int = 1
)

@Serializable
data class BaListRequest(
    val typ: Int = 2,
    val size: Int = 50,
    val page: Int = 1
)

@Serializable
data class MyPostListRequest(
    val size: Int = 20,
    val page: Int = 1
)

@Serializable
data class BaItem(
    val id: Long = 0L,
    val name: String = "",
    val avatar: String = "",
    @SerialName("memberNum") val memberNum: Int = 0,
    @SerialName("postNum") val postNum: Int = 0,
    @SerialName("groupNum") val groupNum: Int = 0,
    @SerialName("isFollowed") @Serializable(with = IntOrStringSerializer::class) val isFollowed: Int = 0
)

@Serializable
data class BaListData(
    val ba: List<BaItem> = emptyList()
)

@Serializable
data class BoardsByCreateRequest(val userId: String = "")

@Serializable
data class FollowBaRequest(val baId: Long = 0L, val followSource: Int = 2)

@Serializable
data class UnfollowBaRequest(val baId: Long = 0L)

@Serializable
data class CollectPostListRequest(val size: Int = 20, val page: Int = 1)

private object StringOrNumberSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("StringOrNumber", PrimitiveKind.STRING)
    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        return when (val el = jsonDecoder.decodeJsonElement()) {
            is JsonPrimitive -> el.content
            else -> ""
        }
    }
    override fun serialize(encoder: Encoder, value: String) = encoder.encodeString(value)
}

@Serializable
data class PostDraft(
    @SerialName("id") @Serializable(with = StringOrNumberSerializer::class) val id: String = "",
    @SerialName("baId") val baId: Int = 0,
    @SerialName("baName") val baName: String = "",
    val title: String = "",
    val content: String = "",
    @SerialName("contentType") val contentType: Int = 1,
    @SerialName("updateTime") val updateTime: Long = 0L
)

@Serializable
data class DraftListData(
    val drafts: List<PostDraft> = emptyList(),
    val total: Int = 0
)

@Serializable
data class ShareInfoRequest(val key: String = "", val ts: String = "")

@Serializable
data class CreateShareRequest(
    val chatId: String = "",
    val chatType: Int = 2,
    val chatName: String = ""
)

@Serializable
data class CreateShareData(
    val imageKey: String = "",
    val key: String = "",
    val shareUrl: String = "",
    val ts: Long = 0L
)

@Serializable
data class ShareInfoData(
    val share: ShareInfo? = null
)

@Serializable
data class ShareInfo(
    @SerialName("chat_id") val chatId: String = "",
    @SerialName("chat_type") val chatType: Int = 0,
    @SerialName("chat_name") val chatName: String = "",
    @SerialName("imageUrl") val imageUrl: String = ""
)

@Serializable
data class ForwardReceiveRequest(
    val chatId: String = "",
    val chatType: Int = 0
)

@Serializable
data class ForwardMessageRequest(
    val msgId: String = "",
    val chatType: Int = 0,
    val receive: List<ForwardReceiveRequest> = emptyList()
)

@Serializable
data class RewardPostRequest(
    val postId: Long = 0L,
    val amount: Double = 0.0
)

@Serializable
data class PostIdRequest(
    val id: Long
)

/** 评论项 */
@Serializable
data class CommentItem(
    val id: Long = 0L,
    @SerialName("postId") val postId: Long = 0L,
    @SerialName("parentId") val parentId: Long = 0L,
    @SerialName("senderId") val senderId: String = "",
    @SerialName("senderNickname") val senderNickname: String = "",
    @SerialName("senderAvatar") val senderAvatar: String = "",
    val content: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("createTimeText") val createTimeText: String = "",
    @SerialName("likeNum") var likeNum: Int = 0,
    @SerialName("repliesNum") val repliesNum: Int = 0,
    @SerialName("isLiked") @Serializable(with = IntOrStringSerializer::class) var isLiked: Int = 0,
    @SerialName("isVip") val isVip: Int = 0
)

/** comment-list 响应 data：{ comments:[...], total } */
@Serializable
data class CommentListData(
    val comments: List<CommentItem> = emptyList(),
    val total: Int = 0
)

/** 评论列表请求 */
@Serializable
data class CommentListRequest(
    @SerialName("postId") val postId: Long,
    val size: Int = 20,
    val page: Int = 1
)

/** 发送评论请求：commentId=0 表示直接评论文章 */
@Serializable
data class CommentSendRequest(
    @SerialName("postId") val postId: Long,
    @SerialName("commentId") val commentId: Long = 0L,
    val content: String
)

/** 评论点赞请求 */
@Serializable
data class CommentLikeRequest(
    val id: Long
)

// ---------------- 金币增减记录 ----------------

/** 金币记录分页请求：POST /v1/user/gold-coin-increase-decrease-record */
@Serializable
data class CoinRecordRequest(
    val size: Int = 20,
    val page: Int = 1
)

/** 一条金币增减记录 */
@Serializable
data class CoinRecordItem(
    val id: Long = 0L,
    @SerialName("userId") val userId: String = "",
    val typ: Int = 0,
    @SerialName("beforeAmount") val beforeAmount: Double = 0.0,
    @SerialName("afterAmount") val afterAmount: Double = 0.0,
    @SerialName("changeAmount") val changeAmount: Double = 0.0,
    val reason: String = "",
    val remark: String = "",
    @SerialName("createTime") val createTime: Long = 0L
)

/** 金币记录响应 data：{ goldCoinRecord: [...], total: n } */
@Serializable
data class CoinRecordData(
    @SerialName("goldCoinRecord") val records: List<CoinRecordItem> = emptyList(),
    val total: Int = 0
)

// ------------------------------------------------------------
// 群标签（POST /v1/group-tag/list）
// ------------------------------------------------------------

@Serializable
data class GroupTagListRequest(
    @SerialName("groupId") val groupId: String,
    @SerialName("size") val size: Int = 50,
    @SerialName("page") val page: Int = 1,
    @SerialName("tag") val tag: String = ""
)

@Serializable
data class GroupTagData(
    @SerialName("id") val id: Long = 0L,
    @SerialName("groupId") val groupId: String = "",
    @SerialName("tag") val tag: String = "",
    @SerialName("color") val color: String = "",
    @SerialName("desc") val desc: String = "",
    @SerialName("sort") val sort: Int = 0,
    @SerialName("createTime") val createTime: Long = 0L
)

@Serializable
data class GroupTagListData(
    @SerialName("list") val list: List<GroupTagData> = emptyList()
)

// ------------------------------------------------------------
// 指令消息（POST /v1/group/instruction-list + /v1/instruction/list）
// ------------------------------------------------------------

/**
 * 指令领域模型。
 * type：1-普通指令（选中后在输入框填写内容，随消息带 instruction_id）
 *       2-直发指令（点按即发送 "/name"，随消息带 instruction_id）
 *       5-自定义输入指令（表单输入，content_type=5 + form_json + instruction_id）
 */
data class UnoInstruction(
    val id: Long = 0L,
    val name: String = "",
    val desc: String = "",
    val botId: String = "",
    val botName: String = "",
    val type: Int = 1,
    val hintText: String = "",
    val defaultText: String = "",
    val form: String = "",
    /** 0-所有人可用 1-所有人禁用 2-群主可用 3-群主管理员可用 */
    val auth: Int = 0,
    val sort: Int = 0
) {
    val isDirect: Boolean get() = type == INSTRUCTION_TYPE_DIRECT
    val isCustomInput: Boolean get() = type == INSTRUCTION_TYPE_CUSTOM_INPUT
}

const val INSTRUCTION_TYPE_NORMAL = 1
const val INSTRUCTION_TYPE_DIRECT = 2
const val INSTRUCTION_TYPE_CUSTOM_INPUT = 5

/** 群指令权限列表请求：POST /v1/group/instruction-list */
@Serializable
data class GroupInstructionListRequest(
    @SerialName("groupId") val groupId: String
)

@Serializable
data class GroupInstructionListResponse(
    @SerialName("code") val code: Int = 0,
    @SerialName("msg") val msg: String = "",
    @SerialName("data") val data: GroupInstructionListData? = null
)

@Serializable
data class GroupInstructionListData(
    @SerialName("instructions") val instructions: List<GroupInstructionItem> = emptyList()
)

@Serializable
data class GroupInstructionItem(
    @SerialName("id") val id: Long = 0L,
    @SerialName("botId") val botId: String = "",
    @SerialName("botName") val botName: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("desc") val desc: String = "",
    @SerialName("sort") val sort: Int = 0,
    @SerialName("auth") val auth: Int = 0
)
