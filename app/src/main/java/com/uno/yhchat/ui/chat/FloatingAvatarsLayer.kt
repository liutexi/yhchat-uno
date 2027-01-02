package com.uno.yhchat.ui.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.uno.yhchat.data.model.ChatMessage

internal data class FloatingAvatarItemData(
    val message: ChatMessage
)

/** 消息行在 Compose 根坐标系内的纵向边界（px），由 onGloballyPositioned 实测上报 */
internal data class FloatingAvatarAnchor(
    val topPx: Float,
    val bottomPx: Float
)

internal data class FloatingAvatarPlacement(
    val message: ChatMessage,
    val isMine: Boolean,
    val yPx: Float
)

@Composable
internal fun FloatingAvatarsLayer(
    listState: LazyListState,
    items: List<FloatingAvatarItemData>,
    anchors: Map<String, FloatingAvatarAnchor>,
    composerHeightPx: Int,
    myAvatarUrl: String,
    showMyAvatar: Boolean,
    onAvatarClick: (ChatMessage) -> Unit,
    onAvatarLongClick: ((ChatMessage) -> Unit)? = null,
    modifier: Modifier = Modifier,
    avatarSize: Dp = 36.dp
) {
    val density = LocalDensity.current
    var listHeightPx by remember { mutableIntStateOf(0) }
    var layerTopPx by remember { mutableFloatStateOf(0f) }
    val avatarSizePx = with(density) { avatarSize.toPx() }
    val currentOnClick by rememberUpdatedState(onAvatarClick)
    val currentOnLongClick by rememberUpdatedState(onAvatarLongClick)

    val placements by remember(
        items, anchors, composerHeightPx, listHeightPx, layerTopPx, showMyAvatar, avatarSizePx
    ) {
        derivedStateOf {
            computeFloatingAvatarPlacements(
                layoutInfo = listState.layoutInfo,
                items = items,
                anchors = anchors,
                layerTopPx = layerTopPx,
                listHeightPx = listHeightPx,
                composerHeightPx = composerHeightPx,
                showMyAvatar = showMyAvatar,
                avatarSizePx = avatarSizePx
            )
        }
    }

    Box(modifier = modifier.onGloballyPositioned { coords ->
        listHeightPx = coords.size.height
        layerTopPx = coords.positionInRoot().y
    }) {
        placements.forEach { placement ->
            key(placement.message.msgId) {
                FloatingAvatar(
                    placement = placement,
                    myAvatarUrl = myAvatarUrl,
                    avatarSize = avatarSize,
                    onClick = currentOnClick,
                    onLongClick = { currentOnLongClick?.invoke(it) }
                )
            }
        }
    }
}

@Composable
private fun BoxScope.FloatingAvatar(
    placement: FloatingAvatarPlacement,
    myAvatarUrl: String,
    avatarSize: Dp,
    onClick: (ChatMessage) -> Unit,
    onLongClick: (ChatMessage) -> Unit
) {
    val message = placement.message
    val url = if (placement.isMine) {
        myAvatarUrl.takeIf { it.isNotBlank() } ?: message.sender.avatarUrl
    } else {
        message.sender.avatarUrl
    }
    Box(
        modifier = Modifier
            .align(if (placement.isMine) Alignment.TopEnd else Alignment.TopStart)
            .graphicsLayer { translationY = placement.yPx }
            .padding(horizontal = 8.dp)
    ) {
        InlineAvatar(
            url = url,
            label = if (placement.isMine) "我" else message.sender.name,
            onClick = { onClick(message) },
            onLongClick = { onLongClick(message) }
        )
    }
}

internal fun computeFloatingAvatarPlacements(
    layoutInfo: androidx.compose.foundation.lazy.LazyListLayoutInfo,
    items: List<FloatingAvatarItemData>,
    anchors: Map<String, FloatingAvatarAnchor>,
    layerTopPx: Float,
    listHeightPx: Int,
    composerHeightPx: Int,
    showMyAvatar: Boolean,
    avatarSizePx: Float
): List<FloatingAvatarPlacement> {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty() || listHeightPx <= 0) return emptyList()

    // Uno 的输入栏是浮在消息区之上的，头像不得落进输入栏区域
    val maxY = (listHeightPx - composerHeightPx.coerceAtLeast(0)).toFloat()
    if (maxY <= avatarSizePx) return emptyList()

    class Group(
        val senderId: String,
        val isMine: Boolean,
        val messages: MutableList<ChatMessage> = mutableListOf(),
        var minCellTop: Float = Float.MAX_VALUE,
        var maxCellBottom: Float = Float.MIN_VALUE
    )

    val groups = ArrayList<Group>()
    var currentGroup: Group? = null

    // 只遍历当前可见项（通常 10~20 条），避免滚动时每帧扫描全量历史消息。
    // visibleItemsInfo 的 index 与 items 顺序一致（视觉从下到上：最新 → 更早）。
    for (info in visible) {
        val item = items.getOrNull(info.index) ?: continue
        val message = item.message
        // 9 = 系统提示消息（TIP），居中胶囊，不参与悬浮头像分组
        if (message.contentType == 9) {
            currentGroup = null
            continue
        }
        val anchor = anchors[message.msgId] ?: continue
        val cellTop = anchor.topPx - layerTopPx
        val cellBottom = anchor.bottomPx - layerTopPx

        val isMine = message.isOutgoing
        val sameSender = currentGroup != null &&
                currentGroup.senderId == message.sender.id &&
                currentGroup.isMine == isMine
        if (!sameSender) {
            currentGroup = Group(senderId = message.sender.id, isMine = isMine)
            groups.add(currentGroup)
        }
        currentGroup.messages.add(message)
        if (cellTop < currentGroup.minCellTop) currentGroup.minCellTop = cellTop
        if (cellBottom > currentGroup.maxCellBottom) currentGroup.maxCellBottom = cellBottom
    }

    val drawGroups = groups
        .filter { it.messages.isNotEmpty() && !(it.isMine && !showMyAvatar) }
        .sortedByDescending { it.maxCellBottom }

    val result = ArrayList<FloatingAvatarPlacement>(drawGroups.size)
    var maxTopForNext = maxY

    for (group in drawGroups) {
        var avatarTopPx = group.maxCellBottom - avatarSizePx
        // 头像不得超出所属消息组的上下边界，避免贴到别的消息旁边
        if (avatarTopPx < group.minCellTop) avatarTopPx = group.minCellTop
        if (avatarTopPx + avatarSizePx > maxY) avatarTopPx = maxY - avatarSizePx
        if (avatarTopPx + avatarSizePx > maxTopForNext) avatarTopPx = maxTopForNext - avatarSizePx
        if (avatarTopPx < group.minCellTop) avatarTopPx = group.minCellTop

        maxTopForNext = avatarTopPx

        if (avatarTopPx + avatarSizePx <= 0f) continue
        if (avatarTopPx >= maxY) continue

        result.add(
            FloatingAvatarPlacement(
                message = group.messages.first(),
                isMine = group.isMine,
                yPx = avatarTopPx
            )
        )
    }
    return result
}
