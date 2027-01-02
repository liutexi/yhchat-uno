// ============================================================
// Uno — SettingsDataStore.kt
// 轻量偏好：主题模式（dark / light / system）、WebSocket 实时消息开关。
// 与 auth 分开一个文件，退出登录清凭证时不会连带把外观设置清掉。
// ============================================================
package com.uno.yhchat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.uno.yhchat.ui.common.MotionConfig
import com.uno.yhchat.ui.common.MotionPreset
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "uno_settings")

/** 已录入的可信 NFC 卡片（uid 为卡片唯一标识） */
data class NfcCard(
    val uid: String,
    val name: String,
    val techLabel: String = ""
)

class SettingsDataStore(private val context: Context) {

    companion object {
        // 首帧同步取值缓存：DataStore 是异步流，collectAsState(initial=...) 用默认值会导致
        // 进入会话时先渲染一帧「未开液态玻璃 / 普通顶栏」，再跳到玻璃顶栏，视觉上就是闪一下。
        @Volatile
        var cachedLiquidGlassEnabled: Boolean = false
            private set

        @Volatile
        var cachedFloatingTopBar: Boolean = false
            private set

        /** 主题模式首帧同步缓存，避免冷启动先渲染深色再跳到浅色 */
        @Volatile
        var cachedThemeMode: String = ThemeMode.DARK
            private set

        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_THEME_SEED_COLOR = longPreferencesKey("theme_seed_color")
        private val KEY_THEME_PALETTE_STYLE = stringPreferencesKey("theme_palette_style")
        private val KEY_THEME_USE_WALLPAPER = booleanPreferencesKey("theme_use_wallpaper")
        private val KEY_THEME_CONTRAST_LEVEL = doublePreferencesKey("theme_contrast_level")
        private val KEY_THEME_PURE_BLACK_DARK = booleanPreferencesKey("theme_pure_black_dark")
        private val KEY_THEME_TONAL_SURFACES = booleanPreferencesKey("theme_tonal_surfaces")
        private val KEY_WS_ENABLED = booleanPreferencesKey("ws_enabled")
        private val KEY_BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        // 气泡外观（移植自 Murexide）：圆角 / 不透明度 / 头像配色 / 我的头像 / 用户标签
        private val KEY_BUBBLE_CORNER = floatPreferencesKey("bubble_corner_radius")
        private val KEY_BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        private val KEY_BUBBLE_AVATAR_THEME = booleanPreferencesKey("bubble_avatar_theme")
        private val KEY_SHOW_MY_BUBBLE_AVATAR = booleanPreferencesKey("show_my_bubble_avatar")
        private val KEY_SHOW_MSG_TAGS = booleanPreferencesKey("show_msg_tags")
        private val KEY_BUBBLE_MAX_WIDTH = floatPreferencesKey("bubble_max_width")
        private val KEY_BUBBLE_PADDING = floatPreferencesKey("bubble_padding")
        private val KEY_MESSAGE_SPACING = floatPreferencesKey("message_spacing")
        private val KEY_SHOW_BUBBLE_TIME = booleanPreferencesKey("show_bubble_time")
        private val KEY_SHOW_SENDER_NAME = booleanPreferencesKey("show_sender_name")
        private val KEY_LARGE_SCREEN_MODE = stringPreferencesKey("large_screen_mode")
        private val KEY_DISCOVER_VARIANT = stringPreferencesKey("discover_variant")
        private val KEY_LIQUID_GLASS = booleanPreferencesKey("liquid_glass")
        private val KEY_FLOATING_NAV = booleanPreferencesKey("floating_nav")
        // 会话顶栏：液态悬浮玻璃顶栏（Murexide 风格）
        private val KEY_FLOATING_TOP_BAR = booleanPreferencesKey("floating_top_bar")
        private val KEY_MOTION_INTENSITY = floatPreferencesKey("motion_intensity")
        private val KEY_MOTION_CONFIG = stringPreferencesKey("motion_config")
        private val KEY_GLASS_BLUR = floatPreferencesKey("glass_blur")
        // 会话列表 - 置顶会话显示设置（对齐 MD3 的 display_settings 偏好）
        private val KEY_SHOW_STICKY = booleanPreferencesKey("show_sticky_conversations")
        private val KEY_STICKY_LAYOUT = stringPreferencesKey("sticky_layout_mode")
        private val KEY_STICKY_DISPLAY = stringPreferencesKey("sticky_display_mode")
        private val KEY_STICKY_ALIGN = stringPreferencesKey("sticky_alignment")
        private val KEY_STICKY_COLLAPSE = booleanPreferencesKey("show_sticky_collapse_toggle")
        // 消息操作菜单：触发方式 + 自定义外观（圆角/模糊/玻璃/选项排序）
        private val KEY_MENU_TRIGGER = stringPreferencesKey("message_menu_trigger")
        private val KEY_MENU_CORNER = floatPreferencesKey("message_menu_corner")
        private val KEY_MENU_BLUR = floatPreferencesKey("message_menu_blur")
        private val KEY_MENU_GLASS = booleanPreferencesKey("message_menu_glass")
        private val KEY_MENU_ORDER = stringPreferencesKey("message_menu_order")
        private val KEY_MENU_STYLE = stringPreferencesKey("message_menu_style")
        // 分享面板（MochiShareSheet）：收藏的操作 id 顺序，逗号分隔
        private val KEY_SHARE_ACTION_ORDER = stringPreferencesKey("share_action_order")
        // 左滑消息引用
        private val KEY_SWIPE_QUOTE = booleanPreferencesKey("swipe_quote")
        // 会话列表顶部模糊（滚动时透出模糊的列表内容）
        private val KEY_CHAT_LIST_TOP_BLUR = booleanPreferencesKey("chat_list_top_blur")
        // 聊天背景应用范围：chats=仅聊天页 / all=所有页面（会话列表、社区、我的等）
        private val KEY_BACKGROUND_SCOPE = stringPreferencesKey("background_scope")
        private val KEY_APP_BACKGROUND_URL = stringPreferencesKey("app_background_url")
        private val KEY_CHAT_BACKGROUND_OPACITY = floatPreferencesKey("chat_background_opacity")
        private val KEY_CHAT_BACKGROUND_BLUR = floatPreferencesKey("chat_background_blur")
        // 底栏 Tab 顺序：逗号分隔的页面索引，空表示默认 0,1,2,3,4
        private val KEY_BOTTOM_TAB_ORDER = stringPreferencesKey("bottom_tab_order")
        // 分块传输：大文件自动分块上传 / 分块大小（MiB）/ 触发阈值（MB）
        private val KEY_SPLIT_UPLOAD_ENABLED = booleanPreferencesKey("split_upload_enabled")
        private val KEY_SPLIT_CHUNK_MIB = floatPreferencesKey("split_chunk_mib")
        private val KEY_SPLIT_THRESHOLD_MB = floatPreferencesKey("split_threshold_mb")
        // 指纹解锁：启动时需指纹验证（默认关闭）
        private val KEY_FINGERPRINT_UNLOCK = booleanPreferencesKey("fingerprint_unlock")
        // NFC 卡片解锁：启动时贴已登记卡片解锁（默认关闭）
        private val KEY_NFC_UNLOCK = booleanPreferencesKey("nfc_unlock")
        private val KEY_NFC_CARDS = stringPreferencesKey("nfc_cards")
        private val KEY_NFC_SUCCESS_SOUND_URI = stringPreferencesKey("nfc_success_sound_uri")
        private const val NFC_CARD_SEP = "\u0001"
        private const val NFC_LIST_SEP = "\u0002"
        const val MAX_NFC_CARDS = 20
        // 表情面板：最近使用的表情代码（用分隔符分隔，最多 24 个，最新在前）
        private val KEY_RECENT_EXPRESSIONS = stringPreferencesKey("recent_expressions")
        const val EXPRESSION_SEPARATOR = "\u0001"
        const val MAX_RECENT_EXPRESSIONS = 24
        // 新人引导：首次登录成功后展示一次，看完置 true
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        // 自定义字体：存字体文件名（空字符串 = 系统字体）
        private val KEY_CUSTOM_FONT = stringPreferencesKey("custom_font")
        // 字体大小倍率：1.0 = 标准
        private val KEY_FONT_SCALE = floatPreferencesKey("font_scale")
        // 加载圈样式：morph（形变）/ circular（环形）/ dots（三抖点）
        private val KEY_LOADING_STYLE = stringPreferencesKey("loading_style")
        // 生成截图默认隐藏项（对齐 Murexide 的 screenshot_* 设置）
        private val KEY_SCREENSHOT_HIDE_SENDER_INFO = booleanPreferencesKey("screenshot_hide_sender_info")
        private val KEY_SCREENSHOT_HIDE_MY_INFO = booleanPreferencesKey("screenshot_hide_my_info")
        private val KEY_SCREENSHOT_HIDE_SESSION_INFO = booleanPreferencesKey("screenshot_hide_session_info")
        private val KEY_SCREENSHOT_HIDE_IMAGES = booleanPreferencesKey("screenshot_hide_images")
        // 应用启动动画：样式（scale/fade/slide_up/none）与时长（毫秒）
        private val KEY_LAUNCH_ANIMATION_STYLE = stringPreferencesKey("launch_animation_style")
        private val KEY_LAUNCH_ANIMATION_DURATION = floatPreferencesKey("launch_animation_duration")
        // 群聊分享名片背景配置（JSON：preset / color / imageUri）
        private val KEY_GROUP_SHARE_CARD_BG = stringPreferencesKey("group_share_card_bg")
    }

    /** 新人引导是否已完成；默认 false（首次登录需展示） */
    val onboardingDoneFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_ONBOARDING_DONE] ?: false
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.settingsStore.edit { it[KEY_ONBOARDING_DONE] = done }
    }

    /** 当前自定义字体文件名；空 = 系统字体 */
    val customFontFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_CUSTOM_FONT] ?: ""
    }

    suspend fun setCustomFont(fileName: String) {
        context.settingsStore.edit {
            if (fileName.isBlank()) it.remove(KEY_CUSTOM_FONT)
            else it[KEY_CUSTOM_FONT] = fileName
        }
    }

    /** 字体大小倍率；默认 1.0 */
    val fontScaleFlow: Flow<Float> = context.settingsStore.data.map {
        it[KEY_FONT_SCALE] ?: 1f
    }

    suspend fun setFontScale(scale: Float) {
        context.settingsStore.edit { it[KEY_FONT_SCALE] = scale }
    }

    // ---- 截图设置（生成聊天长截图时默认隐藏的内容） ----

    val screenshotHideSenderInfoFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SCREENSHOT_HIDE_SENDER_INFO] ?: false
    }

    suspend fun setScreenshotHideSenderInfo(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SCREENSHOT_HIDE_SENDER_INFO] = enabled }
    }

    val screenshotHideMyInfoFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SCREENSHOT_HIDE_MY_INFO] ?: false
    }

    suspend fun setScreenshotHideMyInfo(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SCREENSHOT_HIDE_MY_INFO] = enabled }
    }

    val screenshotHideSessionInfoFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SCREENSHOT_HIDE_SESSION_INFO] ?: false
    }

    suspend fun setScreenshotHideSessionInfo(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SCREENSHOT_HIDE_SESSION_INFO] = enabled }
    }

    val screenshotHideImagesFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SCREENSHOT_HIDE_IMAGES] ?: false
    }

    suspend fun setScreenshotHideImages(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SCREENSHOT_HIDE_IMAGES] = enabled }
    }

    // ---- 启动动画设置 ----

    /** 启动动画样式：scale（缩放）/ fade（淡入）/ slide_up（上滑）/ none（无动画） */
    val launchAnimationStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_LAUNCH_ANIMATION_STYLE] ?: "scale"
    }

    suspend fun setLaunchAnimationStyle(style: String) {
        context.settingsStore.edit { it[KEY_LAUNCH_ANIMATION_STYLE] = style }
    }

    /** 启动动画播放时长，毫秒，默认 600ms */
    val launchAnimationDurationFlow: Flow<Float> = context.settingsStore.data.map {
        it[KEY_LAUNCH_ANIMATION_DURATION] ?: 600f
    }

    suspend fun setLaunchAnimationDuration(durationMs: Float) {
        context.settingsStore.edit {
            it[KEY_LAUNCH_ANIMATION_DURATION] = durationMs.coerceIn(200f, 2000f)
        }
    }

    // ---- 表情面板：最近使用 ----

    /** 最近使用的表情代码，最新的排最前；用于面板「最近使用」分组 */
    val recentExpressionsFlow: Flow<List<String>> = context.settingsStore.data.map { prefs ->
        prefs[KEY_RECENT_EXPRESSIONS]
            ?.takeIf { it.isNotBlank() }
            ?.split(EXPRESSION_SEPARATOR)
            ?.filter { it.isNotBlank() }
            ?: emptyList()
    }

    /** 记录一次表情使用：去重后置顶，最多保留 [MAX_RECENT_EXPRESSIONS] 个 */
    suspend fun addRecentExpression(code: String) {
        if (code.isBlank()) return
        context.settingsStore.edit { prefs ->
            val current = prefs[KEY_RECENT_EXPRESSIONS]
                ?.takeIf { it.isNotBlank() }
                ?.split(EXPRESSION_SEPARATOR)
                ?.filter { it.isNotBlank() }
                ?: emptyList()
            val updated = (listOf(code) + current.filter { it != code })
                .take(MAX_RECENT_EXPRESSIONS)
            prefs[KEY_RECENT_EXPRESSIONS] = updated.joinToString(EXPRESSION_SEPARATOR)
        }
    }

    /** 清空最近使用的表情 */
    suspend fun clearRecentExpressions() {
        context.settingsStore.edit { prefs ->
            prefs.remove(KEY_RECENT_EXPRESSIONS)
        }
    }

    // ---- 消息操作菜单设置 ----

    /** 菜单触发方式：long_press=长按，single_click=单击；默认长按 */
    val menuTriggerFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_MENU_TRIGGER] ?: "long_press"
    }

    suspend fun setMenuTrigger(trigger: String) {
        context.settingsStore.edit { it[KEY_MENU_TRIGGER] = trigger }
    }

    /** 菜单圆角（dp）：0..28，默认 16 */
    val menuCornerFlow: Flow<Float> = context.settingsStore.data.map {
        it[KEY_MENU_CORNER] ?: 16f
    }

    suspend fun setMenuCorner(value: Float) {
        context.settingsStore.edit { it[KEY_MENU_CORNER] = value }
    }

    /** 菜单模糊倍率：0..2，默认 1 */
    val menuBlurFlow: Flow<Float> = context.settingsStore.data.map {
        it[KEY_MENU_BLUR] ?: 1f
    }

    suspend fun setMenuBlur(value: Float) {
        context.settingsStore.edit { it[KEY_MENU_BLUR] = value }
    }

    /** 菜单液态玻璃效果开关：默认开启 */
    val menuGlassFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_MENU_GLASS] ?: true
    }

    suspend fun setMenuGlass(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_MENU_GLASS] = enabled }
    }

    /** 菜单选项排行：逗号分隔的动作 key，默认 引用,复制,编辑,+1,多选,撤回 */
    val menuOrderFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_MENU_ORDER] ?: "quote,copy,edit,repeat,select,recall"
    }

    suspend fun setMenuOrder(order: String) {
        context.settingsStore.edit { it[KEY_MENU_ORDER] = order }
    }

    /** 消息菜单样式：经典竖排（uno）或 mochi 横排编辑菜单（mochi），默认经典 */
    val menuStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_MENU_STYLE]?.takeIf { s -> s == "uno" || s == "mochi" } ?: "uno"
    }

    suspend fun setMenuStyle(style: String) {
        context.settingsStore.edit { it[KEY_MENU_STYLE] = if (style == "mochi") "mochi" else "uno" }
    }

    /** 左滑消息引用：默认开启 */
    val swipeQuoteFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SWIPE_QUOTE] ?: true
    }

    suspend fun setSwipeQuote(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SWIPE_QUOTE] = enabled }
    }

    /** 会话列表顶部模糊：默认开启 */
    val chatListTopBlurFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_CHAT_LIST_TOP_BLUR] ?: true
    }

    suspend fun setChatListTopBlur(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_CHAT_LIST_TOP_BLUR] = enabled }
    }

    /** 聊天背景应用范围：chats（仅聊天页）/ all（所有页面），默认 chats */
    val backgroundScopeFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_BACKGROUND_SCOPE] ?: "chats"
    }

    suspend fun setBackgroundScope(scope: String) {
        context.settingsStore.edit { it[KEY_BACKGROUND_SCOPE] = scope }
    }

    /** 全局页面背景图 URL（应用范围为 all 时由 MainScreen 铺底） */
    val appBackgroundUrlFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_APP_BACKGROUND_URL] ?: ""
    }

    suspend fun setAppBackgroundUrl(url: String) {
        context.settingsStore.edit { prefs ->
            if (url.isBlank()) prefs.remove(KEY_APP_BACKGROUND_URL)
            else prefs[KEY_APP_BACKGROUND_URL] = url
        }
    }

    /** 聊天背景通透度：0f（不显示背景）~ 1f（完全清晰），默认 0.25f（与 AppBackground 一致） */
    val chatBackgroundOpacityFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_CHAT_BACKGROUND_OPACITY] ?: 0.25f).coerceIn(0f, 1f)
    }

    suspend fun setChatBackgroundOpacity(value: Float) {
        context.settingsStore.edit { it[KEY_CHAT_BACKGROUND_OPACITY] = value.coerceIn(0f, 1f) }
    }

    /** 聊天背景模糊半径（dp）：0f 关闭，最大 40f，与 Murexide 一致 */
    val chatBackgroundBlurFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_CHAT_BACKGROUND_BLUR] ?: 0f).takeIf { v -> v.isFinite() }?.coerceIn(0f, 40f) ?: 0f
    }

    suspend fun setChatBackgroundBlur(radius: Float) {
        context.settingsStore.edit {
            it[KEY_CHAT_BACKGROUND_BLUR] = radius.takeIf { v -> v.isFinite() }?.coerceIn(0f, 40f) ?: 0f
        }
    }

    /** 底栏 Tab 与页面顺序：逗号分隔的页面索引，空表示默认 0,1,2,3,4 */
    val bottomTabOrderFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_BOTTOM_TAB_ORDER] ?: ""
    }

    suspend fun setBottomTabOrder(order: String) {
        context.settingsStore.edit { prefs ->
            if (order.isBlank()) prefs.remove(KEY_BOTTOM_TAB_ORDER)
            else prefs[KEY_BOTTOM_TAB_ORDER] = order
        }
    }

    /** 大文件自动分块上传：默认开启 */
    val splitUploadEnabledFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SPLIT_UPLOAD_ENABLED] ?: true
    }

    suspend fun setSplitUploadEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SPLIT_UPLOAD_ENABLED] = enabled }
    }

    /** 分块大小（MiB），默认 32 */
    val splitChunkMibFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_SPLIT_CHUNK_MIB] ?: 32f).coerceIn(1f, 64f)
    }

    suspend fun setSplitChunkMib(mib: Float) {
        context.settingsStore.edit { it[KEY_SPLIT_CHUNK_MIB] = mib.coerceIn(1f, 64f) }
    }

    /** 自动分块触发阈值（MB），默认 40 */
    val splitThresholdMbFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_SPLIT_THRESHOLD_MB] ?: 40f).coerceIn(5f, 200f)
    }

    suspend fun setSplitThresholdMb(mb: Float) {
        context.settingsStore.edit { it[KEY_SPLIT_THRESHOLD_MB] = mb.coerceIn(5f, 200f) }
    }

    /** 指纹解锁：默认关闭 */
    val fingerprintUnlockFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_FINGERPRINT_UNLOCK] ?: false
    }

    suspend fun setFingerprintUnlock(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_FINGERPRINT_UNLOCK] = enabled }
    }

    /** NFC 卡片解锁：默认关闭 */
    val nfcUnlockFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_NFC_UNLOCK] ?: false
    }

    suspend fun setNfcUnlock(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_NFC_UNLOCK] = enabled }
    }

    /** 刷卡成功音效：null / 空 = 默认播报「刷卡成功」，否则为用户选择的音频 Uri */
    val nfcSuccessSoundUriFlow: Flow<String?> = context.settingsStore.data.map {
        it[KEY_NFC_SUCCESS_SOUND_URI]?.takeIf { uri -> uri.isNotBlank() }
    }

    suspend fun setNfcSuccessSoundUri(uri: String?) {
        context.settingsStore.edit { prefs ->
            if (uri.isNullOrBlank()) prefs.remove(KEY_NFC_SUCCESS_SOUND_URI)
            else prefs[KEY_NFC_SUCCESS_SOUND_URI] = uri
        }
    }

    /** 已登记的 NFC 卡片列表 */
    val nfcCardsFlow: Flow<List<NfcCard>> = context.settingsStore.data.map { prefs ->
        prefs[KEY_NFC_CARDS]
            ?.takeIf { it.isNotBlank() }
            ?.split(NFC_LIST_SEP)
            ?.mapNotNull { entry ->
                val parts = entry.split(NFC_CARD_SEP, limit = 3)
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    NfcCard(
                        uid = parts[1],
                        name = parts[0].ifBlank { "NFC 卡片" },
                        techLabel = parts.getOrNull(2).orEmpty()
                    )
                } else null
            }
            ?: emptyList()
    }

    /** 录入一张新卡片（按 uid 去重，超出上限时丢弃最旧的） */
    suspend fun addNfcCard(card: NfcCard) {
        if (card.uid.isBlank()) return
        context.settingsStore.edit { prefs ->
            val current = decodeNfcCards(prefs[KEY_NFC_CARDS])
            val updated = (listOf(card) + current.filter { it.uid != card.uid })
                .take(MAX_NFC_CARDS)
            prefs[KEY_NFC_CARDS] = encodeNfcCards(updated)
        }
    }

    suspend fun removeNfcCard(uid: String) {
        context.settingsStore.edit { prefs ->
            val current = decodeNfcCards(prefs[KEY_NFC_CARDS])
            prefs[KEY_NFC_CARDS] = encodeNfcCards(current.filter { it.uid != uid })
        }
    }

    suspend fun renameNfcCard(uid: String, name: String) {
        context.settingsStore.edit { prefs ->
            val current = decodeNfcCards(prefs[KEY_NFC_CARDS])
            prefs[KEY_NFC_CARDS] = encodeNfcCards(
                current.map { if (it.uid == uid) it.copy(name = cleanNfcName(name)) else it }
            )
        }
    }

    private fun cleanNfcName(name: String): String =
        name.replace(NFC_CARD_SEP, " ").replace(NFC_LIST_SEP, " ").trim().ifBlank { "NFC 卡片" }

    private fun decodeNfcCards(raw: String?): List<NfcCard> =
        raw?.takeIf { it.isNotBlank() }
            ?.split(NFC_LIST_SEP)
            ?.mapNotNull { entry ->
                val parts = entry.split(NFC_CARD_SEP, limit = 3)
                if (parts.size >= 2 && parts[1].isNotBlank()) {
                    NfcCard(
                        uid = parts[1],
                        name = parts[0],
                        techLabel = parts.getOrNull(2).orEmpty()
                    )
                } else null
            }
            ?: emptyList()

    private fun encodeNfcCards(cards: List<NfcCard>): String =
        cards.joinToString(NFC_LIST_SEP) { card ->
            listOf(cleanNfcName(card.name), card.uid, card.techLabel).joinToString(NFC_CARD_SEP)
        }

    // ---- 置顶会话显示设置 ----

    /** 是否在会话列表显示置顶会话；默认开 */
    val showStickyConversationsFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SHOW_STICKY] ?: true
    }

    suspend fun setShowStickyConversations(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_SHOW_STICKY] = enabled }
    }

    /** 置顶布局：single_line / grid / list；默认单行 */
    val stickyLayoutModeFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_STICKY_LAYOUT] ?: "single_line"
    }

    suspend fun setStickyLayoutMode(mode: String) {
        context.settingsStore.edit { it[KEY_STICKY_LAYOUT] = mode }
    }

    /** 置顶显示内容：no_name / with_name / no_avatar；默认不显示名称 */
    val stickyDisplayModeFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_STICKY_DISPLAY] ?: "no_name"
    }

    suspend fun setStickyDisplayMode(mode: String) {
        context.settingsStore.edit { it[KEY_STICKY_DISPLAY] = mode }
    }

    /** 平铺对齐：center / start / end；默认居中 */
    val stickyAlignmentFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_STICKY_ALIGN] ?: "center"
    }

    suspend fun setStickyAlignment(align: String) {
        context.settingsStore.edit { it[KEY_STICKY_ALIGN] = align }
    }

    /** 列表布局下是否显示折叠/展开按钮；默认开 */
    val showStickyCollapseToggleFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_STICKY_COLLAPSE] ?: true
    }

    suspend fun setShowStickyCollapseToggle(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_STICKY_COLLAPSE] = enabled }
    }

    private val motionJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * 完整动效配置（预设、转场方向、缓动、时长、位移、弹簧、按压缩放、触感）。
     * 首次使用时迁移旧的 motion_intensity 偏好，保持旧设置不丢失。
     */
    val motionConfigFlow: Flow<MotionConfig> = context.settingsStore.data.map { prefs ->
        val raw = prefs[KEY_MOTION_CONFIG]
        if (!raw.isNullOrBlank()) {
            runCatching { motionJson.decodeFromString<MotionConfig>(raw) }.getOrNull()
                ?: MotionConfig.Default
        } else {
            val legacy = (prefs[KEY_MOTION_INTENSITY] ?: 1f).coerceIn(0f, 1.5f)
            if (legacy <= 0.01f) MotionConfig.fromPreset(MotionPreset.OFF)
            else MotionConfig.Default.copy(intensity = legacy, preset = MotionPreset.CUSTOM)
        }
    }

    suspend fun setMotionConfig(config: MotionConfig) {
        context.settingsStore.edit {
            it[KEY_MOTION_CONFIG] = motionJson.encodeToString(config)
            it[KEY_MOTION_INTENSITY] = config.intensity.coerceIn(0f, 1.5f)
        }
    }

    /**
     * 动效强度倍率：0 = 关闭动画（瞬时切换），0.5 = 舒缓，1 = 标准，1.5 = 浓郁。
     * 与完整动效配置同步，供旧滑块调用方继续使用。
     */
    val motionIntensityFlow: Flow<Float> = motionConfigFlow.map { it.intensity }

    suspend fun setMotionIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1.5f)
        context.settingsStore.edit { prefs ->
            prefs[KEY_MOTION_INTENSITY] = clamped
            val current = prefs[KEY_MOTION_CONFIG]?.let {
                runCatching { motionJson.decodeFromString<MotionConfig>(it) }.getOrNull()
            } ?: MotionConfig.Default
            val next = current.copy(
                intensity = clamped,
                preset = if (clamped <= 0.01f) MotionPreset.OFF else MotionPreset.CUSTOM
            )
            prefs[KEY_MOTION_CONFIG] = motionJson.encodeToString(next)
        }
    }

    /**
     * 液态玻璃模糊强度倍率：作用于导航胶囊与输入栏。
     * 0 = 不模糊，1 = 标准，2 = 强模糊。默认 1。
     */
    val glassBlurFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_GLASS_BLUR] ?: 1f).coerceIn(0f, 2f)
    }

    suspend fun setGlassBlur(blur: Float) {
        context.settingsStore.edit {
            it[KEY_GLASS_BLUR] = blur.coerceIn(0f, 2f)
        }
    }

    /** 液态玻璃效果开关；默认关闭，避免低端设备误开导致绘制负担 */
    val liquidGlassEnabledFlow: Flow<Boolean> = context.settingsStore.data.map {
        val enabled = it[KEY_LIQUID_GLASS] ?: false
        cachedLiquidGlassEnabled = enabled
        enabled
    }

    suspend fun setLiquidGlassEnabled(enabled: Boolean) {
        cachedLiquidGlassEnabled = enabled
        context.settingsStore.edit { it[KEY_LIQUID_GLASS] = enabled }
    }

    /** 悬浮底栏开关；默认开启，关闭后使用标准 Material3 底部导航 */
    val floatingNavEnabledFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_FLOATING_NAV] ?: true
    }

    suspend fun setFloatingNavEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_FLOATING_NAV] = enabled }
    }

    /** 会话顶栏液态悬浮玻璃；默认关闭（保持普通顶栏） */
    val floatingTopBarFlow: Flow<Boolean> = context.settingsStore.data.map {
        val enabled = it[KEY_FLOATING_TOP_BAR] ?: false
        cachedFloatingTopBar = enabled
        enabled
    }

    suspend fun setFloatingTopBar(enabled: Boolean) {
        cachedFloatingTopBar = enabled
        context.settingsStore.edit { it[KEY_FLOATING_TOP_BAR] = enabled }
    }

    /** 主题模式流；没设置过时默认深色（Uno 原本就是深色优先） */
    val themeModeFlow: Flow<String> = context.settingsStore.data.map { prefs ->
        val mode = prefs[KEY_THEME_MODE] ?: ThemeMode.DARK
        cachedThemeMode = mode
        mode
    }

    suspend fun setThemeMode(mode: String) {
        cachedThemeMode = mode
        context.settingsStore.edit { it[KEY_THEME_MODE] = mode }
    }

    /** 群聊分享名片背景配置（JSON 字符串），空 = 默认纸白 */
    val groupShareCardBgFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_GROUP_SHARE_CARD_BG] ?: ""
    }

    suspend fun setGroupShareCardBg(config: String) {
        context.settingsStore.edit { it[KEY_GROUP_SHARE_CARD_BG] = config }
    }

    /** 主题种子色（ARGB Long）；0L 表示 Uno 内置紫色配色 */
    val themeSeedColorFlow: Flow<Long> = context.settingsStore.data.map {
        it[KEY_THEME_SEED_COLOR] ?: com.uno.yhchat.ui.theme.UNO_DEFAULT_SEED_COLOR
    }

    suspend fun setThemeSeedColor(seedColor: Long) {
        context.settingsStore.edit { it[KEY_THEME_SEED_COLOR] = seedColor }
    }

    /** Mochi 配色风格（TonalSpot / Expressive / Vibrant / Neutral） */
    val themePaletteStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_THEME_PALETTE_STYLE] ?: com.uno.yhchat.ui.theme.UNO_DEFAULT_PALETTE_STYLE
    }

    suspend fun setThemePaletteStyle(style: String) {
        context.settingsStore.edit { it[KEY_THEME_PALETTE_STYLE] = style }
    }

    /** 是否从系统壁纸取色（Android 12+ Monet）；开启时忽略手动种子色 */
    val themeUseWallpaperFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_THEME_USE_WALLPAPER] ?: false
    }

    suspend fun setThemeUseWallpaper(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_THEME_USE_WALLPAPER] = enabled }
    }

    /** 主题对比度：-0.5（柔和）~ 1.0（高对比），0.0 为标准 */
    val themeContrastLevelFlow: Flow<Double> = context.settingsStore.data.map {
        it[KEY_THEME_CONTRAST_LEVEL] ?: 0.0
    }

    suspend fun setThemeContrastLevel(level: Double) {
        context.settingsStore.edit { it[KEY_THEME_CONTRAST_LEVEL] = level.coerceIn(-0.5, 1.0) }
    }

    /** 深色模式下页面背景使用纯黑（OLED） */
    val themePureBlackDarkFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_THEME_PURE_BLACK_DARK] ?: false
    }

    suspend fun setThemePureBlackDark(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_THEME_PURE_BLACK_DARK] = enabled }
    }

    /** 浅色模式下用带主题色调的表面代替纯白 */
    val themeTonalSurfacesFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_THEME_TONAL_SURFACES] ?: false
    }

    suspend fun setThemeTonalSurfaces(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_THEME_TONAL_SURFACES] = enabled }
    }

    /** 加载圈样式；默认 morph（形变） */
    val loadingStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_LOADING_STYLE] ?: "morph"
    }

    suspend fun setLoadingStyle(style: String) {
        context.settingsStore.edit { it[KEY_LOADING_STYLE] = style }
    }

    /** 实时消息开关；默认开启——Uno 的主要用途就是收消息 */
    val wsEnabledFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_WS_ENABLED] ?: true
    }

    suspend fun setWsEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_WS_ENABLED] = enabled }
    }

    /** 聊天气泡风格；默认 Uno 原创风格 */
    val bubbleStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_BUBBLE_STYLE] ?: BubbleStyle.UNO
    }

    suspend fun setBubbleStyle(style: String) {
        context.settingsStore.edit { it[KEY_BUBBLE_STYLE] = style }
    }

    /** 气泡圆角（dp），0..24；默认 18（对齐 Murexide） */
    val bubbleCornerRadiusFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_BUBBLE_CORNER] ?: 18f).coerceIn(0f, 24f)
    }

    suspend fun setBubbleCornerRadius(value: Float) {
        context.settingsStore.edit { it[KEY_BUBBLE_CORNER] = value.coerceIn(0f, 24f) }
    }

    /** 气泡不透明度，0.4..1.0；默认 0.9 */
    val bubbleOpacityFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_BUBBLE_OPACITY] ?: 0.9f).coerceIn(0.4f, 1f)
    }

    suspend fun setBubbleOpacity(value: Float) {
        context.settingsStore.edit { it[KEY_BUBBLE_OPACITY] = value.coerceIn(0.4f, 1f) }
    }

    /** 跟随头像配色：根据发送者头像的主色为气泡生成独立主题；默认开启 */
    val bubbleAvatarThemeFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_BUBBLE_AVATAR_THEME] ?: true
    }

    suspend fun setBubbleAvatarTheme(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_BUBBLE_AVATAR_THEME] = enabled }
    }

    /** 在我发送的消息气泡旁显示我的头像；默认开启 */
    val showMyBubbleAvatarFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SHOW_MY_BUBBLE_AVATAR] ?: true
    }

    suspend fun setShowMyBubbleAvatar(show: Boolean) {
        context.settingsStore.edit { it[KEY_SHOW_MY_BUBBLE_AVATAR] = show }
    }

    /** 在发送者名称旁显示用户标签；默认开启 */
    val showMsgTagsFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SHOW_MSG_TAGS] ?: true
    }

    suspend fun setShowMsgTags(show: Boolean) {
        context.settingsStore.edit { it[KEY_SHOW_MSG_TAGS] = show }
    }

    /** 气泡最大宽度占屏宽比例；默认 0.82（0.55..1.0） */
    val bubbleMaxWidthFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_BUBBLE_MAX_WIDTH] ?: 0.82f).coerceIn(0.55f, 1f)
    }

    suspend fun setBubbleMaxWidth(value: Float) {
        context.settingsStore.edit { it[KEY_BUBBLE_MAX_WIDTH] = value.coerceIn(0.55f, 1f) }
    }

    /** 气泡内边距（dp）；默认 10（6..18） */
    val bubblePaddingFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_BUBBLE_PADDING] ?: 10f).coerceIn(6f, 18f)
    }

    suspend fun setBubblePadding(value: Float) {
        context.settingsStore.edit { it[KEY_BUBBLE_PADDING] = value.coerceIn(6f, 18f) }
    }

    /** 相邻消息间距（dp）；默认 6（0..18） */
    val messageSpacingFlow: Flow<Float> = context.settingsStore.data.map {
        (it[KEY_MESSAGE_SPACING] ?: 6f).coerceIn(0f, 18f)
    }

    suspend fun setMessageSpacing(value: Float) {
        context.settingsStore.edit { it[KEY_MESSAGE_SPACING] = value.coerceIn(0f, 18f) }
    }

    /** 气泡内显示时间；默认开启 */
    val showBubbleTimeFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SHOW_BUBBLE_TIME] ?: true
    }

    suspend fun setShowBubbleTime(show: Boolean) {
        context.settingsStore.edit { it[KEY_SHOW_BUBBLE_TIME] = show }
    }

    /** 群聊中显示发送者名称；默认开启 */
    val showSenderNameFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_SHOW_SENDER_NAME] ?: true
    }

    suspend fun setShowSenderName(show: Boolean) {
        context.settingsStore.edit { it[KEY_SHOW_SENDER_NAME] = show }
    }

    /** 大屏模式：auto=自动（≥600dp 启用侧边栏），phone=强制手机布局 */
    val largeScreenModeFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_LARGE_SCREEN_MODE] ?: "auto"
    }

    suspend fun setLargeScreenMode(mode: String) {
        context.settingsStore.edit { it[KEY_LARGE_SCREEN_MODE] = mode }
    }

    /** 「发现」Tab 承载的页面：discover=发现 / lakeside=湖畔 */
    val discoverVariantFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_DISCOVER_VARIANT] ?: "discover"
    }

    suspend fun setDiscoverVariant(variant: String) {
        context.settingsStore.edit { it[KEY_DISCOVER_VARIANT] = variant }
    }

    /** 分享面板收藏的操作 id 顺序（逗号分隔，空表示未收藏） */
    val shareActionOrderFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_SHARE_ACTION_ORDER] ?: ""
    }

    suspend fun setShareActionOrder(order: String) {
        context.settingsStore.edit { it[KEY_SHARE_ACTION_ORDER] = order }
    }
}
