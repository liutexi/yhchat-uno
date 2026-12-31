package com.uno.yhchat.ui.common

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.uno.yhchat.R

/** 刷卡成功提示音：默认播放内置「刷卡成功」语音，设置了自定义音频 Uri 时播放该音频。 */
fun playNfcSuccessSound(context: Context, customUri: String?) {
    val app = context.applicationContext
    val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    if (!customUri.isNullOrBlank()) {
        val uri = runCatching { Uri.parse(customUri) }.getOrNull()
        if (uri != null && playUri(app, uri, attrs)) return
    }
    playDefault(app, attrs)
}

private fun playDefault(context: Context, attrs: AudioAttributes) {
    runCatching {
        MediaPlayer().apply {
            val afd = context.resources.openRawResourceFd(R.raw.nfc_swipe_success)
                ?: throw IllegalStateException("音效资源缺失")
            try {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            } finally {
                afd.close()
            }
            setAudioAttributes(attrs)
            setOnCompletionListener { it.release() }
            setOnErrorListener { mp, _, _ -> mp.release(); true }
            prepare()
            start()
        }
    }
}

private fun playUri(context: Context, uri: Uri, attrs: AudioAttributes): Boolean = try {
    MediaPlayer().apply {
        setAudioAttributes(attrs)
        setDataSource(context, uri)
        setOnPreparedListener { it.start() }
        setOnCompletionListener { it.release() }
        setOnErrorListener { mp, _, _ -> mp.release(); true }
        prepareAsync()
    }
    true
} catch (_: Exception) {
    false
}
