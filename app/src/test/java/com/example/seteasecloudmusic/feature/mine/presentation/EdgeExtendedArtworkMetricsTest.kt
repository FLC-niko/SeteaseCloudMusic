package com.example.seteasecloudmusic.feature.mine.presentation

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeExtendedArtworkMetricsTest {

    @Test fun splitLandscapeMetricsAnchorTopLeftAndExtendRightAndBottom() {
        val tablet1280 = computeSplitFullCoverMetrics(
            containerWidth = 1280.dp,
            containerHeight = 800.dp,
            bottomInset = 96.dp
        )
        assertEquals(0.dp, tablet1280.artworkLeft)
        assertEquals(0.dp, tablet1280.artworkTop)
        assertFalse(tablet1280.extendLeft)
        assertFalse(tablet1280.extendTop)
        assertTrue(tablet1280.extendRight)
        assertTrue(tablet1280.extendBottom)
        assertTrue("Artwork should be spacious on 1280x800 tablet", tablet1280.artworkSize >= 480.dp)
        assertTrue("Artwork must leave room for title/play/bottom dock", tablet1280.artworkSize <= 548.dp)
        assertTrue(tablet1280.rightSpread >= 320.dp)
        assertTrue(tablet1280.bottomSpread >= 220.dp)

        val tablet1024 = computeSplitFullCoverMetrics(
            containerWidth = 1024.dp,
            containerHeight = 768.dp,
            bottomInset = 96.dp
        )
        assertEquals(0.dp, tablet1024.artworkLeft)
        assertEquals(0.dp, tablet1024.artworkTop)
        assertTrue("Artwork on 1024x768 should align with left pane", tablet1024.artworkSize in 400.dp..460.dp)
    }

    @Test fun portraitWideMetricsCenterArtworkAndExtendLeftRightBottom() {
        val tabletPortrait = computePortraitWideFullCoverMetrics(
            containerWidth = 800.dp,
            artworkSize = 528.dp
        )
        assertEquals(528.dp, tabletPortrait.artworkSize)
        assertEquals(136.dp, tabletPortrait.artworkLeft)
        assertEquals(0.dp, tabletPortrait.artworkTop)
        assertTrue(tabletPortrait.extendLeft)
        assertTrue(tabletPortrait.extendRight)
        assertTrue(tabletPortrait.extendBottom)
        assertFalse(tabletPortrait.extendTop)
        assertEquals(tabletPortrait.leftSpread, tabletPortrait.rightSpread)
        assertTrue(tabletPortrait.leftSpread >= 160.dp)
    }

    @Test fun phonePortraitMetricsSpanFullWidthAndExtendBottomOnly() {
        val phonePortrait = computePhonePortraitFullCoverMetrics(containerWidth = 393.dp)
        assertEquals(393.dp, phonePortrait.artworkSize)
        assertEquals(0.dp, phonePortrait.artworkLeft)
        assertEquals(0.dp, phonePortrait.artworkTop)
        assertFalse(phonePortrait.extendLeft)
        assertFalse(phonePortrait.extendRight)
        assertFalse(phonePortrait.extendTop)
        assertTrue(phonePortrait.extendBottom)
        assertEquals(136.dp, phonePortrait.bottomSpread)
    }
}
