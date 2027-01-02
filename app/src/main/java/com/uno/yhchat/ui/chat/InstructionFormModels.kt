// ============================================================
// Uno — InstructionFormModels.kt
// 自定义输入指令（type=5）的表单 JSON 解析与提交数据构建。
// 协议与云湖官方一致：字段数组 [{"id","type","title","propsValue":{...}}]，
// 提交时以字段 id 为 key，生成 {"id":{"id","type","label","value"|"selectIndex","selectValue"}}。
// ============================================================
package com.uno.yhchat.ui.chat

import org.json.JSONArray
import org.json.JSONObject

data class InstructionFormFieldDef(
    val id: String,
    val type: String,
    val label: String,
    val placeholder: String = "",
    val options: List<String> = emptyList(),
    val defaultValue: String = ""
)

data class InstructionFormFieldValue(
    val id: String,
    val type: String,
    val label: String,
    val value: String = "",
    val selectIndex: Int = 0,
    val selectValue: String = ""
)

/** 解析指令下发的 form JSON；容错处理，解析失败返回空列表 */
internal fun parseInstructionForm(formJson: String): List<InstructionFormFieldDef> {
    if (formJson.isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(formJson)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val props = obj.optJSONObject("propsValue") ?: JSONObject()
                val type = obj.optString("type", "input")
                val label = props.optString("label", "")
                    .ifBlank { obj.optString("title", "") }
                val options = parseOptions(props.opt("options"))
                add(
                    InstructionFormFieldDef(
                        id = obj.optString("id", "field_$i"),
                        type = type,
                        label = label,
                        placeholder = props.optString("placeholder", ""),
                        options = options,
                        defaultValue = props.optString("defaultValue", "")
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun parseOptions(raw: Any?): List<String> = when (raw) {
    is JSONArray -> (0 until raw.length()).mapNotNull { raw.optString(it, "").takeIf { s -> s.isNotBlank() } }
    is String -> raw.split("#").map { it.trim() }.filter { it.isNotBlank() }
    else -> emptyList()
}

/** 构建表单提交 JSON（与官方自定义输入指令协议一致） */
internal fun buildInstructionFormJson(values: List<InstructionFormFieldValue>): String {
    val root = JSONObject()
    values.forEach { field ->
        val obj = JSONObject().apply {
            put("id", field.id)
            put("type", field.type)
            put("label", field.label)
            when (field.type) {
                "radio", "select" -> {
                    put("selectIndex", field.selectIndex)
                    put("selectValue", field.selectValue)
                }
                "switch" -> put("value", field.value.equals("true", ignoreCase = true) || field.value == "1")
                else -> put("value", field.value)
            }
        }
        root.put(field.id, obj)
    }
    return root.toString()
}
