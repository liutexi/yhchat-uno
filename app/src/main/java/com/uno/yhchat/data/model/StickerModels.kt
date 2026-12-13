// ============================================================
// Uno — StickerModels.kt
// 表情包数据模型：
// · 云湖官方 sticker / expression（走 YHCHAT_API_BASE，{code,data,msg}）
// · 第三方表情包目录 yhsticker.us.ci（{total,data} / {data}）
// URL 说明：云湖表情返回的 url 是 CDN key（如 sticker/xxx.jpg），
// 展示时拼 IMG_BASE_URL，发送时直接用 key。
// ============================================================
package com.uno.yhchat.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val STICKER_IMG_BASE_URL = "https://chat-img.jwznb.com/"

/** 云湖图片 key（可能已是完整 URL）→ 可展示的完整 URL */
fun stickerImageUrl(keyOrUrl: String): String? {
    val raw = keyOrUrl.trim().ifEmpty { return null }
    return when {
        raw.startsWith("http://") || raw.startsWith("https://") -> raw
        raw.startsWith("//") -> "https:$raw"
        else -> STICKER_IMG_BASE_URL + raw.removePrefix("/")
    }
}

/** 完整 URL 或 key → 发送用的 key（去掉 CDN 前缀） */
fun stickerImageKey(urlOrKey: String): String =
    urlOrKey.trim().removePrefix(STICKER_IMG_BASE_URL).removePrefix("/")

// ---------------- 云湖官方：请求体 ----------------

@Serializable
data class StickerIdRequest(val id: Long)

@Serializable
data class StickerNameRequest(val name: String)

@Serializable
data class StickerRenameRequest(val id: Long, val name: String)

@Serializable
data class StickerAddRequest(
    val name: String,
    val url: String,
    @SerialName("stickerPackId") val stickerPackId: Long
)

@Serializable
data class ExpressionUrlRequest(val url: String)

// ---------------- 云湖官方：个人表情收藏 (expression) ----------------

@Serializable
data class ExpressionListData(
    @SerialName("expression") val expression: List<ExpressionItemData> = emptyList()
)

@Serializable
data class ExpressionItemData(
    val id: Long = 0L,
    val url: String = "",
    @SerialName("urlOriginal") val urlOriginal: String = "",
    @SerialName("delFlag") val delFlag: Int = 0,
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("createBy") val createBy: String = ""
)

// ---------------- 云湖官方：表情包 (sticker) ----------------

@Serializable
data class StickerPackListData(
    @SerialName("stickerPacks") val stickerPacks: List<StickerPackData> = emptyList()
)

@Serializable
data class StickerPackData(
    val id: Long = 0L,
    val name: String = "",
    @SerialName("createBy") val createBy: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("delFlag") val delFlag: Int = 0,
    @SerialName("userCount") val userCount: Int = 0,
    val hot: Int = 0,
    val uuid: String = "",
    @SerialName("updateTime") val updateTime: Long = 0L,
    val sort: Int = 0,
    @SerialName("stickerItems") val stickerItems: List<StickerItemData> = emptyList()
)

@Serializable
data class StickerItemData(
    val id: Long = 0L,
    val name: String = "",
    val url: String = "",
    @SerialName("stickerPackId") val stickerPackId: Long = 0L,
    @SerialName("createBy") val createBy: String = "",
    @SerialName("createTime") val createTime: Long = 0L,
    @SerialName("delFlag") val delFlag: Int = 0
)

@Serializable
data class StickerDetailData(
    @SerialName("stickerPack") val stickerPack: StickerPackData = StickerPackData(),
    val user: StickerAuthorData? = null
)

@Serializable
data class StickerAuthorData(
    val id: Long = 0L,
    @SerialName("user_id") val userId: String = "",
    val nickname: String = "",
    @SerialName("avatar_url") val avatarUrl: String = ""
)

@Serializable
data class StickerCreateData(val id: Long = 0L)

// ---------------- 第三方目录：yhsticker.us.ci ----------------

@Serializable
data class DirectoryPackList(
    val total: Int = 0,
    val data: List<DirectoryPack> = emptyList()
)

@Serializable
data class DirectoryPack(
    val id: Long = 0L,
    val name: String = "",
    val author: DirectoryAuthor = DirectoryAuthor(),
    @SerialName("sticker_count") val stickerCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("created_unix") val createdUnix: Long = 0L
)

@Serializable
data class DirectoryAuthor(
    val name: String = "",
    @SerialName("user_id") val userId: String? = null
)

@Serializable
data class DirectoryPackDetail(val data: DirectoryPack = DirectoryPack())

/** 第三方目录的 /packs/{id}/stickers：表情 url 已是完整 http(s) CDN 地址 */
@Serializable
data class DirectoryStickerList(
    val total: Int = 0,
    val data: List<DirectorySticker> = emptyList()
)

@Serializable
data class DirectorySticker(
    val id: Long = 0L,
    val name: String = "",
    val url: String = ""
)

// ---------------- 第三方目录：AI 查找 ----------------

@Serializable
data class AiModelsData(
    val enabled: Boolean = false,
    val models: List<AiModel> = emptyList()
)

@Serializable
data class AiModel(
    val id: String = "",
    val name: String = "",
    val provider: String = ""
)

@Serializable
data class AiChatRequest(
    val model: String,
    val messages: List<AiChatMessage>,
    val mode: String = "sticker",
    val stream: Boolean = false
)

@Serializable
data class AiChatMessage(
    val role: String,
    val content: String
)

@Serializable
data class AiChatData(
    val message: String = "",
    val mode: String = "sticker",
    val searches: List<kotlinx.serialization.json.JsonElement> = emptyList()
)
