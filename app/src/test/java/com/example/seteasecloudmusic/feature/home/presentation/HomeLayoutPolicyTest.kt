package com.example.seteasecloudmusic.feature.home.presentation

import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.components.computePosterWallGridMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutPolicyTest {

    @Test
    fun tabletLandscapeBalancesLeftPosterAndRightPlaylistShelfWithoutDeadSpace() {
        // 4:3 平板横屏（1024x768）：左每日推荐 + 右上精选/右下推荐歌单
        val pad43 = computeHomeLayoutMetrics(1024.dp, 768.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, pad43.mode)
        assertTrue(pad43.leftPosterWidth in 340.dp..420.dp)
        assertTrue(pad43.rightColumnWidth >= 560.dp)
        val fiveCardsTotal43 = pad43.bigCardWidth * 5 + pad43.bigCardSpacing * 4 + pad43.horizontalMargin
        assertTrue(
            "5 playlist cards ($fiveCardsTotal43) should naturally fill right column (${pad43.rightColumnWidth})",
            fiveCardsTotal43 > pad43.rightColumnWidth
        )

        // 16:10 平板横屏（1280x800）：左栏限宽 460dp，右栏 5 张卡自然填满并微滑
        val pad1610 = computeHomeLayoutMetrics(1280.dp, 800.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, pad1610.mode)
        assertTrue(pad1610.leftPosterWidth <= 460.dp)
        assertTrue(pad1610.rightColumnWidth >= 740.dp)
        val fiveCardsTotal1610 = pad1610.bigCardWidth * 5 + pad1610.bigCardSpacing * 4 + pad1610.horizontalMargin
        assertTrue(
            "5 playlist cards ($fiveCardsTotal1610) should fill right column (${pad1610.rightColumnWidth})",
            fiveCardsTotal1610 > pad1610.rightColumnWidth
        )
    }

    @Test
    fun tabletLandscapeFitsViewportWithoutVerticalOverflowAcrossHeights() {
        val topInset = 106.dp
        val bottomInset = 96.dp
        val cases = listOf(
            Triple(800.dp, 540.dp, 2),
            Triple(851.dp, 640.dp, 3),
            Triple(1138.dp, 712.dp, 4),
            Triple(1024.dp, 768.dp, 4),
            Triple(1280.dp, 800.dp, 4),
            Triple(1366.dp, 900.dp, 4)
        )
        cases.forEach { (w, h, expectedRows) ->
            val metrics = computeHomeLayoutMetrics(w, h, topInset = topInset, bottomInset = bottomInset)
            assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, metrics.mode)
            assertTrue("Tablet landscape must opt into exact viewport fill", metrics.tabletFillViewportHeight)
            assertEquals("Row count for ${w}x${h}", expectedRows, metrics.favoriteRowsPerColumn)
            val availableSpread = (h - topInset - bottomInset).coerceAtLeast(320.dp)
            val headerOverhead = if (metrics.compactSectionHeaders) 68.dp else 88.dp
            val estimatedRows = (metrics.favoriteCoverSize + metrics.favoriteRowVerticalPadding * 2) * metrics.favoriteRowsPerColumn +
                0.5.dp * (metrics.favoriteRowsPerColumn - 1)
            val estimatedTotal = headerOverhead + estimatedRows + metrics.rightSectionGap + metrics.bigCardHeight
            assertTrue(
                "Estimated right column ($estimatedTotal) must fit inside available viewport ($availableSpread) for ${w}x${h}",
                estimatedTotal <= availableSpread + 0.5.dp
            )
            assertTrue(
                "Playlist card height (${metrics.bigCardHeight}) must stay within safe bounds for ${w}x${h}",
                metrics.bigCardHeight in metrics.minBigCardHeight..metrics.maxBigCardHeight
            )
        }
    }

    @Test
    fun tabletPortraitKeepsBannerHeightBoundedForEditorialScroll() {
        val portrait = computeHomeLayoutMetrics(800.dp, 1280.dp)
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, portrait.mode)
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
            val safeSymmetricHeight = grid.colWidth.value * cycleCount * (grid.totalRepetitions - 2)
            val requiredHeight = w.value * 0.5f + h.value * 0.8660254f
            assertTrue(
                "Safe vertical span ($safeSymmetricHeight) must cover rotated $w x $h (need $requiredHeight)",
                safeSymmetricHeight >= requiredHeight
            )
        }
    }
}
