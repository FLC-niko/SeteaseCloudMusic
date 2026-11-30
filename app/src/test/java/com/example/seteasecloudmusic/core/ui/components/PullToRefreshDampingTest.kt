package com.example.seteasecloudmusic.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PullToRefreshDampingTest {

    @Test
    fun `zero or negative raw pull produces zero offset`() {
        assertEquals(0f, calculateDampedPullOffset(0f, 300f), 1e-4f)
        assertEquals(0f, calculateDampedPullOffset(-120f, 300f), 1e-4f)
        assertEquals(0f, calculateDampedPullOffset(100f, 0f), 1e-4f)
    }

    @Test
    fun `damped offset increases monotonically and stays strictly bounded below maxPullPx`() {
        val maxPull = 300f
        val samples = listOf(10f, 50f, 150f, 400f, 1000f, 5000f, 50_000f)
        var prev = 0f
        for (raw in samples) {
            val damped = calculateDampedPullOffset(raw, maxPull)
            assertTrue("Expected damped($raw)=$damped > prev=$prev", damped > prev)
            assertTrue("Expected damped($raw)=$damped < maxPull=$maxPull", damped < maxPull)
            prev = damped
        }
    }
}
