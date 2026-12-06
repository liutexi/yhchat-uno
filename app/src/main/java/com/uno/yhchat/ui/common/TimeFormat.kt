package com.uno.yhchat.ui.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================
// 时间格式化：会话列表与消息列表共用
// ============================================================

/** 会话列表时间：今天显示 HH:mm，昨天显示「昨天」，今年内显示 MM-dd，更早显示 yyyy-MM-dd */
fun formatConversationTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }

    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return clock(timestampMs)

    val yesterday = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val isYesterday = yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return "昨天"

    val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    return if (sameYear) dayMonth(timestampMs) else fullDate(timestampMs)
}

/**
 * 消息气泡之间的时间分隔：
 * 今天 → HH:mm；昨天 → 昨天 HH:mm；今年 → MM-dd HH:mm；更早 → yyyy-MM-dd HH:mm
 */
fun formatMessageTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = timestampMs }

    val sameDay = now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return clock(timestampMs)

    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return "昨天 ${clock(timestampMs)}"

    val sameYear = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
    return if (sameYear) "${dayMonth(timestampMs)} ${clock(timestampMs)}"
    else "${fullDate(timestampMs)} ${clock(timestampMs)}"
}

/** 两条消息间隔超过这个值就插入一条时间分隔（5 分钟） */
const val MESSAGE_TIME_GAP_MS = 5 * 60 * 1000L

private fun clock(ms: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))

private fun dayMonth(ms: Long): String =
    SimpleDateFormat("MM-dd", Locale.getDefault()).format(Date(ms))

private fun fullDate(ms: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(ms))
