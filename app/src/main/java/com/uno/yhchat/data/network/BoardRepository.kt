// ============================================================
// Uno — BoardRepository.kt
// 群 / 机器人看板加载：POST /v1/bot/board（protobuf 二进制）
// 一个群可能有多个机器人看板，返回列表，按更新时间倒序。
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.data.model.BoardItem
import com.uno.yhchat.proto.BoardResponse
import com.uno.yhchat.proto.BoardSendRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

object BoardRepository {

    private val PROTO_MEDIA_TYPE = "application/octet-stream".toMediaType()

    suspend fun getBoard(
        token: String,
        chatId: String,
        chatType: Int
    ): Result<List<BoardItem>> = withContext(Dispatchers.IO) {
        try {
            val body = BoardSendRequest.newBuilder()
                .setChatId(chatId)
                .setChatType(chatType.toLong())
                .build()
                .toByteArray()
                .toRequestBody(PROTO_MEDIA_TYPE)

            val response = ApiClient.apiService.getBoard(token, body)
            if (!response.isSuccessful) {
                return@withContext Result.failure(Exception("HTTP ${response.code()}"))
            }
            val bytes = response.body()?.bytes() ?: return@withContext Result.failure(Exception("空响应"))
            val parsed = BoardResponse.parseFrom(bytes)
            val code = parsed.status?.codeValue ?: -1
            if (code != 0 && code != 1) {
                return@withContext Result.failure(Exception(parsed.status?.message ?: "加载失败"))
            }
            val boards = parsed.boardList
                .filter { it.content.isNotBlank() }
                .sortedByDescending { it.lastUpdateTime }
                .map {
                    BoardItem(
                        botId = it.botId,
                        botName = it.botName,
                        content = it.content,
                        contentType = it.contentType,
                        lastUpdateTime = it.lastUpdateTime
                    )
                }
            Result.success(boards)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
