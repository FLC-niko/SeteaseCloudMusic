package com.example.seteasecloudmusic.feature.artist.data

import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ArtistRepositoryOptimizationTest {

    @Test
    fun timedLruCache_evictsLeastRecentlyUsedAndExpiresByTtl() {
        var now = 1_000L
        val cache = TimedLruCache<String, Int>(maxEntries = 2, ttlMs = 500L) { now }

        cache.put("a", 1)
        cache.put("b", 2)
        // 访问 a 刷新其最近使用顺序，再写入 c 时应淘汰 b
        assertEquals(1, cache.get("a"))
        cache.put("c", 3)

        assertEquals(1, cache.get("a"))
        assertNull(cache.get("b"))
        assertEquals(3, cache.get("c"))

        // 超过 TTL 后自动失效
        now += 501L
        assertNull(cache.get("a"))
        assertNull(cache.get("c"))
    }

    @Test
    fun repository_cachesSuccessfulCallsExpiresOnTtlAndNeverCachesFailures() = runBlocking {
        var now = 10_000L
        val service = CountingArtistService()
        val repo = ArtistRepositoryImpl(service) { now }

        // 第一次拉取命中网络，第二次命中缓存；getArtistAlbums 共享 discography 缓存
        val d1 = repo.getArtistDiscography(6452L, limit = 100, offset = 0).getOrThrow()
        val d2 = repo.getArtistDiscography(6452L, limit = 100, offset = 0).getOrThrow()
        val liveOnly = repo.getArtistAlbums(6452L, limit = 100, offset = 0, category = ArtistReleaseCategory.LIVE).getOrThrow()
        assertEquals(1, service.albumCalls)
        assertEquals(d1.liveAlbums, d2.liveAlbums)
        assertEquals(d1.liveAlbums, liveOnly.items)

        // 超过 5 分钟 TTL 后重新请求网络
        now += ArtistRepositoryImpl.CACHE_TTL_MS + 1L
        repo.getArtistDiscography(6452L, limit = 100, offset = 0).getOrThrow()
        assertEquals(2, service.albumCalls)

        // 失败结果不缓存，后续重试可恢复成功
        service.failNextDetail = true
        assertTrue(repo.getArtistDetail(6452L).isFailure)
        service.failNextDetail = false
        val detail = repo.getArtistDetail(6452L).getOrThrow()
        assertEquals(2, service.detailCalls)
        assertEquals("https://img.example/avatar.jpg", detail.coverUrl)
        assertEquals("https://img.example/avatar.jpg", detail.avatarUrl)
        assertEquals("Jay Chou", detail.transName)
        assertEquals("华语流行乐男歌手", detail.briefDesc)
        assertEquals(listOf("流行歌手", "音乐制作人"), detail.identifyTags)
    }

    @Test
    fun getArtistTopSongs_rethrowsCancellationWithoutTriggeringFallback() = runBlocking {
        val service = CountingArtistService().apply {
            cancelOnTopSongs = true
        }
        val repo = ArtistRepositoryImpl(service)

        try {
            repo.getArtistTopSongs(6452L)
            fail("Expected CancellationException to be rethrown")
        } catch (_: CancellationException) {
            // 取消异常必须直接上抛，且不得触发 /artist/songs 兜底请求
            assertEquals(1, service.topSongCalls)
            assertEquals(0, service.songsCalls)
        }
    }

    @Test
    fun getArtistSongs_usesRawCountOffsetAndStrictMoreFlag() = runBlocking {
        val service = CountingArtistService().apply {
            songsResponse = ArtistSongsResponse(
                code = 200,
                more = false,
                songs = listOf(
                    ArtistSongItemResponse(id = 1L, name = "A"),
                    ArtistSongItemResponse(id = 1L, name = "A-dup")
                )
            )
        }
        val repo = ArtistRepositoryImpl(service)

        val page = repo.getArtistSongs(artistId = 6452L, limit = 2, offset = 10).getOrThrow()
        assertEquals(1, page.items.size)
        // 按原始条数推进，避免重复 ID 引起 offset 漂移
        assertEquals(12, page.nextOffset)
        // more=false 时即使 rawCount == limit 也不应误判 hasMore
        assertFalse(page.hasMore)
    }

    @Test
    fun getSimilarArtists_doesNotHijackWithGlobalTopArtistsWhenEmpty() = runBlocking {
        val service = CountingArtistService()
        val repo = ArtistRepositoryImpl(service)

        val similar = repo.getSimilarArtists(6452L).getOrThrow()
        assertTrue(similar.isEmpty())
        assertEquals(1, service.similarCalls)
        assertEquals(0, service.topArtistsFallbackCalls)
    }

    private class CountingArtistService : ArtistService {
        var detailCalls = 0
        var topSongCalls = 0
        var songsCalls = 0
        var albumCalls = 0
        var similarCalls = 0
        var topArtistsFallbackCalls = 0
        var failNextDetail = false
        var cancelOnTopSongs = false
        var songsResponse = ArtistSongsResponse(code = 200)

        override suspend fun getArtistDetail(artistId: Long): ArtistDetailResponse {
            detailCalls++
            if (failNextDetail) {
                return ArtistDetailResponse(code = 500)
            }
            return ArtistDetailResponse(
                code = 200,
                data = ArtistDetailDataResponse(
                    artist = ArtistProfileResponse(
                        id = artistId,
                        name = "周杰伦",
                        coverUrl = null,
                        avatar = "http://img.example/avatar.jpg",
                        transNames = listOf("Jay Chou"),
                        briefDesc = " 华语流行乐男歌手 ",
                        identifyTag = listOf("流行歌手"),
                        identities = listOf("流行歌手", "音乐制作人")
                    )
                )
            )
        }

        override suspend fun getArtistTopSongs(artistId: Long): ArtistSongsResponse {
            topSongCalls++
            if (cancelOnTopSongs) {
                throw CancellationException("caller cancelled")
            }
            return ArtistSongsResponse(code = 200)
        }

        override suspend fun getArtistSongs(
            artistId: Long,
            order: String,
            limit: Int,
            offset: Int
        ): ArtistSongsResponse {
            songsCalls++
            return songsResponse
        }

        override suspend fun getArtistAlbums(
            artistId: Long,
            limit: Int,
            offset: Int
        ): ArtistAlbumsResponse {
            albumCalls++
            return ArtistAlbumsResponse(
                code = 200,
                more = false,
                hotAlbums = listOf(
                    ArtistAlbumItemResponse(
                        id = 1L,
                        name = "演唱会",
                        size = 20,
                        publishTime = 1_700_000_000_000L,
                        type = "专辑",
                        subType = "现场版",
                        artist = ArtistSongArtistResponse(id = artistId)
                    )
                )
            )
        }

        override suspend fun getAlbumDetail(albumId: Long): ArtistAlbumDetailResponse =
            ArtistAlbumDetailResponse(code = 200)

        override suspend fun getArtistDescription(artistId: Long): ArtistDescriptionResponse =
            ArtistDescriptionResponse(code = 200)

        override suspend fun getArtistUserPlaylists(
            uid: Long,
            limit: Int,
            offset: Int
        ): ArtistUserPlaylistsResponse = ArtistUserPlaylistsResponse(code = 200)

        override suspend fun getSimilarArtists(artistId: Long): SimilarArtistsResponse {
            similarCalls++
            return SimilarArtistsResponse(code = 200, artists = emptyList())
        }

        override suspend fun getTopArtistsFallback(
            limit: Int,
            offset: Int
        ): SimilarArtistsResponse {
            topArtistsFallbackCalls++
            return SimilarArtistsResponse(
                code = 200,
                artists = listOf(SimilarArtistItemResponse(id = 999L, name = "TopChartArtist"))
            )
        }
    }
}
