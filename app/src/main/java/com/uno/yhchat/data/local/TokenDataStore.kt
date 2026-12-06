// ============================================================
// Uno — TokenDataStore.kt
// 使用 Jetpack DataStore(Preferences) 持久化登录 Token 与用户信息。
// 只存 token 这类轻量键值；消息等结构化数据后续可换 Room。
// ============================================================
package com.uno.yhchat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 全局单例 DataStore，文件名 "uno_auth"
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "uno_auth")

class TokenDataStore(private val context: Context) {

    companion object {
        private val KEY_TOKEN = stringPreferencesKey("auth_token")
        private val KEY_USER_ID = stringPreferencesKey("user_id")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
    }

    /** Token 流：登录状态监听、WebSocket 鉴权都依赖它 */
    val tokenFlow: Flow<String?> = context.dataStore.data.map { it[KEY_TOKEN] }

    /** 已登录用户 ID 流 */
    val userIdFlow: Flow<String?> = context.dataStore.data.map { it[KEY_USER_ID] }

    /** 保存登录返回的 Token 与用户 ID */
    suspend fun saveToken(token: String, userId: String = "") {
        context.dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = token
            if (userId.isNotEmpty()) prefs[KEY_USER_ID] = userId
        }
    }

    /** 保存/获取设备 ID（登录时需要，注册一次后固定复用） */
    suspend fun saveDeviceId(id: String) {
        context.dataStore.edit { it[KEY_DEVICE_ID] = id }
    }

    val deviceIdFlow: Flow<String?> = context.dataStore.data.map { it[KEY_DEVICE_ID] }

    /** 退出登录：清空全部鉴权信息 */
    suspend fun clear() {
        context.dataStore.edit { it.clear() }
    }
}
