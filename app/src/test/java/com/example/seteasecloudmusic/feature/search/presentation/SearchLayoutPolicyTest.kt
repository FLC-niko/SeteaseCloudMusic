package com.example.seteasecloudmusic.feature.search.presentation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchLayoutPolicyTest {

    @Test
    fun layoutModeAlignsWithMainTabsAcrossAllWindowSizes() {
        assertEquals(SearchLayoutMode.COMPACT_PORTRAIT, computeSearchLayoutMetrics(393.dp, 850.dp).mode)
        assertEquals(SearchLayoutMode.TABLET_PORTRAIT, computeSearchLayoutMetrics(768.dp, 1024.dp).mode)
        assertEquals(SearchLayoutMode.TABLET_PORTRAIT, computeSearchLayoutMetrics(800.dp, 1280.dp).mode)
        assertEquals(SearchLayoutMode.TABLET_LANDSCAPE, computeSearchLayoutMetrics(1024.dp, 768.dp).mode)
        assertEquals(SearchLayoutMode.TABLET_LANDSCAPE, computeSearchLayoutMetrics(1280.dp, 800.dp).mode)
        assertEquals(SearchLayoutMode.PHONE_LANDSCAPE, computeSearchLayoutMetrics(850.dp, 393.dp).mode)
    }

    @Test
    fun tabletPortraitUsesCenteredSingleColumnAndLandscapeUsesCompactTwoPane() {
        val phonePortrait = computeSearchLayoutMetrics(393.dp, 850.dp)
        assertFalse(phonePortrait.useTwoPaneBestResults)
        assertEquals(Dp.Unspecified, phonePortrait.singleColumnMaxWidth)
        assertEquals(116.dp, phonePortrait.portraitEntityShelfCardWidth)

        val tabletPortrait = computeSearchLayoutMetrics(800.dp, 1280.dp)
        assertFalse(tabletPortrait.useTwoPaneBestResults)
        assertEquals(760.dp, tabletPortrait.singleColumnMaxWidth)
        assertEquals(760.dp, tabletPortrait.tabsMaxWidth)
        assertTrue(tabletPortrait.portraitEntityShelfCardWidth > phonePortrait.portraitEntityShelfCardWidth)

        val tabletLandscape = computeSearchLayoutMetrics(1024.dp, 768.dp)
        assertTrue(tabletLandscape.useTwoPaneBestResults)
        assertEquals(2, tabletLandscape.leftEntityGridColumns)

        val phoneLandscape = computeSearchLayoutMetrics(850.dp, 393.dp)
        assertTrue(phoneLandscape.useTwoPaneBestResults)
        assertEquals(1, phoneLandscape.leftEntityGridColumns)
    }
}
