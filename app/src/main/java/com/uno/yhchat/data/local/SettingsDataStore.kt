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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.uno.yhchat.ui.theme.BubbleStyle
import com.uno.yhchat.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "uno_settings")

class SettingsDataStore(private val context: Context) {

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_WS_ENABLED = booleanPreferencesKey("ws_enabled")
        private val KEY_ICON_COLOR = stringPreferencesKey("icon_color")
        private val KEY_BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        private val KEY_CHAT_BG_PATH = stringPreferencesKey("chat_bg_path")
    }

    /** 主题模式流；没设置过时默认深色（Uno 原本就是深色优先） */
    val themeModeFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_THEME_MODE] ?: ThemeMode.DARK
    }

    suspend fun setThemeMode(mode: String) {
        context.settingsStore.edit { it[KEY_THEME_MODE] = mode }
    }

    /** 实时消息开关；默认开启——Uno 的主要用途就是收消息 */
    val wsEnabledFlow: Flow<Boolean> = context.settingsStore.data.map {
        it[KEY_WS_ENABLED] ?: true
    }

    suspend fun setWsEnabled(enabled: Boolean) {
        context.settingsStore.edit { it[KEY_WS_ENABLED] = enabled }
    }

    /** 桌面图标配色；默认 system（跟随系统动态取色） */
    val iconColorFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_ICON_COLOR] ?: "system"
    }

    suspend fun setIconColor(key: String) {
        context.settingsStore.edit { it[KEY_ICON_COLOR] = key }
    }

    /** 聊天气泡风格；默认 Uno 原创风格 */
    val bubbleStyleFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_BUBBLE_STYLE] ?: BubbleStyle.UNO
    }

    suspend fun setBubbleStyle(style: String) {
        context.settingsStore.edit { it[KEY_BUBBLE_STYLE] = style }
    }

    /** 聊天背景图本地路径；空字符串表示用默认纯色背景 */
    val chatBackgroundPathFlow: Flow<String> = context.settingsStore.data.map {
        it[KEY_CHAT_BG_PATH] ?: ""
    }

    suspend fun setChatBackgroundPath(path: String) {
        context.settingsStore.edit {
            if (path.isEmpty()) it.remove(KEY_CHAT_BG_PATH) else it[KEY_CHAT_BG_PATH] = path
        }
    }
}
