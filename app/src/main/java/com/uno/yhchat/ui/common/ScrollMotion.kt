package com.uno.yhchat.ui.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Stable
class ScrollProgress internal constructor(private val read: () -> Float) {
    val value: Float get() = read()

    fun fraction(range: ClosedFloatingPointRange<Float>): Float {
        val span = range.endInclusive - range.start
        return if (span > 0f) ((value - range.start) / span).coerceIn(0f, 1f)
        else if (value >= range.start) 1f else 0f
    }
}

@Composable
fun rememberScrollProgress(
    away: Dp,
    snapping: Boolean = true,
    enabled: () -> Boolean = { true },
    resetKey: Any? = null,
    page: PageScrollState? = LocalPageScroll.current
): ScrollProgress {
    val distance = with(LocalDensity.current) { away.toPx() }
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val progress = remember(page, distance, snapping, resetKey) {
        DirectedProgress(distance, snapping, scope) { currentEnabled() }
    }
    if (page != null) {
        DisposableEffect(page, progress) {
            page.add(progress)
            onDispose { page.remove(progress) }
        }
    }
    LaunchedEffect(progress) {
        snapshotFlow { currentEnabled() }.collect { if (!it) progress.reset() }
    }
    return remember(progress) { ScrollProgress { progress.value } }
}

@Composable
fun rememberAnchorDockProgress(
    anchor: Any,
    page: PageScrollState? = LocalPageScroll.current
): ScrollProgress = remember(page, anchor) {
    ScrollProgress {
        val bounds = page?.anchors?.get(anchor) ?: return@ScrollProgress 0f
        val rowTop = page.barRowTop
        val rowBottom = page.barRowBottom
        if (rowTop.isNaN() || rowBottom.isNaN()) return@ScrollProgress 0f
        val rowCenter = (rowTop + rowBottom) / 2f
        ((rowBottom - bounds.center.y) / (rowBottom - rowCenter)).coerceIn(0f, 1f)
    }
}

internal class DirectedProgress(
    private val distance: Float,
    private val snapping: Boolean,
    private val scope: CoroutineScope,
    private val enabled: () -> Boolean
) {
    private var offset by mutableFloatStateOf(0f)
    private var animating: Job? = null
    private var animatingTo = Float.NaN

    val value: Float get() = if (distance > 0f) offset / distance else 0f

    private fun animateTo(target: Float) {
        if (animating?.isActive == true && animatingTo == target) return
        animating?.cancel()
        if (offset == target) return
        animatingTo = target
        animating = scope.launch {
            animate(offset, target, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { v, _ ->
                offset = v
            }
        }
    }

    fun reset() = animateTo(0f)

    fun onScroll(consumed: Float, available: Float) {
        if (!enabled()) {
            reset()
            return
        }
        if (consumed == 0f) {
            if (available > 0f) animateTo(0f)
            return
        }
        animating?.cancel()
        offset = (offset - consumed).coerceIn(0f, distance)
    }

    fun onScrollEnd() {
        if (snapping && offset > 0f && offset < distance) {
            animateTo(if (offset > distance / 2) distance else 0f)
        }
    }
}

@Stable
class PageScrollState internal constructor() {
    internal class Source(val scrolled: () -> Int, val scrollable: ScrollableState?)

    private val sources = mutableStateListOf<Source>()
    private val directed = mutableListOf<DirectedProgress>()

    internal fun add(progress: DirectedProgress) = directed.add(progress)
    internal fun remove(progress: DirectedProgress) = directed.remove(progress)

    internal val scrollWatcher = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            directed.forEach { it.onScroll(consumed.y, available.y) }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            directed.forEach { it.onScrollEnd() }
            return Velocity.Zero
        }
    }

    internal fun add(source: Source) = sources.add(source)
    internal fun remove(source: Source) = sources.remove(source)

    val scrolled: Int? get() = sources.firstOrNull()?.scrolled()

    internal val firstScrollable: ScrollableState?
        get() = sources.firstNotNullOfOrNull { it.scrollable }

    internal var frame: LayoutCoordinates? = null

    internal fun boundsOf(coordinates: LayoutCoordinates): Rect {
        val frame = frame?.takeIf { it.isAttached }
            ?: return coordinates.boundsInWindow()
        return frame.localBoundingBoxOf(coordinates, clipBounds = false)
    }

    internal var barRowTop by mutableFloatStateOf(Float.NaN)
    internal var barRowBottom by mutableFloatStateOf(Float.NaN)

    internal val anchors = mutableStateMapOf<Any, Rect>()
}

val LocalPageScroll = compositionLocalOf<PageScrollState?> { null }

@Composable
fun rememberPageScrollState(): PageScrollState = remember { PageScrollState() }

@Composable
fun Modifier.pageScroll(scrollable: ScrollableState?, scrolled: () -> Int): Modifier {
    val state = LocalPageScroll.current ?: return this
    val source = remember(state, scrollable) { PageScrollState.Source(scrolled, scrollable) }
    DisposableEffect(state, source) {
        state.add(source)
        onDispose { state.remove(source) }
    }
    return this
}

@Composable
fun Modifier.pageScroll(state: LazyListState): Modifier = pageScroll(state) {
    state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.let { -it.offset }
        ?: Int.MAX_VALUE
}

@Composable
fun Modifier.pageScroll(state: LazyGridState): Modifier = pageScroll(state) {
    state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.let { -it.offset.y }
        ?: Int.MAX_VALUE
}

@Composable
fun Modifier.pageScroll(state: ScrollState): Modifier = pageScroll(state) { state.value }

@Composable
fun Modifier.matchedGeometryAnchor(key: Any): Modifier {
    val page = LocalPageScroll.current ?: return this
    return onGloballyPositioned { page.anchors[key] = page.boundsOf(it) }
}

@Composable
fun Modifier.matchedGeometry(key: Any, progress: ScrollProgress): Modifier {
    val page = LocalPageScroll.current ?: return this
    val own = remember { mutableStateOf(Rect.Zero) }
    return onGloballyPositioned { own.value = page.boundsOf(it) }
        .graphicsLayer {
            val anchor = page.anchors[key]
            val self = own.value
            if (anchor == null || self.height <= 0f) {
                alpha = 0f
                return@graphicsLayer
            }
            alpha = 1f
            val p = progress.value
            val scale = lerp(anchor.height / self.height, 1f, p)
            transformOrigin = TransformOrigin(0f, 0f)
            scaleX = scale
            scaleY = scale
            translationX = lerp(anchor.left - self.left, 0f, p)
            translationY = lerp(anchor.top - self.top, 0f, p)
        }
}

@Composable
fun Modifier.scrollsPageContent(): Modifier {
    val page = LocalPageScroll.current ?: return this
    val forwarding = remember(page) { PageContentScrollable(page) }
    return scrollable(forwarding, Orientation.Vertical, reverseDirection = true)
}

private class PageContentScrollable(private val page: PageScrollState) : ScrollableState {
    private val target: ScrollableState? get() = page.firstScrollable

    override suspend fun scroll(scrollPriority: MutatePriority, block: suspend ScrollScope.() -> Unit) {
        target?.scroll(scrollPriority, block)
    }

    override fun dispatchRawDelta(delta: Float): Float = target?.dispatchRawDelta(delta) ?: 0f
    override val isScrollInProgress: Boolean get() = target?.isScrollInProgress ?: false
}
