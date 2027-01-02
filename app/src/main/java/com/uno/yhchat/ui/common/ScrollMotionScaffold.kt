package com.uno.yhchat.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.uno.yhchat.ui.theme.LocalHazeState
import com.uno.yhchat.ui.theme.LocalLiquidGlassBackdrop
import com.uno.yhchat.ui.theme.LocalLiquidGlassEnabled
import com.uno.yhchat.ui.theme.liquidglass.glassControl
import com.uno.yhchat.ui.theme.materialSource
import com.uno.yhchat.ui.theme.pageBackgroundColor
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun ScrollMotionScaffold(
    scrollState: ScrollState,
    page: PageScrollState? = null,
    modifier: Modifier = Modifier,
    barHeight: Dp = 56.dp,
    barAway: Dp = 56.dp,
    barHiddenEnabled: () -> Boolean = { true },
    bar: @Composable RowScope.(ScrollProgress) -> Unit,
    content: @Composable () -> Unit
) {
    val pageState = page ?: rememberPageScrollState()
    val hidden = rememberScrollProgress(
        away = barAway,
        enabled = barHiddenEnabled,
        page = pageState
    )
    val density = LocalDensity.current
    val barPx = with(density) { barHeight.toPx() }
    val revealPx = with(density) { 28.dp.toPx() }
    val statusBarTop = with(density) { WindowInsets.statusBars.getTop(density).toDp() }
    val statusBar = WindowInsets.statusBars
    val colors = MaterialTheme.colorScheme
    // 顶部渐隐遮罩跟随全局背景通透度，避免启用全局背景时顶部出现一块不透明纯色
    val pageScrim = pageBackgroundColor()
    val liquidEnabled = LocalLiquidGlassEnabled.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    val liquidBackdrop = if (liquidEnabled) {
        rememberLayerBackdrop {
            drawRect(colors.background)
            drawContent()
        }
    } else null

    CompositionLocalProvider(LocalPageScroll provides pageState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(pageBackgroundColor())
                .nestedScroll(pageState.scrollWatcher)
                .onGloballyPositioned { pageState.frame = it }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (liquidBackdrop != null) Modifier.layerBackdrop(liquidBackdrop) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pageScroll(scrollState)
                        .then(if (liquidBackdrop != null) Modifier.materialSource(hazeState) else Modifier)
                ) {
                    content()
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusBarTop + barHeight + 16.dp)
                    .graphicsLayer {
                        alpha = ((pageState.scrolled ?: 0) / revealPx).coerceIn(0f, 1f)
                    }
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                pageScrim.copy(alpha = pageScrim.alpha * 0.96f),
                                pageScrim.copy(alpha = pageScrim.alpha * 0.96f),
                                pageScrim.copy(alpha = 0f)
                            )
                        )
                    )
            )

            CompositionLocalProvider(
                LocalLiquidGlassBackdrop provides liquidBackdrop,
                LocalHazeState provides hazeState
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(statusBar)
                        .height(barHeight)
                        .padding(horizontal = 8.dp)
                        .graphicsLayer {
                            val p = hidden.value
                            translationY = -barPx * p
                            alpha = 1f - p
                        }
                        .onGloballyPositioned { coords ->
                            val row = pageState.boundsOf(coords)
                            pageState.barRowTop = row.top
                            pageState.barRowBottom = row.bottom
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    bar(hidden)
                }
            }
        }
    }
}

@Composable
fun RowScope.ScrollMotionBackButton(onBack: () -> Unit) {
    val liquidBackdrop = LocalLiquidGlassBackdrop.current
    val hazeState = LocalHazeState.current ?: rememberHazeState()
    if (liquidBackdrop != null) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .glassControl(
                    shape = CircleShape,
                    liquidBackdrop = liquidBackdrop,
                    hazeState = hazeState,
                    useGlassBar = true,
                    surfaceAlpha = 0.24f,
                    staticHighlightAlpha = 0.6f
                )
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
    } else {
        UnoBarBackButton(onBack = onBack)
    }
    Spacer(Modifier.width(10.dp))
}

@Composable
fun RowScope.ScrollMotionBarSpacer() = Spacer(Modifier.weight(1f))
