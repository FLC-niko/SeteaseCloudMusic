package com.example.seteasecloudmusic.feature.mine.presentation

import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackActionSheetNavigationTest {

    @Test
    fun `unprepared online playlist track keeps artist and album navigation enabled`() {
        val track = Track(
            id = 1974443814L,
            title = "晴天",
            artists = listOf(Artist(id = 6452L, name = "周杰伦")),
            album = Album(id = 18905L, title = "叶惠美")
        )

        assertFalse(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `online track matched to local file keeps artist and album navigation enabled`() {
        val track = Track(
            id = 1974443814L,
            title = "晴天",
            artists = listOf(Artist(id = 6452L, name = "周杰伦")),
            album = Album(id = 18905L, title = "叶惠美"),
            playableUrl = "/storage/emulated/0/Music/晴天.flac",
            audioSourceLabel = "本地音乐 · 智能匹配省流",
            audioQualityLevel = "local"
        )

        assertFalse(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `online track playing from local storage label with distinct IDs keeps navigation enabled`() {
        val track = Track(
            id = 1974443814L,
            title = "晴天",
            artists = listOf(Artist(id = 6452L, name = "周杰伦")),
            album = Album(id = 18905L, title = "叶惠美"),
            playableUrl = "content://media/external/audio/media/991",
            audioSourceLabel = "本地音乐 · 设备存储",
            audioQualityLevel = "local"
        )

        assertFalse(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `pure MediaStore local track is blocked from online detail navigation`() {
        val mediaStoreId = 991L
        val track = Track(
            id = mediaStoreId,
            title = "本地测试曲目",
            artists = listOf(Artist(id = mediaStoreId, name = "本地歌手")),
            album = Album(id = mediaStoreId, title = "本地专辑"),
            playableUrl = "content://media/external/audio/media/991",
            audioSourceLabel = "本地音乐 · MediaStore",
            audioQualityLevel = "local"
        )

        assertTrue(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `pure directory scanned local track is blocked from online detail navigation`() {
        val scannedLocalId = (123456L or 0x40000000_00000000L)
        val track = Track(
            id = scannedLocalId,
            title = "扫描曲目",
            artists = listOf(Artist(id = scannedLocalId, name = "本地歌手")),
            album = Album(id = scannedLocalId, title = "本地音乐"),
            playableUrl = "/storage/emulated/0/Download/song.mp3",
            audioSourceLabel = "本地音乐 · 目录扫描",
            audioQualityLevel = "local"
        )

        assertTrue(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `restored pure local track without source label is blocked by synthetic duplicate IDs`() {
        val localId = 4201L
        val track = Track(
            id = localId,
            title = "恢复的本地曲目",
            artists = listOf(Artist(id = localId, name = "未知歌手")),
            album = Album(id = localId, title = "本地音乐"),
            playableUrl = "/storage/emulated/0/Music/local.mp3",
            audioSourceLabel = null,
            audioQualityLevel = "local"
        )

        assertTrue(isPureLocalMetadataTrack(track))
    }

    @Test
    fun `track with non-positive id is treated as non-navigable`() {
        val track = Track(
            id = -1L,
            title = "无效曲目",
            artists = listOf(Artist(id = 6452L, name = "周杰伦")),
            album = Album(id = 18905L, title = "叶惠美")
        )

        assertTrue(isPureLocalMetadataTrack(track))
    }
}
