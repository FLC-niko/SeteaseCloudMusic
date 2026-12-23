package com.example.seteasecloudmusic.feature.player.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.delay
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 播放页原生视图模式：
 * - [ALBUM]: 大封面专辑主视图（支持播放/暂停封面缩放、曲目信息及快捷操作）
 * - [LYRIC]: 沉浸式逐字歌词视图（支持无操作自动隐藏控制栏）
 */
enum class NativePlayerPage {
    ALBUM,
    LYRIC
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
    onGrabberDragEnd: ((Float) -> Unit)? = null
) {
    val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val parsedLyrics by playerViewModel.parsedLyrics.collectAsStateWithLifecycle()
    val isLyricsLoading by playerViewModel.isLyricsLoading.collectAsStateWithLifecycle()
    val currentAudioQuality by playerViewModel.currentAudioQuality.collectAsStateWithLifecycle()
    val likedTrackIds by playerViewModel.likedTrackIds.collectAsStateWithLifecycle()

    NativePlayerContent(playbackState, parsedLyrics, currentAudioQuality, onClose, artworkAlpha, onArtworkBoundsChanged,
        modifier, contentAlpha, backgroundAlpha, onArtworkCornerRadiusChanged, onArtworkShadowChanged,
        onArtworkTrackTopChanged, onGrabberDragStart, onGrabberDragDelta, onGrabberDragEnd,
        isLyricsLoading, likedTrackIds, playerViewModel::onPlayPause, playerViewModel::onNext,
        { playerViewModel.onPrevious() }, playerViewModel::seekTo, playerViewModel::toggleTrackLiked,
        playerViewModel::togglePlaybackMode, playerViewModel::setPlaybackMode, playerViewModel::selectAudioQuality,
        playerViewModel::playQueueTrackAt, playerViewModel::removeQueueTrackAt, playerViewModel::clearQueue)
}

/** 播放页通用内容容器，保持各屏幕宽度下一致的页面状态树，由上层注入实时播放回调。 */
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
    onSetMode: (PlaybackMode) -> Unit = {},
    onQuality: (OnlineAudioQuality) -> Unit = {},
    onQueueTrack: (Int) -> Unit = {},
    onRemoveTrack: (Int) -> Unit = {},
    onClearQueue: () -> Unit = {}
) {
    val currentPosition = playbackState.currentPositionMs
    val isPlaying = playbackState.status == PlayerStatus.PLAYING
    val isBuffering = playbackState.status == PlayerStatus.BUFFERING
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

    var currentPage by rememberSaveable { mutableStateOf(NativePlayerPage.ALBUM) }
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

    LaunchedEffect(hasTrack) {
        if (!hasTrack) {
            currentPage = NativePlayerPage.ALBUM
            lyricsControlsVisible = true
            showMoreSheet = false
        }
    }

    LaunchedEffect(currentPage) {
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
            // 歌词页无操作自动隐藏控制栏的超时时长（ms）
            delay(4800L)
            lyricsControlsVisible = false
        }
    }

    // 歌词页按系统返回键时优先退回专辑封面页；专辑页按返回交由上层关闭播放器
    BackHandler(enabled = currentPage == NativePlayerPage.LYRIC && !anySheetOpen) {
        currentPage = NativePlayerPage.ALBUM
    }

    // 更多操作菜单弹窗（含音质与曲目详情）
    val moreSheet: @Composable () -> Unit = {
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

    val adaptiveWindow = LocalAdaptiveWindow.current
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isQualityPopupMounted) Modifier.layerBackdrop(foregroundBackdrop) else Modifier)
        ) {
            when {
                adaptiveWindow.useAmllTabletPlayer -> {
                    AmllTabletPlayerContent(
                        state = playbackState,
                        lyrics = parsedLyrics,
                        quality = currentAudioQuality,
                        onClose = onClose,
                        artworkAlpha = artworkAlpha,
                        onArtworkBoundsChanged = onArtworkBoundsChanged,
                        onPlayPause = {
                            notifyUserActivity()
                            onPlayPause()
                        },
                        onNext = {
                            notifyUserActivity()
                            onNext()
                        },
                        onPrevious = {
                            notifyUserActivity()
                            onPrevious()
                        },
                        onSeek = { posMs ->
                            notifyUserActivity()
                            onSeek(posMs)
                        },
                        onQuality = {
                            notifyUserActivity()
                            if (hasTrack && !isLocalTrack) showQualitySheet = true
                        },
                        onQueue = {
                            notifyUserActivity()
                            showQueueSheet = true
                        },
                        isLyricsLoading = isLyricsLoading,
                        likedTrackIds = likedTrackIds,
                        onToggleStar = { trackId ->
                            notifyUserActivity()
                            onToggleStar(trackId)
                        },
                        onToggleMode = {
                            notifyUserActivity()
                            onToggleMode()
                        },
                        modifier = Modifier.fillMaxSize(),
                        isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                        onToggleLyrics = {
                            notifyUserActivity()
                            currentPage = if (currentPage == NativePlayerPage.LYRIC) NativePlayerPage.ALBUM else NativePlayerPage.LYRIC
                        },
                        onMore = {
                            notifyUserActivity()
                            showMoreSheet = true
                        },
                        onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it },
                        lyricsControlsVisible = lyricsControlsVisible,
                        onToggleLyricsControls = {
                            interactionTick++
                            lyricsControlsVisible = !lyricsControlsVisible
                        },
                        onUserActivity = notifyUserActivity,
                        contentAlpha = contentAlpha,
                        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                        onArtworkShadowChanged = onArtworkShadowChanged,
                        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                        onGrabberDragStart = onGrabberDragStart,
                        onGrabberDragDelta = onGrabberDragDelta,
                        onGrabberDragEnd = onGrabberDragEnd
                    )
                }
                adaptiveWindow.useExpandedPlayer -> {
                ExpandedNativePlayerContent(
                    state = playbackState,
                    lyrics = parsedLyrics,
                    quality = currentAudioQuality,
                    onClose = onClose,
                    artworkAlpha = artworkAlpha,
                    onArtworkBoundsChanged = onArtworkBoundsChanged,
                    onPlayPause = {
                        notifyUserActivity()
                        onPlayPause()
                    },
                    onNext = {
                        notifyUserActivity()
                        onNext()
                    },
                    onPrevious = {
                        notifyUserActivity()
                        onPrevious()
                    },
                    onSeek = { posMs ->
                        notifyUserActivity()
                        onSeek(posMs)
                    },
                    onQuality = {
                        notifyUserActivity()
                        if (hasTrack && !isLocalTrack) showQualitySheet = true
                    },
                    onQueue = {
                        notifyUserActivity()
                        showQueueSheet = true
                    },
                    isLyricsLoading = isLyricsLoading,
                    likedTrackIds = likedTrackIds,
                    onToggleStar = { trackId ->
                        notifyUserActivity()
                        onToggleStar(trackId)
                    },
                    onToggleMode = {
                        notifyUserActivity()
                        onToggleMode()
                    },
                    modifier = Modifier.fillMaxSize(),
                    isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                    onToggleLyrics = {
                        notifyUserActivity()
                        currentPage = if (currentPage == NativePlayerPage.LYRIC) NativePlayerPage.ALBUM else NativePlayerPage.LYRIC
                    },
                    onMore = {
                        notifyUserActivity()
                        showMoreSheet = true
                    },
                    onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it },
                    lyricsControlsVisible = lyricsControlsVisible,
                    onToggleLyricsControls = {
                        interactionTick++
                        lyricsControlsVisible = !lyricsControlsVisible
                    },
                    onUserActivity = notifyUserActivity,
                    contentAlpha = contentAlpha,
                    onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                    onArtworkShadowChanged = onArtworkShadowChanged,
                    onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                    onGrabberDragStart = onGrabberDragStart,
                    onGrabberDragDelta = onGrabberDragDelta,
                    onGrabberDragEnd = onGrabberDragEnd
                )
            }
                else -> {

    val activeLineIndex = remember(parsedLyrics, currentPosition) {
        if (parsedLyrics.lines.isEmpty()) {
            -1
        } else {
            parsedLyrics.lines.indexOfLast { it.startTime <= currentPosition }.coerceAtLeast(0)
        }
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

    val playbackScale = rememberAppleMusicPlaybackScale(isPlaying = isPlaying)
    val albumInfoAlpha = remember { derivedStateOf { appleMusicAlbumInfoAlpha(lyricAnimFraction.value) } }
    val headerInfoAlpha = remember { derivedStateOf { appleMusicHeaderInfoAlpha(lyricAnimFraction.value) } }
    val lyricsLayerAlpha = remember { derivedStateOf { appleMusicLyricsAlpha(lyricAnimFraction.value) } }
    val showAlbumInfo by remember { derivedStateOf { albumInfoAlpha.value > 0.001f } }
    val showHeaderInfo by remember { derivedStateOf { headerInfoAlpha.value > 0.001f } }
    val showLyricsLayer by remember { derivedStateOf { lyricsLayerAlpha.value > 0.001f } }
    val pastLyricMidpoint by remember { derivedStateOf { lyricAnimFraction.value > 0.5f } }

    // 独立预览/测试模式（未注入外层容器拖拽回调时）仅响应顶部小白条的本地下拉回弹
    val fallbackScope = rememberCoroutineScope()
    val fallbackOffsetY = remember { Animatable(0f) }

    val density = LocalDensity.current
    var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize().testTag("player_stacked")
            .semantics { stateDescription = if (currentPage == NativePlayerPage.LYRIC) "\u6b4c\u8bcd" else "\u4e13\u8f91" }
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                if (rootOriginInWindow != pos) {
                    rootOriginInWindow = pos
                }
            }
            .offset {
                IntOffset(0, fallbackOffsetY.value.roundToInt())
            }
    ) {
        val viewportWidthDp = maxWidth
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
        val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val statusBarTopDp = with(density) { statusBarTopPx.toDp() }
        val navBarBottomDp = with(density) { navBarBottomPx.toDp() }

        // 底部控制栏预估初始高度（首帧测得真实高度后更新）
        var measuredControlsHeightPx by remember {
            mutableIntStateOf(with(density) { 232.dp.roundToPx() })
        }

        // 竖屏大屏下限制内容区最大宽度 680dp 并居中留白；手机竖屏收窄至 24dp（对齐 AMLL 窄屏比例）
        val contentWidthDp = maxWidth.coerceAtMost(680.dp)
        val horizontalPaddingDp = (maxWidth - contentWidthDp) / 2 + 24.dp
        val horizontalPaddingPx = with(density) { horizontalPaddingDp.toPx() }
        val grabberRegionHeightPx = with(density) { 36.dp.toPx() }

        // 专辑页歌曲信息行位置（位于底部控制区上方 18dp）
        val albumInfoHeightPx = with(density) { 56.dp.toPx() }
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

        // 歌词页顶部 54dp 小封面几何边界
        val headerCoverSizeDp = 54.dp
        val headerCoverSizePx = with(density) { headerCoverSizeDp.toPx() }
        val headerTopPx = statusBarTopPx + grabberRegionHeightPx + with(density) { 2.dp.toPx() }
        val headerBounds = Rect(
            left = horizontalPaddingPx,
            top = headerTopPx,
            right = horizontalPaddingPx + headerCoverSizePx,
            bottom = headerTopPx + headerCoverSizePx
        )

        // 大封面与顶栏小封面的圆角（dp）及大封面阴影半径
        val normalRadiusPx = with(density) { 14.dp.toPx() }
        val headerRadiusPx = with(density) { 8.dp.toPx() }
        val normalShadowPx = with(density) { 26.dp.toPx() }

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

        // 向外层双向共享封面容器报告终点几何信息（暂停态大封面缩放为 0.87x）
        val settledTargetProgress = if (currentPage == NativePlayerPage.LYRIC) 1f else 0f
        val settledTargetScale = if (isPlaying) 1f else AppleMusicPausedArtworkScale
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
        val targetCornerDp = if (currentPage == NativePlayerPage.LYRIC) 8.dp else 14.dp
        val targetShadowDp = if (currentPage == NativePlayerPage.LYRIC) 0.dp else (26.dp * settledTargetScale)
        val trackContainerTop = currentPage == NativePlayerPage.LYRIC || pastLyricMidpoint

        SideEffect {
            if (settledRootBounds.width > 1f && settledRootBounds.height > 1f) {
                onArtworkBoundsChanged(settledRootBounds)
                onArtworkCornerRadiusChanged(targetCornerDp)
                onArtworkShadowChanged(targetShadowDp)
                onArtworkTrackTopChanged(trackContainerTop)
            }
        }

        // 控制栏显隐时动态调整歌词视口底部内边距（展开刚度 380f，收起刚度 190f）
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
            label = "lyricsBottomInset"
        )

        // Layer 0: 封面动态流体网格背景
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = backgroundAlpha?.value ?: 1f
                }
        ) {
            if (LocalPlayerBackdrop.current == null) PlayerBackdrop(track, isPlaying = isPlaying)
        }

        // Layer 1: 前景交互内容层（随外层展开/收起透明度渐变）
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
            // 1. 歌词视口层：固定裁切在顶部小封面与底部控制栏之间，内部仅执行垂直位移动画防止遮挡控制栏
            val lyricViewportTopPx = headerTopPx + headerCoverSizePx + with(density) { 4.dp.toPx() }
            val lyricViewportTopDp = with(density) { lyricViewportTopPx.toDp() }
            val lyricEntryOffsetY = {
                appleMusicLyricsTranslationY(
                    progress = lyricAnimFraction.value,
                    albumInformationBottom = albumInfoTopPx + albumInfoHeightPx,
                    lyricViewportTop = lyricViewportTopPx
                )
            }
            if (currentPage == NativePlayerPage.LYRIC || showLyricsLayer) {
                NativePlayerLyricViewport(
                    currentPage = currentPage,
                    parsedLyrics = parsedLyrics,
                    activeLineIndex = activeLineIndex,
                    currentPositionMs = currentPosition,
                    isPlaying = isPlaying,
                    isLyricsLoading = isLyricsLoading,
                    hasTrack = hasTrack,
                    controlsShown = controlsShown,
                    horizontalPaddingDp = horizontalPaddingDp,
                    lyricViewportTopDp = lyricViewportTopDp,
                    lyricsBottomInsetDp = lyricsBottomInsetDp,
                    lyricsLayerAlpha = lyricsLayerAlpha,
                    lyricEntryOffsetY = lyricEntryOffsetY,
                    onSeek = onSeek,
                    onToggleControls = {
                        interactionTick++
                        lyricsControlsVisible = !lyricsControlsVisible
                    },
                    onUserActivity = notifyUserActivity
                )
            }

            // 2. 专辑页曲目信息与收藏/更多按钮（切向歌词页时上移并淡出）
            val albumTextOrigin = Offset(horizontalPaddingPx, albumInfoTopPx)
            val headerTextLeftPx = horizontalPaddingPx + headerCoverSizePx + with(density) { 14.dp.toPx() }
            val headerTextOrigin = Offset(headerTextLeftPx, headerTopPx)

            if (showAlbumInfo) {
                NativePlayerAlbumInfoSection(
                    track = track,
                    isExplicit = isExplicit,
                    isStarred = isStarred,
                    currentPage = currentPage,
                    viewportWidthDp = viewportWidthDp,
                    horizontalPaddingDp = horizontalPaddingDp,
                    horizontalPaddingPx = horizontalPaddingPx,
                    albumInfoTopPx = albumInfoTopPx,
                    albumTextOrigin = albumTextOrigin,
                    headerTextOrigin = headerTextOrigin,
                    lyricAnimFraction = { lyricAnimFraction.value },
                    albumInfoAlpha = albumInfoAlpha,
                    onToggleStar = onToggleStar,
                    onOpenMoreSheet = { showMoreSheet = true }
                )
            }

            // 3. 歌词页顶部紧凑曲目信息与收藏/更多按钮
            if (showHeaderInfo) {
                NativePlayerLyricHeaderSection(
                    track = track,
                    isExplicit = isExplicit,
                    isStarred = isStarred,
                    currentPage = currentPage,
                    viewportWidthDp = viewportWidthDp,
                    horizontalPaddingDp = horizontalPaddingDp,
                    headerTextLeftPx = headerTextLeftPx,
                    headerTopPx = headerTopPx,
                    headerCoverSizeDp = headerCoverSizeDp,
                    lyricAnimFraction = { lyricAnimFraction.value },
                    headerInfoAlpha = headerInfoAlpha,
                    onReturnToAlbum = {
                        notifyUserActivity()
                        currentPage = NativePlayerPage.ALBUM
                    },
                    onToggleStar = { trackId ->
                        notifyUserActivity()
                        onToggleStar(trackId)
                    },
                    onOpenMoreSheet = {
                        notifyUserActivity()
                        showMoreSheet = true
                    }
                )
            }

            // 4. 底部播放控制栏（歌词页无操作时向下收起并淡出隐藏）
            NativePlayerBottomControlsSection(
                controlsShown = controlsShown,
                navBarBottomDp = navBarBottomDp,
                currentPositionMs = currentPosition,
                durationMs = playbackState.durationMs,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                isLyricsPage = currentPage == NativePlayerPage.LYRIC,
                hasTrack = hasTrack,
                currentAudioQuality = currentAudioQuality,
                isLocalTrack = isLocalTrack,
                playbackMode = playbackState.playbackMode,
                onMeasuredHeightChanged = { measuredControlsHeightPx = it },
                onControlPointerPressed = { interactionTick++ },
                onAudioQualityClick = {
                    notifyUserActivity()
                    if (hasTrack && !isLocalTrack) {
                        showQualitySheet = true
                    }
                },
                onPlayPause = {
                    notifyUserActivity()
                    onPlayPause()
                },
                onNext = {
                    notifyUserActivity()
                    onNext()
                },
                onPrevious = {
                    notifyUserActivity()
                    onPrevious()
                },
                onSeekTo = { posMs ->
                    notifyUserActivity()
                    onSeek(posMs)
                },
                onToggleLyrics = {
                    notifyUserActivity()
                    currentPage = if (currentPage == NativePlayerPage.LYRIC) {
                        NativePlayerPage.ALBUM
                    } else {
                        NativePlayerPage.LYRIC
                    }
                },
                onTogglePlaybackMode = {
                    notifyUserActivity()
                    onToggleMode()
                },
                onQueueClick = {
                    notifyUserActivity()
                    showQueueSheet = true
                },
                onQualityBadgeBoundsChanged = { qualityBadgeBoundsInRoot = it }
            )

            // 5. 顶部收起手势小白条（仅此区域响应下拉与点击收起，避免页面主体误触）
            NativePlayerGrabberBar(
                statusBarTopDp = statusBarTopDp,
                onClose = onClose,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                fallbackScope = fallbackScope,
                fallbackOffsetY = fallbackOffsetY
            )
        }

        // Layer 2: 常驻共享封面层（在专辑大封面与歌词页顶栏 54dp 小封面间连续插值，并与外层迷你播放器衔接）
        val sharedArtwork = LocalPlayerArtwork.current
        val layoutCoverSizeDp = with(density) { maxCoverSizePx.roundToInt().coerceAtLeast(1).toDp() }
        Box(
            modifier = Modifier
                .playerArtworkMotion(liveArtworkFrame)
                .size(layoutCoverSizeDp)
                .graphicsLayer {
                    val frame = liveArtworkFrame()
                    val scale = (frame.bounds.width / size.width.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                    alpha = artworkAlpha.value
                    shadowElevation = frame.shadowElevation / scale
                    ambientShadowColor = Color.Black.copy(alpha = 0.68f)
                    spotShadowColor = Color.Black.copy(alpha = 0.82f)
                    shape = RoundedRectangle(with(density) { (frame.cornerRadius / scale).toDp() })
                    clip = true
                }
                .background(PlayerArtworkPlaceholderColor)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
                    onClick = {
                        notifyUserActivity()
                        currentPage = if (currentPage == NativePlayerPage.ALBUM) {
                            NativePlayerPage.LYRIC
                        } else {
                            NativePlayerPage.ALBUM
                        }
                    }
                )
        ) {
            if (track != null && !track.coverUrl.isNullOrBlank()) {
                AnimatedContent(
                    targetState = track.coverUrl,
                    transitionSpec = {
                        (fadeIn(tween(340)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)))
                            .togetherWith(fadeOut(tween(280)))
                    },
                    label = "residentCoverTransition",
                    modifier = Modifier.fillMaxSize()
                ) { coverUrl ->
                    val normalizedUrl = remember(coverUrl) { normalizeHighResCoverUrl(coverUrl) }
                    val painter = sharedArtwork?.takeIf { it.first == normalizedUrl }?.second
                    if (painter != null) {
                        Image(
                            painter = painter,
                            contentDescription = "专辑封面",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = rememberHighResArtworkRequest(coverUrl),
                            contentDescription = "专辑封面",
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(
                            width = 1.dp,
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = MiuixIcons.Music,
                        contentDescription = "未在播放",
                        tint = Color.White.copy(alpha = 0.36f),
                        modifier = Modifier.size(64.dp)
                    )
                }
            }
        }
        }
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
                onTrackClick = { index -> onQueueTrack(index) },
                onRemoveTrack = { index -> onRemoveTrack(index) },
                onClearQueue = { onClearQueue() },
                onTogglePlaybackMode = { onToggleMode() },
                onDismiss = { showQueueSheet = false }
            )
        }

        // 更多操作弹窗（从右侧 ••• 按钮触发）
        moreSheet()
    }
}

