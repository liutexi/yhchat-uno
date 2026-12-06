// ============================================================
// Uno — LoginScreen.kt
// 设计规范：
//  - 顶部大标题 "uno"，下方小字 "// yhchat client"
//  - 账号/密码输入框：背景 #1E293B，4dp 小圆角
//  - 登录按钮：#2FB8C6 极光青底、无圆角、黑字
//  - 强制 Dark Mode（由 UnoTheme 保证）
// ============================================================
package com.uno.yhchat.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.ui.theme.UnoBackground
import com.uno.yhchat.ui.theme.UnoError
import com.uno.yhchat.ui.theme.UnoOnPrimary
import com.uno.yhchat.ui.theme.UnoPrimary
import com.uno.yhchat.ui.theme.UnoSurface
import com.uno.yhchat.ui.theme.UnoTextPrimary
import com.uno.yhchat.ui.theme.UnoTextSecondary

/**
 * 登录界面。
 * @param onLoginSuccess 登录成功回调，由导航层跳转到聊天并连接 WebSocket
 */
@Composable
fun LoginScreen(
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 手动构造 ViewModel 工厂，注入全局 TokenDataStore（任务 1 骨架提供的单例）
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LoginViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: LoginViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsState()

    var account by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    // 监听登录成功状态 → 跳转
    LaunchedEffect(state) {
        if (state is LoginViewModel.LoginState.Success) {
            onLoginSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UnoBackground)
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // ---- 品牌标题区 ----
        Text(
            text = "uno",
            color = UnoTextPrimary,
            fontSize = 72.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "// yhchat client",
            color = UnoTextSecondary,
            fontSize = 13.sp,
            letterSpacing = 1.sp
        )

        Spacer(Modifier.height(56.dp))

        // ---- 账号输入框：#1E293B 背景、4dp 小圆角 ----
        OutlinedTextField(
            value = account,
            onValueChange = { account = it },
            label = { Text("账号 / 邮箱", color = UnoTextSecondary) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = UnoSurface,
                unfocusedContainerColor = UnoSurface,
                focusedTextColor = UnoTextPrimary,
                unfocusedTextColor = UnoTextPrimary,
                cursorColor = UnoPrimary,
                focusedBorderColor = UnoPrimary,
                unfocusedBorderColor = UnoTextSecondary.copy(alpha = 0.3f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(16.dp))

        // ---- 密码输入框 ----
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("密码", color = UnoTextSecondary) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            shape = RoundedCornerShape(4.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = UnoSurface,
                unfocusedContainerColor = UnoSurface,
                focusedTextColor = UnoTextPrimary,
                unfocusedTextColor = UnoTextPrimary,
                cursorColor = UnoPrimary,
                focusedBorderColor = UnoPrimary,
                unfocusedBorderColor = UnoTextSecondary.copy(alpha = 0.3f)
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        // ---- 错误提示：强调色 #FF5E5E ----
        val errorMsg = (state as? LoginViewModel.LoginState.Error)?.message
        if (errorMsg != null) {
            Text(text = errorMsg, color = UnoError, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
        }

        Spacer(Modifier.height(24.dp))

        // ---- 登录按钮：#2FB8C6 底、无圆角、黑字 ----
        Button(
            onClick = { viewModel.login(account, password) },
            enabled = state !is LoginViewModel.LoginState.Loading,
            shape = RoundedCornerShape(0.dp),   // 无圆角
            colors = ButtonDefaults.buttonColors(
                containerColor = UnoPrimary,
                contentColor = UnoOnPrimary,
                disabledContainerColor = UnoPrimary.copy(alpha = 0.4f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            if (state is LoginViewModel.LoginState.Loading) {
                CircularProgressIndicator(
                    color = UnoOnPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.height(20.dp)
                )
            } else {
                Text(text = "登录", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
