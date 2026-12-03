package com.example.seteasecloudmusic.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BouncyClickableTest {

    @Test
    fun `clampBouncyPressedScale clamps out-of-range values to 0_75 and 1`() {
        assertEquals(0.75f, clampBouncyPressedScale(0.2f), 1e-5f)
        assertEquals(0.75f, clampBouncyPressedScale(-1f), 1e-5f)
        assertEquals(0.95f, clampBouncyPressedScale(0.95f), 1e-5f)
        assertEquals(1f, clampBouncyPressedScale(1f), 1e-5f)
        assertEquals(1f, clampBouncyPressedScale(1.15f), 1e-5f)
    }

    @Test
    fun `shouldTriggerQuickTapDip detects whether press animation dipped enough`() {
        val pressedScale = 0.95f
        // 未开始下压或刚起步时（0.9775f 以上）应补齐轻触下压帧
        assertTrue(shouldTriggerQuickTapDip(currentScale = 1f, pressedScale = pressedScale))
        assertTrue(shouldTriggerQuickTapDip(currentScale = 0.985f, pressedScale = pressedScale))
        // 已超过 45% 行程（0.9775f 以下）则无需补帧，直接弹性回弹
        assertFalse(shouldTriggerQuickTapDip(currentScale = 0.97f, pressedScale = pressedScale))
        assertFalse(shouldTriggerQuickTapDip(currentScale = 0.95f, pressedScale = pressedScale))
        // pressedScale >= 1f 时不触发补帧
        assertFalse(shouldTriggerQuickTapDip(currentScale = 1f, pressedScale = 1f))
    }

    @Test
    fun `shouldDispatchDeferredClick waits until rebound completes 75 percent of travel`() {
        val pressedScale = 0.95f
        // 阈值 = 1f - 0.05f * 0.25f = 0.9875f
        assertFalse(shouldDispatchDeferredClick(currentScale = 0.95f, pressedScale = pressedScale))
        assertFalse(shouldDispatchDeferredClick(currentScale = 0.98f, pressedScale = pressedScale))
        assertTrue(shouldDispatchDeferredClick(currentScale = 0.9875f, pressedScale = pressedScale))
        assertTrue(shouldDispatchDeferredClick(currentScale = 1f, pressedScale = pressedScale))
        assertTrue(shouldDispatchDeferredClick(currentScale = 1.007f, pressedScale = pressedScale))
        assertTrue(shouldDispatchDeferredClick(currentScale = 1f, pressedScale = 1f))
    }

    @Test
    fun `bouncy defaults preserve silky spring overshoot invariants`() {
        assertTrue(BouncyClickableDefaults.PressStiffness in 300f..500f)
        assertTrue(BouncyClickableDefaults.ReleaseStiffness in 300f..450f)
        assertTrue(BouncyClickableDefaults.ReleaseDampingRatio in 0.45f..0.60f)
        assertTrue(BouncyClickableDefaults.PressDampingRatio > BouncyClickableDefaults.ReleaseDampingRatio)
        assertTrue(BouncyClickableDefaults.ScaleVisibilityThreshold < 0.005f)
        assertTrue(BouncyClickableDefaults.QuickTapDipDurationMillis in 30..60)
        assertTrue(BouncyClickableDefaults.ClickDispatchRemainingRatio in 0.1f..0.4f)
        assertTrue(BouncyClickableDefaults.CompactPressedScale < BouncyClickableDefaults.CardPressedScale)
        assertTrue(BouncyClickableDefaults.CardPressedScale < BouncyClickableDefaults.LargeCardPressedScale)
    }
}
