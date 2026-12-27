package com.example.seteasecloudmusic.feature.search.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveLayoutDefaults
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.classifyScreenLayoutMode

/**
 * 搜索页在四档 [ScreenLayoutMode] 下的专属排版参数：
 * - 横屏最佳结果采用双栏（左：相关搜索胶囊 + 艺人/专辑/歌单小卡或紧凑行，右：单列歌曲）；
 * - 竖屏（平板与手机）统一采用单栏（顶部相关搜索胶囊 → 实体横滑小卡 → 歌曲列表），平板居中限宽 760dp。
 */
@Immutable
internal data class SearchLayoutMetrics(
    val mode: ScreenLayoutMode,
    val contentMaxWidth: Dp = AdaptiveLayoutDefaults.WideContentMaxWidth,
    val singleColumnMaxWidth: Dp = 900.dp,
    val tabsMaxWidth: Dp = AdaptiveLayoutDefaults.WideContentMaxWidth,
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
    val mode = classifyScreenLayoutMode(safeW, safeH)

    return when (mode) {
        ScreenLayoutMode.TABLET_LANDSCAPE -> {
            val effectiveW = minOf(safeW, AdaptiveLayoutDefaults.WideContentMaxWidth)
            val leftW = effectiveW * 0.39f
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                singleColumnMaxWidth = 920.dp,
                tabsMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                useTwoPaneBestResults = true,
                leftPaneFraction = 0.39f,
                leftEntityGridColumns = if (leftW >= 320.dp) 2 else 1,
                gridMinCellWidth = 160.dp
            )
        }

        ScreenLayoutMode.TABLET_PORTRAIT -> {
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.PortraitReadingMaxWidth,
                singleColumnMaxWidth = AdaptiveLayoutDefaults.PortraitReadingMaxWidth,
                tabsMaxWidth = AdaptiveLayoutDefaults.PortraitReadingMaxWidth,
                useTwoPaneBestResults = false,
                portraitEntityShelfCardWidth = 136.dp,
                gridMinCellWidth = 156.dp
            )
        }

        ScreenLayoutMode.PHONE_LANDSCAPE -> {
            SearchLayoutMetrics(
                mode = mode,
                contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                singleColumnMaxWidth = 880.dp,
                tabsMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
                useTwoPaneBestResults = true,
                leftPaneFraction = 0.40f,
                leftEntityGridColumns = 1,
                gridMinCellWidth = 136.dp
            )
        }

        ScreenLayoutMode.COMPACT_PORTRAIT -> {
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
