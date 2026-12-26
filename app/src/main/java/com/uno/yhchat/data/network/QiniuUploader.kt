// ============================================================
// Uno — QiniuUploader.kt
// 图片上传：拿七牛 token → 查上传域名 → multipart 直传 → 返回 key。
// 仅用 OkHttp + kotlinx.serialization（项目已有依赖），零新增依赖。
// 基于已验证的上传流程做了精简与容错。
// ============================================================
package com.uno.yhchat.data.network

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

object QiniuUploader {
    // 图片：chat-68 桶，上传 z2，展示 chat-img
    private const val TOKEN_URL = "https://chat-go.jwzhd.com/v1/misc/qiniu-token"
    private const val DEFAULT_HOST = "upload-z2.qiniup.com"
    private const val BUCKET = "chat-68"
    private const val IMAGE_BASE_URL = "https://chat-img.jwznb.com"

    // 视频：chat68-video 桶，上传华东 2，展示 chat-video1（对齐 Murexide 已验证配置）
    private const val VIDEO_TOKEN_URL = "https://chat-go.jwzhd.com/v1/misc/qiniu-token-video"
    private const val VIDEO_DEFAULT_HOST = "upload-cn-east-2.qiniup.com"
    private const val VIDEO_BUCKET = "chat68-video"
    private const val VIDEO_BASE_URL = "https://chat-video1.jwznb.com"

    // 文件：qiniu-token2 桶，上传 z2，展示 chat-file（对齐 Murexide 已验证配置）
    private const val FILE_TOKEN_URL = "https://chat-go.jwzhd.com/v1/misc/qiniu-token2"
    private const val FILE_DEFAULT_HOST = "upload-z2.qiniup.com"
    private const val FILE_BUCKET = "chat68-file"
    private const val FILE_BASE_URL = "https://chat-file.jwznb.com"

    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /** 上传结果：key 是七牛对象 key，url 是可直接显示的完整地址 */
    data class UploadResult(val key: String, val url: String, val fileName: String = "", val size: Long = 0L)

    /** 读取 Uri 对应的文件字节数 */
    fun fileSize(context: Context, uri: Uri): Long {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.SIZE)
                if (idx >= 0) {
                    val size = c.getLong(idx)
                    if (size > 0) return size
                }
            }
        }
        return context.contentResolver.openInputStream(uri)?.use { input ->
            var total = 0L
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
            }
            total
        } ?: 0L
    }

    /** 由七牛 key 拼文件展示地址 */
    fun fileUrl(key: String): String =
        if (key.startsWith("http", true)) key else "$FILE_BASE_URL/${key.trimStart('/')}"

    /** 从 Uri 读取原始文件名（用于文件消息展示） */
    fun displayFileName(context: Context, uri: Uri): String {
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

    /**
     * 从 Uri 读取图片并上传到七牛。
     * @param onProgress 0..1 进度回调（拿不到精确进度时为 0 / 1）
     */
    suspend fun uploadImage(
        context: Context,
        uri: Uri,
        userToken: String,
        onProgress: (Float) -> Unit = {}
    ): UploadResult = withContext(Dispatchers.IO) {
        if (userToken.isBlank()) throw IOException("登录凭证为空")

        // 1) 读取 Uri 字节 + 推断扩展名
        val bytes = readBytes(context, uri)
        if (bytes.isEmpty()) throw IOException("图片内容为空")
        val ext = inferExtension(context, uri, bytes)
        val key = md5Hex(bytes) + "." + ext

        // 2) 拿 token
        val uploadToken = getUploadToken(userToken)

        // 3) 查上传域名（失败则用默认）
        val host = queryUploadHost(uploadToken)
        onProgress(0.1f)

        // 4) multipart 直传
        val mediaType = "application/octet-stream".toMediaTypeOrNull()
            ?: throw IOException("媒体类型无效")
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("token", uploadToken)
            .addFormDataPart("key", key)
            .addFormDataPart(
                "file",
                "image_${UUID.randomUUID().toString().take(8)}.$ext",
                bytes.toRequestBody(mediaType)
            )
            .build()

        val uploadResp = post("https://$host", body)
        // 域名不对时回退默认域名重试一次
        val finalResp = if (!uploadResp.first && uploadResp.second.contains("no such domain", true)) {
            post("https://$DEFAULT_HOST", body)
        } else uploadResp

        if (!finalResp.first) throw IOException("上传失败: ${finalResp.second.take(200)}")
        onProgress(1f)

        val url = if (key.startsWith("http")) key else "$IMAGE_BASE_URL/$key"
        UploadResult(key = key, url = url)
    }

    private fun readBytes(context: Context, uri: Uri): ByteArray =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("无法读取图片")

    private fun inferExtension(context: Context, uri: Uri, bytes: ByteArray): String {
        // 优先从文件名取扩展名
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
        val fromName = name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
        if (!fromName.isNullOrBlank() && fromName.matches(Regex("jpg|jpeg|png|gif|webp|bmp"))) {
            return fromName
        }
        // 兜底：按魔数推断
        if (bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) return "jpg"
        if (bytes.size >= 8 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'N'.code.toByte()) return "png"
        if (bytes.size >= 6 && String(bytes, 0, 6, Charsets.US_ASCII).let { it == "GIF87a" || it == "GIF89a" }) return "gif"
        if (bytes.size >= 12 && String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" && String(bytes, 8, 4, Charsets.US_ASCII) == "WEBP") return "webp"
        return "jpg"
    }

    /**
     * 上传视频到七牛并拿到 key。
     * 用视频专用 token 接口 / bucket / 上传域名，展示域名为 chat-video1。
     */
    suspend fun uploadVideo(
        context: Context,
        uri: Uri,
        userToken: String,
        onProgress: (Float) -> Unit = {}
    ): UploadResult = withContext(Dispatchers.IO) {
        if (userToken.isBlank()) throw IOException("登录凭证为空")

        val bytes = readBytes(context, uri)
        if (bytes.isEmpty()) throw IOException("视频内容为空")
        val ext = inferVideoExtension(context, uri)
        val key = md5Hex(bytes) + "." + ext

        val uploadToken = getUploadToken(userToken, VIDEO_TOKEN_URL)
        val host = queryUploadHost(uploadToken, VIDEO_DEFAULT_HOST, VIDEO_BUCKET)
        onProgress(0.1f)

        val mediaType = "video/$ext".toMediaTypeOrNull()
            ?: "application/octet-stream".toMediaTypeOrNull()
            ?: throw IOException("媒体类型无效")
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("token", uploadToken)
            .addFormDataPart("key", key)
            .addFormDataPart(
                "file",
                "video_${UUID.randomUUID().toString().take(8)}.$ext",
                bytes.toRequestBody(mediaType)
            )
            .build()

        val uploadResp = post("https://$host", body)
        val finalResp = if (!uploadResp.first && uploadResp.second.contains("no such domain", true)) {
            post("https://$VIDEO_DEFAULT_HOST", body)
        } else uploadResp
        if (!finalResp.first) throw IOException("上传失败: ${finalResp.second.take(200)}")
        onProgress(1f)

        val url = if (key.startsWith("http")) key else "$VIDEO_BASE_URL/$key"
        UploadResult(key = key, url = url)
    }

    /**
     * 上传任意文件到七牛（文件消息）：走 qiniu-token2 / chat68-file 桶，
     * key 用「文件 md5.原扩展名」，展示域名 chat-file.jwznb.com。
     */
    suspend fun uploadFile(
        context: Context,
        uri: Uri,
        userToken: String,
        onProgress: (Float) -> Unit = {}
    ): UploadResult = withContext(Dispatchers.IO) {
        if (userToken.isBlank()) throw IOException("登录凭证为空")

        val bytes = readBytes(context, uri)
        if (bytes.isEmpty()) throw IOException("文件内容为空")
        val fileName = displayFileName(context, uri)
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            .takeIf { it.isNotBlank() && it.matches(Regex("[a-z0-9]{1,16}")) } ?: "bin"
        val key = md5Hex(bytes) + "." + ext

        val uploadToken = getUploadToken(userToken, FILE_TOKEN_URL)
        val host = queryUploadHost(uploadToken, FILE_DEFAULT_HOST, FILE_BUCKET)
        onProgress(0.1f)

        val mediaType = "application/octet-stream".toMediaTypeOrNull()
            ?: throw IOException("媒体类型无效")
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("token", uploadToken)
            .addFormDataPart("key", key)
            .addFormDataPart("file", fileName, bytes.toRequestBody(mediaType))
            .build()

        val uploadResp = post("https://$host", body)
        val finalResp = if (!uploadResp.first && uploadResp.second.contains("no such domain", true)) {
            post("https://$FILE_DEFAULT_HOST", body)
        } else uploadResp
        if (!finalResp.first) throw IOException("上传失败: ${finalResp.second.take(200)}")
        onProgress(1f)

        val url = if (key.startsWith("http")) key else "$FILE_BASE_URL/$key"
        UploadResult(key = key, url = url, fileName = fileName, size = bytes.size.toLong())
    }

    /** 上传任意字节分块到七牛文件桶，返回 key 与 hash（ETag）。供分块上传协议复用。 */
    suspend fun uploadFileBytes(
        bytes: ByteArray,
        userToken: String,
        key: String,
        onProgress: (Float) -> Unit = {}
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        if (userToken.isBlank()) throw IOException("登录凭证为空")
        if (bytes.isEmpty()) throw IOException("分块内容为空")

        val uploadToken = getUploadToken(userToken, FILE_TOKEN_URL)
        val host = queryUploadHost(uploadToken, FILE_DEFAULT_HOST, FILE_BUCKET)
        onProgress(0.1f)

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("token", uploadToken)
            .addFormDataPart("key", key)
            .addFormDataPart(
                "file",
                key.substringAfterLast('/'),
                bytes.toRequestBody("application/octet-stream".toMediaTypeOrNull())
            )
            .build()

        val uploadResp = post("https://$host", body)
        val finalResp = if (!uploadResp.first && uploadResp.second.contains("no such domain", true)) {
            post("https://$FILE_DEFAULT_HOST", body)
        } else uploadResp
        if (!finalResp.first) throw IOException("分块上传失败: ${finalResp.second.take(200)}")
        onProgress(1f)

        val hash = runCatching {
            json.parseToJsonElement(finalResp.second).jsonObject["hash"]?.jsonPrimitive?.content.orEmpty()
        }.getOrDefault("")
        key to hash
    }

    private fun inferVideoExtension(context: Context, uri: Uri): String {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) name = c.getString(idx)
            }
        }
        val fromName = name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
        if (!fromName.isNullOrBlank() &&
            fromName.matches(Regex("mp4|avi|mov|mkv|flv|wmv|3gp"))
        ) return fromName
        return "mp4"
    }

    private fun getUploadToken(
        userToken: String,
        tokenUrl: String = TOKEN_URL
    ): String {
        val request = Request.Builder().url(tokenUrl).header("token", userToken).get().build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IOException("获取上传凭证失败: HTTP ${resp.code}")
            return try {
                json.parseToJsonElement(body).jsonObject["data"]
                    ?.jsonObject?.get("token")?.jsonPrimitive?.content
                    ?: throw IOException("上传凭证缺失")
            } catch (e: IOException) {
                throw e
            } catch (e: Exception) {
                throw IOException("解析上传凭证失败: ${e.message}")
            }
        }
    }

    private fun queryUploadHost(
        uploadToken: String,
        defaultHost: String = DEFAULT_HOST,
        bucket: String = BUCKET
    ): String {
        val ak = uploadToken.substringBefore(":")
        val url = "https://api.qiniu.com/v4/query?ak=$ak&bucket=$bucket"
        return try {
            client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                if (!resp.isSuccessful) return defaultHost
                val obj = json.parseToJsonElement(resp.body?.string().orEmpty()).jsonObject
                val domains = obj["hosts"]?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("up")?.jsonObject?.get("domains")?.jsonArray
                val host = domains?.firstOrNull()?.jsonPrimitive?.content
                if (host.isNullOrBlank()) defaultHost else host
            }
        } catch (_: Exception) {
            defaultHost
        }
    }

    /** @return Pair(是否成功, 响应体) */
    private fun post(url: String, body: okhttp3.RequestBody): Pair<Boolean, String> =
        client.newCall(Request.Builder().url(url).post(body).build()).execute().use { resp ->
            resp.isSuccessful to resp.body?.string().orEmpty()
        }

    private fun md5Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}
