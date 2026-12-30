package com.example.seteasecloudmusic.feature.artist.presentation

import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ArtistLayoutPolicyTest {

    @Test
    fun tabletLandscapePortraitAndPhoneLandscape_allUseWideShowcaseLayout() {
        val tabletLandscape = computeArtistLayoutMetrics(contentWidth = 1180.dp, contentHeight = 820.dp)
        assertEquals(ScreenLayoutMode.TABLET_LANDSCAPE, tabletLandscape.mode)
        assertTrue(tabletLandscape.useWideShowcaseLayout)
        assertEquals(3, tabletLandscape.topSongsRowsPerColumn)
        assertEquals(4, tabletLandscape.releaseSheetGridColumns)
        // 平板横屏 Hero + 间距 + 首排（约 228dp）应落到屏底附近，不提前漏出专辑行且给写真更多空间
        assertTrue(tabletLandscape.heroHeight >= 540.dp)
        assertTrue(tabletLandscape.heroHeight + tabletLandscape.sectionGap + 228.dp <= 820.dp)

        val tabletPortrait = computeArtistLayoutMetrics(contentWidth = 768.dp, contentHeight = 1024.dp)
        assertEquals(ScreenLayoutMode.TABLET_PORTRAIT, tabletPortrait.mode)
        assertTrue(tabletPortrait.useWideShowcaseLayout)
        assertEquals(3, tabletPortrait.topSongsRowsPerColumn)
        assertEquals(3, tabletPortrait.releaseSheetGridColumns)
        // 平板竖屏拉高写真至接近方图比例，完整保留人物头像并将下方内容顺延下移
        assertTrue(tabletPortrait.heroHeight >= 640.dp)

        val phoneLandscape = computeArtistLayoutMetrics(contentWidth = 844.dp, contentHeight = 390.dp)
        assertEquals(ScreenLayoutMode.PHONE_LANDSCAPE, phoneLandscape.mode)
        assertTrue(phoneLandscape.useWideShowcaseLayout)
        assertEquals(3, phoneLandscape.topSongsRowsPerColumn)
        assertTrue(phoneLandscape.heroHeight < tabletLandscape.heroHeight)
    }

    @Test
    fun phonePortrait_usesCompactPortraitLayoutWithLatestReleaseCard() {
        val phonePortrait = computeArtistLayoutMetrics(contentWidth = 412.dp, contentHeight = 915.dp)
        assertEquals(ScreenLayoutMode.COMPACT_PORTRAIT, phonePortrait.mode)
        assertFalse(phonePortrait.useWideShowcaseLayout)
        assertEquals(5, phonePortrait.topSongsRowsPerColumn)
        assertEquals(2, phonePortrait.releaseSheetGridColumns)
    }

    @Test
    fun formatReleaseDateAndTrackCount_matchAppleMusicFormatting() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val album = ArtistAlbum(
            id = 1L,
            title = "纯妹妹2.0巡回演唱会LIVE专辑",
            coverUrl = null,
            publishYear = 2026,
            trackCount = 22,
            publishTimeMs = cal.timeInMillis
        )
        assertEquals("2026年12月20日", formatReleaseDate(album))
        assertEquals("22 首歌可用", formatReleaseTrackCount(album))

        val yearOnly = ArtistAlbum(
            id = 2L,
            title = "单曲",
            coverUrl = null,
            publishYear = 2025,
            trackCount = null,
            rawType = "Single"
        )
        assertEquals("2025年", formatReleaseDate(yearOnly))
        assertEquals("Single", formatReleaseTrackCount(yearOnly))
    }
}
