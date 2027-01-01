package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSheetDetent

object UnoShapes {
    val Card: Dp = 28.dp
    val Group: Dp = 30.dp
    val Item: Dp = 16.dp
    val Control: Dp = 16.dp
    val Pill: Shape = CircleShape
}

@Composable
fun UnoCard(
    modifier: Modifier = Modifier,
    shape: Shape = squircleShape(UnoShapes.Card),
    color: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    outlined: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceModifier = modifier
        .fillMaxWidth()
        .then(
            if (outlined) Modifier.border(
                0.5.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape
            ) else Modifier
        )
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = color,
            modifier = surfaceModifier
        ) {
            Column(content = content)
        }
    } else {
        Column(
            modifier = surfaceModifier
                .clip(shape)
                .background(color),
            content = content
        )
    }
}

@Composable
fun UnoListItem(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    shape: Shape = squircleShape(UnoShapes.Item),
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    outlined: Boolean = true,
    minHeight: Dp = 56.dp,
    onClick: (() -> Unit)? = null
) {
    val base = modifier
        .fillMaxWidth()
        .heightIn(min = minHeight)
        .then(
            if (outlined) Modifier.border(
                0.5.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape
            ) else Modifier
        )
        .clip(shape)
        .background(color)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 18.dp, vertical = 12.dp)

    Row(base, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

enum class UnoButtonStyle { Filled, Tonal, Outlined, Text }

@Composable
fun UnoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: UnoButtonStyle = UnoButtonStyle.Tonal,
    enabled: Boolean = true,
    height: Dp = 50.dp,
    shape: Shape = squircleShape(UnoShapes.Control)
) {
    val colors = MaterialTheme.colorScheme
    val buttonColors: ButtonColors = when (style) {
        UnoButtonStyle.Filled -> ButtonDefaults.filledTonalButtonColors(
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            disabledContainerColor = colors.surfaceContainerHigh,
            disabledContentColor = colors.onSurfaceVariant
        )
        UnoButtonStyle.Tonal -> ButtonDefaults.filledTonalButtonColors()
        UnoButtonStyle.Outlined -> ButtonDefaults.outlinedButtonColors(contentColor = colors.primary)
        UnoButtonStyle.Text -> ButtonDefaults.textButtonColors(contentColor = colors.primary)
    }
    androidx.compose.material3.Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = height)
            .then(
                if (style == UnoButtonStyle.Outlined) Modifier.border(1.dp, colors.outlineVariant, shape)
                else Modifier
            ),
        shape = shape,
        colors = buttonColors,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
fun UnoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = null,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val colors = MaterialTheme.colorScheme
    val shape = squircleShape(UnoShapes.Control)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        shape = shape,
        placeholder = placeholder?.let { { Text(it, color = colors.onSurfaceVariant) } },
        leadingIcon = leadingIcon?.let { {
            Icon(it, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        } },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outlineVariant,
            focusedContainerColor = colors.surfaceContainerLow,
            unfocusedContainerColor = colors.surfaceContainerLow
        )
    )
}

/** Uno 统一操作面板：底层为 mochi 半屏弹出层，短内容停在半屏档，可上拖展开。 */
@Composable
fun UnoActionSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    visible: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    UnoMochiSheet(
        visible = visible,
        onDismiss = onDismiss,
        initialDetent = MochiSheetDetent.Medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            content()
        }
    }
}

@Composable
fun UnoActionSheetItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(squircleShape(UnoShapes.Item))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(14.dp))
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
