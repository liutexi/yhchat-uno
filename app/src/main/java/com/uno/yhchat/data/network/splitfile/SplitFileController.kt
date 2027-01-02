// ============================================================
// Uno — SplitFileController.kt
// 聊天层分块下载入口：同时支持 Canary `.splitfiles` 清单与 Yunhu-rickkobe `yh-laoda` 文本清单，
// 下载合并后返回公共下载目录 Uri，供 UI 展示「已下载 · 点击打开」。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import android.content.Context
import android.net.Uri
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.data.network.UnoFileDownloader
import com.uno.yhchat.ui.common.UnoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

object SplitFileController {
    private const val CONTENT_TYPE_TEXT = 1
    private const val CONTENT_TYPE_FILE = 4

    data class SplitDownloadResult(val uri: Uri, val fileName: String, val size: Long)

    /** 判断消息是否为分块清单（.splitfiles 文件消息，或 yh-laoda 文本清单） */
    fun isSplitAnchor(message: ChatMessage): Boolean =
        message.content.fileName.endsWith(SplitFileManifest.FILE_EXTENSION, ignoreCase = true) ||
            (message.contentType == CONTENT_TYPE_TEXT &&
                RickkobeSplitProtocol.parse(message.content.text) != null)

    /**
     * 统一分块下载入口。
     * @param anchor 点击的清单消息
     * @param initialMessages 当前已加载的消息（老→新）
     * @param loadPage 按游标 msgId 向前分页加载更早的消息；null 表示从最新一页开始
     * @param onStatus 中文状态文案，用于气泡进度显示
     */
    suspend fun downloadSplit(
        context: Context,
        anchor: ChatMessage,
        initialMessages: List<ChatMessage>,
        loadPage: suspend (String?) -> List<ChatMessage>,
        onStatus: (String) -> Unit = {}
    ): Result<SplitDownloadResult> = withContext(Dispatchers.IO) {
        val rickkobe = if (anchor.contentType == CONTENT_TYPE_TEXT) {
            RickkobeSplitProtocol.parse(anchor.content.text)
        } else null
        if (rickkobe != null) {
            downloadRickkobe(context, anchor, rickkobe, initialMessages, loadPage, onStatus)
        } else {
            downloadCanary(context, anchor, onStatus)
        }
    }

    /** Canary `.splitfiles` 清单 */
    private suspend fun downloadCanary(
        context: Context,
        anchor: ChatMessage,
        onStatus: (String) -> Unit
    ): Result<SplitDownloadResult> {
        onStatus("读取分块清单…")
        val json = SplitFileDownloader.loadManifestJson(anchor.content.fileUrl)
        val parsed = SplitFileDownloader.parseManifestWithParts(json)
            ?: error("清单格式无效或协议不匹配")
        val result = SplitFileDownloader.downloadAndMerge(
            context = context,
            manifest = parsed.manifest,
            parts = parsed.parts,
            targetFileName = parsed.manifest.name
        ) { p ->
            onStatus(
                when (p.stage) {
                    SplitProgress.Stage.Merging -> "合并文件…"
                    SplitProgress.Stage.Done -> "下载完成"
                    else -> "分块下载 ${p.currentChunk + 1}/${p.totalChunks} · ${(p.fraction * 100).toInt()}%"
                }
            )
        }
        return result.map { SplitDownloadResult(it, parsed.manifest.name, parsed.manifest.totalSize) }
    }

    /** Yunhu-rickkobe `yh-laoda`：从聊天消息中收集分块并校验整体 SHA-256 / MD5 */
    private suspend fun downloadRickkobe(
        context: Context,
        anchor: ChatMessage,
        envelope: RickkobeSplitProtocol.Envelope,
        initialMessages: List<ChatMessage>,
        loadPage: suspend (String?) -> List<ChatMessage>,
        onStatus: (String) -> Unit
    ): Result<SplitDownloadResult> {
        val manifest = envelope.manifest
        val found = sortedMapOf<Int, RickkobeSplitProtocol.Part>()
        fun ingest(messages: List<ChatMessage>) {
            for (message in messages) {
                if (message.isRecalled || message.sender.id != anchor.sender.id ||
                    message.chatId != anchor.chatId || message.direction != anchor.direction
                ) continue
                val candidates = if (message.contentType == CONTENT_TYPE_TEXT) {
                    val other = RickkobeSplitProtocol.parse(message.content.text)
                    when {
                        other == null -> emptyList()
                        other.manifest.id == manifest.id -> {
                            check(other.manifest == manifest) { "同一传输的清单内容冲突" }
                            other.parts
                        }
                        else -> emptyList()
                    }
                } else listOfNotNull(RickkobeSplitProtocol.fromMessage(message, manifest))
                for (part in candidates) {
                    val old = found[part.index]
                    check(old == null || (old.key == part.key && old.size == part.size && old.sha256 == part.sha256)) {
                        "分块索引冲突"
                    }
                    found[part.index] = part
                }
            }
        }
        onStatus("收集分块消息…")
        ingest(initialMessages)
        var cursor: String? = null
        val visited = HashSet<String>()
        for (page in 0 until 1000) {
            currentCoroutineContext().ensureActive()
            if (found.size == manifest.count) break
            val messages = loadPage(cursor)
            if (messages.isEmpty()) break
            ingest(messages)
            val oldest = messages.minWithOrNull(
                compareBy<ChatMessage> { it.msgSeq.takeIf { seq -> seq > 0 } ?: Long.MAX_VALUE }
                    .thenBy { it.sendTimestampMs }
            ) ?: break
            if (!visited.add(oldest.msgId)) break
            cursor = oldest.msgId
        }
        check(found.size == manifest.count) {
            "分块尚未收齐（${found.size}/${manifest.count}），请等待发送完成后重试"
        }

        val folder = File(context.cacheDir, "split_download_${UUID.randomUUID()}")
        check(folder.mkdirs()) { "无法创建下载缓存" }
        try {
            val merged = File(folder, "merged")
            val wholeSha = MessageDigest.getInstance("SHA-256")
            val wholeMd5 = MessageDigest.getInstance("MD5")
            var total = 0L
            val parts = found.values.toList()
            FileOutputStream(merged).use { output ->
                parts.forEachIndexed { position, part ->
                    currentCoroutineContext().ensureActive()
                    onStatus("分块下载 ${position + 1}/${parts.size}")
                    var written = 0L
                    SplitFileDownloader.openResource(SplitFileDownloader.resourceRequest(part.key)).use { response ->
                        check(response.isSuccessful) { "第 ${position + 1} 块下载失败: HTTP ${response.code}" }
                        val body = response.body ?: error("第 ${position + 1} 块响应为空")
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read <= 0) break
                                written += read
                                check(written <= part.size) { "第 ${position + 1} 块长度超出清单" }
                                output.write(buffer, 0, read)
                                wholeSha.update(buffer, 0, read)
                                wholeMd5.update(buffer, 0, read)
                                total += read
                                onStatus(
                                    "分块下载 ${position + 1}/${parts.size} · " +
                                        "${(total.toFloat() / manifest.size * 100).toInt()}%"
                                )
                            }
                        }
                    }
                    check(written == part.size) { "第 ${position + 1} 块大小不符" }
                }
            }
            check(merged.length() == manifest.size) { "合并后文件大小不符" }
            check(hex(wholeSha.digest()) == manifest.sha256 && hex(wholeMd5.digest()) == manifest.md5) {
                "完整文件校验失败"
            }
            onStatus("保存文件…")
            val uri = UnoFileDownloader.saveToDownloads(context, merged, manifest.name, manifest.mime)
            return Result.success(SplitDownloadResult(uri, manifest.name, manifest.size))
        } finally {
            runCatching { folder.deleteRecursively() }
        }
    }

    /** 带提示的兼容入口：仅处理 Canary `.splitfiles`，返回 true 表示已接管 */
    suspend fun handleDownloadWithToast(
        context: Context,
        fileName: String,
        fileKeyOrUrl: String,
        onStatus: (String) -> Unit = {}
    ): Boolean {
        if (!fileName.endsWith(SplitFileManifest.FILE_EXTENSION, ignoreCase = true)) return false
        return runCatching {
            val json = SplitFileDownloader.loadManifestJson(fileKeyOrUrl)
            val parsed = SplitFileDownloader.parseManifestWithParts(json)
                ?: error("清单格式无效或协议不匹配")
            val result = SplitFileDownloader.downloadAndMerge(context, parsed.manifest, parsed.parts) { p ->
                onStatus(
                    when (p.stage) {
                        SplitProgress.Stage.Merging -> "合并文件…"
                        SplitProgress.Stage.Done -> "下载完成"
                        else -> "分块下载 ${p.currentChunk + 1}/${p.totalChunks} · ${(p.fraction * 100).toInt()}%"
                    }
                )
            }
            result.getOrThrow()
            UnoToast.show("已还原并保存：$fileName")
            true
        }.getOrElse { error ->
            UnoToast.show("分块下载失败：${error.message ?: "未知错误"}", durationMillis = 3500L)
            true
        }
    }

    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it.toInt() and 255) }
}
