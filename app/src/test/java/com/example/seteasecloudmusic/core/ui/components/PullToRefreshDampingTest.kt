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
}
