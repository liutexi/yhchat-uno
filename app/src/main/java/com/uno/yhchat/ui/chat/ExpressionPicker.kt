// ============================================================
// Uno — ExpressionPicker.kt
// 云湖内联表情选择面板：底部弹层，网格展示 assets/fengtwemoji 里的表情，
// 点击后把 [.表情名] 追加到输入框。
// ============================================================
package com.uno.yhchat.ui.chat

import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.uno.yhchat.ui.common.Motion
import com.uno.yhchat.ui.common.LocalMotionConfig

private data class ExpressionItem(val code: String, val fileName: String)

/**
 * 表情选择面板。
 * @param onPick 选择的表情代码，形如 [.笑哭]
 */
@Composable
fun ExpressionPickerDialog(
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val items = remember(context) {
        runCatching {
            context.assets.list("fengtwemoji")
                ?.filter { it.endsWith(".svg", ignoreCase = true) }
                ?.map { file ->
                    ExpressionItem(
                        code = normalizeExpression(file.removeSuffix(".svg")),
                        fileName = file
                    )
                }
                ?.sortedBy { it.code }
        }.getOrDefault(emptyList()) ?: emptyList()
    }

    // Material 3 Expressive：面板从底部弹簧升起
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val motionConfig = LocalMotionConfig.current
    val entry by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = Motion.springBouncy(motionConfig),
        label = "expression-panel-entry"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = entry
                        translationY = (1f - entry) * 160f
                    }
                    .widthIn(max = 600.dp)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(enabled = false) { }
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
                Text(
                    text = "云湖表情",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 64.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(items, key = { it.fileName }) { item ->
                        ExpressionCell(
                            item = item,
                            onClick = {
                                onPick(item.code)
                                onDismiss()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressionCell(item: ExpressionItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val model = remember(context, item.fileName) {
        ImageRequest.Builder(context)
            .data("file:///android_asset/fengtwemoji/${Uri.encode(item.fileName)}")
            .decoderFactory(SvgDecoder.Factory())
            .crossfade(true)
            .build()
    }
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AsyncImage(
            model = model,
            contentDescription = item.code,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = item.code,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
