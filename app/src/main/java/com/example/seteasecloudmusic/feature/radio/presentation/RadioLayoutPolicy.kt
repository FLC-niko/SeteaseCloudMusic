package com.example.seteasecloudmusic.feature.radio.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 电台页自适应布局模式，与首页保持完全一致的窗口形态划分。 */
internal enum class RadioLayoutMode {
    /** 手机竖屏与折叠外屏竖屏：经典全宽单列与方形横滑卡。 */
    COMPACT_PORTRAIT,
    /** 平板竖屏与展开态大屏竖屏：全宽画廊流 + 等高大封面宽幅榜单卡 + 宽幅横滑心情卡。 */
    TABLET_PORTRAIT,
    /** 平板横屏及折叠屏展开横屏/方屏：全宽画廊流 + 等高大封面宽幅榜单卡 + 宽幅横滑心情卡。 */
    TABLET_LANDSCAPE,
    /** 手机横屏及矮分屏：全宽紧凑画廊流 + 等高紧凑宽幅榜单卡 + 紧凑宽幅横滑心情卡。 */
    PHONE_LANDSCAPE
}

/**
 * 电台页方案 B 尺寸与版式参数：
 * 彻底取消双列硬拆分导致的中缝截断，全部横滑模块通栏延展至屏幕物理右边缘，
 * 并通过「与歌单封面等大的宽幅榜单卡 + 1.52:1 宽幅横滑心情卡」建立大屏杂志节奏。
 */
@Immutable
internal data class RadioLayoutMetrics(
    val mode: RadioLayoutMode,
    val horizontalMargin: Dp = 20.dp,
    val sectionTopPadding: Dp = 26.dp,
    val firstSectionTopPadding: Dp = 12.dp,
    val cardSpacing: Dp = 12.dp,
    val squareCardSize: Dp = 160.dp,
    val roamCardWidth: Dp = 160.dp,
    val roamCardHeight: Dp = 204.dp,
    val singerAvatarSize: Dp = 76.dp,
    val singerItemWidth: Dp = 80.dp,
    val singerSpacing: Dp = 14.dp,
    val followedCardWidth: Dp = 296.dp,
    val followedCardHeight: Dp = 112.dp,
    val useWideToplistCard: Boolean = false,
    val toplistWideCardWidth: Dp = 336.dp,
    val toplistWideCardHeight: Dp = 172.dp,
    val useWideMoodCard: Boolean = false,
    val moodWideCardWidth: Dp = 248.dp
)

internal fun computeRadioLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp
): RadioLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)

    val mode = when {
        safeW >= 760.dp && safeH >= 540.dp && safeW >= safeH -> RadioLayoutMode.TABLET_LANDSCAPE
        safeW >= 600.dp && safeH > safeW -> RadioLayoutMode.TABLET_PORTRAIT
        safeW > safeH && safeW >= 540.dp -> RadioLayoutMode.PHONE_LANDSCAPE
        else -> RadioLayoutMode.COMPACT_PORTRAIT
    }

    return when (mode) {
        RadioLayoutMode.TABLET_LANDSCAPE -> {
            val extraWide = safeW >= 1080.dp
            val squareSize = if (extraWide) 180.dp else 172.dp
            val toplistSongsWidth = if (extraWide) 172.dp else 164.dp
            RadioLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                sectionTopPadding = 30.dp,
                firstSectionTopPadding = 14.dp,
                cardSpacing = 16.dp,
                squareCardSize = squareSize,
                roamCardWidth = squareSize,
                roamCardHeight = if (extraWide) 220.dp else 214.dp,
                singerAvatarSize = if (extraWide) 92.dp else 86.dp,
                singerItemWidth = if (extraWide) 98.dp else 92.dp,
                singerSpacing = 18.dp,
                followedCardWidth = if (extraWide) 348.dp else 324.dp,
                followedCardHeight = 120.dp,
                useWideToplistCard = true,
                toplistWideCardWidth = squareSize + toplistSongsWidth,
                toplistWideCardHeight = squareSize,
                useWideMoodCard = true,
                moodWideCardWidth = if (extraWide) 264.dp else 248.dp
            )
        }

        RadioLayoutMode.TABLET_PORTRAIT -> {
            val squareSize = 168.dp
            RadioLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                sectionTopPadding = 28.dp,
                firstSectionTopPadding = 14.dp,
                cardSpacing = 14.dp,
                squareCardSize = squareSize,
                roamCardWidth = squareSize,
                roamCardHeight = 212.dp,
                singerAvatarSize = 84.dp,
                singerItemWidth = 90.dp,
                singerSpacing = 16.dp,
                followedCardWidth = 324.dp,
                followedCardHeight = 116.dp,
                useWideToplistCard = true,
                toplistWideCardWidth = squareSize + 156.dp,
                toplistWideCardHeight = squareSize,
                useWideMoodCard = true,
                moodWideCardWidth = 236.dp
            )
        }

        RadioLayoutMode.PHONE_LANDSCAPE -> {
            val squareSize = 138.dp
            RadioLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                sectionTopPadding = 20.dp,
                firstSectionTopPadding = 10.dp,
                cardSpacing = 12.dp,
                squareCardSize = squareSize,
                roamCardWidth = 148.dp,
                roamCardHeight = 196.dp,
                singerAvatarSize = 68.dp,
                singerItemWidth = 74.dp,
                singerSpacing = 14.dp,
                followedCardWidth = 284.dp,
                followedCardHeight = 104.dp,
                useWideToplistCard = true,
                toplistWideCardWidth = squareSize + 148.dp,
                toplistWideCardHeight = squareSize,
                useWideMoodCard = true,
                moodWideCardWidth = 204.dp
            )
        }

        RadioLayoutMode.COMPACT_PORTRAIT -> {
            RadioLayoutMetrics(
                mode = mode,
                horizontalMargin = 20.dp,
                sectionTopPadding = 26.dp,
                firstSectionTopPadding = 12.dp,
                cardSpacing = 12.dp,
                squareCardSize = 160.dp,
                roamCardWidth = 160.dp,
                roamCardHeight = 204.dp,
                singerAvatarSize = 76.dp,
                singerItemWidth = 80.dp,
                singerSpacing = 14.dp,
                followedCardWidth = 296.dp,
                followedCardHeight = 112.dp,
                useWideToplistCard = false,
                useWideMoodCard = false
            )
        }
    }
}
