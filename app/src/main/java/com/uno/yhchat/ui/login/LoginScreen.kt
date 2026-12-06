// ============================================================
// Uno — LoginScreen.kt
// 邮箱 / Token 两种登录方式，Material 3 Expressive 紫色深色主题。
// 设计取舍：左对齐、无渐变、无光效、无装饰图形，只留品牌、表单、动作。
// ============================================================
package com.uno.yhchat.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication

/**
 * 登录界面。
 * @param onLoginSuccess 登录成功回调，携带 userId
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    // 0 = 邮箱，1 = Token
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(80.dp))

        // ---------- 品牌 ----------
        Text(
            text = "Uno",
            style = typography.displaySmall,
            color = colors.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "for Yhchat",
            style = typography.bodyMedium,
            color = colors.onSurfaceVariant
        )

        Spacer(Modifier.height(48.dp))

        // ---------- 登录方式 ----------
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = {
                    if (selectedTab != 0) {
                        selectedTab = 0
                        viewModel.clearError()
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = colors.secondaryContainer,
                    activeContentColor = colors.onSecondaryContainer,
                    inactiveContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    inactiveContentColor = colors.onSurfaceVariant
                )
            ) {
                Text("邮箱", style = typography.labelLarge)
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = {
                    if (selectedTab != 1) {
                        selectedTab = 1
                        viewModel.clearError()
                    }
                },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = colors.secondaryContainer,
                    activeContentColor = colors.onSecondaryContainer,
                    inactiveContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                    inactiveContentColor = colors.onSurfaceVariant
                )
            ) {
                Text("Token", style = typography.labelLarge)
            }
        }

        Spacer(Modifier.height(28.dp))

        // ---------- 表单 ----------
        if (selectedTab == 0) {
            OutlinedTextField(
                value = email,
                onValueChange = {
                    email = it
                    viewModel.clearError()
                },
                label = { Text("邮箱") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraSmall,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = {
                    password = it
                    viewModel.clearError()
                },
                label = { Text("密码") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraSmall,
                visualTransformation = if (passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    TextButton(
                        onClick = { passwordVisible = !passwordVisible },
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.width(56.dp)
                    ) {
                        Text(
                            text = if (passwordVisible) "隐藏" else "显示",
                            style = typography.labelMedium
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() }),
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    viewModel.clearError()
                },
                label = { Text("Token") },
                shape = MaterialTheme.shapes.extraSmall,
                minLines = 3,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (canSubmit) submit() }),
                supportingText = {
                    Text(
                        text = "在已登录的设备上导出 Token，粘贴到这里即可进入账号",
                        style = typography.bodySmall
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // ---------- 错误 ----------
        state.error?.let { message ->
            Spacer(Modifier.height(16.dp))
            Surface(
                color = colors.errorContainer,
                contentColor = colors.onErrorContainer,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = message,
                    style = typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }
        }

        Spacer(Modifier.height(28.dp))

        // ---------- 提交 ----------
        Button(
            onClick = submit,
            enabled = canSubmit,
            shape = MaterialTheme.shapes.extraSmall,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            ),
            contentPadding = PaddingValues(vertical = 14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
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
                    style = typography.labelLarge
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "版本 ${BuildConfig.VERSION_NAME}",
                style = typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(32.dp))
    }
}
