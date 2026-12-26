package com.example.seteasecloudmusic.feature.main.navigation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * 宽屏/平板及横屏单行底部悬浮控制栏的尺寸参数：
 * 左侧导航胶囊、中间内联迷你播放条与右侧搜索圆形按钮处于同一水平悬浮行，
 * 胶囊间保持 14.dp 间距；列表滚动收起左侧导航胶囊时，迷你播放条向左平滑延展补位。
 */
@Immutable
internal data class InlineBottomBarMetrics(
    val barHeight: Dp = 48.dp,
    val cornerRadius: Dp = 24.dp,
    val horizontalMargin: Dp = 20.dp,
    val maxBarWidth: Dp = 880.dp,
    val itemGap: Dp = 14.dp,
    val desiredTabsWidth: Dp = 258.dp,
    val minMiniPlayerWidth: Dp = 220.dp,
    val bottomMargin: Dp = 10.dp,
    val searchLiftGap: Dp = 10.dp
)

internal fun computeInlineBottomBarMetrics(
    windowWidth: Dp,
    fontScale: Float = 1f
): InlineBottomBarMetrics = InlineBottomBarMetrics(
    horizontalMargin = 20.dp,
    maxBarWidth = 880.dp,
    desiredTabsWidth = when {
        windowWidth < 560.dp -> 228.dp
        fontScale >= 1.35f -> 282.dp
        else -> 258.dp
    },
    minMiniPlayerWidth = if (windowWidth < 560.dp) 168.dp else 220.dp
)

/**
 * 计算相对于整屏对称的水平边距：
 * 取左右系统栏/摄像头安全区的较大值再叠加页面内容水平边距（20.dp），
 * 使摄像头一侧与页面内容边缘严格对齐，同时另一侧相对整屏完全对称。
 */
internal fun computeSymmetricInlineEdgePadding(
    safeStart: Dp,
    safeEnd: Dp,
    contentHorizontalMargin: Dp
): Dp = maxOf(safeStart, safeEnd) + contentHorizontalMargin

/** 在保证迷你播放条至少拥有 [InlineBottomBarMetrics.minMiniPlayerWidth] 的前提下计算左侧横排 Tab 胶囊展开宽度。 */
internal fun computeInlineExpandedTabsWidth(
    totalDockWidth: Dp,
    metrics: InlineBottomBarMetrics
): Dp {
    val safeTotal = totalDockWidth.coerceAtLeast(0.dp)
    val maxTabsWidth = (safeTotal - metrics.barHeight - metrics.itemGap * 2 - metrics.minMiniPlayerWidth)
        .coerceAtLeast(180.dp)
    return minOf(metrics.desiredTabsWidth, maxTabsWidth).coerceAtMost(safeTotal)
}

/**
 * 计算单行底部悬浮模式下迷你播放条的左右缩进：
 * - 正常态：`[左侧 Tab 胶囊宽 + 14.dp, 右侧搜索圆钮宽 + 14.dp]`
 * - 滚动紧凑态：随 `compactProgress` 将左侧缩进平滑收缩至 `[圆形 Tab 宽 + 14.dp]`，使迷你播放条向左拓宽
 * - 搜索展开态：随 `searchProgress` 归零至 `[0.dp, 0.dp]` 并整体抬升至搜索栏正上方
 */
internal fun computeInlineMiniPlayerInsets(
    totalDockWidth: Dp,
    metrics: InlineBottomBarMetrics,
    compactProgress: Float,
    searchProgress: Float
): Pair<Dp, Dp> {
    val expandedTabsWidth = computeInlineExpandedTabsWidth(totalDockWidth, metrics)
    val collapse = maxOf(compactProgress, searchProgress).coerceIn(0f, 1f)
    val currentTabsWidth = expandedTabsWidth + (metrics.barHeight - expandedTabsWidth) * collapse
    val inlineStart = currentTabsWidth + metrics.itemGap
    val inlineEnd = metrics.barHeight + metrics.itemGap
    val search = searchProgress.coerceIn(0f, 1f)
    return (inlineStart * (1f - search)) to (inlineEnd * (1f - search))
}

/** 搜索展开时迷你播放条从单行悬浮位抬升至搜索栏正上方的垂直位移（负值向上）。 */
internal fun computeInlineMiniPlayerLiftY(
    metrics: InlineBottomBarMetrics,
    searchProgress: Float
): Dp {
    val lift = (searchProgress * 1.25f).coerceIn(0f, 1f)
    return -((metrics.barHeight + metrics.searchLiftGap) * lift)
}

/** 单行底部悬浮控制栏外框：居中最大宽度 880.dp（可选是否附带基础左右边距）。 */
internal fun Modifier.inlineChromeFrame(
    metrics: InlineBottomBarMetrics,
    applyHorizontalMargin: Boolean = true
): Modifier = then(
    if (applyHorizontalMargin) Modifier.padding(horizontal = metrics.horizontalMargin) else Modifier
).widthIn(max = metrics.maxBarWidth).fillMaxWidth()

/** 单行底部悬浮模式下的迷你播放条水平定位与动态拓宽框架（布局阶段读取动画进度，避免重组）。 */
internal fun Modifier.inlineMiniPlayerFrame(
    metrics: InlineBottomBarMetrics,
    compactProgressProvider: () -> Float,
    searchProgressProvider: () -> Float,
    applyHorizontalMargin: Boolean = true
): Modifier = inlineChromeFrame(metrics, applyHorizontalMargin = applyHorizontalMargin).layout { measurable, constraints ->
    val totalWidthDp = constraints.maxWidth.toDp()
    val (startDp, endDp) = computeInlineMiniPlayerInsets(
        totalDockWidth = totalWidthDp,
        metrics = metrics,
        compactProgress = compactProgressProvider(),
        searchProgress = searchProgressProvider()
    )
    val startPx = startDp.roundToPx().coerceAtLeast(0)
    val endPx = endDp.roundToPx().coerceAtLeast(0)
    val childMaxWidth = (constraints.maxWidth - startPx - endPx).coerceAtLeast(0)
    val placeable = measurable.measure(
        constraints.copy(minWidth = childMaxWidth, maxWidth = childMaxWidth)
    )
    layout(
        width = constraints.constrainWidth(constraints.maxWidth),
        height = placeable.height
    ) {
        placeable.placeRelative(startPx, 0)
    }
}

/**
 * 底部导航栏与迷你播放条共用的水平居中框架。
 *
 * @param horizontalPadding 左右基础外边距（dp）
 */
internal fun Modifier.horizontalChromeFrame(horizontalPadding: Dp = 20.dp): Modifier =
    // 宽屏或折叠屏展开态下限制最大居中宽度为 620.dp
    padding(horizontal = horizontalPadding).widthIn(max = 620.dp).fillMaxWidth()

/**
 * 迷你播放条在紧凑态下的水平缩进框架：在 620.dp 最大宽度内部对称预留两侧按钮及间距宽度。
 *
 * @param progress 紧凑收缩进度（0f 展开 ~ 1f 收起对齐两侧圆形按钮）
 * @param horizontalPadding 外层水平边距（dp）
 * @param buttonSize 两侧圆形按钮尺寸（dp）
 * @param buttonGap 迷你播放条与两侧按钮之间的间距（dp）
 */
internal fun Modifier.horizontalMiniPlayerFrame(
    progress: Float,
    horizontalPadding: Dp = 20.dp,
    buttonSize: Dp = 54.dp,
    buttonGap: Dp = 10.dp
): Modifier = horizontalChromeFrame(horizontalPadding)
    .padding(horizontal = (buttonSize + buttonGap) * progress.coerceIn(0f, 1f))

/**
 * 布局阶段读取水平收缩进度的重载版本：与 [horizontalMiniPlayerFrame] 像素几何一致，
 * 避免在组合阶段读取动画状态而触发父容器与内部 liquidGlass 重组。
 *
 * @param progressProvider 紧凑收缩进度提供器（0f ~ 1f）
 * @param horizontalPadding 外层水平边距（dp）
 * @param buttonSize 两侧圆形按钮尺寸（dp）
 * @param buttonGap 迷你播放条与两侧按钮之间的间距（dp）
 */
internal fun Modifier.horizontalMiniPlayerFrame(
    progressProvider: () -> Float,
    horizontalPadding: Dp = 20.dp,
    buttonSize: Dp = 54.dp,
    buttonGap: Dp = 10.dp
): Modifier = horizontalChromeFrame(horizontalPadding).layout { measurable, constraints ->
    val insetPx = ((buttonSize + buttonGap).toPx() * progressProvider().coerceIn(0f, 1f)).roundToInt()
    val horizontalInset = insetPx * 2
    val childMaxWidth = (constraints.maxWidth - horizontalInset).coerceAtLeast(0)
    val childMinWidth = (constraints.minWidth - horizontalInset).coerceAtLeast(0).coerceAtMost(childMaxWidth)
    val placeable = measurable.measure(
        constraints.copy(minWidth = childMinWidth, maxWidth = childMaxWidth)
    )
    layout(
        width = constraints.constrainWidth(placeable.width + horizontalInset),
        height = placeable.height
    ) {
        placeable.placeRelative(insetPx, 0)
    }
}
