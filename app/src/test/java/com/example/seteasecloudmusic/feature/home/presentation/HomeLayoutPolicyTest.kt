package com.example.seteasecloudmusic.feature.home.presentation

import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.components.computePosterWallGridMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutPolicyTest {

    @Test
    fun layoutModeMapsAllDeviceOrientationsUniquely() {
        // 手机竖屏 / 折叠外屏竖屏
        assertEquals(HomeLayoutMode.COMPACT_PORTRAIT, computeHomeLayoutMetrics(393.dp, 850.dp).mode)
        assertEquals(HomeLayoutMode.COMPACT_PORTRAIT, computeHomeLayoutMetrics(443.dp, 970.dp).mode)
        assertEquals(HomeLayoutMode.COMPACT_PORTRAIT, computeHomeLayoutMetrics(560.dp, 760.dp).mode)

        // 平板竖屏 / 大折叠展开竖屏
        assertEquals(HomeLayoutMode.TABLET_PORTRAIT, computeHomeLayoutMetrics(768.dp, 1024.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_PORTRAIT, computeHomeLayoutMetrics(800.dp, 1280.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_PORTRAIT, computeHomeLayoutMetrics(851.dp, 883.dp).mode)

        // 平板横屏 / 方屏 / 中大折叠展开横屏
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(760.dp, 560.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(800.dp, 800.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(883.dp, 852.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(1024.dp, 600.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(1024.dp, 768.dp).mode)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, computeHomeLayoutMetrics(1280.dp, 800.dp).mode)

        // 手机横屏 / 矮分屏
        assertEquals(HomeLayoutMode.PHONE_LANDSCAPE, computeHomeLayoutMetrics(850.dp, 393.dp).mode)
        assertEquals(HomeLayoutMode.PHONE_LANDSCAPE, computeHomeLayoutMetrics(915.dp, 412.dp).mode)
        assertEquals(HomeLayoutMode.PHONE_LANDSCAPE, computeHomeLayoutMetrics(850.dp, 280.dp).mode)
        assertEquals(HomeLayoutMode.PHONE_LANDSCAPE, computeHomeLayoutMetrics(560.dp, 360.dp).mode)
    }

    @Test
    fun tabletLandscapeBalancesLeftPosterAndRightPlaylistShelfWithoutDeadSpace() {
        // 4:3 平板横屏（1024x768）：左每日推荐 + 右上精选/右下推荐歌单
        val pad43 = computeHomeLayoutMetrics(1024.dp, 768.dp)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, pad43.mode)
        assertTrue(pad43.leftPosterWidth in 340.dp..420.dp)
        assertTrue(pad43.rightColumnWidth >= 560.dp)
        // 右栏 5 张推荐歌单总宽大于右栏宽度，避免右侧大面积留白
        val fiveCardsTotal43 = pad43.bigCardWidth * 5 + pad43.bigCardSpacing * 4 + pad43.horizontalMargin
        assertTrue(
            "5 playlist cards ($fiveCardsTotal43) should naturally fill right column (${pad43.rightColumnWidth})",
            fiveCardsTotal43 > pad43.rightColumnWidth
        )

        // 16:10 平板横屏（1280x800）：左栏限宽 460dp，右栏 5 张卡自然填满并微滑
        val pad1610 = computeHomeLayoutMetrics(1280.dp, 800.dp)
        assertEquals(HomeLayoutMode.TABLET_LANDSCAPE, pad1610.mode)
        assertTrue(pad1610.leftPosterWidth <= 460.dp)
        assertTrue(pad1610.rightColumnWidth >= 740.dp)
        val fiveCardsTotal1610 = pad1610.bigCardWidth * 5 + pad1610.bigCardSpacing * 4 + pad1610.horizontalMargin
        assertTrue(
            "5 playlist cards ($fiveCardsTotal1610) should fill right column (${pad1610.rightColumnWidth})",
            fiveCardsTotal1610 > pad1610.rightColumnWidth
        )
    }

    @Test
    fun tabletPortraitKeepsBannerHeightBoundedForEditorialScroll() {
        val portrait = computeHomeLayoutMetrics(800.dp, 1280.dp)
        assertEquals(HomeLayoutMode.TABLET_PORTRAIT, portrait.mode)
        assertTrue(portrait.tabletPortraitBannerHeight in 240.dp..288.dp)
    }

    @Test
    fun scrollingPosterWallCoversRotatedViewportAcrossAllAspectRatios() {
        val cases = listOf(
            353.dp to 327.dp, // 手机竖屏近方形
            380.dp to 550.dp, // 平板横屏纵幅海报墙
            276.dp to 520.dp, // 折叠屏展开横屏窄纵幅
            760.dp to 270.dp, // 平板竖屏宽幅横条
            320.dp to 280.dp  // 手机横屏左栏
        )
        cases.forEach { (w, h) ->
            val cycleCount = 4
            val grid = computePosterWallGridMetrics(w, h, cycleCount)
            assertTrue("colCount must be odd and >= 5", grid.colCount >= 5 && grid.colCount % 2 == 1)
            val canvasWidth = grid.colWidth.value * grid.colCount
            val requiredWidth = w.value * 0.8660254f + h.value * 0.5f
            assertTrue(
                "Canvas width ($canvasWidth) must cover rotated $w x $h (need $requiredWidth)",
                canvasWidth >= requiredWidth
            )
            // 扣除奇偶列 2 个周期的平移余量后，剩余对称高度仍须覆盖旋转视口高度
            val safeSymmetricHeight = grid.colWidth.value * cycleCount * (grid.totalRepetitions - 2)
            val requiredHeight = w.value * 0.5f + h.value * 0.8660254f
            assertTrue(
                "Safe vertical span ($safeSymmetricHeight) must cover rotated $w x $h (need $requiredHeight)",
                safeSymmetricHeight >= requiredHeight
            )
        }
    }
}
