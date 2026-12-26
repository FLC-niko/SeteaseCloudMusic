package com.example.seteasecloudmusic.feature.main.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.core.ui.components.GlassDefaults
import com.example.seteasecloudmusic.core.ui.components.interactiveGlassHighlight
import com.example.seteasecloudmusic.core.ui.components.liquidGlass
import com.kyant.backdrop.Backdrop
import com.kyant.shapes.RoundedRectangle
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import com.example.seteasecloudmusic.feature.main.lerpDp
import com.example.seteasecloudmusic.feature.main.BottomNavItem
import com.example.seteasecloudmusic.feature.main.lerpColor
import kotlin.math.roundToInt

/** 独立可跳过的液态玻璃容器：隔绝外层交互状态切换导致的重组，防止 backdrop 重建 ShapeProvider。 */
@Composable
internal fun LeftBarLiquidGlassContainer(
    backdrop: Backdrop,
    cornerRadius: Dp,
    layerBlock: GraphicsLayerScope.() -> Unit,
    highlightEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val barShape = remember(cornerRadius) { RoundedRectangle(cornerRadius) }
    val isDark = AppTheme.isDark
    Box(
        modifier = modifier
            .liquidGlass(
                backdrop = backdrop,
                cornerRadius = cornerRadius,
                isDarkSurface = isDark,
                bloomExtraDegrees = -45f, // 边缘高光偏转角度（度）
                // 按下放大时同步缩放被采样的内容层，避免折射采样与组件本体错位
                layerBlock = layerBlock
            )
            .interactiveGlassHighlight(
                shape = barShape,
                enabled = highlightEnabled,
                isDarkSurface = isDark
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
            content = content
        )
    }
}

@Composable
internal fun BottomBarTabsLayer(
    items: List<BottomNavItem>,
    normalLeftWidth: Dp,
    ballSize: Dp,
    lastActiveTab: Int,
    selectedIndex: Int,
    isSearchExpanded: Boolean,
    searchProgressState: State<Float>,
    compactProgress: Animatable<Float, *>,
    isSelectedLayer: Boolean,
    isHorizontalLayout: Boolean = false
) {
    val slotWidth = normalLeftWidth / items.size
    val colors = AppTheme.colors
    val accentRed = colors.accent
    val darkTint = colors.iconPrimary
    Box(modifier = Modifier.fillMaxSize()) {
        items.forEachIndexed { index, item ->
            val isActiveTab = index == lastActiveTab
            val iconColor: Color
            val iconRes: Int
            if (isSelectedLayer) {
                iconColor = accentRed
                iconRes = item.selectedIconRes
            } else {
                val collapseProgress = maxOf(searchProgressState.value, compactProgress.value)
                val collapsedSelected = isActiveTab && selectedIndex == index && !isSearchExpanded
                val blendFraction = if (collapsedSelected) {
                    // 紧凑态切换区间 [0.15, 0.60] 内将选中图标由深色渐变为强调色
                    ((collapseProgress - 0.15f) / 0.45f).coerceIn(0f, 1f)
                } else {
                    0f
                }
                iconColor = if (blendFraction > 0f) lerpColor(darkTint, accentRed, blendFraction) else darkTint
                // 收缩进度超过 0.35f 时切换为实心选中图标
                iconRes = if (collapsedSelected && collapseProgress > 0.35f) item.selectedIconRes else item.iconRes
            }

            if (isHorizontalLayout) {
                // 宽屏/横屏单行悬浮模式：图标与文字在胶囊槽内左右横排居中，收起时仅激活图标平滑滑至圆心
                Layout(
                    modifier = Modifier.fillMaxSize(),
                    content = {
                        Box(
                            modifier = Modifier
                                .size(19.dp)
                                .drawWithContent {
                                    val iconAlpha = if (isActiveTab) {
                                        1f
                                    } else {
                                        val collapseProgress = maxOf(
                                            searchProgressState.value,
                                            compactProgress.value
                                        )
                                        (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                                    }
                                    if (iconAlpha > 0.001f) {
                                        drawContent()
                                    }
                                }
                                .graphicsLayer {
                                    alpha = if (isActiveTab) {
                                        1f
                                    } else {
                                        val collapseProgress = maxOf(
                                            searchProgressState.value,
                                            compactProgress.value
                                        )
                                        (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = iconRes),
                                contentDescription = if (isSelectedLayer) null else item.title,
                                tint = iconColor,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .drawWithContent {
                                    val collapseProgress = maxOf(
                                        searchProgressState.value,
                                        compactProgress.value
                                    )
                                    val labelAlpha = (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                                    if (labelAlpha > 0.001f) {
                                        drawContent()
                                    }
                                }
                                .graphicsLayer {
                                    val collapseProgress = maxOf(
                                        searchProgressState.value,
                                        compactProgress.value
                                    )
                                    alpha = (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = item.title,
                                color = if (isSelectedLayer) accentRed else darkTint,
                                style = MiuixTheme.textStyles.footnote2.copy(
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = if (isSelectedLayer) FontWeight.SemiBold else FontWeight.Medium,
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        LineHeightStyle.Alignment.Center,
                                        LineHeightStyle.Trim.Both
                                    )
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                ) { measurables, constraints ->
                    val slotWidthPx = slotWidth.toPx()
                    val ballSizePx = ballSize.toPx()
                    val iconSizePx = 19.dp.roundToPx()
                    val iconLabelGapPx = 5.dp.roundToPx()
                    val iconPlaceable = measurables[0].measure(Constraints.fixed(iconSizePx, iconSizePx))
                    val maxLabelWidthPx = (slotWidthPx - iconSizePx - iconLabelGapPx - 10.dp.toPx())
                        .roundToInt()
                        .coerceAtLeast(0)
                    val labelPlaceable = measurables[1].measure(
                        Constraints(minWidth = 0, maxWidth = maxLabelWidthPx, minHeight = 0, maxHeight = constraints.maxHeight)
                    )
                    val groupWidthPx = iconPlaceable.width + iconLabelGapPx + labelPlaceable.width
                    val groupStartX = slotWidthPx * index + (slotWidthPx - groupWidthPx) / 2f
                    val iconNormalX = groupStartX
                    val labelNormalX = groupStartX + iconPlaceable.width + iconLabelGapPx
                    val iconCollapsedX = (ballSizePx - iconPlaceable.width) / 2f
                    val containerHeight = constraints.maxHeight
                    val iconY = ((containerHeight - iconPlaceable.height) / 2f).roundToInt()
                    val labelY = ((containerHeight - labelPlaceable.height) / 2f).roundToInt()
                    layout(constraints.maxWidth, containerHeight) {
                        val collapseProgress = maxOf(
                            searchProgressState.value,
                            compactProgress.value
                        ).coerceIn(0f, 1f)
                        val iconX = if (isActiveTab) {
                            lerp(iconNormalX, iconCollapsedX, collapseProgress)
                        } else {
                            iconNormalX
                        }
                        iconPlaceable.placeRelative(iconX.roundToInt(), iconY)
                        labelPlaceable.placeRelative(labelNormalX.roundToInt(), labelY)
                    }
                }
            } else {
                val normalCenterX = slotWidth * (index + 0.5f)
                val targetCenterX = ballSize / 2
                val normalCenterY = 18.dp // 展开态图标中心距底栏顶部的基准偏移
                val targetCenterY = ballSize / 2

                Box(
                    modifier = Modifier
                        .offset {
                            val collapseProgress = maxOf(
                                searchProgressState.value,
                                compactProgress.value
                            )
                            val currentCenterX = if (isActiveTab) {
                                lerpDp(normalCenterX, targetCenterX, collapseProgress)
                            } else {
                                normalCenterX
                            }
                            val currentCenterY = if (isActiveTab) {
                                lerpDp(normalCenterY, targetCenterY, collapseProgress)
                            } else {
                                normalCenterY
                            }
                            IntOffset(
                                (currentCenterX - 11.dp).roundToPx(),
                                (currentCenterY - 11.dp).roundToPx()
                            )
                        }
                        .size(22.dp)
                        .drawWithContent {
                            val iconAlpha = if (isActiveTab) {
                                1f
                            } else {
                                val collapseProgress = maxOf(
                                    searchProgressState.value,
                                    compactProgress.value
                                )
                                // 非激活 Tab 图标随收缩进度快速淡出（倍数 3.5f，约 0.29 时完全透明）
                                (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                            }
                            if (iconAlpha > 0.001f) {
                                drawContent()
                            }
                        }
                        .graphicsLayer {
                            alpha = if (isActiveTab) {
                                1f
                            } else {
                                val collapseProgress = maxOf(
                                    searchProgressState.value,
                                    compactProgress.value
                                )
                                (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = if (isSelectedLayer) null else item.title,
                        tint = iconColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (normalCenterX - 28.dp).roundToPx(),
                                33.dp.roundToPx() // Tab 文字标签顶部偏移
                            )
                        }
                        .width(56.dp)
                        .drawWithContent {
                            val collapseProgress = maxOf(
                                searchProgressState.value,
                                compactProgress.value
                            )
                            val labelAlpha = (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                            if (labelAlpha > 0.001f) {
                                drawContent()
                            }
                        }
                        .graphicsLayer {
                            val collapseProgress = maxOf(
                                searchProgressState.value,
                                compactProgress.value
                            )
                            alpha = (1f - collapseProgress * 3.5f).coerceIn(0f, 1f)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.title,
                        color = if (isSelectedLayer) accentRed else darkTint,
                        style = MiuixTheme.textStyles.footnote2.copy(
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelectedLayer) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun SearchButtonLiquidGlassContainer(
    backdrop: Backdrop,
    cornerRadius: Dp,
    pressProgressAnimation: Animatable<Float, *>,
    highlightEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val buttonShape = remember(cornerRadius) { RoundedRectangle(cornerRadius) }
    val isDark = AppTheme.isDark
    Box(
        modifier = modifier
            .liquidGlass(
                backdrop = backdrop,
                cornerRadius = cornerRadius,
                surfaceAlpha = GlassDefaults.SurfaceAlphaBright, // 高亮玻璃表面透明度
                isDarkSurface = isDark,
                bloomExtraDegrees = -45f, // 边缘高光偏转角度（度）
                layerBlock = {
                    val progress = pressProgressAnimation.value.coerceIn(0f, 1f)
                    if (size.width > 0f) {
                        val maxScale = (size.width + 6f.dp.toPx()) / size.width // 按压时最多额外放大 6.dp
                        val scale = lerp(1f, maxScale, progress)
                        scaleX = scale
                        scaleY = scale
                    }
                }
            )
            .interactiveGlassHighlight(
                shape = buttonShape,
                enabled = highlightEnabled,
                isDarkSurface = isDark
            ),
        content = content
    )
}
