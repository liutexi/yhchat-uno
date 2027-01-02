// ============================================================
// Uno — QrCodeDecoder.kt
// 图片二维码识别：以 Murexide QrCodeDecoder 为基础并增强识别管线。
// 分级策略：整图多二值化/反色 → 小图放大 → 降采样 → 重叠网格裁剪放大 → 对比度增强；
// 自动识别走已加载 Drawable，手动识别走 OkHttp 原图（带防盗链 Referer/UA），不阻塞主线程。
// ============================================================
package com.uno.yhchat.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.InvertedLuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.qrcode.QRCodeMultiReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.EnumMap
import java.util.concurrent.TimeUnit

data class QrScanResult(
    val rawText: String,
    val navigableUrl: String?
)

object QrCodeDecoder {
    private const val MAX_SCAN_DIMENSION = 1600
    private const val FALLBACK_SCAN_DIMENSION = 720
    /** 小于该尺寸时先放大再解码，避免小码模块像素不足 */
    private const val MIN_SCAN_DIMENSION = 720
    /** 裁剪块放大到的目标边长 */
    private const val CROP_TARGET_DIMENSION = 720
    private const val REFERER = "https://myapp.jwznb.com"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    private val decodeHints: Map<DecodeHintType, Any> =
        EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
        }

    private val pureBarcodeHints: Map<DecodeHintType, Any> =
        EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
            put(DecodeHintType.TRY_HARDER, true)
            put(DecodeHintType.PURE_BARCODE, true)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
        }

    private val urlPattern = Regex(
        """(?i)(?:https?://|yunhu://|mailto:|tel:|weixin://|alipays://|mqqwpa://|tg://)[^\s"'<>]+"""
    )
    private val bareDomainPattern = Regex(
        """(?i)^(?:www\.)?[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z]{2,})+(?:/[^\s]*)?$"""
    )
    private val trailingPunctuation = charArrayOf('.', ',', ')', ']', '}', ';', '。', '，', '）', '】', '！', '!', '?', '？')

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /** 从 Coil 已加载的 Drawable 解码，避免重复下载图片 */
    suspend fun decodeFromDrawable(drawable: Drawable): List<QrScanResult> =
        withContext(Dispatchers.Default) {
            val (bitmap, owned) = drawableToBitmap(drawable)
            try {
                decodeFromBitmap(bitmap)
            } finally {
                if (owned && !bitmap.isRecycled) bitmap.recycle()
            }
        }

    /**
     * 从已有 Bitmap 解码，按命中率从高到低逐级尝试，命中即返回。
     * 1) 整图（多二值化 × 正/反色 × 多码/单码/PureBarcode）
     * 2) 小图放大
     * 3) 720px 降采样
     * 4) 重叠 2×2 / 3×3 网格裁剪并放大（截图角落二维码）
     * 5) 对比度归一化增强后重试整图
     */
    suspend fun decodeFromBitmap(bitmap: Bitmap): List<QrScanResult> = withContext(Dispatchers.Default) {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return@withContext emptyList()
        }
        val softwareBitmap = ensureSoftwareBitmap(bitmap) ?: return@withContext emptyList()
        val ownsCopy = softwareBitmap !== bitmap
        try {
            val primary = scaleToMaxDimension(softwareBitmap, MAX_SCAN_DIMENSION)
            try {
                decodeScaledBitmap(primary, thorough = true).takeIf { it.isNotEmpty() }
                    ?.let { return@withContext it }

                // 小尺寸二维码图放大后再试（ZXing 对模块像素数敏感）
                if (maxOf(primary.width, primary.height) < MIN_SCAN_DIMENSION) {
                    val enlarged = scaleToMinDimension(primary, MIN_SCAN_DIMENSION)
                    try {
                        if (enlarged !== primary) {
                            decodeScaledBitmap(enlarged, thorough = true).takeIf { it.isNotEmpty() }
                                ?.let { return@withContext it }
                        }
                    } finally {
                        if (enlarged !== primary) enlarged.recycle()
                    }
                }

                // 大图降采样：滤掉细噪点与抗锯齿边缘，常能救回高密度码
                if (maxOf(primary.width, primary.height) > FALLBACK_SCAN_DIMENSION) {
                    val smaller = scaleToMaxDimension(primary, FALLBACK_SCAN_DIMENSION)
                    try {
                        decodeScaledBitmap(smaller, thorough = true).takeIf { it.isNotEmpty() }
                            ?.let { return@withContext it }
                    } finally {
                        if (smaller !== primary) smaller.recycle()
                    }
                }

                // 局部裁剪：二维码位于截图一角或混在大图里时，整图缩放会让码太小
                if (minOf(primary.width, primary.height) >= 160) {
                    decodeFromCrops(primary).takeIf { it.isNotEmpty() }
                        ?.let { return@withContext it }
                }

                // 低对比度/偏色图片：灰度拉伸归一化后再试
                val enhanced = enhanceContrast(primary)
                try {
                    decodeScaledBitmap(enhanced, thorough = true).takeIf { it.isNotEmpty() }
                        ?.let { return@withContext it }
                } finally {
                    if (enhanced !== primary) enhanced.recycle()
                }

                emptyList()
            } finally {
                if (primary !== softwareBitmap) primary.recycle()
            }
        } catch (_: Throwable) {
            emptyList()
        } finally {
            if (ownsCopy && !softwareBitmap.isRecycled) softwareBitmap.recycle()
        }
    }

    /**
     * 手动识别：OkHttp 直下原图（只对本站 CDN 补 Referer/UA），
     * 不经过 Coil 的显示尺寸缩放，尽量保留原图像素，按 inSampleSize 控内存。
     */
    suspend fun decodeFromUrl(context: Context, url: String): List<QrScanResult> =
        withContext(Dispatchers.IO) {
            if (url.isBlank()) return@withContext emptyList()
            try {
                val request = Request.Builder()
                    .url(url)
                    .apply {
                        if (url.contains("jwznb.com") || url.contains("jwzhd.com")) {
                            header("Referer", REFERER)
                            header("User-Agent", USER_AGENT)
                        }
                    }
                    .build()
                val bytes = downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    response.body?.bytes() ?: return@withContext emptyList()
                }
                if (bytes.isEmpty()) return@withContext emptyList()

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sampleSize = 1
                while (maxDim / sampleSize > MAX_SCAN_DIMENSION * 2) sampleSize *= 2
                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                    ?: return@withContext emptyList()
                try {
                    decodeFromBitmap(bitmap)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            } catch (_: Throwable) {
                emptyList()
            }
        }

    /** 把二维码纯文本转成可直接打开的链接；非链接文本返回 null */
    fun extractNavigableUrl(rawText: String): String? {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) return null
        if (trimmed.startsWith("yunhu://", ignoreCase = true)) return trimmed
        val lower = trimmed.lowercase()
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return trimmed.substringBefore('\n').substringBefore(' ').trimEnd(*trailingPunctuation)
                .takeIf { it.isNotBlank() }
        }
        if (lower.startsWith("mailto:") || lower.startsWith("tel:")) {
            return trimmed.substringBefore('\n').substringBefore(' ').trimEnd(*trailingPunctuation)
                .takeIf { it.isNotBlank() }
        }
        if (bareDomainPattern.matches(trimmed)) return "https://$trimmed"
        return urlPattern.find(trimmed)?.value?.trimEnd(*trailingPunctuation)
            ?.takeIf { it.isNotBlank() }
    }

    // ------------------------------------------------------------------
    // 内部解码管线
    // ------------------------------------------------------------------

    /** thorough=true 跑 4 种二值化 + 多码/单码/PureBarcode；false 用于裁剪块快速解码 */
    private fun decodeScaledBitmap(bitmap: Bitmap, thorough: Boolean): List<QrScanResult> {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return emptyList()
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val source = RGBLuminanceSource(width, height, pixels)
        val invertedSource = InvertedLuminanceSource(source)
        val candidates = if (thorough) {
            listOf(
                BinaryBitmap(HybridBinarizer(source)),
                BinaryBitmap(GlobalHistogramBinarizer(source)),
                BinaryBitmap(HybridBinarizer(invertedSource)),
                BinaryBitmap(GlobalHistogramBinarizer(invertedSource))
            )
        } else {
            listOf(
                BinaryBitmap(HybridBinarizer(source)),
                BinaryBitmap(HybridBinarizer(invertedSource))
            )
        }

        val found = LinkedHashSet<String>()
        val multiReader = QRCodeMultiReader()
        val singleReader = MultiFormatReader().apply { setHints(decodeHints) }
        val pureReader = MultiFormatReader().apply { setHints(pureBarcodeHints) }

        for (binaryBitmap in candidates) {
            val multiResults = runCatching { multiReader.decodeMultiple(binaryBitmap, decodeHints) }.getOrNull()
            if (!multiResults.isNullOrEmpty()) {
                multiResults.mapNotNull { it.text?.trim()?.takeIf(String::isNotBlank) }
                    .forEach { found.add(it) }
                if (found.isNotEmpty()) break
            }
            val singleResult = runCatching { singleReader.decodeWithState(binaryBitmap) }.getOrNull()
            singleReader.reset()
            val text = singleResult?.text?.trim()
            if (!text.isNullOrBlank()) {
                found.add(text)
                break
            }
            if (thorough) {
                val pureResult = runCatching { pureReader.decodeWithState(binaryBitmap) }.getOrNull()
                pureReader.reset()
                val pureText = pureResult?.text?.trim()
                if (!pureText.isNullOrBlank()) {
                    found.add(pureText)
                    break
                }
            }
        }
        return found.map { QrScanResult(it, extractNavigableUrl(it)) }
    }

    /** 重叠网格裁剪 + 放大，覆盖截图角落 / 大图中的小二维码 */
    private fun decodeFromCrops(bitmap: Bitmap): List<QrScanResult> {
        for (grid in intArrayOf(2, 3)) {
            val overlap = 0.12f
            val cellW = bitmap.width / grid.toFloat()
            val cellH = bitmap.height / grid.toFloat()
            val padX = (cellW * overlap).toInt()
            val padY = (cellH * overlap).toInt()
            for (row in 0 until grid) {
                for (col in 0 until grid) {
                    val left = (col * cellW - padX).toInt().coerceAtLeast(0)
                    val top = (row * cellH - padY).toInt().coerceAtLeast(0)
                    val right = ((col + 1) * cellW + padX).toInt().coerceAtMost(bitmap.width)
                    val bottom = ((row + 1) * cellH + padY).toInt().coerceAtMost(bitmap.height)
                    val w = right - left
                    val h = bottom - top
                    if (w < 60 || h < 60) continue
                    val crop = runCatching {
                        Bitmap.createBitmap(bitmap, left, top, w, h)
                    }.getOrNull() ?: continue
                    try {
                        val scaled = scaleToMinDimension(crop, CROP_TARGET_DIMENSION)
                        try {
                            val results = decodeScaledBitmap(scaled, thorough = false)
                            if (results.isNotEmpty()) return results
                        } finally {
                            if (scaled !== crop) scaled.recycle()
                        }
                    } catch (_: Throwable) {
                        // 单块失败不影响其余裁剪块
                    } finally {
                        if (!crop.isRecycled) crop.recycle()
                    }
                }
            }
        }
        return emptyList()
    }

    /** 灰度线性拉伸（min-max 归一化），改善低对比度、偏色截图的二值化效果 */
    private fun enhanceContrast(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val src = IntArray(width * height)
        bitmap.getPixels(src, 0, width, 0, 0, width, height)
        val gray = IntArray(src.size)
        var min = 255
        var max = 0
        for (i in src.indices) {
            val r = (src[i] ushr 16) and 0xFF
            val g = (src[i] ushr 8) and 0xFF
            val b = src[i] and 0xFF
            val l = (r * 77 + g * 150 + b * 29) ushr 8
            gray[i] = l
            if (l < min) min = l
            if (l > max) max = l
        }
        val range = (max - min).coerceAtLeast(1)
        val out = IntArray(src.size)
        for (i in gray.indices) {
            val v = ((gray[i] - min) * 255) / range
            out[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        return Bitmap.createBitmap(out, width, height, Bitmap.Config.ARGB_8888)
    }

    private fun drawableToBitmap(drawable: Drawable): Pair<Bitmap, Boolean> {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap to false
        }
        val b = Bitmap.createBitmap(
            drawable.intrinsicWidth.coerceAtLeast(1),
            drawable.intrinsicHeight.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(b)
        drawable.setBounds(0, 0, b.width, b.height)
        drawable.draw(canvas)
        return b to true
    }

    private fun ensureSoftwareBitmap(bitmap: Bitmap): Bitmap? {
        val isHardware = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bitmap.config == Bitmap.Config.HARDWARE
        if (!isHardware && bitmap.config == Bitmap.Config.ARGB_8888) return bitmap
        return runCatching { bitmap.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
    }

    private fun scaleToMaxDimension(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun scaleToMinDimension(bitmap: Bitmap, minDimension: Int): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest >= minDimension) return bitmap
        val ratio = minDimension.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * ratio).toInt().coerceAtLeast(1),
            (bitmap.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}
