package com.example.seteasecloudmusic.core.player

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPlayerControllerSeekStateTest {

    @Test
    fun seekBufferingWithinGracePreservesPlayingStatus() {
        val status = MusicPlayerController.resolveMappedStatusForPlaybackState(
            playbackState = Player.STATE_BUFFERING,
            isPlaying = false,
            playWhenReady = true,
            playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
            currentStatus = PlayerStatus.PLAYING,
            withinSeekGrace = true
        )
        assertEquals(PlayerStatus.PLAYING, status)
    }

    @Test
    fun seekBufferingAfterGraceExpiresTransitionsToBuffering() {
        val status = MusicPlayerController.resolveMappedStatusForPlaybackState(
            playbackState = Player.STATE_BUFFERING,
            isPlaying = false,
            playWhenReady = true,
            playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
            currentStatus = PlayerStatus.PLAYING,
            withinSeekGrace = false
        )
        assertEquals(PlayerStatus.BUFFERING, status)
    }

    @Test
    fun readyStateWithPlayWhenReadyKeepsPlayingBeforeIsPlayingCallbackArrives() {
        val status = MusicPlayerController.resolveMappedStatusForPlaybackState(
            playbackState = Player.STATE_READY,
            isPlaying = false,
            playWhenReady = true,
            playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
            currentStatus = PlayerStatus.PLAYING,
            withinSeekGrace = false
        )
        assertEquals(PlayerStatus.PLAYING, status)
    }

    @Test
    fun readyStateWhilePausedOrFocusSuppressedRemainsPaused() {
        assertEquals(
            PlayerStatus.PAUSED,
            MusicPlayerController.resolveMappedStatusForPlaybackState(
                playbackState = Player.STATE_READY,
                isPlaying = false,
                playWhenReady = false,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
                currentStatus = PlayerStatus.PAUSED,
                withinSeekGrace = false
            )
        )
        assertEquals(
            PlayerStatus.PAUSED,
            MusicPlayerController.resolveMappedStatusForPlaybackState(
                playbackState = Player.STATE_READY,
                isPlaying = false,
                playWhenReady = true,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
                currentStatus = PlayerStatus.PLAYING,
                withinSeekGrace = false
            )
        )
    }

    @Test
    fun isPlayingFalseDuringSeekOrBufferingDoesNotFlashPaused() {
        // Seek 瞬间：playWhenReady=true 且进入 STATE_BUFFERING，不得误判为暂停
        assertTrue(
            MusicPlayerController.shouldKeepStatusOnIsPlayingFalse(
                currentStatus = PlayerStatus.PLAYING,
                playbackState = Player.STATE_BUFFERING,
                playWhenReady = true,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
                withinSeekGrace = true
            )
        )
        // Seek 宽限期内 STATE_READY 瞬态 isPlaying=false，也不得误判为暂停
        assertTrue(
            MusicPlayerController.shouldKeepStatusOnIsPlayingFalse(
                currentStatus = PlayerStatus.PLAYING,
                playbackState = Player.STATE_READY,
                playWhenReady = true,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
                withinSeekGrace = true
            )
        )
        // 用户主动暂停（playWhenReady=false）：必须立即允许切换为 PAUSED
        assertFalse(
            MusicPlayerController.shouldKeepStatusOnIsPlayingFalse(
                currentStatus = PlayerStatus.PLAYING,
                playbackState = Player.STATE_READY,
                playWhenReady = false,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_NONE,
                withinSeekGrace = true
            )
        )
        // 音频焦点丢失：必须立即允许切换为 PAUSED
        assertFalse(
            MusicPlayerController.shouldKeepStatusOnIsPlayingFalse(
                currentStatus = PlayerStatus.PLAYING,
                playbackState = Player.STATE_READY,
                playWhenReady = true,
                playbackSuppressionReason = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS,
                withinSeekGrace = true
            )
        )
    }
}
