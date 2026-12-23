package com.example.seteasecloudmusic.feature.player.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AmllTabletPlayerTest {

    @Test
    fun orientationFollowsAmllWidthLessThanHeightRule() {
        assertTrue(resolveAmllTabletIsVertical(800f, 1280f))
        assertTrue(resolveAmllTabletIsVertical(768f, 1024f))
        assertTrue(resolveAmllTabletIsVertical(851f, 883f))
        assertFalse(resolveAmllTabletIsVertical(1280f, 800f))
        assertFalse(resolveAmllTabletIsVertical(1024f, 768f))
        assertFalse(resolveAmllTabletIsVertical(883f, 852f))
        assertFalse(resolveAmllTabletIsVertical(800f, 800f))
    }

    @Test
    fun horizontalMetricsMatchAmllColumnsCoverSizeAndCenterShift() {
        val m = computeAmllHorizontalMetrics(widthDp = 1280f, heightDp = 800f)
        // 0.45fr / 0.55fr
        assertEquals(1280f * 0.45f, m.infoSideWidthDp, 0.01f)
        assertEquals(1280f * 0.55f, m.playerSideWidthDp, 0.01f)
        // min(45vh, 38vw) = min(360, 486.4) = 360dp
        assertEquals(360f, m.columnWidthDp, 0.01f)
        // 显示歌词时居中于左栏，隐藏歌词时平移至整屏正中（对应 AMLL --hide-lyric-left: 61.111111%）
        assertEquals(m.infoSideWidthDp * 0.5f, m.infoCenterXShownDp, 0.01f)
        assertEquals(640f, m.infoCenterXHiddenDp, 0.01f)
        val shiftFraction = (m.infoCenterXHiddenDp - m.infoCenterXShownDp) / m.infoSideWidthDp
        assertEquals(0.611111f, shiftFraction, 0.0001f)
        // 常规屏歌词右侧留白 8%
        assertEquals(m.playerSideWidthDp * 0.08f, m.lyricEndPaddingDp, 0.01f)
        assertEquals(32f, m.bottomBarHorizontalPaddingDp, 0.01f)
    }

    @Test
    fun horizontalMetricsScaleForExtraLargeAndProtectCompactTablets() {
        val xl = computeAmllHorizontalMetrics(widthDp = 1920f, heightDp = 1200f)
        // 高度 > 1000dp 时使用 min(50vh, 38vw) = min(600, 729.6) = 600dp
        assertEquals(600f, xl.columnWidthDp, 0.01f)
        // 超大屏歌词右侧留白 15%
        assertEquals(xl.playerSideWidthDp * 0.15f, xl.lyricEndPaddingDp, 0.01f)
        assertEquals(56f, xl.bottomBarHorizontalPaddingDp, 0.01f)

        val compact = computeAmllHorizontalMetrics(widthDp = 1024f, heightDp = 600f)
        assertTrue(compact.isCompactHeight)
        // 紧凑高度平板仍保留足够控制栏高度，封面不挤压控制区
        assertTrue(compact.columnWidthDp <= 244f)
        assertTrue(compact.columnWidthDp >= 160f)
    }

    @Test
    fun verticalMetricsMatchAmllMarginsSmallCoverAndLyricAnchor() {
        val m = computeAmllVerticalMetrics(widthDp = 800f, heightDp = 1280f)
        assertEquals(48f, m.sidePaddingDp, 0.01f)
        assertEquals(96f, m.smallCoverSizeDp, 0.01f)
        assertEquals(0.22f, m.lyricAlignFraction, 0.001f)
        assertEquals(20f, m.bigInfoVerticalPaddingDp, 0.01f)
        assertEquals(28f, m.volumeBottomPaddingDp, 0.01f)
        assertTrue(m.lyricFontSizeSp in 30f..44f)

        val compact = computeAmllVerticalMetrics(widthDp = 768f, heightDp = 780f)
        assertEquals(12f, compact.bigInfoVerticalPaddingDp, 0.01f)
        assertEquals(16f, compact.volumeBottomPaddingDp, 0.01f)
    }

    @Test
    fun centeredLyricScrollOffsetAccountsForTopContentPadding() {
        // topPadding = anchor = 250px, 单行歌词高 64px：
        // scrollOffset = 250 - 250 + 32 = 32px，实际顶部 = 250 - 32 = 218px，中心 = 218 + 32 = 250px
        val singleOffset = computeCenteredLyricScrollOffsetPx(
            topPaddingPx = 250,
            anchorOffsetPx = 250,
            itemHeightPx = 64
        )
        assertEquals(32, singleOffset)
        assertEquals(250, (250 - singleOffset) + 64 / 2)

        // 双行换行歌词高 120px：中心仍严格落在 250px（封面中线）
        val multiOffset = computeCenteredLyricScrollOffsetPx(
            topPaddingPx = 250,
            anchorOffsetPx = 250,
            itemHeightPx = 120
        )
        assertEquals(60, multiOffset)
        assertEquals(250, (250 - multiOffset) + 120 / 2)
    }

    @Test
    fun duetOppositePaddingAppliesFifteenPercentOnlyWhenDuetExists() {
        assertEquals(0f, computeDuetOppositePaddingDp(maxWidthDp = 393f, hasDuetLine = false), 0.001f)
        assertEquals(393f * 0.15f, computeDuetOppositePaddingDp(maxWidthDp = 393f, hasDuetLine = true), 0.001f)
        assertEquals(700f * 0.15f, computeDuetOppositePaddingDp(maxWidthDp = 700f, hasDuetLine = true), 0.001f)
    }

    @Test
    fun lyricEdgeFadeScalesAtTenPercentWithSafeClamps() {
        assertEquals(24f, computeLyricEdgeFadeDp(180f, isBottom = false), 0.001f)
        assertEquals(46.2f, computeLyricEdgeFadeDp(462f, isBottom = false), 0.001f)
        assertEquals(72f, computeLyricEdgeFadeDp(1000f, isBottom = false), 0.001f)
        assertEquals(28f, computeLyricEdgeFadeDp(200f, isBottom = true), 0.001f)
        assertEquals(46.2f, computeLyricEdgeFadeDp(462f, isBottom = true), 0.001f)
        assertEquals(84f, computeLyricEdgeFadeDp(1200f, isBottom = true), 0.001f)
    }

    @Test
    fun lyricLineTargetAlphaMatchesFocusHierarchy() {
        assertEquals(1.0f, computeLyricLineTargetAlpha(0, manualBrowseActive = false), 0.001f)
        assertEquals(0.22f, computeLyricLineTargetAlpha(-1, manualBrowseActive = false), 0.001f)
        assertEquals(0.14f, computeLyricLineTargetAlpha(-2, manualBrowseActive = false), 0.001f)
        assertEquals(0.32f, computeLyricLineTargetAlpha(1, manualBrowseActive = false), 0.001f)
        assertEquals(0.24f, computeLyricLineTargetAlpha(2, manualBrowseActive = false), 0.001f)
        assertEquals(0.18f, computeLyricLineTargetAlpha(3, manualBrowseActive = false), 0.001f)
        assertEquals(0.14f, computeLyricLineTargetAlpha(4, manualBrowseActive = false), 0.001f)
        assertEquals(0.54f, computeLyricLineTargetAlpha(2, manualBrowseActive = true), 0.001f)
    }

    @Test
    fun backdropScrimMatchesOriginalGradientStops() {
        assertEquals(0.14f, computeBackdropScrimBaseAlpha(0f), 0.0001f)
        assertEquals(0.10f, computeBackdropScrimBaseAlpha(0.45f), 0.0001f)
        assertEquals(0.24f, computeBackdropScrimBaseAlpha(0.78f), 0.0001f)
        assertEquals(0.42f, computeBackdropScrimBaseAlpha(1f), 0.0001f)
    }
}
