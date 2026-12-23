package com.example.seteasecloudmusic.feature.player.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveTwoPane
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppleMusicExplicitBadge
import com.example.seteasecloudmusic.core.ui.components.AppleMusicHeartIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import com.kyant.shapes.RoundedRectangle
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music

/**
 * 横屏及大屏展开态下的双栏播放器界面，左侧展示大型专辑封面，右侧展示对齐 Apple Music 风格的曲目信息、控制栏与沉浸歌词。
 */
@Composable
internal fun ExpandedNativePlayer(
    viewModel: PlayerViewModel,
    onClose: () -> Unit,
    artworkAlpha: State<Float>,
    onArtworkBoundsChanged: (Rect) -> Unit,
    onQuality: () -> Unit,
    onQueue: () -> Unit
) {
    val state by viewModel.playbackState.collectAsStateWithLifecycle()
    val lyrics by viewModel.parsedLyrics.collectAsStateWithLifecycle()
    val isLyricsLoading by viewModel.isLyricsLoading.collectAsStateWithLifecycle()
    val quality by viewModel.currentAudioQuality.collectAsStateWithLifecycle()
    val likedTrackIds by viewModel.likedTrackIds.collectAsStateWithLifecycle()

    ExpandedNativePlayerContent(
        state = state,
        lyrics = lyrics,
        quality = quality,
        onClose = onClose,
        artworkAlpha = artworkAlpha,
        onArtworkBoundsChanged = onArtworkBoundsChanged,
        onPlayPause = viewModel::onPlayPause,
        onNext = viewModel::onNext,
        onPrevious = { viewModel.onPrevious() },
        onSeek = viewModel::seekTo,
        onQuality = onQuality,
        onQueue = onQueue,
        isLyricsLoading = isLyricsLoading,
        likedTrackIds = likedTrackIds,
        onToggleStar = viewModel::toggleTrackLiked,
        onToggleMode = viewModel::togglePlaybackMode
    )
}

@Composable
internal fun ExpandedNativePlayerContent(
    state: PlaybackState,
    lyrics: ParsedLyrics,
    quality: OnlineAudioQuality,
    onClose: () -> Unit,
    artworkAlpha: State<Float>,
    onArtworkBoundsChanged: (Rect) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Int) -> Unit,
    onQuality: () -> Unit,
    onQueue: () -> Unit,
    isLyricsLoading: Boolean = false,
    likedTrackIds: Set<Long> = emptySet(),
    onToggleStar: (Long) -> Unit = {},
    onToggleMode: () -> Unit = {},
    modifier: Modifier = Modifier,
    isLyricsPage: Boolean = false,
    onToggleLyrics: () -> Unit = {},
    onMore: () -> Unit = onQuality,
    onQualityBadgeBoundsChanged: ((Rect) -> Unit)? = null,
    lyricsControlsVisible: Boolean = true,
    onToggleLyricsControls: () -> Unit = {},
    onUserActivity: () -> Unit = {},
    contentAlpha: State<Float>? = null,
    onArtworkCornerRadiusChanged: (Dp) -> Unit = {},
    onArtworkShadowChanged: (Dp) -> Unit = {},
    onArtworkTrackTopChanged: (Boolean) -> Unit = {},
    onGrabberDragStart: (() -> Unit)? = null,
    onGrabberDragDelta: ((Float) -> Unit)? = null,
    onGrabberDragEnd: ((Float) -> Unit)? = null
) {
    val sharedBackground = LocalPlayerBackdrop.current
    val track = state.currentTrack
    val playing = state.status == PlayerStatus.PLAYING
    val buffering = state.status == PlayerStatus.BUFFERING
    val window = LocalAdaptiveWindow.current
    val isLandscape = window.width > window.height
    val local = track?.let {
        it.id < 0 || it.playableUrl?.let { url ->
            url.startsWith("content:") || url.startsWith("file:") || url.startsWith("/")
        } == true
    } == true
    val isStarred = track?.id?.let { it in likedTrackIds } == true
    val isExplicit = remember(track?.id, track?.title, lyrics) { isExplicitTrack(track, lyrics) }
    val sharedArtwork = LocalPlayerArtwork.current
    val density = LocalDensity.current

    Box(
        modifier
            .fillMaxSize()
            .testTag("player_two_column")
            .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
            .background(if (sharedBackground == null) Color(0xFF101014) else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    ) {
        if (sharedBackground == null) {
            PlayerBackdrop(track, isPlaying = playing)
        }

        val isPhoneLandscape = isLandscape && !window.isBook && !window.isTabletop
        val layoutDirection = LocalLayoutDirection.current
        val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
        val symmetricCutoutHorizontal = maxOf(
            cutoutPadding.calculateStartPadding(layoutDirection),
            cutoutPadding.calculateEndPadding(layoutDirection)
        )
        val phoneLandscapeHorizontalPadding = maxOf(symmetricCutoutHorizontal, 24.dp)
        val foregroundInsetsModifier = when {
            // 手机横屏在左右两侧应用相等的摄像头安全区留白，避免遮挡封面且保持整屏视觉居中
            isPhoneLandscape -> Modifier.padding(
                top = cutoutPadding.calculateTopPadding(),
                bottom = cutoutPadding.calculateBottomPadding()
            )
            isLandscape -> Modifier.windowInsetsPadding(WindowInsets.displayCutout)
            else -> Modifier.systemBarsPadding()
        }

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
                .then(foregroundInsetsModifier)
        ) {
            // 顶部居中收起指示条（仅此区域响应点按或下滑手势，叠加在顶部不挤压左侧封面空间）
            Box(
                modifier = Modifier
                    .zIndex(3f)
                    .align(if (window.isBook) Alignment.TopEnd else Alignment.TopCenter)
                    .padding(end = if (window.isBook) 20.dp else 0.dp)
                    .testTag("player_close")
                    .size(width = 124.dp, height = 28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
                    .pointerInput(onClose, onGrabberDragStart, onGrabberDragDelta, onGrabberDragEnd) {
                        val velocityTracker = VelocityTracker()
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = {
                                velocityTracker.resetTracking()
                                dragged = 0f
                                onGrabberDragStart?.invoke()
                            },
                            onVerticalDrag = { change, amount ->
                                velocityTracker.addPointerInputChange(change)
                                change.consume()
                                dragged += amount
                                onGrabberDragDelta?.invoke(amount)
                            },
                            onDragCancel = {
                                onGrabberDragEnd?.invoke(0f)
                            },
                            onDragEnd = {
                                val velocityY = velocityTracker.calculateVelocity().y
                                if (onGrabberDragEnd != null) {
                                    onGrabberDragEnd(velocityY)
                                } else if (dragged > 80.dp.toPx() || velocityY > 900.dp.toPx()) {
                                    onClose()
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    Modifier
                        .padding(top = 7.dp)
                        .size(width = 42.dp, height = 4.dp)
                        .background(Color.White.copy(alpha = 0.42f), RoundedCornerShape(2.dp))
                )
            }

            AdaptiveTwoPane(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isPhoneLandscape) phoneLandscapeHorizontalPadding else 0.dp),
                primaryFraction = when {
                    window.isTabletop -> 0.44f
                    else -> 0.47f
                },
                gap = if (isPhoneLandscape) 20.dp else 24.dp,
                primary = {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .padding(
                                start = if (isPhoneLandscape) 0.dp else 12.dp,
                                end = if (isPhoneLandscape) 0.dp else 6.dp,
                                top = 8.dp,
                                bottom = 8.dp
                            )
                            .testTag("player_media"),
                        contentAlignment = Alignment.Center
                    ) {
                        val coverSize = minOf(
                            if (isPhoneLandscape) maxWidth else maxWidth - 4.dp,
                            maxHeight * (if (window.isTabletop) 0.90f else 0.94f),
                            480.dp
                        ).coerceAtLeast(0.dp)
                        val coverCornerRadius = if (coverSize < 240.dp) 14.dp else 16.dp
                        val playbackScale by rememberAppleMusicPlaybackScale(playing)
                        val shadowRadiusDp = if (playing) 24.dp else 18.dp

                        SideEffect {
                            onArtworkCornerRadiusChanged(coverCornerRadius)
                            onArtworkShadowChanged(shadowRadiusDp)
                            onArtworkTrackTopChanged(false)
                        }

                        val coverShape = remember(coverCornerRadius) { RoundedRectangle(coverCornerRadius) }
                        val shadowPx = with(density) { shadowRadiusDp.toPx() }

                        Box(
                            Modifier
                                .size(coverSize)
                                .graphicsLayer {
                                    scaleX = playbackScale
                                    scaleY = playbackScale
                                    alpha = artworkAlpha.value
                                    shadowElevation = shadowPx
                                    ambientShadowColor = Color.Black.copy(alpha = 0.65f)
                                    spotShadowColor = Color.Black.copy(alpha = 0.80f)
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
                                )
                                .onGloballyPositioned { onArtworkBoundsChanged(it.boundsInRoot()) },
                            contentAlignment = Alignment.Center
                        ) {
                            val coverUrl = track?.coverUrl
                            if (!coverUrl.isNullOrBlank()) {
                                val normalizedUrl = remember(coverUrl) { normalizeHighResCoverUrl(coverUrl) }
                                val painter = sharedArtwork?.takeIf { it.first == normalizedUrl }?.second
                                if (painter != null) {
                                    Image(
                                        painter = painter,
                                        contentDescription = "专辑封面",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    AsyncImage(
                                        model = rememberHighResArtworkRequest(coverUrl),
                                        contentDescription = "专辑封面",
                                        modifier = Modifier.fillMaxSize(),
                                        filterQuality = FilterQuality.High,
                                        contentScale = ContentScale.Crop
                                    )
                                }
                            } else {
                                Icon(
                                    MiuixIcons.Music,
                                    null,
                                    Modifier.size(64.dp),
                                    tint = Color.White.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                },
                secondary = {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .padding(end = if (isPhoneLandscape) 0.dp else 12.dp)
                    ) {
                        val isCompactHeight = maxHeight < 500.dp
                        val rightPaneHorizontalPadding = if (isPhoneLandscape) 0.dp else 24.dp
                        val targetHeaderTopPadding = if (isLyricsPage) {
                            if (isCompactHeight) 28.dp else 32.dp
                        } else {
                            if (isCompactHeight) {
                                ((maxHeight - 312.dp) * 0.42f).coerceIn(20.dp, 52.dp)
                            } else {
                                ((maxHeight - 360.dp) * 0.40f).coerceIn(32.dp, 120.dp)
                            }
                        }
                        val headerTopPadding by animateDpAsState(
                            targetValue = targetHeaderTopPadding,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = 280f
                            ),
                            label = "expandedHeaderTopPadding"
                        )

                        Column(Modifier.fillMaxSize()) {
                            Spacer(Modifier.height(headerTopPadding))

                            PlayerTrackCaption(
                                track = track,
                                isStarred = isStarred,
                                isExplicit = isExplicit,
                                isCompactHeight = isCompactHeight,
                                isLyricsPage = isLyricsPage,
                                onReturnToControls = {
                                    onUserActivity()
                                    onToggleLyrics()
                                },
                                onToggleStar = { track?.let { onToggleStar(it.id) } },
                                onMore = onMore,
                                horizontalPadding = rightPaneHorizontalPadding
                            )

                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                AnimatedContent(
                                    targetState = isLyricsPage,
                                    transitionSpec = {
                                        fadeIn(tween(240)).togetherWith(fadeOut(tween(200)))
                                    },
                                    label = "expandedRightPaneBody"
                                ) { showLyrics ->
                                    if (!showLyrics) {
                                        BoxWithConstraints(Modifier.fillMaxSize()) {
                                            val minBodyHeight = maxHeight.coerceAtMost(
                                                if (isCompactHeight) maxHeight else 360.dp
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .testTag("player_controls")
                                                    .verticalScroll(rememberScrollState())
                                                    .heightIn(min = minBodyHeight)
                                                    .padding(horizontal = rightPaneHorizontalPadding)
                                                    .padding(
                                                        top = if (isCompactHeight) 14.dp else 22.dp,
                                                        bottom = if (isCompactHeight) 14.dp else 24.dp
                                                    )
                                            ) {
                                                AppleMusicProgressSlider(
                                                    currentPositionMs = state.currentPositionMs,
                                                    durationMs = state.durationMs,
                                                    isPlaying = playing,
                                                    isBuffering = buffering,
                                                    hasTrack = track != null,
                                                    currentAudioQuality = quality,
                                                    isLocalTrack = local,
                                                    onAudioQualityClick = onQuality,
                                                    onSeekTo = onSeek,
                                                    onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged
                                                )

                                                Spacer(
                                                    Modifier
                                                        .weight(1f)
                                                        .heightIn(min = if (isCompactHeight) 10.dp else 18.dp)
                                                )

                                                AppleMusicMainTransportButtons(
                                                    isPlaying = playing,
                                                    isBuffering = buffering,
                                                    hasTrack = track != null,
                                                    onPlayPause = onPlayPause,
                                                    onNext = onNext,
                                                    onPrevious = onPrevious,
                                                    rowHeight = if (isCompactHeight) 60.dp else 68.dp
                                                )

                                                Spacer(
                                                    Modifier
                                                        .weight(1f)
                                                        .heightIn(min = if (isCompactHeight) 10.dp else 20.dp)
                                                )

                                                AppleMusicVolumeSlider()

                                                Spacer(
                                                    Modifier
                                                        .weight(1f)
                                                        .heightIn(min = if (isCompactHeight) 12.dp else 18.dp)
                                                )

                                                AppleMusicBottomToolbar(
                                                    isLyricsPage = false,
                                                    hasTrack = track != null,
                                                    playbackMode = state.playbackMode,
                                                    onToggleLyrics = onToggleLyrics,
                                                    onTogglePlaybackMode = onToggleMode,
                                                    onQueueClick = onQueue,
                                                    horizontalPadding = 0.dp
                                                )
                                            }
                                        }
                                    } else {
                                        Box(Modifier.fillMaxSize()) {
                                            val lyricsBottomInset by animateDpAsState(
                                                targetValue = if (lyricsControlsVisible) {
                                                    if (isCompactHeight) 58.dp else 66.dp
                                                } else {
                                                    10.dp
                                                },
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = if (lyricsControlsVisible) 380f else 190f
                                                ),
                                                label = "expandedLyricsBottomInset"
                                            )

                                            when {
                                                lyrics.lines.isNotEmpty() -> {
                                                    val index = lyrics.lines
                                                        .indexOfLast { it.startTime <= state.currentPositionMs }
                                                        .coerceAtLeast(0)
                                                    LyricsColumn(
                                                        lyrics = lyrics,
                                                        activeLineIndex = index,
                                                        currentTimeMs = state.currentPositionMs,
                                                        isPlaying = playing,
                                                        onLineClick = { seekMs ->
                                                            onUserActivity()
                                                            onSeek(seekMs)
                                                        },
                                                        controlsVisible = lyricsControlsVisible,
                                                        onToggleControls = onToggleLyricsControls,
                                                        onUserActivity = onUserActivity,
                                                        anchorTopDp = if (isCompactHeight) 46.dp else 58.dp,
                                                        topPaddingDp = if (isCompactHeight) 16.dp else 28.dp,
                                                        mainFontSizeSp = if (isCompactHeight) 26f else 30f,
                                                        horizontalPaddingDp = rightPaneHorizontalPadding,
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .padding(bottom = lyricsBottomInset)
                                                    )
                                                }

                                                isLyricsLoading && track != null -> {
                                                    Box(
                                                        Modifier
                                                            .fillMaxSize()
                                                            .padding(bottom = lyricsBottomInset),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        AppLoadingIndicator(color = Color.White.copy(alpha = 0.78f))
                                                    }
                                                }

                                                else -> {
                                                    Box(
                                                        Modifier
                                                            .fillMaxSize()
                                                            .padding(bottom = lyricsBottomInset)
                                                            .clickable(
                                                                interactionSource = remember { MutableInteractionSource() },
                                                                indication = null,
                                                                onClick = onToggleLyricsControls
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            if (track == null) "选择一首音乐，开始聆听" else "暂无歌词",
                                                            color = Color.White.copy(alpha = 0.45f)
                                                        )
                                                    }
                                                }
                                            }

                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = lyricsControlsVisible,
                                                enter = fadeIn(tween(220)) + slideInVertically(
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = 380f
                                                    ),
                                                    initialOffsetY = { it / 2 }
                                                ),
                                                exit = fadeOut(tween(220)) + slideOutVertically(
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = 190f
                                                    ),
                                                    targetOffsetY = { it / 2 }
                                                ),
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .padding(horizontal = rightPaneHorizontalPadding)
                                                    .padding(bottom = if (isCompactHeight) 14.dp else 20.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("player_controls")
                                                        .pointerInput(Unit) {
                                                            awaitPointerEventScope {
                                                                while (true) {
                                                                    val event = awaitPointerEvent()
                                                                    if (event.changes.any { it.pressed }) {
                                                                        onUserActivity()
                                                                    }
                                                                }
                                                            }
                                                        }
                                                ) {
                                                    AppleMusicBottomToolbar(
                                                        isLyricsPage = true,
                                                        hasTrack = track != null,
                                                        playbackMode = state.playbackMode,
                                                        onToggleLyrics = onToggleLyrics,
                                                        onTogglePlaybackMode = onToggleMode,
                                                        onQueueClick = onQueue,
                                                        horizontalPadding = 0.dp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun PlayerTrackCaption(
    track: Track?,
    isStarred: Boolean,
    isExplicit: Boolean,
    isCompactHeight: Boolean,
    isLyricsPage: Boolean,
    onReturnToControls: () -> Unit,
    onToggleStar: () -> Unit,
    onMore: () -> Unit,
    horizontalPadding: Dp = 24.dp
) {
    Row(
        Modifier
            .fillMaxWidth()
            .testTag("player_track_caption")
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = isLyricsPage,
                    onClick = onReturnToControls
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = if (isCompactHeight) 19.sp else 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .playerTitleMarquee()
                )
                if (isExplicit) {
                    Spacer(Modifier.width(6.dp))
                    AppleMusicExplicitBadge(size = 15.dp)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                track?.artists?.joinToString(" / ") { it.name } ?: "从音乐库中挑选喜欢的音乐",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = if (isCompactHeight) 15.sp else 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (track != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(38.dp)
                    .semantics { contentDescription = if (isStarred) "取消喜欢" else "喜欢" }
                    .bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onToggleStar
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicHeartIcon(isLiked = isStarred, size = 23.dp)
            }
            Spacer(Modifier.width(4.dp))
            Box(
                Modifier
                    .size(38.dp)
                    .semantics { contentDescription = "更多操作" }
                    .bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onMore
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicMoreIcon(size = 23.dp)
            }
        }
    }
}
