package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import com.example.seteasecloudmusic.core.model.Track
import kotlinx.coroutines.launch

/** 管理编辑模式下曲目拖拽排序的位移、交换判定与松手回落动画状态。 */
internal class PlaylistDragReorderState(
    val lazyListState: LazyListState,
    val topViewportInsetPx: Float,
    val bottomViewportInsetPx: Float,
    val touchSlopPx: Float,
    private val tracksProvider: () -> List<Track>,
    private val onTracksReordered: (List<Track>) -> Unit,
    private val coroutineScope: kotlinx.coroutines.CoroutineScope
) {
    var draggedTrackId by mutableStateOf<Long?>(null)
    var settlingTrackId by mutableStateOf<Long?>(null)
    var desiredItemTopY by mutableFloatStateOf(0f)
    var rawDesiredItemTopY by mutableFloatStateOf(0f)
    var hasMoved by mutableStateOf(false)
    var totalDragDy by mutableFloatStateOf(0f)
    var dragDirection by mutableIntStateOf(0)
    val settleOffsetY = Animatable(0f)

    fun isDragging(trackId: Long): Boolean = draggedTrackId == trackId

    fun isElevated(trackId: Long): Boolean = draggedTrackId == trackId || settlingTrackId == trackId

    fun translationYFor(trackId: Long): Float {
        return when {
            draggedTrackId == trackId -> {
                if (!hasMoved) return 0f
                val info = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == trackId }
                if (info != null) desiredItemTopY - info.offset else 0f
            }
            settlingTrackId == trackId -> settleOffsetY.value
            else -> 0f
        }
    }

    fun startDrag(trackId: Long): Boolean {
        val info = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == trackId } ?: return false
        settlingTrackId = null
        draggedTrackId = trackId
        rawDesiredItemTopY = info.offset.toFloat()
        desiredItemTopY = info.offset.toFloat()
        hasMoved = false
        totalDragDy = 0f
        dragDirection = 0
        return true
    }

    /** 约束拖拽条目垂直坐标，避免超出列表安全视口或首尾曲目边界。 */
    fun clampDesiredTopY(trackId: Long, candidateTopY: Float): Float {
        val currentTracks = tracksProvider()
        val currentIdx = currentTracks.indexOfFirst { it.id == trackId }
        val layoutInfo = lazyListState.layoutInfo
        val visibleItems = layoutInfo.visibleItemsInfo
        val draggedInfo = visibleItems.firstOrNull { it.key == trackId } ?: return candidateTopY
        if (currentIdx < 0 || currentTracks.isEmpty()) return draggedInfo.offset.toFloat()

        val viewportTopLimit = layoutInfo.viewportStartOffset.toFloat() + topViewportInsetPx
        val viewportBottomLimit = (layoutInfo.viewportEndOffset - bottomViewportInsetPx - draggedInfo.size).toFloat()

        val firstTrackInfo = visibleItems.firstOrNull { it.key == currentTracks.first().id }
        val lastTrackInfo = visibleItems.firstOrNull { it.key == currentTracks.last().id }

        val minTop = when {
            currentIdx == 0 -> draggedInfo.offset.toFloat()
            firstTrackInfo != null -> maxOf(viewportTopLimit, firstTrackInfo.offset.toFloat())
            else -> viewportTopLimit
        }

        val maxTop = when {
            currentIdx == currentTracks.lastIndex -> draggedInfo.offset.toFloat()
            lastTrackInfo != null -> minOf(viewportBottomLimit, (lastTrackInfo.offset + lastTrackInfo.size - draggedInfo.size).toFloat())
            else -> viewportBottomLimit
        }

        return candidateTopY.coerceIn(minTop, maxOf(minTop, maxTop))
    }

    fun onDragMove(trackId: Long, deltaY: Float) {
        if (draggedTrackId != trackId) return
        totalDragDy += deltaY
        rawDesiredItemTopY += deltaY
        if (abs(deltaY) > 0.5f) {
            dragDirection = if (deltaY > 0f) 1 else -1
        }
        // 累计移动超过 touchSlopPx 后才激活拖拽位移，避免轻点误触发排序
        if (!hasMoved) {
            if (abs(totalDragDy) < touchSlopPx) return
            hasMoved = true
            dragDirection = if (totalDragDy > 0f) 1 else -1
        }
        desiredItemTopY = clampDesiredTopY(trackId, rawDesiredItemTopY)
        rawDesiredItemTopY = desiredItemTopY
        trySwap(trackId)
    }

    /** 当拖拽项中心点越过相邻曲目中线时实时交换列表顺序。 */
    fun trySwap(trackId: Long) {
        if (draggedTrackId != trackId || !hasMoved) return
        val currentTracks = tracksProvider()
        val currentIdx = currentTracks.indexOfFirst { it.id == trackId }
        if (currentIdx < 0) return

        val visibleItems = lazyListState.layoutInfo.visibleItemsInfo
        val draggedInfo = visibleItems.firstOrNull { it.key == trackId } ?: return
        val draggedCenter = desiredItemTopY + draggedInfo.size / 2f

        if (currentIdx < currentTracks.lastIndex) {
            val nextTrack = currentTracks[currentIdx + 1]
            val nextInfo = visibleItems.firstOrNull { it.key == nextTrack.id }
            if (nextInfo != null && draggedInfo.index < nextInfo.index && draggedCenter > nextInfo.offset + nextInfo.size * 0.5f) {
                val mutable = currentTracks.toMutableList()
                mutable[currentIdx] = nextTrack
                mutable[currentIdx + 1] = currentTracks[currentIdx]
                onTracksReordered(mutable)
                return
            }
        }

        if (currentIdx > 0) {
            val prevTrack = currentTracks[currentIdx - 1]
            val prevInfo = visibleItems.firstOrNull { it.key == prevTrack.id }
            if (prevInfo != null && prevInfo.index < draggedInfo.index && draggedCenter < prevInfo.offset + prevInfo.size * 0.5f) {
                val mutable = currentTracks.toMutableList()
                mutable[currentIdx] = prevTrack
                mutable[currentIdx - 1] = currentTracks[currentIdx]
                onTracksReordered(mutable)
                return
            }
        }
    }

    /** 结束拖拽并播放松手回落弹簧动画。 */
    fun endDrag(trackId: Long) {
        if (draggedTrackId != trackId) return
        val currentTranslation = translationYFor(trackId)
        draggedTrackId = null
        hasMoved = false
        totalDragDy = 0f
        dragDirection = 0
        if (abs(currentTranslation) > 0.5f) {
            settlingTrackId = trackId
            coroutineScope.launch {
                try {
                    settleOffsetY.snapTo(currentTranslation)
                    settleOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy, // 松手回落阻尼比（无回弹）
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                } finally {
                    if (settlingTrackId == trackId) {
                        settlingTrackId = null
                    }
                }
            }
        }
    }
}

/** 创建拖拽排序状态并驱动接近列表上下边界时的自动滚动循环。 */
@Composable
internal fun rememberPlaylistDragReorderState(
    lazyListState: LazyListState,
    tracks: List<Track>,
    topViewportInsetPx: Float,
    bottomViewportInsetPx: Float,
    onTracksReordered: (List<Track>) -> Unit
): PlaylistDragReorderState {
    val coroutineScope = rememberCoroutineScope()
    val tracksState = rememberUpdatedState(tracks)
    val onReorderState = rememberUpdatedState(onTracksReordered)
    val density = LocalDensity.current
    val edgeZonePx = with(density) { 56.dp.toPx() } // 列表上下边界自动滚动触发区高度（dp）
    val touchSlopPx = with(density) { 4.dp.toPx() } // 拖拽排序起手位移阈值（dp，越小越灵敏）
    val maxScrollSpeedPxPerSec = with(density) { 800.dp.toPx() } // 边界自动滚动基准最大速率（dp/s）

    val state = remember(lazyListState, coroutineScope, topViewportInsetPx, bottomViewportInsetPx, touchSlopPx) {
        PlaylistDragReorderState(
            lazyListState = lazyListState,
            topViewportInsetPx = topViewportInsetPx,
            bottomViewportInsetPx = bottomViewportInsetPx,
            touchSlopPx = touchSlopPx,
            tracksProvider = { tracksState.value },
            onTracksReordered = { reordered -> onReorderState.value(reordered) },
            coroutineScope = coroutineScope
        )
    }

    LaunchedEffect(state.draggedTrackId, state.hasMoved) {
        val activeId = state.draggedTrackId ?: return@LaunchedEffect
        if (!state.hasMoved) return@LaunchedEffect
        var lastFrameTimeNanos = 0L
        while (state.draggedTrackId == activeId && state.hasMoved) {
            withFrameNanos { frameTimeNanos ->
                val dtSec = if (lastFrameTimeNanos == 0L) {
                    0.016f
                } else {
                    // 帧时间步长钳位在 1ms..50ms，避免卡顿后单帧滚动过冲
                    ((frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastFrameTimeNanos = frameTimeNanos

                val currentTracks = tracksState.value
                val currentIdx = currentTracks.indexOfFirst { it.id == activeId }
                val layoutInfo = lazyListState.layoutInfo
                val draggedInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == activeId }
                if (draggedInfo != null && currentIdx >= 0 && currentTracks.isNotEmpty()) {
                    val beforePadding = -layoutInfo.viewportStartOffset.toFloat()
                    val viewportHeight = (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset).toFloat()
                    val topBound = topViewportInsetPx
                    val bottomBound = (viewportHeight - bottomViewportInsetPx).coerceAtLeast(topBound + 1f)
                    // 自动滚动触发区高度上限为可用视口高度的 25%
                    val effectiveEdge = minOf(edgeZonePx, (bottomBound - topBound) * 0.25f).coerceAtLeast(1f)

                    val itemScreenTop = beforePadding + state.desiredItemTopY
                    val itemScreenBottom = itemScreenTop + draggedInfo.size

                    var scrollDelta = 0f
                    if (state.dragDirection < 0 && currentIdx > 0 && itemScreenTop < topBound + effectiveEdge) {
                        val firstTrackInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == currentTracks.first().id }
                        val maxUpScroll = if (firstTrackInfo != null) {
                            (topBound - (beforePadding + firstTrackInfo.offset)).coerceAtLeast(0f)
                        } else {
                            Float.POSITIVE_INFINITY
                        }
                        if (maxUpScroll > 0.5f && lazyListState.canScrollBackward) {
                            // 越贴近或越过边界速率因子越高，上限 1.5 倍基准速率
                            val factor = (((topBound + effectiveEdge) - itemScreenTop) / effectiveEdge).coerceIn(0f, 1.5f)
                            scrollDelta = (-maxScrollSpeedPxPerSec * factor * dtSec).coerceAtLeast(-maxUpScroll)
                        }
                    } else if (state.dragDirection > 0 && currentIdx < currentTracks.lastIndex && itemScreenBottom > bottomBound - effectiveEdge) {
                        val lastTrackInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.key == currentTracks.last().id }
                        val maxDownScroll = if (lastTrackInfo != null) {
                            ((beforePadding + lastTrackInfo.offset + lastTrackInfo.size) - bottomBound).coerceAtLeast(0f)
                        } else {
                            Float.POSITIVE_INFINITY
                        }
                        if (maxDownScroll > 0.5f && lazyListState.canScrollForward) {
                            val factor = ((itemScreenBottom - (bottomBound - effectiveEdge)) / effectiveEdge).coerceIn(0f, 1.5f)
                            scrollDelta = (maxScrollSpeedPxPerSec * factor * dtSec).coerceAtMost(maxDownScroll)
                        }
                    }

                    if (scrollDelta != 0f) {
                        lazyListState.dispatchRawDelta(scrollDelta)
                    }
                    state.desiredItemTopY = state.clampDesiredTopY(activeId, state.rawDesiredItemTopY)
                    state.rawDesiredItemTopY = state.desiredItemTopY
                    state.trySwap(activeId)
                }
            }
        }
    }

    return state
}

/**
 * 编辑模式下右侧拖拽把手区域的纵向排序手势修饰符。
 * 命中右侧热区按下后立即捕获指针，不经由长按延时，避免与列表纵向滚动冲突。
 */
@Composable
internal fun Modifier.playlistReorderGesture(
    state: PlaylistDragReorderState,
    enabled: Boolean
): Modifier {
    if (!enabled) return this
    val handleZoneWidthPx = with(LocalDensity.current) { 64.dp.toPx() } // 右侧拖拽把手命中热区宽度（dp）
    return this.pointerInput(state, enabled) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.position.x < size.width - handleZoneWidthPx) return@awaitEachGesture
            if (down.position.y < state.topViewportInsetPx || down.position.y > size.height - state.bottomViewportInsetPx) {
                return@awaitEachGesture
            }

            val layoutInfo = state.lazyListState.layoutInfo
            val pointerOffsetInItemSpace = down.position.y + layoutInfo.viewportStartOffset
            val hitItem = layoutInfo.visibleItemsInfo.firstOrNull {
                it.key is Long && pointerOffsetInItemSpace >= it.offset && pointerOffsetInItemSpace <= it.offset + it.size
            } ?: return@awaitEachGesture

            val trackId = hitItem.key as Long
            down.consume()
            if (!state.startDrag(trackId)) return@awaitEachGesture

            var lastPointerY = down.position.y
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val pointerChange = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                        ?: break
                    if (!pointerChange.pressed) {
                        pointerChange.consume()
                        break
                    }
                    pointerChange.consume()
                    val deltaY = pointerChange.position.y - lastPointerY
                    lastPointerY = pointerChange.position.y
                    if (deltaY != 0f) {
                        state.onDragMove(trackId, deltaY)
                    }
                }
            } finally {
                state.endDrag(trackId)
            }
        }
    }
}
