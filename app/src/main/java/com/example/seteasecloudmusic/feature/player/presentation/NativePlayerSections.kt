package com.example.seteasecloudmusic.feature.player.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppleMusicExplicitBadge
import com.example.seteasecloudmusic.core.ui.components.AppleMusicHeartIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

/** 播放页长歌名平滑横向跑马灯滚动（短标题保持静止，对齐 AMLL `TextMarquee` 行为）。 */
internal fun Modifier.playerTitleMarquee(): Modifier = basicMarquee(
    iterations = Int.MAX_VALUE,
    repeatDelayMillis = 1600,
    initialDelayMillis = 1200,
    velocity = 28.dp
)

/**
 * 1. 歌词视口层：固定裁切在顶部小封面与底部控制栏之间，内部仅执行垂直位移动画防止遮挡控制栏。
 * 动态进度通过 [lyricsLayerAlpha] 与 [lyricEntryOffsetY] 在 graphicsLayer 阶段延迟读取，避免逐帧重组。
 */
@Composable
internal fun BoxScope.NativePlayerLyricViewport(
    currentPage: NativePlayerPage,
    parsedLyrics: ParsedLyrics,
    activeLineIndex: Int,
    currentPositionMs: Int,
    isPlaying: Boolean,
    isLyricsLoading: Boolean,
    hasTrack: Boolean,
    controlsShown: Boolean,
    horizontalPaddingDp: Dp,
    lyricViewportTopDp: Dp,
    lyricsBottomInsetDp: Dp,
    lyricsLayerAlpha: State<Float>,
    lyricEntryOffsetY: () -> Float,
    onSeek: (Int) -> Unit,
    onToggleControls: () -> Unit,
    onUserActivity: () -> Unit
) {
    Box(
        modifier = Modifier
            .zIndex(0f)
            .fillMaxSize()
            .padding(horizontal = (horizontalPaddingDp - 24.dp).coerceAtLeast(0.dp))
            .padding(top = lyricViewportTopDp, bottom = lyricsBottomInsetDp)
            .clipToBounds()
            .graphicsLayer {
                alpha = lyricsLayerAlpha.value
            }
            .then(
                if (currentPage == NativePlayerPage.LYRIC) Modifier
                else Modifier.clearAndSetSemantics { }
            )
    ) {
        when {
            parsedLyrics.lines.isNotEmpty() -> {
                LyricsColumn(
                    lyrics = parsedLyrics,
                    activeLineIndex = activeLineIndex,
                    currentTimeMs = currentPositionMs,
                    isPlaying = isPlaying,
                    onLineClick = { seekMs ->
                        onUserActivity()
                        onSeek(seekMs)
                    },
                    controlsVisible = controlsShown,
                    onToggleControls = onToggleControls,
                    onUserActivity = onUserActivity,
                    entryTranslationY = lyricEntryOffsetY,
                    horizontalPaddingDp = 24.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }
            isLyricsLoading && hasTrack -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = lyricEntryOffsetY() },
                    contentAlignment = Alignment.Center
                ) {
                    AppLoadingIndicator(
                        color = Color.White.copy(alpha = 0.78f),
                        strokeWidth = 2.8.dp,
                        size = 32.dp
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { translationY = lyricEntryOffsetY() }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onToggleControls
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hasTrack) "暂无歌词" else "未在播放",
                        color = Color.White.copy(alpha = 0.52f),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * 2. 专辑页曲目信息与收藏/更多按钮（切向歌词页时上移并淡出）。
 */
@Composable
internal fun BoxScope.NativePlayerAlbumInfoSection(
    track: Track?,
    isExplicit: Boolean,
    isStarred: Boolean,
    currentPage: NativePlayerPage,
    viewportWidthDp: Dp,
    horizontalPaddingDp: Dp,
    horizontalPaddingPx: Float,
    albumInfoTopPx: Float,
    albumTextOrigin: Offset,
    headerTextOrigin: Offset,
    lyricAnimFraction: () -> Float,
    albumInfoAlpha: State<Float>,
    onToggleStar: (Long) -> Unit,
    onOpenMoreSheet: () -> Unit
) {
    Row(
        modifier = Modifier
            .zIndex(1f)
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset {
                IntOffset(horizontalPaddingPx.roundToInt(), albumInfoTopPx.roundToInt())
            }
            .width(viewportWidthDp - horizontalPaddingDp * 2)
            .height(56.dp)
            .graphicsLayer {
                val offset = appleMusicInfoOffset(
                    albumOrigin = albumTextOrigin,
                    headerOrigin = headerTextOrigin,
                    progress = lyricAnimFraction(),
                    fromAlbum = true
                )
                translationY = offset.y * 0.35f
                alpha = albumInfoAlpha.value
            }
            .then(
                if (currentPage == NativePlayerPage.ALBUM) Modifier
                else Modifier.clearAndSetSemantics { }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .playerTitleMarquee()
                )
                if (isExplicit) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AppleMusicExplicitBadge(size = 15.5.dp)
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = track?.artists?.joinToString(" / ") { it.name }
                    ?.ifBlank { "未知艺术家" }
                    ?: "请选择曲目播放",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = currentPage == NativePlayerPage.ALBUM,
                        onClick = { onToggleStar(track.id) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicHeartIcon(
                    isLiked = isStarred,
                    size = 24.dp,
                    tint = Color.White.copy(alpha = 0.92f)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = currentPage == NativePlayerPage.ALBUM,
                        onClick = onOpenMoreSheet
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicMoreIcon(
                    size = 24.dp,
                    tint = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

/**
 * 3. 歌词页顶部紧凑曲目信息与收藏/更多按钮。
 */
@Composable
internal fun BoxScope.NativePlayerLyricHeaderSection(
    track: Track?,
    isExplicit: Boolean,
    isStarred: Boolean,
    currentPage: NativePlayerPage,
    viewportWidthDp: Dp,
    horizontalPaddingDp: Dp,
    headerTextLeftPx: Float,
    headerTopPx: Float,
    headerCoverSizeDp: Dp,
    lyricAnimFraction: () -> Float,
    headerInfoAlpha: State<Float>,
    onReturnToAlbum: () -> Unit,
    onToggleStar: (Long) -> Unit,
    onOpenMoreSheet: () -> Unit
) {
    val density = LocalDensity.current
    val headerTextWidthDp = viewportWidthDp - with(density) { headerTextLeftPx.toDp() } - horizontalPaddingDp
    Row(
        modifier = Modifier
            .zIndex(1f)
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset {
                IntOffset(headerTextLeftPx.roundToInt(), headerTopPx.roundToInt())
            }
            .width(headerTextWidthDp.coerceAtLeast(1.dp))
            .height(headerCoverSizeDp)
            .graphicsLayer {
                alpha = headerInfoAlpha.value
                translationY = (1f - lyricAnimFraction()) * with(density) { 18.dp.toPx() }
            }
            .then(
                if (currentPage == NativePlayerPage.LYRIC) Modifier
                else Modifier.clearAndSetSemantics { }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = currentPage == NativePlayerPage.LYRIC,
                    onClick = onReturnToAlbum
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = 16.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .playerTitleMarquee()
                )
                if (isExplicit) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AppleMusicExplicitBadge(size = 14.5.dp)
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = track?.artists?.joinToString(" / ") { it.name }
                    ?.ifBlank { "未知艺术家" }
                    ?: "",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 14.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = currentPage == NativePlayerPage.LYRIC,
                        onClick = { onToggleStar(track.id) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicHeartIcon(
                    isLiked = isStarred,
                    size = 23.dp,
                    tint = Color.White.copy(alpha = 0.92f)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = currentPage == NativePlayerPage.LYRIC,
                        onClick = onOpenMoreSheet
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicMoreIcon(
                    size = 23.dp,
                    tint = Color.White.copy(alpha = 0.92f)
                )
            }
        }
    }
}

/**
 * 4. 底部播放控制栏（歌词页无操作时向下收起并淡出隐藏）。
 */
@Composable
internal fun BoxScope.NativePlayerBottomControlsSection(
    controlsShown: Boolean,
    navBarBottomDp: Dp,
    currentPositionMs: Int,
    durationMs: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    isLyricsPage: Boolean,
    hasTrack: Boolean,
    currentAudioQuality: OnlineAudioQuality,
    isLocalTrack: Boolean,
    playbackMode: PlaybackMode,
    onMeasuredHeightChanged: (Int) -> Unit,
    onControlPointerPressed: () -> Unit,
    onAudioQualityClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onToggleLyrics: () -> Unit,
    onTogglePlaybackMode: () -> Unit,
    onQueueClick: () -> Unit,
    onQualityBadgeBoundsChanged: (Rect) -> Unit
) {
    Column(
        modifier = Modifier
            .zIndex(2f)
            .align(Alignment.BottomCenter)
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(bottom = navBarBottomDp + 4.dp)
    ) {
        AnimatedVisibility(
            visible = controlsShown,
            enter = fadeIn(tween(220)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 380f
                ),
                initialOffsetY = { it }
            ),
            exit = fadeOut(tween(220)) + slideOutVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 190f
                ),
                targetOffsetY = { it }
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_controls")
                    .onSizeChanged { sz ->
                        if (sz.height > 0) {
                            onMeasuredHeightChanged(sz.height)
                        }
                    }
                    .pointerInput(Unit) {
                        // 监听任意按下事件以重置歌词页沉浸倒计时，但不消费子控件手势
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.any { it.pressed }) {
                                    onControlPointerPressed()
                                }
                            }
                        }
                    }
            ) {
                AppleMusicPlaybackControls(
                    currentPositionMs = currentPositionMs,
                    durationMs = durationMs,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    isLyricsPage = isLyricsPage,
                    hasTrack = hasTrack,
                    currentAudioQuality = currentAudioQuality,
                    isLocalTrack = isLocalTrack,
                    playbackMode = playbackMode,
                    onAudioQualityClick = onAudioQualityClick,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onToggleLyrics = onToggleLyrics,
                    onTogglePlaybackMode = onTogglePlaybackMode,
                    onQueueClick = onQueueClick,
                    onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                    horizontalPadding = 24.dp
                )
            }
        }
    }
}

/**
 * 5. 顶部收起手势小白条（仅此区域响应下拉与点击收起，避免页面主体误触）。
 */
@Composable
internal fun BoxScope.NativePlayerGrabberBar(
    statusBarTopDp: Dp,
    onClose: () -> Unit,
    onGrabberDragStart: (() -> Unit)?,
    onGrabberDragDelta: ((Float) -> Unit)?,
    onGrabberDragEnd: ((Float) -> Unit)?,
    fallbackScope: CoroutineScope,
    fallbackOffsetY: Animatable<Float, AnimationVector1D>
) {
    Box(
        modifier = Modifier
            .zIndex(3f)
            .align(Alignment.TopCenter)
            .padding(top = statusBarTopDp + 2.dp)
            .size(width = 124.dp, height = 34.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            )
            .pointerInput(onGrabberDragStart, onGrabberDragDelta, onGrabberDragEnd) {
                val velocityTracker = VelocityTracker()
                var localTotalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = {
                        velocityTracker.resetTracking()
                        localTotalDrag = 0f
                        onGrabberDragStart?.invoke()
                    },
                    onVerticalDrag = { change, dragAmount ->
                        velocityTracker.addPointerInputChange(change)
                        change.consume()
                        if (onGrabberDragDelta != null) {
                            onGrabberDragDelta(dragAmount)
                        } else {
                            localTotalDrag = (localTotalDrag + dragAmount).coerceAtLeast(0f)
                            fallbackScope.launch {
                                fallbackOffsetY.snapTo(localTotalDrag)
                            }
                        }
                    },
                    onDragCancel = {
                        if (onGrabberDragEnd != null) {
                            onGrabberDragEnd(0f)
                        } else {
                            fallbackScope.launch {
                                fallbackOffsetY.animateTo(0f, spring(stiffness = 500f))
                            }
                        }
                    },
                    onDragEnd = {
                        val velocityY = velocityTracker.calculateVelocity().y
                        if (onGrabberDragEnd != null) {
                            onGrabberDragEnd(velocityY)
                        } else {
                            // 下拉关闭的距离阈值（120dp）与快速甩动速度阈值（900dp/s）
                            val dismissThresholdPx = 120.dp.toPx()
                            if (localTotalDrag > dismissThresholdPx || velocityY > 900.dp.toPx()) {
                                onClose()
                            } else {
                                fallbackScope.launch {
                                    fallbackOffsetY.animateTo(0f, spring(stiffness = 500f))
                                }
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 顶部半透明胶囊指示条
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 4.5.dp)
                .background(
                    color = Color.White.copy(alpha = 0.34f),
                    shape = RoundedCornerShape(2.25.dp)
                )
        )
    }
}

/**
 * 音质选择弹窗入口（兼容独立渲染/测试调用，默认复用液态玻璃悬浮小弹窗）
 */
@Composable
internal fun AudioQualitySelectionSheet(
    currentQuality: OnlineAudioQuality,
    onSelectQuality: (OnlineAudioQuality) -> Unit,
    onDismiss: () -> Unit
) {
    val visibleState = remember { MutableTransitionState(true) }
    AudioQualityLiquidGlassPopup(
        visibleState = visibleState,
        currentQuality = currentQuality,
        backdrop = LocalGlassBackdrop.current,
        anchorBoundsInRoot = null,
        onSelectQuality = onSelectQuality,
        onDismiss = onDismiss
    )
}
