// ============================================================
// Uno — MainActivity.kt
// 应用入口：Compose Navigation
//  - 未登录：LoginScreen
//  - 登录成功：跳转 ChatScreen，并在此建立 WebSocket 连接（占位）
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
import com.uno.yhchat.ui.theme.UnoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnoTheme {   // 强制 Dark Mode 主题
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "login") {
                    composable("login") {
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
                    composable("chat") {
                        // 后续任务：在此读取 token/userId 调用 WebSocketManager.connect()
                        ChatScreen()
                    }
                }
            }
        }
    }
}
