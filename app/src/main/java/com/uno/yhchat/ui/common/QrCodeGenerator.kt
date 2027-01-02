// ============================================================
// Uno — QrCodeGenerator.kt
// 本地二维码生成：ZXing core + 群聊分享名片合成。
// 所有群聊分享统一使用这张名片：头像（动态头像取首帧）+ 群名 + 群 ID
// + 大二维码 + 扫码提示，背景支持预设渐变 / 自定义纯色 / 自定义图片。
// ============================================================
package com.uno.yhchat.ui.common

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import org.json.JSONObject
import kotlin.math.roundToInt

/** 群聊分享名片背景预设。theme 由调用方传入当前 MaterialTheme 配色。 */
data class GroupShareBgPreset(
    val key: String,
    val label: String,
    val top: Int,
    val bottom: Int,
    val dark: Boolean = false
)

/** 群聊分享名片背景配置，持久化到 SettingsDataStore（JSON 字符串）。 */
data class GroupShareCardBg(
    val preset: String = "paper",
    val color: String = "#FFFFFF",
    val imageUri: String = "",
    /** 自定义图片背景通透度：0f 几乎完全遮罩，1f 完全清晰（与聊天背景页一致） */
    val opacity: Float = 0.35f,
    /** 自定义图片背景模糊度：0~40 dp，0 关闭模糊 */
    val blur: Float = 0f
) {
    fun toJson(): String = JSONObject().apply {
        put("preset", preset)
        put("color", color)
        put("imageUri", imageUri)
        put("opacity", opacity.toDouble())
        put("blur", blur.toDouble())
    }.toString()

    companion object {
        const val MAX_BLUR_DP = 40f
        val PRESETS = listOf(
            GroupShareBgPreset("paper", "纸白", 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()),
            GroupShareBgPreset("cream", "暖杏", 0xFFFFFBF4.toInt(), 0xFFFFEED8.toInt()),
            GroupShareBgPreset("mist", "晴雾", 0xFFF2F8FF.toInt(), 0xFFDBEAFF.toInt()),
            GroupShareBgPreset("mint", "薄荷", 0xFFF0FBF6.toInt(), 0xFFD6F2E4.toInt()),
            GroupShareBgPreset("lavender", "丁香", 0xFFF7F3FF.toInt(), 0xFFE6DDFF.toInt()),
            GroupShareBgPreset("sunset", "落日", 0xFFFFF4EC.toInt(), 0xFFFFDAC2.toInt()),
            GroupShareBgPreset("night", "夜色", 0xFF242B38.toInt(), 0xFF12161F.toInt(), dark = true),
            GroupShareBgPreset("theme", "跟随主题", 0xFFE8DEF8.toInt(), 0xFFD0BCFF.toInt())
        )

        fun fromJson(raw: String?): GroupShareCardBg {
            if (raw.isNullOrBlank()) return GroupShareCardBg()
            return runCatching {
                val obj = JSONObject(raw)
                GroupShareCardBg(
                    preset = obj.optString("preset", "paper"),
                    color = obj.optString("color", "#FFFFFF"),
                    imageUri = obj.optString("imageUri", ""),
                    opacity = obj.optDouble("opacity", 0.35).toFloat().coerceIn(0f, 1f),
                    blur = obj.optDouble("blur", 0.0).toFloat().coerceIn(0f, MAX_BLUR_DP)
                )
            }.getOrDefault(GroupShareCardBg())
        }
    }
}

object QrCodeGenerator {

    /**
     * 生成二维码位图。
     * @param content 二维码内容（链接或文本）
     * @param size 边长（像素），建议 512 及以上以保证打印/转发清晰度
     * @param foreground 前景色（默认纯黑，保证各扫码器兼容）
     * @param background 背景色（默认纯白）
     */
    fun generate(
        content: String,
        size: Int = 512,
        foreground: Int = 0xFF000000.toInt(),
        background: Int = 0xFFFFFFFF.toInt()
    ): Bitmap? {
        if (content.isBlank()) return null
        return runCatching {
            val hints = mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height) { index ->
                val x = index % width
                val y = index / width
                if (matrix.get(x, y)) foreground else background
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    /**
     * 合成群聊分享名片（720×1040）：
     * ┌──────────────────────────┐
     * │ (头像)  群名              │
     * │         群 ID: xxxxxxxx   │
     * │ ──────────────────────── │
     * │       [ 二维码 ]          │
     * │      扫码加入云湖群聊      │
     * │      打开云湖 · 扫一扫     │
     * └──────────────────────────┘
     *
     * 二维码底板恒为纯白，保证任意自定义背景下都能正常扫码。
     *
     * @param bg 背景配置（预设 / 自定义纯色 / 自定义图片）
     * @param backgroundImage 自定义背景图片位图（Cover 裁剪并叠加柔光遮罩）
     * @param themeColors 当前主题色对（top, bottom），用于 preset = theme
     */
    fun generateGroupQrCard(
        groupName: String,
        groupId: String,
        avatar: Bitmap?,
        qr: Bitmap,
        bg: GroupShareCardBg = GroupShareCardBg(),
        backgroundImage: Bitmap? = null,
        themeColors: Pair<Int, Int>? = null
    ): Bitmap? = runCatching {
        val width = 720
        val height = 1040
        val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.TRANSPARENT)

        val cardRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val radius = 44f

        // ---- 背景 ----
        val useImage = (bg.preset == "image" || bg.imageUri.isNotBlank()) && backgroundImage != null
        var dark = false
        if (useImage) {
            val path = Path().apply { addRoundRect(cardRect, radius, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(path)
            val source = ensureSoftwareBitmap(backgroundImage)
            val img = blurBitmap(source, bg.blur)
            val scale = maxOf(width / img.width.toFloat(), height / img.height.toFloat())
            val dw = img.width * scale
            val dh = img.height * scale
            val dx = (width - dw) / 2f
            val dy = (height - dh) / 2f
            canvas.drawBitmap(img, null, RectF(dx, dy, dx + dw, dy + dh), null)
            // 通透度控制柔光遮罩：0% 接近纯白（几乎看不到图片），100% 完全透出图片
            val overlayAlpha = ((1f - bg.opacity.coerceIn(0f, 1f)) * 0.88f * 255f).roundToInt()
                .coerceIn(0, 255)
            if (overlayAlpha > 0) {
                canvas.drawColor((overlayAlpha shl 24) or 0xFFFFFF)
            }
            // 按遮罩后的平均亮度自适应文字深浅，任意背景都保证可读
            val effectiveLuma = averageLuminance(img) * (1f - overlayAlpha / 255f) + 255f * (overlayAlpha / 255f)
            dark = effectiveLuma < 140f
            canvas.restore()
        } else {
            val (top, bottom, isDark) = resolveBackgroundColors(bg, themeColors)
            dark = isDark
            canvas.drawRoundRect(
                cardRect, radius, radius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradientShader(0f, 0f, 0f, height.toFloat(), top, bottom)
                    style = Paint.Style.FILL
                }
            )
        }

        // 卡片细描边
        canvas.drawRoundRect(
            RectF(1f, 1f, width - 1f, height - 1f), radius, radius,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (dark) 0x33FFFFFF else 0xFFE6E8EC.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )

        val primaryText = if (dark) 0xFFF5F7FA.toInt() else 0xFF1C1F24.toInt()
        val secondaryText = if (dark) 0xFFB7C0CE.toInt() else 0xFF7A838F.toInt()
        val dividerColor = if (dark) 0x33FFFFFF else 0xFFECEFF3.toInt()

        // ---- 顶部头像 ----
        val avatarSize = 120
        val avatarLeft = 56
        val avatarTop = 64
        val avatarCenterX = avatarLeft + avatarSize / 2f
        val avatarCenterY = avatarTop + avatarSize / 2f
        val avatarRadius = avatarSize / 2f
        if (avatar != null) {
            val square = cropToSquare(avatar)
            // 先铺白色圆底，避免透明头像透出自定义背景
            canvas.drawCircle(
                avatarCenterX, avatarCenterY, avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            )
            // BitmapShader 默认以画布 (0,0) 为原点，必须用 localMatrix 把头像
            // 缩放/平移到圆形区域，否则只会采样到头像左上角的一小块。
            val shader = BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = avatarSize.toFloat() / square.width.toFloat()
            shader.setLocalMatrix(
                Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(avatarLeft.toFloat(), avatarTop.toFloat())
                }
            )
            canvas.drawCircle(
                avatarCenterX, avatarCenterY, avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            )
            canvas.drawCircle(
                avatarCenterX, avatarCenterY, avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (dark) 0x33FFFFFF else 0xFFE6E8EC.toInt()
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                }
            )
        } else {
            canvas.drawCircle(
                avatarCenterX, avatarCenterY, avatarRadius,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (dark) 0xFF384250.toInt() else 0xFFEEF1F5.toInt()
                }
            )
            val initial = groupName.trim().take(1).ifBlank { "群" }
            val initialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (dark) 0xFFE6EAF0.toInt() else 0xFF5C6773.toInt()
                textSize = 48f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val fm = initialPaint.fontMetrics
            canvas.drawText(
                initial, avatarCenterX,
                avatarCenterY - (fm.ascent + fm.descent) / 2f,
                initialPaint
            )
        }

        // ---- 群名 + 群 ID ----
        val textLeft = 204f
        val textMaxWidth = width - textLeft - 56f
        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            ellipsize(groupName.ifBlank { "群聊" }, namePaint, textMaxWidth),
            textLeft, 116f, namePaint
        )
        val idPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 28f
        }
        canvas.drawText(
            ellipsize("群 ID: $groupId", idPaint, textMaxWidth),
            textLeft, 164f, idPaint
        )

        // ---- 分隔线 ----
        canvas.drawLine(
            56f, 218f, width - 56f, 218f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dividerColor; strokeWidth = 2f }
        )

        // ---- 二维码底板（恒白底，保证任何背景下都能扫） ----
        val qrBoxLeft = 72f
        val qrBoxTop = 258f
        val qrBoxSize = 576f
        val qrBoxRect = RectF(qrBoxLeft, qrBoxTop, qrBoxLeft + qrBoxSize, qrBoxTop + qrBoxSize)
        canvas.drawRoundRect(
            qrBoxRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        )
        canvas.drawRoundRect(
            qrBoxRect, 28f, 28f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFE6E8EC.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
        )
        val qrDrawSize = 520f
        val qrDrawLeft = qrBoxLeft + (qrBoxSize - qrDrawSize) / 2f
        val qrDrawTop = qrBoxTop + (qrBoxSize - qrDrawSize) / 2f
        canvas.drawBitmap(
            qr, null,
            RectF(qrDrawLeft, qrDrawTop, qrDrawLeft + qrDrawSize, qrDrawTop + qrDrawSize),
            null
        )

        // ---- 底部扫码提示 ----
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("扫码加入云湖群聊", width / 2f, 916f, titlePaint)
        val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = secondaryText
            textSize = 26f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("打开云湖 · 扫一扫", width / 2f, 964f, hintPaint)

        card
    }.getOrNull()

    private fun LinearGradientShader(
        x0: Float, y0: Float, x1: Float, y1: Float, start: Int, end: Int
    ): Shader = android.graphics.LinearGradient(x0, y0, x1, y1, start, end, Shader.TileMode.CLAMP)

    private fun resolveBackgroundColors(
        bg: GroupShareCardBg,
        themeColors: Pair<Int, Int>?
    ): Triple<Int, Int, Boolean> {
        return when (bg.preset) {
            "theme" -> {
                val (top, bottom) = themeColors ?: (0xFFE8DEF8.toInt() to 0xFFD0BCFF.toInt())
                Triple(top, bottom, isDarkColor(top) && isDarkColor(bottom))
            }
            "color" -> {
                val c = parseColor(bg.color) ?: Color.WHITE
                Triple(c, c, isDarkColor(c))
            }
            else -> {
                val preset = GroupShareCardBg.PRESETS.firstOrNull { it.key == bg.preset }
                    ?: GroupShareCardBg.PRESETS.first()
                Triple(preset.top, preset.bottom, preset.dark)
            }
        }
    }

    private fun parseColor(hex: String): Int? = runCatching {
        val raw = hex.trim().removePrefix("#")
        when (raw.length) {
            3 -> {
                val r = raw[0].toString().repeat(2).toInt(16)
                val g = raw[1].toString().repeat(2).toInt(16)
                val b = raw[2].toString().repeat(2).toInt(16)
                Color.rgb(r, g, b)
            }
            6 -> Color.rgb(
                raw.substring(0, 2).toInt(16),
                raw.substring(2, 4).toInt(16),
                raw.substring(4, 6).toInt(16)
            )
            8 -> Color.argb(
                raw.substring(0, 2).toInt(16),
                raw.substring(2, 4).toInt(16),
                raw.substring(4, 6).toInt(16),
                raw.substring(6, 8).toInt(16)
            )
            else -> null
        }
    }.getOrNull()

    private fun isDarkColor(color: Int): Boolean {
        val r = (color shr 16) and 0xFF
        val g = (color shr 8) and 0xFF
        val b = color and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) < 140
    }

    /** 按模糊度柔焦图片背景：多级降采样再放大，跨 API 稳定且无需额外依赖。 */
    private fun blurBitmap(source: Bitmap, blurDp: Float): Bitmap {
        if (blurDp <= 0.5f) return source
        val radiusPx = blurDp * 2f
        val factor = (radiusPx / 3f).coerceIn(1.5f, 14f)
        var current = source
        repeat(2) {
            val sw = (current.width / factor).toInt().coerceAtLeast(1)
            val sh = (current.height / factor).toInt().coerceAtLeast(1)
            val small = Bitmap.createScaledBitmap(current, sw, sh, true)
            current = Bitmap.createScaledBitmap(small, source.width, source.height, true)
        }
        return current
    }

    /** 采样计算图片平均亮度，用于自适应文字深浅色。 */
    private fun averageLuminance(source: Bitmap): Float {
        val sample = Bitmap.createScaledBitmap(source, 8, 8, false)
        val pixels = IntArray(64)
        sample.getPixels(pixels, 0, 8, 0, 0, 8, 8)
        var sum = 0f
        for (p in pixels) {
            val a = ((p ushr 24) and 0xFF) / 255f
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val luma = 0.299 * r + 0.587 * g + 0.114 * b
            sum += (luma * a + 255f * (1f - a)).toFloat()
        }
        return sum / 64f
    }

    private fun ensureSoftwareBitmap(source: Bitmap): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            source.config == Bitmap.Config.HARDWARE
        ) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else source

    private fun cropToSquare(source: Bitmap): Bitmap {
        val safe = ensureSoftwareBitmap(source)
        val size = minOf(safe.width, safe.height)
        if (size <= 0) return safe
        val x = (safe.width - size) / 2
        val y = (safe.height - size) / 2
        return Bitmap.createBitmap(safe, x, y, size, size)
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val dots = "…"
        var end = text.length
        while (end > 0 && paint.measureText(text.substring(0, end) + dots) > maxWidth) {
            end--
        }
        return text.substring(0, end) + dots
    }
}
