package com.example.seteasecloudmusic.feature.player.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppleMusicExplicitBadge
import com.example.seteasecloudmusic.core.ui.components.AppleMusicHeartIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicLyricsToggleIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicPlaybackModeIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicQueueIcon
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** AMLL `auto.tsx`: 宽高比决定横竖布局（`width < height` 为竖屏）。 */
internal fun resolveAmllTabletIsVertical(widthDp: Float, heightDp: Float): Boolean =
    widthDp < heightDp

internal data class AmllHorizontalMetrics(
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
 * 参照 `applemusic-like-lyrics/packages/react-full/src/layout/horizontal.module.css`
 * 计算平板横屏布局尺寸与比例：
 * - 左栏 0.45fr，右栏 0.55fr
 * - 封面与控制区同宽：`min(50vh, 38vw)`（高度 <= 1000 时 `min(45vh, 38vw)`）
 * - 隐藏歌词时左栏平移至屏宽中点（等同 CSS `--hide-lyric-left: 61.111111%`）
 * - 歌词右内边距：大屏 15%，常规屏 8%
 */
internal fun computeAmllHorizontalMetrics(widthDp: Float, heightDp: Float): AmllHorizontalMetrics {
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
    // 预留顶部手势条、歌曲信息、控制栏与底栏空间，确保 600dp 高的小平板也不会纵向裁切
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

    return AmllHorizontalMetrics(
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

internal data class AmllVerticalMetrics(
    val sidePaddingDp: Float,
    val smallCoverSizeDp: Float,
    val headerGapDp: Float,
    val lyricFontSizeSp: Float,
    val bigInfoVerticalPaddingDp: Float,
    val volumeBottomPaddingDp: Float,
    val lyricAlignFraction: Float
)

/**
 * 参照 `applemusic-like-lyrics/packages/react-full/src/layout/vertical.module.css`
 * 计算平板竖屏布局尺寸与比例：
 * - 左右外边距 `3em`（48dp）
 * - 歌词模式左上角小封面 `6em`（96dp）
 * - 歌词锚点按视口高度约 22% 比例对齐（与手机竖屏高亮行在整屏中的纵深比例一致）
 */
internal fun computeAmllVerticalMetrics(widthDp: Float, heightDp: Float): AmllVerticalMetrics {
    val safeW = widthDp.coerceAtLeast(1f)
    val safeH = heightDp.coerceAtLeast(1f)
    val isCompactHeight = safeH <= 800f
    return AmllVerticalMetrics(
        sidePaddingDp = 48f,
        smallCoverSizeDp = 96f,
        headerGapDp = 16f,
        lyricFontSizeSp = max(safeH * 0.032f, safeW * 0.042f).coerceIn(30f, 44f),
        bigInfoVerticalPaddingDp = if (isCompactHeight) 12f else 20f,
        volumeBottomPaddingDp = if (isCompactHeight) 16f else 28f,
        lyricAlignFraction = 0.22f
    )
}

private val AmllEaseInOut = CubicBezierEasing(0.5f, 0f, 0.5f, 1f)

/**
 * 平板横竖屏自适应播放器入口（参照 `applemusic-like-lyrics-main.zip` 的 `AutoLyricLayout`）。
 * 手机横竖屏与折叠半折叠（Book / Tabletop）不进入此组件，保持原有实现不变。
 */
@Composable
internal fun AmllTabletPlayerContent(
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
    val local = remember(track) {
        track?.let {
            it.id < 0 || it.playableUrl?.let { url ->
                url.startsWith("content:") || url.startsWith("file:") || url.startsWith("/")
            } == true
        } == true
    }
    val isStarred = track?.id?.let { it in likedTrackIds } == true
    val isExplicit = remember(track?.id, track?.title, lyrics) { isExplicitTrack(track, lyrics) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(if (sharedBackground == null) Color(0xFF101014) else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = {}) }
    ) {
        if (sharedBackground == null) {
            PlayerBackdrop(track, isPlaying = playing)
        }

        val isVertical = resolveAmllTabletIsVertical(maxWidth.value, maxHeight.value)
        val foregroundModifier = Modifier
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

        if (isVertical) {
            AmllTabletVerticalLayout(
                state = state,
                lyrics = lyrics,
                quality = quality,
                track = track,
                playing = playing,
                buffering = buffering,
                local = local,
                isStarred = isStarred,
                isExplicit = isExplicit,
                isLyricsLoading = isLyricsLoading,
                isLyricsPage = isLyricsPage,
                lyricsControlsVisible = lyricsControlsVisible,
                artworkAlpha = artworkAlpha,
                onClose = onClose,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeek = onSeek,
                onQuality = onQuality,
                onQueue = onQueue,
                onToggleStar = onToggleStar,
                onToggleMode = onToggleMode,
                onToggleLyrics = onToggleLyrics,
                onMore = onMore,
                onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                onToggleLyricsControls = onToggleLyricsControls,
                onUserActivity = onUserActivity,
                onArtworkBoundsChanged = onArtworkBoundsChanged,
                onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                onArtworkShadowChanged = onArtworkShadowChanged,
                onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                modifier = foregroundModifier
            )
        } else {
            AmllTabletHorizontalLayout(
                state = state,
                lyrics = lyrics,
                quality = quality,
                track = track,
                playing = playing,
                buffering = buffering,
                local = local,
                isStarred = isStarred,
                isExplicit = isExplicit,
                isLyricsLoading = isLyricsLoading,
                isLyricsPage = isLyricsPage,
                artworkAlpha = artworkAlpha,
                onClose = onClose,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onSeek = onSeek,
                onQuality = onQuality,
                onQueue = onQueue,
                onToggleStar = onToggleStar,
                onToggleMode = onToggleMode,
                onToggleLyrics = onToggleLyrics,
                onMore = onMore,
                onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
                onUserActivity = onUserActivity,
                onArtworkBoundsChanged = onArtworkBoundsChanged,
                onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
                onArtworkShadowChanged = onArtworkShadowChanged,
                onArtworkTrackTopChanged = onArtworkTrackTopChanged,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                modifier = foregroundModifier
            )
        }
    }
}

/**
 * 平板横屏 AMLL 布局：
 * - 隐藏歌词（专辑模式）：封面 + 控制栏（含歌名、进度、播放键、音量）与顶部小白条整体水平居中
 * - 显示歌词：整组左栏平滑移至 `0.45fr` 区域居中，右侧 `0.55fr` 淡入全高歌词，当前行垂直居中对齐专辑封面中线
 * - 底部常驻极简功能栏：左侧切换播放模式，右侧歌词开关 / 待播清单
 */
@Composable
private fun AmllTabletHorizontalLayout(
    state: PlaybackState,
    lyrics: ParsedLyrics,
    quality: OnlineAudioQuality,
    track: Track?,
    playing: Boolean,
    buffering: Boolean,
    local: Boolean,
    isStarred: Boolean,
    isExplicit: Boolean,
    isLyricsLoading: Boolean,
    isLyricsPage: Boolean,
    artworkAlpha: State<Float>,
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
    val density = LocalDensity.current
    val sharedArtwork = LocalPlayerArtwork.current

    // AMLL 水平布局切换缓动：cubic-bezier(0.5, 0, 0.5, 1) 500ms
    val lyricPresence by animateFloatAsState(
        targetValue = if (isLyricsPage) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = AmllEaseInOut),
        label = "amllHorizontalSlide"
    )
    val lyricAlpha by animateFloatAsState(
        targetValue = if (isLyricsPage) 1f else 0f,
        animationSpec = if (isLyricsPage) {
            tween(durationMillis = 500, delayMillis = 250, easing = AmllEaseInOut)
        } else {
            tween(durationMillis = 250, easing = AmllEaseInOut)
        },
        label = "amllHorizontalLyricAlpha"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("player_two_column")
            .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
            .windowInsetsPadding(WindowInsets.displayCutout)
    ) {
        val metrics = computeAmllHorizontalMetrics(maxWidth.value, maxHeight.value)
        val columnWidthDp = metrics.columnWidthDp.dp
        val bottomBarHeightDp = if (metrics.isCompactHeight) 48.dp else 56.dp
        val bottomBarPaddingBottomDp = if (metrics.isCompactHeight) 8.dp else 14.dp
        val mainAreaHeightDp = (maxHeight - bottomBarHeightDp - bottomBarPaddingBottomDp).coerceAtLeast(1.dp)

        // 实时记录封面与歌词面板在父容器内的相对位置，使高亮歌词垂直居中对齐封面中心
        var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
        var coverCenterYInRoot by remember { mutableStateOf<Dp?>(null) }
        var lyricPaneTopInRoot by remember { mutableStateOf<Dp?>(null) }

        val targetLeftDp = (if (isLyricsPage) metrics.infoCenterXShownDp else metrics.infoCenterXHiddenDp).dp - columnWidthDp / 2
        val currentLeftDp = mix(metrics.infoCenterXHiddenDp, metrics.infoCenterXShownDp, lyricPresence).dp - columnWidthDp / 2

        val playbackScale by rememberAppleMusicPlaybackScale(playing)
        val coverCornerRadius = if (columnWidthDp < 280.dp) 14.dp else 18.dp
        val shadowRadiusDp = if (playing) 28.dp else 20.dp
        val coverShape = remember(coverCornerRadius) { RoundedCornerShape(coverCornerRadius) }
        val shadowOffsetYPx = with(density) { (if (playing) 12.dp else 8.dp).toPx() }
        val shadowBlurPx = with(density) { (if (playing) 28.dp else 18.dp).toPx() }
        val shadowAlpha = if (playing) 0.28f else 0.22f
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
            // 右侧歌词列（0.55fr，显示歌词时淡入，垂直对齐专辑封面中心）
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
                    // 参照 AMLL mask-image: linear-gradient(transparent, black 10%, black 90%, transparent)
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

                // 顶部收起手势小白条（对齐封面列上方，与 AMLL thumb 槽位一致）
                AmllGrabberBar(
                    onClose = onClose,
                    onGrabberDragStart = onGrabberDragStart,
                    onGrabberDragDelta = onGrabberDragDelta,
                    onGrabberDragEnd = onGrabberDragEnd
                )

                Spacer(Modifier.height(if (metrics.isCompactHeight) 8.dp else 14.dp))

                // 专辑封面
                Box(
                    modifier = Modifier
                        .size(columnWidthDp)
                        .testTag("player_media")
                        .onGloballyPositioned { coords ->
                            val bounds = coords.boundsInRoot()
                            val centerYRelPx = bounds.center.y - rootOriginInWindow.y
                            val centerYRelDp = with(density) { centerYRelPx.toDp() }
                            if (coverCenterYInRoot != centerYRelDp) coverCenterYInRoot = centerYRelDp
                            // 上报静止终点边界，避免展开/收起转场期间受到平移中间帧影响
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
                        .amllSoftCoverShadow(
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
                    AmllCoverArtwork(track = track, sharedArtwork = sharedArtwork)
                }

                Spacer(Modifier.height(if (metrics.isCompactHeight) 14.dp else 22.dp))

                // 封面下方控制列（与封面严格等宽）
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_controls")
                ) {
                    AmllMusicInfoRow(
                        track = track,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        titleFontSizeSp = if (metrics.isCompactHeight) 19f else 22f,
                        artistFontSizeSp = if (metrics.isCompactHeight) 15f else 17f,
                        onTitleClick = {
                            if (isLyricsPage) {
                                onUserActivity()
                                onToggleLyrics()
                            }
                        },
                        onToggleStar = { track?.let { onToggleStar(it.id) } },
                        onMore = onMore,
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
                        isLocalTrack = local,
                        onAudioQualityClick = onQuality,
                        onSeekTo = onSeek,
                        onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged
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
                AmllPlaybackModeButton(
                    hasTrack = track != null,
                    playbackMode = state.playbackMode,
                    onClick = onToggleMode
                )
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(metrics.bottomBarItemGapDp.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AmllLyricsToggleButton(
                        isLyricsPage = isLyricsPage,
                        hasTrack = track != null,
                        onClick = onToggleLyrics
                    )
                    AmllQueueButton(onClick = onQueue)
                }
            }
        }
    }
}

/**
 * 平板竖屏 AMLL 布局：
 * - 左右外边距 48dp（`3em`），歌词模式左上角小封面 96dp（`6em`）
 * - 专辑模式（`hideLyric`）：大封面居中 + 歌曲信息 → 进度条 → 播放键 → 功能行 → 音量条
 * - 歌词模式：小封面 + 信息标题行，下方全宽歌词（顶部 10% 锚点对齐），底部可自动隐藏功能栏
 */
@Composable
private fun AmllTabletVerticalLayout(
    state: PlaybackState,
    lyrics: ParsedLyrics,
    quality: OnlineAudioQuality,
    track: Track?,
    playing: Boolean,
    buffering: Boolean,
    local: Boolean,
    isStarred: Boolean,
    isExplicit: Boolean,
    isLyricsLoading: Boolean,
    isLyricsPage: Boolean,
    lyricsControlsVisible: Boolean,
    artworkAlpha: State<Float>,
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
    val density = LocalDensity.current
    val sharedArtwork = LocalPlayerArtwork.current

    // 参照 AMLL vertical.tsx 封面弹簧（stiffness = 200, damping = 30）
    val lyricAnimFraction = remember {
        Animatable(if (isLyricsPage) 1f else 0f)
    }
    LaunchedEffect(isLyricsPage) {
        lyricAnimFraction.animateTo(
            targetValue = if (isLyricsPage) 1f else 0f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 200f, visibilityThreshold = 0.0005f)
        )
    }

    val playbackScale = rememberAppleMusicPlaybackScale(playing)
    val albumAlpha = remember { derivedStateOf { appleMusicAlbumInfoAlpha(lyricAnimFraction.value) } }
    val headerAlpha = remember { derivedStateOf { appleMusicHeaderInfoAlpha(lyricAnimFraction.value) } }
    val lyricsAlpha = remember { derivedStateOf { appleMusicLyricsAlpha(lyricAnimFraction.value) } }
    val showAlbumControls by remember { derivedStateOf { albumAlpha.value > 0.001f } }
    val showHeader by remember { derivedStateOf { headerAlpha.value > 0.001f } }
    val showLyrics by remember { derivedStateOf { lyricsAlpha.value > 0.001f } }
    val pastMidpoint by remember { derivedStateOf { lyricAnimFraction.value > 0.5f } }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("player_stacked")
            .semantics { stateDescription = if (isLyricsPage) "歌词" else "专辑" }
            .systemBarsPadding()
    ) {
        val metrics = computeAmllVerticalMetrics(maxWidth.value, maxHeight.value)
        val sidePaddingDp = metrics.sidePaddingDp.dp
        val sidePaddingPx = with(density) { sidePaddingDp.toPx() }
        val maxWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val maxHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val grabberHeightDp = 34.dp
        val grabberHeightPx = with(density) { grabberHeightDp.toPx() }

        var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }
        var measuredBigControlsHeightPx by remember {
            mutableIntStateOf(with(density) { 368.dp.roundToPx() })
        }

        // 大封面区域（位于 grabber 下方与 bigControls 上方之间居中）
        val bigCoverBandTopPx = grabberHeightPx + with(density) { 12.dp.toPx() }
        val bigCoverBandBottomPx = (maxHeightPx - measuredBigControlsHeightPx - with(density) { 16.dp.toPx() })
            .coerceAtLeast(bigCoverBandTopPx + 1f)
        val bigCoverMaxSizePx = min(
            (maxWidthPx - sidePaddingPx * 2f).coerceAtLeast(1f),
            (bigCoverBandBottomPx - bigCoverBandTopPx).coerceAtLeast(1f)
        )
        val bigCoverLeftPx = (maxWidthPx - bigCoverMaxSizePx) * 0.5f
        val bigCoverTopPx = bigCoverBandTopPx + ((bigCoverBandBottomPx - bigCoverBandTopPx - bigCoverMaxSizePx) * 0.5f).coerceAtLeast(0f)
        val normalBounds = Rect(
            left = bigCoverLeftPx,
            top = bigCoverTopPx,
            right = bigCoverLeftPx + bigCoverMaxSizePx,
            bottom = bigCoverTopPx + bigCoverMaxSizePx
        )

        // 歌词模式左上角 96dp 小封面（AMLL CSS `6em`）
        val headerCoverSizeDp = metrics.smallCoverSizeDp.dp
        val headerCoverSizePx = with(density) { headerCoverSizeDp.toPx() }
        val headerTopPx = grabberHeightPx + with(density) { 12.dp.toPx() }
        val headerBounds = Rect(
            left = sidePaddingPx,
            top = headerTopPx,
            right = sidePaddingPx + headerCoverSizePx,
            bottom = headerTopPx + headerCoverSizePx
        )

        val normalRadiusPx = with(density) { 18.dp.toPx() }
        val headerRadiusPx = with(density) { 10.dp.toPx() }
        val normalShadowPx = with(density) { 28.dp.toPx() }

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

        val settledProgress = if (isLyricsPage) 1f else 0f
        val settledScale = if (playing) 1f else AppleMusicPausedArtworkScale
        val settledFrame = appleMusicArtworkFrame(
            normalBounds = normalBounds,
            headerBounds = headerBounds,
            normalRadius = normalRadiusPx,
            headerRadius = headerRadiusPx,
            normalShadow = normalShadowPx,
            playbackScale = settledScale,
            progress = settledProgress
        )
        val settledRootBounds = settledFrame.bounds.translate(rootOriginInWindow)
        SideEffect {
            if (settledRootBounds.width > 1f && settledRootBounds.height > 1f) {
                onArtworkBoundsChanged(settledRootBounds)
                onArtworkCornerRadiusChanged(if (isLyricsPage) 10.dp else 18.dp)
                onArtworkShadowChanged(if (isLyricsPage) 0.dp else (28.dp * settledScale))
                onArtworkTrackTopChanged(isLyricsPage || pastMidpoint)
            }
        }

        val lyricViewportTopDp = with(density) { (headerTopPx + headerCoverSizePx).toDp() } + metrics.headerGapDp.dp
        val lyricToolbarHeightDp = 56.dp
        val lyricBottomInsetDp by animateDpAsState(
            targetValue = if (lyricsControlsVisible) lyricToolbarHeightDp + 12.dp else 12.dp,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = if (lyricsControlsVisible) 380f else 190f
            ),
            label = "amllVerticalLyricBottomInset"
        )

        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { rootOriginInWindow = it.positionInRoot() }
        ) {
            // 1. 歌词视口（全宽，内部 48dp 左右边距，顶部 10% 锚点对齐）
            if (isLyricsPage || showLyrics) {
                BoxWithConstraints(
                    modifier = Modifier
                        .zIndex(0f)
                        .fillMaxSize()
                        .padding(top = lyricViewportTopDp, bottom = lyricBottomInsetDp)
                        .graphicsLayer { alpha = lyricsAlpha.value }
                        .then(
                            if (isLyricsPage) Modifier else Modifier.clearAndSetSemantics { }
                        )
                ) {
                    val paneHeightDp = maxHeight
                    val edgeFadeDp = (paneHeightDp * 0.10f).coerceIn(28.dp, 88.dp)
                    // 按视口比例对齐（约 22%），与手机竖屏高亮行在屏幕中的整体纵深比例保持一致
                    val lyricAnchorTopDp = (paneHeightDp * metrics.lyricAlignFraction).coerceIn(100.dp, 260.dp)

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
                                controlsVisible = lyricsControlsVisible,
                                onToggleControls = onToggleLyricsControls,
                                onUserActivity = onUserActivity,
                                anchorTopDp = 0.dp,
                                topPaddingDp = lyricAnchorTopDp,
                                topFadeDp = edgeFadeDp,
                                bottomFadeDp = edgeFadeDp,
                                mainFontSizeSp = metrics.lyricFontSizeSp,
                                horizontalPaddingDp = sidePaddingDp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        isLyricsLoading && track != null -> {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                AppLoadingIndicator(color = Color.White.copy(alpha = 0.78f))
                            }
                        }

                        else -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onToggleLyricsControls
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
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

            // 2. 歌词模式顶部小封面右侧歌曲信息（96dp 行高）
            if (showHeader) {
                val headerTextLeftDp = sidePaddingDp + headerCoverSizeDp + metrics.headerGapDp.dp
                Box(
                    modifier = Modifier
                        .zIndex(1f)
                        .align(Alignment.TopStart)
                        .padding(
                            start = headerTextLeftDp,
                            end = sidePaddingDp,
                            top = with(density) { headerTopPx.toDp() }
                        )
                        .height(headerCoverSizeDp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = headerAlpha.value
                            translationY = (1f - lyricAnimFraction.value) * with(density) { 16.dp.toPx() }
                        }
                        .then(
                            if (isLyricsPage) Modifier else Modifier.clearAndSetSemantics { }
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    AmllMusicInfoRow(
                        track = track,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        titleFontSizeSp = 22f,
                        artistFontSizeSp = 17f,
                        onTitleClick = {
                            onUserActivity()
                            onToggleLyrics()
                        },
                        onToggleStar = {
                            onUserActivity()
                            track?.let { onToggleStar(it.id) }
                        },
                        onMore = {
                            onUserActivity()
                            onMore()
                        },
                        modifier = Modifier.testTag("player_track_caption")
                    )
                }
            }

            // 3. 专辑模式下方大控制区（参照 AMLL PrebuiltLyricPlayer bigControlsSlot 顺序：信息 → 进度 → 播放键 → 功能行 → 音量）
            if (showAlbumControls) {
                Column(
                    modifier = Modifier
                        .zIndex(1f)
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = sidePaddingDp)
                        .onSizeChanged { sz ->
                            if (sz.height > 0) measuredBigControlsHeightPx = sz.height
                        }
                        .graphicsLayer {
                            alpha = albumAlpha.value
                            translationY = lyricAnimFraction.value * with(density) { 40.dp.toPx() }
                        }
                        .testTag("player_controls")
                        .then(
                            if (!isLyricsPage) Modifier else Modifier.clearAndSetSemantics { }
                        )
                ) {
                    AmllMusicInfoRow(
                        track = track,
                        isStarred = isStarred,
                        isExplicit = isExplicit,
                        titleFontSizeSp = 24f,
                        artistFontSizeSp = 18f,
                        onTitleClick = {},
                        onToggleStar = { track?.let { onToggleStar(it.id) } },
                        onMore = onMore,
                        modifier = Modifier
                            .padding(vertical = metrics.bigInfoVerticalPaddingDp.dp)
                            .testTag("player_track_caption")
                    )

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

                    Spacer(Modifier.height(16.dp))

                    AppleMusicMainTransportButtons(
                        isPlaying = playing,
                        isBuffering = buffering,
                        hasTrack = track != null,
                        onPlayPause = onPlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious,
                        rowHeight = 76.dp
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AmllLyricsToggleButton(
                            isLyricsPage = false,
                            hasTrack = track != null,
                            onClick = onToggleLyrics
                        )
                        AmllPlaybackModeButton(
                            hasTrack = track != null,
                            playbackMode = state.playbackMode,
                            onClick = onToggleMode
                        )
                        AmllQueueButton(onClick = onQueue)
                    }

                    Spacer(Modifier.height(14.dp))

                    AppleMusicVolumeSlider()

                    Spacer(Modifier.height(metrics.volumeBottomPaddingDp.dp))
                }
            }

            // 4. 歌词模式底部自动隐藏功能栏（方便平板触控随时切模式/队列/退出歌词）
            if (isLyricsPage) {
                AnimatedVisibility(
                    visible = lyricsControlsVisible,
                    enter = fadeIn(tween(220)) + slideInVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f),
                        initialOffsetY = { it / 2 }
                    ),
                    exit = fadeOut(tween(220)) + slideOutVertically(
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 190f),
                        targetOffsetY = { it / 2 }
                    ),
                    modifier = Modifier
                        .zIndex(2f)
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = sidePaddingDp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(lyricToolbarHeightDp)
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
                            },
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AmllLyricsToggleButton(
                            isLyricsPage = true,
                            hasTrack = track != null,
                            onClick = onToggleLyrics
                        )
                        AmllPlaybackModeButton(
                            hasTrack = track != null,
                            playbackMode = state.playbackMode,
                            onClick = onToggleMode
                        )
                        AmllQueueButton(onClick = onQueue)
                    }
                }
            }

            // 5. 顶部居中收起手势小白条
            AmllGrabberBar(
                onClose = onClose,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd,
                modifier = Modifier
                    .zIndex(3f)
                    .align(Alignment.TopCenter)
            )

            // 6. 常驻共享封面层（大封面 <-> 96dp 小封面弹性插值；阴影独立绘制，避免 HWUI Outline 与裁剪边缘产生 3px 亮缝）
            val layoutCoverSizeDp = with(density) { bigCoverMaxSizePx.roundToInt().coerceAtLeast(1).toDp() }
            val verticalShadowPaint = remember { AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG) }
            val verticalShadowBaseAlpha = if (playing) 0.28f else 0.22f
            val verticalShadowBaseOffsetYPx = with(density) { (if (playing) 12.dp else 8.dp).toPx() }
            val verticalShadowBlurCache = remember { floatArrayOf(-1f) }
            Box(
                modifier = Modifier
                    .zIndex(2f)
                    .playerArtworkMotion(liveArtworkFrame)
                    .size(layoutCoverSizeDp)
                    .testTag("player_media")
                    .amllSoftCoverShadow(
                        paint = verticalShadowPaint,
                        lastBlurPx = verticalShadowBlurCache,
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
                            (verticalShadowBaseOffsetYPx * ratio) / scale
                        },
                        alpha = {
                            val frame = liveArtworkFrame()
                            val ratio = (frame.shadowElevation / normalShadowPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
                            verticalShadowBaseAlpha * ratio * artworkAlpha.value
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
                        enabled = track != null,
                        onClick = {
                            onUserActivity()
                            onToggleLyrics()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                AmllCoverArtwork(track = track, sharedArtwork = sharedArtwork)
            }
        }
    }
}

@Composable
private fun AmllCoverArtwork(
    track: Track?,
    sharedArtwork: Pair<String, androidx.compose.ui.graphics.painter.Painter>?
) {
    if (track != null && !track.coverUrl.isNullOrBlank()) {
        AnimatedContent(
            targetState = track.coverUrl,
            transitionSpec = {
                (fadeIn(tween(340)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)))
                    .togetherWith(fadeOut(tween(280)))
            },
            label = "amllCoverTransition",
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
                    shape = RoundedCornerShape(16.dp)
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

@Composable
private fun AmllMusicInfoRow(
    track: Track?,
    isStarred: Boolean,
    isExplicit: Boolean,
    titleFontSizeSp: Float,
    artistFontSizeSp: Float,
    onTitleClick: () -> Unit,
    onToggleStar: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = track != null,
                    onClick = onTitleClick
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = titleFontSizeSp.sp,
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
                text = track?.artists?.joinToString(" / ") { it.name }
                    ?.ifBlank { "未知艺术家" }
                    ?: "从音乐库中挑选喜欢的音乐",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = artistFontSizeSp.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = if (isStarred) "取消喜欢" else "喜欢" }
                    .bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onToggleStar
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicHeartIcon(isLiked = isStarred, size = 24.dp)
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .semantics { contentDescription = "更多操作" }
                    .bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onMore
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicMoreIcon(size = 24.dp)
            }
        }
    }
}

@Composable
private fun AmllGrabberBar(
    onClose: () -> Unit,
    onGrabberDragStart: (() -> Unit)?,
    onGrabberDragDelta: ((Float) -> Unit)?,
    onGrabberDragEnd: ((Float) -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .testTag("player_close")
            .size(width = 124.dp, height = 34.dp)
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
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(width = 44.dp, height = 4.5.dp)
                .background(Color.White.copy(alpha = 0.42f), RoundedCornerShape(2.25.dp))
        )
    }
}

@Composable
private fun AmllLyricsToggleButton(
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
private fun AmllPlaybackModeButton(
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
private fun AmllQueueButton(onClick: () -> Unit) {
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

/**
 * 柔和封面投影（参照 AMLL `Cover/index.module.css`）：
 * 使用独立 `BlurMaskFilter` 圆角矩形阴影代替 HWUI `shadowElevation`，
 * 避免大圆角封面对 `Outline` 裁切时在底边产生未投影的细亮缝。
 */
private fun Modifier.amllSoftCoverShadow(
    paint: AndroidPaint,
    lastBlurPx: FloatArray,
    cornerRadiusPx: (widthPx: Float) -> Float,
    blurRadiusPx: (widthPx: Float) -> Float,
    offsetYPx: (widthPx: Float) -> Float,
    alpha: () -> Float
): Modifier = drawBehind {
    val blur = blurRadiusPx(size.width)
    val a = alpha().coerceIn(0f, 1f)
    if (blur <= 0.5f || a <= 0.001f) return@drawBehind
    val corner = cornerRadiusPx(size.width).coerceAtLeast(0f)
    val dy = offsetYPx(size.width)
    paint.color = android.graphics.Color.argb((a * 255f).roundToInt(), 0, 0, 0)
    if (kotlin.math.abs(lastBlurPx[0] - blur) > 0.5f) {
        paint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        lastBlurPx[0] = blur
    }
    drawIntoCanvas { canvas ->
        canvas.nativeCanvas.drawRoundRect(
            0f,
            dy,
            size.width,
            size.height + dy,
            corner,
            corner,
            paint
        )
    }
}
