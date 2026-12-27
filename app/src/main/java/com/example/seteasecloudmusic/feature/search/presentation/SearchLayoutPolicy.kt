package com.example.seteasecloudmusic.feature.search.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 搜索页自适应布局模式，与首页/电台/我的页保持一致的四档窗口判定。 */
internal enum class SearchLayoutMode {
    /** 手机竖屏与折叠外屏竖屏：全宽单栏（顶部建议胶囊 + 实体横滑小卡 + 歌曲列表）。 */
    COMPACT_PORTRAIT,
    /** 平板竖屏与大折叠竖屏：居中限宽 760dp 单栏（顶部建议胶囊 + 实体横滑卡 + 歌曲列表），不再硬拆双栏。 */
    TABLET_PORTRAIT,
    /** 平板横屏及折叠展开横屏/方屏：左栏建议胶囊 + 2 列实体小卡，右栏歌曲列表。 */
    TABLET_LANDSCAPE,
    /** 手机横屏及矮分屏：左栏建议胶囊 + 紧凑实体行/小卡，右栏歌曲列表。 */
    PHONE_LANDSCAPE
}

@Immutable
internal data class SearchLayoutMetrics(
    val mode: SearchLayoutMode,
    val contentMaxWidth: Dp = 1280.dp,
    val singleColumnMaxWidth: Dp = 900.dp,
    val tabsMaxWidth: Dp = 1280.dp,
    val useTwoPaneBestResults: Boolean = false,
    val leftPaneFraction: Float = 0.38f,
    val leftEntityGridColumns: Int = 2,
    val portraitEntityShelfCardWidth: Dp = 136.dp,
    val gridMinCellWidth: Dp = 160.dp
)

internal fun computeSearchLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp
): SearchLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)

    val mode = when {
        safeW >= 760.dp && safeH >= 540.dp && safeW >= safeH -> SearchLayoutMode.TABLET_LANDSCAPE
        safeW >= 600.dp && safeH > safeW -> SearchLayoutMode.TABLET_PORTRAIT
        safeW > safeH && safeW >= 540.dp -> SearchLayoutMode.PHONE_LANDSCAPE
        else -> SearchLayoutMode.COMPACT_PORTRAIT
    }

    return when (mode) {
        SearchLayoutMode.TABLET_LANDSCAPE -> {
            val effectiveW = minOf(safeW, 1280.dp)
            val leftW = effectiveW * 0.39f
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = 1280.dp,
                singleColumnMaxWidth = 920.dp,
                tabsMaxWidth = 1280.dp,
                useTwoPaneBestResults = true,
                leftPaneFraction = 0.39f,
                leftEntityGridColumns = if (leftW >= 320.dp) 2 else 1,
                gridMinCellWidth = 160.dp
            )
        }

        SearchLayoutMode.TABLET_PORTRAIT -> {
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = 760.dp,
                singleColumnMaxWidth = 760.dp,
                tabsMaxWidth = 760.dp,
                useTwoPaneBestResults = false,
                portraitEntityShelfCardWidth = 136.dp,
                gridMinCellWidth = 156.dp
            )
        }

        SearchLayoutMode.PHONE_LANDSCAPE -> {
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = 1280.dp,
                singleColumnMaxWidth = 880.dp,
                tabsMaxWidth = 1280.dp,
                useTwoPaneBestResults = true,
                leftPaneFraction = 0.40f,
                leftEntityGridColumns = 1,
                gridMinCellWidth = 136.dp
            )
        }

        SearchLayoutMode.COMPACT_PORTRAIT -> {
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = Dp.Unspecified,
                singleColumnMaxWidth = Dp.Unspecified,
                tabsMaxWidth = Dp.Unspecified,
                useTwoPaneBestResults = false,
                portraitEntityShelfCardWidth = 116.dp,
                gridMinCellWidth = 160.dp
            )
        }
    }
}
