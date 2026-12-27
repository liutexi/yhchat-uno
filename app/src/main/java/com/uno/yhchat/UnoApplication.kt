// ============================================================
// Uno — UnoApplication.kt
// 全局 Application：持有 TokenDataStore，并自定义 Coil ImageLoader。
//
// 为什么要自定义 ImageLoader：
// 云湖头像走 CDN，带防盗链，不带 Referer 的请求会被拒（403），
// 表现就是头像永远显示不出来、只剩首字占位。这里统一补 Referer / UA。
// ============================================================
package com.uno.yhchat

import android.app.Application
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import com.uno.yhchat.data.local.FontRepository
import com.uno.yhchat.data.local.SettingsDataStore
import com.uno.yhchat.data.local.TokenDataStore
import com.uno.yhchat.data.network.RealtimeController
import com.uno.yhchat.data.network.StickerRepository
import okhttp3.OkHttpClient

class UnoApplication : Application(), ImageLoaderFactory {

    // lazy：Application 创建时不立即初始化 DataStore，用到时再构建
    val tokenDataStore: TokenDataStore by lazy { TokenDataStore(this) }

    // 外观等偏好（主题模式），与登录凭证分开存
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }

    // 表情仓库：云湖官方表情/表情包 + 第三方表情包目录
    val stickerRepository: StickerRepository by lazy { StickerRepository(tokenDataStore) }

    // 自定义字体仓库：上传字体保存到私有目录
    val fontRepository: FontRepository by lazy { FontRepository(this) }

    // 实时消息：跟随进程常驻，设置里的开关直接控制它的连接
    private val realtimeController: RealtimeController by lazy {
        RealtimeController(tokenDataStore, settingsDataStore)
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        ru.noties.jlatexmath.JLatexMathAndroid.init(this)
        realtimeController.start()
    }

    /**
     * Coil 全局图片加载器。
     * 关键点：给每个图片请求补上 Referer，否则云湖 CDN 会直接拒绝。
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient {
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        // 云湖官方客户端的来源页，CDN 白名单里认这个
                        .header("Referer", "https://myapp.jwznb.com")
                        // 部分节点会按 UA 拦截脚本型客户端，伪装成普通浏览器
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
        // 动态头像：GIF / Animated WebP / 视频首帧。
        // ImageDecoderDecoder（API 28+）能播 GIF + Animated WebP，低版本退回 GifDecoder；
        // VideoFrameDecoder 让 mp4 类动态头像至少显示出首帧，而不是一片空白。
        .components {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                add(ImageDecoderDecoder.Factory())
            } else {
                add(GifDecoder.Factory())
            }
            add(VideoFrameDecoder.Factory())
        }
        .crossfade(true)
        .build()

    companion object {
        lateinit var instance: UnoApplication
            private set
    }
}
