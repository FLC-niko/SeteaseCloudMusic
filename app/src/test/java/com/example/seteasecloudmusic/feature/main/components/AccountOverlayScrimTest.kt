package com.example.seteasecloudmusic.feature.main.components

import org.junit.Assert.assertEquals
import org.junit.Test

class AccountOverlayScrimTest {

    @Test
    fun `computeOverlayScrimVisuals returns full blur and scrim when fully open`() {
        val light = computeOverlayScrimVisuals(panelOffsetFraction = 0f, isDark = false)
        assertEquals(1f, light.progress, 0.0001f)
        assertEquals(8f, light.blurRadiusDp, 0.0001f)
        assertEquals(1.5f, light.saturation, 0.0001f)
        assertEquals(0.32f, light.surfaceDarkAlpha, 0.0001f)
        assertEquals(1f, light.layerAlpha, 0.0001f)

        val dark = computeOverlayScrimVisuals(panelOffsetFraction = 0f, isDark = true)
        assertEquals(0.56f, dark.surfaceDarkAlpha, 0.0001f)
        assertEquals(1f, dark.layerAlpha, 0.0001f)
    }

    @Test
    fun `computeOverlayScrimVisuals defocuses proportionally at mid-dismiss while preserving layer opacity`() {
        val mid = computeOverlayScrimVisuals(panelOffsetFraction = 0.5f, isDark = false)
        assertEquals(0.5f, mid.progress, 0.0001f)
        assertEquals(4f, mid.blurRadiusDp, 0.0001f)
        assertEquals(1.25f, mid.saturation, 0.0001f)
        assertEquals(0.16f, mid.surfaceDarkAlpha, 0.0001f)
        assertEquals(1f, mid.layerAlpha, 0.0001f)
    }

    @Test
    fun `computeOverlayScrimVisuals dissolves layer alpha smoothly in final tail`() {
        val tail = computeOverlayScrimVisuals(panelOffsetFraction = 0.925f, isDark = false)
        assertEquals(0.075f, tail.progress, 0.0001f)
        assertEquals(0.6f, tail.blurRadiusDp, 0.0001f)
        assertEquals(0.5f, tail.layerAlpha, 0.001f)
    }

    @Test
    fun `computeOverlayScrimVisuals reaches zero blur and zero alpha when closed and clamps overshoot`() {
        val closed = computeOverlayScrimVisuals(panelOffsetFraction = 1f, isDark = true)
        assertEquals(0f, closed.progress, 0.0001f)
        assertEquals(0f, closed.blurRadiusDp, 0.0001f)
        assertEquals(1f, closed.saturation, 0.0001f)
        assertEquals(0f, closed.surfaceDarkAlpha, 0.0001f)
        assertEquals(0f, closed.layerAlpha, 0.0001f)

        val openOvershoot = computeOverlayScrimVisuals(panelOffsetFraction = -0.05f, isDark = false)
        assertEquals(1f, openOvershoot.progress, 0.0001f)
        assertEquals(8f, openOvershoot.blurRadiusDp, 0.0001f)
        assertEquals(1f, openOvershoot.layerAlpha, 0.0001f)

        val closeOvershoot = computeOverlayScrimVisuals(panelOffsetFraction = 1.05f, isDark = true)
        assertEquals(0f, closeOvershoot.progress, 0.0001f)
        assertEquals(0f, closeOvershoot.layerAlpha, 0.0001f)
    }
}
