// ============================================================
// Uno — GlassPageScaffold.kt
// 通用详情页骨架：液态玻璃悬浮返回按钮 + 标题 + 内容区。
// 内容区先录制成 backdrop，悬浮玻璃按钮在录制层之外采样，避免自引用递归；
// 关闭液态玻璃时退化为纯色半透明圆形按钮，不挂 Haze，不会出现内容加载不出的问题。
// ============================================================
package com.uno.yhchat.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.safeDrawing
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.pageBackgroundColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

/**
 * 详情页通用骨架：顶部液态玻璃悬浮返回按钮 + 标题，正文在下方滚动/显示。
 * 悬浮按钮不遮内容（顺序布局），因此任何滚动位置都不会压住正文或产生点击穿透问题。
 */
@Composable
fun GlassPageScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backEnabled: Boolean = true,
    applyBottomInset: Boolean = true,
    actions: (@Composable RowScope.() -> Unit)? = null,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val liquidEnabled = LocalLiquidGlassEnabled.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val liquidBackdrop = if (liquidEnabled) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackgroundColor())
    ) {
        if (topBar != null) {
            CompositionLocalProvider(
                LocalLiquidGlassBackdrop provides liquidBackdrop,
                LocalHazeState provides hazeState
            ) {
                topBar()
            }
        } else {
            GlassTopBar(
                title = title,
                onBack = onBack,
                liquidBackdrop = liquidBackdrop,
                hazeState = hazeState,
                useGlass = liquidEnabled,
                backEnabled = backEnabled,
                actions = actions
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (liquidBackdrop != null) {
                            Modifier.layerBackdrop(liquidBackdrop).materialSource(hazeState)
                        } else {
                            Modifier
                        }
                    )
            ) {
                val contentInsetSides = if (applyBottomInset) {
                    WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
                } else {
                    WindowInsetsSides.Horizontal
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(contentInsetSides)
                        )
                ) {
                    content()
                }
            }
            if (bottomBar != null) {
                Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                    CompositionLocalProvider(
                        LocalLiquidGlassBackdrop provides liquidBackdrop,
                        LocalHazeState provides hazeState
                    ) {
                        bottomBar()
                    }
                }
            }
        }
    }
}

/** 液态玻璃悬浮顶栏：左侧圆形玻璃返回按钮 + 裸文字标题 + 可选右侧操作 */
@Composable
fun GlassTopBar(
    title: String,
    onBack: () -> Unit,
    liquidBackdrop: Backdrop?,
    hazeState: HazeState,
    useGlass: Boolean,
    backEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val glassActive = useGlass && liquidBackdrop != null
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    useGlassBar = glassActive,
                    isInteractive = true,
                    surfaceAlpha = if (glassActive) 0.24f else 0.85f,
                    staticHighlightAlpha = 0.6f
                )
                .clickable(enabled = backEnabled, onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = colors.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (actions != null) actions()
    }
}
