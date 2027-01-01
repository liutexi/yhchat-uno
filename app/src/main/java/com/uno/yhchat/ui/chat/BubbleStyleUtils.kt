// ============================================================
// Uno — BubbleStyleUtils.kt
// 气泡配色与形状的统一计算入口：聊天页和设置页预览共用，避免两边各写一套
// 规则导致预览与实际效果不一致。
// ============================================================
package com.uno.yhchat.ui.chat

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** 气泡最终配色：background 同时用于气泡本体与尾巴，content 用于正文 */
internal data class BubblePalette(
    val background: Color,
    val content: Color
)

/**
 * 计算气泡配色。
 * - Uno：自己用主题主色，对方用 surfaceContainerHigh；
 * - Telegram：自己用浅绿（浅色）/深蓝（深色），对方用白/深灰；
 * - 透明度作用于气泡背景，正文颜色保持不变。
 */
internal fun resolveBubblePalette(
    colors: ColorScheme,
    isDay: Boolean,
    isUno: Boolean,
    outgoing: Boolean,
    opacity: Float,
    mx: Boolean = false
): BubblePalette {
    val alpha = opacity.coerceIn(0.4f, 1f)
    if (mx) {
        return BubblePalette(
            background = if (outgoing) colors.primaryContainer.copy(alpha = alpha)
            else colors.surfaceContainerHigh.copy(alpha = alpha),
            content = colors.onSurface
        )
    }
    return when {
        outgoing && isUno -> BubblePalette(
            background = colors.primary.copy(alpha = alpha),
            content = colors.onPrimary
        )
        outgoing -> BubblePalette(
            background = TelegramOutgoingColor(isDay).copy(alpha = alpha),
            content = if (isDay) Color(0xFF1C1C1C) else Color(0xFFFFFFFF)
        )
        !isUno -> BubblePalette(
            background = TelegramIncomingColor(isDay).copy(alpha = alpha),
            content = colors.onSurface
        )
        else -> BubblePalette(
            background = colors.surfaceContainerHigh.copy(alpha = alpha),
            content = colors.onSurface
        )
    }
}

private fun TelegramOutgoingColor(isDay: Boolean): Color =
    if (isDay) Color(0xFFE3FFC6) else Color(0xFF2B5278)

private fun TelegramIncomingColor(isDay: Boolean): Color =
    if (isDay) Color(0xFFFFFFFF) else Color(0xFF1F2C3A)

/**
 * 计算气泡形状。
 * - Uno：单侧小圆角，主圆角取设置值（0..24dp），小圆角为其 1/4；
 * - Telegram：固定 12dp 圆角，组内首尾圆角收窄，组底朝头像侧收直角与尾巴衔接；
 * - standalone=true 用于设置页预览，Telegram 保持四角统一圆角。
 */
internal fun resolveBubbleShape(
    isUno: Boolean,
    outgoing: Boolean,
    isGroupTop: Boolean,
    isGroupBottom: Boolean,
    isImage: Boolean,
    cornerRadius: Float,
    standalone: Boolean = false,
    mx: Boolean = false
): RoundedCornerShape {
    if (mx) {
        val safeRadius = cornerRadius.coerceIn(0f, 24f)
        val full = safeRadius.dp
        val small = (safeRadius / 4f).dp
        // Murexide 原文通过 LocalLayoutDirection 镜像自己的气泡，Uno 直接按 outgoing 镜像圆角：
        // 贴头像一侧（出边）收小圆角 / 组底收直角与尾巴衔接，另一侧保持大圆角。
        return if (standalone) {
            if (outgoing) RoundedCornerShape(full, full, small, full)
            else RoundedCornerShape(full, full, full, small)
        } else if (outgoing) {
            RoundedCornerShape(
                topStart = full,
                topEnd = if (isGroupTop) full else small,
                bottomEnd = when {
                    isGroupBottom && isImage -> full
                    isGroupBottom -> 0.dp
                    else -> small
                },
                bottomStart = full
            )
        } else {
            RoundedCornerShape(
                topStart = if (isGroupTop) full else small,
                topEnd = full,
                bottomEnd = full,
                bottomStart = when {
                    isGroupBottom && isImage -> full
                    isGroupBottom -> 0.dp
                    else -> small
                }
            )
        }
    }
    if (isUno) {
        val safeRadius = cornerRadius.coerceIn(0f, 24f)
        val full = safeRadius.dp
        val small = (safeRadius / 4f).dp
        return if (outgoing) RoundedCornerShape(full, full, small, full)
        else RoundedCornerShape(full, full, full, small)
    }
    if (standalone) return RoundedCornerShape(12.dp)

    val tgRadius = 12.dp
    val tgSmall = 5.dp
    return RoundedCornerShape(
        topStart = if (outgoing) tgRadius else if (isGroupTop) tgRadius else tgSmall,
        topEnd = if (!outgoing) tgRadius else if (isGroupTop) tgRadius else tgSmall,
        bottomStart = if (outgoing) tgRadius else if (isGroupBottom && !isImage) 0.dp else tgSmall,
        bottomEnd = if (!outgoing) tgRadius else if (isGroupBottom && !isImage) 0.dp else tgSmall
    )
}
