package com.example.seteasecloudmusic.core.lyric

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class FloatingLyricConfigTest {

    @Test
    fun `sanitized recovers NaN values clamps fractions and forces opaque alpha`() {
        val dirty = FloatingLyricConfig(
            enabled = true,
            xFraction = Float.NaN,
            yFraction = 1.5f,
            widthFraction = -0.3f,
            colorArgb = 0x00123456
        )

        val clean = dirty.sanitized()

        assertTrue(clean.enabled)
        assertEquals(FloatingLyricConfig.DEFAULT_X_FRACTION, clean.xFraction, 0.0001f)
        assertEquals(1f, clean.yFraction, 0.0001f)
        assertEquals(0f, clean.widthFraction, 0.0001f)
        assertEquals(0xFF123456.toInt(), clean.colorArgb)
    }

    @Test
    fun `calculateWindowBounds maps width fractions from min width to full screen width`() {
        val density = 3f
        val screenWidth = 1080
        val screenHeight = 2400

        val minBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(widthFraction = 0f, xFraction = 0f, yFraction = 0f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )
        val midBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(widthFraction = 0.5f, xFraction = 0f, yFraction = 0f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )
        val maxBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(widthFraction = 1f, xFraction = 0f, yFraction = 0f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )

        val expectedMinWidth = (FloatingLyricConfig.MIN_WIDTH_DP * density).roundToInt()
        val expectedHeight = (FloatingLyricConfig.WINDOW_HEIGHT_DP * density).roundToInt()

        assertEquals(expectedMinWidth, minBounds.widthPx)
        assertEquals(expectedHeight, minBounds.heightPx)
        assertEquals((expectedMinWidth + (screenWidth - expectedMinWidth) * 0.5f).roundToInt(), midBounds.widthPx)
        assertEquals(screenWidth, maxBounds.widthPx)
    }

    @Test
    fun `calculateWindowBounds clamps x within screen for every width and x combination`() {
        val density = 2.5f
        val screenWidth = 1080
        val screenHeight = 2200

        for (w in listOf(0f, 0.25f, 0.5f, 0.85f, 1f)) {
            for (x in listOf(0f, 0.3f, 0.7f, 1f)) {
                val bounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
                    config = FloatingLyricConfig(xFraction = x, yFraction = 0.1f, widthFraction = w),
                    screenWidthPx = screenWidth,
                    screenHeightPx = screenHeight,
                    density = density
                )
                assertTrue(bounds.xPx >= 0)
                assertTrue(bounds.xPx + bounds.widthPx <= screenWidth)
            }
        }
    }

    @Test
    fun `calculateWindowBounds uses continuous piecewise vertical mapping`() {
        val density = 3f
        val screenWidth = 1080
        val screenHeight = 2400
        val expectedHeight = (FloatingLyricConfig.WINDOW_HEIGHT_DP * density).roundToInt()
        val expectedFineZone = (FloatingLyricConfig.STATUS_BAR_FINE_ZONE_DP * density).roundToInt()

        val topBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(yFraction = 0f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )
        val boundaryBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(yFraction = FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )
        val aboveBoundaryBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(yFraction = FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION + 0.001f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )
        val bottomBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(yFraction = 1f),
            screenWidthPx = screenWidth,
            screenHeightPx = screenHeight,
            density = density
        )

        assertEquals(0, topBounds.yPx)
        assertEquals(expectedFineZone, boundaryBounds.yPx)
        assertTrue(aboveBoundaryBounds.yPx >= boundaryBounds.yPx)
        assertEquals(screenHeight - expectedHeight, bottomBounds.yPx)
    }

    @Test
    fun `calculateWindowBounds clamps safely on short landscape screens and rejects invalid dimensions`() {
        val density = 3f
        // 高度小于 FINE_ZONE_DP(64dp) * 3 = 192px 的极端短屏
        val shortBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(yFraction = 0.5f),
            screenWidthPx = 800,
            screenHeightPx = 150,
            density = density
        )
        assertTrue(shortBounds.yPx >= 0)
        assertTrue(shortBounds.yPx + shortBounds.heightPx <= 150)

        val invalidBounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = FloatingLyricConfig(),
            screenWidthPx = 0,
            screenHeightPx = 1000,
            density = density
        )
        assertEquals(FloatingLyricWindowBounds(0, 0, 0, 0), invalidBounds)
    }

    @Test
    fun `shouldShowOverlay and resolveDisplayText respect permission preview playing and blank lyric`() {
        assertFalse(FloatingLyricLayoutCalculator.shouldShowOverlay(false, true, true, true, "歌词"))
        assertFalse(FloatingLyricLayoutCalculator.shouldShowOverlay(true, false, true, true, "歌词"))
        assertFalse(FloatingLyricLayoutCalculator.shouldShowOverlay(true, true, false, false, "歌词"))
        assertFalse(FloatingLyricLayoutCalculator.shouldShowOverlay(true, true, true, false, "   "))

        assertTrue(FloatingLyricLayoutCalculator.shouldShowOverlay(true, true, true, false, "窗外的麻雀"))
        assertTrue(FloatingLyricLayoutCalculator.shouldShowOverlay(true, true, false, true, ""))

        assertEquals(
            FloatingLyricConfig.PREVIEW_SAMPLE_LYRIC,
            FloatingLyricLayoutCalculator.resolveDisplayText(isPlaying = false, isPreviewActive = true, lyricText = "")
        )
        assertEquals(
            "七里香",
            FloatingLyricLayoutCalculator.resolveDisplayText(isPlaying = true, isPreviewActive = true, lyricText = " 七里香 ")
        )
        assertEquals(
            "",
            FloatingLyricLayoutCalculator.resolveDisplayText(isPlaying = false, isPreviewActive = false, lyricText = "七里香")
        )
    }

    @Test
    fun `color presets contain 13 unique opaque colors and formatColorLabel handles preset and custom`() {
        assertEquals(13, FloatingLyricColorPresets.size)
        assertEquals(13, FloatingLyricColorPresets.map { it.colorArgb }.distinct().size)
        assertTrue(FloatingLyricColorPresets.all { (it.colorArgb ushr 24) == 0xFF })
        assertTrue(FloatingLyricConfig().isPresetColor())
        assertTrue(FloatingLyricConfig().isDefaultAppearance())

        assertEquals("珊瑚红", FloatingLyricConfig.formatColorLabel(FloatingLyricConfig.DEFAULT_COLOR_ARGB))
        assertEquals("#12AB34", FloatingLyricConfig.formatColorLabel(0xFF12AB34.toInt()))
        assertFalse(FloatingLyricConfig(colorArgb = 0xFF12AB34.toInt()).isPresetColor())
        assertFalse(FloatingLyricConfig(colorArgb = 0xFF12AB34.toInt()).isDefaultAppearance())
    }

    @Test
    fun `fromLyricLine maps trimmed text and word ranges when word timing is available`() {
        val line = LyricLine(
            words = listOf(
                LyricWord("  窗", 1000, 1300),
                LyricWord("外", 1300, 1600),
                LyricWord("的麻雀  ", 1600, 2400)
            ),
            startTime = 1000,
            endTime = 2400
        )

        val timed = FloatingLyricScrollCalculator.fromLyricLine(line, hasWordTiming = true)
        assertEquals("窗外的麻雀", timed.text)
        assertTrue(timed.hasWordTiming)
        assertEquals(3, timed.wordTimings.size)
        assertEquals(0, timed.wordTimings[0].startCharIndex)
        assertEquals(1, timed.wordTimings[0].endCharIndex)
        assertEquals(2, timed.wordTimings[2].startCharIndex)
        assertEquals(5, timed.wordTimings[2].endCharIndex)

        val untimed = FloatingLyricScrollCalculator.fromLyricLine(line, hasWordTiming = false)
        assertEquals("窗外的麻雀", untimed.text)
        assertFalse(untimed.hasWordTiming)
        assertTrue(untimed.wordTimings.isEmpty())

        val singleWord = LyricLine(
            words = listOf(LyricWord("只有一行", 1000, 3000)),
            startTime = 1000,
            endTime = 3000
        )
        assertFalse(FloatingLyricScrollCalculator.fromLyricLine(singleWord, hasWordTiming = true).hasWordTiming)
    }

    @Test
    fun `calculateWordTimedScrollOffset tracks active word holds in gaps and stays pinned at end`() {
        val spans = listOf(
            MeasuredWordSpan(startX = 0f, endX = 80f, startTimeMs = 1000, endTimeMs = 2000),
            MeasuredWordSpan(startX = 80f, endX = 180f, startTimeMs = 2400, endTimeMs = 3400),
            MeasuredWordSpan(startX = 180f, endX = 320f, startTimeMs = 3400, endTimeMs = 4400)
        )
        val textWidth = 320f
        val availableWidth = 100f // anchor = 30f
        val maxScroll = 222f

        // 首字之前为 0
        assertEquals(
            0f,
            FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(800L, spans, textWidth, availableWidth, maxScroll),
            0.01f
        )

        // 首字早期 sungX = 20 < 30 -> 仍为 0
        assertEquals(
            0f,
            FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(1250L, spans, textWidth, availableWidth, maxScroll),
            0.01f
        )

        // 首字与第二字之间的停顿间隙 (2000..2400)，应停留在 80 - 30 = 50
        val gapOffset = FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(
            2200L, spans, textWidth, availableWidth, maxScroll
        )
        assertEquals(50f, gapOffset, 0.01f)

        // 第二字中点 (2900ms -> sungX = 130) -> 130 - 30 = 100
        assertEquals(
            100f,
            FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(2900L, spans, textWidth, availableWidth, maxScroll),
            0.01f
        )

        // 唱完及超时很久后应固定在 maxScroll，绝不回滚到 0
        assertEquals(
            maxScroll,
            FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(4400L, spans, textWidth, availableWidth, maxScroll),
            0.01f
        )
        assertEquals(
            maxScroll,
            FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(12000L, spans, textWidth, availableWidth, maxScroll),
            0.01f
        )
    }

    @Test
    fun `calculateLineMarqueeSpec adapts to line duration within speed bounds and handles untimed lines`() {
        val density = 3f
        val maxScroll = 180f // 60dp

        val longSpec = FloatingLyricScrollCalculator.calculateLineMarqueeSpec(
            maxScrollPx = maxScroll,
            lineStartTimeMs = 1000,
            lineEndTimeMs = 9000,
            density = density
        )
        assertEquals(600L, longSpec.initialDelayMs)
        assertEquals(3000L, longSpec.durationMs) // clamped by minSpeed = 20dp/s -> 60/20 = 3s

        val untimedSpec = FloatingLyricScrollCalculator.calculateLineMarqueeSpec(
            maxScrollPx = maxScroll,
            lineStartTimeMs = 0,
            lineEndTimeMs = 0,
            density = density
        )
        assertEquals(600L, untimedSpec.initialDelayMs)
        assertTrue(untimedSpec.durationMs >= 800L)
    }
}
