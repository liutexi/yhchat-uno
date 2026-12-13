// ============================================================
// Uno — DirectoryApiClient.kt
// 第三方表情包目录 yhsticker.us.ci 的 Retrofit 单例。
// 只读接口（查询目录 / 预览表情 / AI 查找），无需 token。
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.data.model.AiChatData
import com.uno.yhchat.data.model.AiChatRequest
import com.uno.yhchat.data.model.AiModelsData
import com.uno.yhchat.data.model.DirectoryPackDetail
import com.uno.yhchat.data.model.DirectoryPackList
import com.uno.yhchat.data.model.DirectoryStickerList
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface StickerDirectoryService {
    /** 浏览 / 筛选表情包 */
    @GET("api/v1/packs")
    suspend fun queryPacks(
        @Query("name") name: String? = null,
        @Query("author_name") authorName: String? = null,
        @Query("author_id") authorId: String? = null,
        @Query("sort") sort: String = "id_asc",
        @Query("limit") limit: Int = 100,
        @Query("offset") offset: Int = 0
    ): DirectoryPackList

    /** 单个表情包详情 */
    @GET("api/v1/packs/{id}")
    suspend fun packDetail(@Path("id") id: Long): DirectoryPackDetail

    /** 表情包内表情预览（url 为完整 CDN 地址） */
    @GET("api/v1/packs/{id}/stickers")
    suspend fun packStickers(@Path("id") id: Long): DirectoryStickerList

    /** 某作者的全部表情包 */
    @GET("api/v1/users/{userId}/packs")
    suspend fun authorPacks(
        @Path("userId") userId: String,
        @Query("limit") limit: Int = 100
    ): DirectoryPackList

    /** 可用 AI 模型 */
    @GET("api/v1/ai/models")
    suspend fun aiModels(): AiModelsData

    /** AI 查找（非流式，避免 SSE 复杂度） */
    @POST("api/v1/ai/chat")
    suspend fun aiChat(@Body request: AiChatRequest): AiChatData
}

object DirectoryApiClient {
    private const val BASE_URL = "https://yhsticker.us.ci/"

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val directoryService: StickerDirectoryService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(StickerDirectoryService::class.java)
    }
}
