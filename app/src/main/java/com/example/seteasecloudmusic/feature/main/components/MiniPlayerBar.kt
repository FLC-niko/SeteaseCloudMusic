package com.example.seteasecloudmusic.feature.main.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.core.player.PlaybackState
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.ui.components.GlassDefaults
import com.example.seteasecloudmusic.core.ui.components.interactiveGlassHighlight
import com.example.seteasecloudmusic.core.ui.components.liquidGlass
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.RoundedRectangle
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.feature.player.presentation.LocalPlayerArtwork
import com.example.seteasecloudmusic.feature.player.presentation.playerMiniContentAlpha
import com.example.seteasecloudmusic.feature.player.presentation.normalizeHighResCoverUrl
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.FilterQuality
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import com.example.seteasecloudmusic.feature.main.lerpDp

/** 非 State 的迷你条坐标引用：形变动画期间更新坐标不触发 AppNavigation 根组件重组，仅在打开全屏播放页时读取。 */
internal class MiniPlayerBoundsHolder(
    var container: Rect? = null,
    var artwork: Rect? = null
)

private data class MiniPlayerDisplayState(
    val currentTrack: Track?,
    val status: PlayerStatus,
    val canSwitch: Boolean
)

/** 底部悬浮液态玻璃迷你播放条：支持左右滑动切歌、点击展开全屏播放页及紧凑态收缩动画。 */
@Composable
internal fun SearchMiniPlayerBar(
    backdrop: Backdrop,
    cornerRadius: Dp,
    playbackStateFlow: StateFlow<PlaybackState>,
    contentProgress: State<Float> = remember { mutableFloatStateOf(0f) },
    playerTransitionProgress: State<Float> = remember { mutableFloatStateOf(0f) },
    enabled: Boolean = true,
    onPlayPauseClick: () -> Unit,
    onPlaylistClick: () -> Unit,
    onNextClick: () -> Unit,
    onPreviousClick: () -> Unit,
    onBarClick: (String?) -> Unit,
    onContainerBoundsChanged: (Rect) -> Unit = {},
    onArtworkBoundsChanged: (Rect) -> Unit,
    hideArtwork: Boolean,
    artworkBaseSize: Dp = 34.dp,
    horizontalContentPadding: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    // 仅订阅曲目、播放状态与切歌能力，屏蔽每 500ms 一次的 currentPositionMs 推送，
    // 避免整个液态玻璃迷你播放条在播放期间持续重组。
    val displayState by remember(playbackStateFlow) {
        playbackStateFlow
            .map { state ->
                MiniPlayerDisplayState(
                    currentTrack = state.currentTrack,
                    status = state.status,
                    canSwitch = state.currentTrack != null && state.queueTracks.size > 1
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = playbackStateFlow.value.let { state ->
            MiniPlayerDisplayState(
                currentTrack = state.currentTrack,
                status = state.status,
                canSwitch = state.currentTrack != null && state.queueTracks.size > 1
            )
        }
    )
    val currentTrack = displayState.currentTrack
    val hasTrack = currentTrack != null
    val isPlaying = displayState.status == PlayerStatus.PLAYING
    val isBuffering = displayState.status == PlayerStatus.BUFFERING

    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current

    // 当前展示的曲目信息（滑动切歌动画期间保持旧歌曲滑出，新歌曲就绪后滑入）
    var displayedTrack by remember { mutableStateOf(currentTrack) }
    var isTransitioning by remember { mutableStateOf(false) }
    var transitionJob by remember { mutableStateOf<Job?>(null) }

    // 左右滑动手势状态：实时位移与动画控制器
    var isDragging by remember { mutableStateOf(false) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    val animOffsetX = remember { Animatable(0f) }
    val animAlpha = remember { Animatable(1f) }

    // 是否允许切歌（有曲目且待播列表大于 1 首）
    val canSwitch = displayState.canSwitch

    // 外部切歌或播放列表切换时，自动同步 displayedTrack
    LaunchedEffect(currentTrack?.id) {
        val newTrack = currentTrack
        if (!isTransitioning && !isDragging && displayedTrack?.id != newTrack?.id) {
            if (displayedTrack == null || newTrack == null) {
                displayedTrack = newTrack
                animOffsetX.snapTo(0f)
                animAlpha.snapTo(1f)
            } else {
                animAlpha.animateTo(0f, tween(durationMillis = 80))
                displayedTrack = newTrack
                animAlpha.animateTo(1f, tween(durationMillis = 120))
            }
        }
    }

    val currentArtworkUrl = displayedTrack?.coverUrl
        ?: displayedTrack?.album?.coverUrl
    val title = displayedTrack?.title ?: "未在播放"

    val swipeThreshold = with(density) { 36.dp.toPx() } // 左右滑动触发切歌的距离阈值
    val exitDistance = with(density) { 220.dp.toPx() } // 旧歌曲滑出与新歌曲滑入的水平位移距离

    val handleDragRelease: (Float) -> Unit = { finalDrag ->
        transitionJob?.cancel()
        transitionJob = coroutineScope.launch {
            val isNext = finalDrag < -swipeThreshold
            val isPrev = finalDrag > swipeThreshold

            if (canSwitch && (isNext || isPrev)) {
                isTransitioning = true
                val targetExit = if (isNext) -exitDistance else exitDistance
                val targetEnter = if (isNext) exitDistance else -exitDistance

                // 1. 同步当前拖拽起始点到动画控制器
                animOffsetX.snapTo(finalDrag)
                val releaseAlpha = (1f - (abs(finalDrag) / exitDistance) * 0.35f).coerceIn(0.65f, 1f)
                animAlpha.snapTo(releaseAlpha)

                // 2. 仅在 animOffsetX 与 animAlpha 对齐 finalDrag 后再解除 isDragging 并清零 dragOffsetX，保证衔接帧连续无闪烁
                isDragging = false
                dragOffsetX = 0f

                // 3. 旧歌曲（封面+歌名）朝滑动方向加速滑出并淡出
                val exitMove = launch {
                    animOffsetX.animateTo(
                        targetValue = targetExit,
                        animationSpec = tween(durationMillis = 140, easing = FastOutLinearInEasing)
                    )
                }
                val exitFade = launch {
                    animAlpha.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 120, easing = LinearEasing)
                    )
                }
                joinAll(exitMove, exitFade)

                val oldTrackId = displayedTrack?.id

                // 4. 瞬移至对侧入口等待切歌，此时 alpha 保持为 0f 保持不可见
                animOffsetX.snapTo(targetEnter)
                animAlpha.snapTo(0f)

                // 5. 触发切歌
                if (isNext) {
                    onNextClick()
                } else {
                    onPreviousClick()
                }

                // 6. 等待新曲目状态推送的超时上限（600ms），超时后走原地渐入兜底
                val newTrack = withTimeoutOrNull(600) {
                    playbackStateFlow
                        .map { it.currentTrack }
                        .filter { it != null && it.id != oldTrackId }
                        .first()
                }

                if (newTrack != null) {
                    // 在透明状态下切换曲目后再滑入
                    displayedTrack = newTrack

                    // 7. 新曲目从对侧弹簧滑入并淡入复位（阻尼比 0.82f，刚度 450f）
                    val enterMove = launch {
                        animOffsetX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.82f,
                                stiffness = 450f
                            )
                        )
                    }
                    val enterFade = launch {
                        animAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing)
                        )
                    }
                    joinAll(enterMove, enterFade)
                } else {
                    // 超时兜底：在原位渐入当前曲目，避免旧曲目再次在对侧滑入
                    displayedTrack = playbackStateFlow.value.currentTrack
                    animOffsetX.snapTo(0f)
                    animAlpha.animateTo(1f, tween(durationMillis = 150))
                }

                isTransitioning = false
            } else {
                // 未达阈值或单曲队列，弹簧回弹复位
                animOffsetX.snapTo(finalDrag)
                val releaseAlpha = (1f - (abs(finalDrag) / exitDistance) * 0.35f).coerceIn(0.65f, 1f)
                animAlpha.snapTo(releaseAlpha)
                isDragging = false
                dragOffsetX = 0f

                val reboundMove = launch {
                    animOffsetX.animateTo(
                        targetValue = 0f,
                        // 未达切歌阈值时的回弹弹簧参数
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                val reboundFade = launch {
                    animAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                    )
                }
                joinAll(reboundMove, reboundFade)
            }
        }
    }

    val isDark = AppTheme.isDark
    val colors = AppTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth().testTag("bottom_mini_player_surface")
            .onGloballyPositioned { coordinates ->
                onContainerBoundsChanged(coordinates.boundsInRoot())
            }
            .liquidGlass(
                backdrop = backdrop,
                cornerRadius = cornerRadius,
                surfaceAlpha = GlassDefaults.SurfaceAlphaBright,
                isDarkSurface = isDark,
                enableNoiseDither = true
            )
            .interactiveGlassHighlight(
                shape = RoundedRectangle(cornerRadius),
                enabled = hasTrack && !isTransitioning && enabled,
                isDarkSurface = isDark
            )
            // 使用无 indication 的点击，避免按压叠加默认灰色水波纹
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = hasTrack && !isTransitioning && enabled
            ) {
                onBarClick(currentArtworkUrl)
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = playerMiniContentAlpha(playerTransitionProgress.value)
                }
                .padding(end = horizontalContentPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧可滑动区域：封面与歌名同时随手势平移
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clipToBounds()
                    .padding(start = horizontalContentPadding)
                    .pointerInput(hasTrack, canSwitch, enabled) {
                        if (!hasTrack || !enabled) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            // 立即消费 Down 事件，拦截底层列表按压与水波纹透传
                            down.consume()
                            var totalDragX = 0f
                            var isDrag = false
                            var gestureEnded = false
                            val touchSlop = viewConfiguration.touchSlop
                            val pointerId = down.id

                            // 手势启动时清零 dragOffsetX，避免残留上次拖拽位移
                            dragOffsetX = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId }
                                if (change == null) break

                                if (!change.pressed) {
                                    change.consume()
                                    gestureEnded = true
                                    if (isDrag) {
                                        val releaseDrag = totalDragX
                                        handleDragRelease(releaseDrag)
                                    } else {
                                        isDragging = false
                                        dragOffsetX = 0f
                                        onBarClick(currentArtworkUrl)
                                    }
                                    break
                                }

                                val deltaX = change.position.x - down.position.x
                                val deltaY = change.position.y - down.position.y

                                if (!isDrag) {
                                    if (abs(deltaX) > touchSlop && abs(deltaX) > abs(deltaY)) {
                                        isDrag = true
                                        transitionJob?.cancel()
                                        transitionJob = null
                                        isTransitioning = false
                                        // 首次进入拖拽态时同步写入 dragOffsetX 后再置位 isDragging，避免首帧位移跳变
                                        val effectiveDeltaX = if (canSwitch) deltaX else deltaX * 0.25f // 无法切歌时阻尼系数 0.25f
                                        totalDragX = effectiveDeltaX
                                        dragOffsetX = totalDragX
                                        isDragging = true
                                        change.consume()
                                    } else if (abs(deltaY) > touchSlop) {
                                        break
                                    }
                                } else {
                                    val effectiveDeltaX = if (canSwitch) deltaX else deltaX * 0.25f
                                    totalDragX = effectiveDeltaX
                                    dragOffsetX = totalDragX
                                    change.consume()
                                }
                            }

                            if (!gestureEnded && isDrag) {
                                handleDragRelease(totalDragX)
                            }
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffsetX else animOffsetX.value
                            alpha = if (isDragging) {
                                (1f - (abs(dragOffsetX) / exitDistance) * 0.35f).coerceIn(0.65f, 1f)
                            } else {
                                animAlpha.value
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniPlayerArtwork(
                        imageUrl = currentArtworkUrl,
                        modifier = Modifier
                            .layout { measurable, _ ->
                                // 紧凑态收缩期间封面尺寸从 artworkBaseSize 缩至 30.dp
                                val sizePx = lerpDp(artworkBaseSize, 30.dp, contentProgress.value)
                                    .roundToPx()
                                    .coerceAtLeast(1)
                                val placeable = measurable.measure(Constraints.fixed(sizePx, sizePx))
                                layout(sizePx, sizePx) { placeable.place(0, 0) }
                            }
                            .graphicsLayer { alpha = if (hideArtwork) 0f else 1f },
                        onBoundsChanged = { bounds ->
                            if (!isDragging && !isTransitioning) {
                                onArtworkBoundsChanged(bounds)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val artistText = displayedTrack?.artists?.joinToString(", ") { it.name }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            color = colors.textPrimary,
                            style = MiuixTheme.textStyles.body2.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                lineHeight = 17.sp,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!artistText.isNullOrEmpty()) {
                            Text(
                                text = artistText,
                                color = colors.textSecondary,
                                style = MiuixTheme.textStyles.footnote2.copy(fontSize = 10.5.sp, lineHeight = 14.sp,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 播放列表图标（在展开状态展示，紧凑状态随 contentProgress 在布局/绘制阶段缩小并淡出，避免外层 SearchMiniPlayerBar 重组）
            Box(
                modifier = Modifier
                    .layout { measurable, _ ->
                        val visibility = (1f - contentProgress.value).coerceIn(0f, 1f)
                        val iconBoxSizePx = 28.dp.roundToPx() // 右侧操作按钮槽位尺寸
                        val boxWidthPx = if (visibility > 0.001f) (28.dp * visibility).roundToPx() else 0
                        val placeable = measurable.measure(Constraints.fixed(boxWidthPx, iconBoxSizePx))
                        layout(boxWidthPx, iconBoxSizePx) {
                            if (visibility > 0.001f) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                    }
                    .drawWithContent {
                        if ((1f - contentProgress.value) > 0.001f) {
                            drawContent()
                        }
                    }
                    .graphicsLayer {
                        val visibility = (1f - contentProgress.value).coerceIn(0f, 1f)
                        alpha = visibility
                        scaleX = 0.8f + 0.2f * visibility
                        scaleY = 0.8f + 0.2f * visibility
                        clip = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .requiredSize(28.dp)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = enabled
                        ) {
                            if ((1f - contentProgress.value) > 0.001f) {
                                onPlaylistClick()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_mini_playlist),
                        contentDescription = "播放列表",
                        tint = if (hasTrack) colors.iconPrimary else colors.textTertiary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(
                modifier = Modifier.layout { _, _ ->
                    val p = contentProgress.value.coerceIn(0f, 1f)
                    val visibility = (1f - p).coerceIn(0f, 1f)
                    val spacePx = if (visibility > 0.001f) {
                        lerpDp(8.dp, 0.dp, p).roundToPx()
                    } else {
                        2.dp.roundToPx()
                    }
                    layout(spacePx, 0) {}
                }
            )

            // 播放暂停按钮：外圈包裹播放进度圆环
            MiniPlayerProgressPlayButton(
                playbackStateFlow = playbackStateFlow,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                hasTrack = hasTrack && enabled,
                isProgressActive = hasTrack && enabled,
                onClick = onPlayPauseClick
            )
        }
    }
}

/**
 * 迷你播放条右侧的播放/暂停按钮：
 * 外层包裹播放进度指示圆环，在独立的 graphicsLayer Canvas 绘制阶段读取进度，
 * 避免连带外层 SearchMiniPlayerBar 及 liquidGlass(backdrop) 逐帧重组与重录。
 */
@Composable
private fun MiniPlayerProgressPlayButton(
    playbackStateFlow: StateFlow<PlaybackState>,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    hasTrack: Boolean,
    isProgressActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = AppTheme.isDark
    val colors = AppTheme.colors
    val ringColor = if (hasTrack) colors.iconPrimary else colors.textTertiary
    val trackColor = if (isDark) {
        if (hasTrack) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
    } else {
        if (hasTrack) Color(0x1F000000) else Color(0x0F000000)
    }
    val strokeWidth = 1.6.dp // 外圈进度条线宽

    val targetProgress by remember(playbackStateFlow, isProgressActive) {
        if (!isProgressActive) {
            flowOf(0f)
        } else {
            playbackStateFlow
                .map { state ->
                    if (state.durationMs > 0) {
                        (state.currentPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                }
                .distinctUntilChanged()
        }
    }.collectAsStateWithLifecycle(
        initialValue = if (isProgressActive) {
            playbackStateFlow.value.let { state ->
                if (state.durationMs > 0) {
                    (state.currentPositionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
            }
        } else 0f
    )
    // 28dp 圆环正常播放每 500ms 仅推进约 0.5px：常规推进直接 snapTo，
    // 仅在切歌或拖动跳变（差值 > 2.5%）时启用弹簧过渡，减少静止播放期间 RenderThread 空耗
    val progressAnim = remember { Animatable(targetProgress) }
    LaunchedEffect(targetProgress, isPlaying) {
        val delta = abs(targetProgress - progressAnim.value)
        if (isPlaying && targetProgress > 0f && delta <= 0.025f) {
            progressAnim.snapTo(targetProgress)
        } else {
            progressAnim.animateTo(
                targetValue = targetProgress,
                animationSpec = spring(stiffness = 500f)
            )
        }
    }

    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = hasTrack,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                // 独立 28dp RenderNode：圆环更新只重绘此小图层，不脏化外层液态玻璃 Backdrop
                .graphicsLayer {}
        ) {
            val progress = progressAnim.value
            val strokePx = strokeWidth.toPx()
            val radius = (size.minDimension - strokePx) / 2f
            val centerOffset = Offset(size.width / 2f, size.height / 2f)

            // 1. 底层浅色完整圆环轨道
            drawCircle(
                color = trackColor,
                radius = radius,
                center = centerOffset,
                style = Stroke(width = strokePx)
            )

            // 2. 顶层根据播放进度推进的圆弧（从顶部 12 点钟方向顺时针旋转，末端带圆角）
            if (progress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = progress * 360f,
                    useCenter = false,
                    topLeft = Offset(centerOffset.x - radius, centerOffset.y - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        // 3. 居中播放/暂停/缓冲图标
        if (isBuffering) {
            AppLoadingIndicator(
                modifier = Modifier.size(14.dp),
                color = ringColor,
                strokeWidth = 1.8.dp,
                size = 14.dp
            )
        } else {
            Icon(
                painter = painterResource(
                    id = if (isPlaying) R.drawable.ic_mini_pause else R.drawable.ic_mini_play
                ),
                contentDescription = if (isPlaying) "暂停" else "播放",
                tint = ringColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MiniPlayerArtwork(
    imageUrl: String?,
    onBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedRectangle(7.dp)
    val sharedArtwork = LocalPlayerArtwork.current
    val isDark = AppTheme.isDark
    val colors = AppTheme.colors

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                onBoundsChanged(coordinates.boundsInRoot())
            }
            .clip(shape)
            .background(colors.placeholder),
        contentAlignment = Alignment.Center
    ) {
        if (!imageUrl.isNullOrBlank()) {
            val normalizedUrl = remember(imageUrl) { normalizeHighResCoverUrl(imageUrl) }
            val painter = sharedArtwork?.takeIf { it.first == normalizedUrl }?.second
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = "当前歌曲封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // 迷你条显示尺寸为 30~34dp：未打开全屏播放页时拉取 128px 缩略图并限制 256px 解码上限，降低内存与解码开销
                val context = LocalContext.current
                val thumbRequest = remember(imageUrl) {
                    ImageRequest.Builder(context)
                        .data(imageUrl.toCoverThumbnailUrl(128) ?: imageUrl)
                        .size(256)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = thumbRequest,
                    contentDescription = "当前歌曲封面",
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.Low,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_mini_play),
                contentDescription = null,
                tint = if (isDark) Color.White.copy(alpha = 0.65f) else Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
