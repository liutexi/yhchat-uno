// ============================================================
// Uno — MxSettingsStyle.kt
// 设置页的视觉语汇：分段圆角列表 + 纯图标 + primary 组标题 + 带勾选的开关。
// 参考 murexide 的设置卡片写法，用基础 Compose 组件复刻（不依赖 Expressive API）。
// 关键：一组内首尾 24dp、中间 4dp 圆角，同色连续拼接，视觉上是一张分段卡而不是多个方块。
// ============================================================
package com.uno.yhchat.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** 分段圆角：一组内首项上方大圆角、末项下方大圆角、中间小圆角。 */
internal fun settingsItemShape(isTop: Boolean, isBottom: Boolean): Shape {
    val corner = 24.dp
    val small = 4.dp
    return when {
        isTop && isBottom -> RoundedCornerShape(corner)
        isTop -> RoundedCornerShape(
            topStart = corner, topEnd = corner,
            bottomStart = small, bottomEnd = small
        )
        isBottom -> RoundedCornerShape(
            topStart = small, topEnd = small,
            bottomStart = corner, bottomEnd = corner
        )
        else -> RoundedCornerShape(small)
    }
}

/** 分组标题：primary 色、titleSmall、start 32dp，无字间距/加粗。 */
@Composable
internal fun MxGroupHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 8.dp)
    )
}

/**
 * 分段列表项：纯色图标（无背景块）+ 标题 + 可选副标题 + 右侧内容。
 * [isTop]/[isBottom] 决定首尾圆角，使同组项拼成一张连续卡片。
 */
@Composable
internal fun MxSettingsItem(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    isTop: Boolean = false,
    isBottom: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val shape = settingsItemShape(isTop, isBottom)
    // 注意：不要用 LocalContentColor —— 项目根节点没有 Surface 提供 contentColor，
    // 深色下会回落到 Color.Black，导致文字/图标在深色卡片上完全看不见。
    val contentColor = when {
        destructive -> colors.error
        enabled -> colors.onSurface
        else -> colors.onSurface.copy(alpha = 0.38f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            // 单行 56dp / 双行 72dp，与 mx 的分段列表项一致
            .heightIn(min = if (subtitle != null) 72.dp else 56.dp)
            .border(
                width = 0.5.dp,
                color = colors.outlineVariant.copy(alpha = 0.5f),
                shape = shape
            )
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = contentColor
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showArrow) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.onSurfaceVariant.copy(alpha = 0.5f)
            )
        }
    }
}

/** 带勾选图标的开关，复刻 mx 的 StyledSwitch 观感；配色沿用 Uno 主色，深色下不刺眼。 */
@Composable
internal fun MxSwitch(
    checked: Boolean,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Switch(
        checked = checked,
        onCheckedChange = null,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
            checkedBorderColor = colors.primary,
            uncheckedThumbColor = colors.outline,
            uncheckedTrackColor = colors.surfaceContainerHighest,
            uncheckedBorderColor = colors.outlineVariant
        ),
        thumbContent = if (checked) {
            {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                    tint = colors.onPrimary
                )
            }
        } else null
    )
}

/**
 * 一段分组卡片的容器：把若干行按首/中/尾位置渲染成连续分段卡。
 * 每行通过 [row] 提供内容，位置信息由 isTop/isBottom 传回。
 */
@Composable
internal fun MxSettingsGroup(
    count: Int,
    row: @Composable (index: Int, isTop: Boolean, isBottom: Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        for (i in 0 until count) {
            row(i, i == 0, i == count - 1)
        }
    }
}

/** 下拉选择行右侧的箭头（mx 风格：alpha 0.5、20dp）。 */
@Composable
internal fun MxDropdownArrow() {
    Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    )
}

/** 空内容占位（保留 Composable 签名一致性时的占位）。 */
@Composable
internal fun MxSpacer() {
    Box(Modifier.size(1.dp))
}
