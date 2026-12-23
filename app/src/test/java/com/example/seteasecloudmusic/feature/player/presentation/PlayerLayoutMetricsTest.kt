package com.example.seteasecloudmusic.feature.player.presentation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLayoutMetricsTest {

    @Test
    fun portraitMetricsKeepPhonesAndOuterCoversFullWidthAndCenterTablets() {
        // 普通手机竖屏：保持 24dp 安全边距，不收窄
        val phone = computePortraitPlayerMetrics(widthDp = 393f, heightDp = 850f)
        assertFalse(phone.isTabletScale)
        assertEquals(393f, phone.contentFrameWidthDp, 0.01f)
        assertEquals(24f, phone.totalHorizontalPaddingDp, 0.01f)
        assertEquals(54f, phone.headerCoverSizeDp, 0.01f)
        assertEquals(30f, phone.lyricFontSizeSp, 0.01f)

        // 阔折叠/中折叠外屏竖屏（如 460dp）：同样保持 24dp 贴边，不变窄
        val midFoldOuter = computePortraitPlayerMetrics(widthDp = 460f, heightDp = 760f)
        assertFalse(midFoldOuter.isTabletScale)
        assertEquals(460f, midFoldOuter.contentFrameWidthDp, 0.01f)
        assertEquals(24f, midFoldOuter.totalHorizontalPaddingDp, 0.01f)

        // 中折叠展开内屏竖屏（560dp）：启用大屏字号与小封面，仍自然铺满宽度
        val midFoldInner = computePortraitPlayerMetrics(widthDp = 560f, heightDp = 760f)
        assertTrue(midFoldInner.isTabletScale)
        assertEquals(560f, midFoldInner.contentFrameWidthDp, 0.01f)
        assertEquals(24f, midFoldInner.totalHorizontalPaddingDp, 0.01f)
        assertEquals(72f, midFoldInner.headerCoverSizeDp, 0.01f)
        assertTrue(midFoldInner.lyricFontSizeSp in 32f..38f)

        // 平板竖屏（800x1280dp）：居中收束在 600dp 框架内，避免横向发胖
        val tablet = computePortraitPlayerMetrics(widthDp = 800f, heightDp = 1280f)
        assertTrue(tablet.isTabletScale)
        assertEquals(600f, tablet.contentFrameWidthDp, 0.01f)
        assertEquals(124f, tablet.totalHorizontalPaddingDp, 0.01f)
        assertEquals(72f, tablet.headerCoverSizeDp, 0.01f)
        assertTrue(tablet.lyricFontSizeSp in 32f..38f)

        // 大折叠内屏竖屏（851x883dp）：同样居中收束在 600dp 框架内
        val largeFoldInner = computePortraitPlayerMetrics(widthDp = 851f, heightDp = 883f)
        assertTrue(largeFoldInner.isTabletScale)
        assertEquals(600f, largeFoldInner.contentFrameWidthDp, 0.01f)
        assertEquals((851f - 600f) / 2f + 24f, largeFoldInner.totalHorizontalPaddingDp, 0.01f)
    }

    @Test
    fun tabletLandscapeMetricsMatchColumnsCoverSizeAndCenterShift() {
        val m = computeTabletLandscapeMetrics(widthDp = 1280f, heightDp = 800f)
        assertEquals(1280f * 0.45f, m.infoSideWidthDp, 0.01f)
        assertEquals(1280f * 0.55f, m.playerSideWidthDp, 0.01f)
        assertEquals(360f, m.columnWidthDp, 0.01f)
        assertEquals(m.infoSideWidthDp * 0.5f, m.infoCenterXShownDp, 0.01f)
        assertEquals(640f, m.infoCenterXHiddenDp, 0.01f)
        val shiftFraction = (m.infoCenterXHiddenDp - m.infoCenterXShownDp) / m.infoSideWidthDp
        assertEquals(0.611111f, shiftFraction, 0.0001f)
        assertEquals(m.playerSideWidthDp * 0.08f, m.lyricEndPaddingDp, 0.01f)
        assertEquals(32f, m.bottomBarHorizontalPaddingDp, 0.01f)
    }

    @Test
    fun tabletLandscapeMetricsScaleForExtraLargeAndProtectCompactTablets() {
        val xl = computeTabletLandscapeMetrics(widthDp = 1920f, heightDp = 1200f)
        assertEquals(600f, xl.columnWidthDp, 0.01f)
        assertEquals(xl.playerSideWidthDp * 0.15f, xl.lyricEndPaddingDp, 0.01f)
        assertEquals(56f, xl.bottomBarHorizontalPaddingDp, 0.01f)

        val compact = computeTabletLandscapeMetrics(widthDp = 1024f, heightDp = 600f)
        assertTrue(compact.isCompactHeight)
        assertTrue(compact.columnWidthDp <= 244f)
        assertTrue(compact.columnWidthDp >= 160f)
    }

    @Test
    fun centeredLyricScrollOffsetAccountsForTopContentPadding() {
        val singleOffset = computeCenteredLyricScrollOffsetPx(
            topPaddingPx = 250,
            anchorOffsetPx = 250,
            itemHeightPx = 64
        )
        assertEquals(32, singleOffset)
        assertEquals(250, (250 - singleOffset) + 64 / 2)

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

    @Test
    fun sliderBounceOffsetStaysZeroInsideBoundsAndDampsBeyondEnds() {
        assertEquals(0f, computeSliderBounceOffsetDp(0f), 0.0001f)
        assertEquals(0f, computeSliderBounceOffsetDp(0.5f), 0.0001f)
        assertEquals(0f, computeSliderBounceOffsetDp(1f), 0.0001f)

        val leftSmall = computeSliderBounceOffsetDp(-0.15f, maxBounceDp = 10f)
        val leftLarge = computeSliderBounceOffsetDp(-1.5f, maxBounceDp = 10f)
        assertTrue(leftSmall < 0f && leftSmall > -10f)
        assertTrue(leftLarge < leftSmall && leftLarge > -10f)

        val rightSmall = computeSliderBounceOffsetDp(1.15f, maxBounceDp = 10f)
        val rightLarge = computeSliderBounceOffsetDp(2.5f, maxBounceDp = 10f)
        assertTrue(rightSmall > 0f && rightSmall < 10f)
        assertTrue(rightLarge > rightSmall && rightLarge < 10f)
        assertEquals(-leftSmall, rightSmall, 0.0001f)
    }

    @Test
    fun coverBrightnessSamplesCenterSquareAndRampsExtraScrimOnlyForBrightCovers() {
        // 纯黑封面：亮度 0，不额外压暗
        val darkPixels = IntArray(16) { 0xFF000000.toInt() }
        val darkLum = requireNotNull(CoverBrightness.averageLuminance(darkPixels, 4, 4))
        assertEquals(0f, darkLum, 0.0001f)
        assertEquals(0f, computeCoverExtraScrimAlpha(darkLum), 0.0001f)

        // 纯白封面：亮度 1，达到最大自适应压暗 0.26f
        val whitePixels = IntArray(16) { 0xFFFFFFFF.toInt() }
        val whiteLum = requireNotNull(CoverBrightness.averageLuminance(whitePixels, 4, 4))
        assertEquals(1f, whiteLum, 0.001f)
        assertEquals(0.26f, computeCoverExtraScrimAlpha(whiteLum), 0.0001f)

        // 中心正方形为纯白、左右边缘为纯黑的宽图：仅采样中心正方形
        val widePixels = IntArray(8 * 4) { idx ->
            val x = idx % 8
            if (x in 2..5) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
        }
        val centerLum = requireNotNull(CoverBrightness.averageLuminance(widePixels, 8, 4))
        assertEquals(1f, centerLum, 0.001f)

        // 中亮浅色封面平滑递增，介于 0..0.26f 之间
        val midExtra = computeCoverExtraScrimAlpha(0.50f)
        assertTrue(midExtra > 0.08f && midExtra < 0.20f)
        assertEquals(0f, computeCoverExtraScrimAlpha(null), 0.0001f)
    }
}
