// ============================================================
// Uno — DiscoverModels.kt
// 发现页数据模型（参照 Murexide 的 DiscoverModels）
//   POST /v1/bot/banner            机器人轮播
//   POST /v1/bot/new-list          机器人广场列表
//   GET  /v1/group/category        群聊分类
//   POST /v1/group/recommend/list  推荐群聊（分类 + 关键词）
// ============================================================
package com.uno.yhchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class DiscoverBannerData(
    val banners: List<DiscoverBanner> = emptyList()
)

@Serializable
data class DiscoverBanner(
    val id: Int = 0,
    val title: String = "",
    val introduction: String = "",
    @SerialName("targetId") val targetId: String = "",
    @SerialName("targetUrl") val targetUrl: String = "",
    @SerialName("imageUrl") val imageUrl: String = "",
    val sort: Int = 0,
    val typ: Int = 0
)

@Serializable
data class DiscoverBotStoreData(
    val bots: List<DiscoverBotItem> = emptyList()
)

@Serializable
data class DiscoverBotItem(
    @SerialName("chatId") val chatId: String = "",
    @SerialName("chatType") val chatType: JsonPrimitive? = null,
    val headcount: JsonPrimitive? = null,
    val nickname: String = "",
    val introduction: String = "",
    val instructions: String = "",
    @SerialName("avatarUrl") val avatarUrl: String = ""
) {
    val chatTypeValue: Int get() = chatType?.content?.toIntOrNull() ?: 3
    val userCount: Int get() = headcount?.content?.toIntOrNull() ?: 0
}

@Serializable
data class DiscoverGroupCategoryData(
    val category: List<DiscoverGroupCategory> = emptyList()
)

@Serializable
data class DiscoverGroupCategory(
    val id: Int = 0,
    val name: String = "",
    @SerialName("parent_id") val parentId: Int = 0,
    val subItems: List<DiscoverGroupCategory>? = null
)

@Serializable
data class DiscoverGroupRecommendRequest(
    @SerialName("categoryId") val categoryId: Int = 0,
    val keyword: String = ""
)

@Serializable
data class DiscoverGroupRecommendData(
    val groups: List<DiscoverGroupItem> = emptyList()
)

@Serializable
data class DiscoverGroupItem(
    val id: Int = 0,
    @SerialName("groupId") val groupId: String = "",
    val name: String = "",
    val introduction: String = "",
    @SerialName("createBy") val createBy: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("avatarId") val avatarId: Long = 0L,
    @SerialName("avatarUrl") val avatarUrl: String = "",
    val headcount: Int = 0,
    @SerialName("readHistory") val readHistory: Int = 0,
    @SerialName("alwaysAgree") val alwaysAgree: Int = 0,
    @SerialName("categoryId") val categoryId: Int = 0,
    val category: String = "",
    val gag: Int = 0
)
