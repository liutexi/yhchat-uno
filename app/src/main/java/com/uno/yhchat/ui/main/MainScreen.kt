// ============================================================
// Uno — MainScreen.kt
// 主界面：底部两个 Tab（会话 / 我的）；我的 → 设置；会话 → 聊天。
// 聊天页与设置页都覆盖整个 Tab 区域（含底部栏），返回键逐层退出。
// ============================================================
package com.uno.yhchat.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uno.yhchat.data.model.Conversation
import com.uno.yhchat.ui.chat.ChatScreen
import com.uno.yhchat.ui.chatlist.ChatListScreen
import com.uno.yhchat.ui.mine.MineScreen
import com.uno.yhchat.ui.settings.SettingsScreen

@Composable
fun MainScreen(
    onSessionExpired: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 当前打开的会话，null = 停留在 Tab 页
    var openedChat by remember { mutableStateOf<Conversation?>(null) }
    // 设置页是否在前台
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // 返回键：先退聊天页，再退设置页，最后才退出 App
    BackHandler(enabled = openedChat != null || showSettings) {
        if (openedChat != null) openedChat = null else showSettings = false
    }

    AnimatedContent(
        targetState = openedChat,
        transitionSpec = {
            if (targetState != null) {
                // 进入聊天：从右侧滑入，下层轻微左移
                (slideInHorizontally { it } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 5 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 5 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it } + fadeOut())
            }
        },
        label = "main-chat-transition",
        modifier = modifier.fillMaxSize()
    ) { chat ->
        if (chat != null) {
            ChatScreen(
                conversation = chat,
                onBack = { openedChat = null },
                onSessionExpired = onSessionExpired
            )
        } else {
            AnimatedContent(
                targetState = showSettings,
                transitionSpec = {
                    if (targetState) {
                        (slideInHorizontally { it } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 5 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 5 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it } + fadeOut())
                    }
                },
                label = "main-settings-transition"
            ) { settings ->
                if (settings) {
                    SettingsScreen(onBack = { showSettings = false })
                } else {
                    MainTabs(
                        onSessionExpired = onSessionExpired,
                        onOpenChat = { openedChat = it },
                        onOpenSettings = { showSettings = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabs(
    onSessionExpired: () -> Unit,
    onOpenChat: (Conversation) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    // rememberSaveable：切 Tab 或旋转屏幕后仍停在原 Tab
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        bottomBar = {
            NavigationBar(
                containerColor = colors.surface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(Icons.Default.Email, contentDescription = null)
                    },
                    label = { Text("会话") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = colors.onSurface,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(Icons.Default.Person, contentDescription = null)
                    },
                    label = { Text("我的") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.onPrimaryContainer,
                        selectedTextColor = colors.onSurface,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant
                    )
                )
            }
        }
    ) { innerPadding ->
        // 只吃掉底部内边距；顶栏的 status bar 内边距由各页面自己处理
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            when (selectedTab) {
                0 -> ChatListScreen(
                    onSessionExpired = onSessionExpired,
                    onOpenChat = onOpenChat
                )

                else -> MineScreen(
                    onLoggedOut = onSessionExpired,
                    onOpenSettings = onOpenSettings
                )
            }
        }
    }
}
