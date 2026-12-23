package com.example.seteasecloudmusic.feature.player.presentation

import com.example.seteasecloudmusic.core.ui.components.AppleMusicAirPlayIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicLyricsToggleIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicPlaybackModeIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicQueueIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicVolumeHighIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicVolumeLowIcon
import com.example.seteasecloudmusic.core.ui.components.drawRoundedFilledPath

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOutQuad
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.seteasecloudmusic.core.player.PlaybackMode
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

/**
 * 计算滑条拖过左右端点（`< 0f` 或 `> 1f`）时的阻尼橡皮筋越界位移（dp），
 * 参照 AMLL `BouncingSlider` 使用 `tanh(overdrag * 2) * maxBounceDp` 实现自然渐进阻力。
 */
internal fun computeSliderBounceOffsetDp(
    relativePosition: Float,
    maxBounceDp: Float = 10f
): Float = when {
    relativePosition < 0f -> (tanh(relativePosition.toDouble() * 2.0) * maxBounceDp).toFloat()
    relativePosition > 1f -> (tanh((relativePosition - 1f).toDouble() * 2.0) * maxBounceDp).toFloat()
    else -> 0f
}

/**
 * 播放页底部主控制区：
 * 1. 圆角胶囊进度条（支持按压膨胀、左右时间标签与居中音质切换入口）
 * 2. 核心播放控制三键（切歌跑马动效与播放/暂停弹性切换）
 * 3. 系统媒体音量胶囊滑条（实时同步硬件音量键）
 * 4. 底部功能栏（歌词开关、播放模式切换、待播列表）
 */
@Composable
fun AppleMusicPlaybackControls(
    currentPositionMs: Int,
    durationMs: Int,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    isLyricsPage: Boolean = false,
    hasTrack: Boolean = true,
    currentAudioQuality: OnlineAudioQuality = OnlineAudioQuality.STANDARD,
    isLocalTrack: Boolean = false,
    playbackMode: PlaybackMode = PlaybackMode.SEQUENTIAL,
    onAudioQualityClick: () -> Unit = {},
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Int) -> Unit,
    onToggleLyrics: () -> Unit = {},
    onTogglePlaybackMode: () -> Unit = {},
    onQueueClick: () -> Unit = {},
    onQualityBadgeBoundsChanged: ((Rect) -> Unit)? = null,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 28.dp,
    trackKey: Any? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            // 控制区左右安全边距
            .padding(horizontal = horizontalPadding)
    ) {
        AppleMusicProgressSlider(
            currentPositionMs = currentPositionMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            hasTrack = hasTrack,
            currentAudioQuality = currentAudioQuality,
            isLocalTrack = isLocalTrack,
            onAudioQualityClick = onAudioQualityClick,
            onSeekTo = onSeekTo,
            onQualityBadgeBoundsChanged = onQualityBadgeBoundsChanged,
            trackKey = trackKey
        )

        Spacer(modifier = Modifier.height(18.dp))

        AppleMusicMainTransportButtons(
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            hasTrack = hasTrack,
            onPlayPause = onPlayPause,
            onNext = onNext,
            onPrevious = onPrevious
        )

        Spacer(modifier = Modifier.height(22.dp))

        AppleMusicVolumeSlider()

        Spacer(modifier = Modifier.height(16.dp))

        AppleMusicBottomToolbar(
            isLyricsPage = isLyricsPage,
            hasTrack = hasTrack,
            playbackMode = playbackMode,
            onToggleLyrics = onToggleLyrics,
            onTogglePlaybackMode = onTogglePlaybackMode,
            onQueueClick = onQueueClick
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
fun AppleMusicProgressSlider(
    currentPositionMs: Int,
    durationMs: Int,
    isPlaying: Boolean,
    hasTrack: Boolean,
    currentAudioQuality: OnlineAudioQuality,
    isLocalTrack: Boolean,
    onAudioQualityClick: () -> Unit,
    onSeekTo: (Int) -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    onQualityBadgeBoundsChanged: ((Rect) -> Unit)? = null,
    trackKey: Any? = null
) {
    val haptics = LocalHapticFeedback.current
    val onSeekUpdated by rememberUpdatedState(onSeekTo)

    val smoothPositionState = rememberSmoothPlaybackTimeState(
        positionMs = currentPositionMs,
        durationMs = durationMs,
        isPlaying = isPlaying
    )

    var isPressed by remember { mutableStateOf(false) }
    val dragFractionState = remember { mutableFloatStateOf(0f) }
    var bounceTargetDp by remember { mutableFloatStateOf(0f) }
    var pendingSeekMs by remember(durationMs, trackKey) { mutableStateOf<Int?>(null) }

    // 换歌淡出重置状态（对齐 AMLL BouncingSlider resetKey）：先淡出旧已播进度，再在不可见态归零并淡入
    val fillResetAlpha = remember { Animatable(1f) }
    var lastSeenTrackKey by remember { mutableStateOf(trackKey) }
    var frozenFadeFraction by remember { mutableStateOf<Float?>(null) }
    val lastRenderedFraction = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(trackKey) {
        val previous = lastSeenTrackKey
        lastSeenTrackKey = trackKey
        if (previous != null && trackKey != null && previous != trackKey) {
            frozenFadeFraction = lastRenderedFraction.floatValue
            try {
                fillResetAlpha.animateTo(0f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                frozenFadeFraction = null
                delay(40)
                fillResetAlpha.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            } finally {
                frozenFadeFraction = null
                if (fillResetAlpha.value < 0.99f) {
                    fillResetAlpha.snapTo(1f)
                }
            }
        }
    }

    LaunchedEffect(isPressed) {
        if (isPressed && (frozenFadeFraction != null || fillResetAlpha.value < 1f)) {
            frozenFadeFraction = null
            fillResetAlpha.snapTo(1f)
        }
    }

    LaunchedEffect(pendingSeekMs) {
        if (pendingSeekMs != null) {
            // Seek 后锁定显示目标时间（ms），等待底层位置同步避免进度条回弹闪烁
            delay(850)
            pendingSeekMs = null
        }
    }

    val validDuration = hasTrack && durationMs > 0
    val activePressed = validDuration && isPressed

    // 进度条按压状态弹性参数：按下时横向/纵向放大、轨道加粗（7dp -> 12dp）并提高不透明度
    val scaleState = animateFloatAsState(
        targetValue = if (activePressed) 1.035f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 210f),
        label = "progressScale"
    )
    val bounceOffsetDpState = animateFloatAsState(
        targetValue = bounceTargetDp,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 340f),
        label = "progressBounceX"
    )
    val thicknessState = animateDpAsState(
        targetValue = if (activePressed) 12.dp else 7.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 210f),
        label = "progressThickness"
    )
    val trackAlphaState = animateFloatAsState(
        targetValue = if (activePressed) 0.85f else 0.62f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 220f),
        label = "trackAlpha"
    )
    val timeAlphaState = animateFloatAsState(
        targetValue = if (activePressed) 0.72f else 0.46f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 220f),
        label = "timeAlpha"
    )
    val trackOutlinePath = remember { Path() }
    val bufferingSheenProgress = if (isBuffering && hasTrack) {
        val sheenTransition = rememberInfiniteTransition(label = "progressBufferingSheen")
        sheenTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bufferingSheenOffset"
        )
    } else {
        null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // 触控热区高度（大于 14dp 绘制区，提升横向拖拽命中率）
                .height(22.dp)
                .pointerInput(validDuration, durationMs) {
                    if (!validDuration) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        isPressed = true
                        pendingSeekMs = null
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        val downRel = down.position.x / width
                        dragFractionState.floatValue = downRel.coerceIn(0f, 1f)
                        bounceTargetDp = computeSliderBounceOffsetDp(downRel)
                        var edgeHitState = when {
                            downRel < 0f -> -1
                            downRel > 1f -> 1
                            else -> 0
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var committed = true
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val current = event.changes.firstOrNull() ?: break
                                current.consume()
                                val relPos = current.position.x / width
                                dragFractionState.floatValue = relPos.coerceIn(0f, 1f)
                                bounceTargetDp = computeSliderBounceOffsetDp(relPos)
                                val nextEdge = when {
                                    relPos < 0f -> -1
                                    relPos > 1f -> 1
                                    else -> 0
                                }
                                if (nextEdge != 0 && nextEdge != edgeHitState) {
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                }
                                edgeHitState = nextEdge
                            } while (event.changes.any { it.pressed })
                        } catch (_: Exception) {
                            committed = false
                        } finally {
                            if (committed && validDuration) {
                                val target = (dragFractionState.floatValue * durationMs).roundToInt().coerceIn(0, durationMs)
                                pendingSeekMs = target
                                onSeekUpdated(target)
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            bounceTargetDp = 0f
                            isPressed = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .graphicsLayer {
                        val s = scaleState.value
                        val bounceDp = bounceOffsetDpState.value
                        val bounceStretch = (abs(bounceDp) / 10f).coerceIn(0f, 1f) * 0.018f
                        translationX = bounceDp.dp.toPx()
                        scaleX = s + bounceStretch
                        scaleY = s
                        alpha = trackAlphaState.value
                    }
            ) {
                val smoothPos = smoothPositionState.floatValue
                // 若底层上报与 Seek 目标差值超过 900ms，优先展示 Seek 目标防止闪烁
                val liveMs = pendingSeekMs?.takeIf { abs(smoothPos - it) > 900f }?.toFloat() ?: smoothPos
                val liveFraction = if (activePressed) {
                    dragFractionState.floatValue
                } else if (validDuration) {
                    (liveMs / durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val displayFraction = frozenFadeFraction ?: liveFraction
                lastRenderedFraction.floatValue = liveFraction

                val trackH = thicknessState.value.toPx().coerceIn(0f, size.height)
                val top = (size.height - trackH) * 0.5f
                trackOutlinePath.reset()
                trackOutlinePath.addRoundRect(
                    RoundRect(
                        rect = Rect(0f, top, size.width, top + trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    )
                )
                clipPath(trackOutlinePath) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.34f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH)
                    )
                    val activeW = size.width * displayFraction.coerceIn(0f, 1f)
                    val fillAlpha = fillResetAlpha.value.coerceIn(0f, 1f)
                    if (activeW > 0f && fillAlpha > 0.001f) {
                        drawRect(
                            color = Color.White.copy(alpha = fillAlpha),
                            topLeft = Offset(0f, top),
                            size = Size(activeW, trackH)
                        )
                    }
                    // 缓冲态斜向流光高光（对齐 AMLL BouncingSlider bufferingSheen: 1.25s linear infinite）
                    val sheenProgress = bufferingSheenProgress?.value
                    if (sheenProgress != null) {
                        val sheenWidth = size.width * 0.36f
                        val sheenStartX = -sheenWidth + sheenProgress * (size.width + sheenWidth * 2f)
                        drawRect(
                            brush = Brush.linearGradient(
                                0f to Color.Transparent,
                                0.5f to Color.White.copy(alpha = 0.34f),
                                1f to Color.Transparent,
                                start = Offset(sheenStartX, top),
                                end = Offset(sheenStartX + sheenWidth, top + trackH * 0.85f)
                            ),
                            topLeft = Offset(0f, top),
                            size = Size(size.width, trackH)
                        )
                    }
                }
            }
        }

        // 左已播时间 · 居中音质切换入口 · 右剩余时间 (-3:48)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 22.dp)
                .padding(horizontal = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicProgressTimeRow(
                smoothPositionState = smoothPositionState,
                dragFractionState = dragFractionState,
                pendingSeekMs = pendingSeekMs,
                durationMs = durationMs,
                hasTrack = hasTrack,
                validDuration = validDuration,
                activePressed = activePressed,
                scaleState = scaleState,
                timeAlphaState = timeAlphaState
            )

            if (hasTrack) {
                val badgeTint = Color.White.copy(alpha = 0.72f)
                val badgeLabel = if (isLocalTrack) "本地" else currentAudioQuality.playerBadgeText
                Box(
                    modifier = Modifier
                        .then(
                            if (onQualityBadgeBoundsChanged != null) {
                                Modifier.onGloballyPositioned { coords ->
                                    if (coords.isAttached) {
                                        onQualityBadgeBoundsChanged(coords.boundsInRoot())
                                    }
                                }
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = !isLocalTrack,
                            onClick = onAudioQualityClick
                        )
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        color = badgeTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * 进度条下方左右时间标签独立封装，按“整秒”派发重组（1Hz），
 * 避免 60/120/144Hz 的进度动画驱动两个 Text 逐帧重组。
 */
@Composable
private fun AppleMusicProgressTimeRow(
    smoothPositionState: FloatState,
    dragFractionState: FloatState,
    pendingSeekMs: Int?,
    durationMs: Int,
    hasTrack: Boolean,
    validDuration: Boolean,
    activePressed: Boolean,
    scaleState: State<Float>,
    timeAlphaState: State<Float>
) {
    val displaySecond by remember(
        smoothPositionState,
        dragFractionState,
        pendingSeekMs,
        durationMs,
        activePressed
    ) {
        derivedStateOf {
            val ms = if (activePressed) {
                (dragFractionState.floatValue * durationMs).roundToInt().coerceIn(0, durationMs)
            } else {
                val smooth = smoothPositionState.floatValue
                val live = pendingSeekMs?.takeIf { abs(smooth - it) > 900f } ?: smooth.roundToInt()
                live.coerceAtLeast(0)
            }
            ms / 1000
        }
    }
    val displayMs = displaySecond * 1000

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val s = scaleState.value
                scaleX = s
                scaleY = s
                alpha = timeAlphaState.value
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (hasTrack) formatAppleMusicTime(displayMs) else "0:00",
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )

        Text(
            text = if (validDuration) {
                val remaining = (durationMs - displayMs).coerceAtLeast(0)
                "-${formatAppleMusicTime(remaining)}"
            } else "-0:00",
            color = Color.White,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            maxLines = 1
        )
    }
}

@Composable
fun AppleMusicMainTransportButtons(
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    hasTrack: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    rowHeight: Dp = 68.dp
) {
    var previousClickCount by remember { mutableIntStateOf(0) }
    var nextClickCount by remember { mutableIntStateOf(0) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 上一首按钮（62dp 圆形点击热区，42dp 图标）
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "上一首" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
                    onClick = {
                        previousClickCount++
                        onPrevious()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicSkipIcon(
                forward = false,
                clickCount = previousClickCount,
                size = 42.dp,
                tint = if (hasTrack) Color.White else Color.White.copy(alpha = 0.35f)
            )
        }

        // 播放/暂停主按钮（72dp 圆形点击热区，48dp 图标）
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .semantics {
                    contentDescription = when {
                        isBuffering -> "缓冲中"
                        isPlaying -> "暂停"
                        else -> "播放"
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack && !isBuffering,
                    onClick = onPlayPause
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                AppLoadingIndicator(
                    color = if (hasTrack) Color.White else Color.White.copy(alpha = 0.35f),
                    strokeWidth = 3.dp,
                    size = 32.dp
                )
            } else {
                AppleMusicPlayPauseAnimatedIcon(
                    isPlaying = isPlaying,
                    size = 48.dp,
                    tint = if (hasTrack) Color.White else Color.White.copy(alpha = 0.35f)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "下一首" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
                    onClick = {
                        nextClickCount++
                        onNext()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicSkipIcon(
                forward = true,
                clickCount = nextClickCount,
                size = 42.dp,
                tint = if (hasTrack) Color.White else Color.White.copy(alpha = 0.35f)
            )
        }
    }
}

/**
 * 播放/暂停切换动效图标：
 * - 暂停态：双圆角矩形竖条
 * - 播放态：圆角实心向右三角形
 */
@Composable
fun AppleMusicPlayPauseAnimatedIcon(
    isPlaying: Boolean,
    size: Dp = 48.dp,
    tint: Color = Color.White
) {
    val scale = remember { Animatable(1f) }
    val pauseAlpha = remember { Animatable(if (isPlaying) 1f else 0f) }
    val playAlpha = remember { Animatable(if (isPlaying) 0f else 1f) }
    var firstRender by remember { mutableStateOf(true) }

    LaunchedEffect(isPlaying) {
        if (firstRender) {
            firstRender = false
            pauseAlpha.snapTo(if (isPlaying) 1f else 0f)
            playAlpha.snapTo(if (isPlaying) 0f else 1f)
            return@LaunchedEffect
        }
        coroutineScope {
            // 切换状态时先在 65ms 内快速收缩至 0.38x，再通过弹性弹簧回弹至 1f
            launch {
                scale.animateTo(0.38f, tween(65, easing = EaseOutQuad))
                scale.animateTo(1f, spring(dampingRatio = 0.64f, stiffness = 240f))
            }
            launch {
                if (isPlaying) {
                    playAlpha.animateTo(0f, tween(75, easing = LinearEasing))
                } else {
                    pauseAlpha.animateTo(0f, tween(75, easing = LinearEasing))
                }
            }
            launch {
                if (isPlaying) {
                    pauseAlpha.animateTo(1f, tween(180, delayMillis = 20, easing = LinearEasing))
                } else {
                    playAlpha.animateTo(1f, tween(180, delayMillis = 20, easing = LinearEasing))
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        contentAlignment = Alignment.Center
    ) {
        // 暂停态双微圆角竖条
        if (pauseAlpha.value > 0.001f) {
            Canvas(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer { alpha = pauseAlpha.value }
            ) {
                val w = this.size.width
                val h = this.size.height
                val barW = w * 0.24f
                val barH = h * 0.78f
                val r = CornerRadius(barW * 0.24f, barW * 0.24f)
                val topY = (h - barH) * 0.5f

                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.19f, topY),
                    size = Size(barW, barH),
                    cornerRadius = r
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.57f, topY),
                    size = Size(barW, barH),
                    cornerRadius = r
                )
            }
        }

        // 播放态圆角顶点实心三角（无描边纯填充）
        if (playAlpha.value > 0.001f) {
            val solidColor = tint.copy(alpha = 1f)
            Canvas(
                modifier = Modifier
                    .size(size)
                    .offset(x = 2.dp)
                    .graphicsLayer {
                        compositingStrategy = CompositingStrategy.Offscreen
                        alpha = playAlpha.value * tint.alpha
                    }
            ) {
                val w = this.size.width
                val h = this.size.height
                val cornerRadius = w * 0.11f
                val triangle = Path().apply {
                    moveTo(w * 0.18f, h * 0.12f)
                    lineTo(w * 0.86f, h * 0.50f)
                    lineTo(w * 0.18f, h * 0.88f)
                    close()
                }
                drawRoundedFilledPath(
                    path = triangle,
                    color = solidColor,
                    cornerRadiusPx = cornerRadius
                )
            }
        }
    }
}

// 切歌三三角跑马动效总时长（ms）
private const val AppleMusicSkipDurationMillis = 520

private data class AppleMusicSkipTriangle(val position: Float, val scale: Float, val alpha: Float)
private data class AppleMusicSkipFrame(
    val entering: AppleMusicSkipTriangle,
    val moving: AppleMusicSkipTriangle,
    val exiting: AppleMusicSkipTriangle
)

private val AppleMusicSkipSamples = listOf(
    0 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.5f, 0f, 0f),
        AppleMusicSkipTriangle(0f, 1f, 1f),
        AppleMusicSkipTriangle(1f, 1f, 1f)
    ),
    20 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.492f, 0.1f, 0.28f),
        AppleMusicSkipTriangle(0.111f, 1f, 1f),
        AppleMusicSkipTriangle(1.063f, 0.625f, 0.61f)
    ),
    40 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.428f, 0.2f, 0.42f),
        AppleMusicSkipTriangle(0.196f, 0.975f, 1f),
        AppleMusicSkipTriangle(1.126f, 0.475f, 0.44f)
    ),
    60 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.285f, 0.375f, 0.66f),
        AppleMusicSkipTriangle(0.393f, 0.925f, 1f),
        AppleMusicSkipTriangle(1.265f, 0.225f, 0.21f)
    ),
    80 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.219f, 0.45f, 0.78f),
        AppleMusicSkipTriangle(0.478f, 0.9f, 1f),
        AppleMusicSkipTriangle(1.326f, 0.125f, 0.14f)
    ),
    100 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.154f, 0.525f, 0.84f),
        AppleMusicSkipTriangle(0.561f, 0.9f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    160 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(-0.026f, 0.725f, 0.95f),
        AppleMusicSkipTriangle(0.771f, 0.875f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    200 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(0.049f, 0.875f, 0.99f),
        AppleMusicSkipTriangle(0.922f, 0.9f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    260 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(0.069f, 1f, 1f),
        AppleMusicSkipTriangle(1.031f, 0.95f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    320 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(0.056f, 1f, 1f),
        AppleMusicSkipTriangle(1.043f, 0.975f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    420 to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(0.014f, 1f, 1f),
        AppleMusicSkipTriangle(1.028f, 1f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    ),
    AppleMusicSkipDurationMillis to AppleMusicSkipFrame(
        AppleMusicSkipTriangle(0f, 1f, 1f),
        AppleMusicSkipTriangle(1f, 1f, 1f),
        AppleMusicSkipTriangle(1.36f, 0f, 0f)
    )
)

private fun appleMusicSkipFrame(fraction: Float): AppleMusicSkipFrame {
    val millis = fraction.coerceIn(0f, 1f) * AppleMusicSkipDurationMillis
    val next = AppleMusicSkipSamples.indexOfFirst { it.first >= millis }.coerceAtLeast(0)
    if (next == 0) return AppleMusicSkipSamples.first().second
    val (startTime, start) = AppleMusicSkipSamples[next - 1]
    val (endTime, end) = AppleMusicSkipSamples[next]
    val progress = ((millis - startTime) / (endTime - startTime).coerceAtLeast(1)).coerceIn(0f, 1f)
    fun interpolate(a: AppleMusicSkipTriangle, b: AppleMusicSkipTriangle) = AppleMusicSkipTriangle(
        position = lerp(a.position, b.position, progress),
        scale = lerp(a.scale, b.scale, progress),
        alpha = lerp(a.alpha, b.alpha, progress)
    )
    return AppleMusicSkipFrame(
        entering = interpolate(start.entering, end.entering),
        moving = interpolate(start.moving, end.moving),
        exiting = interpolate(start.exiting, end.exiting)
    )
}

@Composable
fun AppleMusicSkipIcon(
    forward: Boolean,
    clickCount: Int,
    size: Dp = 42.dp,
    tint: Color = Color.White
) {
    val travel = remember { Animatable(clickCount.toFloat()) }
    LaunchedEffect(clickCount) {
        travel.animateTo(clickCount.toFloat(), tween(AppleMusicSkipDurationMillis, easing = LinearEasing))
    }
    val frame by remember { derivedStateOf { appleMusicSkipFrame(travel.value % 1f) } }

    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = if (forward) 1f else -1f }
    ) {
        val solidColor = tint.copy(alpha = 1f)
        repeat(3) { triangleIndex ->
            Canvas(
                modifier = Modifier
                    .size(size * 0.56f)
                    .align(Alignment.Center)
                    .graphicsLayer {
                        val pose = when (triangleIndex) {
                            0 -> frame.entering
                            1 -> frame.moving
                            else -> frame.exiting
                        }
                        compositingStrategy = CompositingStrategy.Offscreen
                        scaleX = pose.scale
                        scaleY = pose.scale
                        alpha = pose.alpha * tint.alpha
                        translationX = (pose.position - 0.5f) * (size * 0.44f).toPx()
                    }
            ) {
                val w = this.size.width
                val h = this.size.height
                val cornerR = w * 0.13f
                val triPath = Path().apply {
                    moveTo(w * 0.12f, h * 0.10f)
                    lineTo(w * 0.90f, h * 0.50f)
                    lineTo(w * 0.12f, h * 0.90f)
                    close()
                }
                drawRoundedFilledPath(
                    path = triPath,
                    color = solidColor,
                    cornerRadiusPx = cornerR
                )
            }
        }
    }
}

/**
 * 音量胶囊滑条（支持点按、拖拽调节并监听系统音量广播实时同步）
 */
@Composable
fun AppleMusicVolumeSlider(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1).toFloat()
    }

    var currentVolumeFraction by remember {
        val cur = (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8).toFloat()
        mutableFloatStateOf((cur / maxVolume).coerceIn(0f, 1f))
    }
    var isPressed by remember { mutableStateOf(false) }
    var bounceTargetDp by remember { mutableFloatStateOf(0f) }

    DisposableEffect(context, audioManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (!isPressed && audioManager != null) {
                    val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                    currentVolumeFraction = (cur / maxVolume).coerceIn(0f, 1f)
                }
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, filter)
            }
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    // 按压音量条时轨道从 6.5dp 加粗到 11dp，并支持两端越界橡皮筋回弹与图标微放大
    val thickness by animateDpAsState(
        targetValue = if (isPressed) 11.dp else 6.5.dp,
        animationSpec = spring(dampingRatio = 0.64f, stiffness = 220f),
        label = "volumeThickness"
    )
    val trackAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 0.72f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 220f),
        label = "volumeTrackAlpha"
    )
    val bounceOffsetDp by animateFloatAsState(
        targetValue = bounceTargetDp,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = 340f),
        label = "volumeBounceX"
    )
    val volumeOutlinePath = remember { Path() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .padding(horizontal = 2.dp)
            .graphicsLayer {
                translationX = bounceOffsetDp.dp.toPx()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        val lowScale = 1f + ((-bounceOffsetDp).coerceAtLeast(0f) / 10f).coerceIn(0f, 1f) * 0.22f
        val highScale = 1f + (bounceOffsetDp.coerceAtLeast(0f) / 10f).coerceIn(0f, 1f) * 0.22f

        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = lowScale
                scaleY = lowScale
            }
        ) {
            AppleMusicVolumeLowIcon(
                size = 15.dp,
                tint = Color.White.copy(alpha = if (bounceOffsetDp < -0.5f) 0.90f else 0.55f)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .height(24.dp)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        down.consume()
                        isPressed = true
                        val width = size.width.toFloat().coerceAtLeast(1f)
                        var edgeHitState = 0
                        fun applyX(x: Float) {
                            val relPos = x / width
                            val frac = relPos.coerceIn(0f, 1f)
                            currentVolumeFraction = frac
                            bounceTargetDp = computeSliderBounceOffsetDp(relPos)
                            val nextEdge = when {
                                relPos < 0f -> -1
                                relPos > 1f -> 1
                                else -> 0
                            }
                            if (nextEdge != 0 && nextEdge != edgeHitState) {
                                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                            }
                            edgeHitState = nextEdge
                            audioManager?.let { am ->
                                val targetVol = (frac * maxVolume).roundToInt()
                                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                            }
                        }
                        applyX(down.position.x)
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val current = event.changes.firstOrNull() ?: break
                                current.consume()
                                applyX(current.position.x)
                            } while (event.changes.any { it.pressed })
                        } finally {
                            bounceTargetDp = 0f
                            isPressed = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .graphicsLayer {
                        val bounceStretch = (abs(bounceOffsetDp) / 10f).coerceIn(0f, 1f) * 0.018f
                        scaleX = 1f + bounceStretch
                        alpha = trackAlpha
                    }
            ) {
                val trackH = thickness.toPx().coerceIn(0f, size.height)
                val top = (size.height - trackH) * 0.5f
                volumeOutlinePath.reset()
                volumeOutlinePath.addRoundRect(
                    RoundRect(
                        rect = Rect(0f, top, size.width, top + trackH),
                        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
                    )
                )
                clipPath(volumeOutlinePath) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, trackH)
                    )
                    val activeW = size.width * currentVolumeFraction.coerceIn(0f, 1f)
                    if (activeW > 0f) {
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(0f, top),
                            size = Size(activeW, trackH)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box(
            modifier = Modifier.graphicsLayer {
                scaleX = highScale
                scaleY = highScale
            }
        ) {
            AppleMusicVolumeHighIcon(
                size = 18.dp,
                tint = Color.White.copy(alpha = if (bounceOffsetDp > 0.5f) 0.90f else 0.55f)
            )
        }
    }
}

@Composable
fun AppleMusicBottomToolbar(
    isLyricsPage: Boolean,
    hasTrack: Boolean,
    playbackMode: PlaybackMode = PlaybackMode.SEQUENTIAL,
    onToggleLyrics: () -> Unit,
    onTogglePlaybackMode: () -> Unit = {},
    onQueueClick: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 24.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. 歌词按钮（42dp 点击热区，激活态显示圆形镂空图标）
        Box(
            modifier = Modifier
                .size(42.dp)
                .semantics { contentDescription = "歌词" }
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
                    onClick = onToggleLyrics
                ),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicLyricsToggleIcon(
                isActive = isLyricsPage,
                buttonSize = 42.dp,
                iconSize = 23.dp,
                inactiveTint = if (hasTrack) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.28f)
            )
        }

        // 2. 播放模式切换按钮（顺序 -> 随机 -> 单曲循环）
        Box(
            modifier = Modifier
                .size(42.dp)
                .semantics { contentDescription = "切换播放模式" }
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = hasTrack,
                    onClick = onTogglePlaybackMode
                ),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicPlaybackModeIcon(
                mode = playbackMode,
                size = 24.dp,
                tint = if (hasTrack) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.28f)
            )
        }

        // 3. 待播队列按钮
        Box(
            modifier = Modifier
                .size(42.dp)
                .semantics { contentDescription = "待播清单" }
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onQueueClick
                ),
            contentAlignment = Alignment.Center
        ) {
            AppleMusicQueueIcon(
                size = 19.dp,
                tint = Color.White.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
internal fun AppleMusicAudioOutputButton(modifier: Modifier = Modifier, tint: Color = Color.White.copy(alpha = 0.55f)) {
    val context = LocalContext.current
    Box(modifier.size(42.dp).clip(CircleShape)
        .semantics { contentDescription = "\u97f3\u9891\u8f93\u51fa" }
        .clickable(remember { MutableInteractionSource() }, indication = null,
            onClick = { openSystemAudioOutputSwitcher(context) }),
        contentAlignment = Alignment.Center) {
        AppleMusicAirPlayIcon(size = 25.dp, tint = tint)
    }
}

private fun openSystemAudioOutputSwitcher(context: Context) {
    val mediaOutputIntent = Intent("com.android.settings.panel.action.MEDIA_OUTPUT").apply {
        putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val volumePanelIntent = Intent("android.settings.panel.action.VOLUME").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(mediaOutputIntent) }.isFailure) {
        if (runCatching { context.startActivity(volumePanelIntent) }.isFailure) {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI)
        }
    }
}

private fun formatAppleMusicTime(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format("%d:%02d", minutes, seconds)
}
