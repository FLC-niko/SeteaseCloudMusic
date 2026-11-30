package com.example.seteasecloudmusic.core.settings

import com.example.seteasecloudmusic.core.network.NetworkMonitor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioQualitySettingsTest {

    @Test
    fun `resolveInitialQuality uses fresh defaults when neither specific nor legacy key exists`() {
        assertEquals(
            OnlineAudioQuality.HIGH,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = null,
                legacyQualityName = null,
                defaultQuality = PlayerSettingsManager.DEFAULT_WIFI_AUDIO_QUALITY
            )
        )
        assertEquals(
            OnlineAudioQuality.STANDARD,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = null,
                legacyQualityName = null,
                defaultQuality = PlayerSettingsManager.DEFAULT_CELLULAR_AUDIO_QUALITY
            )
        )
        assertEquals(
            OnlineAudioQuality.LOSSLESS,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = null,
                legacyQualityName = null,
                defaultQuality = PlayerSettingsManager.DEFAULT_DOWNLOAD_AUDIO_QUALITY
            )
        )
    }

    @Test
    fun `resolveInitialQuality inherits legacy quality when specific key is absent`() {
        assertEquals(
            OnlineAudioQuality.HIRES,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = null,
                legacyQualityName = OnlineAudioQuality.HIRES.name,
                defaultQuality = PlayerSettingsManager.DEFAULT_CELLULAR_AUDIO_QUALITY
            )
        )
    }

    @Test
    fun `resolveInitialQuality prefers specific key over legacy key`() {
        assertEquals(
            OnlineAudioQuality.STANDARD,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = OnlineAudioQuality.STANDARD.name,
                legacyQualityName = OnlineAudioQuality.HIRES.name,
                defaultQuality = PlayerSettingsManager.DEFAULT_WIFI_AUDIO_QUALITY
            )
        )
    }

    @Test
    fun `resolveInitialQuality falls back to default on invalid enum name`() {
        assertEquals(
            OnlineAudioQuality.LOSSLESS,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = "UNKNOWN_QUALITY",
                legacyQualityName = OnlineAudioQuality.STANDARD.name,
                defaultQuality = PlayerSettingsManager.DEFAULT_DOWNLOAD_AUDIO_QUALITY
            )
        )
        assertEquals(
            OnlineAudioQuality.HIGH,
            PlayerSettingsManager.resolveInitialQuality(
                savedSpecificName = null,
                legacyQualityName = "BAD_LEGACY",
                defaultQuality = PlayerSettingsManager.DEFAULT_WIFI_AUDIO_QUALITY
            )
        )
    }

    @Test
    fun `isCellularCapabilities returns true only when cellular is active without wifi or ethernet`() {
        assertTrue(
            NetworkMonitor.isCellularCapabilities(
                hasWifi = false,
                hasEthernet = false,
                hasCellular = true
            )
        )
        assertFalse(
            NetworkMonitor.isCellularCapabilities(
                hasWifi = true,
                hasEthernet = false,
                hasCellular = false
            )
        )
        assertFalse(
            NetworkMonitor.isCellularCapabilities(
                hasWifi = true,
                hasEthernet = false,
                hasCellular = true
            )
        )
        assertFalse(
            NetworkMonitor.isCellularCapabilities(
                hasWifi = false,
                hasEthernet = true,
                hasCellular = true
            )
        )
        assertFalse(
            NetworkMonitor.isCellularCapabilities(
                hasWifi = false,
                hasEthernet = false,
                hasCellular = false
            )
        )
    }
}
