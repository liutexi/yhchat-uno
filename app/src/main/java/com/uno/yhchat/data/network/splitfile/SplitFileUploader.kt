// ============================================================
// Uno — SplitFileUploader.kt
// 分块上传：把大文件切成 32MiB 块逐块传七牛，再把汇总清单（.splitfiles）
// 作为普通文件发出。清单本身很小，纯客户端完成，不依赖服务端/机器人配合。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.uno.yhchat.data.network.QiniuUploader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest
import java.util.UUID

object SplitFileUploader {
    private val json = Json { ignoreUnknownKeys = true }

    /** 分块上传结果：清单 key 与清单文件消息可用的展示信息 */
    data class Result(
        val manifestKey: String,
        val manifestUrl: String,
        val manifestFileName: String,
        val originalName: String,
        val totalSize: Long,
        val chunks: Int
    )

    /**
     * 把 Uri 指向的文件分块上传，返回 `.splitfiles` 清单的上传结果。
     * 发送方据此把清单作为普通文件消息发出即可。
     */
    suspend fun uploadSplit(
        context: Context,
        uri: Uri,
        userToken: String,
        chunkSize: Long = SplitFileManifest.DEFAULT_CHUNK_SIZE,
        onProgress: (SplitProgress) -> Unit = {}
    ): Result = withContext(Dispatchers.IO) {
        require(chunkSize in (1024L * 1024)..(64L * 1024 * 1024)) { "分块大小无效" }
        val fileName = displayName(context, uri)
        val source = readToCache(context, uri)
        try {
            val totalSize = source.length()
            require(totalSize > 0L) { "文件内容为空" }
            val count = ((totalSize + chunkSize - 1) / chunkSize).toInt()
            val batchId = UUID.randomUUID().toString().replace("-", "")
            val parts = mutableListOf<SplitPartEntry>()
            val coroutine = currentCoroutineContext()

            source.inputStream().use { input ->
                for (index in 0 until count) {
                    coroutine.ensureActive()
                    val expected = minOf(chunkSize, totalSize - index * chunkSize)
                    val bytes = input.readNBytes(expected.toInt())
                    require(bytes.size.toLong() == expected) { "读取第 ${index + 1} 块不完整" }
                    onProgress(
                        SplitProgress(index, count, stage = SplitProgress.Stage.Uploading)
                    )
                    // 以 md5 + 序号命名，避免不同分块撞 key
                    val key = "split/$batchId/${index.toString().padStart(5, '0')}_${md5Hex(bytes)}.bin"
                    val (uploadedKey, hash) = QiniuUploader.uploadFileBytes(
                        bytes = bytes,
                        userToken = userToken,
                        key = key
                    ) { fraction ->
                        onProgress(
                            SplitProgress(index, count, chunkFraction = fraction, stage = SplitProgress.Stage.Uploading)
                        )
                    }
                    parts += SplitPartEntry(index = index, key = uploadedKey, hash = hash, size = bytes.size.toLong())
                }
            }

            val manifest = SplitFileManifest(
                name = fileName,
                totalSize = totalSize,
                chunkSize = chunkSize,
                count = count,
                mime = context.contentResolver.getType(uri),
                parts = parts
            )
            val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)
            val manifestKey = "split/$batchId/$fileName.splitfiles"
            val (key, _) = QiniuUploader.uploadFileBytes(manifestBytes, userToken, manifestKey)
            onProgress(SplitProgress(count, count, stage = SplitProgress.Stage.Done))

            Result(
                manifestKey = key,
                manifestUrl = QiniuUploader.fileUrl(key),
                manifestFileName = "$fileName.splitfiles",
                originalName = fileName,
                totalSize = totalSize,
                chunks = count
            )
        } finally {
            runCatching { source.delete() }
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
        return name?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.takeIf { it.isNotBlank() }
            ?: "file_${System.currentTimeMillis()}"
    }

    private fun readToCache(context: Context, uri: Uri): File {
        val target = File(context.cacheDir, "split_upload_${UUID.randomUUID()}.bin")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: throw java.io.IOException("无法读取文件")
        return target
    }

    private fun md5Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        return digest.joinToString("") { "%02x".format(it.toInt() and 255) }
    }
}
