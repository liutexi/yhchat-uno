package com.uno.yhchat.ui.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ============================================================
// 时间格式化：会话列表与消息列表共用（主线程热路径）
//
// 会话列表 / 聊天气泡每次重组都会为每一行调用时间格式化。
// 原实现每次调用都新建多个 Calendar 与 SimpleDateFormat，滚动时
// 会产生大量临时对象与 Pattern 编译开销。这里用 ThreadLocal 复用
// 格式化实例与日历，并复用「当天 00:00」的毫秒值做日期比较。
// ============================================================

/** 会话列表时间：今天显示 HH:mm，昨天显示「昨天」，今年内显示 MM-dd，更早显示 yyyy-MM-dd */
fun formatConversationTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val todayStart = dayStartMs(now)
    val targetStart = dayStartMs(timestampMs)
    if (targetStart == todayStart) return clock(timestampMs)
    val yesterdayStart = dayStartMs(now - 24L * 60 * 60 * 1000)
    if (targetStart == yesterdayStart) return "昨天"
    return if (sameYear(now, timestampMs)) dayMonth(timestampMs) else fullDate(timestampMs)
}

/**
 * 消息气泡之间的时间分隔：
 * 今天 → HH:mm；昨天 → 昨天 HH:mm；今年 → MM-dd HH:mm；更早 → yyyy-MM-dd HH:mm
 */
fun formatMessageTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = System.currentTimeMillis()
    val todayStart = dayStartMs(now)
    val targetStart = dayStartMs(timestampMs)
    if (targetStart == todayStart) return clock(timestampMs)
    val yesterdayStart = dayStartMs(now - 24L * 60 * 60 * 1000)
    if (targetStart == yesterdayStart) return "昨天 ${clock(timestampMs)}"
    return if (sameYear(now, timestampMs)) {
        "${dayMonth(timestampMs)} ${clock(timestampMs)}"
    } else {
        "${fullDate(timestampMs)} ${clock(timestampMs)}"
    }
}

/** 消息气泡内时间：同一天 HH:mm，跨天 MM-dd HH:mm */
fun formatBubbleTime(timestampMs: Long): String {
    if (timestampMs <= 0L) return ""
    val now = System.currentTimeMillis()
    return if (dayStartMs(now) == dayStartMs(timestampMs)) {
        clock(timestampMs)
    } else {
        "${dayMonth(timestampMs)} ${clock(timestampMs)}"
    }
}

/** 两条消息间隔超过这个值就插入一条时间分隔（5 分钟） */
const val MESSAGE_TIME_GAP_MS = 5 * 60 * 1000L

private val calendarHolder = ThreadLocal.withInitial { Calendar.getInstance() }

/** 取给定时间戳所在自然日的 00:00:00.000（复用线程内 Calendar） */
private fun dayStartMs(ms: Long): Long {
    val cal = calendarHolder.get()
    cal.timeInMillis = ms
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    return cal.timeInMillis
}

private fun sameYear(aMs: Long, bMs: Long): Boolean {
    val cal = calendarHolder.get()
    cal.timeInMillis = aMs
    val year = cal.get(Calendar.YEAR)
    cal.timeInMillis = bMs
    return cal.get(Calendar.YEAR) == year
}

private class CachedFormat(private val pattern: String) {
    private var locale: Locale? = null
    private var formatter: SimpleDateFormat? = null

    fun format(ms: Long): String {
        val current = Locale.getDefault()
        val f = formatter
        if (f == null || locale != current) {
            locale = current
            val created = SimpleDateFormat(pattern, current)
            formatter = created
            return created.format(Date(ms))
        }
        return f.format(Date(ms))
    }
}

private val clockFormat = CachedFormat("HH:mm")
private val dayMonthFormat = CachedFormat("MM-dd")
private val fullDateFormat = CachedFormat("yyyy-MM-dd")

private fun clock(ms: Long): String = clockFormat.format(ms)
private fun dayMonth(ms: Long): String = dayMonthFormat.format(ms)
private fun fullDate(ms: Long): String = fullDateFormat.format(ms)
