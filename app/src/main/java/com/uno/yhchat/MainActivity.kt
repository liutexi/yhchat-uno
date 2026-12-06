// ============================================================
// Uno — MainActivity.kt
// 应用入口：Compose Navigation
//  - 未登录：LoginScreen
//  - 登录成功：ChatListScreen（真实会话列表，来自 /v1/conversation/list）
// ============================================================
package com.uno.yhchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uno.yhchat.ui.chatlist.ChatListScreen
import com.uno.yhchat.ui.login.LoginScreen
import com.uno.yhchat.ui.theme.UnoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnoTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = "login") {
                    composable("login") {
                        LoginScreen(
                            onLoginSuccess = { _ ->
                                navController.navigate("chats") {
                                    popUpTo("login") { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("chats") {
                        ChatListScreen()
                    }
                }
            }
        }
    }
}
