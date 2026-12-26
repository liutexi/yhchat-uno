// ============================================================
// Uno — BoardModels.kt
// 群 / 机器人看板（对齐 Murexide 的 BoardItem / BoardPanelState）
// 一个群可能有多个机器人各自的看板。contentType：1-文本 2-markdown 3-html
// ============================================================
package com.uno.yhchat.data.model

data class BoardItem(
    val botId: String,
    val botName: String,
    val content: String,
    val contentType: Int,
    val lastUpdateTime: Long
) {
    companion object {
        const val CONTENT_TYPE_TEXT = 1
        const val CONTENT_TYPE_MARKDOWN = 2
        const val CONTENT_TYPE_HTML = 3
    }
}

/** 聊天顶栏看板面板状态 */
data class BoardPanelState(
    val boards: List<BoardItem> = emptyList(),
    val isExpanded: Boolean = false,
    val isLoaded: Boolean = false,
    val isLoading: Boolean = false
)
