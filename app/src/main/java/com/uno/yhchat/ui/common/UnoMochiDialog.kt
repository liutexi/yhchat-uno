package com.uno.yhchat.ui.common

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogColors
import ui.feice.mochi.basic.MochiDialogDefaults

/** Uno 配色的 mochi 对话框：跟随主题的容器与按钮，不额外加厚遮罩。 */
@Composable
fun unoMochiDialogColors(): MochiDialogColors {
    val scheme = MaterialTheme.colorScheme
    return MochiDialogDefaults.colors(
        container = scheme.surfaceContainerHigh,
        title = scheme.onSurface,
        message = scheme.onSurfaceVariant,
        scrim = Color.Black.copy(alpha = 0.42f),
        button = scheme.surfaceContainerHighest,
        buttonContent = scheme.onSurface,
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        destructive = scheme.error
    )
}

/** 常用确认对话框：取消在左、主操作/危险操作在右，按钮带 mochi 的滑动确认动效。 */
@Composable
fun UnoConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    message: String? = null,
    confirmLabel: String,
    onConfirm: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String = "取消",
    dismissOnOutsideTap: Boolean = true
) {
    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        actions = persistentListOf(
            MochiDialogAction(dismissLabel, MochiDialogActionRole.Cancel),
            MochiDialogAction(
                label = confirmLabel,
                role = if (destructive) MochiDialogActionRole.Destructive else MochiDialogActionRole.Primary,
                onClick = onConfirm
            )
        ),
        dismissOnOutsideTap = dismissOnOutsideTap,
        colors = unoMochiDialogColors()
    )
}

/** 带自定义内容或自定义按钮的 mochi 对话框。 */
@Composable
fun UnoMochiDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    actions: ImmutableList<MochiDialogAction>,
    modifier: Modifier = Modifier,
    message: String? = null,
    dismissOnOutsideTap: Boolean = true,
    colors: MochiDialogColors = unoMochiDialogColors(),
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    MochiDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        actions = actions,
        modifier = modifier,
        message = message,
        dismissOnOutsideTap = dismissOnOutsideTap,
        colors = colors,
        content = content
    )
}
