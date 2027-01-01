package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiShareSheetColors
import ui.feice.mochi.basic.MochiShareSheetDefaults
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.rememberMochiSheetState

/**
 * Uno 统一的半屏弹出层：底层用 mochi 的 MochiSheet（拖拽、阻尼、停靠档位与关闭动效）。
 * 用 Boolean visible 驱动，保持与原来 ModalBottomSheet 相同的调用习惯。
 *
 * @param detents 可停靠高度，默认半屏 + 接近全屏两档
 * @param initialDetent 打开时的初始档位；列表/长内容用 Large，短操作与详情用 Medium
 */
@Composable
fun UnoMochiSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    detents: List<MochiSheetDetent> = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
    initialDetent: MochiSheetDetent = MochiSheetDetent.Large,
    grabber: Boolean = true,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    topSpacing: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberMochiSheetState(detents = detents, initial = initialDetent)
    LaunchedEffect(visible) {
        if (visible) sheetState.show() else sheetState.hide()
    }
    MochiSheet(
        state = sheetState,
        modifier = modifier,
        onDismiss = onDismiss,
        color = color,
        grabber = false
    ) {
        // 抓手用 Uno 主题色自绘，避免 mochi 默认浅色配色在深色主题下几乎看不见
        if (grabber) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Spacer(
                    Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                )
            }
            if (topSpacing > 0.dp) {
                Spacer(Modifier.height(topSpacing))
            }
        }
        content()
    }
}

/** Uno 配色的 mochi 分享面板配色：跟随主题，深浅色自适应。 */
@Composable
fun unoMochiShareSheetColors(): MochiShareSheetColors {
    val scheme = MaterialTheme.colorScheme
    return MochiShareSheetDefaults.colors(
        sheetBackground = scheme.surfaceContainerLow,
        title = scheme.onSurface,
        subtitle = scheme.onSurfaceVariant,
        accent = scheme.primary,
        destructive = scheme.error,
        thumbnailContainer = scheme.surfaceContainerHigh,
        targetContainer = scheme.surfaceContainerHigh,
        divider = scheme.outlineVariant.copy(alpha = 0.42f)
    )
}
