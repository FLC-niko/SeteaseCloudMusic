package com.example.seteasecloudmusic.core.player

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.network.ApiHttpException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BackgroundPlaybackLifecycleTest {

    private fun sampleTrack(id: Long = 1001L): Track = Track(
        id = id,
        title = "测试曲目",
        durationMs = 210_000L,
        artists = listOf(Artist(id = 1L, name = "测试歌手")),
        album = Album(id = 2L, title = "测试专辑")
    )

    @Test
    fun resolveTrackSwitchPreparationAction_returnsNoneWhenAutoAdvancingAfterTrackEnded() {
        val action = MusicPlayerController.resolveTrackSwitchPreparationAction(
            isDifferentTrack = true,
            hasImmediatePlayableUrl = false,
            currentPlayerState = Player.STATE_ENDED,
            isPlayerPlaying = false,
            isPlayerPlayWhenReady = true
        )
        assertEquals(MusicPlayerController.TrackSwitchPreparationAction.NONE, action)
    }

    @Test
    fun resolveTrackSwitchPreparationAction_returnsNoneForImmediatePrefetchedUrl() {
        val action = MusicPlayerController.resolveTrackSwitchPreparationAction(
            isDifferentTrack = true,
            hasImmediatePlayableUrl = true,
            currentPlayerState = Player.STATE_READY,
            isPlayerPlaying = true,
            isPlayerPlayWhenReady = true
        )
        assertEquals(MusicPlayerController.TrackSwitchPreparationAction.NONE, action)
    }

    @Test
    fun resolveTrackSwitchPreparationAction_pausesPreviousWhenSwitchingToUnprefetchedTrack() {
        val action = MusicPlayerController.resolveTrackSwitchPreparationAction(
            isDifferentTrack = true,
            hasImmediatePlayableUrl = false,
            currentPlayerState = Player.STATE_READY,
            isPlayerPlaying = true,
            isPlayerPlayWhenReady = true
        )
        assertEquals(MusicPlayerController.TrackSwitchPreparationAction.PAUSE_PREVIOUS, action)
    }

    @Test
    fun resolveTrackSwitchPreparationAction_returnsNoneForSameTrack() {
        val action = MusicPlayerController.resolveTrackSwitchPreparationAction(
            isDifferentTrack = false,
            hasImmediatePlayableUrl = false,
            currentPlayerState = Player.STATE_READY,
            isPlayerPlaying = true,
            isPlayerPlayWhenReady = true
        )
        assertEquals(MusicPlayerController.TrackSwitchPreparationAction.NONE, action)
    }

    @Test
    fun shouldIgnoreStalePlayerStateEvent_ignoresOldTrackReadyDuringBuffering() {
        assertTrue(
            MusicPlayerController.shouldIgnoreStalePlayerStateEvent(
                playbackState = Player.STATE_READY,
                currentStatus = PlayerStatus.BUFFERING,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
        assertTrue(
            MusicPlayerController.shouldIgnoreStalePlayerStateEvent(
                playbackState = Player.STATE_READY,
                currentStatus = PlayerStatus.ERROR,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
    }

    @Test
    fun shouldIgnoreStalePlayerStateEvent_allowsNewTrackReadyAndNeverIgnoresEnded() {
        assertFalse(
            MusicPlayerController.shouldIgnoreStalePlayerStateEvent(
                playbackState = Player.STATE_READY,
                currentStatus = PlayerStatus.BUFFERING,
                activeMediaId = "2002",
                currentTrackId = 2002L
            )
        )
        assertFalse(
            MusicPlayerController.shouldIgnoreStalePlayerStateEvent(
                playbackState = Player.STATE_ENDED,
                currentStatus = PlayerStatus.BUFFERING,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
        assertTrue(
            MusicPlayerController.shouldIgnoreStalePlayerStateEvent(
                playbackState = Player.STATE_IDLE,
                currentStatus = PlayerStatus.BUFFERING,
                activeMediaId = "2002",
                currentTrackId = 2002L
            )
        )
    }

    @Test
    fun mapExposedPlaybackStateAndPlayWhenReady_masksEndedAndIdleDuringTransition() {
        assertEquals(
            Player.STATE_BUFFERING,
            MusicService.mapExposedPlaybackState(Player.STATE_ENDED, PlayerStatus.BUFFERING)
        )
        assertEquals(
            Player.STATE_BUFFERING,
            MusicService.mapExposedPlaybackState(Player.STATE_IDLE, PlayerStatus.PLAYING)
        )
        assertEquals(
            Player.STATE_ENDED,
            MusicService.mapExposedPlaybackState(Player.STATE_ENDED, PlayerStatus.ENDED)
        )
        assertEquals(
            Player.STATE_ENDED,
            MusicService.mapExposedPlaybackState(Player.STATE_ENDED, PlayerStatus.PAUSED)
        )

        assertTrue(MusicService.mapExposedPlayWhenReady(false, PlayerStatus.BUFFERING))
        assertFalse(MusicService.mapExposedPlayWhenReady(false, PlayerStatus.PLAYING))
        assertTrue(MusicService.mapExposedPlayWhenReady(true, PlayerStatus.PLAYING))
        assertFalse(MusicService.mapExposedPlayWhenReady(false, PlayerStatus.PAUSED))
    }

    @Test
    fun shouldShowPauseActionAndReleasePlaybackLocks_respectRealPauseWhilePreservingBuffering() {
        assertTrue(MusicService.shouldShowPauseAction(playerPlayWhenReady = true, controllerStatus = PlayerStatus.PLAYING))
        assertTrue(MusicService.shouldShowPauseAction(playerPlayWhenReady = false, controllerStatus = PlayerStatus.BUFFERING))
        assertFalse(MusicService.shouldShowPauseAction(playerPlayWhenReady = false, controllerStatus = PlayerStatus.PLAYING))
        assertFalse(MusicService.shouldShowPauseAction(playerPlayWhenReady = false, controllerStatus = PlayerStatus.PAUSED))
        assertFalse(MusicService.shouldShowPauseAction(playerPlayWhenReady = true, controllerStatus = PlayerStatus.ERROR))
        assertFalse(MusicService.shouldShowPauseAction(playerPlayWhenReady = true, controllerStatus = PlayerStatus.ENDED))
        assertFalse(MusicService.shouldShowPauseAction(playerPlayWhenReady = true, controllerStatus = PlayerStatus.IDLE))

        assertFalse(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = false, controllerStatus = PlayerStatus.BUFFERING))
        assertFalse(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = true, controllerStatus = PlayerStatus.PLAYING))
        assertTrue(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = false, controllerStatus = PlayerStatus.PLAYING))
        assertTrue(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = false, controllerStatus = PlayerStatus.PAUSED))
        assertTrue(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = true, controllerStatus = PlayerStatus.ERROR))
        assertTrue(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = true, controllerStatus = PlayerStatus.ENDED))
        assertTrue(MusicService.shouldReleasePlaybackLocks(playerPlayWhenReady = true, controllerStatus = PlayerStatus.IDLE))
    }

    @Test
    fun shouldKeepServiceAliveOnTaskRemoved_keepsAliveDuringPlayingOrBuffering() {
        assertTrue(
            MusicService.shouldKeepServiceAliveOnTaskRemoved(
                hasPlayer = true,
                playerPlayWhenReady = false,
                playerMediaItemCount = 0,
                controllerStatus = PlayerStatus.BUFFERING,
                hasCurrentTrack = true
            )
        )
        assertTrue(
            MusicService.shouldKeepServiceAliveOnTaskRemoved(
                hasPlayer = true,
                playerPlayWhenReady = true,
                playerMediaItemCount = 1,
                controllerStatus = PlayerStatus.PLAYING,
                hasCurrentTrack = true
            )
        )
        assertFalse(
            MusicService.shouldKeepServiceAliveOnTaskRemoved(
                hasPlayer = true,
                playerPlayWhenReady = false,
                playerMediaItemCount = 1,
                controllerStatus = PlayerStatus.PAUSED,
                hasCurrentTrack = true
            )
        )
        assertFalse(
            MusicService.shouldKeepServiceAliveOnTaskRemoved(
                hasPlayer = true,
                playerPlayWhenReady = false,
                playerMediaItemCount = 0,
                controllerStatus = PlayerStatus.IDLE,
                hasCurrentTrack = false
            )
        )
    }

    @Test
    fun shouldExitForegroundForIdleEmptyQueue_onlyWhenCompletelyIdleAndEmpty() {
        assertTrue(
            MusicService.shouldExitForegroundForIdleEmptyQueue(
                state = PlaybackState(
                    status = PlayerStatus.IDLE,
                    currentTrack = null,
                    queueTracks = emptyList()
                ),
                isPlayerPlaying = false
            )
        )
        assertFalse(
            MusicService.shouldExitForegroundForIdleEmptyQueue(
                state = PlaybackState(
                    status = PlayerStatus.IDLE,
                    currentTrack = sampleTrack(),
                    queueTracks = listOf(sampleTrack())
                ),
                isPlayerPlaying = false
            )
        )
        assertFalse(
            MusicService.shouldExitForegroundForIdleEmptyQueue(
                state = PlaybackState(
                    status = PlayerStatus.PAUSED,
                    currentTrack = null,
                    queueTracks = emptyList()
                ),
                isPlayerPlaying = false
            )
        )
        assertFalse(
            MusicService.shouldExitForegroundForIdleEmptyQueue(
                state = PlaybackState(
                    status = PlayerStatus.IDLE,
                    currentTrack = null,
                    queueTracks = emptyList()
                ),
                isPlayerPlaying = true
            )
        )
    }

    @Test
    fun resolveDisplayedMediaText_preservesTrackTitleAndArtistWhenBluetoothLyricsDisabled() {
        val displayed = MusicService.resolveDisplayedMediaText(
            trackTitle = "七里香",
            artist = "周杰伦",
            lyric = "窗外的麻雀 在电线杆上多嘴",
            isPlaying = true,
            bluetoothLyricsEnabled = false
        )
        assertEquals("七里香", displayed.title)
        assertEquals("周杰伦", displayed.artist)
        assertEquals("周杰伦", displayed.subtitle)
    }

    @Test
    fun resolveDisplayedMediaText_swapsLyricIntoTitleOnlyWhenBluetoothLyricsEnabledAndPlaying() {
        val playingDisplayed = MusicService.resolveDisplayedMediaText(
            trackTitle = "七里香",
            artist = "周杰伦",
            lyric = "窗外的麻雀 在电线杆上多嘴",
            isPlaying = true,
            bluetoothLyricsEnabled = true
        )
        assertEquals("窗外的麻雀 在电线杆上多嘴", playingDisplayed.title)
        assertEquals("七里香", playingDisplayed.artist)
        assertEquals("窗外的麻雀 在电线杆上多嘴", playingDisplayed.subtitle)

        val pausedDisplayed = MusicService.resolveDisplayedMediaText(
            trackTitle = "七里香",
            artist = "周杰伦",
            lyric = "窗外的麻雀 在电线杆上多嘴",
            isPlaying = false,
            bluetoothLyricsEnabled = true
        )
        assertEquals("七里香", pausedDisplayed.title)
        assertEquals("周杰伦", pausedDisplayed.artist)

        val blankLyricDisplayed = MusicService.resolveDisplayedMediaText(
            trackTitle = "七里香",
            artist = "周杰伦",
            lyric = "   ",
            isPlaying = true,
            bluetoothLyricsEnabled = true
        )
        assertEquals("七里香", blankLyricDisplayed.title)
        assertEquals("周杰伦", blankLyricDisplayed.artist)
    }

    @Test
    fun resolveNextQueueIndex_repeatsCurrentOnAutoAdvanceAndAdvancesManuallyInRepeatOne() {
        assertEquals(
            2,
            MusicPlayerController.resolveNextQueueIndex(
                queueSize = 4,
                currentIndex = 2,
                playbackMode = PlaybackMode.REPEAT_ONE,
                isAutoAdvance = true
            )
        )
        assertEquals(
            3,
            MusicPlayerController.resolveNextQueueIndex(
                queueSize = 4,
                currentIndex = 2,
                playbackMode = PlaybackMode.REPEAT_ONE,
                isAutoAdvance = false
            )
        )
        assertEquals(
            0,
            MusicPlayerController.resolveNextQueueIndex(
                queueSize = 4,
                currentIndex = 3,
                playbackMode = PlaybackMode.REPEAT_ONE,
                isAutoAdvance = false
            )
        )
    }

    @Test
    fun resolveNextQueueIndex_handlesSequentialAndShuffleWithHistoryDedup() {
        assertEquals(
            0,
            MusicPlayerController.resolveNextQueueIndex(
                queueSize = 3,
                currentIndex = 2,
                playbackMode = PlaybackMode.SEQUENTIAL,
                isAutoAdvance = true
            )
        )

        var capturedCandidates: List<Int> = emptyList()
        val picked = MusicPlayerController.resolveNextQueueIndex(
            queueSize = 4,
            currentIndex = 1,
            playbackMode = PlaybackMode.SHUFFLE,
            isAutoAdvance = true,
            recentHistory = setOf(0, 2),
            randomPicker = { candidates ->
                capturedCandidates = candidates
                candidates.first()
            }
        )
        assertEquals(listOf(3), capturedCandidates)
        assertEquals(3, picked)
    }

    @Test
    fun exposedStatePlayerListener_overridesEveryPlayerListenerMethod() {
        val interfaceMethods = Player.Listener::class.java.declaredMethods
            .filter { !it.isSynthetic && !java.lang.reflect.Modifier.isStatic(it.modifiers) }
        for (method in interfaceMethods) {
            val declared = runCatching {
                ExposedStatePlayerListener::class.java.getDeclaredMethod(
                    method.name,
                    *method.parameterTypes
                )
            }.getOrNull()
            assertTrue(
                "ExposedStatePlayerListener 必须显式覆写 Player.Listener.${method.name}(${method.parameterTypes.joinToString { it.simpleName }})",
                declared != null
            )
        }
    }

    @Test
    fun exposedStatePlayerListener_forwardsSeekCommandsAndEventsWhileMappingPlaybackState() {
        var receivedCommands: Player.Commands? = null
        var receivedIsPlaying: Boolean? = null
        var receivedDiscontinuityReason: Int? = null
        var receivedTimeline: Timeline? = null
        var receivedTracks: Tracks? = null
        var receivedPlaybackState: Int? = null

        val delegate = object : Player.Listener {
            override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                receivedCommands = availableCommands
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                receivedIsPlaying = isPlaying
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                receivedDiscontinuityReason = reason
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                receivedTimeline = timeline
            }

            override fun onTracksChanged(tracks: Tracks) {
                receivedTracks = tracks
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                receivedPlaybackState = playbackState
            }
        }

        val exposedCommands = Player.Commands.Builder().build()
        val wrapper = ExposedStatePlayerListener(
            delegate = delegate,
            statusProvider = { PlayerStatus.BUFFERING },
            availableCommandsProvider = { exposedCommands }
        )

        wrapper.onAvailableCommandsChanged(Player.Commands.EMPTY)
        wrapper.onIsPlayingChanged(true)
        val posInfo = Player.PositionInfo(null, 0, null, null, 0, 1000L, 1000L, -1, -1)
        wrapper.onPositionDiscontinuity(posInfo, posInfo, Player.DISCONTINUITY_REASON_SEEK)
        wrapper.onTimelineChanged(Timeline.EMPTY, Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE)
        wrapper.onTracksChanged(Tracks.EMPTY)
        wrapper.onPlaybackStateChanged(Player.STATE_ENDED)

        org.junit.Assert.assertSame(exposedCommands, receivedCommands)
        assertEquals(true, receivedIsPlaying)
        assertEquals(Player.DISCONTINUITY_REASON_SEEK, receivedDiscontinuityReason)
        assertEquals(Timeline.EMPTY, receivedTimeline)
        assertEquals(Tracks.EMPTY, receivedTracks)
        assertEquals(Player.STATE_BUFFERING, receivedPlaybackState)
    }

    @Test
    fun streamRecoveryErrorHelpers_classifyRecoverableErrorsAndRetryDelays() {
        assertTrue(MusicPlayerController.isRecoverablePlaybackError(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS))
        assertTrue(MusicPlayerController.isRecoverablePlaybackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED))
        assertTrue(MusicPlayerController.isRecoverablePlaybackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT))
        assertTrue(MusicPlayerController.isRecoverablePlaybackError(PlaybackException.ERROR_CODE_IO_UNSPECIFIED))
        assertFalse(MusicPlayerController.isRecoverablePlaybackError(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))

        assertTrue(MusicPlayerController.isRecoverablePreparationError(IOException("timeout"), isOnline = true))
        assertTrue(
            MusicPlayerController.isRecoverablePreparationError(
                RuntimeException("wrapped", java.net.SocketTimeoutException("read timed out")),
                isOnline = true
            )
        )
        assertTrue(MusicPlayerController.isRecoverablePreparationError(IllegalStateException("offline"), isOnline = false))
        assertFalse(
            MusicPlayerController.isRecoverablePreparationError(
                ApiHttpException(httpStatusCode = 404, apiErrorCode = 404, apiMessage = "missing", message = "Not Found"),
                isOnline = true
            )
        )

        assertEquals(1_000L, MusicPlayerController.resolveStreamRetryDelayMs(1))
        assertEquals(2_500L, MusicPlayerController.resolveStreamRetryDelayMs(2))
        assertEquals(2_500L, MusicPlayerController.resolveStreamRetryDelayMs(3))
    }

    @Test
    fun stripRemoteUrlsExceptCurrent_clearsNeighborRemoteUrlsWhilePreservingCurrentAndLocal() {
        val current = sampleTrack(id = 1L).copy(playableUrl = "https://cdn.example.com/1.flac")
        val nextRemote = sampleTrack(id = 2L).copy(playableUrl = "https://cdn.example.com/2.flac")
        val prevLocal = sampleTrack(id = 3L).copy(playableUrl = "content://media/external/audio/media/3")

        val result = MusicPlayerController.stripRemoteUrlsExceptCurrent(
            queue = listOf(prevLocal, current, nextRemote),
            currentIndex = 1
        )

        assertEquals("content://media/external/audio/media/3", result[0].playableUrl)
        assertEquals("https://cdn.example.com/1.flac", result[1].playableUrl)
        assertNull(result[2].playableUrl)
    }

    @Test
    fun shouldAttemptNetworkRecovery_triggersOnlyForOnlineRecoverableRemoteTracks() {
        val remoteTrack = sampleTrack(id = 10L).copy(playableUrl = "https://cdn.example.com/10.mp3")
        val localTrack = sampleTrack(id = 11L).copy(playableUrl = "/storage/emulated/0/Music/test.flac")

        assertTrue(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.ERROR,
                currentTrack = remoteTrack,
                pendingNetworkRecovery = true,
                isOnline = true,
                isPlayerPlayWhenReady = false
            )
        )
        assertTrue(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.BUFFERING,
                currentTrack = remoteTrack,
                pendingNetworkRecovery = false,
                isOnline = true,
                isPlayerPlayWhenReady = true
            )
        )
        // 手动暂停、非恢复性错误、本地曲目或仍离线时均不触发自动续播
        assertFalse(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.PAUSED,
                currentTrack = remoteTrack,
                pendingNetworkRecovery = true,
                isOnline = true,
                isPlayerPlayWhenReady = false
            )
        )
        assertFalse(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.ERROR,
                currentTrack = remoteTrack,
                pendingNetworkRecovery = false,
                isOnline = true,
                isPlayerPlayWhenReady = false
            )
        )
        assertFalse(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.ERROR,
                currentTrack = localTrack,
                pendingNetworkRecovery = true,
                isOnline = true,
                isPlayerPlayWhenReady = false
            )
        )
        assertFalse(
            MusicPlayerController.shouldAttemptNetworkRecovery(
                status = PlayerStatus.BUFFERING,
                currentTrack = remoteTrack,
                pendingNetworkRecovery = false,
                isOnline = false,
                isPlayerPlayWhenReady = true
            )
        )
    }

    @Test
    fun shouldSyncPlayerProgress_blocksPreviousTrackPositionLeakDuringTrackSwitchAndError() {
        assertTrue(
            MusicPlayerController.shouldSyncPlayerProgress(
                status = PlayerStatus.PLAYING,
                activeMediaId = "2002",
                currentTrackId = 2002L
            )
        )
        // ExoPlayer 仍加载着上一首歌 (1001)，而控制器已切到新歌 (2002)：严禁同步上一首歌的进度
        assertFalse(
            MusicPlayerController.shouldSyncPlayerProgress(
                status = PlayerStatus.PLAYING,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
        assertFalse(
            MusicPlayerController.shouldSyncPlayerProgress(
                status = PlayerStatus.BUFFERING,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
        assertFalse(
            MusicPlayerController.shouldSyncPlayerProgress(
                status = PlayerStatus.ERROR,
                activeMediaId = "1001",
                currentTrackId = 2002L
            )
        )
        assertFalse(
            MusicPlayerController.shouldSyncPlayerProgress(
                status = PlayerStatus.PAUSED,
                activeMediaId = "2002",
                currentTrackId = 2002L
            )
        )
    }

    @Test
    fun resolveNextQueueIndexWithPlan_consumesPlannedShuffleIndexAndValidatesBounds() {
        var fallbackPicked = false
        val consumed = MusicPlayerController.resolveNextQueueIndexWithPlan(
            queueSize = 5,
            currentIndex = 1,
            playbackMode = PlaybackMode.SHUFFLE,
            isAutoAdvance = true,
            plannedShuffleIndex = 4,
            randomPicker = {
                fallbackPicked = true
                it.first()
            }
        )
        assertEquals(4, consumed)
        assertFalse(fallbackPicked)

        // 若预选索引与当前曲目冲突或越界，则安全回退到正常随机抽取
        val fallback = MusicPlayerController.resolveNextQueueIndexWithPlan(
            queueSize = 5,
            currentIndex = 1,
            playbackMode = PlaybackMode.SHUFFLE,
            isAutoAdvance = true,
            plannedShuffleIndex = 1,
            recentHistory = setOf(0, 2, 3),
            randomPicker = { candidates -> candidates.first() }
        )
        assertEquals(4, fallback)

        // 顺序模式下忽略随机预选索引
        val sequential = MusicPlayerController.resolveNextQueueIndexWithPlan(
            queueSize = 5,
            currentIndex = 1,
            playbackMode = PlaybackMode.SEQUENTIAL,
            isAutoAdvance = true,
            plannedShuffleIndex = 4
        )
        assertEquals(2, sequential)
    }
}
