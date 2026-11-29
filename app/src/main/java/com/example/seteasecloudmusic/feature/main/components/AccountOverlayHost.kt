package com.example.seteasecloudmusic.feature.main.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.auth.presentation.AccountLoginSheetContent
import com.example.seteasecloudmusic.feature.auth.presentation.AuthViewModel
import com.example.seteasecloudmusic.core.ui.components.liquidGlassPanel
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.RoundedRectangle

/** 账号与登录全屏抽屉浮层（支持背景模糊遮罩与下拉手势关闭）。 */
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
    val scrimInteractionSource = remember { MutableInteractionSource() }
    BackHandler(enabled = visible, onBack = onDismissRequest)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val hostHeightPx = with(density) { maxHeight.toPx() }
        var measuredPanelHeightPx by remember { mutableFloatStateOf(0f) }
        val panelHeightPx = measuredPanelHeightPx.takeIf { it > 0f } ?: (hostHeightPx * 0.95f) // 抽屉默认占屏幕高度比例 95%
        val hiddenOffsetPx = panelHeightPx + with(density) { 24.dp.toPx() } // 隐藏时额外下移 24.dp 以露出阴影完全移出屏幕

        val panelOffsetFraction = remember { Animatable(1f) }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        var isDragging by remember { mutableStateOf(false) }

        val settledDragOffsetPx by animateFloatAsState(
            targetValue = if (isDragging || !visible) dragOffsetPx else 0f,
            // 抽屉松手回弹弹簧参数
            animationSpec = spring(stiffness = 550f, dampingRatio = 0.84f),
            label = "accountPanelDragOffset"
        )
        val panelDragState = rememberDraggableState { delta ->
            if (delta > 0f || dragOffsetPx > 0f) {
                dragOffsetPx = (dragOffsetPx + delta).coerceIn(0f, hiddenOffsetPx)
            }
        }

        LaunchedEffect(visible) {
            if (visible) {
                dragOffsetPx = 0f
                panelOffsetFraction.animateTo(
                    targetValue = 0f,
                    // 抽屉打开弹簧（阻尼比 0.84f，刚度 550f）
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 550f)
                )
            } else {
                panelOffsetFraction.animateTo(
                    targetValue = 1f,
                    // 抽屉关闭弹簧（阻尼比 0.88f，刚度 500f）
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = 500f)
                )
                onDismissed()
            }
        }

        val isDark = AppTheme.isDark
        val colors = AppTheme.colors
        val centeredPanel = LocalAdaptiveWindow.current.width >= 600.dp || LocalAdaptiveWindow.current.separatingFold != null
        val panelShape = if (centeredPanel) RoundedRectangle(30.dp) else RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)

        // 遮罩层：模糊 + 压暗只在绘制阶段计算，Animatable 每帧只让 RenderNode 失效，不触发重组。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { RoundedRectangle(0.dp) },
                    effects = {
                        blur(8f.dp.toPx()) // 遮罩背景模糊半径（dp）
                        vibrancy()
                    },
                    onDrawSurface = {
                        // 深浅色模式遮罩压暗透明度
                        drawRect(Color.Black.copy(alpha = if (isDark) 0.56f else 0.32f))
                    }
                )
                .graphicsLayer {
                    // 下拉拖动时遮罩同步变淡：状态全部在 draw 阶段读取
                    val openProgress = (1f - panelOffsetFraction.value).coerceIn(0f, 1f)
                    val effectiveDragOffset = if (isDragging) dragOffsetPx else settledDragOffsetPx
                    val dragProgress = (effectiveDragOffset / panelHeightPx).coerceIn(0f, 1f)
                    alpha = (openProgress * (1f - dragProgress * 0.35f)).coerceIn(0f, 1f)
                }
                .clickable(
                    enabled = visible,
                    interactionSource = scrimInteractionSource,
                    indication = null,
                    onClick = onDismissRequest
                )
        )

        AdaptiveOverlayPane(Modifier.fillMaxSize()) {
        // 主抽屉卡片：位移与缩放全部在 draw 阶段读取状态，既不触发重组也不触发布局。
        Box(
            modifier = Modifier
                .align(if (centeredPanel) Alignment.Center else Alignment.BottomCenter)
                .widthIn(max = if (centeredPanel) 560.dp else Dp.Unspecified) // 宽屏居中卡片最大宽度 560.dp
                .fillMaxWidth()
                .fillMaxHeight(if (centeredPanel) 0.88f else 0.95f).testTag("account_glass_surface")
                .onGloballyPositioned { measuredPanelHeightPx = it.size.height.toFloat() }
                .graphicsLayer {
                    // 抽屉整体位移（收起 + 下拉拖动）统一走 RenderNode 的 translationY
                    val offsetFraction = panelOffsetFraction.value
                    val effectiveDragOffset = if (isDragging) dragOffsetPx else settledDragOffsetPx
                    translationY = offsetFraction * hiddenOffsetPx + effectiveDragOffset

                    val dragProgress = (effectiveDragOffset / panelHeightPx).coerceIn(0f, 1f)
                    scaleX = 1f - dragProgress * 0.018f
                    scaleY = 1f - dragProgress * 0.03f
                }
                .shadow(
                    elevation = 28.dp,
                    shape = panelShape,
                    clip = false
                )
                .then(if (centeredPanel) Modifier.liquidGlassPanel(backdrop, colors.groupedBackground, 30.dp, 0.dp)
                    else Modifier.clip(panelShape).background(colors.groupedBackground))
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
                            // 下拉关闭阈值：位移超过抽屉高度 16% 或向下甩动速度超过 1100.dp/s
                            val dismissByDistance = dragOffsetPx > panelHeightPx * 0.16f
                            val dismissByVelocity = velocity > with(density) { 1100.dp.toPx() }
                            if (dismissByDistance || dismissByVelocity) {
                                onDismissRequest()
                            } else {
                                dragOffsetPx = 0f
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
