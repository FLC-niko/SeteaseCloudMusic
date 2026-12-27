package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MineLayoutPolicyTest {

    @Test
    fun layoutModeMatchesHomeAndRadioAcrossAllWindowSizes() {
        // 手机竖屏
        assertEquals(MineLayoutMode.COMPACT_PORTRAIT, computeMineLayoutMetrics(393.dp, 850.dp).mode)
        assertEquals(MineLayoutMode.COMPACT_PORTRAIT, computeMineLayoutMetrics(560.dp, 760.dp).mode)

        // 平板竖屏 / 大折叠竖屏
        assertEquals(MineLayoutMode.TABLET_PORTRAIT, computeMineLayoutMetrics(768.dp, 1024.dp).mode)
        assertEquals(MineLayoutMode.TABLET_PORTRAIT, computeMineLayoutMetrics(800.dp, 1280.dp).mode)
        assertEquals(MineLayoutMode.TABLET_PORTRAIT, computeMineLayoutMetrics(851.dp, 883.dp).mode)

        // 平板横屏 / 方屏 / 折叠展开横屏
        assertEquals(MineLayoutMode.TABLET_LANDSCAPE, computeMineLayoutMetrics(760.dp, 560.dp).mode)
        assertEquals(MineLayoutMode.TABLET_LANDSCAPE, computeMineLayoutMetrics(1024.dp, 768.dp).mode)
        assertEquals(MineLayoutMode.TABLET_LANDSCAPE, computeMineLayoutMetrics(1280.dp, 800.dp).mode)

        // 手机横屏 / 矮分屏
        assertEquals(MineLayoutMode.PHONE_LANDSCAPE, computeMineLayoutMetrics(850.dp, 393.dp).mode)
        assertEquals(MineLayoutMode.PHONE_LANDSCAPE, computeMineLayoutMetrics(915.dp, 412.dp).mode)
        assertEquals(MineLayoutMode.PHONE_LANDSCAPE, computeMineLayoutMetrics(560.dp, 360.dp).mode)
    }

    @Test
    fun landscapeUsesTwoPanesAndTabletPortraitCapsSingleColumnWidth() {
        val phonePortrait = computeMineLayoutMetrics(393.dp, 850.dp)
        assertFalse(phonePortrait.isTwoPane)
        assertFalse(phonePortrait.useLargeHeroCards)
        assertEquals(Dp.Unspecified, phonePortrait.contentMaxWidth)

        val tabletPortrait = computeMineLayoutMetrics(800.dp, 1280.dp)
        assertFalse(tabletPortrait.isTwoPane)
        assertTrue(tabletPortrait.useLargeHeroCards)
        assertEquals(760.dp, tabletPortrait.contentMaxWidth)

        val tabletLandscape = computeMineLayoutMetrics(1280.dp, 800.dp)
        assertTrue(tabletLandscape.isTwoPane)
        assertTrue(tabletLandscape.useLargeHeroCards)
        assertFalse(tabletLandscape.compactCards)
        assertTrue(tabletLandscape.leftPaneWidth in 310.dp..420.dp)
        assertTrue(tabletLandscape.rightPaneWidth >= 700.dp)

        // 更高的平板横屏下，头像与「我喜欢的音乐」封面随视口高度同步放大
        val tallerTabletLandscape = computeMineLayoutMetrics(1366.dp, 920.dp)
        assertTrue(tallerTabletLandscape.largeAvatarSize > tabletLandscape.largeAvatarSize)
        assertTrue(tallerTabletLandscape.largeLikedCoverSize > tabletLandscape.largeLikedCoverSize)

        val phoneLandscape = computeMineLayoutMetrics(850.dp, 393.dp)
        assertTrue(phoneLandscape.isTwoPane)
        assertFalse(phoneLandscape.useLargeHeroCards)
        assertTrue(phoneLandscape.compactCards)
        assertTrue(phoneLandscape.leftPaneWidth in 236.dp..336.dp)
        assertTrue(phoneLandscape.rightPaneWidth >= 420.dp)
        assertTrue(phoneLandscape.rowCoverSize < phonePortrait.rowCoverSize)
    }
}
