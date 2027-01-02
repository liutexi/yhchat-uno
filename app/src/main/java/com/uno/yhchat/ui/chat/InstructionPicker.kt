// ============================================================
// Uno — InstructionPicker.kt
// 群聊 / 机器人私聊的内联指令选择面板（嵌在输入栏上方展开，透出聊天背景）。
// · 顶部按机器人分组（只有一个来源时隐藏 Tab）与搜索框
// · 列表项展示 /指令名、描述、类型徽章（直发 / 自定义输入）与权限徽章
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.uno.yhchat.data.model.INSTRUCTION_TYPE_CUSTOM_INPUT
import com.uno.yhchat.data.model.INSTRUCTION_TYPE_DIRECT
import com.uno.yhchat.data.model.UnoInstruction
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import dev.chrisbanes.haze.HazeState

/** 面板内容状态：切换时 fadeThrough 过渡，与群成员页/设置页一致 */
private enum class InstructionPanelState { Loading, Error, Empty, List }

@Composable
fun InstructionPicker(
    instructions: List<UnoInstruction>,
    isLoading: Boolean,
    error: String?,
    onInstructionClick: (UnoInstruction) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    liquidBackdrop: Backdrop? = null,
    hazeState: HazeState? = null,
    liquidGlassEnabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionConfig.current
    var keyword by remember { mutableStateOf("") }
    var selectedBot by remember { mutableStateOf<String?>(null) }

    val filtered = remember(instructions, keyword, selectedBot) {
        val q = keyword.trim()
        instructions.filter { item ->
            (selectedBot == null || item.botName.ifBlank { "通用指令" } == selectedBot) &&
                (q.isEmpty() ||
                    item.name.contains(q, true) ||
                    item.desc.contains(q, true) ||
                    item.botName.contains(q, true))
        }
    }
    val botNames = remember(instructions) {
        instructions.map { it.botName.ifBlank { "通用指令" } }.distinct()
    }
    val activeBot = if (botNames.contains(selectedBot)) selectedBot else null
    val panelShape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(286.dp)
            .then(
                if (hazeState != null) {
                    Modifier.glassControl(
                        shape = panelShape,
                        liquidBackdrop = liquidBackdrop,
                        hazeState = hazeState,
                        useGlassBar = liquidGlassEnabled,
                        isInteractive = false
                    )
                } else {
                    Modifier.background(colors.surfaceContainerHigh.copy(alpha = 0.94f))
                }
            )
            .clip(panelShape)
    ) {
        // 标题栏 + 搜索
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "指令",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.width(12.dp))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(colors.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                BasicTextField(
                    value = keyword,
                    onValueChange = { keyword = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 13.sp,
                        color = colors.onSurface
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (keyword.isEmpty()) {
                                Text(
                                    text = "搜索指令",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = colors.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            inner()
                        }
                    }
                )
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onDismiss, contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("收起", style = MaterialTheme.typography.labelMedium)
            }
        }

        // 机器人分组 Tab（仅多个来源时显示）
        if (botNames.size > 1) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    BotTab(
                        text = "全部",
                        selected = activeBot == null,
                        onClick = { selectedBot = null }
                    )
                }
                items(botNames) { name ->
                    BotTab(
                        text = name,
                        selected = activeBot == name,
                        onClick = { selectedBot = name }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // 内容区：加载 / 错误 / 空态 / 列表切换时 fadeThrough 过渡
        val panelState = when {
            isLoading -> InstructionPanelState.Loading
            error != null && instructions.isEmpty() -> InstructionPanelState.Error
            filtered.isEmpty() -> InstructionPanelState.Empty
            else -> InstructionPanelState.List
        }
        AnimatedContent(
            targetState = panelState,
            transitionSpec = {
                Motion.fadeThroughIn(motion) togetherWith Motion.fadeThroughOut(motion)
            },
            label = "instruction-state"
        ) { target ->
            when (target) {
                InstructionPanelState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                }

                InstructionPanelState.Error -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.error
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRetry) {
                        Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("重试")
                    }
                }

                InstructionPanelState.Empty -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (instructions.isEmpty()) "暂无可用指令" else "没有匹配的指令",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                InstructionPanelState.List -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { "${it.id}:${it.botId}" }) { item ->
                        InstructionRow(
                            instruction = item,
                            onClick = { onInstructionClick(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BotTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalMotionConfig.current
    // 选中/未选中颜色平滑过渡，与全局动效强度联动
    val container by animateColorAsState(
        targetValue = if (selected) colors.primaryContainer else colors.surfaceContainerHigh.copy(alpha = 0.6f),
        animationSpec = Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate),
        label = "botTabContainer"
    )
    val content by animateColorAsState(
        targetValue = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        animationSpec = Motion.tweenSpec(180, motion, Motion.EmphasizedDecelerate),
        label = "botTabContent"
    )
    Box(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1
        )
    }
}

@Composable
private fun InstructionRow(instruction: UnoInstruction, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val disabled = instruction.auth == 1
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerHigh.copy(alpha = 0.45f))
            .clickable(enabled = !disabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "/${instruction.name}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = if (disabled) colors.onSurfaceVariant.copy(alpha = 0.5f) else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            if (instruction.isDirect) {
                TypeBadge(text = "直发", color = colors.primaryContainer, content = colors.onPrimaryContainer)
            } else if (instruction.isCustomInput) {
                TypeBadge(text = "自定义输入", color = colors.tertiaryContainer, content = colors.onTertiaryContainer)
            }
            val authText = when (instruction.auth) {
                1 -> "禁用"
                2 -> "群主"
                3 -> "管理员"
                else -> null
            }
            if (authText != null) {
                Spacer(Modifier.width(4.dp))
                TypeBadge(
                    text = authText,
                    color = colors.secondaryContainer,
                    content = colors.onSecondaryContainer
                )
            }
        }
        if (instruction.desc.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = instruction.desc,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (instruction.botName.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = "来自 ${instruction.botName}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TypeBadge(text: String, color: androidx.compose.ui.graphics.Color, content: androidx.compose.ui.graphics.Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1
        )
    }
}
