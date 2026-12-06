// ============================================================
// Uno — LoginScreen.kt
// 布局结构参考 Yhchat_MD3 的 LoginScreen：
//   品牌区 → 胶囊分段选择器（邮箱 / Token）→ 表单左右滑动切换
//   → 错误提示条 → 主按钮 → 版本号
// 视觉按 Uno 设计规范落地：深底 #0F172A、极光青 #2FB8C6、
// 卡片 #1E293B、极小圆角 4dp、登录按钮无圆角。
// ============================================================
package com.uno.yhchat.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.ui.theme.UnoBackground
import com.uno.yhchat.ui.theme.UnoError
import com.uno.yhchat.ui.theme.UnoOnPrimary
import com.uno.yhchat.ui.theme.UnoPrimary
import com.uno.yhchat.ui.theme.UnoSurface
import com.uno.yhchat.ui.theme.UnoTextPrimary
import com.uno.yhchat.ui.theme.UnoTextSecondary

/** 圆角统一收敛在这里，方便一处调整全局观感 */
private val UnoRadius = RoundedCornerShape(4.dp)

// 登录方式：0 = 邮箱密码，1 = Token
private val loginTabs = listOf(
    "邮箱登录" to Icons.Default.Email,
    "Token 登录" to Icons.Default.Key
)

/**
 * 登录界面。
 * @param onLoginSuccess 登录成功回调，携带 userId，由导航层跳转并建立 WebSocket
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (userId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 手动构造 ViewModel 工厂，注入全局 TokenDataStore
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
    val clipboard = LocalClipboardManager.current

    // ---- 表单本地状态 ----
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }

    // 登录成功 → 跳转
    LaunchedEffect(state.loginSuccess, state.userId) {
        if (state.loginSuccess) onLoginSuccess(state.userId)
    }

    val isFormValid = when (selectedTab) {
        0 -> email.isNotBlank() && password.isNotBlank()
        else -> tokenInput.isNotBlank()
    }

    val submit: () -> Unit = {
        focusManager.clearFocus()
        when (selectedTab) {
            0 -> viewModel.loginWithEmail(email, password)
            else -> viewModel.loginWithToken(tokenInput)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(UnoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
            // ---------- 品牌区 ----------
            Spacer(Modifier.height(28.dp))
            Text(
                text = "uno",
                color = UnoTextPrimary,
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "// yhchat client",
                color = UnoTextSecondary,
                fontSize = 12.sp,
                letterSpacing = 1.sp
            )

            Spacer(Modifier.height(40.dp))

            Text(
                text = "登录账号",
                color = UnoTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "选择一种方式进入云湖",
                color = UnoTextSecondary,
                fontSize = 13.sp
            )

            Spacer(Modifier.height(20.dp))

            // ---------- 方式切换 ----------
            LoginTabs(
                selected = selectedTab,
                onSelect = {
                    if (it != selectedTab) {
                        selectedTab = it
                        viewModel.clearError()
                    }
                }
            )

            Spacer(Modifier.height(20.dp))

            // ---------- 表单区（左右滑动切换） ----------
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(
                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                        initialOffsetX = { if (forward) it else -it }
                    ) + fadeIn(tween(200))
                    val exit = slideOutHorizontally(
                        animationSpec = tween(200, easing = FastOutSlowInEasing),
                        targetOffsetX = { if (forward) -it else it }
                    ) + fadeOut(tween(160))
                    enter togetherWith exit
                },
                label = "loginForm"
            ) { tab ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (tab) {
                        0 -> EmailForm(
                            email = email,
                            password = password,
                            passwordVisible = passwordVisible,
                            onEmailChange = { email = it; viewModel.clearError() },
                            onPasswordChange = { password = it; viewModel.clearError() },
                            onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            onDone = { if (isFormValid) submit() }
                        )
                        else -> TokenForm(
                            token = tokenInput,
                            onTokenChange = { tokenInput = it; viewModel.clearError() },
                            onPaste = {
                                // 读取系统剪贴板，失败（无内容/无权限）则静默忽略
                                runCatching { clipboard.getText()?.text }.getOrNull()
                                    ?.trim()?.takeIf { it.isNotEmpty() }
                                    ?.let { tokenInput = it; viewModel.clearError() }
                            }
                        )
                    }
                }
            }

            // ---------- 错误提示 ----------
            AnimatedVisibility(
                visible = state.error != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(UnoRadius)
                        .background(UnoError.copy(alpha = 0.10f))
                        .border(1.dp, UnoError.copy(alpha = 0.45f), UnoRadius)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = UnoError,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = state.error.orEmpty(),
                        color = UnoError,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ---------- 提交按钮 ----------
            Button(
                onClick = submit,
                enabled = !state.isLoading && isFormValid,
                shape = RoundedCornerShape(0.dp),   // 规范：登录按钮无圆角
                colors = ButtonDefaults.buttonColors(
                    containerColor = UnoPrimary,
                    contentColor = UnoOnPrimary,
                    disabledContainerColor = UnoPrimary.copy(alpha = 0.30f),
                    disabledContentColor = UnoOnPrimary.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        color = UnoOnPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = if (selectedTab == 0) "登录" else "使用 Token 登录",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // ---------- 版本号：0.0.1-<commit> ----------
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = UnoTextSecondary.copy(alpha = 0.55f),
                fontSize = 11.sp,
                letterSpacing = 0.5.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

// ============================================================
// 分段选择器：胶囊底槽 + 滑块指示器（照搬 MD3 的交互，换成 Uno 的皮）
// ============================================================
@Composable
private fun LoginTabs(selected: Int, onSelect: (Int) -> Unit) {
    Surface(
        color = UnoSurface,
        shape = UnoRadius,
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(modifier = Modifier
            .fillMaxWidth()
            .padding(3.dp)) {
            val spacing = 3.dp
            val tabWidth = (maxWidth - spacing) / loginTabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = (tabWidth + spacing) * selected,
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                label = "tabIndicator"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                // 选中滑块
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(UnoRadius)
                        .background(UnoPrimary)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    loginTabs.forEachIndexed { index, item ->
                        val (label, icon) = item
                        val isSelected = selected == index
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) UnoOnPrimary else UnoTextSecondary,
                            animationSpec = tween(200),
                            label = "tabColor"
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(UnoRadius)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onSelect(index) },
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                color = contentColor,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

// ============================================================
// 邮箱 + 密码表单
// ============================================================
@Composable
private fun EmailForm(
    email: String,
    password: String,
    passwordVisible: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisible: () -> Unit,
    onNext: () -> Unit,
    onDone: () -> Unit
) {
    UnoField(
        value = email,
        onValueChange = onEmailChange,
        label = "邮箱",
        placeholder = "you@example.com",
        leadingIcon = Icons.Default.Email,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        ),
        keyboardActions = KeyboardActions(onNext = { onNext() }),
        trailing = {
            if (email.isNotEmpty()) {
                IconButton(onClick = { onEmailChange("") }) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = "清除",
                        tint = UnoTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    )

    UnoField(
        value = password,
        onValueChange = onPasswordChange,
        label = "密码",
        placeholder = "输入密码",
        leadingIcon = Icons.Default.Lock,
        visualTransformation = if (passwordVisible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailing = {
            IconButton(onClick = onTogglePasswordVisible) {
                Icon(
                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff
                    else Icons.Default.Visibility,
                    contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                    tint = UnoTextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    )
}

// ============================================================
// Token 表单：多行输入 + 一键粘贴
// ============================================================
@Composable
private fun TokenForm(
    token: String,
    onTokenChange: (String) -> Unit,
    onPaste: () -> Unit
) {
    UnoField(
        value = token,
        onValueChange = onTokenChange,
        label = "Token",
        placeholder = "粘贴你的登录 Token",
        leadingIcon = Icons.Default.Key,
        singleLine = false,
        minLines = 3,
        maxLines = 5,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPaste) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = "粘贴",
                        tint = UnoTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                if (token.isNotEmpty()) {
                    IconButton(onClick = { onTokenChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "清除",
                            tint = UnoTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    )
    Text(
        text = "Token 可在已登录的旧设备或授权工具中提取，无需密码即可进入账号",
        color = UnoTextSecondary.copy(alpha = 0.8f),
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 2.dp)
    )
}

// ============================================================
// 统一输入框：背景 #1E293B、4dp 圆角、聚焦时极光青描边
// ============================================================
@Composable
private fun UnoField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailing: @Composable (() -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 5,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, fontSize = 12.sp) },
        placeholder = {
            Text(placeholder, fontSize = 14.sp, color = UnoTextSecondary.copy(alpha = 0.55f))
        },
        leadingIcon = if (leadingIcon != null) {
            {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = UnoTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        } else null,
        trailingIcon = trailing,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = UnoRadius,
        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, color = UnoTextPrimary),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = UnoSurface,
            unfocusedContainerColor = UnoSurface,
            focusedTextColor = UnoTextPrimary,
            unfocusedTextColor = UnoTextPrimary,
            cursorColor = UnoPrimary,
            focusedBorderColor = UnoPrimary,
            unfocusedBorderColor = Color.Transparent,
            focusedLabelColor = UnoPrimary,
            unfocusedLabelColor = UnoTextSecondary
        ),
        modifier = modifier.fillMaxWidth()
    )
}
