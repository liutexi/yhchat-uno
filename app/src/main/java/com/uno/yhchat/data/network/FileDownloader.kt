// ============================================================
// Uno — FileDownloader.kt
// 普通文件下载：OkHttp 直连（带云湖 CDN Referer / UA）→ 写入公共 Downloads/Uno，
// 不依赖系统 DownloadManager，避免部分 ROM 拦截或防盗链 Referer 丢失导致下载失败。
// ============================================================
package com.uno.yhchat.data.network

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import com.uno.yhchat.ui.common.UnoToast
import com.uno.yhchat.ui.common.fileDisplayUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object UnoFileDownloader {
    private const val REFERER = "https://myapp.jwznb.com"
    private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36"
    private const val DOWNLOAD_SUBDIR = "Uno"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val original = chain.request()
            val builder = original.newBuilder().header("User-Agent", USER_AGENT)
            // 只对本站 CDN 补 Referer，避免第三方文件因防盗链 Referer 被拒
            val host = original.url.host
            if (host.endsWith("jwznb.com", ignoreCase = true) ||
                host.endsWith("jwzhd.com", ignoreCase = true) ||
                host.endsWith("jwznb.cn", ignoreCase = true)
            ) {
                builder.header("Referer", REFERER)
            }
            chain.proceed(builder.build())
        }
        .build()

    /**
     * 下载文件到公共下载目录的 Uno 子目录。
     * @param onProgress 0f..1f，无法获取总长度时回调 0f
     * @return 已保存文件的 content:// 或 file:// Uri
     */
    suspend fun download(
        context: Context,
        rawUrl: String,
        fileName: String,
        expectedSize: Long = 0L,
        onProgress: (Float) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        val url = fileDisplayUrl(rawUrl)
        if (url.isBlank()) return@withContext Result.failure(IllegalArgumentException("文件地址无效"))
        val safeName = fileName.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "download" }
        val coroutine = currentCoroutineContext()
        try {
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("HTTP ${response.code}"))
                }
                val body = response.body ?: return@withContext Result.failure(IllegalStateException("响应为空"))
                val total = body.contentLength().takeIf { it > 0 } ?: expectedSize.takeIf { it > 0 } ?: 0L
                val target = createDownloadTarget(context, safeName)
                var written = 0L
                var lastReport = 0L
                try {
                    target.outputStream().use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                coroutine.ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                output.write(buffer, 0, read)
                                written += read
                                val now = System.currentTimeMillis()
                                if (total > 0 && (now - lastReport > 120 || written == total)) {
                                    lastReport = now
                                    onProgress((written.toFloat() / total).coerceIn(0f, 1f))
                                }
                            }
                        }
                    }
                    if (written <= 0L) error("文件内容为空")
                    target.finish(written)
                    if (total > 0) onProgress(1f)
                    Result.success(target.uri)
                } catch (e: Exception) {
                    target.abort()
                    Result.failure(e)
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * 把已合并/已下载的临时文件发布到公共 Downloads/Uno 目录，带正确 MIME。
     * 供分块下载还原后保存使用；Android 10+ 走 MediaStore，无需存储权限。
     */
    fun saveToDownloads(
        context: Context,
        source: File,
        fileName: String,
        mime: String? = null
    ): Uri {
        val safeName = fileName.replace(Regex("[/\\\\:*?\"<>|]"), "_").ifBlank { "merged_file" }
        val ext = safeName.substringAfterLast('.', "")
        val resolvedMime = mime
            ?.takeIf { it.length <= 160 && it.none { c -> c.code < 32 } }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "application/octet-stream"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_SUBDIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw IllegalStateException("无法在下载目录创建文件")
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    source.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("无法写入下载目录")
                val done = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                    put(MediaStore.Downloads.SIZE, source.length())
                }
                check(resolver.update(uri, done, null, null) > 0) { "无法发布下载文件" }
                uri
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), DOWNLOAD_SUBDIR)
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, safeName)
            source.inputStream().use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
            Uri.fromFile(target)
        }
    }

    /** 打开已下载的文件；APK 走系统安装器，其余交给能处理该 MIME 的应用 */
    fun open(context: Context, uri: Uri, fileName: String) {
        val ext = fileName.substringAfterLast('.', "")
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: if (ext.equals("apk", ignoreCase = true)) "application/vnd.android.package-archive"
            else "application/octet-stream"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure {
                runCatching { context.startActivity(Intent.createChooser(intent, "打开文件")) }
                    .onFailure { UnoToast.show("无法打开该文件") }
            }
    }

    private fun createDownloadTarget(context: Context, safeName: String): DownloadTarget {
        val mime = MimeTypeMap.getSingleton()
            .getMimeTypeFromExtension(safeName.substringAfterLast('.', ""))
            ?: "application/octet-stream"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_SUBDIR")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("无法在下载目录创建文件")
            val stream = resolver.openOutputStream(uri)
                ?: throw IllegalStateException("无法写入下载目录")
            DownloadTarget(
                uri = uri,
                output = stream,
                onFinish = {
                    val done = ContentValues().apply {
                        put(MediaStore.Downloads.IS_PENDING, 0)
                        put(MediaStore.Downloads.SIZE, it)
                    }
                    check(resolver.update(uri, done, null, null) > 0) { "无法发布下载文件" }
                },
                onAbort = { runCatching { resolver.delete(uri, null, null) } }
            )
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), DOWNLOAD_SUBDIR)
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, safeName)
            DownloadTarget(
                uri = Uri.fromFile(file),
                output = FileOutputStream(file),
                onFinish = {}
            )
        }
    }

    private class DownloadTarget(
        val uri: Uri,
        private val output: java.io.OutputStream,
        private val onFinish: (Long) -> Unit,
        private val onAbort: () -> Unit = {}
    ) {
        fun outputStream(): java.io.OutputStream = output
        fun finish(size: Long) = onFinish(size)
        fun abort() {
            runCatching { output.close() }
            onAbort()
        }
    }

    /** 兼容旧入口：在协程里直接下载并弹出结果提示 */
    suspend fun downloadWithToast(
        context: Context,
        rawUrl: String,
        fileName: String,
        expectedSize: Long = 0L,
        onProgress: (Float) -> Unit = {}
    ): Uri? {
        val result = download(context, rawUrl, fileName, expectedSize, onProgress)
        return result.fold(
            onSuccess = {
                UnoToast.show("已保存到下载目录：$fileName")
                it
            },
            onFailure = {
                UnoToast.show("下载失败：${it.message ?: "未知错误"}")
                null
            }
        )
    }
}
