// ============================================================
// Uno — LoginScreen.kt
// 登录页版式（邮箱 / Token 两种方式）：
//   logo → 欢迎语 → 胶囊分段器（滑块指示）→ 表单横向切换 → 错误条 → 登录按钮
// 配色沿用 Uno 的 Material 3 Expressive 紫色深色主题，不引入第三方组件库。
// ============================================================
package com.uno.yhchat.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import com.uno.yhchat.ui.common.AppLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.BrandLogo
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurText
import com.uno.yhchat.ui.theme.globalPageBackgroundModifier

/**
 * 登录界面。
 * @param onLoginSuccess 登录成功回调，携带 userId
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

    // 登录 / 注册切换（同层体验，不改动外层导航状态机）
    var showRegister by remember { mutableStateOf(false) }
    if (showRegister) {
        RegisterScreen(
            onRegisterSuccess = onLoginSuccess,
            onBackToLogin = { showRegister = false },
            modifier = modifier
        )
        return
    }

    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current

    // 0 = 邮箱，1 = Token
    var selectedTab by remember { mutableIntStateOf(0) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var tokenInput by remember { mutableStateOf("") }

    LaunchedEffect(state.loginSuccess, state.userId) {
        if (state.loginSuccess) onLoginSuccess(state.userId)
    }

    val isFormValid = when (selectedTab) {
        0 -> email.isNotBlank() && password.isNotBlank()
        else -> tokenInput.isNotBlank()
    }

    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .then(globalPageBackgroundModifier())
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // ---------- 品牌与欢迎语 ----------
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                BrandLogo(size = 56.dp)

                Spacer(modifier = Modifier.height(16.dp))

                MochiBlurRevealText(
                    text = "欢迎登录",
                    visible = true,
                    unit = MochiBlurRevealUnit.Character,
                    staggerMillis = 45,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onBackground
                )

                Spacer(modifier = Modifier.height(4.dp))

                MochiBlurRevealText(
                    text = "选择适合你的方式登录云湖账号",
                    visible = true,
                    unit = MochiBlurRevealUnit.Word,
                    staggerMillis = 40,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ---------- 胶囊分段器 ----------
            val loginTabs = listOf("邮箱登录", "Token")
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    val tabSpacing = 4.dp
                    val tabWidth = (maxWidth - tabSpacing * (loginTabs.size - 1)) / loginTabs.size
                    val indicatorOffset by animateDpAsState(
                        targetValue = (tabWidth + tabSpacing) * selectedTab,
                        animationSpec = tween(durationMillis = Motion.duration(220, motionConfig), easing = Motion.EmphasizedDecelerate),
                        label = "loginTabIndicator"
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.matchParentSize()) {
                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .width(tabWidth)
                                    .fillMaxHeight()
                                    .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp), clip = false)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surface)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(tabSpacing)
                        ) {
                            loginTabs.forEachIndexed { index, label ->
                                val isSelected = selectedTab == index
                                val contentColor by animateColorAsState(
                                    targetValue = if (isSelected) colors.primary else colors.onSurfaceVariant,
                                    animationSpec = tween(durationMillis = Motion.duration(160, motionConfig)),
                                    label = "loginTabColor"
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            selectedTab = index
                                            viewModel.clearError()
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (index == 0) Icons.Default.Email else Icons.Default.Lock,
                                            contentDescription = null,
                                            tint = contentColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ---------- 表单 ----------
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    // 邮箱 / Token 是同一层的两种填法，只换内容不给方向感
                    transitionSpec = {
                        Motion.fadeThroughIn(motionConfig) togetherWith Motion.fadeThroughOut(motionConfig)
                    },
                    label = "LoginFormTransition"
                ) { targetTab ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (targetTab == 0) {
                            OutlinedTextField(
                                value = email,
                                onValueChange = {
                                    email = it
                                    viewModel.clearError()
                                },
                                label = { Text("邮箱地址") },
                                placeholder = { Text("请输入你的邮箱") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    if (email.isNotEmpty()) {
                                        IconButton(onClick = { email = "" }) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "清除"
                                            )
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = {
                                    password = it
                                    viewModel.clearError()
                                },
                                label = { Text("登录密码") },
                                placeholder = { Text("请输入密码") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant
                                    )
                                },
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    TextButton(onClick = { passwordVisible = !passwordVisible }) {
                                        MochiBlurText(
                                            text = if (passwordVisible) "隐藏" else "显示",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isFormValid && !state.isLoading) {
                                            focusManager.clearFocus()
                                            viewModel.loginWithEmail(email.trim(), password)
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        } else {
                            OutlinedTextField(
                                value = tokenInput,
                                onValueChange = {
                                    tokenInput = it
                                    viewModel.clearError()
                                },
                                label = { Text("账号 Token") },
                                placeholder = { Text("粘贴已有的用户 Token 凭证…") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = colors.onSurfaceVariant
                                    )
                                },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (tokenInput.isEmpty()) {
                                            TextButton(onClick = {
                                                val clip = clipboardManager.getText()?.text
                                                if (!clip.isNullOrBlank()) {
                                                    tokenInput = clip.trim()
                                                    viewModel.clearError()
                                                }
                                            }) {
                                                Text("粘贴", style = MaterialTheme.typography.labelMedium)
                                            }
                                        } else {
                                            IconButton(onClick = { tokenInput = "" }) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = "清除"
                                                )
                                            }
                                        }
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (isFormValid && !state.isLoading) {
                                            focusManager.clearFocus()
                                            viewModel.loginWithToken(tokenInput.trim())
                                        }
                                    }
                                ),
                                shape = RoundedCornerShape(10.dp),
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Text(
                                text = "可通过粘贴旧设备或授权提取的 Token 快速登入账号",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }

                // ---------- 错误条 ----------
                AnimatedVisibility(
                    visible = !state.error.isNullOrBlank(),
                    // 展开/收起带明确时长，默认的 300ms 无缓动会显得"弹"一下
                    enter = fadeIn(tween(Motion.duration(160, motionConfig), easing = Motion.EmphasizedDecelerate)) +
                            expandVertically(tween(Motion.duration(200, motionConfig), easing = Motion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(Motion.duration(90, motionConfig), easing = Motion.EmphasizedAccelerate)) +
                            shrinkVertically(tween(Motion.duration(120, motionConfig), easing = Motion.EmphasizedAccelerate))
                ) {
                    Surface(
                        color = colors.errorContainer.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = state.error.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ---------- 登录按钮 ----------
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        if (selectedTab == 0) {
                            viewModel.loginWithEmail(email.trim(), password)
                        } else {
                            viewModel.loginWithToken(tokenInput.trim())
                        }
                    },
                    enabled = !state.isLoading && isFormValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (state.isLoading) {
                        AppLoadingIndicator(
                            color = colors.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    MochiBlurText(
                        text = if (state.isLoading) "登录中…" else "登 录",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "还没有账号？",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                    TextButton(onClick = { showRegister = true }) {
                        Text(
                            text = "立即注册",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))
            Spacer(modifier = Modifier.height(36.dp))

            Text(
                text = "Uno for Yhchat · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
