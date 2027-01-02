// ============================================================
// Uno — GroupShareCardFactory.kt
// 群聊分享名片统一构建入口：设置页预览与分享面板共用同一套生成逻辑。
// 动态头像（GIF / Animated WebP / APNG）强制截取第一帧静态位图。
// ============================================================
package com.uno.yhchat.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.drawable.Animatable
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.util.concurrent.TimeUnit

private val avatarClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Referer", "https://myapp.jwznb.com")
                .header(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"
                )
                .build()
            chain.proceed(request)
        }
        .build()
}

/**
 * 构建群聊分享名片位图。所有群聊分享（保存 / 转发 / 外部分享 / 控制页预览）
 * 都走这一个入口，保证格式完全一致。
 */
internal suspend fun buildGroupShareCard(
    context: Context,
    groupName: String,
    groupId: String,
    avatarUrl: String,
    qrContent: String,
    bg: GroupShareCardBg? = null,
    themeColors: Pair<Int, Int> = 0xFFE8DEF8.toInt() to 0xFFD0BCFF.toInt()
): Bitmap? = withContext(Dispatchers.IO) {
    val qr = QrCodeGenerator.generate(qrContent, 720) ?: return@withContext null
    val settings = com.uno.yhchat.UnoApplication.instance.settingsDataStore
    val effectiveBg = bg ?: GroupShareCardBg.fromJson(settings.groupShareCardBgFlow.firstOrNull())
    val avatar = loadAvatarFirstFrame(context, avatarUrl)
    var finalBg = effectiveBg
    var backgroundImage: Bitmap? = null
    if (effectiveBg.preset == "image" || effectiveBg.imageUri.isNotBlank()) {
        backgroundImage = loadBackgroundBitmap(context, effectiveBg.imageUri)
        if (backgroundImage == null) {
            // 相册 URI 权限失效或图片解码失败时降级为纸白背景，避免整张名片生成失败
            finalBg = GroupShareCardBg()
        }
    }
    QrCodeGenerator.generateGroupQrCard(
        groupName = groupName,
        groupId = groupId,
        avatar = avatar,
        qr = qr,
        bg = finalBg,
        backgroundImage = backgroundImage,
        themeColors = themeColors
    )
}

/**
 * 加载群头像并截取第一帧：
 * API 28+ 用 ImageDecoder 设 isAnimated=false 直接解码静态首帧（支持 GIF / Animated WebP / APNG）；
 * 低版本用 Movie 定位到 0ms 绘制首帧；网络失败则退回 Coil 并停止动画后绘制当前首帧。
 */
private suspend fun loadAvatarFirstFrame(context: Context, url: String): Bitmap? =
    withContext(Dispatchers.IO) {
        if (url.isBlank()) return@withContext null
        val fromBytes = runCatching {
            val bytes = avatarClient.newCall(Request.Builder().url(url).build())
                .execute().use { response ->
                    if (!response.isSuccessful) null else response.body?.bytes()
                } ?: return@runCatching null
            decodeFirstFrame(bytes)
        }.getOrNull()
        fromBytes ?: loadAvatarViaCoil(context, url)
    }

private fun decodeFirstFrame(bytes: ByteArray): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        return runCatching {
            android.graphics.ImageDecoder.decodeBitmap(
                android.graphics.ImageDecoder.createSource(bytes)
            ) { decoder, _, _ ->
                // decodeBitmap 对动图只解码第一帧（decodeDrawable 才会播放动画）
                decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }.getOrNull()
    }
    return runCatching {
        val movie = Movie.decodeStream(ByteArrayInputStream(bytes)) ?: return@runCatching null
        val bmp = Bitmap.createBitmap(
            movie.width().coerceAtLeast(1),
            movie.height().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        movie.setTime(0)
        movie.draw(Canvas(bmp), 0f, 0f)
        bmp
    }.getOrNull()
}

private suspend fun loadAvatarViaCoil(context: Context, url: String): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val result = Coil.imageLoader(context).execute(
                ImageRequest.Builder(context).data(url).build()
            )
            val drawable = (result as? SuccessResult)?.drawable ?: return@runCatching null
            (drawable as? Animatable)?.stop()
            drawableToBitmap(drawable)
        }.getOrNull()
    }

private suspend fun loadBackgroundBitmap(context: Context, uriString: String): Bitmap? =
    withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext null
        runCatching {
            // 优先使用应用私有目录中持久化的背景文件；兼容旧版本保存的 content:// URI
            val data: Any = if (uriString.startsWith("/")) {
                java.io.File(uriString).takeIf { it.exists() } ?: return@runCatching null
            } else {
                android.net.Uri.parse(uriString)
            }
            // 必须关闭硬件位图：名片是在普通软件 Canvas 上合成的，
            // 硬件位图会导致 drawBitmap 抛 "Software rendering doesn't support hardware bitmaps"。
            val result = Coil.imageLoader(context).execute(
                ImageRequest.Builder(context)
                    .data(data)
                    .allowHardware(false)
                    .size(1440, 1440)
                    .build()
            )
            val drawable = (result as? SuccessResult)?.drawable ?: return@runCatching null
            drawableToBitmap(drawable)
        }.getOrNull()
    }

private fun drawableToBitmap(drawable: android.graphics.drawable.Drawable): Bitmap? {
    if (drawable is BitmapDrawable) {
        val bmp = drawable.bitmap
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            bmp.config == Bitmap.Config.HARDWARE
        ) {
            return bmp.copy(Bitmap.Config.ARGB_8888, false)
        }
        return bmp
    }
    val width = drawable.intrinsicWidth.coerceAtLeast(1)
    val height = drawable.intrinsicHeight.coerceAtLeast(1)
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    drawable.setBounds(0, 0, width, height)
    drawable.draw(Canvas(bmp))
    return bmp
}
