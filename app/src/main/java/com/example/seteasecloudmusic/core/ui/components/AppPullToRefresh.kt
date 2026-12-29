package com.example.seteasecloudmusic.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.PullToRefreshDefaults
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val PULL_DAMPING_FACTOR = 0.45f

private val AppPullToRefreshTexts = listOf(
    "下拉刷新",
    "释放立即刷新",
    "正在刷新...",
    "刷新成功"
)

private enum class PullRefreshPhase {
    Idle,
    Pulling,
    ThresholdReached,
    Refreshing,
    RefreshComplete
}

/**
 * 将原始手指下拉距离映射为有上界的阻尼视觉位移：
 * 初段平稳跟手，接近 [maxRawPullPx] 时阻尼增强并在圆圈完全显现处（[maxPullPx]）封顶，
 * 避免无限下拉与圆形拉伸变成长胶囊。
 */
internal fun calculateDampedPullOffset(
    rawPullPx: Float,
    maxPullPx: Float,
    maxRawPullPx: Float = maxPullPx * 2.15f
): Float {
    if (rawPullPx <= 0f || maxPullPx <= 0f || maxRawPullPx <= 0f) return 0f
    val t = (rawPullPx / maxRawPullPx).coerceIn(0f, 1f)
    // 二次阻尼曲线：斜率从 1.45 平滑降至 0.55，在 t=1 时准确封顶于 maxPullPx，且回推即刻响应无死区
    val eased = (1f + PULL_DAMPING_FACTOR) * t - PULL_DAMPING_FACTOR * t * t
    return (maxPullPx * eased).coerceIn(0f, maxPullPx)
}

/**
 * [calculateDampedPullOffset] 的严格反函数：根据当前视觉位移还原对应的原始下拉距离，
 * 用于在回弹动画期间保持 `rawPullPx` 与 `visualPullPx` 连续同步，防止中途接手或残余帧将位移瞬间打回 0。
 */
internal fun calculateRawPullForVisualOffset(
    visualPullPx: Float,
    maxPullPx: Float,
    maxRawPullPx: Float = maxPullPx * 2.15f
): Float {
    if (visualPullPx <= 0f || maxPullPx <= 0f || maxRawPullPx <= 0f) return 0f
    val y = (visualPullPx / maxPullPx).coerceIn(0f, 1f)
    val a = 1f + PULL_DAMPING_FACTOR
    val discriminant = (a * a - 4f * PULL_DAMPING_FACTOR * y).coerceAtLeast(0f)
    val t = ((a - sqrt(discriminant)) / (2f * PULL_DAMPING_FACTOR)).coerceIn(0f, 1f)
    return t * maxRawPullPx
}

/**
 * 统一的 Miuix 风格下拉刷新容器封装，内置中文提示与主题配色。
 *
 * 视觉上保留 Miuix 原生圆环、轨道圆点旋转、刷新完成缩放消隐及底部状态文案，
 * 同时将最大下拉距离封顶在圆环完全显现位置（[PullToRefreshDefaults.circleSize] + 36.dp），
 * 取消过拉长胶囊形变；内容区采用平移而非局部重测布局，避免连续下拉抽搐。
 */
@Composable
fun AppPullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable () -> Unit
) {
    val colors = AppTheme.colors
    val density = LocalDensity.current
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentIsRefreshing by rememberUpdatedState(isRefreshing)

    val circleSize = PullToRefreshDefaults.circleSize
    val headerHeightDp = circleSize + 36.dp
    val maxVisualPullPx = remember(density, headerHeightDp) {
        with(density) { headerHeightDp.toPx() }
    }
    val maxRawPullPx = remember(density) {
        with(density) { 120.dp.toPx() }
    }
    val triggerThresholdPx = maxVisualPullPx * 0.985f
    val topInsetPx = with(density) { contentPadding.calculateTopPadding().toPx() }

    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var visualPullPx by remember { mutableFloatStateOf(if (isRefreshing) maxVisualPullPx else 0f) }
    var hasReachedThreshold by remember { mutableStateOf(false) }
    var needsSettle by remember { mutableStateOf(false) }
    var isSettlingToIdle by remember { mutableStateOf(false) }
    var isPointerPressed by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var releaseFallbackJob by remember { mutableStateOf<Job?>(null) }
    var isAwaitingRefreshStart by remember { mutableStateOf(false) }
    var isCompleting by remember { mutableStateOf(false) }
    var completeAnimProgress by remember { mutableFloatStateOf(1f) }
    var wasRefreshing by remember { mutableStateOf(isRefreshing) }

    fun animateVisualTo(
        target: Float,
        resetRawOnFinish: Boolean = false,
        syncRawWithVisual: Boolean = false
    ) {
        settleJob?.cancel()
        val start = visualPullPx
        isSettlingToIdle = target == 0f
        settleJob = scope.launch {
            val currentJob = coroutineContext[Job]
            try {
                Animatable(start).animateTo(
                    targetValue = target,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) {
                    visualPullPx = value
                    if (syncRawWithVisual) {
                        rawPullPx = calculateRawPullForVisualOffset(
                            visualPullPx = value,
                            maxPullPx = maxVisualPullPx,
                            maxRawPullPx = maxRawPullPx
                        )
                    }
                }
                visualPullPx = target
                if (resetRawOnFinish) {
                    rawPullPx = 0f
                    hasReachedThreshold = false
                }
            } finally {
                if (settleJob === currentJob) {
                    settleJob = null
                    isSettlingToIdle = false
                }
            }
        }
    }

    fun settleAfterRelease() {
        releaseFallbackJob?.cancel()
        releaseFallbackJob = null
        if (currentIsRefreshing || isAwaitingRefreshStart || isCompleting) return
        if (!needsSettle && rawPullPx <= 0f && visualPullPx <= 0.5f) return

        val reached = hasReachedThreshold || visualPullPx >= triggerThresholdPx
        needsSettle = false
        hasReachedThreshold = false
        if (reached) {
            rawPullPx = 0f
            isAwaitingRefreshStart = true
            animateVisualTo(maxVisualPullPx)
            currentOnRefresh()
            // 兜底：若回调未在短时间内把 isRefreshing 置为 true，则平滑收回指示器避免悬空
            scope.launch {
                delay(350L)
                if (isAwaitingRefreshStart && !currentIsRefreshing && !isCompleting && !needsSettle) {
                    isAwaitingRefreshStart = false
                    animateVisualTo(0f, resetRawOnFinish = true, syncRawWithVisual = true)
                }
            }
        } else {
            // 回弹过程中通过反函数同步 rawPullPx 与 visualPullPx，避免中途接手或残余帧导致瞬间归零闪现回顶
            animateVisualTo(0f, resetRawOnFinish = true, syncRawWithVisual = true)
        }
    }

    fun scheduleReleaseFallback() {
        releaseFallbackJob?.cancel()
        releaseFallbackJob = scope.launch {
            val currentJob = coroutineContext[Job]
            try {
                // 等待两帧让 Draggable/Scrollable 协程先按序排空通道中的 DragDelta 与 DragStopped(onPreFling)
                withFrameNanos { }
                withFrameNanos { }
                if (
                    !isPointerPressed &&
                    !currentIsRefreshing &&
                    !isAwaitingRefreshStart &&
                    !isCompleting &&
                    (needsSettle || (visualPullPx > 0.5f && !isSettlingToIdle))
                ) {
                    settleAfterRelease()
                }
            } finally {
                if (releaseFallbackJob === currentJob) {
                    releaseFallbackJob = null
                }
            }
        }
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            wasRefreshing = true
            isCompleting = false
            isAwaitingRefreshStart = false
            isSettlingToIdle = false
            needsSettle = false
            releaseFallbackJob?.cancel()
            releaseFallbackJob = null
            rawPullPx = 0f
            hasReachedThreshold = false
            animateVisualTo(maxVisualPullPx)
        } else if (wasRefreshing) {
            wasRefreshing = false
            isAwaitingRefreshStart = false
            isSettlingToIdle = false
            needsSettle = false
            releaseFallbackJob?.cancel()
            releaseFallbackJob = null
            rawPullPx = 0f
            hasReachedThreshold = false
            settleJob?.cancel()
            settleJob = null
            isCompleting = true
            completeAnimProgress = 0f
            val startVisual = visualPullPx.coerceAtLeast(0f)
            settleJob = scope.launch {
                val currentJob = coroutineContext[Job]
                try {
                    Animatable(0f).animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 200,
                            easing = CubicBezierEasing(0f, 0f, 0f, 0.37f)
                        )
                    ) {
                        completeAnimProgress = value
                        visualPullPx = startVisual * (1f - value)
                    }
                } finally {
                    completeAnimProgress = 1f
                    visualPullPx = 0f
                    isCompleting = false
                    if (settleJob === currentJob) {
                        settleJob = null
                    }
                }
            }
        } else if (!needsSettle && rawPullPx == 0f && !isCompleting) {
            isAwaitingRefreshStart = false
            if (visualPullPx > 0.5f) {
                animateVisualTo(0f, resetRawOnFinish = true, syncRawWithVisual = true)
            } else {
                visualPullPx = 0f
            }
        }
    }

    val nestedScrollConnection = remember(maxVisualPullPx, maxRawPullPx, triggerThresholdPx) {
        object : NestedScrollConnection {
            private fun applyPullDelta(deltaY: Float) {
                settleJob?.cancel()
                settleJob = null
                isSettlingToIdle = false
                val currentRaw = if (rawPullPx > 0f || visualPullPx <= 0f) {
                    rawPullPx
                } else {
                    calculateRawPullForVisualOffset(visualPullPx, maxVisualPullPx, maxRawPullPx)
                }
                val nextRaw = (currentRaw + deltaY).coerceIn(0f, maxRawPullPx)
                rawPullPx = nextRaw
                val nextVisual = calculateDampedPullOffset(nextRaw, maxVisualPullPx, maxRawPullPx)
                visualPullPx = nextVisual
                val reached = nextVisual >= triggerThresholdPx
                if (reached && !hasReachedThreshold) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
                hasReachedThreshold = reached
                needsSettle = nextVisual > 0f
                if (!isPointerPressed && nextVisual > 0f) {
                    scheduleReleaseFallback()
                }
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (isCompleting) return available
                if (currentIsRefreshing || isAwaitingRefreshStart) return Offset.Zero
                if (rawPullPx <= 0f) return Offset.Zero

                return if (available.y < 0f) {
                    // 手指回推时优先收回已拉出的距离，不让列表误滚动
                    val consumedY = available.y.coerceAtLeast(-rawPullPx)
                    applyPullDelta(consumedY)
                    Offset(0f, consumedY)
                } else if (available.y > 0f) {
                    // 已进入下拉态后接管后续下拉，阻止系统边缘拉伸与指示器争抢事件，并在圆环出现后封顶
                    applyPullDelta(available.y)
                    Offset(0f, available.y)
                } else {
                    Offset.Zero
                }
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (isCompleting) return available
                if (currentIsRefreshing || isAwaitingRefreshStart) return Offset.Zero
                if (available.y <= 0f) return Offset.Zero

                applyPullDelta(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                releaseFallbackJob?.cancel()
                releaseFallbackJob = null
                if (currentIsRefreshing || isAwaitingRefreshStart || isCompleting) {
                    return Velocity.Zero
                }
                if (needsSettle || visualPullPx > 0.5f) {
                    if (needsSettle || !isSettlingToIdle) {
                        settleAfterRelease()
                    }
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    // 兜底监听手指抬起：不与 Draggable 协程通道抢跑，而是延迟两帧作为未触发 onPreFling 时的安全网
    val releaseGuardModifier = Modifier.pointerInput(maxVisualPullPx, maxRawPullPx, triggerThresholdPx) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                val anyPressed = event.changes.any { it.pressed }
                if (anyPressed) {
                    isPointerPressed = true
                    releaseFallbackJob?.cancel()
                    releaseFallbackJob = null
                } else if (isPointerPressed) {
                    isPointerPressed = false
                    if (
                        !currentIsRefreshing &&
                        !isAwaitingRefreshStart &&
                        !isCompleting &&
                        (needsSettle || (visualPullPx > 0.5f && !isSettlingToIdle))
                    ) {
                        scheduleReleaseFallback()
                    }
                }
            }
        }
    }

    val phase = when {
        isCompleting -> PullRefreshPhase.RefreshComplete
        isRefreshing || isAwaitingRefreshStart -> PullRefreshPhase.Refreshing
        !isSettlingToIdle && needsSettle && (hasReachedThreshold || visualPullPx >= triggerThresholdPx) -> PullRefreshPhase.ThresholdReached
        rawPullPx > 0f || visualPullPx > 0.5f -> PullRefreshPhase.Pulling
        else -> PullRefreshPhase.Idle
    }
    val progress = (visualPullPx / maxVisualPullPx).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .clipToBounds()
            .nestedScroll(nestedScrollConnection)
            .then(releaseGuardModifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = visualPullPx }
        ) {
            content()
        }

        if (phase != PullRefreshPhase.Idle) {
            MiuixRefreshHeader(
                phase = phase,
                visualProgress = progress,
                completeAnimProgress = completeAnimProgress,
                circleSize = circleSize,
                color = colors.textSecondary,
                refreshTexts = AppPullToRefreshTexts,
                refreshTextStyle = PullToRefreshDefaults.refreshTextStyle.copy(color = colors.textSecondary),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .offset { IntOffset(0, topInsetPx.roundToInt()) }
                    .height(with(density) { visualPullPx.toDp() })
                    .clipToBounds()
            )
        }
    }
}

@Composable
private fun MiuixRefreshHeader(
    phase: PullRefreshPhase,
    visualProgress: Float,
    completeAnimProgress: Float,
    circleSize: Dp,
    color: Color,
    refreshTexts: List<String>,
    refreshTextStyle: TextStyle,
    modifier: Modifier = Modifier
) {
    val refreshText = when (phase) {
        PullRefreshPhase.Idle -> ""
        PullRefreshPhase.Pulling -> if (visualProgress > 0.5f) refreshTexts.getOrElse(0) { "" } else ""
        PullRefreshPhase.ThresholdReached -> refreshTexts.getOrElse(1) { "" }
        PullRefreshPhase.Refreshing -> refreshTexts.getOrElse(2) { "" }
        PullRefreshPhase.RefreshComplete -> refreshTexts.getOrElse(3) { "" }
    }
    val refreshTextAlpha = when (phase) {
        PullRefreshPhase.Idle -> 0f
        PullRefreshPhase.Pulling -> ((visualProgress - 0.5f) * 2f).coerceIn(0f, 1f)
        PullRefreshPhase.ThresholdReached -> 1f
        PullRefreshPhase.Refreshing -> ((visualProgress - 0.5f) * 2f).coerceIn(0f, 1f)
        PullRefreshPhase.RefreshComplete -> (1f - completeAnimProgress).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        MiuixRefreshIndicator(
            phase = phase,
            visualProgress = visualProgress,
            completeAnimProgress = completeAnimProgress,
            circleSize = circleSize,
            color = color,
            modifier = Modifier
                .fillMaxWidth()
                .height(circleSize * visualProgress)
        )
        Text(
            text = refreshText,
            style = refreshTextStyle,
            color = color,
            modifier = Modifier
                .padding(top = 6.dp)
                .graphicsLayer { alpha = refreshTextAlpha }
        )
    }
}

@Composable
private fun MiuixRefreshIndicator(
    phase: PullRefreshPhase,
    visualProgress: Float,
    completeAnimProgress: Float,
    circleSize: Dp,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        val rotationState = if (phase == PullRefreshPhase.Refreshing) {
            animateMiuixRotation()
        } else {
            null
        }
        Canvas(modifier = Modifier.size(circleSize)) {
            val ringStrokeWidthPx = circleSize.toPx() / 11f
            val indicatorRadiusPx = max(size.minDimension / 2f, circleSize.toPx() / 3.5f)
            val center = Offset(circleSize.toPx() / 2f, circleSize.toPx() / 1.8f)

            when (phase) {
                PullRefreshPhase.Idle -> return@Canvas

                PullRefreshPhase.Pulling -> {
                    val alpha = ((visualProgress - 0.2f) / 0.8f).coerceIn(0f, 1f)
                    drawMiuixCircleIndicator(
                        center = center,
                        radius = indicatorRadiusPx,
                        strokeWidth = ringStrokeWidthPx,
                        color = color,
                        alpha = alpha
                    )
                }

                PullRefreshPhase.ThresholdReached -> {
                    // 到达阈值后保持正圆而不向纵轴拉伸为长胶囊
                    drawMiuixCircleIndicator(
                        center = center,
                        radius = indicatorRadiusPx,
                        strokeWidth = ringStrokeWidthPx,
                        color = color,
                        alpha = 1f
                    )
                }

                PullRefreshPhase.Refreshing -> {
                    val expansionAlpha = ((visualProgress - 0.2f) / 0.8f).coerceIn(0f, 1f)
                    drawMiuixRefreshingIndicator(
                        center = center,
                        radius = indicatorRadiusPx,
                        strokeWidth = ringStrokeWidthPx,
                        color = color.copy(alpha = color.alpha * expansionAlpha),
                        rotation = rotationState?.value ?: 0f
                    )
                }

                PullRefreshPhase.RefreshComplete -> {
                    drawMiuixRefreshCompleteIndicator(
                        center = center,
                        radius = indicatorRadiusPx,
                        strokeWidth = ringStrokeWidthPx,
                        color = color,
                        progress = completeAnimProgress
                    )
                }
            }
        }
    }
}

@Composable
private fun animateMiuixRotation(): State<Float> {
    val infiniteTransition = rememberInfiniteTransition()
    val initialRotation = remember { (0..360).random().toFloat() }
    return infiniteTransition.animateFloat(
        initialValue = initialRotation,
        targetValue = initialRotation + 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )
}

private fun DrawScope.drawMiuixCircleIndicator(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    color: Color,
    alpha: Float
) {
    drawCircle(
        color = color.copy(alpha = color.alpha * alpha),
        radius = radius,
        center = center,
        style = Stroke(strokeWidth, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawMiuixRefreshingIndicator(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    color: Color,
    rotation: Float
) {
    drawCircle(
        color = color,
        radius = radius,
        center = center,
        style = Stroke(strokeWidth, cap = StrokeCap.Round)
    )
    val orbitRadius = radius - 2 * strokeWidth
    val angle = rotation * PI / 180.0
    val dotCenter = center + Offset(
        x = (orbitRadius * cos(angle)).toFloat(),
        y = (orbitRadius * sin(angle)).toFloat()
    )
    drawCircle(color = color, radius = strokeWidth, center = dotCenter)
}

private fun DrawScope.drawMiuixRefreshCompleteIndicator(
    center: Offset,
    radius: Float,
    strokeWidth: Float,
    color: Color,
    progress: Float
) {
    val animatedRadius = radius * (1f - progress).coerceAtLeast(0.9f)
    val alphaColor = color.copy(alpha = color.alpha * (1f - progress - 0.35f).coerceIn(0f, 1f))
    val y = center.y - radius - strokeWidth + animatedRadius
    drawCircle(
        color = alphaColor,
        radius = animatedRadius,
        center = Offset(center.x, y),
        style = Stroke(strokeWidth, cap = StrokeCap.Round)
    )
}
