// ============================================================
// Uno — HomeScreen.kt
// 登录后的主界面：目前只有空状态，不展示任何假数据。
// 会话列表、消息收发将在接入云湖 WebSocket 后替换这里的内容。
// ============================================================
package com.uno.yhchat.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uno.yhchat.BuildConfig

/**
 * 主界面占位。
 * @param userId 登录后拿到的用户 ID，仅用于确认已登录状态
 */
@Composable
fun HomeScreen(
    userId: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography

    Column(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Uno",
                    style = typography.titleLarge,
                    color = colors.onBackground
                )
                Text(
                    text = "for Yhchat",
                    style = typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(
                color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer,
                shape = MaterialTheme.shapes.extraSmall
            ) {
                Text(
                    text = "已登录",
                    style = typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        HorizontalDivider(color = colors.outlineVariant)
        Spacer(Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "还没有会话",
                style = typography.headlineSmall,
                color = colors.onBackground
            )
            Text(
                text = "客户端骨架已就绪，会话列表与消息收发会在后续版本接入。",
                style = typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "版本 ${BuildConfig.VERSION_NAME} · 账号 ${userId.take(12)}",
            style = typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp)
        )
    }
}
