// ============================================================
// Uno — YhchatApiService.kt
// Retrofit 接口：登录 / 用户信息（JSON）+ 消息（Protobuf 二进制）
// 路径与参数严格参考 yhchatAPI/src/api/v1 接口文档与实际调用
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.data.model.ApiResponse
import com.uno.yhchat.data.model.BaItem
import com.uno.yhchat.data.model.BaListData
import com.uno.yhchat.data.model.BaListRequest
import com.uno.yhchat.data.model.BoardsByCreateRequest
import com.uno.yhchat.data.model.CaptchaData
import com.uno.yhchat.data.model.CollectPostListRequest
import com.uno.yhchat.data.model.DraftListData
import com.uno.yhchat.data.model.FollowBaRequest
import com.uno.yhchat.data.model.ForwardMessageRequest
import com.uno.yhchat.data.model.MyPostListRequest
import com.uno.yhchat.data.model.UnfollowBaRequest
import com.uno.yhchat.data.model.DiscoverGroupRecommendRequest
import com.uno.yhchat.data.model.DiscoverGroupRecommendData
import com.uno.yhchat.data.model.DiscoverGroupCategoryData
import com.uno.yhchat.data.model.DiscoverBotStoreData
import com.uno.yhchat.data.model.DiscoverBannerData
import com.uno.yhchat.data.model.LakesideCard
import com.uno.yhchat.data.model.LakesideIdRequest
import com.uno.yhchat.data.model.LakesideListData
import com.uno.yhchat.data.model.CoinRecordData
import com.uno.yhchat.data.model.CoinRecordRequest
import com.uno.yhchat.data.model.CommentLikeRequest
import com.uno.yhchat.data.model.CommentListData
import com.uno.yhchat.data.model.CommentListRequest
import com.uno.yhchat.data.model.CommentSendRequest
import com.uno.yhchat.data.model.ChatBackgroundListData
import com.uno.yhchat.data.model.EditRecordData
import com.uno.yhchat.data.model.EditRecordRequest
import com.uno.yhchat.data.model.EditAvatarRequest
import com.uno.yhchat.data.model.ChangeInviteCodeRequest
import com.uno.yhchat.data.model.CreateShareData
import com.uno.yhchat.data.model.CreateShareRequest
import com.uno.yhchat.data.model.EditNicknameRequest
import com.uno.yhchat.data.model.EmailLoginRequest
import com.uno.yhchat.data.model.GetVerificationCodeRequest
import com.uno.yhchat.data.model.FriendApplyRequest
import com.uno.yhchat.data.model.GroupInstructionListData
import com.uno.yhchat.data.model.GroupInstructionListRequest
import com.uno.yhchat.data.model.GroupInstructionListResponse
import com.uno.yhchat.data.model.GroupTagListData
import com.uno.yhchat.data.model.GroupTagListRequest
import com.uno.yhchat.data.model.InviteGroupRequest
import com.uno.yhchat.data.model.ExpressionListData
import com.uno.yhchat.data.model.ExpressionUrlRequest
import com.uno.yhchat.data.model.LoginData
import com.uno.yhchat.data.model.PostDetailData
import com.uno.yhchat.data.model.PostIdRequest
import com.uno.yhchat.data.model.PostListData
import com.uno.yhchat.data.model.PostListRequest
import com.uno.yhchat.data.model.RewardPostRequest
import com.uno.yhchat.data.model.SetChatBackgroundRequest
import com.uno.yhchat.data.model.StickerAddRequest
import com.uno.yhchat.data.model.StickerCreateData
import com.uno.yhchat.data.model.StickerDetailData
import com.uno.yhchat.data.model.StickerIdRequest
import com.uno.yhchat.data.model.StickerNameRequest
import com.uno.yhchat.data.model.StickerPackListData
import com.uno.yhchat.data.model.StickerRenameRequest
import com.uno.yhchat.data.model.StickyData
import com.uno.yhchat.data.model.StickyOperationRequest
import com.uno.yhchat.data.model.StickyTopRequest
import com.uno.yhchat.data.model.SaveUserDataRequest
import com.uno.yhchat.data.model.ShareInfoData
import com.uno.yhchat.data.model.ShareInfoRequest
import com.uno.yhchat.data.model.UserDataWrapper
import com.uno.yhchat.data.model.VerificationLoginRequest
import com.uno.yhchat.data.model.VerificationRegisterRequest
import kotlinx.serialization.json.JsonObject
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST

interface YhchatApiService {

    // ---------------- JSON 接口 ----------------

    /** 邮箱密码登录 */
    @POST("v1/user/email-login")
    suspend fun emailLogin(@Body request: EmailLoginRequest): Response<ApiResponse<LoginData>>

    /** 短信验证码登录 */
    @POST("v1/user/verification-login")
    suspend fun verificationLogin(@Body request: VerificationLoginRequest): Response<ApiResponse<LoginData>>

    /** 获取人机验证图片（注册 / 短信验证码前置） */
    @POST("v1/user/captcha")
    suspend fun getCaptcha(): Response<ApiResponse<CaptchaData>>

    /** 获取短信验证码（图文验证码校验通过后下发） */
    @POST("v1/verification/get-verification-code")
    suspend fun getVerificationCode(@Body request: GetVerificationCodeRequest): Response<ApiResponse<Unit>>

    /** 手机号验证码注册（captcha 为短信验证码） */
    @POST("v1/user/verification-register")
    suspend fun verificationRegister(@Body request: VerificationRegisterRequest): Response<ApiResponse<LoginData>>

    /** 获取用户自身信息（响应体为 Protobuf，见 full.proto UserInfo） */
    @GET("v1/user/info")
    suspend fun getUserInfo(@Header("token") token: String): Response<ResponseBody>

    /** 获取自身勋章（响应体为 Protobuf，见 GetSelfMedal） */
    @POST("v1/user/medal")
    suspend fun getSelfMedal(@Header("token") token: String): Response<ResponseBody>

    /** 按 id 查用户详情（响应体为 Protobuf，见 GetUserResponse，含在线天数） */
    @POST("v1/user/get-user")
    suspend fun getUserDetail(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 修改头像（JSON 接口） */
    @POST("v1/user/edit-avatar")
    suspend fun editAvatar(
        @Header("token") token: String,
        @Body request: EditAvatarRequest
    ): Response<ApiResponse<Unit>>

    /** 修改昵称（JSON 接口） */
    @POST("v1/user/edit-nickname")
    suspend fun editNickname(
        @Header("token") token: String,
        @Body request: EditNicknameRequest
    ): Response<ApiResponse<Unit>>

    /** 修改邀请码（JSON 接口） */
    @POST("v1/user/invite/change-user-invite-code")
    suspend fun changeInviteCode(
        @Header("token") token: String,
        @Body request: ChangeInviteCodeRequest
    ): Response<ApiResponse<Unit>>

    /** 保存个人资料：简介/性别/生日/地区（JSON 接口） */
    @POST("v1/user/save-user-data")
    suspend fun saveUserData(
        @Header("token") token: String,
        @Body request: SaveUserDataRequest
    ): Response<ApiResponse<Unit>>

    /** 获取个人资料（JSON 接口） */
    @POST("v1/user/get-user-data")
    suspend fun getUserData(
        @Header("token") token: String
    ): Response<ApiResponse<UserDataWrapper>>

    /** 获取消息的历史编辑内容（JSON 接口） */
    @POST("v1/msg/list-message-edit-record")
    suspend fun listMessageEditRecord(
        @Header("token") token: String,
        @Body request: EditRecordRequest
    ): Response<ApiResponse<EditRecordData>>

    /** 获取聊天背景配置列表（JSON 接口） */
    @POST("v1/chat-background/list")
    suspend fun getChatBackgroundList(
        @Header("token") token: String
    ): Response<ApiResponse<ChatBackgroundListData>>

    /** 设置/删除聊天背景（JSON 接口；url 空串表示删除） */
    @POST("v1/chat-background/edit")
    suspend fun setChatBackground(
        @Header("token") token: String,
        @Body request: SetChatBackgroundRequest
    ): Response<ApiResponse<Unit>>

    /** 获取置顶会话列表（JSON 接口） */
    @POST("v1/sticky/list")
    suspend fun getStickyList(
        @Header("token") token: String
    ): Response<ApiResponse<StickyData>>

    /** 添加置顶会话（JSON 接口） */
    @POST("v1/sticky/add")
    suspend fun addSticky(
        @Header("token") token: String,
        @Body request: StickyOperationRequest
    ): Response<ApiResponse<Unit>>

    /** 取消置顶会话（JSON 接口） */
    @POST("v1/sticky/delete")
    suspend fun deleteSticky(
        @Header("token") token: String,
        @Body request: StickyOperationRequest
    ): Response<ApiResponse<Unit>>

    /** 把置顶会话移到最前面（JSON 接口） */
    @POST("v1/sticky/topping")
    suspend fun topSticky(
        @Header("token") token: String,
        @Body request: StickyTopRequest
    ): Response<ApiResponse<Unit>>

    // ---------------- 云湖表情 / 表情包（JSON）----------------

    /** 个人表情收藏列表 */
    @POST("v1/expression/list")
    suspend fun listExpressions(@Header("token") token: String): Response<ApiResponse<ExpressionListData>>

    /** 添加图片到个人表情收藏 */
    @POST("v1/expression/create")
    suspend fun addExpression(
        @Header("token") token: String,
        @Body request: ExpressionUrlRequest
    ): Response<ApiResponse<Unit>>

    /** 删除个人表情收藏中的表情 */
    @POST("v1/expression/delete")
    suspend fun deleteExpression(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 置顶个人表情收藏中的表情 */
    @POST("v1/expression/topping")
    suspend fun toppingExpression(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 收藏的表情包列表 */
    @POST("v1/sticker/list")
    suspend fun listStickerPacks(@Header("token") token: String): Response<ApiResponse<StickerPackListData>>

    /** 表情包详情 */
    @POST("v1/sticker/detail")
    suspend fun stickerPackDetail(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<StickerDetailData>>

    /** 添加（收藏）表情包 */
    @POST("v1/sticker/add")
    suspend fun addStickerPack(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 移除收藏的表情包 */
    @POST("v1/sticker/remove-sticker-pack")
    suspend fun removeStickerPack(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 创建表情包 */
    @POST("v1/sticker/create-pack")
    suspend fun createStickerPack(
        @Header("token") token: String,
        @Body request: StickerNameRequest
    ): Response<ApiResponse<StickerCreateData>>

    /** 重命名表情包（创建者） */
    @POST("v1/sticker/rename-pack")
    suspend fun renameStickerPack(
        @Header("token") token: String,
        @Body request: StickerRenameRequest
    ): Response<ApiResponse<Unit>>

    /** 添加表情至表情包（创建者） */
    @POST("v1/sticker/add-sticker")
    suspend fun addStickerToPack(
        @Header("token") token: String,
        @Body request: StickerAddRequest
    ): Response<ApiResponse<Unit>>

    /** 删除表情包（创建者） */
    @POST("v1/sticker/delete-pack")
    suspend fun deleteStickerPack(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 删除表情包里的表情（创建者） */
    @POST("v1/sticker/remove-sticker")
    suspend fun removeSticker(
        @Header("token") token: String,
        @Body request: StickerIdRequest
    ): Response<ApiResponse<Unit>>

    /** 退出登录 */
    @POST("v1/user/logout")
    suspend fun logout(
        @Header("token") token: String,
        @Body body: Map<String, String>
    ): Response<ApiResponse<Unit>>

    // ---------------- Protobuf 二进制接口 ----------------
    // 请求体/响应体都是 protobuf 字节流

    /** 发送消息：body 为 MsgSendRequest 序列化后的字节 */
    @POST("v1/msg/send-message")
    suspend fun sendMessage(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 编辑消息：body 复用 MsgSendRequest，msg_id 填要编辑的消息 id */
    @POST("v1/msg/edit-message")
    suspend fun editMessage(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 撤回消息：body 为 RecallMsg 序列化后的字节 */
    @POST("v1/msg/recall-msg")
    suspend fun recallMsg(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 按钮点击上报：body 为 ButtonReportRequest 序列化后的字节 */
    @POST("v1/msg/button-report")
    suspend fun reportButton(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 拉取消息列表：body 为 ListMsgBySeqRequest 序列化后的字节 */
    @POST("v1/msg/list-message-by-seq")
    suspend fun listMessageBySeq(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 从指定 msgId 往前拉历史消息：body 为 ListMsgRequest 序列化后的字节 */
    @POST("v1/msg/list-message")
    suspend fun listMessage(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 获取会话列表：body 为 ConversationListRequest 序列化后的字节 */
    @POST("v1/conversation/list")
    suspend fun getConversationList(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 添加用户/群聊/机器人申请（JSON 接口）：chatType 1=用户 2=群聊 3=机器人 */
    @POST("v1/friend/apply")
    suspend fun applyFriend(
        @Header("token") token: String,
        @Body request: FriendApplyRequest
    ): Response<ApiResponse<Unit>>

    /** 邀请用户或机器人加入群聊（JSON 接口） */
    @POST("v1/group/invite")
    suspend fun inviteToGroup(
        @Header("token") token: String,
        @Body request: InviteGroupRequest
    ): Response<ApiResponse<Unit>>

    /** 获取通讯录（好友/群聊/机器人分组）：body 为 AddressBookListRequest 序列化字节 */
    @POST("v1/friend/address-book-list")
    suspend fun getAddressBookList(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 机器人资料：body 为 BotInfoRequest 序列化字节 */
    @POST("v1/bot/bot-info")
    suspend fun getBotInfo(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 群聊详情：body 为 GroupInfoRequest 序列化字节 */
    @POST("v1/group/info")
    suspend fun getGroupInfo(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 群机器人列表：body 为 GroupBotListRequest 序列化字节 */
    @POST("v1/group/bot-list")
    suspend fun getGroupBots(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 群成员列表：body 为 GroupMemberListRequest 序列化字节，支持分页与关键词搜索 */
    @POST("v1/group/list-member")
    suspend fun listGroupMembers(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    /** 群标签列表（JSON 接口） */
    @POST("v1/group-tag/list")
    suspend fun getGroupTags(
        @Header("token") token: String,
        @Body request: GroupTagListRequest
    ): Response<ApiResponse<GroupTagListData>>

    /** 群指令权限列表（JSON 接口）：POST /v1/group/instruction-list */
    @POST("v1/group/instruction-list")
    suspend fun getGroupInstructionList(
        @Header("token") token: String,
        @Body request: GroupInstructionListRequest
    ): Response<GroupInstructionListResponse>

    /** 机器人私聊指令列表（Protobuf）：body 为 GetBotInstructionRequest 序列化字节 */
    @POST("v1/instruction/list")
    suspend fun getBotInstructions(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>

    // ---------------- 发现（JSON）----------------

    /** 机器人轮播（body 传 {}） */
    @POST("v1/bot/banner")
    suspend fun getBotBanners(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ApiResponse<DiscoverBannerData>>

    /** 机器人广场列表（body 传 {}） */
    @POST("v1/bot/new-list")
    suspend fun getBotNewList(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ApiResponse<DiscoverBotStoreData>>

    /** 群聊分类（GET） */
    @GET("v1/group/category")
    suspend fun getGroupCategories(
        @Header("token") token: String
    ): Response<ApiResponse<DiscoverGroupCategoryData>>

    /** 推荐群聊：按分类 ID 与关键词 */
    @POST("v1/group/recommend/list")
    suspend fun getRecommendedGroups(
        @Header("token") token: String,
        @Body request: DiscoverGroupRecommendRequest
    ): Response<ApiResponse<DiscoverGroupRecommendData>>

    // ---------------- 湖畔（JSON）----------------

    /** 湖畔首页：栏目 / 搜索 / 游标翻页 */
    @POST("v1/lakeside/list")
    suspend fun getLakesideList(
        @Header("token") token: String,
        @Body request: JsonObject
    ): Response<ApiResponse<LakesideListData>>

    /** 湖畔卡片详情 */
    @POST("v1/lakeside/detail")
    suspend fun getLakesideDetail(
        @Header("token") token: String,
        @Body request: LakesideIdRequest
    ): Response<ApiResponse<LakesideCard>>

    // ---------------- 社区文章（JSON）----------------

    /** 推荐文章列表 */
    @POST("v1/community/posts/post-list-recommend")
    suspend fun getRecommendPosts(
        @Header("token") token: String,
        @Body request: PostListRequest
    ): Response<ApiResponse<PostListData>>

    /** 最新文章列表（按分区，typ=1） */
    @POST("v1/community/posts/post-list")
    suspend fun getLatestPosts(
        @Header("token") token: String,
        @Body request: PostListRequest
    ): Response<ApiResponse<PostListData>>

    /** 我的文章列表 */
    @POST("v1/community/posts/my-post-list")
    suspend fun getMyPostList(
        @Header("token") token: String,
        @Body request: MyPostListRequest
    ): Response<ApiResponse<PostListData>>

    /** 板块列表（typ=1 关注 / typ=2 官方 / typ=4 用户创建） */
    @POST("v1/community/ba/following-ba-list")
    suspend fun getBaList(
        @Header("token") token: String,
        @Body request: BaListRequest
    ): Response<ApiResponse<BaListData>>

    /** 我创建的板块 */
    @POST("v1/community/ba/list-by-create")
    suspend fun getBoardsByCreate(
        @Header("token") token: String,
        @Body request: BoardsByCreateRequest
    ): Response<ApiResponse<BaListData>>

    /** 关注 / 取消关注板块 */
    @POST("v1/community/ba/user-follow-ba")
    suspend fun followBa(
        @Header("token") token: String,
        @Body request: FollowBaRequest
    ): Response<ApiResponse<Unit>>

    @POST("v1/community/ba/user-unfollow-ba")
    suspend fun unfollowBa(
        @Header("token") token: String,
        @Body request: UnfollowBaRequest
    ): Response<ApiResponse<Unit>>

    /** 我收藏的文章 */
    @POST("v1/community/posts/post-collect-list")
    suspend fun getCollectPostList(
        @Header("token") token: String,
        @Body request: CollectPostListRequest
    ): Response<ApiResponse<PostListData>>

    /** 文章草稿 */
    @GET("v1/community/drafts")
    suspend fun getDraftList(
        @Header("token") token: String
    ): Response<ApiResponse<DraftListData>>

    /** 文章详情 */
    @POST("v1/community/posts/post-detail")
    suspend fun getPostDetail(
        @Header("token") token: String,
        @Body request: PostIdRequest
    ): Response<ApiResponse<PostDetailData>>

    /** 点赞 / 取消点赞文章 */
    @POST("v1/community/posts/post-like")
    suspend fun likePost(
        @Header("token") token: String,
        @Body request: PostIdRequest
    ): Response<ApiResponse<Unit>>

    /** 收藏 / 取消收藏文章 */
    @POST("v1/community/posts/post-collect")
    suspend fun collectPost(
        @Header("token") token: String,
        @Body request: PostIdRequest
    ): Response<ApiResponse<Unit>>

    /** 投币 / 打赏文章 */
    @POST("v1/community/posts/post-reward")
    suspend fun rewardPost(
        @Header("token") token: String,
        @Body request: RewardPostRequest
    ): Response<ApiResponse<Unit>>

    /** 获取文章评论列表 */
    @POST("v1/community/comment/comment-list")
    suspend fun getCommentList(
        @Header("token") token: String,
        @Body request: CommentListRequest
    ): Response<ApiResponse<CommentListData>>

    /** 发送评论（commentId=0 表示直接评论文章） */
    @POST("v1/community/comment/comment")
    suspend fun sendComment(
        @Header("token") token: String,
        @Body request: CommentSendRequest
    ): Response<ApiResponse<Unit>>

    /** 点赞 / 取消点赞评论 */
    @POST("v1/community/comment/comment-like")
    suspend fun likeComment(
        @Header("token") token: String,
        @Body request: CommentLikeRequest
    ): Response<ApiResponse<Unit>>

    /** 解析分享链接（yhfx.jwznb.com/share?key=&ts=） */
    @POST("v1/share/info")
    suspend fun getShareInfo(
        @Header("token") token: String,
        @Body request: ShareInfoRequest
    ): Response<ApiResponse<ShareInfoData>>

    /** 创建分享链接与二维码卡片（chatType：1 用户 / 2 群聊 / 3 机器人） */
    @POST("v1/share/create")
    suspend fun createShare(
        @Header("token") token: String,
        @Body request: CreateShareRequest
    ): Response<ApiResponse<CreateShareData>>

    /** 转发消息（+1 即转发到当前会话） */
    @POST("v1/msg/msg-forward")
    suspend fun forwardMessage(
        @Header("token") token: String,
        @Body request: ForwardMessageRequest
    ): Response<ApiResponse<Unit>>

    /** 金币增减记录（分页） */
    @POST("v1/user/gold-coin-increase-decrease-record")
    suspend fun getCoinRecords(
        @Header("token") token: String,
        @Body request: CoinRecordRequest
    ): Response<ApiResponse<CoinRecordData>>

    /** 获取群 / 机器人看板：body 为 BoardSendRequest 序列化字节 */
    @POST("v1/bot/board")
    suspend fun getBoard(
        @Header("token") token: String,
        @Body request: RequestBody
    ): Response<ResponseBody>
}
