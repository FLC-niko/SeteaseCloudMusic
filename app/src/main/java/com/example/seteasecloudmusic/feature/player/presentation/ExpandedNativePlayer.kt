package com.example.seteasecloudmusic.feature.player.presentation

import com.example.seteasecloudmusic.core.ui.components.AppleMusicExplicitBadge
import com.example.seteasecloudmusic.core.ui.components.AppleMusicHeartIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveOverlayPane
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassPanel
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.shapes.RoundedRectangle
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveTwoPane
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow

/**
 * 横屏及大屏展开态下的双栏播放器界面，左侧展示专辑封面，右侧展示曲目信息、控制栏或歌词。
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

    ExpandedNativePlayerContent(state, lyrics, quality, onClose, artworkAlpha, onArtworkBoundsChanged,
        viewModel::onPlayPause, viewModel::onNext, { viewModel.onPrevious() }, viewModel::seekTo,
        onQuality, onQueue, isLyricsLoading, likedTrackIds, viewModel::toggleTrackLiked,
        viewModel::togglePlaybackMode)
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
    onQualityBadgeBoundsChanged: ((Rect) -> Unit)? = null
) {
    val sharedBackground = LocalPlayerBackdrop.current
    val background = sharedBackground ?: rememberLayerBackdrop { drawContent() }
    val track = state.currentTrack
    val playing = state.status == PlayerStatus.PLAYING
    val buffering = state.status == PlayerStatus.BUFFERING
    val window = LocalAdaptiveWindow.current
    val local = track?.let {
        it.id < 0 || it.playableUrl?.let { url ->
            url.startsWith("content:") || url.startsWith("file:") || url.startsWith("/")
        } == true
    } == true
    val isStarred = track?.id?.let { it in likedTrackIds } == true
    val isExplicit = remember(track?.id, track?.title, lyrics) { isExplicitTrack(track, lyrics) }
    val sharedArtwork = LocalPlayerArtwork.current
    val fontGrowth = (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
    // 歌词页底部悬浮控制栏容器高度（展开大屏 196dp / 窄横屏 144dp，并随系统字号扩展）
    val lyricsBarHeight = if (window.isBook) 196.dp + 64.dp * fontGrowth else 144.dp + 32.dp * fontGrowth

    val controls: @Composable () -> Unit = {
        AppleMusicPlaybackControls(
            currentPositionMs = state.currentPositionMs,
            durationMs = state.durationMs,
            isPlaying = playing,
            isBuffering = buffering,
            isLyricsPage = isLyricsPage,
            hasTrack = track != null,
            currentAudioQuality = quality,
            isLocalTrack = local,
            playbackMode = state.playbackMode,
            onTogglePlaybackMode = onToggleMode,
            onAudioQualityClick = onQuality,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious,
            onSeekTo = onSeek,
            onToggleLyrics = onToggleLyrics,
            onQueueClick = onQueue,
            onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged
        )
    }

    Box(
        modifier
            .fillMaxSize().testTag("player_two_column")
            .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
            .background(if (sharedBackground == null) Color(0xFF101014) else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    ) {
        if (sharedBackground == null) PlayerBackdrop(track, Modifier.layerBackdrop(background), playing)

        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // 顶部居中收起指示条（仅此区域响应点按或下滑 > 80dp 收起）
            Box(
                modifier = Modifier
                    .align(if (window.isBook) Alignment.End else Alignment.CenterHorizontally)
                    .padding(horizontal = if (window.isBook) 20.dp else 0.dp)
                    .testTag("player_close")
                    .size(width = 120.dp, height = 32.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
                    .pointerInput(onClose) {
                        var dragged = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragged = 0f },
                            onVerticalDrag = { change, amount ->
                                change.consume()
                                dragged += amount
                            },
                            onDragEnd = {
                                if (dragged > 80.dp.toPx()) onClose()
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .size(width = 42.dp, height = 4.5.dp)
                        .background(Color.White.copy(alpha = 0.34f), RoundedCornerShape(2.25.dp))
                )
            }

            AdaptiveTwoPane(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                // 主栏（封面）占比：极矮横屏 0.36，较窄展开屏 0.50，常规大屏 0.44
                primaryFraction = if (window.height < 480.dp) 0.36f else if (window.width < 760.dp) 0.50f else 0.44f,
                // 左右分栏间距（dp）
                gap = 28.dp,
                primary = {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BoxWithConstraints(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth().testTag("player_media"),
                            contentAlignment = Alignment.Center
                        ) {
                            // 封面边长上限 400dp，并按容器宽高预留内边距
                            val coverSize = minOf(maxWidth - 16.dp, maxHeight - 12.dp, 400.dp).coerceAtLeast(0.dp)
                            val playbackScale by rememberAppleMusicPlaybackScale(playing)
                            Box(
                                Modifier
                                    .size(coverSize)
                                    .graphicsLayer {
                                        scaleX = playbackScale
                                        scaleY = playbackScale
                                        alpha = artworkAlpha.value
                                    }
                                    .shadow(24.dp, RoundedRectangle(24.dp))
                                    .clip(RoundedRectangle(24.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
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

                    }
                },
                secondary = {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(end = 20.dp)
                    ) {
                        if (!isLyricsPage) {
                            PlayerTrackCaption(track, isStarred, isExplicit,
                                { track?.let { onToggleStar(it.id) } }, onMore)
                            Box(Modifier.weight(1f).fillMaxWidth().testTag("player_controls")
                                .verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) { controls() }
                        } else when {
                            lyrics.lines.isNotEmpty() -> {
                                val index = lyrics.lines
                                    .indexOfLast { it.startTime <= state.currentPositionMs }
                                    .coerceAtLeast(0)
                                LyricsColumn(
                                    lyrics = lyrics,
                                    activeLineIndex = index,
                                    currentTimeMs = state.currentPositionMs,
                                    isPlaying = playing,
                                    onLineClick = onSeek,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                )
                            }
                            isLyricsLoading && track != null -> {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppLoadingIndicator(color = Color.White.copy(alpha = 0.78f))
                                }
                            }
                            else -> {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        if (track == null) "选择一首音乐，开始聆听" else "暂无歌词",
                                        color = Color.White.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            )
            if (isLyricsPage) {
                AdaptiveOverlayPane(Modifier.fillMaxWidth().height(lyricsBarHeight)) {
                    ExpandedPlaybackBar(state, quality, background, onPlayPause, onPrevious, onNext, onSeek,
                        onQuality, onToggleMode, onToggleLyrics, onQueue, onMore,
                        Modifier.align(Alignment.BottomCenter).widthIn(max = 960.dp).fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged)
                }
            }
        }
    }
}

@Composable
private fun PlayerTrackCaption(
    track: Track?,
    isStarred: Boolean,
    isExplicit: Boolean,
    onToggleStar: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth().testTag("player_track_caption")
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isExplicit) {
                    Spacer(Modifier.width(6.dp))
                    AppleMusicExplicitBadge(size = 15.dp)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                track?.artists?.joinToString(" / ") { it.name } ?: "从音乐库中挑选喜欢的音乐",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (track != null) {
            Box(
                Modifier
                    .size(38.dp)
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
