package com.example.seteasecloudmusic.feature.radio.presentation

import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioLayoutPolicyTest {

    @Test
    fun planBEnablesWideToplistAndWideHorizontalMoodCardsOnTabletAndLandscapeOnly() {
        val phonePortrait = computeRadioLayoutMetrics(393.dp, 850.dp)
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, phonePortrait.mode)
        assertFalse(phonePortrait.useWideToplistCard)
        assertFalse(phonePortrait.useWideMoodCard)

        val tabletPortrait = computeRadioLayoutMetrics(800.dp, 1280.dp)
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, tabletPortrait.mode)
        assertTrue(tabletPortrait.useWideToplistCard)
        assertEquals(tabletPortrait.squareCardSize, tabletPortrait.toplistWideCardHeight)
        assertTrue(tabletPortrait.toplistWideCardWidth - tabletPortrait.toplistWideCardHeight <= 160.dp)
        assertTrue(tabletPortrait.useWideMoodCard)

        val tabletLandscape43 = computeRadioLayoutMetrics(1024.dp, 768.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, tabletLandscape43.mode)
        assertTrue(tabletLandscape43.useWideToplistCard)
        assertEquals(tabletLandscape43.squareCardSize, tabletLandscape43.toplistWideCardHeight)
        assertTrue(tabletLandscape43.useWideMoodCard)

        val tabletLandscape1610 = computeRadioLayoutMetrics(1280.dp, 800.dp)
        assertTrue(tabletLandscape1610.useWideToplistCard)
        assertEquals(tabletLandscape1610.squareCardSize, tabletLandscape1610.toplistWideCardHeight)
        assertTrue(tabletLandscape1610.useWideMoodCard)

        val phoneLandscape = computeRadioLayoutMetrics(850.dp, 393.dp)
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertTrue(phoneLandscape.useWideToplistCard)
        assertEquals(phoneLandscape.squareCardSize, phoneLandscape.toplistWideCardHeight)
        assertTrue(phoneLandscape.useWideMoodCard)
        // 手机横屏使用更紧凑的卡片尺度，平板横屏卡片尺度最大
        assertTrue(phoneLandscape.squareCardSize < phonePortrait.squareCardSize)
        assertTrue(tabletLandscape1610.squareCardSize > tabletPortrait.squareCardSize)
    }
}
