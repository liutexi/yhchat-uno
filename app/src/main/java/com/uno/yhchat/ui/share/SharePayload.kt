package com.uno.yhchat.ui.share

import android.net.Uri
import com.uno.yhchat.data.model.PostItem

/** 待分享到会话的内容：文章、文本、外部文件（可多个） */
sealed interface SharePayload {
    data class Post(val post: PostItem) : SharePayload
    data class Text(val text: String) : SharePayload
    data class Files(val items: List<FileItem>) : SharePayload

    data class FileItem(
        val uri: Uri,
        val mimeType: String? = null,
        val fileName: String = "",
        val size: Long = 0L
    )
}
