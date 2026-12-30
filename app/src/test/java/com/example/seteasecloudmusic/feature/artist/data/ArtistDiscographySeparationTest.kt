package com.example.seteasecloudmusic.feature.artist.data

import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseCategory
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseClassifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtistDiscographySeparationTest {

    @Test
    fun classify_distinguishesAlbumsSinglesEpsAndLiveAccurately() {
        assertEquals(
            ArtistReleaseCategory.ALBUM,
            ArtistReleaseClassifier.classify("最伟大的作品", "专辑", "录音室版", 12)
        )
        assertEquals(
            ArtistReleaseCategory.ALBUM,
            ArtistReleaseClassifier.classify("陈奕迅精选集", "精选集", "录音室版", 20)
        )
        assertEquals(
            ArtistReleaseCategory.SINGLE_AND_EP,
            ArtistReleaseClassifier.classify("即兴曲", "Single", "录音室版", 1)
        )
        assertEquals(
            ArtistReleaseCategory.SINGLE_AND_EP,
            ArtistReleaseClassifier.classify("寻找周杰伦", "EP", "录音室版", 4)
        )
        assertEquals(
            ArtistReleaseCategory.SINGLE_AND_EP,
            ArtistReleaseClassifier.classify("Cruel Summer (Live from TS)", "Single", "现场版", 1)
        )
        assertEquals(
            ArtistReleaseCategory.LIVE,
            ArtistReleaseClassifier.classify("周杰伦地表最强世界巡回演唱会", "专辑", "现场版", 25)
        )
        assertEquals(
            ArtistReleaseCategory.LIVE,
            ArtistReleaseClassifier.classify("EasON AIR", "EP", "现场版", 6)
        )
        // subType 明确为录音室版时，不因标题含 Live 误判为现场专辑
        assertEquals(
            ArtistReleaseCategory.ALBUM,
            ArtistReleaseClassifier.classify("Live Forever", "专辑", "录音室版", 10)
        )
        // subType 缺失时，标题带演唱会关键字归入现场专辑
        assertEquals(
            ArtistReleaseCategory.LIVE,
            ArtistReleaseClassifier.classify("2004 无与伦比演唱会", "专辑", "", 25)
        )
        // type/subType 均缺失时按曲目数兜底
        assertEquals(
            ArtistReleaseCategory.SINGLE_AND_EP,
            ArtistReleaseClassifier.classify("无标签单曲", null, null, 2)
        )
        assertEquals(
            ArtistReleaseCategory.ALBUM,
            ArtistReleaseClassifier.classify("无标签专辑", null, null, 10)
        )
    }

    @Test
    fun partition_sortsDescendingAndPicksPrimaryValidLatestRelease() {
        val nowMs = 1_800_000_000_000L
        val releases = listOf(
            // 故意乱序输入，模拟网易云局部乱序返回
            ArtistAlbum(
                id = 1L,
                title = "旧专辑",
                coverUrl = null,
                publishYear = 2022,
                trackCount = 10,
                publishTimeMs = 1_650_000_000_000L,
                category = ArtistReleaseCategory.ALBUM,
                isPrimaryArtist = true
            ),
            ArtistAlbum(
                id = 2L,
                title = "异常未来时间戳专辑",
                coverUrl = null,
                publishYear = 2099,
                trackCount = 10,
                publishTimeMs = nowMs + 10L * 365L * 24L * 60L * 60L * 1000L,
                category = ArtistReleaseCategory.ALBUM,
                isPrimaryArtist = true
            ),
            ArtistAlbum(
                id = 3L,
                title = "客串合作单曲（时间更新但非主艺人）",
                coverUrl = null,
                publishYear = 2026,
                trackCount = 1,
                publishTimeMs = 1_795_000_000_000L,
                category = ArtistReleaseCategory.SINGLE_AND_EP,
                isPrimaryArtist = false
            ),
            ArtistAlbum(
                id = 4L,
                title = "本人最新单曲",
                coverUrl = null,
                publishYear = 2026,
                trackCount = 1,
                publishTimeMs = 1_790_000_000_000L,
                category = ArtistReleaseCategory.SINGLE_AND_EP,
                isPrimaryArtist = true
            ),
            ArtistAlbum(
                id = 5L,
                title = "演唱会现场",
                coverUrl = null,
                publishYear = 2024,
                trackCount = 22,
                publishTimeMs = 1_720_000_000_000L,
                category = ArtistReleaseCategory.LIVE,
                isPrimaryArtist = true
            )
        )

        val discography = ArtistReleaseClassifier.partition(releases, nowMs = nowMs)

        assertEquals(4L, discography.latestRelease?.id)
        assertEquals(listOf(2L, 1L), discography.studioAlbums.map { it.id })
        assertEquals(listOf(3L, 4L), discography.singlesAndEps.map { it.id })
        assertEquals(listOf(5L), discography.liveAlbums.map { it.id })
    }

    @Test
    fun repository_separatesDiscographyCategoriesAndFixesPagingAndTopSongs() = runBlocking {
        val fakeService = FakeArtistService(
            albumsResponse = ArtistAlbumsResponse(
                code = 200,
                more = false,
                hotAlbums = listOf(
                    ArtistAlbumItemResponse(
                        id = 101L,
                        name = "录音室大碟",
                        coverUrl = "http://img.example/101.jpg",
                        size = 12,
                        publishTime = 1_750_000_000_000L,
                        type = "专辑",
                        subType = "录音室版",
                        artist = ArtistSongArtistResponse(id = 6452L, name = "周杰伦")
                    ),
                    ArtistAlbumItemResponse(
                        id = 102L,
                        name = "最新单曲",
                        coverUrl = "http://img.example/102.jpg",
                        size = 1,
                        publishTime = 1_770_000_000_000L,
                        type = "Single",
                        subType = "录音室版",
                        artist = ArtistSongArtistResponse(id = 6452L, name = "周杰伦")
                    ),
                    ArtistAlbumItemResponse(
                        id = 103L,
                        name = "地表最强世界巡回演唱会",
                        coverUrl = "http://img.example/103.jpg",
                        size = 25,
                        publishTime = 1_570_000_000_000L,
                        type = "专辑",
                        subType = "现场版",
                        artist = ArtistSongArtistResponse(id = 6452L, name = "周杰伦")
                    ),
                    ArtistAlbumItemResponse(
                        id = 104L,
                        name = "合作单曲",
                        coverUrl = "http://img.example/104.jpg",
                        size = 1,
                        publishTime = 1_780_000_000_000L,
                        type = "Single",
                        subType = "录音室版",
                        artist = ArtistSongArtistResponse(id = 9999L, name = "合作艺人"),
                        artists = listOf(
                            ArtistSongArtistResponse(id = 9999L, name = "合作艺人"),
                            ArtistSongArtistResponse(id = 6452L, name = "周杰伦")
                        )
                    )
                )
            ),
            topSongsResponse = ArtistSongsResponse(
                code = 200,
                songs = listOf(
                    ArtistSongItemResponse(
                        id = 201L,
                        name = "可播热门曲",
                        fee = 1,
                        publishTime = null,
                        album = ArtistSongAlbumResponse(
                            id = 101L,
                            name = "录音室大碟",
                            coverUrl = "http://img.example/101.jpg",
                            publishTime = 1_750_000_000_000L
                        ),
                        privilege = ArtistSongPrivilegeResponse(st = 0, pl = 320000L)
                    ),
                    ArtistSongItemResponse(
                        id = 202L,
                        name = "无版权灰曲",
                        fee = 0,
                        publishTime = 1_700_000_000_000L,
                        privilege = ArtistSongPrivilegeResponse(st = -200, pl = 0L)
                    )
                )
            )
        )

        val repo = ArtistRepositoryImpl(fakeService)

        val discography = repo.getArtistDiscography(artistId = 6452L, limit = 4, offset = 0).getOrThrow()
        assertEquals(102L, discography.latestRelease?.id)
        assertEquals(listOf(101L), discography.studioAlbums.map { it.id })
        assertEquals(listOf(104L, 102L), discography.singlesAndEps.map { it.id })
        assertEquals(listOf(103L), discography.liveAlbums.map { it.id })
        assertEquals(4, discography.nextOffset)
        // rawCount == limit 但服务端 more == false 时，不应错误地标记 hasMore = true
        assertFalse(discography.hasMore)

        val liveOnly = repo.getArtistAlbums(
            artistId = 6452L,
            limit = 4,
            offset = 0,
            category = ArtistReleaseCategory.LIVE
        ).getOrThrow()
        assertEquals(listOf(103L), liveOnly.items.map { it.id })

        val latest = repo.getArtistLatestRelease(artistId = 6452L).getOrThrow()
        assertNotNull(latest)
        assertEquals(102L, latest?.id)

        val topSongs = repo.getArtistTopSongs(artistId = 6452L).getOrThrow()
        assertEquals(2, topSongs.tracks.size)
        assertTrue(topSongs.tracks[0].isPlayable)
        assertFalse(topSongs.tracks[1].isPlayable)
        // 单曲 publishTime 为空时，成功从 album.publishTime 回填年份
        assertEquals(2025, topSongs.publishYears[201L])
    }

    private class FakeArtistService(
        private val albumsResponse: ArtistAlbumsResponse,
        private val topSongsResponse: ArtistSongsResponse
    ) : ArtistService {
        override suspend fun getArtistTopSongs(artistId: Long): ArtistSongsResponse = topSongsResponse

        override suspend fun getArtistSongs(
            artistId: Long,
            order: String,
            limit: Int,
            offset: Int
        ): ArtistSongsResponse = topSongsResponse

        override suspend fun getArtistAlbums(
            artistId: Long,
            limit: Int,
            offset: Int
        ): ArtistAlbumsResponse = albumsResponse

        override suspend fun getAlbumDetail(albumId: Long): ArtistAlbumDetailResponse =
            ArtistAlbumDetailResponse(code = 200)

        override suspend fun getArtistDescription(artistId: Long): ArtistDescriptionResponse =
            ArtistDescriptionResponse(code = 200)

        override suspend fun getArtistDetail(artistId: Long): ArtistDetailResponse =
            ArtistDetailResponse(code = 200)

        override suspend fun getArtistUserPlaylists(
            uid: Long,
            limit: Int,
            offset: Int
        ): ArtistUserPlaylistsResponse = ArtistUserPlaylistsResponse(code = 200)

        override suspend fun getSimilarArtists(artistId: Long): SimilarArtistsResponse =
            SimilarArtistsResponse(code = 200)

        override suspend fun getTopArtistsFallback(
            limit: Int,
            offset: Int
        ): SimilarArtistsResponse = SimilarArtistsResponse(code = 200)
    }
}
