// ============================================================
// Uno — MainActivity.kt
// 应用入口：Compose Navigation
//  - 未登录：LoginScreen
//  - 登录成功：HomeScreen（空状态，不含任何假数据）
// ============================================================
package com.uno.yhchat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.uno.yhchat.ui.home.HomeScreen
import com.uno.yhchat.ui.login.LoginScreen
import com.uno.yhchat.ui.theme.UnoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            UnoTheme {
                val navController = rememberNavController()
                // 当前登录用户，传给主界面（目前只用于显示状态）
                var userId by remember { mutableStateOf("") }

                NavHost(navController = navController, startDestination = "login") {
                    composable("login") {
                        LoginScreen(
                            onLoginSuccess = { id ->
                                userId = id
                                navController.navigate("home") {
                                    popUpTo("login") { inclusive = true }
                                }
                            }
                        )
                    }
                    composable("home") {
                        HomeScreen(userId = userId)
                    }
                }
            }
        }
    }
}
