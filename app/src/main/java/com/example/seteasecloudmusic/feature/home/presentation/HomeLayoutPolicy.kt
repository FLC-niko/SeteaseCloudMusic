package com.example.seteasecloudmusic.feature.home.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.classifyScreenLayoutMode

/** 首页在四档 [ScreenLayoutMode] 下的专属排版尺寸参数。 */
@Immutable
internal data class HomeLayoutMetrics(
    val mode: ScreenLayoutMode,
    val horizontalMargin: Dp = 20.dp,
    val columnGap: Dp = 24.dp,
    val leftPosterWidth: Dp = 0.dp,
    val rightColumnWidth: Dp = 0.dp,
    val tabletPortraitBannerHeight: Dp = 268.dp,
    val minSyncedPosterHeight: Dp = 260.dp,
    val posterTopOffset: Dp = 6.dp,
    val favoriteRowsPerColumn: Int = 4,
    val favoriteCoverSize: Dp = 54.dp,
    val favoriteRowVerticalPadding: Dp = 8.dp,
    val rightSectionGap: Dp = 18.dp,
    val minRightSectionGap: Dp = 10.dp,
    val bigCardWidth: Dp = 160.dp,
    val bigCardHeight: Dp = 215.dp,
    val minBigCardHeight: Dp = 168.dp,
    val maxBigCardHeight: Dp = 256.dp,
    val maxBigCardWidth: Dp = 196.dp,
    val bigCardSpacing: Dp = 14.dp,
    val compactSectionHeaders: Boolean = false,
    val tabletFillViewportHeight: Boolean = false
)

/**
 * 计算首页各形态尺寸：
 * - [ScreenLayoutMode.TABLET_LANDSCAPE]：左栏独立放「每日推荐」纵幅大海报（占 39%，上限 460dp），
 *   右栏上放「专属精选」、下放 5 张「推荐歌单」；结合真实顶底安全留白自适应行距与卡高，
 *   让整页刚好填满顶栏下方至悬浮底栏上方的可视高度，不产生多余上滑余量（下拉刷新仍可用）；
 * - [ScreenLayoutMode.TABLET_PORTRAIT]：单列画报流，顶部横幅海报墙限高 240~288dp 避免首屏压占过多；
 * - [ScreenLayoutMode.PHONE_LANDSCAPE]：上排左海报 + 右精选等高同步，下排通栏推荐歌单；
 * - [ScreenLayoutMode.COMPACT_PORTRAIT]：经典单列全宽。
 */
internal fun computeHomeLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp,
    topInset: Dp = 106.dp,
    bottomInset: Dp = 96.dp
): HomeLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)
    val mode = classifyScreenLayoutMode(safeW, safeH)

    return when (mode) {
        ScreenLayoutMode.TABLET_LANDSCAPE -> {
            val horizontalMargin = 20.dp
            val columnGap = if (safeW >= 1000.dp) 24.dp else 20.dp
            val usableWidth = (safeW - horizontalMargin - columnGap).coerceAtLeast(1.dp)
            val leftWidth = (usableWidth * 0.39f).coerceIn(260.dp, 460.dp)
            val rightWidth = (safeW - horizontalMargin - columnGap - leftWidth).coerceAtLeast(240.dp)

            val availableSpreadHeight = (safeH - topInset - bottomInset).coerceAtLeast(320.dp)
            val favoriteRows = when {
                availableSpreadHeight >= 490.dp -> 4
                availableSpreadHeight >= 420.dp -> 3
                else -> 2
            }
            // 按可用整页高度（490dp..690dp）平滑缩放封面与行距，兼顾小平板不溢出与大平板铺满无留白
            val heightT = ((availableSpreadHeight - 490.dp) / 200.dp).coerceIn(0f, 1f)
            val favoriteCoverSize = when (favoriteRows) {
                4 -> (46f + 14f * heightT).dp
                3 -> if (availableSpreadHeight >= 455.dp) 48.dp else 44.dp
                else -> 44.dp
            }
            val favoriteRowVerticalPadding = when (favoriteRows) {
                4 -> (4f + 6f * heightT).dp
                3 -> if (availableSpreadHeight >= 455.dp) 5.dp else 3.dp
                else -> 3.dp
            }
            val rightSectionGap = when (favoriteRows) {
                4 -> (12f + 12f * heightT).dp
                3 -> 12.dp
                else -> 10.dp
            }
            val minRightSectionGap = 10.dp
            val compactHeaders = availableSpreadHeight < 420.dp
            val estimatedHeadersHeight = if (compactHeaders) 68.dp else 88.dp
            val estimatedRowsHeight = (favoriteCoverSize + favoriteRowVerticalPadding * 2) * favoriteRows +
                0.5.dp * (favoriteRows - 1)
            val minBigCardHeight = if (compactHeaders) 152.dp else 168.dp
            val maxBigCardHeight = 256.dp
            val bigCardHeight = (availableSpreadHeight - estimatedHeadersHeight - estimatedRowsHeight - rightSectionGap)
                .coerceIn(minBigCardHeight, maxBigCardHeight)
            val baseCardWidth = when {
                safeW >= 1160.dp -> 160.dp
                safeW >= 920.dp -> 152.dp
                else -> 144.dp
            }
            val maxBigCardWidth = 196.dp
            val bigCardWidth = maxOf(
                baseCardWidth,
                (bigCardHeight * 0.75f).coerceIn(baseCardWidth, maxBigCardWidth)
            )
            HomeLayoutMetrics(
                mode = mode,
                horizontalMargin = horizontalMargin,
                columnGap = columnGap,
                leftPosterWidth = leftWidth,
                rightColumnWidth = rightWidth,
                minSyncedPosterHeight = availableSpreadHeight,
                posterTopOffset = if (compactHeaders) 2.dp else 6.dp,
                favoriteRowsPerColumn = favoriteRows,
                favoriteCoverSize = favoriteCoverSize,
                favoriteRowVerticalPadding = favoriteRowVerticalPadding,
                rightSectionGap = rightSectionGap,
                minRightSectionGap = minRightSectionGap,
                bigCardWidth = bigCardWidth,
                bigCardHeight = bigCardHeight,
                minBigCardHeight = minBigCardHeight,
                maxBigCardHeight = maxBigCardHeight,
                maxBigCardWidth = maxBigCardWidth,
                bigCardSpacing = if (safeW >= 1000.dp) 14.dp else 12.dp,
                compactSectionHeaders = compactHeaders,
                tabletFillViewportHeight = true
            )
        }

        ScreenLayoutMode.TABLET_PORTRAIT -> {
            HomeLayoutMetrics(
                mode = mode,
                tabletPortraitBannerHeight = (safeH * 0.24f).coerceIn(240.dp, 288.dp),
                bigCardWidth = 164.dp,
                bigCardHeight = 216.dp
            )
        }

        ScreenLayoutMode.PHONE_LANDSCAPE -> {
            val horizontalMargin = 20.dp
            val columnGap = 16.dp
            val usableWidth = (safeW - horizontalMargin - columnGap).coerceAtLeast(1.dp)
            val leftWidth = (usableWidth * 0.43f).coerceIn(200.dp, 360.dp)
            val rightWidth = (safeW - horizontalMargin - columnGap - leftWidth).coerceAtLeast(220.dp)
            HomeLayoutMetrics(
                mode = mode,
                horizontalMargin = horizontalMargin,
                columnGap = columnGap,
                leftPosterWidth = leftWidth,
                rightColumnWidth = rightWidth,
                minSyncedPosterHeight = 220.dp,
                posterTopOffset = 4.dp,
                favoriteCoverSize = 50.dp,
                favoriteRowVerticalPadding = 6.dp,
                bigCardWidth = 152.dp,
                bigCardHeight = 200.dp,
                bigCardSpacing = 12.dp
            )
        }

        ScreenLayoutMode.COMPACT_PORTRAIT -> HomeLayoutMetrics(mode = mode)
    }
}
