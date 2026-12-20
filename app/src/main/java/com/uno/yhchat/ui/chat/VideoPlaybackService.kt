// ============================================================
// Uno — VideoPlaybackService.kt
// 后台视频播放：media3 MediaSessionService 承载 ExoPlayer + MediaSession。
// 退出全屏视频后播放继续，系统生成媒体通知（澎湃超级岛 / 通知栏媒体卡片自动适配）。
// ============================================================
package com.uno.yhchat.ui.chat

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.uno.yhchat.MainActivity
import com.uno.yhchat.R
import java.util.Collections

/** 后台视频播放服务。ExoPlayer 由服务持有，退出全屏界面后仍继续播放。 */
class VideoPlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // 媒体通知：设置 channel 名与小图标，系统据此生成媒体卡片（澎湃超级岛直接识别）
        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelName(R.string.notification_channel_media)
                .build()
                .apply { setSmallIcon(R.drawable.ic_stat_media) }
        )

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // 云湖 CDN 视频带防盗链：必须给 ExoPlayer 的 DataSource 补 Referer，否则 403 播放失败
        val httpDataSource = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(
                Collections.singletonMap(
                    "Referer",
                    "https://myapp.jwznb.com"
                )
            )
        val dataSource = DefaultDataSource.Factory(this, httpDataSource)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSource)
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setHandleAudioBecomingNoisy(true)
            .build()
        mediaSession = MediaSession.Builder(this, player!!)
            .setSessionActivity(openApp)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.run {
            player?.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        /** 启动/绑定服务。真正的播放由客户端通过 MediaController 设置媒体项。 */
        fun start(context: Context) {
            val intent = Intent(context, VideoPlaybackService::class.java)
            context.startForegroundService(intent)
        }
    }
}
