package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveTwoPane
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.Text

/**
 * 手机横屏与矮分屏双栏播放器：
 * 左侧展示专辑封面并应用对称刘海安全区留白，右侧展示曲目信息、控制栏与可切换的沉浸歌词。
 */
@Composable
internal fun PhoneLandscapePlayerLayout(
    state: PlaybackState,
    lyrics: ParsedLyrics,
    quality: OnlineAudioQuality,
    isLyricsLoading: Boolean,
    isLocalTrack: Boolean,
    isStarred: Boolean,
    isExplicit: Boolean,
    isLyricsPage: Boolean,
    lyricsControlsVisible: Boolean,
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
    onToggleLyricsControls: () -> Unit,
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
    val sharedArtwork = LocalPlayerArtwork.current
    val sharedBackground = LocalPlayerBackdrop.current
    val density = LocalDensity.current
    val track = state.currentTrack
    val playing = state.status == PlayerStatus.PLAYING
    val buffering = state.status == PlayerStatus.BUFFERING
    val isPlaybackActive = playing || buffering

    Box(
        modifier
            .fillMaxSize()
            .testTag("player_two_column")
            .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
            .background(if (sharedBackground == null) Color(0xFF101014) else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    ) {
        if (sharedBackground == null) {
            val fallbackLyricsMix by animateFloatAsState(
                targetValue = if (isLyricsPage) 1f else 0f,
                animationSpec = tween(durationMillis = 520),
                label = "phoneLandscapeFallbackLyricsMix"
            )
            PlayerBackdrop(
                track = track,
                isPlaying = isPlaybackActive,
                lyricsMix = fallbackLyricsMix
            )
        }

        val layoutDirection = LocalLayoutDirection.current
        val cutoutPadding = WindowInsets.displayCutout.asPaddingValues()
        val symmetricCutoutHorizontal = maxOf(
            cutoutPadding.calculateStartPadding(layoutDirection),
            cutoutPadding.calculateEndPadding(layoutDirection)
        )
        val horizontalPadding = maxOf(symmetricCutoutHorizontal, 24.dp)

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
                .padding(
                    top = cutoutPadding.calculateTopPadding(),
                    bottom = cutoutPadding.calculateBottomPadding()
                )
        ) {
            PlayerGrabberBar(
                onClose = onClose,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                hitHeight = 28.dp,
                pillWidth = 42.dp,
                pillHeight = 4.dp,
                pillAlpha = 0.42f,
                dismissThresholdDp = 80.dp,
                modifier = Modifier
                    .zIndex(3f)
                    .align(Alignment.TopCenter)
            )

            AdaptiveTwoPane(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = horizontalPadding),
                primaryFraction = 0.47f,
                gap = 20.dp,
                primary = {
                    BoxWithConstraints(
                        Modifier
                            .fillMaxSize()
                            .padding(vertical = 8.dp)
                            .testTag("player_media"),
                        contentAlignment = Alignment.Center
                    ) {
                        val coverSize = minOf(maxWidth, maxHeight * 0.94f, 480.dp).coerceAtLeast(0.dp)
                        val coverCornerRadius = if (coverSize < 240.dp) 14.dp else 16.dp
                        val playbackScale by rememberAppleMusicPlaybackScale(isPlaybackActive)
                        val shadowRadiusDp = if (isPlaybackActive) 24.dp else 18.dp
                        val coverShape = remember(coverCornerRadius) { RoundedCornerShape(coverCornerRadius) }
                        val coverCornerPx = with(density) { coverCornerRadius.toPx() }
                        val shadowBlurPx = with(density) { shadowRadiusDp.toPx() }
                        val shadowOffsetYPx = with(density) { (if (isPlaybackActive) 10.dp else 7.dp).toPx() }
                        val shadowAlpha = if (isPlaybackActive) 0.28f else 0.22f
                        val shadowPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
                        val shadowBlurCache = remember { floatArrayOf(-1f) }

                        SideEffect {
                            onArtworkCornerRadiusChanged(coverCornerRadius)
                            onArtworkShadowChanged(shadowRadiusDp)
                            onArtworkTrackTopChanged(false)
                        }

                        Box(
                            Modifier
                                .size(coverSize)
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
                                )
                                .onGloballyPositioned { onArtworkBoundsChanged(it.boundsInRoot()) },
                            contentAlignment = Alignment.Center
                        ) {
                            PlayerCoverArtwork(
                                track = track,
                                sharedArtwork = sharedArtwork,
                                placeholderCornerRadius = coverCornerRadius,
                                animateTransition = false
                            )
                        }
                    }
                },
                secondary = {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val isCompactHeight = maxHeight < 500.dp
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
                            label = "phoneLandscapeHeaderTopPadding"
                        )

                        Column(Modifier.fillMaxSize()) {
                            Spacer(Modifier.height(headerTopPadding))

                            PlayerTrackInfoRow(
                                track = track,
                                isStarred = isStarred,
                                isExplicit = isExplicit,
                                titleFontSizeSp = if (isCompactHeight) 19f else 22f,
                                artistFontSizeSp = if (isCompactHeight) 15f else 17f,
                                titleClickable = isLyricsPage,
                                onTitleClick = {
                                    onUserActivity()
                                    onToggleLyrics()
                                },
                                onToggleStar = { track?.let { onToggleStar(it.id) } },
                                onMore = onMore,
                                emptyArtistPlaceholder = "从音乐库中挑选喜欢的音乐",
                                actionIconSize = 23.dp,
                                artistAlpha = 0.65f,
                                modifier = Modifier.testTag("player_track_caption")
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
                                    label = "phoneLandscapeRightPaneBody"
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
                                                    isLocalTrack = isLocalTrack,
                                                    onAudioQualityClick = onQuality,
                                                    onSeekTo = onSeek,
                                                    onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                                                    trackKey = track?.id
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
                                                label = "phoneLandscapeLyricsBottomInset"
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
                                                        horizontalPaddingDp = 0.dp,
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
