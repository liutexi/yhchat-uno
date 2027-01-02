// ============================================================
// Uno — MainActivity.kt
// 应用入口：Compose Navigation
//  - 启动时先读本地 Token：有则直接进会话列表（清后台重进不会掉登录态）
//  - 无 Token：登录页
// ============================================================
package com.uno.yhchat

import android.os.Bundle
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uno.yhchat.ui.main.MainScreen
import com.uno.yhchat.ui.login.LoginScreen
import com.uno.yhchat.ui.onboarding.OnboardingScreen
import com.uno.yhchat.ui.common.LaunchAnimationOverlay
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.MotionConfig
import com.uno.yhchat.ui.common.UnoToastHost
import com.uno.yhchat.ui.common.UnoUnlockScreen
import com.uno.yhchat.ui.common.canUseBiometric
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_BLUR
import com.uno.yhchat.ui.theme.DEFAULT_CHAT_BACKGROUND_OPACITY
import com.uno.yhchat.ui.theme.LocalAppBackgroundEnabled
import com.uno.yhchat.ui.theme.LocalAppBackgroundUrl
import com.uno.yhchat.ui.theme.LocalChatBackgroundBlur
import com.uno.yhchat.ui.theme.LocalChatBackgroundOpacity
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.UnoTheme
import com.uno.yhchat.ui.share.SharePayload
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private var startDestination by mutableStateOf<String?>(null)
    private var shareParams by mutableStateOf<Pair<String, String>?>(null)
    private var sharePayload by mutableStateOf<SharePayload?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shareParams = readShareParams(intent)
        sharePayload = readSharePayload(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { startDestination == null }
        super.onCreate(savedInstanceState)
        shareParams = readShareParams(intent)
        sharePayload = readSharePayload(intent)
        val store = (application as UnoApplication).tokenDataStore
        val settings = (application as UnoApplication).settingsDataStore
        val fontRepo = (application as UnoApplication).fontRepository

        setContent {
            // 主题模式存 DataStore，改设置后整棵树重组，立刻生效
            val themeMode by settings.themeModeFlow.collectAsState(
                initial = com.uno.yhchat.data.local.SettingsDataStore.cachedThemeMode
            )
            val themeSeedColor by settings.themeSeedColorFlow.collectAsState(
                initial = com.uno.yhchat.ui.theme.UNO_DEFAULT_SEED_COLOR
            )
            val themePaletteStyle by settings.themePaletteStyleFlow.collectAsState(
                initial = com.uno.yhchat.ui.theme.UNO_DEFAULT_PALETTE_STYLE
            )
            val themeUseWallpaper by settings.themeUseWallpaperFlow.collectAsState(initial = false)
            val themeContrastLevel by settings.themeContrastLevelFlow.collectAsState(initial = 0.0)
            val themePureBlackDark by settings.themePureBlackDarkFlow.collectAsState(initial = false)
            val themeTonalSurfaces by settings.themeTonalSurfacesFlow.collectAsState(initial = false)
            // 自定义字体：空 = 系统字体；改字体后整棵树重组，全局立即生效
            val customFont by settings.customFontFlow.collectAsState(initial = "")
            val appFontFamily = remember(customFont) { fontRepo.fontFamily(customFont) }
            val fontScale by settings.fontScaleFlow.collectAsState(initial = 1f)
            // 液态玻璃开关：全局提供，聊天页 / 悬浮底栏 / 预览页统一联动
            val liquidGlassEnabled by settings.liquidGlassEnabledFlow.collectAsState(
                initial = com.uno.yhchat.data.local.SettingsDataStore.cachedLiquidGlassEnabled
            )
            // 动效配置 / 玻璃模糊倍率：设置页调节后整棵树重组，实时生效
            val motionConfig by settings.motionConfigFlow.collectAsState(initial = com.uno.yhchat.ui.common.MotionConfig.Default)
            val motionIntensity = motionConfig.intensity
            val glassBlur by settings.glassBlurFlow.collectAsState(initial = 1f)
            // 全局毛玻璃采样状态（haze），供普通材质玻璃控件（如设置按钮）跨页面共享
            val hazeState = rememberHazeState()
            // 全局背景：在根入口提供，登录 / 注册 / 引导 / 应用锁也能与主界面共用同一套背景
            val backgroundScope by settings.backgroundScopeFlow.collectAsState(initial = "chats")
            val appBackgroundUrl by settings.appBackgroundUrlFlow.collectAsState(initial = "")
            val chatBackgroundOpacity by settings.chatBackgroundOpacityFlow
                .collectAsState(initial = DEFAULT_CHAT_BACKGROUND_OPACITY)
            val chatBackgroundBlur by settings.chatBackgroundBlurFlow
                .collectAsState(initial = DEFAULT_CHAT_BACKGROUND_BLUR)
            val appBackgroundActive = backgroundScope == "all" && appBackgroundUrl.isNotBlank()
            // 启动动画叠加层：首次进入时按「控制 → 启动动画」的样式与时长播放一次
            var launchAnimationSpec by remember { mutableStateOf<Pair<String, Float>?>(null) }

            CompositionLocalProvider(
                LocalLiquidGlassEnabled provides liquidGlassEnabled,
                LocalMotionConfig provides motionConfig,
                LocalHazeState provides hazeState,
                LocalAppBackgroundEnabled provides appBackgroundActive,
                LocalAppBackgroundUrl provides appBackgroundUrl,
                LocalChatBackgroundOpacity provides chatBackgroundOpacity,
                LocalChatBackgroundBlur provides chatBackgroundBlur
            ) {
            // 主题深/浅切换过渡时长随全局动效强度联动；0 = 关闭动效时立即切换
            val themeTransitionMs = (420f * motionIntensity).toInt().coerceAtLeast(0)
            UnoTheme(
                themeMode = themeMode,
                glassBlur = glassBlur,
                fontFamily = appFontFamily,
                fontScale = fontScale,
                themeTransitionMs = themeTransitionMs,
                themeSeedColor = themeSeedColor,
                paletteStyle = themePaletteStyle,
                useWallpaper = themeUseWallpaper,
                contrastLevel = themeContrastLevel,
                pureBlackDark = themePureBlackDark,
                tonalSurfaces = themeTonalSurfaces
            ) {
                LaunchedEffect(Unit) {
                    val token = store.tokenFlow.firstOrNull()
                    startDestination = when {
                        token.isNullOrBlank() -> "login"
                        else -> {
                            // 已登录且开启指纹解锁或 NFC 卡片解锁 → 先进入锁定页验证
                            val fp = settings.fingerprintUnlockFlow.firstOrNull() ?: false
                            val supported = canUseBiometric(this@MainActivity)
                            val nfcUnlock = settings.nfcUnlockFlow.firstOrNull() ?: false
                            val nfcCards = settings.nfcCardsFlow.firstOrNull().orEmpty()
                            val needUnlock = (fp && supported) || (nfcUnlock && nfcCards.isNotEmpty())
                            if (needUnlock) "unlock" else "chats"
                        }
                    }
                    if (savedInstanceState == null) {
                        val style = settings.launchAnimationStyleFlow.firstOrNull() ?: "scale"
                        val duration = settings.launchAnimationDurationFlow.firstOrNull() ?: 600f
                        if (style != "none" && duration > 0f) {
                            launchAnimationSpec = style to duration
                        }
                    }
                }

                val destination = startDestination
                if (destination == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    )
                    return@UnoTheme
                }

                val navController = rememberNavController()
                val scope = rememberCoroutineScope()
                Box(modifier = Modifier.fillMaxSize()) {
                NavHost(navController = navController, startDestination = destination) {
                    composable("login") {
                        LoginScreen(
                            onLoginSuccess = { _ ->
                                // 首次登录成功后：未完成引导先进引导页，否则直接进会话
                                scope.launch {
                                    val done = settings.onboardingDoneFlow.firstOrNull() ?: false
                                    navController.navigate(if (done) "chats" else "onboarding") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            }
                        )
                    }
                    composable("unlock") {
                        val fpEnabled by settings.fingerprintUnlockFlow.collectAsState(initial = false)
                        val nfcEnabled by settings.nfcUnlockFlow.collectAsState(initial = false)
                        val nfcCards by settings.nfcCardsFlow.collectAsState(initial = emptyList())
                        val nfcSuccessSoundUri by settings.nfcSuccessSoundUriFlow.collectAsState(initial = null)
                        UnoUnlockScreen(
                            fingerprintEnabled = fpEnabled && canUseBiometric(this@MainActivity),
                            nfcEnabled = nfcEnabled,
                            registeredCards = nfcCards,
                            successSoundUri = nfcSuccessSoundUri,
                            onUnlocked = {
                                navController.navigate("chats") {
                                    popUpTo("unlock") { inclusive = true }
                                }
                            },
                            onFallback = {
                                // 「其他方式」= 退出应用，不绕过解锁保护
                                this@MainActivity.finish()
                            }
                        )
                    }
                    composable("onboarding") {
                        OnboardingScreen(
                            onFinish = {
                                scope.launch { settings.setOnboardingDone(true) }
                                navController.navigate("chats") {
                                    popUpTo(0) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable("chats") {
                        MainScreen(
                            onSessionExpired = {
                                navController.navigate("login") {
                                    popUpTo("chats") { inclusive = true }
                                }
                            },
                            shareParams = shareParams,
                            onShareHandled = { shareParams = null },
                            sharePayload = sharePayload,
                            onSharePayloadHandled = { sharePayload = null },
                            onReplayOnboarding = { navController.navigate("onboarding") }
                        )
                    }
                }
                launchAnimationSpec?.let { (style, duration) ->
                    LaunchAnimationOverlay(
                        style = style,
                        durationMs = duration,
                        onFinished = { launchAnimationSpec = null }
                    )
                }
                UnoToastHost()
                }
            }
            }
        }
    }

    private fun readShareParams(intent: android.content.Intent?): Pair<String, String>? {
        if (intent == null) return null
        val uri = intent.data
        val key = intent.getStringExtra("share_key")
            ?: uri?.getQueryParameter("key")
            ?: uri?.getQueryParameter("share_key")
        val ts = intent.getStringExtra("share_ts")
            ?: uri?.getQueryParameter("ts")
            ?: uri?.getQueryParameter("share_ts")
        if (key.isNullOrBlank() || ts.isNullOrBlank()) return null
        return key to ts
    }

    /** 读取系统外部分享的文本 / 文件（ACTION_SEND / ACTION_SEND_MULTIPLE） */
    private fun readSharePayload(intent: android.content.Intent?): SharePayload? {
        if (intent == null) return null
        val action = intent.action
        if (action != android.content.Intent.ACTION_SEND &&
            action != android.content.Intent.ACTION_SEND_MULTIPLE
        ) return null
        // 群聊分享链接由 readShareParams 处理，不当作普通文本
        if (readShareParams(intent) != null) return null

        val uris = LinkedHashSet<android.net.Uri>()
        @Suppress("DEPRECATION")
        (intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM) as? android.net.Uri)
            ?.let { uris.add(it) }
        intent.clipData?.let { clip ->
            for (i in 0 until clip.itemCount) {
                clip.getItemAt(i).uri?.let { uris.add(it) }
            }
        }
        if (uris.isNotEmpty()) {
            val items = uris.map { uri ->
                SharePayload.FileItem(
                    uri = uri,
                    mimeType = intent.type,
                    fileName = com.uno.yhchat.data.network.QiniuUploader.displayFileName(this, uri),
                    size = com.uno.yhchat.data.network.QiniuUploader.fileSize(this, uri)
                )
            }
            return SharePayload.Files(items)
        }
        val text = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
        return text?.takeIf { it.isNotBlank() }?.let { SharePayload.Text(it) }
    }
}
