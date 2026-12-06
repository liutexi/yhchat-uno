// ============================================================
// Uno — ChatScreen.kt
// 聊天界面：
//  - 顶部 TopAppBar
//  - LazyColumn 消息列表：接收方气泡 #1E293B 靠左，发送方气泡 #2FB8C6 黑字靠右
//  - 气泡统一 4dp 小圆角
//  - 底部多行输入框 + 发送按钮，发送后追加到底部并自动滚动
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uno.yhchat.BuildConfig
import com.uno.yhchat.data.model.ChatMessage
import com.uno.yhchat.ui.components.SendButton
import com.uno.yhchat.ui.theme.UnoBackground
import com.uno.yhchat.ui.theme.UnoOnPrimary
import com.uno.yhchat.ui.theme.UnoPrimary
import com.uno.yhchat.ui.theme.UnoSurface
import com.uno.yhchat.ui.theme.UnoTextPrimary
import com.uno.yhchat.ui.theme.UnoTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(modifier: Modifier = Modifier) {
    val viewModel: ChatViewModel = viewModel()
    val messages by viewModel.messages.collectAsState()
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }

    // 消息数量变化时自动滚动到底部
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = UnoBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(text = viewModel.conversationTitle, fontSize = 16.sp)
                        Text(
                            text = BuildConfig.APP_SUBTITLE,
                            fontSize = 11.sp,
                            color = UnoTextSecondary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = UnoBackground,
                    titleContentColor = UnoTextPrimary
                )
            )
        },
        bottomBar = {
            // ---- 底部输入栏：多行输入框 + 发送按钮 ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(UnoSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                TextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("输入消息…", color = UnoTextSecondary) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp, max = 120.dp),   // 多行：高度自适应
                    maxLines = 5,
                    shape = RoundedCornerShape(4.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = UnoBackground,
                        unfocusedContainerColor = UnoBackground,
                        focusedTextColor = UnoTextPrimary,
                        unfocusedTextColor = UnoTextPrimary,
                        cursorColor = UnoPrimary,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    )
                )
                Spacer(Modifier.width(6.dp))
                SendButton(
                    enabled = inputText.isNotBlank(),
                    onClick = {
                        viewModel.sendMessage(inputText)
                        inputText = ""
                    }
                )
            }
        }
    ) { innerPadding ->
        // ---- 消息列表 ----
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(messages, key = { it.msgId }) { message ->
                MessageBubble(message = message)
            }
            // 底部留白，避免最后一条被输入栏遮挡
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

/** 单条消息气泡：接收靠左 #1E293B，发送靠右 #2FB8C6 黑字，统一 4dp 圆角 */
@Composable
private fun MessageBubble(message: ChatMessage) {
    val isOutgoing = message.isOutgoing
    val bubbleColor = if (isOutgoing) UnoPrimary else UnoSurface
    val textColor = if (isOutgoing) UnoOnPrimary else UnoTextPrimary

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isOutgoing) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier.widthIn(max = 280.dp),
            horizontalAlignment = if (isOutgoing) Alignment.End else Alignment.Start
        ) {
            // 发送者昵称（次要文字）
            Text(
                text = message.sender.name.ifEmpty { "未知用户" },
                color = UnoTextSecondary,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .background(color = bubbleColor, shape = RoundedCornerShape(4.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(text = message.content.text, color = textColor, fontSize = 14.sp)
            }
        }
    }
}
