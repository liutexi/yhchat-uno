// ============================================================
// Uno — ApiClient.kt
// Retrofit + OkHttp 单例封装。
// 1) JSON 用 Kotlinx Serialization 转换器（登录接口）
// 2) Protobuf 接口直接收发 RequestBody / ResponseBody 字节流
// 3) Base URL 来自 BuildConfig.YHCHAT_API_BASE（YHCHAT_API_BASE 占位）
// ============================================================
package com.uno.yhchat.data.network

import com.uno.yhchat.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    // JSON 解析配置：忽略未知字段、容忍空值，适配云湖接口的松散返回
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    private val okHttpClient: OkHttpClient by lazy {
        // 日志拦截器：Debug 只打印请求行/响应码，不读取完整 body。
        // 文章详情等响应体动辄数十 KB，BODY 级别会阻塞 OkHttp 回调并刷屏 Logcat 造成明显卡顿；
        // Release 完全关闭，同时避免 token 泄露。
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            // 保证 baseUrl 以 / 结尾，否则 Retrofit 会抛 IllegalArgumentException
            .baseUrl(if (BuildConfig.YHCHAT_API_BASE.endsWith("/"))
                         BuildConfig.YHCHAT_API_BASE
                     else BuildConfig.YHCHAT_API_BASE + "/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    /** 全局 API 服务实例 */
    val apiService: YhchatApiService by lazy { retrofit.create(YhchatApiService::class.java) }

    /** 暴露 OkHttp 客户端，供 WebSocketManager 复用连接池 */
    internal fun okHttp(): OkHttpClient = okHttpClient
}
