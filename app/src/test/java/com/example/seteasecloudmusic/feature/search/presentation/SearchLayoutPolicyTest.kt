package com.example.seteasecloudmusic.feature.search.presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveLayoutDefaults
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLayoutPolicyTest {

    @Test
    fun portraitModesShareSingleColumnShelfAndLandscapeUsesTwoPaneBestResults() {
        val phonePortrait = computeSearchLayoutMetrics(393.dp, 850.dp)
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, phonePortrait.mode)
        assertFalse(phonePortrait.useTwoPaneBestResults)
        assertEquals(Dp.Unspecified, phonePortrait.singleColumnMaxWidth)
        assertEquals(116.dp, phonePortrait.portraitEntityShelfCardWidth)

        val tabletPortrait = computeSearchLayoutMetrics(800.dp, 1280.dp)
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, tabletPortrait.mode)
        assertFalse(tabletPortrait.useTwoPaneBestResults)
        assertEquals(AdaptiveLayoutDefaults.PortraitReadingMaxWidth, tabletPortrait.singleColumnMaxWidth)
        assertEquals(AdaptiveLayoutDefaults.PortraitReadingMaxWidth, tabletPortrait.tabsMaxWidth)
        assertTrue(tabletPortrait.portraitEntityShelfCardWidth > phonePortrait.portraitEntityShelfCardWidth)

        val tabletLandscape = computeSearchLayoutMetrics(1024.dp, 768.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, tabletLandscape.mode)
        assertTrue(tabletLandscape.useTwoPaneBestResults)
        assertEquals(2, tabletLandscape.leftEntityGridColumns)

        val phoneLandscape = computeSearchLayoutMetrics(850.dp, 393.dp)
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertTrue(phoneLandscape.useTwoPaneBestResults)
        assertEquals(1, phoneLandscape.leftEntityGridColumns)
    }
}
