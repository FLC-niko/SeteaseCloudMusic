package com.example.seteasecloudmusic.feature.mine.presentation

import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LikedPlaylistShuffleCachePolicyTest {

    @Test
    fun emptyCacheIsNeverConsideredFull() {
        assertFalse(MineViewModel.isFullLikedPlaylistCache(emptyList(), expectedCount = 0))
        assertFalse(MineViewModel.isFullLikedPlaylistCache(emptyList(), expectedCount = 50))
    }

    @Test
    fun previewSizedCacheForLargePlaylistRequiresFullFetchFirst() {
        val previewTracks = createTracks(20)
        assertFalse(MineViewModel.isFullLikedPlaylistCache(previewTracks, expectedCount = 200))
    }

    @Test
    fun fullCacheOrSmallPlaylistCacheStartsImmediately() {
        val smallPlaylistTracks = createTracks(12)
        assertTrue(MineViewModel.isFullLikedPlaylistCache(smallPlaylistTracks, expectedCount = 12))

        val largeCachedTracks = createTracks(180)
        assertTrue(MineViewModel.isFullLikedPlaylistCache(largeCachedTracks, expectedCount = 200))

        assertTrue(MineViewModel.isFullLikedPlaylistCache(smallPlaylistTracks, expectedCount = 0))
    }

    private fun createTracks(count: Int): List<Track> = (1..count).map { index ->
        Track(
            id = index.toLong(),
            title = "Track $index",
            artists = listOf(Artist(id = index.toLong(), name = "Artist $index", coverUrl = null)),
            album = Album(id = index.toLong(), title = "Album $index", coverUrl = null),
            coverUrl = null,
            durationMs = 180_000L,
            playableUrl = null,
            isPlayable = true
        )
    }
}
