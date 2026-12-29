package com.example.seteasecloudmusic.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullToRefreshDampingTest {

    @Test
    fun `zero or negative raw pull produces zero offset`() {
        assertEquals(0f, calculateDampedPullOffset(0f, 168f), 1e-4f)
        assertEquals(0f, calculateDampedPullOffset(-120f, 168f), 1e-4f)
        assertEquals(0f, calculateDampedPullOffset(100f, 0f), 1e-4f)
        assertEquals(0f, calculateDampedPullOffset(100f, 168f, maxRawPullPx = 0f), 1e-4f)
    }

    @Test
    fun `damped offset increases monotonically up to maxRawPullPx and caps at maxPullPx`() {
        val maxPull = 168f
        val maxRawPull = 360f
        val samplesBeforeCap = listOf(10f, 50f, 120f, 240f, 360f)
        var prev = 0f
        for (raw in samplesBeforeCap) {
            val damped = calculateDampedPullOffset(raw, maxPull, maxRawPull)
            assertTrue("Expected damped($raw)=$damped > prev=$prev", damped > prev)
            assertTrue("Expected damped($raw)=$damped <= maxPull=$maxPull", damped <= maxPull)
            prev = damped
        }

        // 达到与超过最大下拉阈值后应封顶于 maxPullPx，不再无限下拉
        assertEquals(maxPull, calculateDampedPullOffset(maxRawPull, maxPull, maxRawPull), 1e-4f)
        assertEquals(maxPull, calculateDampedPullOffset(5_000f, maxPull, maxRawPull), 1e-4f)
        assertEquals(maxPull, calculateDampedPullOffset(50_000f, maxPull, maxRawPull), 1e-4f)
    }

    @Test
    fun `inverse damping recovers raw pull accurately across full range`() {
        val maxPull = 168f
        val maxRawPull = 360f
        assertEquals(0f, calculateRawPullForVisualOffset(0f, maxPull, maxRawPull), 1e-4f)
        assertEquals(0f, calculateRawPullForVisualOffset(-20f, maxPull, maxRawPull), 1e-4f)
        assertEquals(0f, calculateRawPullForVisualOffset(50f, 0f, maxRawPull), 1e-4f)
        assertEquals(0f, calculateRawPullForVisualOffset(50f, maxPull, 0f), 1e-4f)

        val rawSamples = listOf(0f, 12f, 45f, 120f, 180f, 275f, 360f)
        for (raw in rawSamples) {
            val visual = calculateDampedPullOffset(raw, maxPull, maxRawPull)
            val recoveredRaw = calculateRawPullForVisualOffset(visual, maxPull, maxRawPull)
            assertEquals("Expected inverse(damped($raw)) == $raw", raw, recoveredRaw, 1e-2f)
        }
        assertEquals(maxRawPull, calculateRawPullForVisualOffset(maxPull * 2f, maxPull, maxRawPull), 1e-3f)
    }
}
