package com.example.seteasecloudmusic.feature.radio.presentation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioLayoutPolicyTest {

    @Test
    fun layoutModeMatchesHomePolicyAcrossAllWindowSizes() {
        // 手机竖屏
        assertEquals(RadioLayoutMode.COMPACT_PORTRAIT, computeRadioLayoutMetrics(393.dp, 850.dp).mode)
        assertEquals(RadioLayoutMode.COMPACT_PORTRAIT, computeRadioLayoutMetrics(560.dp, 760.dp).mode)

        // 平板竖屏 / 大折叠竖屏
        assertEquals(RadioLayoutMode.TABLET_PORTRAIT, computeRadioLayoutMetrics(768.dp, 1024.dp).mode)
        assertEquals(RadioLayoutMode.TABLET_PORTRAIT, computeRadioLayoutMetrics(800.dp, 1280.dp).mode)
        assertEquals(RadioLayoutMode.TABLET_PORTRAIT, computeRadioLayoutMetrics(851.dp, 883.dp).mode)

        // 平板横屏 / 方屏 / 折叠展开横屏
        assertEquals(RadioLayoutMode.TABLET_LANDSCAPE, computeRadioLayoutMetrics(760.dp, 560.dp).mode)
        assertEquals(RadioLayoutMode.TABLET_LANDSCAPE, computeRadioLayoutMetrics(1024.dp, 768.dp).mode)
        assertEquals(RadioLayoutMode.TABLET_LANDSCAPE, computeRadioLayoutMetrics(1280.dp, 800.dp).mode)

        // 手机横屏 / 矮分屏
        assertEquals(RadioLayoutMode.PHONE_LANDSCAPE, computeRadioLayoutMetrics(850.dp, 393.dp).mode)
        assertEquals(RadioLayoutMode.PHONE_LANDSCAPE, computeRadioLayoutMetrics(915.dp, 412.dp).mode)
        assertEquals(RadioLayoutMode.PHONE_LANDSCAPE, computeRadioLayoutMetrics(560.dp, 360.dp).mode)
    }

    @Test
    fun planBEnablesWideToplistAndWideHorizontalMoodCardsOnTabletAndLandscapeOnly() {
        val phonePortrait = computeRadioLayoutMetrics(393.dp, 850.dp)
        assertFalse(phonePortrait.useWideToplistCard)
        assertFalse(phonePortrait.useWideMoodCard)

        val tabletPortrait = computeRadioLayoutMetrics(800.dp, 1280.dp)
        assertTrue(tabletPortrait.useWideToplistCard)
        assertEquals(tabletPortrait.squareCardSize, tabletPortrait.toplistWideCardHeight)
        assertTrue(tabletPortrait.toplistWideCardWidth - tabletPortrait.toplistWideCardHeight <= 160.dp)
        assertTrue(tabletPortrait.useWideMoodCard)

        val tabletLandscape43 = computeRadioLayoutMetrics(1024.dp, 768.dp)
        assertTrue(tabletLandscape43.useWideToplistCard)
        assertEquals(tabletLandscape43.squareCardSize, tabletLandscape43.toplistWideCardHeight)
        assertTrue(tabletLandscape43.useWideMoodCard)

        val tabletLandscape1610 = computeRadioLayoutMetrics(1280.dp, 800.dp)
        assertTrue(tabletLandscape1610.useWideToplistCard)
        assertEquals(tabletLandscape1610.squareCardSize, tabletLandscape1610.toplistWideCardHeight)
        assertTrue(tabletLandscape1610.useWideMoodCard)

        val phoneLandscape = computeRadioLayoutMetrics(850.dp, 393.dp)
        assertTrue(phoneLandscape.useWideToplistCard)
        assertEquals(phoneLandscape.squareCardSize, phoneLandscape.toplistWideCardHeight)
        assertTrue(phoneLandscape.useWideMoodCard)
        // 手机横屏使用更紧凑的卡片尺度，提升矮屏视野
        assertTrue(phoneLandscape.squareCardSize < phonePortrait.squareCardSize)
        assertTrue(tabletLandscape1610.squareCardSize > tabletPortrait.squareCardSize)
    }
}
