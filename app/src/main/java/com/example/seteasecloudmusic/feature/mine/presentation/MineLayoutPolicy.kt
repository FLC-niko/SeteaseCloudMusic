package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveLayoutDefaults
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.classifyScreenLayoutMode

/** 「我的」页在四档 [ScreenLayoutMode] 下的专属排版参数。 */
@Immutable
internal data class MineLayoutMetrics(
    val mode: ScreenLayoutMode,
    val contentMaxWidth: Dp = AdaptiveLayoutDefaults.WideContentMaxWidth,
    val horizontalMargin: Dp = 20.dp,
    val isTwoPane: Boolean = false,
    val leftPaneWidth: Dp = 0.dp,
    val rightPaneWidth: Dp = 0.dp,
    val paneGap: Dp = 24.dp,
    val useLargeHeroCards: Boolean = false,
    val largeAvatarSize: Dp = 112.dp,
    val compactCards: Boolean = false,
    val tabsBarHeight: Dp = 50.dp,
    val rowCoverSize: Dp = 56.dp,
    val rowVerticalPadding: Dp = 12.dp
)

/**
 * 计算「我的」页布局尺寸：
 * - [ScreenLayoutMode.TABLET_LANDSCAPE]：左栏按真实顶底留白自适应头像尺寸，下方红心卡用 `weight(1f)` 吃满至底栏上方（零滚动、零遮挡），右栏为单列紧凑歌单列表；
 * - [ScreenLayoutMode.TABLET_PORTRAIT]：居中限宽 760dp，顶部资料大卡与红心大卡 50/50 等高并排，下方单列紧凑列表；
 * - [ScreenLayoutMode.PHONE_LANDSCAPE]：与平板横屏同源的紧凑左右双栏；
 * - [ScreenLayoutMode.COMPACT_PORTRAIT]：全宽单列。
 */
internal fun computeMineLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp,
    topInset: Dp = 114.dp,
    bottomInset: Dp = 92.dp
): MineLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)
    val mode = classifyScreenLayoutMode(safeW, safeH)

    return when (mode) {
        ScreenLayoutMode.TABLET_LANDSCAPE -> {
            val effectiveW = minOf(safeW, AdaptiveLayoutDefaults.WideContentMaxWidth)
            val horizontalMargin = 20.dp
            val paneGap = if (effectiveW >= 1000.dp) 28.dp else 24.dp
            val innerW = (effectiveW - horizontalMargin * 2 - paneGap).coerceAtLeast(1.dp)
            val leftW = (innerW * 0.37f).coerceIn(310.dp, 420.dp)
            val rightW = (innerW - leftW).coerceAtLeast(280.dp)
            val isShortTablet = safeH <= 620.dp

            // 资料大卡固定纵向开销（约 148dp：上下内边距 28 + 昵称/UID 52 + 间距 12 + 单行统计栏 56）；
            // 取可用高度约 44% 分配给资料卡并反推头像尺寸，其余空间留给下方「我喜欢的音乐」大卡自动撑满封面。
            val visibleLeftHeight = (safeH - topInset - bottomInset).coerceAtLeast(320.dp)
            val pairBudget = (visibleLeftHeight - 16.dp).coerceAtLeast(280.dp)
            val avatarSize = ((pairBudget * 0.44f) - 148.dp).coerceIn(88.dp, 132.dp)

            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                horizontalMargin = horizontalMargin,
                isTwoPane = true,
                leftPaneWidth = leftW,
                rightPaneWidth = rightW,
                paneGap = paneGap,
                useLargeHeroCards = !isShortTablet,
                largeAvatarSize = avatarSize,
                compactCards = isShortTablet,
                tabsBarHeight = 48.dp,
                rowCoverSize = 52.dp,
                rowVerticalPadding = 10.dp
            )
        }

        ScreenLayoutMode.TABLET_PORTRAIT -> {
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.PortraitReadingMaxWidth,
                paneGap = 16.dp,
                useLargeHeroCards = true,
                largeAvatarSize = (safeH * 0.115f).coerceIn(116.dp, 136.dp),
                tabsBarHeight = 48.dp,
                rowCoverSize = 54.dp,
                rowVerticalPadding = 10.dp
            )
        }

        ScreenLayoutMode.PHONE_LANDSCAPE -> {
            val effectiveW = minOf(safeW, AdaptiveLayoutDefaults.WideContentMaxWidth)
            val horizontalMargin = 20.dp
            val paneGap = 20.dp
            val innerW = (effectiveW - horizontalMargin * 2 - paneGap).coerceAtLeast(1.dp)
            val leftW = (innerW * 0.39f).coerceIn(236.dp, 336.dp)
            val rightW = (innerW - leftW).coerceAtLeast(220.dp)
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                horizontalMargin = horizontalMargin,
                isTwoPane = true,
                leftPaneWidth = leftW,
                rightPaneWidth = rightW,
                paneGap = paneGap,
                compactCards = true,
                tabsBarHeight = 44.dp,
                rowCoverSize = 48.dp,
                rowVerticalPadding = 9.dp
            )
        }

        ScreenLayoutMode.COMPACT_PORTRAIT -> {
            MineLayoutMetrics(
                mode = mode,
                contentMaxWidth = Dp.Unspecified
            )
        }
    }
}
