// ============================================================
// Uno — SplitFileDownloader.kt
// Canary `.splitfiles` 分块清单：解析清单 → 按 index 逐块下载 → 校验大小 → 合并落盘。
// 对齐 Murexide / Canary 的协议校验与防盗链处理；白名单域名 + 强制 HTTPS/443 + 手动跟随重定向每跳重校验。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import android.content.Context
import android.net.Uri
import com.uno.yhchat.data.network.UnoFileDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object SplitFileDownloader {
    private const val FILE_BASE_URL = "https://chat-file.jwznb.com/"
    private const val REFERER = "https://myapp.jwznb.com"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36"
    private const val MAX_MANIFEST = 4 * 1024 * 1024
    private const val MIB = 1024L * 1024

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    /** 解析结果：清单元信息 + 已严格校验的分块列表 */
    data class ParsedManifest(
        val manifest: SplitFileManifest,
        val parts: List<SplitPartEntry>
    )

    /** 解析 `.splitfiles` 清单；协议不匹配或非法时返回 null（当普通文件处理） */
    fun parseManifest(raw: String?): SplitFileManifest? = parseManifestWithParts(raw)?.manifest

    /** 严格解析清单并校验块数、序号、大小与总大小；失败返回 null */
    fun parseManifestWithParts(raw: String?): ParsedManifest? {
        if (raw.isNullOrBlank() || raw.length > MAX_MANIFEST) return null
        return runCatching {
            val obj = JSONObject(raw)
            require(obj.getString("protocol") == SplitFileManifest.PROTOCOL_NAME) { "分块协议不匹配" }
            require(obj.getInt("version") == 1) { "分块协议版本不支持" }
            val name = obj.getString("name").replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "merged_file" }
            val size = obj.getLong("size")
            val chunk = obj.getLong("chunkSize")
            val count = obj.getInt("count")
            val entries = obj.getJSONArray("parts")
            require(entries.length() in 1..RickkobeSplitProtocol.MAX_PARTS && count == entries.length()) { "分块数量无效" }
            require(chunk in 1..40 * MIB && size > 0 && size <= entries.length() * (chunk + 64 * 1024)) { "分块大小无效" }
            val parts = (0 until entries.length()).map { n ->
                val entry = entries.getJSONObject(n)
                SplitPartEntry(
                    index = entry.getInt("index"),
                    key = entry.getString("key"),
                    hash = entry.optString("hash").orEmpty(),
                    size = entry.getLong("size")
                )
            }.sortedBy { it.index }
            require(parts.withIndex().all { (index, part) -> part.index == index && part.size in 1..(chunk + 64 * 1024) }) {
                "分块索引或大小不符"
            }
            require(parts.sumOf { it.size } == size) { "分块总大小与清单不符" }
            val mime = obj.optString("mime").takeIf { it.isNotBlank() && it != "null" && it.length <= 160 }
            val manifest = SplitFileManifest(
                name = name,
                totalSize = size,
                chunkSize = chunk,
                count = count,
                mime = mime,
                parts = parts,
                createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            )
            ParsedManifest(manifest, parts)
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
            ) { "分块资源地址不在白名单内（${url.host}）" }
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

    /** 读取清单内容（限制 4MB），失败抛出带 HTTP 码的明确异常 */
    suspend fun loadManifestJson(fileKeyOrUrl: String): String = withContext(Dispatchers.IO) {
        openResource(resourceRequest(fileKeyOrUrl)).use { response ->
            check(response.isSuccessful) { "清单下载失败: HTTP ${response.code}" }
            val body = response.body ?: error("清单内容为空")
            check((body.contentLength() <= 0L) || body.contentLength() <= MAX_MANIFEST) { "分块清单过大" }
            val bytes = body.byteStream().use { it.readBytesLimited(MAX_MANIFEST) }
            bytes.toString(Charsets.UTF_8)
        }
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
     * 下载并合并所有分块，校验总大小后落到公共 Downloads/Uno 目录（带原文件 MIME）。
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
            var totalBytes = 0L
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
                                totalBytes += read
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
            val saved = UnoFileDownloader.saveToDownloads(context, mergedTmp, targetFileName, manifest.mime)
            onProgress(SplitProgress(total, total, stage = SplitProgress.Stage.Done))
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }

    private suspend fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            currentCoroutineContext().ensureActive()
            val n = read(buffer)
            if (n < 0) break
            check(output.size() + n <= limit) { "分块清单过大" }
            output.write(buffer, 0, n)
        }
        return output.toByteArray()
    }
}
