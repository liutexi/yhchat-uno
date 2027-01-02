// ============================================================
// Uno — RegisterScreen.kt
// 手机号验证码注册页（MD3e 风格，与登录页保持同一视觉语言）：
//   Logo → 欢迎语 → 手机号 / 图文验证码 / 短信验证码 / 密码 → 错误条 → 注册按钮
// ============================================================
package com.uno.yhchat.ui.login

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import com.uno.yhchat.UnoApplication
import com.uno.yhchat.ui.common.AppLoadingIndicator
import com.uno.yhchat.ui.common.BrandLogo
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.UnoTextField
import com.uno.yhchat.ui.common.squircleShape
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import com.uno.yhchat.ui.theme.globalPageBackgroundModifier

/**
 * 注册界面。
 * @param onRegisterSuccess 注册并自动登录成功回调，携带 userId
 * @param onBackToLogin 返回登录页
 */
@Composable
fun RegisterScreen(
    onRegisterSuccess: (userId: String) -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val factory = remember {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RegisterViewModel(UnoApplication.instance.tokenDataStore) as T
            }
        }
    }
    val viewModel: RegisterViewModel = viewModel(factory = factory)
    val state by viewModel.uiState.collectAsState()

    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current

    var mobile by remember { mutableStateOf("") }
    var captchaCode by remember { mutableStateOf("") }
    var smsCode by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(state.registerSuccess, state.userId) {
        if (state.registerSuccess) onRegisterSuccess(state.userId)
    }

    val validPhone = PHONE_REGEX.matches(mobile.trim())
    // 图形验证码未填时也允许点击，交给 ViewModel 给出明确提示，避免按钮灰着无从下手
    val canSendSms = validPhone &&
            !state.sendingSms && state.smsCooldown == 0 && !state.isLoading
    val canRegister = validPhone && smsCode.length >= 4 && password.length >= 6 &&
            password == confirmPassword && !state.isLoading

    val captchaBitmap = remember(state.captchaB64) {
        decodeCaptchaBitmap(state.captchaB64)
    }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // ---------- 顶栏 ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBackToLogin) {
                    Text("返回登录", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.weight(1f))
                BrandLogo(size = 40.dp)
            }

            Spacer(Modifier.height(20.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                MochiBlurRevealText(
                    text = "注册账号",
                    visible = true,
                    unit = MochiBlurRevealUnit.Character,
                    staggerMillis = 45,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onBackground
                )
                Spacer(Modifier.height(4.dp))
                MochiBlurRevealText(
                    text = "使用手机号验证，创建你的云湖账号",
                    visible = true,
                    unit = MochiBlurRevealUnit.Word,
                    staggerMillis = 40,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(28.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 手机号
                UnoTextField(
                    value = mobile,
                    onValueChange = {
                        mobile = it
                        viewModel.clearError()
                    },
                    placeholder = "11 位手机号",
                    leadingIcon = Icons.Default.Phone,
                    trailingIcon = {
                        if (mobile.isNotEmpty()) {
                            IconButton(onClick = { mobile = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "清除")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )

                // 图文验证码 + 可点击刷新的图片
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UnoTextField(
                        value = captchaCode,
                        onValueChange = {
                            captchaCode = it
                            viewModel.clearError()
                        },
                        placeholder = "图形验证码",
                        leadingIcon = Icons.Default.Cached,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    // 固定尺寸，避免未指定宽度时 Image(fillMaxSize) 撑满整行把左侧输入框挤没
                    Surface(
                        shape = squircleShape(12.dp),
                        color = colors.surfaceContainerLow,
                        modifier = Modifier
                            .width(112.dp)
                            .height(56.dp)
                            .clip(squircleShape(12.dp))
                            .clickable {
                                captchaCode = ""
                                viewModel.loadCaptcha(clearError = true)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (captchaBitmap != null) {
                                androidx.compose.foundation.Image(
                                    bitmap = captchaBitmap,
                                    contentDescription = "点击刷新图形验证码",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                )
                            } else {
                                Icon(
                                    Icons.Default.Cached,
                                    contentDescription = "点击刷新图形验证码",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "看不清？点击右侧图片刷新",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )

                // 短信验证码
                UnoTextField(
                    value = smsCode,
                    onValueChange = {
                        smsCode = it
                        viewModel.clearError()
                    },
                    placeholder = "短信验证码",
                    leadingIcon = Icons.Default.Email,
                    trailingIcon = {
                        TextButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.sendSmsCode(mobile, captchaCode)
                                captchaCode = ""
                            },
                            enabled = canSendSms
                        ) {
                            MochiBlurText(
                                text = when {
                                    state.sendingSms -> "发送中…"
                                    state.smsCooldown > 0 -> "${state.smsCooldown}s 后重发"
                                    state.smsSent -> "重新获取"
                                    else -> "获取验证码"
                                },
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )

                // 密码
                UnoTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        viewModel.clearError()
                    },
                    placeholder = "设置密码（至少 6 位）",
                    leadingIcon = Icons.Default.Lock,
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
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { focusManager.moveFocus(FocusDirection.Down) }
                    )
                )

                // 确认密码
                UnoTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        viewModel.clearError()
                    },
                    placeholder = "再次输入密码",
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
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canRegister) {
                                focusManager.clearFocus()
                                viewModel.register(mobile, smsCode, password)
                            }
                        }
                    )
                )

                MochiBlurVisibility(visible = confirmPassword.isNotEmpty() && confirmPassword != password) {
                    Text(
                        text = "两次输入的密码不一致",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                // ---------- 错误条 ----------
                AnimatedVisibility(
                    visible = !state.error.isNullOrBlank(),
                    enter = fadeIn(tween(Motion.duration(160, motionConfig), easing = Motion.EmphasizedDecelerate)) +
                            expandVertically(tween(Motion.duration(200, motionConfig), easing = Motion.EmphasizedDecelerate)),
                    exit = fadeOut(tween(Motion.duration(90, motionConfig), easing = Motion.EmphasizedAccelerate)) +
                            shrinkVertically(tween(Motion.duration(120, motionConfig), easing = Motion.EmphasizedAccelerate))
                ) {
                    Surface(
                        color = colors.errorContainer.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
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

                Spacer(Modifier.height(4.dp))

                // ---------- 注册按钮 ----------
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        viewModel.register(mobile, smsCode, password)
                    },
                    enabled = canRegister,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = squircleShape(14.dp)
                ) {
                    if (state.isLoading) {
                        AppLoadingIndicator(
                            color = colors.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    MochiBlurText(
                        text = if (state.isLoading) "注册中…" else "注 册",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                }

                Text(
                    text = "填写图形验证码后点击「获取验证码」；注册即表示同意云湖服务协议",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                )
            }

            Spacer(Modifier.weight(1f, fill = false))
            Spacer(Modifier.height(24.dp))
        }
    }
}

private val PHONE_REGEX = Regex("^1[3-9]\\d{9}$")

/** 解析服务端返回的 data:image/png;base64,... 图形验证码 */
private fun decodeCaptchaBitmap(b64s: String) = runCatching {
    val raw = b64s.substringAfter("base64,", b64s)
    val bytes = Base64.decode(raw, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()
