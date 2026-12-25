package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 统一竖屏播放器尺寸参数（同时覆盖手机竖屏、大/中折叠外屏与平板/折叠展开竖屏）。
 *
 * - 手机与折叠外屏（`width < 540.dp`）：保持 `24.dp` 贴边安全距，不收窄内容列，便于单手操作。
 * - 平板与大/中折叠展开竖屏（`width >= 540.dp`）：内容框架上限收束在 `600.dp` 并居中，
 *   避免较方屏幕下封面与控制栏横向发胖，同时适度放大封面圆角、歌词小封面与字号。
 */
internal data class PortraitPlayerMetrics(
    val isTabletScale: Boolean,
    val maxFrameWidthDp: Float,
    val innerHorizontalPaddingDp: Float,
    val contentFrameWidthDp: Float,
    val totalHorizontalPaddingDp: Float,
    val headerCoverSizeDp: Float,
    val normalCornerRadiusDp: Float,
    val headerCornerRadiusDp: Float,
    val albumTitleFontSizeSp: Float,
    val albumArtistFontSizeSp: Float,
    val headerTitleFontSizeSp: Float,
    val headerArtistFontSizeSp: Float,
    val lyricFontSizeSp: Float
)

internal fun computePortraitPlayerMetrics(widthDp: Float, heightDp: Float): PortraitPlayerMetrics {
    val safeW = widthDp.coerceAtLeast(1f)
    val safeH = heightDp.coerceAtLeast(1f)
    val isTabletScale = safeW >= 540f
    val maxFrameWidth = 600f
    val innerPadding = 24f
    val frameWidth = min(safeW, maxFrameWidth)
    val totalHorizontalPadding = (safeW - frameWidth) * 0.5f + innerPadding
    return PortraitPlayerMetrics(
        isTabletScale = isTabletScale,
        maxFrameWidthDp = maxFrameWidth,
        innerHorizontalPaddingDp = innerPadding,
        contentFrameWidthDp = frameWidth,
        totalHorizontalPaddingDp = totalHorizontalPadding,
        headerCoverSizeDp = if (isTabletScale) 72f else 54f,
        normalCornerRadiusDp = if (isTabletScale) 18f else 14f,
        headerCornerRadiusDp = if (isTabletScale) 10f else 8f,
        albumTitleFontSizeSp = if (isTabletScale) 23f else 21f,
        albumArtistFontSizeSp = if (isTabletScale) 17.5f else 17f,
        headerTitleFontSizeSp = if (isTabletScale) 19f else 16.5f,
        headerArtistFontSizeSp = if (isTabletScale) 15.5f else 14.5f,
        lyricFontSizeSp = if (isTabletScale) {
            max(safeH * 0.028f, frameWidth * 0.056f).coerceIn(32f, 38f)
        } else {
            30f
        }
    )
}

/**
 * 统一竖屏自适应播放器（合并手机竖屏、折叠外屏与平板/折叠展开竖屏）：
 * - 专辑页：顶部小白条 + 居中大封面 + 曲目信息行 + 完整控制区（进度 → 播放键 → 音量 → 底部功能栏）
 * - 歌词页：封面弹性缩放飞至左上角 + 右侧紧凑曲目信息 + 居中限宽歌词视口 + 可自动隐藏的完整控制区
 */
@Composable
internal fun PortraitPlayerLayout(
    playbackState: PlaybackState,
    parsedLyrics: ParsedLyrics,
    currentAudioQuality: OnlineAudioQuality,
    currentPage: NativePlayerPage,
    isLyricsLoading: Boolean,
    isLocalTrack: Boolean,
    isStarred: Boolean,
    isExplicit: Boolean,
    lyricsControlsVisible: Boolean,
    artworkAlpha: State<Float>,
    contentAlpha: State<Float>?,
    backgroundAlpha: State<Float>?,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Int) -> Unit,
    onToggleStar: (Long) -> Unit,
    onToggleMode: () -> Unit,
    onToggleLyrics: () -> Unit,
    onReturnToAlbum: () -> Unit,
    onAudioQualityClick: () -> Unit,
    onQueueClick: () -> Unit,
    onMoreClick: () -> Unit,
    onToggleLyricsControls: () -> Unit,
    onUserActivity: () -> Unit,
    onControlPointerPressed: () -> Unit,
    onArtworkBoundsChanged: (Rect) -> Unit,
    onArtworkCornerRadiusChanged: (Dp) -> Unit,
    onArtworkShadowChanged: (Dp) -> Unit,
    onArtworkTrackTopChanged: (Boolean) -> Unit,
    onQualityBadgeBoundsChanged: (Rect) -> Unit,
    onGrabberDragStart: (() -> Unit)?,
    onGrabberDragDelta: ((Float) -> Unit)?,
    onGrabberDragEnd: ((Float) -> Unit)?
) {
    val currentPosition = playbackState.currentPositionMs
    val isPlaying = playbackState.status == PlayerStatus.PLAYING
    val isBuffering = playbackState.status == PlayerStatus.BUFFERING
    val isPlaybackActive = isPlaying || isBuffering
    val track = playbackState.currentTrack
    val hasTrack = track != null

    val activeLineIndex = remember(parsedLyrics, currentPosition) {
        if (parsedLyrics.lines.isEmpty()) -1
        else parsedLyrics.lines.indexOfLast { it.startTime <= currentPosition }.coerceAtLeast(0)
    }

    // 专辑页 <-> 歌词页连续可逆弹簧动画进度（0f = 专辑页，1f = 歌词页）
    val lyricAnimFraction = remember {
        Animatable(if (currentPage == NativePlayerPage.LYRIC) 1f else 0f)
    }
    LaunchedEffect(currentPage) {
        lyricAnimFraction.animateTo(
            targetValue = if (currentPage == NativePlayerPage.LYRIC) 1f else 0f,
            animationSpec = appleMusicLyricSpring()
        )
    }

    val playbackScale = rememberAppleMusicPlaybackScale(isPlaying = isPlaybackActive)
    val albumInfoAlpha = remember { derivedStateOf { appleMusicAlbumInfoAlpha(lyricAnimFraction.value) } }
    val headerInfoAlpha = remember { derivedStateOf { appleMusicHeaderInfoAlpha(lyricAnimFraction.value) } }
    val lyricsLayerAlpha = remember { derivedStateOf { appleMusicLyricsAlpha(lyricAnimFraction.value) } }
    val showAlbumInfo by remember { derivedStateOf { albumInfoAlpha.value > 0.001f } }
    val showHeaderInfo by remember { derivedStateOf { headerInfoAlpha.value > 0.001f } }
    val showLyricsLayer by remember { derivedStateOf { lyricsLayerAlpha.value > 0.001f } }
    val pastLyricMidpoint by remember { derivedStateOf { lyricAnimFraction.value > 0.5f } }

    val fallbackScope = rememberCoroutineScope()
    val fallbackOffsetY = remember { Animatable(0f) }
    val density = LocalDensity.current
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .testTag("player_stacked")
            .semantics { stateDescription = if (currentPage == NativePlayerPage.LYRIC) "歌词" else "专辑" }
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                if (rootOriginInWindow != pos) rootOriginInWindow = pos
            }
            .offset { IntOffset(0, fallbackOffsetY.value.roundToInt()) }
    ) {
        val viewportWidthDp = maxWidth
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val metrics = computePortraitPlayerMetrics(maxWidth.value, maxHeight.value)

        val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val statusBarTopDp = with(density) { statusBarTopPx.toDp() }
        val navBarBottomDp = with(density) { navBarBottomPx.toDp() }

        var measuredControlsHeightPx by remember {
            mutableIntStateOf(with(density) { 232.dp.roundToPx() })
        }

        val horizontalPaddingDp = metrics.totalHorizontalPaddingDp.dp
        val horizontalPaddingPx = with(density) { horizontalPaddingDp.toPx() }
        val innerHorizontalPaddingDp = metrics.innerHorizontalPaddingDp.dp
        val grabberRegionHeightPx = with(density) { 36.dp.toPx() }

        // 专辑页歌曲信息行位置（位于底部控制区上方 18dp）
        val albumInfoHeightPx = with(density) { (if (metrics.isTabletScale) 62.dp else 56.dp).toPx() }
        val albumInfoBottomGapPx = with(density) { 18.dp.toPx() }
        val controlsBottomPaddingPx = navBarBottomPx + with(density) { 4.dp.toPx() }
        val controlsTotalOccupiedPx = measuredControlsHeightPx + controlsBottomPaddingPx
        val lyricsControlsViewportBottomPx = controlsTotalOccupiedPx + with(density) { 10.dp.toPx() }
        val albumInfoTopPx = (maxHeightPx - controlsTotalOccupiedPx - albumInfoBottomGapPx - albumInfoHeightPx)
            .coerceAtLeast(statusBarTopPx + grabberRegionHeightPx + with(density) { 120.dp.toPx() })

        // 专辑页大封面几何边界（在顶栏与曲目信息之间垂直居中）
        val coverBandTopPx = statusBarTopPx + grabberRegionHeightPx + with(density) { 8.dp.toPx() }
        val coverBandBottomPx = (albumInfoTopPx - with(density) { 22.dp.toPx() }).coerceAtLeast(coverBandTopPx + 1f)
        val maxCoverSizePx = min(
            (maxWidthPx - horizontalPaddingPx * 2f).coerceAtLeast(1f),
            (coverBandBottomPx - coverBandTopPx).coerceAtLeast(1f)
        )
        val normalCoverLeftPx = (maxWidthPx - maxCoverSizePx) * 0.5f
        val normalCoverTopPx = coverBandTopPx + ((coverBandBottomPx - coverBandTopPx - maxCoverSizePx) * 0.5f).coerceAtLeast(0f)
        val normalBounds = Rect(
            left = normalCoverLeftPx,
            top = normalCoverTopPx,
            right = normalCoverLeftPx + maxCoverSizePx,
            bottom = normalCoverTopPx + maxCoverSizePx
        )

        // 歌词页顶部小封面几何边界（手机 54dp / 平板与展开竖屏 72dp）
        val headerCoverSizeDp = metrics.headerCoverSizeDp.dp
        val headerCoverSizePx = with(density) { headerCoverSizeDp.toPx() }
        val headerTopPx = statusBarTopPx + grabberRegionHeightPx + with(density) { 4.dp.toPx() }
        val headerBounds = Rect(
            left = horizontalPaddingPx,
            top = headerTopPx,
            right = horizontalPaddingPx + headerCoverSizePx,
            bottom = headerTopPx + headerCoverSizePx
        )

        val normalRadiusDp = metrics.normalCornerRadiusDp.dp
        val headerRadiusDp = metrics.headerCornerRadiusDp.dp
        val normalRadiusPx = with(density) { normalRadiusDp.toPx() }
        val headerRadiusPx = with(density) { headerRadiusDp.toPx() }
        val normalShadowDp = if (metrics.isTabletScale) 28.dp else 26.dp
        val normalShadowPx = with(density) { normalShadowDp.toPx() }

        val liveArtworkFrame = {
            appleMusicArtworkFrame(
                normalBounds = normalBounds,
                headerBounds = headerBounds,
                normalRadius = normalRadiusPx,
                headerRadius = headerRadiusPx,
                normalShadow = normalShadowPx,
                playbackScale = playbackScale.value,
                progress = lyricAnimFraction.value
            )
        }

        // 向外层双向共享封面容器报告终点几何信息
        val settledTargetProgress = if (currentPage == NativePlayerPage.LYRIC) 1f else 0f
        val settledTargetScale = if (isPlaybackActive) 1f else AppleMusicPausedArtworkScale
        val settledTargetFrame = appleMusicArtworkFrame(
            normalBounds = normalBounds,
            headerBounds = headerBounds,
            normalRadius = normalRadiusPx,
            headerRadius = headerRadiusPx,
            normalShadow = normalShadowPx,
            playbackScale = settledTargetScale,
            progress = settledTargetProgress
        )
        val settledRootBounds = settledTargetFrame.bounds.translate(rootOriginInWindow)
        val targetCornerDp = if (currentPage == NativePlayerPage.LYRIC) headerRadiusDp else normalRadiusDp
        val targetShadowDp = if (currentPage == NativePlayerPage.LYRIC) 0.dp else (normalShadowDp * settledTargetScale)
        val trackContainerTop = currentPage == NativePlayerPage.LYRIC || pastLyricMidpoint

        SideEffect {
            if (settledRootBounds.width > 1f && settledRootBounds.height > 1f) {
                onArtworkBoundsChanged(settledRootBounds)
                onArtworkCornerRadiusChanged(targetCornerDp)
                onArtworkShadowChanged(targetShadowDp)
                onArtworkTrackTopChanged(trackContainerTop)
            }
        }

        // 控制栏显隐时动态调整歌词视口底部内边距
        val controlsShown = currentPage != NativePlayerPage.LYRIC || lyricsControlsVisible
        val lyricsBottomInsetDp by animateDpAsState(
            targetValue = if (controlsShown) {
                with(density) { lyricsControlsViewportBottomPx.toDp() }
            } else {
                navBarBottomDp + 10.dp
            },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = if (controlsShown) 380f else 190f
            ),
            label = "portraitLyricsBottomInset"
        )

        // Layer 0: 封面动态流体网格背景（独立预览模式未注入外层背景时兜底）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = backgroundAlpha?.value ?: 1f }
        ) {
            if (LocalPlayerBackdrop.current == null) {
                val fallbackLyricsMix by animateFloatAsState(
                    targetValue = if (currentPage == NativePlayerPage.LYRIC) 1f else 0f,
                    animationSpec = tween(durationMillis = 520),
                    label = "portraitFallbackLyricsMix"
                )
                PlayerBackdrop(
                    track = track,
                    isPlaying = isPlaybackActive,
                    lyricsMix = fallbackLyricsMix
                )
            }
        }

        // Layer 1: 前景交互内容层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val alphaVal = contentAlpha?.value ?: 1f
                    alpha = alphaVal
                    compositingStrategy = if (alphaVal < 0.999f) {
                        CompositingStrategy.ModulateAlpha
                    } else {
                        CompositingStrategy.Auto
                    }
                }
        ) {
            // 1. 歌词视口层
            val lyricViewportTopPx = headerTopPx + headerCoverSizePx + with(density) { 6.dp.toPx() }
            val lyricViewportTopDp = with(density) { lyricViewportTopPx.toDp() }
            val lyricEntryOffsetY = {
                appleMusicLyricsTranslationY(
                    progress = lyricAnimFraction.value,
                    albumInformationBottom = albumInfoTopPx + albumInfoHeightPx,
                    lyricViewportTop = lyricViewportTopPx
                )
            }
            if (currentPage == NativePlayerPage.LYRIC || showLyricsLayer) {
                Box(
                    modifier = Modifier
                        .zIndex(0f)
                        .fillMaxSize()
                        .padding(horizontal = (horizontalPaddingDp - innerHorizontalPaddingDp).coerceAtLeast(0.dp))
                        .padding(top = lyricViewportTopDp, bottom = lyricsBottomInsetDp)
                        .clipToBounds()
                        .graphicsLayer { alpha = lyricsLayerAlpha.value }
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
                                currentTimeMs = currentPosition,
                                isPlaying = isPlaying,
                                onLineClick = { seekMs ->
                                    onUserActivity()
                                    onSeek(seekMs)
                                },
                                controlsVisible = controlsShown,
                                onToggleControls = onToggleLyricsControls,
                                onUserActivity = onUserActivity,
                                entryTranslationY = lyricEntryOffsetY,
                                mainFontSizeSp = metrics.lyricFontSizeSp,
                                horizontalPaddingDp = innerHorizontalPaddingDp,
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
                                        onClick = onToggleLyricsControls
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

            // 2. 专辑页曲目信息与收藏/更多按钮（切向歌词页时上移并淡出）
            val albumTextOrigin = Offset(horizontalPaddingPx, albumInfoTopPx)
            val headerTextLeftPx = horizontalPaddingPx + headerCoverSizePx + with(density) { 14.dp.toPx() }
            val headerTextOrigin = Offset(headerTextLeftPx, headerTopPx)

            if (showAlbumInfo) {
                PlayerTrackInfoRow(
                    track = track,
                    isStarred = isStarred,
                    isExplicit = isExplicit,
                    titleFontSizeSp = metrics.albumTitleFontSizeSp,
                    artistFontSizeSp = metrics.albumArtistFontSizeSp,
                    onToggleStar = { track?.let { onToggleStar(it.id) } },
                    onMore = onMoreClick,
                    actionsEnabled = currentPage == NativePlayerPage.ALBUM,
                    explicitBadgeSize = 15.5.dp,
                    modifier = Modifier
                        .zIndex(1f)
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset {
                            IntOffset(horizontalPaddingPx.roundToInt(), albumInfoTopPx.roundToInt())
                        }
                        .width((viewportWidthDp - horizontalPaddingDp * 2).coerceAtLeast(1.dp))
                        .height(with(density) { albumInfoHeightPx.toDp() })
                        .testTag("player_track_caption")
                        .graphicsLayer {
                            val offset = appleMusicInfoOffset(
                                albumOrigin = albumTextOrigin,
                                headerOrigin = headerTextOrigin,
                                progress = lyricAnimFraction.value,
                                fromAlbum = true
                            )
                            translationY = offset.y * 0.35f
                            alpha = albumInfoAlpha.value
                        }
                        .then(
                            if (currentPage == NativePlayerPage.ALBUM) Modifier
                            else Modifier.clearAndSetSemantics { }
                        )
                )
            }

            // 3. 歌词页顶部紧凑曲目信息与收藏/更多按钮
            if (showHeaderInfo) {
                val headerTextWidthDp = viewportWidthDp - with(density) { headerTextLeftPx.toDp() } - horizontalPaddingDp
                PlayerTrackInfoRow(
                    track = track,
                    isStarred = isStarred,
                    isExplicit = isExplicit,
                    titleFontSizeSp = metrics.headerTitleFontSizeSp,
                    artistFontSizeSp = metrics.headerArtistFontSizeSp,
                    titleClickable = true,
                    onTitleClick = {
                        onUserActivity()
                        onReturnToAlbum()
                    },
                    onToggleStar = {
                        onUserActivity()
                        track?.let { onToggleStar(it.id) }
                    },
                    onMore = {
                        onUserActivity()
                        onMoreClick()
                    },
                    actionsEnabled = currentPage == NativePlayerPage.LYRIC,
                    emptyArtistPlaceholder = "",
                    explicitBadgeSize = 14.5.dp,
                    actionIconSize = 23.dp,
                    modifier = Modifier
                        .zIndex(1f)
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset {
                            IntOffset(headerTextLeftPx.roundToInt(), headerTopPx.roundToInt())
                        }
                        .width(headerTextWidthDp.coerceAtLeast(1.dp))
                        .height(headerCoverSizeDp)
                        .testTag("player_track_caption")
                        .graphicsLayer {
                            alpha = headerInfoAlpha.value
                            translationY = (1f - lyricAnimFraction.value) * with(density) { 18.dp.toPx() }
                        }
                        .then(
                            if (currentPage == NativePlayerPage.LYRIC) Modifier
                            else Modifier.clearAndSetSemantics { }
                        )
                )
            }

            // 4. 底部完整播放控制栏（进度条 → 播放键 → 音量条 → 功能栏，歌词页无操作自动收起）
            Column(
                modifier = Modifier
                    .zIndex(2f)
                    .align(Alignment.BottomCenter)
                    .widthIn(max = metrics.maxFrameWidthDp.dp)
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
                                if (sz.height > 0) measuredControlsHeightPx = sz.height
                            }
                            .pointerInput(Unit) {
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
                            currentPositionMs = currentPosition,
                            durationMs = playbackState.durationMs,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                            hasTrack = hasTrack,
                            currentAudioQuality = currentAudioQuality,
                            isLocalTrack = isLocalTrack,
                            playbackMode = playbackState.playbackMode,
                            onAudioQualityClick = onAudioQualityClick,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeekTo = onSeek,
                            onToggleLyrics = onToggleLyrics,
                            onTogglePlaybackMode = onToggleMode,
                            onQueueClick = onQueueClick,
                            onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                            horizontalPadding = innerHorizontalPaddingDp,
                            trackKey = track?.id
                        )
                    }
                }
            }

            // 5. 顶部收起手势小白条
            PlayerGrabberBar(
                onClose = onClose,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                pillAlpha = 0.36f,
                dismissThresholdDp = 120.dp,
                fallbackScope = fallbackScope,
                fallbackOffsetY = fallbackOffsetY,
                modifier = Modifier
                    .zIndex(3f)
                    .align(Alignment.TopCenter)
                    .padding(top = statusBarTopDp + 2.dp)
            )
        }

        // Layer 2: 常驻共享封面层（大封面 <-> 顶栏小封面连续插值，使用柔和软阴影避免底边亮缝）
        val sharedArtwork = LocalPlayerArtwork.current
        val layoutCoverSizeDp = with(density) { maxCoverSizePx.roundToInt().coerceAtLeast(1).toDp() }
        val shadowPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
        val shadowBlurCache = remember { floatArrayOf(-1f) }
        val shadowBaseAlpha = if (isPlaybackActive) 0.28f else 0.22f
        val shadowBaseOffsetYPx = with(density) { (if (isPlaybackActive) 12.dp else 8.dp).toPx() }
        Box(
            modifier = Modifier
                .zIndex(2f)
                .playerArtworkMotion(liveArtworkFrame)
                .size(layoutCoverSizeDp)
                .testTag("player_media")
                .playerSoftCoverShadow(
                    paint = shadowPaint,
                    lastBlurPx = shadowBlurCache,
                    cornerRadiusPx = { widthPx ->
                        val frame = liveArtworkFrame()
                        val scale = (frame.bounds.width / widthPx.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                        frame.cornerRadius / scale
                    },
                    blurRadiusPx = { widthPx ->
                        val frame = liveArtworkFrame()
                        val scale = (frame.bounds.width / widthPx.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                        frame.shadowElevation / scale
                    },
                    offsetYPx = { widthPx ->
                        val frame = liveArtworkFrame()
                        val ratio = (frame.shadowElevation / normalShadowPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        val scale = (frame.bounds.width / widthPx.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                        (shadowBaseOffsetYPx * ratio) / scale
                    },
                    alpha = {
                        val frame = liveArtworkFrame()
                        val ratio = (frame.shadowElevation / normalShadowPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        shadowBaseAlpha * ratio * artworkAlpha.value
                    }
                )
                .graphicsLayer {
                    val frame = liveArtworkFrame()
                    val scale = (frame.bounds.width / size.width.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                    alpha = artworkAlpha.value
                    shape = RoundedCornerShape(with(density) { (frame.cornerRadius / scale).toDp() })
                    clip = true
                }
                .background(PlayerArtworkPlaceholderColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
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
                placeholderCornerRadius = normalRadiusDp
            )
        }
    }
}
