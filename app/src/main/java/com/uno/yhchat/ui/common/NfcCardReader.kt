// ============================================================
// Uno — NfcCardReader.kt
// NFC 卡片读取：用 Reader Mode 直接读取标签 UID（兼容交通卡等非 NDEF 卡片）。
// 返回可在 Composable 中直接注册/注销的监听器，避免依赖 onNewIntent。
// ============================================================
package com.uno.yhchat.ui.common

import android.app.Activity
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.content.ContextCompat

/** 读到的 NFC 卡片信息。uid 为大写十六进制，作为卡片唯一标识。 */
data class NfcCardTag(
    val uid: String,
    val techLabel: String
)

/** 设备是否支持 NFC 且当前可用 */
fun canUseNfc(context: Context): Boolean =
    NfcAdapter.getDefaultAdapter(context)?.isEnabled == true

/** 把 Tag 转成可读的卡片信息：UID 十六进制 + 技术列表摘要 */
fun parseNfcTag(tag: Tag): NfcCardTag {
    val uid = tag.id?.joinToString("") { "%02X".format(it) }.orEmpty()
    val techs = tag.techList
        .map { it.substringAfterLast('.') }
        .filter { it.isNotBlank() }
        .distinct()
        .sorted()
    return NfcCardTag(
        uid = uid,
        techLabel = techs.joinToString(" · ")
    )
}

/**
 * 在当前 Activity 开启 NFC Reader Mode 监听卡片。
 * 读卡回调已切回主线程，并对同一张卡的连续贴靠做节流。
 * @return 注销监听的 lambda，供 DisposableEffect 使用
 */
fun listenNfcCards(
    activity: Activity,
    onCard: (NfcCardTag) -> Unit,
    onError: (String) -> Unit = {}
): () -> Unit {
    val adapter = NfcAdapter.getDefaultAdapter(activity)
    if (adapter == null) {
        onError("此设备不支持 NFC")
        return {}
    }
    if (!adapter.isEnabled) {
        onError("NFC 未开启，请在系统设置中打开")
        return {}
    }

    val mainHandler = Handler(Looper.getMainLooper())
    var lastUid: String? = null
    var lastTime = 0L

    val callback = NfcAdapter.ReaderCallback { tag ->
        val card = runCatching { parseNfcTag(tag) }.getOrNull() ?: return@ReaderCallback
        if (card.uid.isBlank()) return@ReaderCallback
        val now = System.currentTimeMillis()
        if (card.uid == lastUid && now - lastTime < 1200L) return@ReaderCallback
        lastUid = card.uid
        lastTime = now
        mainHandler.post {
            vibrateShort(activity)
            onCard(card)
        }
    }

    val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK

    return try {
        adapter.enableReaderMode(activity, callback, flags, null)
        val disposer: () -> Unit = { runCatching { adapter.disableReaderMode(activity) } }
        disposer
    } catch (e: Exception) {
        onError("无法启动 NFC 读取：${e.message ?: "未知错误"}")
        val noop: () -> Unit = {}
        noop
    }
}

private fun vibrateShort(context: Context) {
    runCatching {
        val vibrator = ContextCompat.getSystemService(context, Vibrator::class.java) ?: return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(55, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(55)
        }
    }
}
