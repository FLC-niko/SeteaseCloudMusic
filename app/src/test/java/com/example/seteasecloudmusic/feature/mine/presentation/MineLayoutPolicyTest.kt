package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveLayoutDefaults
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MineLayoutPolicyTest {

    @Test
    fun landscapeUsesTwoPanesAndTabletPortraitCapsSingleColumnWidth() {
        val phonePortrait = computeMineLayoutMetrics(393.dp, 850.dp)
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, phonePortrait.mode)
        assertFalse(phonePortrait.isTwoPane)
        assertFalse(phonePortrait.useLargeHeroCards)
        assertEquals(Dp.Unspecified, phonePortrait.contentMaxWidth)

        val tabletPortrait = computeMineLayoutMetrics(800.dp, 1280.dp)
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, tabletPortrait.mode)
        assertFalse(tabletPortrait.isTwoPane)
        assertTrue(tabletPortrait.useLargeHeroCards)
        assertEquals(AdaptiveLayoutDefaults.PortraitReadingMaxWidth, tabletPortrait.contentMaxWidth)

        val tabletLandscape = computeMineLayoutMetrics(1280.dp, 800.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, tabletLandscape.mode)
        assertTrue(tabletLandscape.isTwoPane)
        assertTrue(tabletLandscape.useLargeHeroCards)
        assertFalse(tabletLandscape.compactCards)
        assertTrue(tabletLandscape.leftPaneWidth in 310.dp..420.dp)
        assertTrue(tabletLandscape.rightPaneWidth >= 700.dp)

        // 更高的平板横屏下，头像尺寸随可视高度同步放大
        val tallerTabletLandscape = computeMineLayoutMetrics(1366.dp, 920.dp)
        assertTrue(tallerTabletLandscape.largeAvatarSize > tabletLandscape.largeAvatarSize)

        val phoneLandscape = computeMineLayoutMetrics(850.dp, 393.dp)
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertTrue(phoneLandscape.isTwoPane)
        assertFalse(phoneLandscape.useLargeHeroCards)
        assertTrue(phoneLandscape.compactCards)
        assertTrue(phoneLandscape.leftPaneWidth in 236.dp..336.dp)
        assertTrue(phoneLandscape.rightPaneWidth >= 420.dp)
        assertTrue(phoneLandscape.rowCoverSize < phonePortrait.rowCoverSize)
    }
}
