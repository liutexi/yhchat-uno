// ============================================================
// Uno — StickerRepository.kt
// 表情数据仓库：统一封装云湖官方表情接口 + 第三方目录接口。
// UI 只依赖这里，不直接碰 Retrofit；所有失败都收敛为 Result。
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.model.AiChatData
import com.uno.yhchat.data.model.AiChatMessage
import com.uno.yhchat.data.model.AiChatRequest
import com.uno.yhchat.data.model.AiModelsData
import com.uno.yhchat.data.model.DirectoryPackList
import com.uno.yhchat.data.model.DirectoryStickerList
import com.uno.yhchat.data.model.ExpressionItemData
import com.uno.yhchat.data.model.ExpressionUrlRequest
import com.uno.yhchat.data.model.StickerAddRequest
import com.uno.yhchat.data.model.StickerDetailData
import com.uno.yhchat.data.model.StickerIdRequest
import com.uno.yhchat.data.model.StickerNameRequest
import com.uno.yhchat.data.model.StickerPackData
import com.uno.yhchat.data.model.StickerRenameRequest
import kotlinx.coroutines.flow.firstOrNull

class StickerRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun token(): String? = tokenDataStore.tokenFlow.firstOrNull()

    private fun <T> ok(body: retrofit2.Response<com.uno.yhchat.data.model.ApiResponse<T>>): T? =
        if (body.isSuccessful && body.body()?.isSuccess == true) body.body()?.data else null

    // ---------------- 云湖：个人表情收藏 ----------------

    suspend fun listExpressions(): List<ExpressionItemData> {
        val token = token() ?: return emptyList()
        return runCatching { ok(ApiClient.apiService.listExpressions(token)) }
            .getOrNull()?.expression?.filter { it.delFlag == 0 }.orEmpty()
    }

    suspend fun addExpression(url: String): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.addExpression(token, ExpressionUrlRequest(url)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun deleteExpression(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.deleteExpression(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun toppingExpression(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.toppingExpression(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    // ---------------- 云湖：表情包 ----------------

    suspend fun listPacks(): List<StickerPackData> {
        val token = token() ?: return emptyList()
        return runCatching { ok(ApiClient.apiService.listStickerPacks(token)) }
            .getOrNull()?.stickerPacks?.filter { it.delFlag == 0 }.orEmpty()
    }

    suspend fun packDetail(id: Long): StickerPackData? {
        val token = token() ?: return null
        return runCatching { ok(ApiClient.apiService.stickerPackDetail(token, StickerIdRequest(id))) }
            .getOrNull()?.stickerPack
    }

    /** 表情包详情 + 作者信息（聊天里点开表情包时展示合集信息用） */
    suspend fun packDetailWithAuthor(id: Long): StickerDetailData? {
        val token = token() ?: return null
        return runCatching { ok(ApiClient.apiService.stickerPackDetail(token, StickerIdRequest(id))) }
            .getOrNull()
    }

    suspend fun addPack(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.addStickerPack(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun removePack(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.removeStickerPack(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun createPack(name: String): Long? {
        val token = token() ?: return null
        return runCatching { ok(ApiClient.apiService.createStickerPack(token, StickerNameRequest(name))) }
            .getOrNull()?.id
    }

    suspend fun renamePack(id: Long, name: String): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.renameStickerPack(token, StickerRenameRequest(id, name)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun deletePack(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.deleteStickerPack(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun addSticker(packId: Long, name: String, url: String): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.addStickerToPack(
                token, StickerAddRequest(name = name, url = url, stickerPackId = packId)
            ).isSuccessful
        }.getOrDefault(false)
    }

    suspend fun removeSticker(id: Long): Boolean {
        val token = token() ?: return false
        return runCatching {
            ApiClient.apiService.removeSticker(token, StickerIdRequest(id)).isSuccessful
        }.getOrDefault(false)
    }

    // ---------------- 第三方目录 ----------------

    suspend fun directoryPacks(
        name: String? = null,
        authorName: String? = null,
        authorId: String? = null,
        offset: Int = 0
    ): Result<DirectoryPackList> = runCatching {
        DirectoryApiClient.directoryService.queryPacks(
            name = name?.takeIf { it.isNotBlank() },
            authorName = authorName?.takeIf { it.isNotBlank() },
            authorId = authorId?.takeIf { it.isNotBlank() },
            offset = offset
        )
    }

    suspend fun directoryPackStickers(id: Long): Result<DirectoryStickerList> = runCatching {
        DirectoryApiClient.directoryService.packStickers(id)
    }

    suspend fun directoryAuthorPacks(userId: String): Result<DirectoryPackList> = runCatching {
        DirectoryApiClient.directoryService.authorPacks(userId)
    }

    suspend fun aiModels(): Result<AiModelsData> = runCatching {
        DirectoryApiClient.directoryService.aiModels()
    }

    suspend fun aiChat(model: String, prompt: String): Result<AiChatData> = runCatching {
        DirectoryApiClient.directoryService.aiChat(
            AiChatRequest(
                model = model,
                messages = listOf(AiChatMessage(role = "user", content = prompt)),
                mode = "sticker",
                stream = false
            )
        )
    }
}
