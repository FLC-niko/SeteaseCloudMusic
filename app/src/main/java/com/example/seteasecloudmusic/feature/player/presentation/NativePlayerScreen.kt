package com.example.seteasecloudmusic.feature.player.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.core.ui.adaptive.PlayerLayoutMode
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay

/**
 * 播放页原生视图模式：
 * - [ALBUM]: 大封面专辑主视图（支持播放/暂停封面缩放、曲目信息及快捷操作）
 * - [LYRIC]: 沉浸式逐字歌词视图（支持无操作自动隐藏控制栏）
 */
enum class NativePlayerPage {
    ALBUM,
    LYRIC
}

/** 平板/折叠展开横屏有曲目时默认展开歌词，其余模式默认展示专辑主视图。 */
internal fun resolveDefaultPlayerPage(
    layoutMode: PlayerLayoutMode,
    hasTrack: Boolean
): NativePlayerPage = if (layoutMode == PlayerLayoutMode.TABLET_LANDSCAPE && hasTrack) {
    NativePlayerPage.LYRIC
} else {
    NativePlayerPage.ALBUM
}

private val ExplicitLyricsRegex = Regex(
    "\\b(shit|fuck|fucking|fucked|motherfucker|bitch|bitches|asshole|dick|pussy|damn|goddamn)\\b",
    RegexOption.IGNORE_CASE
)

internal fun isExplicitTrack(track: Track?, lyrics: ParsedLyrics): Boolean {
    if (track == null) return false
    if (track.title.contains("Explicit", ignoreCase = true)) return true
    if (lyrics.lines.any { line -> line.words.any { it.obscene } }) return true
    return lyrics.lines.any { line ->
        val text = line.words.joinToString("") { it.word }
        ExplicitLyricsRegex.containsMatchIn(text)
    }
}

/**
 * 全屏原生播放页入口：订阅 [PlayerViewModel]，编排跨布局共享状态与弹窗宿主，
 * 并依据 [PlayerLayoutMode] 分发至竖屏、平板横屏或手机横屏布局。
 */
@Composable
fun NativePlayerScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit,
    artworkAlpha: State<Float>,
    onArtworkBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    contentAlpha: State<Float>? = null,
    backgroundAlpha: State<Float>? = null,
    onArtworkCornerRadiusChanged: (Dp) -> Unit = {},
    onArtworkShadowChanged: (Dp) -> Unit = {},
    onArtworkTrackTopChanged: (Boolean) -> Unit = {},
    onGrabberDragStart: (() -> Unit)? = null,
    onGrabberDragDelta: ((Float) -> Unit)? = null,
    onGrabberDragEnd: ((Float) -> Unit)? = null,
    onLyricsPageChanged: (Boolean) -> Unit = {}
) {
    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val parsedLyrics by playerViewModel.parsedLyrics.collectAsStateWithLifecycle()
    val isLyricsLoading by playerViewModel.isLyricsLoading.collectAsStateWithLifecycle()
    val currentAudioQuality by playerViewModel.currentAudioQuality.collectAsStateWithLifecycle()
    val likedTrackIds by playerViewModel.likedTrackIds.collectAsStateWithLifecycle()

    NativePlayerContent(
        playbackState = playbackState,
        parsedLyrics = parsedLyrics,
        currentAudioQuality = currentAudioQuality,
        onClose = onClose,
        artworkAlpha = artworkAlpha,
        onArtworkBoundsChanged = onArtworkBoundsChanged,
        modifier = modifier,
        contentAlpha = contentAlpha,
        backgroundAlpha = backgroundAlpha,
        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
        onArtworkShadowChanged = onArtworkShadowChanged,
        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
        onGrabberDragStart = onGrabberDragStart,
        onGrabberDragDelta = onGrabberDragDelta,
        onGrabberDragEnd = onGrabberDragEnd,
        isLyricsLoading = isLyricsLoading,
        likedTrackIds = likedTrackIds,
        onPlayPause = playerViewModel::onPlayPause,
        onNext = playerViewModel::onNext,
        onPrevious = { playerViewModel.onPrevious() },
        onSeek = playerViewModel::seekTo,
        onToggleStar = playerViewModel::toggleTrackLiked,
        onToggleMode = playerViewModel::togglePlaybackMode,
        onSetMode = playerViewModel::setPlaybackMode,
        onQuality = playerViewModel::selectAudioQuality,
        onQueueTrack = playerViewModel::playQueueTrackAt,
        onRemoveTrack = playerViewModel::removeQueueTrackAt,
        onClearQueue = playerViewModel::clearQueue,
        onLyricsPageChanged = onLyricsPageChanged
    )
}

/** 播放页通用编排容器，保持各屏幕尺寸下一致的页面状态树与弹窗宿主。 */
@Composable
internal fun NativePlayerContent(
    playbackState: PlaybackState,
    parsedLyrics: ParsedLyrics,
    currentAudioQuality: OnlineAudioQuality,
    onClose: () -> Unit,
    artworkAlpha: State<Float>,
    onArtworkBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    contentAlpha: State<Float>? = null,
    backgroundAlpha: State<Float>? = null,
    onArtworkCornerRadiusChanged: (Dp) -> Unit = {},
    onArtworkShadowChanged: (Dp) -> Unit = {},
    onArtworkTrackTopChanged: (Boolean) -> Unit = {},
    onGrabberDragStart: (() -> Unit)? = null,
    onGrabberDragDelta: ((Float) -> Unit)? = null,
    onGrabberDragEnd: ((Float) -> Unit)? = null,
    isLyricsLoading: Boolean = false,
    likedTrackIds: Set<Long> = emptySet(),
    onPlayPause: () -> Unit = {},
    onNext: () -> Unit = {},
    onPrevious: () -> Unit = {},
    onSeek: (Int) -> Unit = {},
    onToggleStar: (Long) -> Unit = {},
    onToggleMode: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onSetMode: (PlaybackMode) -> Unit = {},
    onQuality: (OnlineAudioQuality) -> Unit = {},
    onQueueTrack: (Int) -> Unit = {},
    onRemoveTrack: (Int) -> Unit = {},
    onClearQueue: () -> Unit = {},
    onLyricsPageChanged: (Boolean) -> Unit = {}
) {
    val isPlaying = playbackState.status == PlayerStatus.PLAYING
    val track = playbackState.currentTrack
    val hasTrack = track != null
    val isLocalTrack = remember(track) {
        track?.let {
            it.id < 0 || it.playableUrl?.let { url ->
                url.startsWith("content:") || url.startsWith("file:") || url.startsWith("/")
            } == true
        } == true
    }
    val isStarred = track?.id?.let { it in likedTrackIds } == true
    val isExplicit = remember(track?.id, track?.title, parsedLyrics) {
        isExplicitTrack(track, parsedLyrics)
    }

    val layoutMode = LocalAdaptiveWindow.current.playerLayoutMode
    var currentPage by rememberSaveable { mutableStateOf(resolveDefaultPlayerPage(layoutMode, hasTrack)) }
    var userToggledPage by rememberSaveable { mutableStateOf(false) }
    var showQualitySheet by rememberSaveable { mutableStateOf(false) }
    var showQueueSheet by rememberSaveable { mutableStateOf(false) }
    var showMoreSheet by rememberSaveable { mutableStateOf(false) }

    // 歌词页控制栏显隐状态（播放中无操作 4.8s 自动收起，点击或滑动恢复显示）
    var lyricsControlsVisible by rememberSaveable { mutableStateOf(true) }
    var interactionTick by remember { mutableLongStateOf(0L) }
    val notifyUserActivity = remember {
        {
            interactionTick++
            if (!lyricsControlsVisible) {
                lyricsControlsVisible = true
            }
        }
    }
    val toggleLyricsPage = {
        notifyUserActivity()
        userToggledPage = true
        currentPage = if (currentPage == NativePlayerPage.LYRIC) {
            NativePlayerPage.ALBUM
        } else {
            NativePlayerPage.LYRIC
        }
    }
    val openQualitySheet = {
        notifyUserActivity()
        if (hasTrack && !isLocalTrack) showQualitySheet = true
    }

    LaunchedEffect(hasTrack, layoutMode) {
        if (!hasTrack) {
            currentPage = NativePlayerPage.ALBUM
            userToggledPage = false
            lyricsControlsVisible = true
            showMoreSheet = false
        } else if (!userToggledPage) {
            currentPage = resolveDefaultPlayerPage(layoutMode, hasTrack = true)
        }
    }

    LaunchedEffect(currentPage) {
        onLyricsPageChanged(currentPage == NativePlayerPage.LYRIC)
        if (currentPage == NativePlayerPage.ALBUM) {
            lyricsControlsVisible = true
        } else {
            interactionTick++
        }
    }

    val anySheetOpen = showQualitySheet || showQueueSheet || showMoreSheet
    LaunchedEffect(
        currentPage,
        isPlaying,
        lyricsControlsVisible,
        anySheetOpen,
        parsedLyrics.lines.isNotEmpty(),
        interactionTick
    ) {
        if (currentPage == NativePlayerPage.LYRIC &&
            isPlaying &&
            lyricsControlsVisible &&
            !anySheetOpen &&
            parsedLyrics.lines.isNotEmpty()
        ) {
            delay(4800L)
            lyricsControlsVisible = false
        }
    }

    // 竖屏/手机横屏在歌词页按返回优先退回专辑封面页；平板横屏左右并排默认展示歌词，返回直接交由上层关闭播放器
    BackHandler(enabled = layoutMode != PlayerLayoutMode.TABLET_LANDSCAPE && currentPage == NativePlayerPage.LYRIC && !anySheetOpen) {
        userToggledPage = true
        currentPage = NativePlayerPage.ALBUM
    }

    val sharedPlayerBackdrop = LocalPlayerBackdrop.current
    val foregroundBackdrop = rememberLayerBackdrop { drawContent() }
    val qualityPopupBackdrop = if (sharedPlayerBackdrop != null) {
        rememberCombinedBackdrop(sharedPlayerBackdrop, foregroundBackdrop)
    } else {
        foregroundBackdrop
    }
    var qualityBadgeBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val qualityPopupVisibleState = remember { MutableTransitionState(false) }
    LaunchedEffect(showQualitySheet) {
        qualityPopupVisibleState.targetState = showQualitySheet
    }
    val isQualityPopupMounted = qualityPopupVisibleState.currentState || qualityPopupVisibleState.targetState

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isQualityPopupMounted) Modifier.layerBackdrop(foregroundBackdrop) else Modifier)
        ) {
            when (layoutMode) {
                PlayerLayoutMode.TABLET_LANDSCAPE -> {
                    TabletLandscapePlayerLayout(
                        state = playbackState,
                        lyrics = parsedLyrics,
                        quality = currentAudioQuality,
                        isLyricsLoading = isLyricsLoading,
                        isLocalTrack = isLocalTrack,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                        artworkAlpha = artworkAlpha,
                        contentAlpha = contentAlpha,
                        onClose = onClose,
                        onPlayPause = { notifyUserActivity(); onPlayPause() },
                        onNext = { notifyUserActivity(); onNext() },
                        onPrevious = { notifyUserActivity(); onPrevious() },
                        onSeek = { posMs -> notifyUserActivity(); onSeek(posMs) },
                        onQuality = openQualitySheet,
                        onQueue = { notifyUserActivity(); showQueueSheet = true },
                        onToggleStar = { trackId -> notifyUserActivity(); onToggleStar(trackId) },
                        onToggleMode = { notifyUserActivity(); onToggleMode() },
                        onToggleLyrics = toggleLyricsPage,
                        onMore = { notifyUserActivity(); showMoreSheet = true },
                        onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it },
                        onUserActivity = notifyUserActivity,
                        onArtworkBoundsChanged = onArtworkBoundsChanged,
                        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                        onArtworkShadowChanged = onArtworkShadowChanged,
                        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                        onGrabberDragStart = onGrabberDragStart,
                        onGrabberDragDelta = onGrabberDragDelta,
                        onGrabberDragEnd = onGrabberDragEnd
                    )
                }

                PlayerLayoutMode.PHONE_LANDSCAPE -> {
                    PhoneLandscapePlayerLayout(
                        state = playbackState,
                        lyrics = parsedLyrics,
                        quality = currentAudioQuality,
                        isLyricsLoading = isLyricsLoading,
                        isLocalTrack = isLocalTrack,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                        lyricsControlsVisible = lyricsControlsVisible,
                        artworkAlpha = artworkAlpha,
                        contentAlpha = contentAlpha,
                        onClose = onClose,
                        onPlayPause = { notifyUserActivity(); onPlayPause() },
                        onNext = { notifyUserActivity(); onNext() },
                        onPrevious = { notifyUserActivity(); onPrevious() },
                        onSeek = { posMs -> notifyUserActivity(); onSeek(posMs) },
                        onQuality = openQualitySheet,
                        onQueue = { notifyUserActivity(); showQueueSheet = true },
                        onToggleStar = { trackId -> notifyUserActivity(); onToggleStar(trackId) },
                        onToggleMode = { notifyUserActivity(); onToggleMode() },
                        onToggleLyrics = toggleLyricsPage,
                        onMore = { notifyUserActivity(); showMoreSheet = true },
                        onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it },
                        onToggleLyricsControls = {
                            interactionTick++
                            lyricsControlsVisible = !lyricsControlsVisible
                        },
                        onUserActivity = notifyUserActivity,
                        onArtworkBoundsChanged = onArtworkBoundsChanged,
                        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                        onArtworkShadowChanged = onArtworkShadowChanged,
                        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                        onGrabberDragStart = onGrabberDragStart,
                        onGrabberDragDelta = onGrabberDragDelta,
                        onGrabberDragEnd = onGrabberDragEnd
                    )
                }

                PlayerLayoutMode.PORTRAIT -> {
                    PortraitPlayerLayout(
                        playbackState = playbackState,
                        parsedLyrics = parsedLyrics,
                        currentAudioQuality = currentAudioQuality,
                        currentPage = currentPage,
                        isLyricsLoading = isLyricsLoading,
                        isLocalTrack = isLocalTrack,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        lyricsControlsVisible = lyricsControlsVisible,
                        artworkAlpha = artworkAlpha,
                        contentAlpha = contentAlpha,
                        backgroundAlpha = backgroundAlpha,
                        onClose = onClose,
                        onPlayPause = { notifyUserActivity(); onPlayPause() },
                        onNext = { notifyUserActivity(); onNext() },
                        onPrevious = { notifyUserActivity(); onPrevious() },
                        onSeek = { posMs -> notifyUserActivity(); onSeek(posMs) },
                        onToggleStar = { trackId -> notifyUserActivity(); onToggleStar(trackId) },
                        onToggleMode = { notifyUserActivity(); onToggleMode() },
                        onToggleLyrics = toggleLyricsPage,
                        onReturnToAlbum = {
                            userToggledPage = true
                            currentPage = NativePlayerPage.ALBUM
                        },
                        onAudioQualityClick = openQualitySheet,
                        onQueueClick = { notifyUserActivity(); showQueueSheet = true },
                        onMoreClick = { notifyUserActivity(); showMoreSheet = true },
                        onToggleLyricsControls = {
                            interactionTick++
                            lyricsControlsVisible = !lyricsControlsVisible
                        },
                        onUserActivity = notifyUserActivity,
                        onControlPointerPressed = { interactionTick++ },
                        onArtworkBoundsChanged = onArtworkBoundsChanged,
                        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                        onArtworkShadowChanged = onArtworkShadowChanged,
                        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                        onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it },
                        onGrabberDragStart = onGrabberDragStart,
                        onGrabberDragDelta = onGrabberDragDelta,
                        onGrabberDragEnd = onGrabberDragEnd
                    )
                }
            }
        }

        // 音质切换液态玻璃悬浮小弹窗（采样底层流光与前景封面/进度条）
        if (isQualityPopupMounted) {
            AudioQualityLiquidGlassPopup(
                visibleState = qualityPopupVisibleState,
                currentQuality = currentAudioQuality,
                backdrop = qualityPopupBackdrop,
                anchorBoundsInRoot = qualityBadgeBoundsInRoot,
                onSelectQuality = onQuality,
                onDismiss = { showQualitySheet = false }
            )
        }

        // 待播清单弹窗
        if (showQueueSheet) {
            PlaylistQueueSheet(
                playbackState = playbackState,
                onTrackClick = onQueueTrack,
                onRemoveTrack = onRemoveTrack,
                onClearQueue = onClearQueue,
                onTogglePlaybackMode = onToggleMode,
                onDismiss = { showQueueSheet = false }
            )
        }

        // 更多操作弹窗（含音质与曲目详情）
        if (showMoreSheet && track != null) {
            val resolvedDetails = rememberResolvedTrackAudioDetails(
                track = track,
                currentQuality = currentAudioQuality,
                isLocalTrack = isLocalTrack,
                parsedLyrics = parsedLyrics,
                queueSource = playbackState.queueSource
            )
            TrackActionSheet(
                track = track,
                audioDetails = resolvedDetails,
                onDismiss = { showMoreSheet = false }
            )
        }
    }
}
