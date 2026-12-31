// ============================================================
// Uno — FingerprintUnlockScreen.kt
// 指纹解锁锁定屏：进入时用 BiometricPrompt 验证，成功回调进入 App。
// 验证失败/取消停留在锁定页，可点按钮重新验证；设备不支持时给出提示。
// ============================================================
package com.uno.yhchat.ui.common

import android.app.Activity
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.DisposableEffect
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.uno.yhchat.data.local.NfcCard
import java.util.concurrent.atomic.AtomicBoolean

/** 检测设备是否具备可用的生物识别（强安全级别） */
fun canUseBiometric(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

/**
 * 指纹解锁锁定屏。
 * @param onUnlocked 验证成功
 * @param onFallback 用户点「用其他方式」时的回调（可留空，表示只重试）
 */
@Composable
fun FingerprintUnlockScreen(
    onUnlocked: () -> Unit,
    onFallback: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var message by remember { mutableStateOf("触摸指纹传感器以解锁") }
    var showPrompt by remember { mutableStateOf(true) }

    BackHandler { onFallback() }

    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("指纹解锁")
            .setSubtitle("验证指纹以进入 Uno")
            .setNegativeButtonText("取消")
            .build()
    }

    val biometricPrompt = remember {
        val fragmentActivity = activity ?: error("指纹解锁需要 FragmentActivity 上下文")
        BiometricPrompt(
            fragmentActivity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> message = "已取消验证，点下方按钮重试"
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> message = "尝试次数过多，请稍后再试"
                        else -> message = errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    message = "指纹不匹配，请重试"
                }
            }
        )
    }

    LaunchedEffect(showPrompt) {
        if (showPrompt && activity != null) {
            runCatching { biometricPrompt.authenticate(promptInfo) }
                .onFailure { message = "无法启动指纹验证" }
            showPrompt = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Surface(
                color = colors.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(96.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Uno 已锁定",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            Button(onClick = { showPrompt = true }) {
                Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("使用指纹解锁")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onFallback) {
                Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("退出应用")
            }
        }
    }
}

/**
 * Uno 锁定屏：支持指纹解锁与 NFC 卡片解锁（可单独或同时启用）。
 * NFC 使用 Reader Mode 读取标签 UID，匹配已登记卡片后自动解锁；
 * 任一方式验证成功即回调 [onUnlocked]。
 */
@Composable
fun UnoUnlockScreen(
    fingerprintEnabled: Boolean,
    nfcEnabled: Boolean,
    registeredCards: List<NfcCard>,
    successSoundUri: String? = null,
    onUnlocked: () -> Unit,
    onFallback: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val activity = context as? Activity
    val fragmentActivity = context as? FragmentActivity

    val initialMessage = when {
        fingerprintEnabled && nfcEnabled -> "验证指纹，或将已登记的卡片贴近手机背面"
        fingerprintEnabled -> "触摸指纹传感器以解锁"
        else -> "将已登记的卡片贴近手机背面"
    }
    var message by remember { mutableStateOf(initialMessage) }
    var showPrompt by remember { mutableStateOf(fingerprintEnabled) }
    val unlockedOnce = remember { AtomicBoolean(false) }

    BackHandler { onFallback() }

    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("指纹解锁")
            .setSubtitle("验证指纹以进入 Uno")
            .setNegativeButtonText("取消")
            .build()
    }

    val biometricPrompt = remember(fragmentActivity) {
        val fa = fragmentActivity ?: return@remember null
        BiometricPrompt(
            fa,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (unlockedOnce.compareAndSet(false, true)) {
                        message = "验证成功，正在进入 Uno…"
                        onUnlocked()
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON -> message =
                            if (nfcEnabled) "已取消指纹验证，也可贴卡解锁" else "已取消验证，点下方按钮重试"
                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> message = "尝试次数过多，请稍后再试"
                        else -> message = errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    message = "指纹不匹配，请重试"
                }
            }
        )
    }

    LaunchedEffect(showPrompt, fingerprintEnabled) {
        if (showPrompt && fingerprintEnabled && biometricPrompt != null && fragmentActivity != null) {
            runCatching { biometricPrompt.authenticate(promptInfo) }
                .onFailure { message = "无法启动指纹验证" }
            showPrompt = false
        }
    }

    DisposableEffect(activity, nfcEnabled, registeredCards, successSoundUri) {
        if (activity == null || !nfcEnabled || registeredCards.isEmpty()) {
            onDispose { }
        } else {
            val stop = listenNfcCards(
                activity = activity,
                onCard = { card ->
                    if (unlockedOnce.get()) return@listenNfcCards
                    val matched = registeredCards.firstOrNull {
                        it.uid.equals(card.uid, ignoreCase = true)
                    }
                    if (matched != null && unlockedOnce.compareAndSet(false, true)) {
                        playNfcSuccessSound(context, successSoundUri)
                        message = "已识别「${matched.name}」，正在解锁…"
                        onUnlocked()
                    } else if (matched == null) {
                        message = "未登记的卡片：${card.uid.take(12)}…"
                    }
                },
                onError = { message = it }
            )
            onDispose { stop() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp)
        ) {
            Surface(
                color = colors.primaryContainer,
                shape = CircleShape,
                modifier = Modifier.size(96.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (fingerprintEnabled) Icons.Default.Fingerprint else Icons.Default.Nfc,
                        contentDescription = null,
                        tint = colors.onPrimaryContainer,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Uno 已锁定",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurface
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (fingerprintEnabled) {
                Spacer(Modifier.height(32.dp))
                Button(onClick = { showPrompt = true }) {
                    Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text("使用指纹解锁")
                }
                Spacer(Modifier.height(12.dp))
            } else {
                Spacer(Modifier.height(48.dp))
            }
            OutlinedButton(onClick = onFallback) {
                Icon(Icons.Default.Lock, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text("退出应用")
            }
        }
    }
}
