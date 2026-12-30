package com.example.seteasecloudmusic.core.player

import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import com.example.seteasecloudmusic.core.settings.TrackClickBehavior
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackClickBehaviorTest {

    private fun track(id: Long): Track = Track(
        id = id,
        title = "歌曲 $id",
        durationMs = 200_000L,
        artists = listOf(Artist(id = id, name = "歌手 $id")),
        album = Album(id = id, title = "专辑 $id")
    )

    @Test
    fun `resolveTrackClickBehavior defaults to replace queue and parses valid values`() {
        assertEquals(
            TrackClickBehavior.REPLACE_QUEUE,
            PlayerSettingsManager.resolveTrackClickBehavior(null)
        )
        assertEquals(
            TrackClickBehavior.REPLACE_QUEUE,
            PlayerSettingsManager.resolveTrackClickBehavior("")
        )
        assertEquals(
            TrackClickBehavior.REPLACE_QUEUE,
            PlayerSettingsManager.resolveTrackClickBehavior("INVALID_MODE")
        )
        assertEquals(
            TrackClickBehavior.REPLACE_QUEUE,
            PlayerSettingsManager.resolveTrackClickBehavior(TrackClickBehavior.REPLACE_QUEUE.name)
        )
        assertEquals(
            TrackClickBehavior.INSERT_SINGLE,
            PlayerSettingsManager.resolveTrackClickBehavior(TrackClickBehavior.INSERT_SINGLE.name)
        )
    }

    @Test
    fun `resolveSingleTrackInsertAndPlay initializes single item when queue is empty`() {
        val target = track(10L)
        val result = MusicPlayerController.resolveSingleTrackInsertAndPlay(
            currentQueue = emptyList(),
            currentIndex = -1,
            track = target
        )

        assertEquals(listOf(10L), result.updatedQueue.map { it.id })
        assertEquals(0, result.targetIndex)
        assertEquals(0, result.insertedAtIndex)
        assertFalse(result.isAlreadyCurrent)
    }

    @Test
    fun `resolveSingleTrackInsertAndPlay inserts new track right after current track`() {
        val queue = listOf(track(1L), track(2L), track(3L))
        val result = MusicPlayerController.resolveSingleTrackInsertAndPlay(
            currentQueue = queue,
            currentIndex = 0,
            track = track(99L)
        )

        assertEquals(listOf(1L, 99L, 2L, 3L), result.updatedQueue.map { it.id })
        assertEquals(1, result.targetIndex)
        assertEquals(1, result.insertedAtIndex)
        assertFalse(result.isAlreadyCurrent)
    }

    @Test
    fun `resolveSingleTrackInsertAndPlay appends new track when currentIndex is out of range`() {
        val queue = listOf(track(1L), track(2L))
        val result = MusicPlayerController.resolveSingleTrackInsertAndPlay(
            currentQueue = queue,
            currentIndex = -1,
            track = track(99L)
        )

        assertEquals(listOf(1L, 2L, 99L), result.updatedQueue.map { it.id })
        assertEquals(2, result.targetIndex)
        assertEquals(2, result.insertedAtIndex)
        assertFalse(result.isAlreadyCurrent)
    }

    @Test
    fun `resolveSingleTrackInsertAndPlay jumps to existing track without duplicating or reordering`() {
        val queue = listOf(track(1L), track(2L), track(3L))
        val result = MusicPlayerController.resolveSingleTrackInsertAndPlay(
            currentQueue = queue,
            currentIndex = 0,
            track = track(3L)
        )

        assertEquals(listOf(1L, 2L, 3L), result.updatedQueue.map { it.id })
        assertEquals(2, result.targetIndex)
        assertNull(result.insertedAtIndex)
        assertFalse(result.isAlreadyCurrent)
    }

    @Test
    fun `resolveSingleTrackInsertAndPlay recognizes clicking currently playing track`() {
        val queue = listOf(track(1L), track(2L), track(3L))
        val result = MusicPlayerController.resolveSingleTrackInsertAndPlay(
            currentQueue = queue,
            currentIndex = 1,
            track = track(2L)
        )

        assertEquals(listOf(1L, 2L, 3L), result.updatedQueue.map { it.id })
        assertEquals(1, result.targetIndex)
        assertNull(result.insertedAtIndex)
        assertTrue(result.isAlreadyCurrent)
    }

    @Test
    fun `updateHistoryForSingleTrackJump shifts indices at or after insertion and appends previous index`() {
        val updated = MusicPlayerController.updateHistoryForSingleTrackJump(
            history = listOf(0, 2, 1),
            previousIndex = 0,
            previousQueueSize = 3,
            insertedAtIndex = 1
        )
        assertEquals(listOf(0, 3, 2, 0), updated)
    }

    @Test
    fun `updateHistoryForSingleTrackJump appends previous index without shifting when jumping in place`() {
        val updated = MusicPlayerController.updateHistoryForSingleTrackJump(
            history = listOf(1),
            previousIndex = 0,
            previousQueueSize = 3,
            insertedAtIndex = null
        )
        assertEquals(listOf(1, 0), updated)
    }

    @Test
    fun `updateHistoryForSingleTrackJump trims history to max size`() {
        val updated = MusicPlayerController.updateHistoryForSingleTrackJump(
            history = listOf(0, 1, 2),
            previousIndex = 3,
            previousQueueSize = 4,
            insertedAtIndex = null,
            maxHistorySize = 3
        )
        assertEquals(listOf(1, 2, 3), updated)
    }
}
