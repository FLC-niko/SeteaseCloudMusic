package com.example.seteasecloudmusic.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * 纯 GPU 平移的水平滑入/滑出浮层容器，用于替代 `AnimatedVisibility(slideInHorizontally)`。
 *
 * 布局固定在 `(0, 0)`，仅通过 `graphicsLayer { translationX }` 驱动位移动画，
 * 避免滑入期间每帧改变 `IntOffset` 触发布局更新、`onGloballyPositioned` 及内部 `layerBackdrop` 重录；
 * 首帧在屏外（`offsetFraction = 1f`）完成首次组合与 DisplayList 录制后再执行平滑滑入，
 * 同时向 [content] 透传 `isTransitioning` 以便转场期间暂缓重型子动画（如海报墙滚动）。
 */
@Composable
fun HorizontalSlideOverlayContainer(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animateExit: Boolean = true,
    content: @Composable (isTransitioning: Boolean) -> Unit
) {
    var shouldMount by remember { mutableStateOf(visible) }
    val offsetFraction = remember {
        Animatable(
            initialValue = if (visible) 0f else 1f,
            visibilityThreshold = 0.001f
        )
    }

    if (visible && !shouldMount) {
        shouldMount = true
    }

    LaunchedEffect(visible, animateExit) {
        if (visible) {
            offsetFraction.animateTo(
                targetValue = 0f,
                // 详情页滑入弹簧：高阻尼无回弹（0.92f），中高速刚度（340f）跟手切入
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 340f,
                    visibilityThreshold = 0.001f
                )
            )
        } else if (shouldMount) {
            if (animateExit) {
                offsetFraction.animateTo(
                    targetValue = 1f,
                    // 详情页滑出弹簧：略高刚度（380f）利落退场
                    animationSpec = spring(
                        dampingRatio = 0.94f,
                        stiffness = 380f,
                        visibilityThreshold = 0.004f
                    )
                )
            } else {
                offsetFraction.snapTo(1f)
            }
            shouldMount = false
        }
    }

    if (!shouldMount) return

    val isTransitioning by remember {
        derivedStateOf { offsetFraction.value > 0.01f }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = offsetFraction.value * size.width
            }
    ) {
        content(isTransitioning)
    }
}
