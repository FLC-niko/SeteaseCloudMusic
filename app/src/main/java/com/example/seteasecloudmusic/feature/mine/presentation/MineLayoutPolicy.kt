package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 「我的」页自适应布局模式，与首页/电台页保持完全一致的四档窗口判定。 */
internal enum class MineLayoutMode {
    /** 手机竖屏与折叠外屏竖屏：经典单列全宽。 */
    COMPACT_PORTRAIT,
    /** 平板竖屏与大折叠展开竖屏：居中限宽单列，顶部资料卡与红心卡 50/50 并排，下方单列紧凑歌单列表。 */
    TABLET_PORTRAIT,
    /** 平板横屏及折叠屏展开横屏/方屏：左栏资料卡与红心卡，右栏分段栏与单列紧凑歌单列表。 */
    TABLET_LANDSCAPE,
    /** 手机横屏及矮分屏：与平板横屏同源的紧凑左右双栏（左精简资料+红心，右单列紧凑列表）。 */
    PHONE_LANDSCAPE
}

/** 「我的」页各窗口形态下的尺寸、列宽与紧凑度参数。 */
@Immutable
internal data class MineLayoutMetrics(
    val mode: MineLayoutMode,
    val contentMaxWidth: Dp = 1280.dp,
    val horizontalMargin: Dp = 20.dp,
    val isTwoPane: Boolean = false,
    val leftPaneWidth: Dp = 0.dp,
    val rightPaneWidth: Dp = 0.dp,
    val paneGap: Dp = 24.dp,
    val useLargeHeroCards: Boolean = false,
    val largeAvatarSize: Dp = 116.dp,
    val largeLikedCoverSize: Dp = 216.dp,
    val compactCards: Boolean = false,
    val tabsBarHeight: Dp = 50.dp,
    val rowCoverSize: Dp = 56.dp,
    val rowVerticalPadding: Dp = 11.dp
)

internal fun computeMineLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp,
    topInset: Dp = 114.dp,
    bottomInset: Dp = 92.dp
): MineLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)

    val mode = when {
        safeW >= 760.dp && safeH >= 540.dp && safeW >= safeH -> MineLayoutMode.TABLET_LANDSCAPE
        safeW >= 600.dp && safeH > safeW -> MineLayoutMode.TABLET_PORTRAIT
        safeW > safeH && safeW >= 540.dp -> MineLayoutMode.PHONE_LANDSCAPE
        else -> MineLayoutMode.COMPACT_PORTRAIT
    }

    return when (mode) {
        MineLayoutMode.TABLET_LANDSCAPE -> {
            val effectiveW = minOf(safeW, 1280.dp)
            val horizontalMargin = 20.dp
            val paneGap = if (effectiveW >= 1000.dp) 28.dp else 24.dp
            val innerW = (effectiveW - horizontalMargin * 2 - paneGap).coerceAtLeast(1.dp)
            val leftW = (innerW * 0.37f).coerceIn(310.dp, 420.dp)
            val rightW = (innerW - leftW).coerceAtLeast(280.dp)
            val isShortTablet = safeH <= 620.dp

            // 依据真实顶栏与底栏留白计算左栏可视高度，保证两张大卡刚好占满屏幕且不滚动、不被底栏遮挡。
            val visibleLeftHeight = (safeH - topInset - bottomInset).coerceAtLeast(320.dp)
            val cardsGap = 16.dp
            val pairBudget = (visibleLeftHeight - cardsGap).coerceAtLeast(280.dp)
            val profileChrome = 148.dp
            val likedChrome = 86.dp
            val avatarSize = ((pairBudget * 0.44f) - profileChrome).coerceIn(88.dp, 132.dp)
            val estimatedProfileHeight = profileChrome + avatarSize
            val maxCoverByWidth = (leftW - 36.dp).coerceAtLeast(140.dp)
            val likedCoverSize = minOf(
                maxCoverByWidth,
                (pairBudget - estimatedProfileHeight - likedChrome).coerceIn(136.dp, 260.dp)
            )

            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = 1280.dp,
                horizontalMargin = horizontalMargin,
                isTwoPane = true,
                leftPaneWidth = leftW,
                rightPaneWidth = rightW,
                paneGap = paneGap,
                useLargeHeroCards = !isShortTablet,
                largeAvatarSize = avatarSize,
                largeLikedCoverSize = likedCoverSize,
                compactCards = isShortTablet,
                tabsBarHeight = 48.dp,
                rowCoverSize = 52.dp,
                rowVerticalPadding = 10.dp
            )
        }

        MineLayoutMode.TABLET_PORTRAIT -> {
            val avatarSize = (safeH * 0.115f).coerceIn(116.dp, 136.dp)
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = 760.dp,
                horizontalMargin = 20.dp,
                isTwoPane = false,
                paneGap = 16.dp,
                useLargeHeroCards = true,
                largeAvatarSize = avatarSize,
                largeLikedCoverSize = 210.dp,
                compactCards = false,
                tabsBarHeight = 48.dp,
                rowCoverSize = 54.dp,
                rowVerticalPadding = 10.dp
            )
        }

        MineLayoutMode.PHONE_LANDSCAPE -> {
            val effectiveW = minOf(safeW, 1280.dp)
            val horizontalMargin = 20.dp
            val paneGap = 20.dp
            val innerW = (effectiveW - horizontalMargin * 2 - paneGap).coerceAtLeast(1.dp)
            val leftW = (innerW * 0.39f).coerceIn(236.dp, 336.dp)
            val rightW = (innerW - leftW).coerceAtLeast(220.dp)
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = 1280.dp,
                horizontalMargin = horizontalMargin,
                isTwoPane = true,
                leftPaneWidth = leftW,
                rightPaneWidth = rightW,
                paneGap = paneGap,
                useLargeHeroCards = false,
                compactCards = true,
                tabsBarHeight = 44.dp,
                rowCoverSize = 48.dp,
                rowVerticalPadding = 9.dp
            )
        }

        MineLayoutMode.COMPACT_PORTRAIT -> {
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = Dp.Unspecified,
                horizontalMargin = 20.dp,
                isTwoPane = false,
                useLargeHeroCards = false,
                compactCards = false,
                tabsBarHeight = 50.dp,
                rowCoverSize = 56.dp,
                rowVerticalPadding = 12.dp
            )
        }
    }
}
