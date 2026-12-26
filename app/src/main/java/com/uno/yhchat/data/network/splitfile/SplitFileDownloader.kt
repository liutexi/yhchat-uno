// ============================================================
// Uno — SplitFileDownloader.kt
// Canary `.splitfiles` 分块下载：解析清单 → 按 index 逐块下载 → 校验大小 → 合并落盘。
// 遵循协议安全红线：白名单域名 + 强制 HTTPS/443 + 手动跟随重定向每跳重校验。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object SplitFileDownloader {
    private const val FILE_BASE_URL = "https://chat-file.jwznb.com/"
    private const val REFERER = "https://myapp.jwznb.com"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36"

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /** 解析 `.splitfiles` 清单内容；协议不匹配或非法时返回 null（当普通文件处理） */
    fun parseManifest(raw: String?): SplitFileManifest? {
        if (raw.isNullOrBlank() || raw.length > 200_000) return null
        return runCatching {
            val m = json.decodeFromString<SplitFileManifest>(raw)
            if (m.protocol != SplitFileManifest.PROTOCOL_NAME) return null
            if (m.parts.isEmpty() || m.totalSize <= 0L) return null
            if (m.parts.size != m.count) return null
            m
        }.getOrNull()
    }

    /** 白名单内安全打开资源，手动跟随重定向最多 5 跳，每跳重新校验域名 */
    suspend fun openResource(initial: Request): Response {
        var request = initial
        repeat(5) { hop ->
            currentCoroutineContext().ensureActive()
            val url = request.url
            require(
                url.isHttps && url.port == 443 &&
                    url.username.isEmpty() && url.password.isEmpty() &&
                    url.host in SPLIT_HOST_WHITELIST
            ) { "分块资源地址不在白名单内" }
            val response = client.newCall(request).execute()
            if (response.code !in setOf(301, 302, 303, 307, 308)) return response
            val location = response.header("Location")
            response.close()
            check(hop < 4 && location != null) { "分块重定向次数过多或缺少地址" }
            val next = url.resolve(location) ?: error("分块重定向地址无效")
            request = request.newBuilder().url(next).build()
        }
        error("分块重定向失败")
    }

    /** 由七牛 key 或完整 URL 构造带 Referer 的请求 */
    fun resourceRequest(keyOrUrl: String): Request {
        val url = when {
            keyOrUrl.startsWith("http://", true) || keyOrUrl.startsWith("https://", true) -> keyOrUrl
            else -> FILE_BASE_URL + keyOrUrl.trimStart('/')
        }
        return Request.Builder()
            .url(url)
            .header("Referer", REFERER)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
    }

    /**
     * 下载并合并所有分块，校验总大小后落到系统下载目录。
     * @param parts 可传清单 parts 或 Rickkobe 发现出的 parts（按 index 对应）
     */
    suspend fun downloadAndMerge(
        context: Context,
        manifest: SplitFileManifest,
        parts: List<SplitPartEntry> = manifest.parts,
        targetFileName: String = manifest.name,
        onProgress: (SplitProgress) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val workDir = File(context.cacheDir, "split_download_${System.currentTimeMillis()}")
        workDir.mkdirs()
        try {
            val ordered = parts.sortedBy { it.index }
            require(ordered.size == manifest.count) { "分块尚未收齐（${ordered.size}/${manifest.count}）" }
            val total = manifest.count
            val mergedTmp = File(workDir, "merged.tmp")
            val coroutine = currentCoroutineContext()
            FileOutputStream(mergedTmp).use { output ->
                ordered.forEachIndexed { position, part ->
                    coroutine.ensureActive()
                    onProgress(SplitProgress(position, total, stage = SplitProgress.Stage.Downloading))
                    openResource(resourceRequest(part.key)).use { response ->
                        check(response.isSuccessful) {
                            "第 ${position + 1}/$total 块下载失败: HTTP ${response.code}"
                        }
                        val body = response.body ?: error("第 ${position + 1} 块响应为空")
                        var written = 0L
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                coroutine.ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                written += read
                                check(written <= part.size) { "第 ${position + 1} 块长度超出索引" }
                                if (part.size > 0) {
                                    onProgress(
                                        SplitProgress(
                                            position, total,
                                            chunkFraction = (written.toFloat() / part.size).coerceIn(0f, 1f),
                                            stage = SplitProgress.Stage.Downloading
                                        )
                                    )
                                }
                            }
                        }
                        check(written == part.size) { "第 ${position + 1} 块大小不符" }
                    }
                }
            }
            onProgress(SplitProgress(total, total, stage = SplitProgress.Stage.Merging))
            check(mergedTmp.length() == manifest.totalSize) {
                "合并后大小不符：期望 ${manifest.totalSize}，实际 ${mergedTmp.length()}"
            }
            val saved = saveToDownloads(context, mergedTmp, targetFileName)
            onProgress(SplitProgress(total, total, stage = SplitProgress.Stage.Done))
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }

    /** 把合并结果写进系统下载目录（Android 10+ 走 MediaStore，无需存储权限） */
    fun saveToDownloads(context: Context, source: File, fileName: String): Uri {
        val safeName = fileName
            .replace(Regex("[/\\\\:*?\"<>|]"), "_")
            .ifBlank { "merged_file" }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("无法在下载目录创建文件")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("无法写入下载目录")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                check(resolver.update(uri, values, null, null) > 0) { "无法发布下载文件" }
                return uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, safeName)
            source.inputStream().use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            return Uri.fromFile(target)
        }
    }
}
