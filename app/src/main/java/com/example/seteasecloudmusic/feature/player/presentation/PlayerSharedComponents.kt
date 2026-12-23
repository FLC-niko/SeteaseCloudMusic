package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.ui.components.AppleMusicExplicitBadge
import com.example.seteasecloudmusic.core.ui.components.AppleMusicHeartIcon
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import kotlin.math.roundToInt

/** 播放页长歌名平滑横向跑马灯滚动（短标题保持静止，对齐 AMLL `TextMarquee` 行为）。 */
internal fun Modifier.playerTitleMarquee(): Modifier = basicMarquee(
    iterations = Int.MAX_VALUE,
    repeatDelayMillis = 1600,
    initialDelayMillis = 1200,
    velocity = 28.dp
)

/**
 * 共享封面内容绘制：优先复用迷你播放器传入的高清共享 Painter，切歌时平滑淡入缩放过渡。
 */
@Composable
internal fun PlayerCoverArtwork(
    track: Track?,
    sharedArtwork: Pair<String, Painter>?,
    placeholderCornerRadius: Dp = 14.dp,
    animateTransition: Boolean = true
) {
    if (track != null && !track.coverUrl.isNullOrBlank()) {
        if (animateTransition) {
            AnimatedContent(
                targetState = track.coverUrl,
                transitionSpec = {
                    (fadeIn(tween(340)) + scaleIn(initialScale = 0.94f, animationSpec = tween(340)))
                        .togetherWith(fadeOut(tween(280)))
                },
                label = "playerCoverTransition",
                modifier = Modifier.fillMaxSize()
            ) { coverUrl ->
                PlayerCoverImage(coverUrl = coverUrl, sharedArtwork = sharedArtwork)
            }
        } else {
            PlayerCoverImage(coverUrl = track.coverUrl, sharedArtwork = sharedArtwork)
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = 0.10f))
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(placeholderCornerRadius)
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
private fun PlayerCoverImage(
    coverUrl: String,
    sharedArtwork: Pair<String, Painter>?
) {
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

/**
 * 统一顶部收起手势小白条（仅此区域响应点按与下滑收起，避免页面主体误触）。
 * 独立预览/测试模式未注入外层拖拽回调时，支持本地下拉位移回弹。
 */
@Composable
internal fun PlayerGrabberBar(
    onClose: () -> Unit,
    onGrabberDragStart: (() -> Unit)?,
    onGrabberDragDelta: ((Float) -> Unit)?,
    onGrabberDragEnd: ((Float) -> Unit)?,
    modifier: Modifier = Modifier,
    hitHeight: Dp = 34.dp,
    pillWidth: Dp = 42.dp,
    pillHeight: Dp = 4.5.dp,
    pillAlpha: Float = 0.40f,
    dismissThresholdDp: Dp = 100.dp,
    fallbackScope: CoroutineScope? = null,
    fallbackOffsetY: Animatable<Float, AnimationVector1D>? = null
) {
    Box(
        modifier = modifier
            .testTag("player_close")
            .size(width = 124.dp, height = hitHeight)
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
                        if (onGrabberDragDelta != null) {
                            dragged += amount
                            onGrabberDragDelta(amount)
                        } else {
                            dragged = (dragged + amount).coerceAtLeast(0f)
                            if (fallbackScope != null && fallbackOffsetY != null) {
                                fallbackScope.launch { fallbackOffsetY.snapTo(dragged) }
                            }
                        }
                    },
                    onDragCancel = {
                        if (onGrabberDragEnd != null) {
                            onGrabberDragEnd(0f)
                        } else if (fallbackScope != null && fallbackOffsetY != null) {
                            fallbackScope.launch { fallbackOffsetY.animateTo(0f, spring(stiffness = 500f)) }
                        }
                    },
                    onDragEnd = {
                        val velocityY = velocityTracker.calculateVelocity().y
                        if (onGrabberDragEnd != null) {
                            onGrabberDragEnd(velocityY)
                        } else if (dragged > dismissThresholdDp.toPx() || velocityY > 900.dp.toPx()) {
                            onClose()
                        } else if (fallbackScope != null && fallbackOffsetY != null) {
                            fallbackScope.launch { fallbackOffsetY.animateTo(0f, spring(stiffness = 500f)) }
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = pillWidth, height = pillHeight)
                .background(
                    color = Color.White.copy(alpha = pillAlpha),
                    shape = RoundedCornerShape(pillHeight / 2)
                )
        )
    }
}

/**
 * 红心收藏弹性动效控制器（参考 MeiloX `PlayerFavoriteMotion`）：
 * - 点亮喜欢：触发 `ToggleOn` 触觉反馈，并执行 `0.86 → 1.30 → 1.0` 弹簧 Q 弹缩放；
 * - 取消喜欢：触发 `ToggleOff` 触觉反馈并平滑复位；
 * - 切歌时即时重置缩放状态，避免携带上一首的动画中间态。
 */
internal class PlayerFavoriteMotion(
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback
) {
    val scale = Animatable(1f)
    private var animationJob: Job? = null

    fun reset() {
        animationJob?.cancel()
        animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            scale.snapTo(1f)
        }
    }

    fun dispose() {
        animationJob?.cancel()
    }

    fun click(isLiked: Boolean, onClick: () -> Unit) {
        haptics.performHapticFeedback(
            if (isLiked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
        )
        animationJob?.cancel()
        animationJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (isLiked) {
                scale.animateTo(0.88f, tween(durationMillis = 90, easing = FastOutSlowInEasing))
                scale.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 420f))
            } else {
                scale.animateTo(1.28f, tween(durationMillis = 150, easing = FastOutSlowInEasing))
                scale.animateTo(1f, spring(dampingRatio = 0.54f, stiffness = 320f))
            }
        }
        onClick()
    }
}

@Composable
internal fun rememberPlayerFavoriteMotion(
    trackKey: Any?
): PlayerFavoriteMotion {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val motion = remember(trackKey, scope, haptics) { PlayerFavoriteMotion(scope, haptics) }
    LaunchedEffect(trackKey) { motion.reset() }
    DisposableEffect(motion) {
        onDispose { motion.dispose() }
    }
    return motion
}

/**
 * 统一曲目信息行（歌名跑马灯 + Explicit 徽章 + 艺人 + 收藏与更多按钮），
 * 供竖屏专辑/歌词页、平板横屏与手机横屏共用。
 */
@Composable
internal fun PlayerTrackInfoRow(
    track: Track?,
    isStarred: Boolean,
    isExplicit: Boolean,
    titleFontSizeSp: Float,
    artistFontSizeSp: Float,
    onToggleStar: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    titleClickable: Boolean = false,
    onTitleClick: () -> Unit = {},
    actionsEnabled: Boolean = true,
    emptyArtistPlaceholder: String = "请选择曲目播放",
    explicitBadgeSize: Dp = 15.dp,
    actionButtonSize: Dp = 38.dp,
    actionIconSize: Dp = 24.dp,
    artistAlpha: Float = 0.62f,
    iconTint: Color = Color.White.copy(alpha = 0.92f)
) {
    val favoriteMotion = rememberPlayerFavoriteMotion(trackKey = track?.id)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (titleClickable) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = track != null && actionsEnabled,
                            onClick = onTitleClick
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track?.title ?: "未在播放",
                    color = Color.White,
                    fontSize = titleFontSizeSp.sp,
                    lineHeight = (titleFontSizeSp + 4.5f).sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .playerTitleMarquee()
                )
                if (isExplicit) {
                    Spacer(Modifier.width(6.dp))
                    AppleMusicExplicitBadge(size = explicitBadgeSize)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = track?.artists?.joinToString(" / ") { it.name }
                    ?.ifBlank { "未知艺术家" }
                    ?: emptyArtistPlaceholder,
                color = Color.White.copy(alpha = artistAlpha),
                fontSize = artistFontSizeSp.sp,
                lineHeight = (artistFontSizeSp + 4.5f).sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (track != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(actionButtonSize)
                    .semantics { contentDescription = if (isStarred) "取消喜欢" else "喜欢" }
                    .bouncyClickable(
                        enabled = actionsEnabled,
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = { favoriteMotion.click(isLiked = isStarred, onClick = onToggleStar) }
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        val s = favoriteMotion.scale.value
                        scaleX = s
                        scaleY = s
                    }
                ) {
                    AppleMusicHeartIcon(
                        isLiked = isStarred,
                        size = actionIconSize,
                        tint = iconTint,
                        animateOnChange = false
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(actionButtonSize)
                    .semantics { contentDescription = "更多操作" }
                    .bouncyClickable(
                        enabled = actionsEnabled,
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onMore
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AppleMusicMoreIcon(
                    size = actionIconSize,
                    tint = iconTint
                )
            }
        }
    }
}

/**
 * 柔和封面投影：使用独立 `BlurMaskFilter` 圆角矩形阴影代替 HWUI `shadowElevation`，
 * 避免大圆角封面对 `Outline` 裁切时在底边产生未投影的细亮缝。
 */
internal fun Modifier.playerSoftCoverShadow(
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

/**
 * 音质选择弹窗入口（兼容独立渲染/测试调用，默认复用液态玻璃悬浮小弹窗）。
 */
@Composable
internal fun AudioQualitySelectionSheet(
    currentQuality: OnlineAudioQuality,
    onSelectQuality: (OnlineAudioQuality) -> Unit,
    onDismiss: () -> Unit
) {
    val visibleState = remember { MutableTransitionState(true) }
    AudioQualityLiquidGlassPopup(
        visibleState = visibleState,
        currentQuality = currentQuality,
        backdrop = LocalGlassBackdrop.current,
        anchorBoundsInRoot = null,
        onSelectQuality = onSelectQuality,
        onDismiss = onDismiss
    )
}
