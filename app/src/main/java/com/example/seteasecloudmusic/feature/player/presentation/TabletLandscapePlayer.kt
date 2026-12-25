package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppleMusicLyricsToggleIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicPlaybackModeIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicQueueIcon
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.max
import kotlin.math.min

internal data class TabletLandscapeMetrics(
    val infoSideWidthDp: Float,
    val playerSideWidthDp: Float,
    val columnWidthDp: Float,
    val infoCenterXShownDp: Float,
    val infoCenterXHiddenDp: Float,
    val lyricEndPaddingDp: Float,
    val lyricHorizontalPaddingDp: Float,
    val lyricFontSizeSp: Float,
    val bottomBarHorizontalPaddingDp: Float,
    val bottomBarItemGapDp: Float,
    val isCompactHeight: Boolean
)

/**
 * 参照 `applemusic-like-lyrics` 计算大屏横屏布局尺寸与比例：
 * - 左栏 0.45fr，右栏 0.55fr
 * - 封面与控制区同宽：`min(50vh, 38vw)`（高度 <= 1000 时 `min(45vh, 38vw)`）
 * - 隐藏歌词时左栏平移至屏宽中点
 * - 歌词右内边距：大屏 15%，常规屏 8%
 */
internal fun computeTabletLandscapeMetrics(widthDp: Float, heightDp: Float): TabletLandscapeMetrics {
    val safeW = widthDp.coerceAtLeast(1f)
    val safeH = heightDp.coerceAtLeast(1f)
    val infoSideW = safeW * 0.45f
    val playerSideW = safeW * 0.55f
    val isExtraLarge = safeW > 1600f && safeH > 1000f
    val isCompactHeight = safeH <= 768f

    val maxCoverByAspect = min(
        safeH * (if (safeH > 1000f) 0.50f else 0.45f),
        safeW * 0.38f
    )
    val verticalReserve = if (isCompactHeight) 356f else 390f
    val availableForCover = (safeH - verticalReserve).coerceAtLeast(180f)
    val columnWidth = min(maxCoverByAspect, availableForCover).coerceAtLeast(160f)

    val lyricEndPadding = playerSideW * (if (isExtraLarge) 0.15f else 0.08f)
    val lyricInnerPadding = 24f
    val lyricTextWidth = (playerSideW - lyricEndPadding - lyricInnerPadding * 2f).coerceAtLeast(120f)
    val fontSize = min(
        max(safeH * 0.045f, safeW * 0.026f),
        lyricTextWidth * 0.072f
    ).coerceIn(28f, 44f)

    return TabletLandscapeMetrics(
        infoSideWidthDp = infoSideW,
        playerSideWidthDp = playerSideW,
        columnWidthDp = columnWidth,
        infoCenterXShownDp = infoSideW * 0.5f,
        infoCenterXHiddenDp = safeW * 0.5f,
        lyricEndPaddingDp = lyricEndPadding,
        lyricHorizontalPaddingDp = lyricInnerPadding,
        lyricFontSizeSp = fontSize,
        bottomBarHorizontalPaddingDp = if (isExtraLarge) 56f else 32f,
        bottomBarItemGapDp = if (isExtraLarge) 52f else 28f,
        isCompactHeight = isCompactHeight
    )
}

private val TabletLandscapeEaseInOut = CubicBezierEasing(0.5f, 0f, 0.5f, 1f)

/**
 * 大屏/平板及折叠屏展开横屏播放器：
 * - 专辑模式：封面 + 控制栏（歌名、进度、播放键、音量）与顶部小白条整体水平居中
 * - 歌词模式：左栏平滑移至 `0.45fr` 区域居中，右侧 `0.55fr` 淡入全高歌词并垂直居中对齐封面中线
 * - 底部极简功能栏：左下角切换播放模式，右下角歌词开关 / 待播清单
 */
@Composable
internal fun TabletLandscapePlayerLayout(
    state: PlaybackState,
    lyrics: ParsedLyrics,
    quality: OnlineAudioQuality,
    isLyricsLoading: Boolean,
    isLocalTrack: Boolean,
    isStarred: Boolean,
    isExplicit: Boolean,
    isLyricsPage: Boolean,
    artworkAlpha: State<Float>,
    contentAlpha: State<Float>?,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Int) -> Unit,
    onQuality: () -> Unit,
    onQueue: () -> Unit,
    onToggleStar: (Long) -> Unit,
    onToggleMode: () -> Unit,
    onToggleLyrics: () -> Unit,
    onMore: () -> Unit,
    onQualityBadgeBoundsChanged: ((Rect) -> Unit)?,
    onUserActivity: () -> Unit,
    onArtworkBoundsChanged: (Rect) -> Unit,
    onArtworkCornerRadiusChanged: (Dp) -> Unit,
    onArtworkShadowChanged: (Dp) -> Unit,
    onArtworkTrackTopChanged: (Boolean) -> Unit,
    onGrabberDragStart: (() -> Unit)?,
    onGrabberDragDelta: ((Float) -> Unit)?,
    onGrabberDragEnd: ((Float) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val sharedBackground = LocalPlayerBackdrop.current
    val sharedArtwork = LocalPlayerArtwork.current
    val density = LocalDensity.current
    val track = state.currentTrack
    val playing = state.status == PlayerStatus.PLAYING
    val buffering = state.status == PlayerStatus.BUFFERING
    val isPlaybackActive = playing || buffering

    val lyricPresence by animateFloatAsState(
        targetValue = if (isLyricsPage) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = TabletLandscapeEaseInOut),
        label = "tabletLandscapeSlide"
    )
    val lyricAlpha by animateFloatAsState(
        targetValue = if (isLyricsPage) 1f else 0f,
        animationSpec = if (isLyricsPage) {
            tween(durationMillis = 500, delayMillis = 250, easing = TabletLandscapeEaseInOut)
        } else {
            tween(durationMillis = 250, easing = TabletLandscapeEaseInOut)
        },
        label = "tabletLandscapeLyricAlpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (sharedBackground == null) Color(0xFF101014) else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    ) {
        if (sharedBackground == null) {
            PlayerBackdrop(
                track = track,
                isPlaying = isPlaybackActive,
                lyricsMix = lyricAlpha
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .testTag("player_two_column")
                .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
                .graphicsLayer {
                    val alphaVal = contentAlpha?.value ?: 1f
                    alpha = alphaVal
                    compositingStrategy = if (alphaVal < 0.999f) {
                        CompositingStrategy.ModulateAlpha
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .windowInsetsPadding(WindowInsets.displayCutout)
        ) {
            val metrics = computeTabletLandscapeMetrics(maxWidth.value, maxHeight.value)
            val columnWidthDp = metrics.columnWidthDp.dp
            val bottomBarHeightDp = if (metrics.isCompactHeight) 48.dp else 56.dp
            val bottomBarPaddingBottomDp = if (metrics.isCompactHeight) 8.dp else 14.dp
            val mainAreaHeightDp = (maxHeight - bottomBarHeightDp - bottomBarPaddingBottomDp).coerceAtLeast(1.dp)

            var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
            var coverCenterYInRoot by remember { mutableStateOf<Dp?>(null) }
            var lyricPaneTopInRoot by remember { mutableStateOf<Dp?>(null) }

            val targetLeftDp = (if (isLyricsPage) metrics.infoCenterXShownDp else metrics.infoCenterXHiddenDp).dp - columnWidthDp / 2
            val currentLeftDp = mix(metrics.infoCenterXHiddenDp, metrics.infoCenterXShownDp, lyricPresence).dp - columnWidthDp / 2

            val playbackScale by rememberAppleMusicPlaybackScale(isPlaybackActive)
            val coverCornerRadius = if (columnWidthDp < 280.dp) 14.dp else 18.dp
            val shadowRadiusDp = if (isPlaybackActive) 28.dp else 20.dp
            val coverShape = remember(coverCornerRadius) { RoundedCornerShape(coverCornerRadius) }
            val shadowOffsetYPx = with(density) { (if (isPlaybackActive) 12.dp else 8.dp).toPx() }
            val shadowBlurPx = with(density) { (if (isPlaybackActive) 28.dp else 18.dp).toPx() }
            val shadowAlpha = if (isPlaybackActive) 0.28f else 0.22f
            val coverCornerPx = with(density) { coverCornerRadius.toPx() }
            val shadowPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
            val shadowBlurCache = remember { floatArrayOf(-1f) }

            SideEffect {
                onArtworkCornerRadiusChanged(coverCornerRadius)
                onArtworkShadowChanged(shadowRadiusDp)
                onArtworkTrackTopChanged(false)
            }

            Box(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { rootOriginInWindow = it.positionInRoot() }
            ) {
                // 右侧歌词列（0.55fr，显示歌词时淡入，高亮行居中对齐封面中心）
                if (lyricAlpha > 0.001f || isLyricsPage) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = metrics.infoSideWidthDp.dp)
                            .width(metrics.playerSideWidthDp.dp)
                            .height(mainAreaHeightDp)
                            .padding(top = 12.dp, end = metrics.lyricEndPaddingDp.dp)
                            .onGloballyPositioned { coords ->
                                val relTopPx = coords.positionInRoot().y - rootOriginInWindow.y
                                val relTopDp = with(density) { relTopPx.toDp() }
                                if (lyricPaneTopInRoot != relTopDp) lyricPaneTopInRoot = relTopDp
                            }
                            .graphicsLayer { alpha = lyricAlpha }
                            .then(
                                if (isLyricsPage) Modifier else Modifier.clearAndSetSemantics { }
                            )
                    ) {
                        val paneHeightDp = maxHeight
                        val coverRelTop = coverCenterYInRoot
                        val paneRelTop = lyricPaneTopInRoot
                        val alignAnchorDp = if (coverRelTop != null && paneRelTop != null) {
                            (coverRelTop - paneRelTop).coerceIn(paneHeightDp * 0.22f, paneHeightDp * 0.62f)
                        } else {
                            paneHeightDp * 0.36f
                        }
                        val edgeFadeDp = (paneHeightDp * 0.10f).coerceIn(28.dp, 88.dp)

                        when {
                            lyrics.lines.isNotEmpty() -> {
                                val activeIndex = lyrics.lines
                                    .indexOfLast { it.startTime <= state.currentPositionMs }
                                    .coerceAtLeast(0)
                                LyricsColumn(
                                    lyrics = lyrics,
                                    activeLineIndex = activeIndex,
                                    currentTimeMs = state.currentPositionMs,
                                    isPlaying = playing,
                                    onLineClick = { seekMs ->
                                        onUserActivity()
                                        onSeek(seekMs)
                                    },
                                    controlsVisible = true,
                                    onUserActivity = onUserActivity,
                                    anchorTopDp = alignAnchorDp,
                                    topPaddingDp = alignAnchorDp,
                                    topFadeDp = edgeFadeDp,
                                    bottomFadeDp = edgeFadeDp,
                                    mainFontSizeSp = metrics.lyricFontSizeSp,
                                    horizontalPaddingDp = metrics.lyricHorizontalPaddingDp.dp,
                                    alignActiveLineToCenter = true,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            isLyricsLoading && track != null -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    AppLoadingIndicator(color = Color.White.copy(alpha = 0.78f))
                                }
                            }

                            else -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (track == null) "选择一首音乐，开始聆听" else "暂无歌词",
                                        color = Color.White.copy(alpha = 0.45f),
                                        fontSize = 18.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // 左栏整组（小白条 + 正方形封面 + 歌曲信息与控制栏），隐藏歌词时平滑居中
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = currentLeftDp)
                        .width(columnWidthDp)
                        .height(mainAreaHeightDp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.weight(1f))

                    PlayerGrabberBar(
                        onClose = onClose,
                        onGrabberDragStart = onGrabberDragStart,
                        onGrabberDragDelta = onGrabberDragDelta,
                        onGrabberDragEnd = onGrabberDragEnd,
                        pillWidth = 44.dp,
                        pillAlpha = 0.42f,
                        dismissThresholdDp = 80.dp
                    )

                    Spacer(Modifier.height(if (metrics.isCompactHeight) 8.dp else 14.dp))

                    Box(
                        modifier = Modifier
                            .size(columnWidthDp)
                            .testTag("player_media")
                            .onGloballyPositioned { coords ->
                                val bounds = coords.boundsInRoot()
                                val centerYRelPx = bounds.center.y - rootOriginInWindow.y
                                val centerYRelDp = with(density) { centerYRelPx.toDp() }
                                if (coverCenterYInRoot != centerYRelDp) coverCenterYInRoot = centerYRelDp
                                val settledLeftPx = rootOriginInWindow.x + with(density) { targetLeftDp.toPx() }
                                val settledBounds = Rect(
                                    left = settledLeftPx,
                                    top = bounds.top,
                                    right = settledLeftPx + bounds.width,
                                    bottom = bounds.bottom
                                )
                                onArtworkBoundsChanged(settledBounds)
                            }
                            .graphicsLayer {
                                scaleX = playbackScale
                                scaleY = playbackScale
                                alpha = artworkAlpha.value
                            }
                            .playerSoftCoverShadow(
                                paint = shadowPaint,
                                lastBlurPx = shadowBlurCache,
                                cornerRadiusPx = { coverCornerPx },
                                blurRadiusPx = { shadowBlurPx },
                                offsetYPx = { shadowOffsetYPx },
                                alpha = { shadowAlpha }
                            )
                            .graphicsLayer {
                                shape = coverShape
                                clip = true
                            }
                            .background(PlayerArtworkPlaceholderColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = track != null,
                                onClick = {
                                    onUserActivity()
                                    onToggleLyrics()
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        PlayerCoverArtwork(
                            track = track,
                            sharedArtwork = sharedArtwork,
                            placeholderCornerRadius = coverCornerRadius
                        )
                    }

                    Spacer(Modifier.height(if (metrics.isCompactHeight) 14.dp else 22.dp))

                    // 封面下方控制列（与封面严格等宽）
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("player_controls")
                    ) {
                        PlayerTrackInfoRow(
                            track = track,
                            isStarred = isStarred,
                            isExplicit = isExplicit,
                            titleFontSizeSp = if (metrics.isCompactHeight) 19f else 22f,
                            artistFontSizeSp = if (metrics.isCompactHeight) 15f else 17f,
                            titleClickable = true,
                            onTitleClick = {
                                if (isLyricsPage) {
                                    onUserActivity()
                                    onToggleLyrics()
                                }
                            },
                            onToggleStar = { track?.let { onToggleStar(it.id) } },
                            onMore = onMore,
                            emptyArtistPlaceholder = "从音乐库中挑选喜欢的音乐",
                            actionButtonSize = 40.dp,
                            modifier = Modifier.testTag("player_track_caption")
                        )

                        Spacer(Modifier.height(if (metrics.isCompactHeight) 10.dp else 16.dp))

                        AppleMusicProgressSlider(
                            currentPositionMs = state.currentPositionMs,
                            durationMs = state.durationMs,
                            isPlaying = playing,
                            isBuffering = buffering,
                            hasTrack = track != null,
                            currentAudioQuality = quality,
                            isLocalTrack = isLocalTrack,
                            onAudioQualityClick = onQuality,
                            onSeekTo = onSeek,
                            onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                            trackKey = track?.id
                        )

                        Spacer(Modifier.height(if (metrics.isCompactHeight) 8.dp else 14.dp))

                        AppleMusicMainTransportButtons(
                            isPlaying = playing,
                            isBuffering = buffering,
                            hasTrack = track != null,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            rowHeight = if (metrics.isCompactHeight) 58.dp else 68.dp
                        )

                        Spacer(Modifier.height(if (metrics.isCompactHeight) 6.dp else 12.dp))

                        AppleMusicVolumeSlider()
                    }

                    Spacer(Modifier.weight(1f))
                }

                // 底部极简功能栏：左下角切换播放模式，右下角歌词开关 / 待播清单
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = metrics.bottomBarHorizontalPaddingDp.dp,
                            end = metrics.bottomBarHorizontalPaddingDp.dp,
                            bottom = bottomBarPaddingBottomDp
                        )
                        .height(bottomBarHeightDp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TabletBottomModeButton(
                        hasTrack = track != null,
                        playbackMode = state.playbackMode,
                        onClick = onToggleMode
                    )
                    Spacer(Modifier.weight(1f))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(metrics.bottomBarItemGapDp.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TabletBottomLyricsButton(
                            isLyricsPage = isLyricsPage,
                            hasTrack = track != null,
                            onClick = onToggleLyrics
                        )
                        TabletBottomQueueButton(onClick = onQueue)
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletBottomLyricsButton(
    isLyricsPage: Boolean,
    hasTrack: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = "歌词" }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = hasTrack,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AppleMusicLyricsToggleIcon(
            isActive = isLyricsPage,
            buttonSize = 44.dp,
            iconSize = 23.dp,
            inactiveTint = if (hasTrack) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.28f)
        )
    }
}

@Composable
private fun TabletBottomModeButton(
    hasTrack: Boolean,
    playbackMode: PlaybackMode,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = "切换播放模式" }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = hasTrack,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AppleMusicPlaybackModeIcon(
            mode = playbackMode,
            size = 24.dp,
            tint = if (hasTrack) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = 0.28f)
        )
    }
}

@Composable
private fun TabletBottomQueueButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = "待播清单" }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        AppleMusicQueueIcon(
            size = 20.dp,
            tint = Color.White.copy(alpha = 0.62f)
        )
    }
}
