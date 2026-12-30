package com.example.seteasecloudmusic.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 弹性按压缩放交互默认参数（120Hz 柔顺跟手与 Q 弹回弹曲线）。
 */
object BouncyClickableDefaults {
    /** 大卡片按下目标缩放比例（资料卡、红心歌单卡、每日推荐海报墙、横卡、错误重试卡等）。 */
    const val LargeCardPressedScale: Float = 0.95f

    /** 中卡片按下目标缩放比例（电台封面卡、首页大卡片、专辑卡、搜索网格卡、历史标签等）。 */
    const val CardPressedScale: Float = 0.94f

    /** 紧凑图标、小播放按钮、行内文字操作按下目标缩放比例。 */
    const val CompactPressedScale: Float = 0.88f

    /** 缩放动画可见性阈值，防止回弹微过冲尾段被提前截断。 */
    const val ScaleVisibilityThreshold: Float = 0.001f

    /** 按下阶段阻尼比（接近无过冲，柔顺跟手下沉）。 */
    const val PressDampingRatio: Float = 0.88f

    /** 按下阶段弹簧刚度（0ms 立即启动，约 180ms 平滑收缩，避免高刚度下帧数过少产生跳变）。 */
    const val PressStiffness: Float = 380f

    /** 松手回弹阶段阻尼比（柔和 Q 弹微过冲，不猛冲）。 */
    const val ReleaseDampingRatio: Float = 0.54f

    /** 松手回弹阶段弹簧刚度（柔和起步、丝滑归位）。 */
    const val ReleaseStiffness: Float = 360f

    /** 滑动移出/取消按压复位阶段阻尼比。 */
    const val CancelDampingRatio: Float = 0.82f

    /** 滑动移出/取消按压复位阶段弹簧刚度。 */
    const val CancelStiffness: Float = 420f

    /** 极短轻触时补齐下压感的过渡时长（毫秒）。 */
    const val QuickTapDipDurationMillis: Int = 36

    /** 判定极短轻触是否需要补帧的已下压比例阈值。 */
    const val QuickTapProgressThreshold: Float = 0.45f

    /** 延迟派发重型点击（如打开详情页）的回弹剩余行程比例阈值（<= 25% 即已弹回 75% 以上）。 */
    const val ClickDispatchRemainingRatio: Float = 0.25f
}

/**
 * 将按压缩放比例钳制在安全区间 `[0.75f, 1f]` 内，避免极端缩放导致布局/视觉失真。
 */
internal fun clampBouncyPressedScale(pressedScale: Float): Float = pressedScale.coerceIn(0.75f, 1f)

/**
 * 判断释放时是否尚未完成足够下压行程（例如极短轻触），需要短暂补压后再回弹。
 */
internal fun shouldTriggerQuickTapDip(currentScale: Float, pressedScale: Float): Boolean {
    if (pressedScale >= 1f) return false
    val threshold = 1f - (1f - pressedScale) * BouncyClickableDefaults.QuickTapProgressThreshold
    return currentScale > threshold
}

/**
 * 判断当前回弹缩放是否已到达派发延迟点击的阈值（剩余行程不超过 [BouncyClickableDefaults.ClickDispatchRemainingRatio]）。
 */
internal fun shouldDispatchDeferredClick(currentScale: Float, pressedScale: Float): Boolean {
    if (pressedScale >= 1f) return true
    val threshold = 1f - (1f - pressedScale) * BouncyClickableDefaults.ClickDispatchRemainingRatio
    return currentScale >= threshold
}

/**
 * 弹性按压缩放状态控制器，全流程仅更新底层 `Animatable` 并在绘制层读取，实现零重组动画。
 */
@Stable
class BouncyPressState internal constructor(
    pressedScale: Float,
    private val scope: CoroutineScope
) {
    internal val pressedScale: Float = clampBouncyPressedScale(pressedScale)
    private val scaleAnimatable = Animatable(
        initialValue = 1f,
        visibilityThreshold = BouncyClickableDefaults.ScaleVisibilityThreshold
    )
    private var activeJob: Job? = null
    private var isPointerDown: Boolean = false
    private var releaseHandledByClick: Boolean = false
    private var pendingClick: (() -> Unit)? = null

    /** 当前缩放比例；仅在绘制层（`graphicsLayer`）读取以保证零重组动画。 */
    val scale: Float
        get() = scaleAnimatable.value

    /** 当前是否处于手指按住或按压/回弹动画运行中（非快照状态，供帧回调安全读取，不触发重组）。 */
    val isAnimating: Boolean
        get() = isPointerDown || scaleAnimatable.isRunning

    /** 手指按下时立即触发瞬时下沉动画。 */
    fun onPress() {
        isPointerDown = true
        releaseHandledByClick = false
        pendingClick = null
        activeJob?.cancel()
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            scaleAnimatable.animateTo(
                targetValue = pressedScale,
                animationSpec = spring(
                    dampingRatio = BouncyClickableDefaults.PressDampingRatio,
                    stiffness = BouncyClickableDefaults.PressStiffness
                )
            )
        }
    }

    /**
     * 当 `clickable` 在 `ACTION_UP` 的 `Main` 阶段触发点击时调用。
     * 若启用了 [deferClickUntilRebound] 且本次为触摸按压，会先在空闲主线程上完成主要回弹行程再执行 [action]，
     * 避免新页面挂载/重组与松手动画首帧抢占主线程导致延迟与跳变。
     */
    internal fun onClickableInvoked(deferClickUntilRebound: Boolean, action: () -> Unit) {
        if (!deferClickUntilRebound || !isPointerDown) {
            val wasDown = isPointerDown
            isPointerDown = false
            releaseHandledByClick = wasDown
            pendingClick = null
            if (wasDown) {
                startReleaseAnimation()
            }
            action()
            return
        }

        isPointerDown = false
        releaseHandledByClick = true
        pendingClick = action
        startReleaseAnimation()
    }

    /**
     * 当 `combinedClickable` 触发长按时调用：立即结束按压并执行弹性回弹，
     * 避免弹窗弹出后卡片停留在按压缩放态，同时避免抬手时的 `Final` 阶段重复触发回弹。
     */
    internal fun onLongClickInvoked() {
        val wasDown = isPointerDown
        isPointerDown = false
        releaseHandledByClick = wasDown
        pendingClick = null
        if (wasDown || scaleAnimatable.value != 1f) {
            startReleaseAnimation()
        }
    }

    /** 由 `pointerInput` 在 `ACTION_UP` 的 `Final` 阶段兜底触发松手回弹（若 `Main` 阶段已触发则跳过）。 */
    fun onRelease() {
        if (releaseHandledByClick) {
            releaseHandledByClick = false
            return
        }
        isPointerDown = false
        startReleaseAnimation()
    }

    /** 手指滑出组件、触发外层滚动或组件禁用时平滑复位，并取消未派发的延迟点击。 */
    fun onCancel() {
        isPointerDown = false
        releaseHandledByClick = false
        pendingClick = null
        if (scaleAnimatable.value == 1f && activeJob?.isActive != true) return
        activeJob?.cancel()
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            scaleAnimatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = BouncyClickableDefaults.CancelDampingRatio,
                    stiffness = BouncyClickableDefaults.CancelStiffness
                )
            )
        }
    }

    private fun startReleaseAnimation() {
        activeJob?.cancel()
        activeJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            if (shouldTriggerQuickTapDip(scaleAnimatable.value, pressedScale)) {
                scaleAnimatable.animateTo(
                    targetValue = pressedScale,
                    animationSpec = tween(
                        durationMillis = BouncyClickableDefaults.QuickTapDipDurationMillis,
                        easing = FastOutSlowInEasing
                    )
                )
            }
            scaleAnimatable.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = BouncyClickableDefaults.ReleaseDampingRatio,
                    stiffness = BouncyClickableDefaults.ReleaseStiffness
                )
            ) {
                val action = pendingClick
                if (action != null && shouldDispatchDeferredClick(value, pressedScale)) {
                    pendingClick = null
                    action.invoke()
                }
            }
            val trailingAction = pendingClick
            if (trailingAction != null) {
                pendingClick = null
                trailingAction.invoke()
            }
        }
    }
}

/**
 * 创建并记住 [BouncyPressState]，用于在绘制阶段读取实时缩放值。
 */
@Composable
fun rememberBouncyPressState(
    pressedScale: Float = BouncyClickableDefaults.LargeCardPressedScale
): BouncyPressState {
    val clampedPressedScale = clampBouncyPressedScale(pressedScale)
    val scope = rememberCoroutineScope()
    return remember(clampedPressedScale, scope) {
        BouncyPressState(pressedScale = clampedPressedScale, scope = scope)
    }
}

/**
 * 结合外部 [BouncyPressState] 的 0ms 瞬时响应弹性点击修饰符。
 *
 * 通过内层 `pointerInput` 在 `PointerEventPass.Main` 直接捕获未消费的按下事件，绕过滚动容器内 `clickable`
 * 100ms `tapTimeout` 派发延迟；动画全过程零重组，并在大/中卡片回弹基本到位后再派发 `onClick`，
 * 避免新页面挂载阻塞主线程导致松手卡顿与跳变。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.bouncyPressClickable(
    state: BouncyPressState,
    enabled: Boolean = true,
    applyGraphicsLayer: Boolean = true,
    deferClickUntilRebound: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(enabled, state) {
        if (!enabled) {
            state.onCancel()
        }
    }

    return this
        .then(
            if (applyGraphicsLayer) {
                Modifier.graphicsLayer {
                    val s = state.scale
                    scaleX = s
                    scaleY = s
                }
            } else {
                Modifier
            }
        )
        .then(
            if (onLongClick != null) {
                Modifier.combinedClickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                    onLongClickLabel = onLongClickLabel,
                    hapticFeedbackEnabled = false,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        state.onLongClickInvoked()
                        currentOnLongClick?.invoke()
                    },
                    onClick = { state.onClickableInvoked(deferClickUntilRebound) { currentOnClick() } }
                )
            } else {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    onClickLabel = onClickLabel,
                    role = role,
                    onClick = { state.onClickableInvoked(deferClickUntilRebound) { currentOnClick() } }
                )
            }
        )
        .pointerInput(state, enabled) {
            if (!enabled) return@pointerInput
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
                val downId = down.id
                val downPosition = down.position
                state.onPress()

                var cancelled = false
                var ended = false
                try {
                    // 跳过当前 ACTION_DOWN 事件自身的 Final 阶段：同一节点上的 clickable 会在 Main 阶段调用 down.consume()，
                    // 若不跳过会立即在 Final 阶段把刚触发的按压缩放取消。
                    awaitPointerEvent(PointerEventPass.Final)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == downId }
                        if (change == null) {
                            cancelled = true
                            break
                        }
                        if (!change.pressed) {
                            if ((change.position - downPosition).getDistance() > touchSlop) {
                                cancelled = true
                            }
                            break
                        }
                        val pos = change.position
                        if (
                            change.isConsumed ||
                            (pos - downPosition).getDistance() > touchSlop ||
                            pos.x < 0f ||
                            pos.y < 0f ||
                            pos.x > size.width.toFloat() ||
                            pos.y > size.height.toFloat()
                        ) {
                            cancelled = true
                            break
                        }
                    }
                    ended = true
                    if (cancelled) state.onCancel() else state.onRelease()
                } finally {
                    if (!ended) {
                        state.onCancel()
                    }
                }
            }
        }
}

/**
 * 无矩形按压阴影的 Q 弹点击修饰符：0ms 按下柔顺收缩、松手丝滑弹性回弹（卡片默认待回弹主体到位后再跳转）。
 *
 * 注意：当宿主组件带有 `clip`、`squircleClip`、`background`、`drawBehind`、`border` 或 `liquidGlass` 时，
 * 应将本修饰符置于外边距/尺寸之后且置于裁剪与背景之前，确保容器外观与内容同步缩放。
 */
@Composable
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = BouncyClickableDefaults.LargeCardPressedScale,
    deferClickUntilRebound: Boolean = false,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClickLabel: String? = null,
    role: Role? = null,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    val state = rememberBouncyPressState(pressedScale = pressedScale)
    return bouncyPressClickable(
        state = state,
        enabled = enabled,
        applyGraphicsLayer = true,
        deferClickUntilRebound = deferClickUntilRebound,
        interactionSource = interactionSource,
        onClickLabel = onClickLabel,
        role = role,
        onLongClickLabel = onLongClickLabel,
        onLongClick = onLongClick,
        onClick = onClick
    )
}
