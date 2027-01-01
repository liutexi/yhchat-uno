package com.uno.yhchat.ui.share

import android.content.Context
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.data.model.Contact
import com.uno.yhchat.data.network.ApiClient
import com.uno.yhchat.data.network.QiniuUploader
import com.uno.yhchat.data.network.SessionExpiredException
import com.uno.yhchat.data.network.splitfile.SplitFileUploader
import com.uno.yhchat.proto.Content
import com.uno.yhchat.proto.MsgSendRequest
import kotlinx.coroutines.flow.firstOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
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
