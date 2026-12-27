package com.example.seteasecloudmusic.feature.radio.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.classifyScreenLayoutMode

/**
 * 电台页全宽画廊流尺寸参数：
 * 全部横滑模块通栏延展至屏幕物理右缘（彻底消除双列中缝截断），
 * 在平板与横屏下通过「与歌单封面等大的宽幅榜单卡 + 1.52:1 横滑氛围宽卡」拉开大屏视觉节奏。
 */
@Immutable
internal data class RadioLayoutMetrics(
    val mode: ScreenLayoutMode,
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
    val mode = classifyScreenLayoutMode(safeW, safeH)

    return when (mode) {
        ScreenLayoutMode.TABLET_LANDSCAPE -> {
            val extraWide = safeW >= 1080.dp
            val squareSize = if (extraWide) 180.dp else 172.dp
            // 排行榜左图与下方歌单封面严格等大，右侧仅留紧凑 Top 3 歌名列
            val toplistSongsWidth = if (extraWide) 172.dp else 164.dp
            RadioLayoutMetrics(
                mode = mode,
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

        ScreenLayoutMode.TABLET_PORTRAIT -> {
            val squareSize = 168.dp
            RadioLayoutMetrics(
                mode = mode,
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

        ScreenLayoutMode.PHONE_LANDSCAPE -> {
            val squareSize = 138.dp
            RadioLayoutMetrics(
                mode = mode,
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

        ScreenLayoutMode.COMPACT_PORTRAIT -> RadioLayoutMetrics(mode = mode)
    }
}
