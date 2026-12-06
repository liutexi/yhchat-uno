// ============================================================
// Uno — MainActivity.kt
// 应用入口：Compose Navigation
//  - 未登录：LoginScreen（mochi 组件，套 UnoMochiTheme）
//  - 登录成功：跳转 ChatScreen（material3 组件，套 UnoTheme）
// ============================================================
package com.uno.yhchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uno.yhchat.ui.chat.ChatScreen
import com.uno.yhchat.ui.login.LoginScreen
import com.uno.yhchat.ui.theme.UnoMochiTheme
import com.uno.yhchat.ui.theme.UnoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnoTheme {   // 基础深色主题（材质组件、状态栏底色）
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "login") {
                    composable("login") {
                        // 登录页用 mochi 的 M3E 主题，配色由 UnoMochiTheme 注入
                        UnoMochiTheme {
                            LoginScreen(
                                onLoginSuccess = { userId ->
                                    // 登录成功：清空返回栈跳转到聊天页
                                    // userId 供后续建立 WebSocket 连接使用
                                    navController.navigate("chat") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                }
                            )
                        }
                    }
                    composable("chat") {
                        // 后续任务：在此读取 token/userId 调用 WebSocketManager.connect()
                        ChatScreen()
                    }
                }
            }
        }
    }
}
