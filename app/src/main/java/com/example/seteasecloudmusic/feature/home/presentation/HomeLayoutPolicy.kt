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
    val favoriteCoverSize: Dp = 54.dp,
    val favoriteRowVerticalPadding: Dp = 8.dp,
    val rightSectionGap: Dp = 18.dp,
    val bigCardWidth: Dp = 160.dp,
    val bigCardHeight: Dp = 215.dp,
    val bigCardSpacing: Dp = 14.dp
)

/**
 * 计算首页各形态尺寸：
 * - [ScreenLayoutMode.TABLET_LANDSCAPE]：左栏独立放「每日推荐」纵幅大海报（占 39%，上限 460dp），
 *   右栏上放「专属精选」、下放 5 张「推荐歌单」，使 5 张卡刚好铺满右栏并微滑、无右侧大块留白；
 * - [ScreenLayoutMode.TABLET_PORTRAIT]：单列画报流，顶部横幅海报墙限高 240~288dp 避免首屏压占过多；
 * - [ScreenLayoutMode.PHONE_LANDSCAPE]：上排左海报 + 右精选等高同步，下排通栏推荐歌单；
 * - [ScreenLayoutMode.COMPACT_PORTRAIT]：经典单列全宽。
 */
internal fun computeHomeLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp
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
            // 高度 <= 780dp（如 4:3 平板横屏）收紧行距与卡高，让整页在一屏内稳稳停在悬浮底栏上方
            val compactHeight = safeH <= 780.dp
            HomeLayoutMetrics(
                mode = mode,
                horizontalMargin = horizontalMargin,
                columnGap = columnGap,
                leftPosterWidth = leftWidth,
                rightColumnWidth = rightWidth,
                minSyncedPosterHeight = if (compactHeight) 440.dp else 480.dp,
                posterTopOffset = 6.dp,
                favoriteCoverSize = if (compactHeight) 50.dp else 54.dp,
                favoriteRowVerticalPadding = if (compactHeight) 6.dp else 8.dp,
                rightSectionGap = if (compactHeight) 14.dp else 20.dp,
                bigCardWidth = when {
                    safeW >= 1160.dp -> 160.dp
                    safeW >= 920.dp -> 152.dp
                    else -> 144.dp
                },
                bigCardHeight = if (compactHeight) 200.dp else 212.dp,
                bigCardSpacing = if (safeW >= 1000.dp) 14.dp else 12.dp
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
