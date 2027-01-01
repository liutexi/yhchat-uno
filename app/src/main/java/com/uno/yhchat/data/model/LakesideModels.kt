// ============================================================
// Uno — LakesideModels.kt
// 湖畔（湖边）卡片模型，参照云湖湖畔 API 开发指南 1.6.41 与 Canary 字段解析。
//   POST /v1/lakeside/list    首页 / 栏目 / 搜索 / 游标翻页
//   POST /v1/lakeside/detail  卡片详情
// ============================================================
package com.uno.yhchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

@Serializable
data class LakesideListData(
    val list: List<LakesideCard> = emptyList(),
    @SerialName("nextCursor") val nextCursor: String = "",
    val hasMore: Boolean = false
)

@Serializable
data class LakesideCard(
    val id: String = "",
    val type: Int = 0,
    val mine: Boolean = false,
    val sourceId: JsonPrimitive? = null,
    val publisher: LakesidePublisher? = null,
    val publishTime: JsonPrimitive? = null,
    val content: LakesideContent? = null,
    val group: LakesideGroupRef? = null,
    val board: LakesideBoardRef? = null,
    val source: LakesideSource? = null
) {
    val sourceIdText: String get() = sourceId?.contentOrNull.orEmpty()
    val publishTimeSeconds: Long get() = publishTime?.longOrNull
        ?: publishTime?.contentOrNull?.toLongOrNull() ?: 0L
}

@Serializable
data class LakesidePublisher(
    @SerialName("userId") val userId: String = "",
    val nickname: String = "",
    @SerialName("avatarUrl") val avatarUrl: String = ""
)

@Serializable
data class LakesideContent(
    val caption: String = "",
    @SerialName("coverMode") val coverMode: Int = 0,
    val name: String = "",
    val introduction: String = "",
    val description: String = "",
    val url: String = "",
    val intent: Int = 0,
    val icon: String = "",
    val banner: String = "",
    val screenshots: List<String> = emptyList(),
    @SerialName("groupId") val groupId: String = "",
    @SerialName("baId") val baId: JsonPrimitive? = null
) {
    val coverUrl: String get() = when (coverMode) {
        1 -> banner.ifBlank { icon }
        2 -> icon.ifBlank { banner }
        else -> banner.ifBlank { icon }
    }
}

@Serializable
data class LakesideGroupRef(
    @SerialName("chatId") val chatId: String = "",
    val nickname: String = "",
    @SerialName("avatarUrl") val avatarUrl: String = "",
    val introduction: String = "",
    val headcount: JsonPrimitive? = null
) {
    val headcountValue: Int get() = headcount.asIntOrNull() ?: 0
}

@Serializable
data class LakesideBoardRef(
    val id: JsonPrimitive? = null,
    val name: String = "",
    val avatar: String = "",
    @SerialName("memberNum") val memberNum: JsonPrimitive? = null,
    @SerialName("postNum") val postNum: JsonPrimitive? = null
) {
    val idText: String get() = id?.contentOrNull.orEmpty()
    val memberCount: Int get() = memberNum.asIntOrNull() ?: 0
    val postCount: Int get() = postNum.asIntOrNull() ?: 0
}

@Serializable
data class LakesideSource(
    val id: JsonPrimitive? = null,
    @SerialName("baId") val baId: JsonPrimitive? = null,
    @SerialName("chatId") val chatId: String = "",
    val nickname: String = "",
    val name: String = "",
    val title: String = "",
    val content: String = "",
    @SerialName("avatarUrl") val avatarUrl: String = "",
    val avatar: String = "",
    val introduction: String = "",
    @SerialName("likeNum") val likeNum: JsonPrimitive? = null,
    @SerialName("commentNum") val commentNum: JsonPrimitive? = null,
    @SerialName("senderAvatar") val senderAvatar: String = "",
    @SerialName("senderNickname") val senderNickname: String = "",
    val headcount: JsonPrimitive? = null,
    @SerialName("memberNum") val memberNum: JsonPrimitive? = null
) {
    val idText: String get() = id?.contentOrNull.orEmpty()
    val avatarText: String get() = avatarUrl.ifBlank { avatar }
    val likeCount: Int get() = likeNum.asIntOrNull() ?: 0
    val headcountValue: Int get() = headcount.asIntOrNull() ?: 0
    val memberCount: Int get() = memberNum.asIntOrNull() ?: 0
}

private fun JsonPrimitive?.asIntOrNull(): Int? =
    this?.longOrNull?.toInt() ?: this?.contentOrNull?.toIntOrNull()

data class LakesideListRequest(
    val tab: Int = 0,
    val cursor: String = "",
    val size: Int = 20,
    val excludeCommunity: Boolean = false,
    val keyword: String = ""
) {
    fun toJsonObject(): JsonObject = buildJsonObject {
        put("tab", tab)
        put("cursor", cursor)
        put("size", size)
        put("excludeCommunity", excludeCommunity)
        if (keyword.isNotBlank()) put("keyword", keyword)
    }
}

@Serializable
data class LakesideIdRequest(
    val id: String = ""
)
