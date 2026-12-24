package com.example.seteasecloudmusic.core.player

import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException

class PlaybackCoordinatorsTest {

    private class FakePreparer : TrackPlaybackPreparer {
        val startedIds = mutableListOf<Long>()
        val scrobbled = mutableListOf<Pair<Long, Int>>()

        override suspend fun invoke(track: Track): Result<Track> = Result.success(track)

        override suspend fun scrobbleStart(
            trackId: Long,
            sourceId: Long?,
            title: String,
            artist: String,
            totalDurationSeconds: Int
        ): Result<Unit> {
            startedIds += trackId
            return Result.success(Unit)
        }

        override suspend fun scrobble(
            trackId: Long,
            durationSeconds: Int,
            sourceId: Long?,
            title: String,
            artist: String,
            totalDurationSeconds: Int
        ): Result<Unit> {
            scrobbled += trackId to durationSeconds
            return Result.success(Unit)
        }

        override suspend fun resolveOnlineTrackId(title: String, artist: String): Long? = null
    }

    private fun sampleTrack(
        id: Long = 1001L,
        durationMs: Long = 180_000L,
        playableUrl: String? = "https://cdn.example.com/song.flac?sign=abc",
        audioFormat: String? = "MP3",
        audioBitrateKbps: Int? = 960,
        audioQualityLevel: String? = "lossless"
    ) = Track(
        id = id,
        title = "测试单曲",
        artists = listOf(Artist(1L, "测试歌手")),
        album = Album(2L, "测试专辑", null),
        durationMs = durationMs,
        playableUrl = playableUrl,
        audioFormat = audioFormat,
        audioBitrateKbps = audioBitrateKbps,
        audioQualityLevel = audioQualityLevel
    )

    @Test
    fun `scrobble tracker reports start once and triggers milestone PLD once after 30s`() {
        var now = 1_000L
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val preparer = FakePreparer()
            val tracker = PlaybackScrobbleTracker(scope, Dispatchers.Unconfined, preparer) { now }
            val track = sampleTrack()

            tracker.onTrackStarted(track)
            assertEquals(listOf(1001L), preparer.startedIds)

            tracker.onPlaybackStarted()
            now += 15_000L
            tracker.onPlaybackPaused()
            // 暂停期间经过 60s 不计入收听时长
            now += 60_000L
            tracker.onProgressTick(track)
            assertEquals(0, preparer.scrobbled.size)

            tracker.onPlaybackStarted()
            now += 15_000L
            tracker.onProgressTick(track)
            assertEquals(listOf(1001L to 30), preparer.scrobbled)

            // 再次 tick 不重复上报
            now += 20_000L
            tracker.onProgressTick(track)
            assertEquals(1, preparer.scrobbled.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `scrobble tracker flushes when past half duration and listened at least 15s`() {
        var now = 10_000L
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val preparer = FakePreparer()
            val tracker = PlaybackScrobbleTracker(scope, Dispatchers.Unconfined, preparer) { now }
            val shortTrack = sampleTrack(id = 2002L, durationMs = 40_000L)

            tracker.onTrackStarted(shortTrack)
            tracker.onPlaybackStarted()
            now += 16_000L
            tracker.flushAndCheckScrobble(shortTrack, positionMs = 25_000)

            assertEquals(listOf(2002L to 30), preparer.scrobbled)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `withoutExpiredRemoteUrl strips remote http url and stale mp3 label while keeping local path`() {
        val remote = sampleTrack()
        val stripped = remote.withoutExpiredRemoteUrl()
        assertNull(stripped.playableUrl)
        assertNull(stripped.audioFormat)

        val local = sampleTrack(
            playableUrl = "content://media/external/audio/media/42",
            audioFormat = "FLAC",
            audioBitrateKbps = 1024
        )
        assertEquals(local, local.withoutExpiredRemoteUrl())
    }

    @Test
    fun `prefetch coordinator prefetches planned shuffle index and retries transient io error`() = runBlocking {
        val queue = listOf(
            sampleTrack(id = 1L, playableUrl = null),
            sampleTrack(id = 2L, playableUrl = null),
            sampleTrack(id = 3L, playableUrl = null),
            sampleTrack(id = 4L, playableUrl = null)
        )
        val attemptedIds = mutableListOf<Long>()
        val preparedPairs = mutableListOf<Pair<Int, Long>>()
        var evictCount = 0
        var attemptsForTrack3 = 0

        val flakyPreparer = object : TrackPlaybackPreparer {
            override suspend fun invoke(track: Track): Result<Track> {
                attemptedIds += track.id
                if (track.id == 3L && attemptsForTrack3++ == 0) {
                    return Result.failure(SocketTimeoutException("stale keep-alive"))
                }
                return Result.success(track.copy(playableUrl = "https://cdn.example.com/${track.id}.flac"))
            }

            override suspend fun scrobble(
                trackId: Long,
                durationSeconds: Int,
                sourceId: Long?,
                title: String,
                artist: String,
                totalDurationSeconds: Int
            ): Result<Unit> = Result.success(Unit)

            override suspend fun scrobbleStart(
                trackId: Long,
                sourceId: Long?,
                title: String,
                artist: String,
                totalDurationSeconds: Int
            ): Result<Unit> = Result.success(Unit)

            override suspend fun resolveOnlineTrackId(title: String, artist: String): Long? = null
        }

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val coordinator = TrackPrefetchCoordinator(
                scope = scope,
                ioDispatcher = Dispatchers.Unconfined,
                trackPlaybackPreparer = flakyPreparer,
                stateProvider = {
                    PlaybackState(
                        queueTracks = queue,
                        currentQueueIndex = 0,
                        playbackMode = PlaybackMode.SHUFFLE
                    )
                },
                lastHistoryIndexProvider = { null },
                plannedNextShuffleIndexProvider = { 2 },
                onRetryableFailure = { evictCount++ },
                onTrackPrepared = { idx, track -> preparedPairs += idx to track.id }
            )

            coordinator.prefetchNeighbors(currentIndex = 0)
            // 等待后台重试延迟（2s）完成
            val deadline = System.currentTimeMillis() + 5_000L
            while (preparedPairs.isEmpty() && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(50L)
            }

            assertEquals(listOf(3L, 3L), attemptedIds)
            assertEquals(1, evictCount)
            assertEquals(listOf(2 to 3L), preparedPairs)
            assertTrue(TrackPrefetchCoordinator.isTransientIoFailure(SocketTimeoutException("timeout")))
        } finally {
            scope.cancel()
        }
    }
}
