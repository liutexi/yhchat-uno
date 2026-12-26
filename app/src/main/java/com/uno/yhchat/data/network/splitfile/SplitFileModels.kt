// ============================================================
// Uno — SplitFileModels.kt
// 分块文件传输协议模型（Canary `.splitfiles` 清单 + Rickkobe `yh-laoda` 消息）。
// 索引从 0 开始，对外文件名序号从 1 开始。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Canary `.splitfiles` 清单：随一个很小的普通文件消息一起发送 */
@Serializable
data class SplitFileManifest(
    @SerialName("protocol") val protocol: String = PROTOCOL_NAME,
    @SerialName("version") val version: Int = 1,
    @SerialName("name") val name: String,
    @SerialName("size") val totalSize: Long,
    @SerialName("chunkSize") val chunkSize: Long,
    @SerialName("count") val count: Int,
    @SerialName("mime") val mime: String? = null,
    @SerialName("parts") val parts: List<SplitPartEntry> = emptyList(),
    @SerialName("createdAt") val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val PROTOCOL_NAME = "yhchat-splitfiles"
        const val FILE_EXTENSION = ".splitfiles"
        /** 默认 32 MiB，与非 VIP 单文件上限和七牛上传超时折中 */
        const val DEFAULT_CHUNK_SIZE = 32L * 1024 * 1024
    }

    fun partSize(index: Int): Long = minOf(chunkSize, totalSize - index * chunkSize)
}

/** 一个分块：key/hash 来自七牛上传响应 */
@Serializable
data class SplitPartEntry(
    @SerialName("index") val index: Int,
    @SerialName("key") val key: String,
    @SerialName("hash") val hash: String = "",
    @SerialName("size") val size: Long
)

/** 下载/上传进度 */
data class SplitProgress(
    val currentChunk: Int = 0,
    val totalChunks: Int = 0,
    val chunkFraction: Float = 0f,
    val stage: Stage = Stage.Downloading,
    val message: String = ""
) {
    enum class Stage { Downloading, Merging, Uploading, Done }

    val fraction: Float
        get() = if (totalChunks <= 0) 0f
        else ((currentChunk + chunkFraction) / totalChunks).coerceIn(0f, 1f)
}

/** 分块资源域名白名单（防 SSRF / 中间人） */
val SPLIT_HOST_WHITELIST = setOf(
    "chat-file.jwznb.com",
    "chat-file-oss.jwznb.com",
    "chat-storage1.jwznb.com"
)
