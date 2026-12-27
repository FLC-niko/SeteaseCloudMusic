package com.example.seteasecloudmusic.core.ui.adaptive

import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.feature.main.navigation.computeInlineBottomBarMetrics
import com.example.seteasecloudmusic.feature.main.navigation.computeInlineExpandedTabsWidth
import com.example.seteasecloudmusic.feature.main.navigation.computeInlineMiniPlayerInsets
import com.example.seteasecloudmusic.feature.main.navigation.computeInlineMiniPlayerLiftY
import com.example.seteasecloudmusic.feature.main.navigation.computeSymmetricInlineEdgePadding
import org.junit.Assert.*
import org.junit.Test

class AdaptiveWindowPolicyTest {
    @Test fun bottomFloatingDockReplacesSideRailAcrossAllWindowSizes() {
        val compactWindows = listOf(
            AdaptiveWindowInfo(393.dp, 850.dp),
            AdaptiveWindowInfo(443.dp, 970.dp),
            AdaptiveWindowInfo(460.dp, 760.dp),
            AdaptiveWindowInfo(560.dp, 760.dp)
        )
        compactWindows.forEach { info ->
            assertFalse(info.useNavigationRail)
            assertFalse(info.useInlineBottomBar)
        }

        // 平板横竖屏、折叠屏展开态与所有手机横屏统一使用底部单行悬浮控制栏，不再启用右侧边栏
        val inlineBarWindows = listOf(
            AdaptiveWindowInfo(851.dp, 883.dp),
            AdaptiveWindowInfo(800.dp, 1280.dp),
            AdaptiveWindowInfo(850.dp, 420.dp),
            AdaptiveWindowInfo(760.dp, 560.dp),
            AdaptiveWindowInfo(883.dp, 852.dp),
            AdaptiveWindowInfo(1280.dp, 800.dp),
            AdaptiveWindowInfo(850.dp, 393.dp),
            AdaptiveWindowInfo(850.dp, 280.dp),
            AdaptiveWindowInfo(560.dp, 360.dp),
            AdaptiveWindowInfo(520.dp, 320.dp)
        )
        inlineBarWindows.forEach { info ->
            assertFalse(info.useNavigationRail)
            assertTrue(info.useInlineBottomBar)
        }
    }

    @Test fun compactPhoneLandscapeInlineBottomBarKeepsMinimumMiniPlayerWidth() {
        val phoneMetrics = computeInlineBottomBarMetrics(windowWidth = 850.dp)
        assertEquals(20.dp, phoneMetrics.horizontalMargin)
        assertEquals(880.dp, phoneMetrics.maxBarWidth)
        // 左侧摄像头挖孔 44.dp、右侧 0.dp 时，两端对称留白均为 64.dp（与左侧内容 44 + 20 对齐且相对整屏对称）
        assertEquals(64.dp, computeSymmetricInlineEdgePadding(44.dp, 0.dp, phoneMetrics.horizontalMargin))
        assertEquals(64.dp, computeSymmetricInlineEdgePadding(0.dp, 44.dp, phoneMetrics.horizontalMargin))

        val compactMetrics = computeInlineBottomBarMetrics(windowWidth = 520.dp)
        assertEquals(20.dp, compactMetrics.horizontalMargin)
        val totalDockWidth = 520.dp - compactMetrics.horizontalMargin * 2
        val (start, end) = computeInlineMiniPlayerInsets(totalDockWidth, compactMetrics, compactProgress = 0f, searchProgress = 0f)
        val miniWidth = totalDockWidth - start - end
        assertTrue("Compact landscape mini player width ($miniWidth) must respect minimum width", miniWidth >= compactMetrics.minMiniPlayerWidth)
    }

    @Test fun inlineBottomBarMetricsKeepConsistentGapsAndWidenMiniPlayerOnCollapse() {
        val tabletMetrics = computeInlineBottomBarMetrics(windowWidth = 1280.dp)
        assertEquals(20.dp, tabletMetrics.horizontalMargin)
        assertEquals(48.dp, tabletMetrics.barHeight)
        assertEquals(14.dp, tabletMetrics.itemGap)

        val totalDockWidth = 880.dp
        val tabsWidth = computeInlineExpandedTabsWidth(totalDockWidth, tabletMetrics)
        val (expandedStart, expandedEnd) = computeInlineMiniPlayerInsets(
            totalDockWidth = totalDockWidth,
            metrics = tabletMetrics,
            compactProgress = 0f,
            searchProgress = 0f
        )
        assertEquals(tabsWidth + tabletMetrics.itemGap, expandedStart)
        assertEquals(tabletMetrics.barHeight + tabletMetrics.itemGap, expandedEnd)
        val expandedMiniWidth = totalDockWidth - expandedStart - expandedEnd
        assertTrue("Expanded mini player should stay roomy", expandedMiniWidth >= tabletMetrics.minMiniPlayerWidth)

        // 列表滚动收起左侧 Tab 胶囊后，迷你播放条向左延展补位且与两端保持 14.dp 间距
        val (compactStart, compactEnd) = computeInlineMiniPlayerInsets(
            totalDockWidth = totalDockWidth,
            metrics = tabletMetrics,
            compactProgress = 1f,
            searchProgress = 0f
        )
        assertEquals(tabletMetrics.barHeight + tabletMetrics.itemGap, compactStart)
        assertEquals(tabletMetrics.barHeight + tabletMetrics.itemGap, compactEnd)
        val compactMiniWidth = totalDockWidth - compactStart - compactEnd
        assertTrue("Mini player should widen when tabs collapse", compactMiniWidth > expandedMiniWidth)

        // 搜索展开时迷你播放条水平铺满并抬升至搜索栏正上方
        val (searchStart, searchEnd) = computeInlineMiniPlayerInsets(
            totalDockWidth = totalDockWidth,
            metrics = tabletMetrics,
            compactProgress = 0f,
            searchProgress = 1f
        )
        assertEquals(0.dp, searchStart)
        assertEquals(0.dp, searchEnd)
        assertEquals(0.dp, computeInlineMiniPlayerLiftY(tabletMetrics, 0f))
        assertEquals(-(tabletMetrics.barHeight + tabletMetrics.searchLiftGap), computeInlineMiniPlayerLiftY(tabletMetrics, 1f))
    }

    @Test fun inlineBottomBarReservesMinimumMiniPlayerWidthAtNarrowestWideBreakpoint() {
        val metrics = computeInlineBottomBarMetrics(windowWidth = 600.dp, fontScale = 1.5f)
        assertEquals(20.dp, metrics.horizontalMargin)
        val totalDockWidth = 600.dp - metrics.horizontalMargin * 2
        val (start, end) = computeInlineMiniPlayerInsets(totalDockWidth, metrics, compactProgress = 0f, searchProgress = 0f)
        val miniWidth = totalDockWidth - start - end
        assertTrue("Mini player width ($miniWidth) must respect minimum width", miniWidth >= metrics.minMiniPlayerWidth)
    }

    @Test fun detailsUseTwoPanesOnlyForTabletAndUnfoldedContentSizes() {
        val window = AdaptiveWindowInfo(1280.dp, 800.dp)
        assertFalse(window.showDetailAlongside(false, 1280.dp, 800.dp))
        // 平板横屏、方屏与折叠展开横屏走双栏
        assertTrue(window.showDetailAlongside(true, 1280.dp, 800.dp))
        assertTrue(window.showDetailAlongside(true, 1024.dp, 768.dp))
        assertTrue(window.showDetailAlongside(true, 883.dp, 851.dp))
        assertTrue(window.showDetailAlongside(true, 800.dp, 800.dp))
        // 中折叠展开横屏扣完侧栏（约 676x560.dp）支持双栏
        assertTrue(window.showDetailAlongside(true, 676.dp, 560.dp))
        // 平板竖屏、大折叠竖屏、窄屏与矮手机横屏保持单栏不挤压
        assertFalse(window.showDetailAlongside(true, 800.dp, 1280.dp))
        assertFalse(window.showDetailAlongside(true, 768.dp, 1024.dp))
        assertFalse(window.showDetailAlongside(true, 851.dp, 883.dp))
        assertFalse(window.showDetailAlongside(true, 640.dp, 883.dp))
        assertFalse(window.showDetailAlongside(true, 850.dp, 420.dp))
        assertFalse(window.showDetailAlongside(true, 851.dp, 280.dp))
    }

    @Test fun playerLayoutModeMapsEveryDeviceFormFactorUniquely() {
        // 所有竖屏（手机、大/中折叠外屏、中/大折叠展开竖屏、平板竖屏）统一走自适应竖屏布局
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(393.dp, 850.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(443.dp, 970.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(460.dp, 760.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(560.dp, 760.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(851.dp, 883.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(800.dp, 1280.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PORTRAIT, AdaptiveWindowInfo(768.dp, 1024.dp).playerLayoutMode)

        // 手机横屏 / 折叠外屏横屏 / 矮分屏走紧凑双栏横屏布局
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(850.dp, 393.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(915.dp, 412.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(970.dp, 443.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.PHONE_LANDSCAPE, AdaptiveWindowInfo(850.dp, 280.dp).playerLayoutMode)

        // 中/大折叠展开横屏、方屏平板与平板横屏走大屏横屏布局
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(760.dp, 560.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(883.dp, 852.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(800.dp, 800.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1024.dp, 600.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1024.dp, 768.dp).playerLayoutMode)
        assertEquals(PlayerLayoutMode.TABLET_LANDSCAPE, AdaptiveWindowInfo(1280.dp, 800.dp).playerLayoutMode)
    }

    @Test fun screenLayoutModeClassifiesAllDeviceFormFactorsUniquely() {
        // 手机竖屏 / 折叠外屏竖屏
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, classifyScreenLayoutMode(393.dp, 850.dp))
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, classifyScreenLayoutMode(443.dp, 970.dp))
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, classifyScreenLayoutMode(560.dp, 760.dp))

        // 平板竖屏 / 大折叠展开竖屏
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, classifyScreenLayoutMode(768.dp, 1024.dp))
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, classifyScreenLayoutMode(800.dp, 1280.dp))
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, classifyScreenLayoutMode(851.dp, 883.dp))

        // 平板横屏 / 方屏 / 中大折叠展开横屏
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(760.dp, 560.dp))
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(800.dp, 800.dp))
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(883.dp, 852.dp))
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(1024.dp, 600.dp))
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(1024.dp, 768.dp))
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, classifyScreenLayoutMode(1280.dp, 800.dp))

        // 手机横屏 / 矮分屏
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, classifyScreenLayoutMode(850.dp, 393.dp))
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, classifyScreenLayoutMode(915.dp, 412.dp))
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, classifyScreenLayoutMode(850.dp, 280.dp))
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, classifyScreenLayoutMode(560.dp, 360.dp))
    }
}
