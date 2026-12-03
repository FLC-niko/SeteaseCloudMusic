package com.example.seteasecloudmusic.feature.main.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveOverlayPane
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.core.ui.components.liquidGlassPanel
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.auth.presentation.AccountLoginSheetContent
import com.example.seteasecloudmusic.feature.auth.presentation.AuthViewModel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

internal data class OverlayScrimVisuals(
    val progress: Float,
    val blurRadiusDp: Float,
    val saturation: Float,
    val surfaceDarkAlpha: Float,
    val layerAlpha: Float
)

/**
 * 根据抽屉展开比例计算遮罩层逐帧光学参数：
 * 在主要退场阶段优先平滑散焦并淡出压暗遮罩，在收尾阶段再线性淡出图层透明度，避免底层模糊在收起时突兀闪断。
 */
internal fun computeOverlayScrimVisuals(
    panelOffsetFraction: Float,
    isDark: Boolean
): OverlayScrimVisuals {
    val progress = (1f - panelOffsetFraction).coerceIn(0f, 1f)
    val baseScrimAlpha = if (isDark) 0.56f else 0.32f
    return OverlayScrimVisuals(
        progress = progress,
        blurRadiusDp = 8f * progress,
        saturation = 1f + 0.5f * progress,
        surfaceDarkAlpha = baseScrimAlpha * progress,
        // Keep full layer opacity while optically defocusing (1f -> 0.15f) to avoid double-exposure ghosting,
        // then smoothly dissolve layerAlpha (0.15f -> 0f) so unmounting at 0f has zero pop.
        layerAlpha = (progress / 0.15f).coerceIn(0f, 1f)
    )
}

/** 账号与登录全屏抽屉浮层（支持背景渐变散焦遮罩与跟手下拉关闭）。 */
@Composable
internal fun AccountFullScreenOverlay(
    visible: Boolean,
    backdrop: Backdrop,
    onDismissRequest: () -> Unit,
    onDismissed: () -> Unit,
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val scrimInteractionSource = remember { MutableInteractionSource() }
    BackHandler(enabled = visible, onBack = onDismissRequest)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val hostHeightPx = with(density) { maxHeight.toPx() }
        var measuredPanelHeightPx by remember { mutableFloatStateOf(0f) }
        val panelHeightPx = measuredPanelHeightPx.takeIf { it > 0f } ?: (hostHeightPx * 0.95f) // 抽屉默认占屏幕高度比例 95%
        val hiddenOffsetPx = panelHeightPx + with(density) { 24.dp.toPx() } // 隐藏时额外下移 24.dp 以露出阴影完全移出屏幕
        val currentPanelHeightPx by rememberUpdatedState(panelHeightPx)
        val currentHiddenOffsetPx by rememberUpdatedState(hiddenOffsetPx)

        val panelOffsetFraction = remember { Animatable(1f) }
        var isDragging by remember { mutableStateOf(false) }
        var pendingDismissVelocityPx by remember { mutableFloatStateOf(0f) }

        val panelDragState = rememberDraggableState { delta ->
            if (delta > 0f || panelOffsetFraction.value > 0f) {
                val safeHiddenOffset = currentHiddenOffsetPx.coerceAtLeast(1f)
                val nextFraction = (panelOffsetFraction.value + delta / safeHiddenOffset).coerceIn(0f, 1f)
                coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    panelOffsetFraction.snapTo(nextFraction)
                }
            }
        }

        LaunchedEffect(visible) {
            isDragging = false
            if (visible) {
                pendingDismissVelocityPx = 0f
                panelOffsetFraction.animateTo(
                    targetValue = 0f,
                    // 抽屉打开弹簧（阻尼比 0.84f，刚度 550f）
                    animationSpec = spring(
                        dampingRatio = 0.84f,
                        stiffness = 550f,
                        visibilityThreshold = 0.001f
                    )
                )
            } else {
                val safeHiddenOffset = currentHiddenOffsetPx.coerceAtLeast(1f)
                val initialFractionVelocity = (pendingDismissVelocityPx / safeHiddenOffset).coerceAtLeast(0f)
                pendingDismissVelocityPx = 0f
                panelOffsetFraction.animateTo(
                    targetValue = 1f,
                    initialVelocity = initialFractionVelocity,
                    // 抽屉关闭弹簧（无回弹阻尼、刚度 460f；抽屉隐藏目标已含 24.dp 溢出余量，0.008f 阈值可更早干净卸载浮层）
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 460f,
                        visibilityThreshold = 0.008f
                    )
                )
                onDismissed()
            }
        }

        val isDark = AppTheme.isDark
        val colors = AppTheme.colors
        val centeredPanel = LocalAdaptiveWindow.current.width >= 600.dp || LocalAdaptiveWindow.current.separatingFold != null
        val panelShape = if (centeredPanel) RoundedRectangle(30.dp) else RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)

        // 遮罩层：通过 drawPlainBackdrop 的 layerBlock 在绘制阶段同步散焦、饱和度、压暗与透明渐变，Animatable 每帧仅刷新 RenderNode，不触发重组。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (computeOverlayScrimVisuals(panelOffsetFraction.value, isDark).layerAlpha > 0.001f) {
                        drawContent()
                    }
                }
                .drawPlainBackdrop(
                    backdrop = backdrop,
                    shape = { RectangleShape },
                    effects = {
                        val visuals = computeOverlayScrimVisuals(panelOffsetFraction.value, isDark)
                        val blurPx = visuals.blurRadiusDp.dp.toPx()
                        // Important: call blur(TileMode.Clamp) BEFORE colorControls so padding stays 0f
                        // and the offscreen layer size is never reallocated frame-by-frame.
                        if (blurPx > 0.25f) {
                            blur(blurPx, TileMode.Clamp)
                        }
                        if (visuals.progress > 0.005f) {
                            colorControls(saturation = visuals.saturation)
                        }
                    },
                    layerBlock = {
                        alpha = computeOverlayScrimVisuals(panelOffsetFraction.value, isDark).layerAlpha
                    },
                    onDrawSurface = {
                        val visuals = computeOverlayScrimVisuals(panelOffsetFraction.value, isDark)
                        if (visuals.surfaceDarkAlpha > 0.001f) {
                            drawRect(Color.Black.copy(alpha = visuals.surfaceDarkAlpha))
                        }
                    }
                )
                .then(
                    if (visible) {
                        Modifier.clickable(
                            interactionSource = scrimInteractionSource,
                            indication = null,
                            onClick = onDismissRequest
                        )
                    } else {
                        Modifier
                    }
                )
        )

        AdaptiveOverlayPane(Modifier.fillMaxSize()) {
            // 主抽屉卡片：位移与缩放全部在 draw 阶段读取状态，既不触发重组也不触发布局。
            Box(
                modifier = Modifier
                    .align(if (centeredPanel) Alignment.Center else Alignment.BottomCenter)
                    .widthIn(max = if (centeredPanel) 560.dp else Dp.Unspecified) // 宽屏居中卡片最大宽度 560.dp
                    .fillMaxWidth()
                    .fillMaxHeight(if (centeredPanel) 0.88f else 0.95f)
                    .testTag("account_glass_surface")
                    .onGloballyPositioned { measuredPanelHeightPx = it.size.height.toFloat() }
                    .graphicsLayer {
                        val offsetFraction = panelOffsetFraction.value
                        translationY = offsetFraction * hiddenOffsetPx

                        val dragScaleProgress = if (isDragging || !visible) offsetFraction.coerceIn(0f, 1f) else 0f
                        scaleX = 1f - dragScaleProgress * 0.018f
                        scaleY = 1f - dragScaleProgress * 0.03f
                    }
                    .shadow(
                        elevation = 28.dp,
                        shape = panelShape,
                        clip = false
                    )
                    .then(
                        if (centeredPanel) {
                            Modifier.liquidGlassPanel(backdrop, colors.groupedBackground, 30.dp, 0.dp)
                        } else {
                            Modifier.clip(panelShape).background(colors.groupedBackground)
                        }
                    )
            ) {
                AccountLoginSheetContent(
                    onDismiss = onDismissRequest,
                    backdrop = backdrop,
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(top = 6.dp),
                    viewModel = viewModel
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 2.dp)
                        .size(width = 76.dp, height = 28.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = panelDragState,
                            enabled = visible,
                            onDragStarted = { isDragging = true },
                            onDragStopped = { velocity ->
                                isDragging = false
                                val safeHiddenOffset = currentHiddenOffsetPx.coerceAtLeast(1f)
                                val currentDragPx = panelOffsetFraction.value * safeHiddenOffset
                                // 下拉关闭阈值：位移超过抽屉高度 16% 或向下甩动速度超过 1100.dp/s
                                val dismissByDistance = currentDragPx > currentPanelHeightPx * 0.16f
                                val dismissByVelocity = velocity > with(density) { 1100.dp.toPx() }
                                if (dismissByDistance || dismissByVelocity) {
                                    pendingDismissVelocityPx = velocity.coerceAtLeast(0f)
                                    onDismissRequest()
                                } else {
                                    coroutineScope.launch {
                                        panelOffsetFraction.animateTo(
                                            targetValue = 0f,
                                            initialVelocity = velocity / safeHiddenOffset,
                                            animationSpec = spring(
                                                dampingRatio = 0.84f,
                                                stiffness = 550f,
                                                visibilityThreshold = 0.001f
                                            )
                                        )
                                    }
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 5.dp)
                            .clip(CircleShape)
                            .background(colors.handleBar)
                    )
                }
            }
        }
    }
}
