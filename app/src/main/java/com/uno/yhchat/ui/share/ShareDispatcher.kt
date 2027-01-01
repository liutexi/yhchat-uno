package com.uno.yhchat.ui.share

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.ProtoDecoder
import com.uno.yhchat.data.network.QiniuUploader
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.splitfile.SplitFileUploader
import com.uno.yhchat.proto.AddressBookListRequest
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.MsgSendRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** 把 SharePayload 发送到指定会话；文件 > 40MB 自动走 Canary .splitfiles 分块上传 */
suspend fun sendSharePayload(
    context: Context,
    token: String,
    target: Contact,
    payload: SharePayload,
    onProgress: (String) -> Unit = {}
): Result<Unit> = runCatching {
    when (payload) {
        is SharePayload.Post -> sendPost(context, token, target, payload.post)
        is SharePayload.Text -> sendText(context, token, target, payload.text)
        is SharePayload.Files -> {
            for (item in payload.items) {
                sendFileItem(context, token, target, item, onProgress)
            }
        }
    }
}

private suspend fun sendPost(
    context: Context,
    token: String,
    target: Contact,
    post: com.uno.yhchat.data.model.PostItem
) {
    val summary = post.content
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("!?\\[([^]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("[#>*`_~\\-]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(160)
    val content = Content.newBuilder()
        .setPostId(post.id.toString())
        .setPostTitle(post.title.ifBlank { "云湖社区文章" })
        .setPostContent(summary)
        .setPostContentType(post.contentType.toString())
        .build()
    dispatch(token, target, contentType = 6, content = content)
}

private suspend fun sendText(context: Context, token: String, target: Contact, text: String) {
    val content = Content.newBuilder().setText(text.trim()).build()
    dispatch(token, target, contentType = 1, content = content)
}

private suspend fun sendFileItem(
    context: Context,
    token: String,
    target: Contact,
    item: SharePayload.FileItem,
    onProgress: (String) -> Unit
) {
    val appCtx = context.applicationContext
    val settings = UnoApplication.instance.settingsDataStore
    val splitEnabled = settings.splitUploadEnabledFlow.firstOrNull() ?: true
    val chunkMib = settings.splitChunkMibFlow.firstOrNull() ?: 32f
    val thresholdMb = settings.splitThresholdMbFlow.firstOrNull() ?: 40f
    val size = item.size.takeIf { it > 0 } ?: QiniuUploader.fileSize(appCtx, item.uri)
    val useSplit = splitEnabled && size > (thresholdMb * 1024 * 1024).toLong()
    val mime = item.mimeType.orEmpty()

    if (useSplit) {
        onProgress("分块上传 ${item.fileName.ifBlank { "文件" }}…")
        val split = SplitFileUploader.uploadSplit(
            context = appCtx,
            uri = item.uri,
            userToken = token,
            chunkSize = (chunkMib * 1024 * 1024).toLong()
        )
        dispatch(
            token, target, contentType = 4,
            content = Content.newBuilder()
                .setFileName(split.manifestFileName)
                .setFileUrl(split.manifestUrl)
                .setFileSize(size)
                .build()
        )
        return
    }

    when {
        mime.startsWith("image/") -> {
            onProgress("上传图片 ${item.fileName.ifBlank { "" }}…")
            val result = QiniuUploader.uploadImage(appCtx, item.uri, token)
            dispatch(
                token, target, contentType = 2,
                content = Content.newBuilder().setStickerUrl(result.key).build()
            )
        }
        mime.startsWith("video/") -> {
            onProgress("上传视频 ${item.fileName.ifBlank { "" }}…")
            val result = QiniuUploader.uploadVideo(appCtx, item.uri, token)
            dispatch(
                token, target, contentType = 10,
                content = Content.newBuilder().setVideoUrl(result.key).build()
            )
        }
        else -> {
            onProgress("上传文件 ${item.fileName.ifBlank { "" }}…")
            val result = QiniuUploader.uploadFile(appCtx, item.uri, token)
            dispatch(
                token, target, contentType = 4,
                content = Content.newBuilder()
                    .setFileName(result.fileName.ifBlank { item.fileName })
                    .setFileUrl(result.url)
                    .setFileSize(result.size.takeIf { it > 0 } ?: size)
                    .build()
            )
        }
    }
}

private suspend fun dispatch(
    token: String,
    target: Contact,
    contentType: Int,
    content: Content
) {
    val msgId = UUID.randomUUID().toString().replace("-", "")
    val payload = MsgSendRequest.newBuilder()
        .setMsgId(msgId)
        .setChatId(target.chatId)
        .setChatTypeValue(target.chatType)
        .setContentTypeValue(contentType)
        .setContent(content)
        .build()
    val resp = ApiClient.apiService.sendMessage(
        token,
        payload.toByteArray().toRequestBody("application/x-protobuf".toMediaType())
    )
    if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
    if (!resp.isSuccessful) throw IllegalStateException("发送失败（HTTP ${resp.code()}）")
    val bytes = resp.body()?.bytes() ?: throw IllegalStateException("发送响应为空")
    com.uno.yhchat.data.network.ProtoDecoder.decodeMsgSend(bytes).getOrThrow()
}

/** 加载地址簿联系人，供分享面板与「发送至」多选页共用 */
suspend fun loadShareContacts(): List<Contact> {
    val token = UnoApplication.instance.tokenDataStore.tokenFlow.firstOrNull()
        ?: throw SessionExpiredException()
    val body = AddressBookListRequest.newBuilder().build()
        .toByteArray()
        .toRequestBody("application/x-protobuf".toMediaType())
    val resp = ApiClient.apiService.getAddressBookList(token, body)
    if (resp.code() == 401 || resp.code() == 403) throw SessionExpiredException()
    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code()}")
    val bytes = resp.body()?.bytes() ?: throw IllegalStateException("响应为空")
    return ProtoDecoder.decodeAddressBook(bytes).getOrThrow()
        .flatMap { it.contacts }
        .distinctBy { it.chatType to it.chatId }
        .sortedBy { it.chatType }
}

/** 交给系统分享：文章链接、纯文本或文件（文件先落到缓存并通过 FileProvider 授权） */
suspend fun systemSharePayload(context: Context, payload: SharePayload) {
    val intent = when (payload) {
        is SharePayload.Post -> {
            val url = "https://www.yhchat.com/c/p/${payload.post.id}"
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, payload.post.title)
                putExtra(Intent.EXTRA_TEXT, "${payload.post.title}\n$url")
            }
        }
        is SharePayload.Text -> Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, payload.text)
        }
        is SharePayload.Files -> {
            val items = payload.items
            val uris = withContext(Dispatchers.IO) {
                items.map { item ->
                    val cached = copyToShareCache(context, item.uri, item.fileName)
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        cached
                    )
                }
            }
            if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = items.first().mimeType ?: "*/*"
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                val sameMime = items.firstOrNull()?.mimeType
                    ?.takeIf { m -> items.all { it.mimeType == m } }
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = sameMime ?: "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                }
            }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val chooser = Intent.createChooser(intent, "分享").apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

private fun copyToShareCache(context: Context, uri: Uri, name: String): File {
    val dir = File(context.cacheDir, "uno_share").apply { mkdirs() }
    val safe = name.replace(Regex("[^A-Za-z0-9._\\-]"), "_")
        .take(64)
        .ifBlank { "file" }
    val out = File(dir, "${UUID.randomUUID().toString().take(8)}_$safe")
    context.contentResolver.openInputStream(uri).use { input ->
        FileOutputStream(out).use { output -> input?.copyTo(output) }
    }
    return out
}
