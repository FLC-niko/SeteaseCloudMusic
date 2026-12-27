package com.example.seteasecloudmusic.feature.home.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 首页自适应布局模式，由可用内容区的真实宽高联合决定。 */
internal enum class HomeLayoutMode {
    /** 手机竖屏与折叠外屏竖屏：经典单列全宽。 */
    COMPACT_PORTRAIT,
    /** 平板竖屏与展开态大屏竖屏：宽幅限高海报墙 + 单列画报流。 */
    TABLET_PORTRAIT,
    /** 平板横屏及折叠屏展开横屏/方屏：左侧独立纵幅每日推荐海报，右侧上精选下歌单。 */
    TABLET_LANDSCAPE,
    /** 手机横屏及矮分屏：上排左海报右精选，下排通栏推荐歌单。 */
    PHONE_LANDSCAPE
}

/** 首页在各窗口形态下的尺寸与间距参数。 */
@Immutable
internal data class HomeLayoutMetrics(
    val mode: HomeLayoutMode,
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
 * 计算首页布局模式与尺寸参数：
 * - 平板横屏 / 展开方屏（`width >= 760.dp && height >= 540.dp && width >= height`）：
 *   左栏独立放「每日推荐」纵幅大海报，右栏上放「专属精选」、下放「推荐歌单」，整体顶底齐平并一屏均衡；
 * - 平板竖屏（`width >= 600.dp && height > width`）：
 *   单列画报流，顶部横幅限高海报墙不压标题，中下依次展开精选与全宽推荐歌单；
 * - 手机横屏 / 矮分屏（`width > height && width >= 540.dp`）：
 *   保持上排「左海报 + 右精选」、下排通栏「推荐歌单」，并精确同步高度避免海报墙溢出压标题；
 * - 手机竖屏（其余）：维持原有紧凑单列布局。
 */
internal fun computeHomeLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp
): HomeLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)

    val mode = when {
        safeW >= 760.dp && safeH >= 540.dp && safeW >= safeH -> HomeLayoutMode.TABLET_LANDSCAPE
        safeW >= 600.dp && safeH > safeW -> HomeLayoutMode.TABLET_PORTRAIT
        safeW > safeH && safeW >= 540.dp -> HomeLayoutMode.PHONE_LANDSCAPE
        else -> HomeLayoutMode.COMPACT_PORTRAIT
    }

    return when (mode) {
        HomeLayoutMode.TABLET_LANDSCAPE -> {
            val horizontalMargin = 20.dp
            val columnGap = if (safeW >= 1000.dp) 24.dp else 20.dp
            val usableWidth = (safeW - horizontalMargin - columnGap).coerceAtLeast(1.dp)
            val leftWidth = (usableWidth * 0.39f).coerceIn(260.dp, 460.dp)
            val rightWidth = (safeW - horizontalMargin - columnGap - leftWidth).coerceAtLeast(240.dp)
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

        HomeLayoutMode.TABLET_PORTRAIT -> {
            val bannerHeight = (safeH * 0.24f).coerceIn(240.dp, 288.dp)
            HomeLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                tabletPortraitBannerHeight = bannerHeight,
                bigCardWidth = 164.dp,
                bigCardHeight = 216.dp,
                bigCardSpacing = 14.dp
            )
        }

        HomeLayoutMode.PHONE_LANDSCAPE -> {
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

        HomeLayoutMode.COMPACT_PORTRAIT -> {
            HomeLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                bigCardWidth = 160.dp,
                bigCardHeight = 215.dp,
                bigCardSpacing = 14.dp
            )
        }
    }
}
