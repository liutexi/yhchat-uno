// ============================================================
// Uno — MessageButtons.kt
// 云湖消息按钮：解析 content.buttons（转义 JSON）为可渲染的行结构。
// buttons 顶层是数组，元素既可以是单个按钮对象，也可以是一行按钮数组，
// 因此解析结果是「行列表」，每行 1~n 个按钮，UI 按行排布。
// 解析全程容错：非法结构一律丢弃，绝不抛异常影响消息渲染。
// ============================================================
package com.uno.yhchat.ui.chat

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** 按钮动作类型：1 打开链接 / 2 复制文本 / 3 点击上报 */
private object ButtonAction {
    const val OPEN_URL = 1
    const val COPY = 2
    const val REPORT = 3
}

/** 一个可点击的消息按钮 */
data class MessageButton(
    val text: String,
    val actionType: Int,
    val url: String = "",
    val value: String = ""
) {
    /** 是否是可执行的有效按钮 */
    val isValid: Boolean
        get() = text.isNotBlank() && when (actionType) {
            ButtonAction.OPEN_URL -> url.isNotBlank()
            ButtonAction.COPY -> value.isNotBlank()
            ButtonAction.REPORT -> true   // 上报按钮 value 可为空，服务端按空串处理
            else -> false
        }
}

/** 一行按钮（一行内可有多个并排） */
data class ButtonRow(val buttons: List<MessageButton>)

private val buttonsJson = Json { isLenient = true; ignoreUnknownKeys = true }

/**
 * 解析 content.buttons 转义 JSON 字符串。
 *
 * 结构示例：
 * [
 *   { "text": "打开链接", "actionType": 1, "url": "https://..." },
 *   [
 *     { "text": "复制", "actionType": 2, "value": "xxx" },
 *     { "text": "上报", "actionType": 3, "value": "yyy" }
 *   ]
 * ]
 *
 * @return 行列表；无有效按钮时返回空列表
 */
fun parseMessageButtons(raw: String): List<ButtonRow> {
    if (raw.isBlank()) return emptyList()
    val root = runCatching {
        buttonsJson.parseToJsonElement(raw)
    }.getOrNull() as? JsonArray ?: return emptyList()

    val rows = mutableListOf<ButtonRow>()
    for (element in root) {
        val rowButtons = when (element) {
            is JsonObject -> listOfNotNull(element.toButton())
            is JsonArray -> element.mapNotNull { (it as? JsonObject)?.toButton() }
            else -> emptyList()
        }.filter { it.isValid }
        if (rowButtons.isNotEmpty()) rows += ButtonRow(rowButtons)
    }
    return rows
}

private fun JsonObject.toButton(): MessageButton? {
    fun str(name: String): String = runCatching {
        this[name]?.jsonPrimitive?.content
    }.getOrNull().orEmpty()
    fun intOf(name: String): Int = runCatching {
        this[name]?.jsonPrimitive?.content?.toIntOrNull()
    }.getOrNull() ?: 0

    val action = intOf("actionType")
    // 兼容 action_type 蛇形命名
    val actionType = if (action == 0) intOf("action_type") else action
    return MessageButton(
        text = str("text"),
        actionType = actionType,
        url = str("url"),
        value = str("value")
    )
}
