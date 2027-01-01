// ============================================================
// Uno — SplitFileController.kt
// 聊天层调用入口：识别 `.splitfiles` 清单并下载合并；普通文件回退到系统下载。
// ============================================================
package com.uno.yhchat.data.network.splitfile

import com.uno.yhchat.ui.common.UnoToast
import android.content.Context

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SplitFileController {

    /**
     * 尝试按分块清单下载。
     * @return true 表示这是 `.splitfiles` 清单，已接管下载（不论成功与否）；false 表示普通文件，应走默认下载。
     */
    suspend fun handleDownload(
        context: Context,
        fileName: String,
        fileKeyOrUrl: String,
        onStatus: (String) -> Unit = {}
    ): Boolean {
        if (!fileName.endsWith(SplitFileManifest.FILE_EXTENSION, ignoreCase = true)) return false
        withContext(Dispatchers.IO) {
            onStatus("读取分块清单…")
            val request = SplitFileDownloader.resourceRequest(fileKeyOrUrl)
            val manifestJson = SplitFileDownloader.openResource(request).use { response ->
                check(response.isSuccessful) { "清单下载失败: HTTP ${response.code}" }
                response.body?.string() ?: error("清单内容为空")
            }
            val manifest = SplitFileDownloader.parseManifest(manifestJson)
                ?: error("清单格式无效或协议不匹配")
            val result = SplitFileDownloader.downloadAndMerge(context, manifest) { p ->
                onStatus(
                    when (p.stage) {
                        SplitProgress.Stage.Merging -> "合并文件…"
                        SplitProgress.Stage.Done -> "下载完成"
                        else -> "分块下载 ${p.currentChunk + 1}/${p.totalChunks} · ${(p.fraction * 100).toInt()}%"
                    }
                )
            }
            result.getOrThrow()
        }
        return true
    }

    /** 供 UI 的带提示封装 */
    suspend fun handleDownloadWithToast(
        context: Context,
        fileName: String,
        fileKeyOrUrl: String,
        onStatus: (String) -> Unit = {}
    ): Boolean = runCatching {
        handleDownload(context, fileName, fileKeyOrUrl, onStatus)
    }.getOrElse { error ->
        UnoToast.show("分块下载失败：${error.message ?: "未知错误"}", durationMillis = 3200L)
        true
    }
}
