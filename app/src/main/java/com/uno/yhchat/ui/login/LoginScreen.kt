// ============================================================
// Uno — LoginScreen.kt
// 用 mochi-compose（Material 3 Expressive 配色 + iOS 26 动效）重做。
//
// 交互全部交给组件库，不再手搓：
//  - 分段控件 MochiSegmentedControl 切换「邮箱 / Token」
//  - 输入框 MochiTextField：自带 placeholder 淡入淡出、清除按钮、
//    密码显示切换（secure = true）、错误抖动
//  - 按钮 MochiButton：按压缩放 + 从触点扩散的阻尼辉光
//  - 排版取 MochiTheme.textStyles，不写死字号
// ============================================================
package com.uno.yhchat.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication

/**
 * 登录界面。
 * @param onLoginSuccess 登录成功回调，携带 userId，由导航层跳转并建立 WebSocket
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (userId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LoginViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: LoginViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()

    val focusManager = LocalFocusManager.current
    val colors = MochiTheme.colorScheme
    val text = MochiTheme.textStyles

    // 0 = 邮箱，1 = Token
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }

    LaunchedEffect(state.loginSuccess, state.userId) {
        if (state.loginSuccess) onLoginSuccess(state.userId)
    }

    val canSubmit = when (selectedTab) {
        0 -> email.isNotBlank() && password.isNotBlank()
        else -> tokenInput.isNotBlank()
    } && !state.isLoading

    val submit: () -> Unit = {
        focusManager.clearFocus()
        if (selectedTab == 0) {
            viewModel.loginWithEmail(email, password)
        } else {
            viewModel.loginWithToken(tokenInput)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(72.dp))

            // ---------- 标识 ----------
            Text(
                text = "uno",
                style = text.largeTitle,
                color = colors.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "for Yhchat",
                style = text.footnote,
                color = colors.onSurfaceVariant
            )

            Spacer(Modifier.height(44.dp))

            // ---------- 登录方式 ----------
            MochiSegmentedControl(
                selectedIndex = selectedTab,
                onSelect = {
                    if (it != selectedTab) {
                        selectedTab = it
                        viewModel.clearError()
                    }
                },
                items = persistentListOf("邮箱登录", "Token 登录"),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            // ---------- 表单 ----------
            when (selectedTab) {
                0 -> {
                    MochiTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            viewModel.clearError()
                        },
                        placeholder = "邮箱",
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    MochiTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            viewModel.clearError()
                        },
                        placeholder = "密码",
                        secure = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = {
                            if (canSubmit) submit()
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                else -> {
                    MochiTextField(
                        value = tokenInput,
                        onValueChange = {
                            tokenInput = it
                            viewModel.clearError()
                        },
                        placeholder = "粘贴 Token",
                        singleLine = false,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (canSubmit) submit()
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "从已登录的设备导出 Token，粘贴到这里即可直接进入账号",
                        style = text.footnote,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // ---------- 错误 ----------
            if (state.error != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "!",
                        style = text.footnote,
                        color = colors.error
                    )
                    Text(
                        text = state.error.orEmpty(),
                        style = text.footnote,
                        color = colors.error
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // ---------- 提交 ----------
            MochiButton(
                onClick = submit,
                enabled = canSubmit,
                style = MochiButtonStyle.Filled,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = colors.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = if (selectedTab == 0) "登录" else "使用 Token 登录",
                        style = text.body
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // ---------- 版本 ----------
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = text.footnote,
                color = colors.onSurfaceVariant.copy(alpha = 0.6f)
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}
