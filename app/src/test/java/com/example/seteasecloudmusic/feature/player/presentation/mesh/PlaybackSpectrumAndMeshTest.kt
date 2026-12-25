package com.example.seteasecloudmusic.feature.player.presentation.mesh

import androidx.media3.common.C
import com.example.seteasecloudmusic.core.player.PcmSpectrumAnalyzer
import com.example.seteasecloudmusic.core.player.SpectrumEnvelope
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpectrumAndMeshTest {

    @Test
    fun pcmSpectrumAnalyzer_separatesLowAndHighFrequenciesWithoutMutatingBuffer() {
        val sampleRate = 48_000
        val frames = sampleRate / 10 // 100ms -> 5 个 20ms 窗口

        val lowBuffer = buildSinePcm16Stereo(sampleRate = sampleRate, frequencyHz = 100.0, frames = frames)
        val lowAnalyzer = PcmSpectrumAnalyzer(sampleRate, channelCount = 2, encoding = C.ENCODING_PCM_16BIT)
        var lastLow = 0f
        var lastMid = 0f
        var lastHigh = 0f
        var lowWindows = 0
        lowAnalyzer.consume(lowBuffer, lowBuffer.position(), lowBuffer.limit()) { low, mid, high ->
            lastLow = low
            lastMid = mid
            lastHigh = high
            lowWindows++
        }
        assertEquals(0, lowBuffer.position())
        assertTrue("Expected multiple analysis windows", lowWindows >= 4)
        assertTrue("100Hz sine should dominate low band (low=$lastLow, mid=$lastMid, high=$lastHigh)", lastLow > lastMid && lastLow > lastHigh * 5f)

        val highBuffer = buildSinePcm16Stereo(sampleRate = sampleRate, frequencyHz = 6_000.0, frames = frames)
        val highAnalyzer = PcmSpectrumAnalyzer(sampleRate, channelCount = 2, encoding = C.ENCODING_PCM_16BIT)
        var highBandLow = 0f
        var highBandMid = 0f
        var highBandHigh = 0f
        highAnalyzer.consume(highBuffer, highBuffer.position(), highBuffer.limit()) { low, mid, high ->
            highBandLow = low
            highBandMid = mid
            highBandHigh = high
        }
        assertTrue(
            "6kHz sine should dominate high band (low=$highBandLow, mid=$highBandMid, high=$highBandHigh)",
            highBandHigh > highBandLow * 5f && highBandHigh > highBandMid
        )
    }

    @Test
    fun spectrumEnvelope_risesOnSignalAndDecaysToZeroOnSilence() {
        val envelope = SpectrumEnvelope()
        val activePower = floatArrayOf(0.08f, 0.04f, 0.05f)
        var spectrum = envelope.update(activePower, seconds = 1f / 30f)
        repeat(10) {
            spectrum = envelope.update(activePower, seconds = 1f / 30f)
        }
        assertTrue("Low energy should rise on signal", spectrum.low > 0.3f)
        assertTrue("High energy should rise on signal", spectrum.high > 0.2f)
        assertTrue("Zoom energy should rise on bass signal", spectrum.zoomEnergy > 0.3f)

        val silence = floatArrayOf(0f, 0f, 0f)
        repeat(240) {
            spectrum = envelope.update(silence, seconds = 1f / 30f)
        }
        assertTrue("Low energy should decay near zero on silence (${spectrum.low})", spectrum.low < 0.01f)
        assertTrue("Zoom energy should decay near zero on silence (${spectrum.zoomEnergy})", spectrum.zoomEnergy < 0.01f)
        assertTrue("High energy should stay bounded and non-negative (${spectrum.high})", spectrum.high in 0f..1f)

        envelope.reset()
        val afterReset = envelope.update(silence, seconds = 1f / 30f)
        assertEquals(0f, afterReset.low, 0.0001f)
        assertEquals(0f, afterReset.mid, 0.0001f)
        assertEquals(0f, afterReset.high, 0.0001f)
        assertEquals(0f, afterReset.zoomEnergy, 0.0001f)
    }

    @Test
    fun computeAudioMeshResponse_calmsLyricsModeAndModulatesEnergySafely() {
        val neutralAlbum = computeAudioMeshResponse(
            smoothedLow = 0f,
            smoothedHigh = 0f,
            smoothedZoom = 0f,
            lyricsMix = 0f
        )
        assertEquals(1f, neutralAlbum.uvScale, 0.0001f)
        assertEquals(1f, neutralAlbum.contrast, 0.0001f)
        assertEquals(1f, neutralAlbum.saturation, 0.0001f)
        assertEquals(1f, neutralAlbum.speedMultiplier, 0.0001f)

        val neutralLyrics = computeAudioMeshResponse(
            smoothedLow = 0f,
            smoothedHigh = 0f,
            smoothedZoom = 0f,
            lyricsMix = 1f
        )
        assertEquals(1f, neutralLyrics.uvScale, 0.0001f)
        assertEquals(1f, neutralLyrics.contrast, 0.0001f)
        assertEquals(0.88f, neutralLyrics.saturation, 0.0001f)
        assertEquals(1f, neutralLyrics.speedMultiplier, 0.0001f)

        val energeticAlbum = computeAudioMeshResponse(
            smoothedLow = 0.8f,
            smoothedHigh = 0.7f,
            smoothedZoom = 0.9f,
            lyricsMix = 0f
        )
        val energeticLyrics = computeAudioMeshResponse(
            smoothedLow = 0.8f,
            smoothedHigh = 0.7f,
            smoothedZoom = 0.9f,
            lyricsMix = 1f
        )
        assertTrue("Album mode should zoom slightly more than lyrics mode", energeticAlbum.uvScale > energeticLyrics.uvScale)
        assertTrue("Energetic zoom should stay subtle", energeticAlbum.uvScale in 1.15f..1.35f)
        assertTrue("Low frequency should accelerate fluid speed smoothly", energeticAlbum.speedMultiplier > 1.5f)
        assertTrue("Lyrics mode should reduce saturation for legibility", energeticLyrics.saturation < energeticAlbum.saturation)
    }

    private fun buildSinePcm16Stereo(sampleRate: Int, frequencyHz: Double, frames: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(frames * 4).order(ByteOrder.LITTLE_ENDIAN)
        val omega = 2.0 * PI * frequencyHz / sampleRate
        for (frame in 0 until frames) {
            val sample = (sin(omega * frame) * 24_000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            buffer.putShort(sample)
            buffer.putShort(sample)
        }
        buffer.flip()
        return buffer
    }
}
