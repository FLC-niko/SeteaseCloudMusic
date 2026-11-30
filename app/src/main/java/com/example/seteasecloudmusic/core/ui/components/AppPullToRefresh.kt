package com.example.seteasecloudmusic.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text

/**
 * 将原始手指下拉距离通过渐近阻尼映射为平滑有界的视觉位移：
 * 连续下拉时增幅自然收敛至 [maxPullPx]，避免指示器过度位移或形变。
 */
internal fun calculateDampedPullOffset(rawPullPx: Float, maxPullPx: Float): Float {
    if (rawPullPx <= 0f || maxPullPx <= 0f) return 0f
    // 初始阻尼系数 0.48，随后按双曲线渐近收敛至 maxPullPx
    val k = 0.48f
    return maxPullPx * (1f - 1f / (1f + (rawPullPx * k) / maxPullPx))
}

/**
 * 统一的下拉刷新容器封装，内置中文提示与主题配色。
 *
 * 采用 Box 悬浮叠层而非 Column 推移子列表布局，避免列表局部坐标系随下拉高度变化
 * 产生正反馈抖动（抽搐）；指示器全程保持 1:1 正圆形，过度下拉时仅做阻尼微移而不拉伸变形。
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

    val triggerThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }
    val refreshingHoldPx = remember(density) { with(density) { 52.dp.toPx() } }
    val maxPullPx = remember(density) { with(density) { 104.dp.toPx() } }
    val topInsetPx = with(density) { contentPadding.calculateTopPadding().toPx() }

    var rawPullPx by remember { mutableFloatStateOf(0f) }
    var visualPullPx by remember { mutableFloatStateOf(if (isRefreshing) refreshingHoldPx else 0f) }
    var hasReachedThreshold by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var isAwaitingRefreshStart by remember { mutableStateOf(false) }

    fun animateVisualTo(target: Float, resetRawOnFinish: Boolean = false) {
        settleJob?.cancel()
        val start = visualPullPx
        settleJob = scope.launch {
            Animatable(start).animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) {
                visualPullPx = value
            }
            visualPullPx = target
            if (resetRawOnFinish) {
                rawPullPx = 0f
                hasReachedThreshold = false
            }
        }
    }

    fun settleAfterRelease() {
        if (currentIsRefreshing || rawPullPx <= 0f) return
        val reached = visualPullPx >= triggerThresholdPx
        rawPullPx = 0f
        hasReachedThreshold = false
        if (reached) {
            isAwaitingRefreshStart = true
            animateVisualTo(refreshingHoldPx)
            currentOnRefresh()
            // 兜底：若回调未在短时间内把 isRefreshing 置为 true，则平滑收回指示器避免悬空
            scope.launch {
                delay(350L)
                if (isAwaitingRefreshStart && !currentIsRefreshing && rawPullPx == 0f) {
                    isAwaitingRefreshStart = false
                    animateVisualTo(0f, resetRawOnFinish = true)
                }
            }
        } else {
            animateVisualTo(0f, resetRawOnFinish = true)
        }
    }

    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            isAwaitingRefreshStart = false
            rawPullPx = 0f
            hasReachedThreshold = false
            animateVisualTo(refreshingHoldPx)
        } else if (rawPullPx == 0f) {
            isAwaitingRefreshStart = false
            animateVisualTo(0f, resetRawOnFinish = true)
        }
    }

    val nestedScrollConnection = remember(triggerThresholdPx, maxPullPx, refreshingHoldPx) {
        object : NestedScrollConnection {
            private fun applyPullDelta(deltaY: Float) {
                settleJob?.cancel()
                val nextRaw = (rawPullPx + deltaY).coerceAtLeast(0f)
                rawPullPx = nextRaw
                val nextVisual = calculateDampedPullOffset(nextRaw, maxPullPx)
                visualPullPx = nextVisual
                val reached = nextVisual >= triggerThresholdPx
                if (reached && !hasReachedThreshold) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
                hasReachedThreshold = reached
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (currentIsRefreshing || isAwaitingRefreshStart) return Offset.Zero
                if (rawPullPx <= 0f) return Offset.Zero

                return if (available.y < 0f) {
                    // 手指回推时先收回已拉出的距离，不让列表误滚动
                    val consumedY = available.y.coerceAtLeast(-rawPullPx)
                    applyPullDelta(consumedY)
                    Offset(0f, consumedY)
                } else if (available.y > 0f) {
                    // 已进入下拉态后直接接管后续下拉，阻止系统 Stretch 边缘拉伸与下拉刷新争抢事件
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
                if (currentIsRefreshing || isAwaitingRefreshStart) return Offset.Zero
                if (available.y <= 0f) return Offset.Zero

                applyPullDelta(available.y)
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!currentIsRefreshing && !isAwaitingRefreshStart && rawPullPx > 0f) {
                    settleAfterRelease()
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // 兜底监听手指真正抬起（仅 Release 事件）：防止极慢松手未触发 onPreFling 时指示器悬空，
    // 同时避免手指拖出边界触发 Exit 事件而误判为提前松手
    val releaseGuardModifier = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Final)
                if (
                    event.type == PointerEventType.Release &&
                    event.changes.none { it.pressed } &&
                    rawPullPx > 0f &&
                    !currentIsRefreshing &&
                    !isAwaitingRefreshStart
                ) {
                    settleAfterRelease()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .nestedScroll(nestedScrollConnection)
            .then(releaseGuardModifier)
    ) {
        // 内容区保持固定布局位置，避免随指示器高度变化引发子滚动容器局部坐标震荡
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }

        val showIndicator = visualPullPx > 0.5f || isRefreshing || isAwaitingRefreshStart
        if (showIndicator) {
            val progress = (visualPullPx / triggerThresholdPx).coerceIn(0f, 1f)
            val indicatorAlpha = if (isRefreshing || isAwaitingRefreshStart) {
                1f
            } else {
                ((progress - 0.12f) / 0.65f).coerceIn(0f, 1f)
            }
            val indicatorScale = if (isRefreshing || isAwaitingRefreshStart) {
                1f
            } else {
                0.76f + 0.24f * progress
            }
            val statusText = when {
                isRefreshing || isAwaitingRefreshStart -> "正在刷新..."
                progress >= 1f -> "释放立即刷新"
                else -> "下拉刷新"
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        // 在 contentPadding 顶部下方随 visualPullPx 平滑下落
                        translationY = topInsetPx + (visualPullPx - refreshingHoldPx).coerceAtLeast(-16f)
                        alpha = indicatorAlpha
                        scaleX = indicatorScale
                        scaleY = indicatorScale
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.12f),
                        spotColor = Color.Black.copy(alpha = 0.12f)
                    )
                    .background(
                        color = colors.surface.copy(alpha = 0.94f),
                        shape = CircleShape
                    )
                    .border(
                        width = 0.5.dp,
                        color = colors.divider.copy(alpha = 0.7f),
                        shape = CircleShape
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isRefreshing || isAwaitingRefreshStart) {
                    AppLoadingIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        size = 18.dp
                    )
                } else {
                    PullProgressRing(
                        progress = progress,
                        color = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary
                )
            }
        }
    }
}

/**
 * 1:1 严格正圆形下拉进度环：随 [progress] 从 0° 平滑绘制至 300° 并伴随轻度旋转，
 * 无论下拉多深均保持正圆几何比例，不拉伸变形。
 */
@Composable
private fun PullProgressRing(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 2.2.dp.toPx()
        val diameter = size.minDimension - strokePx
        if (diameter <= 0f) return@Canvas
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        val arcSize = Size(diameter, diameter)

        // 柔和底环
        drawArc(
            color = color.copy(alpha = 0.18f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
        // 进度弧（随下拉增长至 300° 并轻度旋转 120°）
        val sweep = (progress * 300f).coerceIn(18f, 300f)
        val startAngle = -90f + progress * 120f
        drawArc(
            color = color,
            startAngle = startAngle,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}
