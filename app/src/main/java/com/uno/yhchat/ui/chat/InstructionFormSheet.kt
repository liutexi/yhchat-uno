// ============================================================
// Uno — InstructionFormSheet.kt
// 自定义输入指令（type=5）表单弹窗：
// · 解析指令下发的 form JSON，渲染 input / textarea / radio / select / checkbox / switch
// · 提交时按官方协议构建 formJson + instruction_id 发送（content_type=5）
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.uno.yhchat.data.model.UnoInstruction
import com.uno.yhchat.ui.common.LocalMotionConfig
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.squircleShape
import kotlinx.coroutines.delay

@Composable
fun InstructionFormSheet(
    visible: Boolean,
    instruction: UnoInstruction?,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    // 进场/退场与 Mochi 弹层一致：缩放 + 淡入淡出；退场播完再卸载 Dialog，不闪退
    val motionConfig = LocalMotionConfig.current
    var dialogShown by remember { mutableStateOf(false) }
    val lastInstruction = remember { mutableStateOf(instruction) }
    LaunchedEffect(instruction) { if (instruction != null) lastInstruction.value = instruction }
    LaunchedEffect(visible) {
        if (visible) {
            dialogShown = true
        } else {
            delay(Motion.duration(220, motionConfig).toLong())
            dialogShown = false
        }
    }
    val current = lastInstruction.value
    if (!dialogShown || current == null) return

    val colors = MaterialTheme.colorScheme
    val fields = remember(current) {
        val parsed = parseInstructionForm(current.form)
        if (parsed.isNotEmpty()) {
            parsed
        } else {
            // 无表单配置但有默认/提示文字时，退化为单个文本输入项
            listOf(
                InstructionFormFieldDef(
                    id = "input",
                    type = "input",
                    label = current.name,
                    placeholder = current.hintText.ifBlank { "请输入${current.name}内容" },
                    defaultValue = current.defaultText
                )
            )
        }
    }
    val values = remember(fields) {
        mutableStateMapOf<String, InstructionFormFieldValue>().apply {
            fields.forEach { field ->
                val initial = field.defaultValue
                put(
                    field.id,
                    InstructionFormFieldValue(
                        id = field.id,
                        type = field.type,
                        label = field.label.ifBlank { field.id },
                        value = if (field.type == "switch") {
                            if (initial == "1" || initial.equals("true", true)) "true" else "false"
                        } else initial,
                        selectIndex = 0,
                        selectValue = field.options.firstOrNull().orEmpty()
                    )
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(Motion.tweenSpec(200, motionConfig, Motion.EmphasizedDecelerate)) +
                scaleIn(Motion.tweenSpec(220, motionConfig, Motion.EmphasizedDecelerate), initialScale = 0.9f),
            exit = fadeOut(Motion.tweenSpec(160, motionConfig, Motion.EmphasizedAccelerate)) +
                scaleOut(Motion.tweenSpec(180, motionConfig, Motion.EmphasizedAccelerate), targetScale = 0.92f)
        ) {
            Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .heightIn(max = 560.dp),
            shape = squircleShape(28.dp),
            color = colors.surfaceContainerHigh,
            shadowElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "/${current.name}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (current.hintText.isNotBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = current.hintText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "关闭")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    fields.forEach { field ->
                        val current = values[field.id]
                        FormField(
                            field = field,
                            value = current,
                            onValueChange = { updated -> values[field.id] = updated }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val list = fields.mapNotNull { values[it.id] }
                            val json = buildInstructionFormJson(list)
                            val summary = list.joinToString(" · ") { v ->
                                val shown = when (v.type) {
                                    "radio", "select" -> v.selectValue
                                    "switch" -> if (v.value == "true") "开启" else "关闭"
                                    else -> v.value
                                }
                                "${v.label}: $shown"
                            }.takeIf { it.isNotBlank() } ?: "/${current.name}"
                            onSubmit(json, summary)
                        }
                    ) { Text("发送") }
                }
            }
        }
    }
    }
}

@Composable
private fun FormField(
    field: InstructionFormFieldDef,
    value: InstructionFormFieldValue?,
    onValueChange: (InstructionFormFieldValue) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motionConfig = LocalMotionConfig.current
    val label = field.label.ifBlank { field.id }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        when (field.type) {
            "textarea" -> {
                var text by remember(field.id) { mutableStateOf(value?.value.orEmpty()) }
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onValueChange(value?.copy(value = it) ?: InstructionFormFieldValue(field.id, field.type, label, it))
                    },
                    minLines = 3,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerLowest.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty() && field.placeholder.isNotBlank()) {
                                Text(field.placeholder, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                            }
                            inner()
                        }
                    }
                )
            }

            "switch" -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (value?.value == "true") "已开启" else "已关闭",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = value?.value == "true",
                        onCheckedChange = { checked ->
                            onValueChange(
                                value?.copy(value = checked.toString())
                                    ?: InstructionFormFieldValue(field.id, field.type, label, checked.toString())
                            )
                        }
                    )
                }
            }

            "radio", "select", "checkbox" -> {
                val single = field.type != "checkbox"
                val selectedText = value?.selectValue.orEmpty()
                val selectedIndex = value?.selectIndex ?: 0
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    field.options.forEachIndexed { index, option ->
                        val selected = if (single) selectedIndex == index && selectedText == option
                        else value?.value.orEmpty().split("#").contains(option)
                        // 选中态平滑过渡：容器色与圆点色/缩放都用统一动效时长
                        val optionContainer by animateColorAsState(
                            targetValue = if (selected) colors.primaryContainer.copy(alpha = 0.7f)
                            else colors.surfaceContainerLowest.copy(alpha = 0.5f),
                            animationSpec = Motion.tweenSpec(180, motionConfig, Motion.EmphasizedDecelerate),
                            label = "optionContainer"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = if (selected) colors.primary else colors.outlineVariant,
                            animationSpec = Motion.tweenSpec(180, motionConfig, Motion.EmphasizedDecelerate),
                            label = "optionDot"
                        )
                        val dotScale by animateFloatAsState(
                            targetValue = if (selected) 1f else 0.55f,
                            animationSpec = Motion.tweenSpec(180, motionConfig, Motion.EmphasizedDecelerate),
                            label = "optionDotScale"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(optionContainer)
                                .clickable {
                                    if (single) {
                                        onValueChange(
                                            InstructionFormFieldValue(
                                                id = field.id, type = field.type, label = label,
                                                selectIndex = index, selectValue = option, value = option
                                            )
                                        )
                                    } else {
                                        val current = value?.value.orEmpty()
                                            .split("#").filter { it.isNotBlank() }.toMutableList()
                                        if (selected) current.remove(option) else current.add(option)
                                        onValueChange(
                                            InstructionFormFieldValue(
                                                id = field.id, type = field.type, label = label,
                                                value = current.joinToString("#")
                                            )
                                        )
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .scale(dotScale)
                                    .clip(if (single) RoundedCornerShape(8.dp) else RoundedCornerShape(4.dp))
                                    .background(dotColor)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (selected) colors.onPrimaryContainer else colors.onSurface
                            )
                        }
                    }
                }
            }

            else -> {
                var text by remember(field.id) { mutableStateOf(value?.value.orEmpty()) }
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onValueChange(value?.copy(value = it) ?: InstructionFormFieldValue(field.id, field.type, label, it))
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        color = colors.onSurface
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceContainerLowest.copy(alpha = 0.6f))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    decorationBox = { inner ->
                        Box {
                            if (text.isEmpty() && field.placeholder.isNotBlank()) {
                                Text(
                                    field.placeholder,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                                    color = colors.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                            inner()
                        }
                    }
                )
            }
        }
    }
}
