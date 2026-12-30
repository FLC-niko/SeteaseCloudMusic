package com.example.seteasecloudmusic.feature.artist.data

import com.example.seteasecloudmusic.core.common.runCatchingCancellable
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.AudioQuality
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbumDetail
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDescription
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDescriptionSection
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDetailInfo
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDiscography
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistFavoritePlaylist
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseCategory
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseClassifier
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSongOrder
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSummary
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistTopSongsResult
import com.example.seteasecloudmusic.feature.artist.domain.model.PagedResult
import com.example.seteasecloudmusic.feature.artist.domain.repository.ArtistRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

/**
 * 歌手详情页数据仓库实现。
 * 负责拉取歌手资料、简介、热门歌曲、专辑发行目录、爱听歌单与相似歌手，
 * 并内置短时内存 LRU 缓存以消除相似艺人往返与重复打开专辑时的冗余请求。
 */
class ArtistRepositoryImpl internal constructor(
    private val artistService: ArtistService,
    private val clockMs: () -> Long
) : ArtistRepository {

    @Inject
    constructor(artistService: ArtistService) : this(
        artistService = artistService,
        clockMs = System::currentTimeMillis
    )

    private data class DiscographyCacheKey(
        val artistId: Long,
        val limit: Int,
        val offset: Int
    )

    private val detailCache = TimedLruCache<Long, ArtistDetailInfo>(ARTIST_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val descriptionCache = TimedLruCache<Long, ArtistDescription>(ARTIST_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val topSongsCache = TimedLruCache<Long, ArtistTopSongsResult>(ARTIST_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val discographyCache = TimedLruCache<DiscographyCacheKey, ArtistDiscography>(DISCOGRAPHY_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val albumDetailCache = TimedLruCache<Long, ArtistAlbumDetail>(ALBUM_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val favoritePlaylistsCache = TimedLruCache<Long, List<ArtistFavoritePlaylist>>(ARTIST_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)
    private val similarArtistsCache = TimedLruCache<Long, List<ArtistSummary>>(ARTIST_CACHE_CAPACITY, CACHE_TTL_MS, clockMs)

    fun clearCache() {
        detailCache.clear()
        descriptionCache.clear()
        topSongsCache.clear()
        discographyCache.clear()
        albumDetailCache.clear()
        favoritePlaylistsCache.clear()
        similarArtistsCache.clear()
    }

    override suspend fun getArtistDetail(artistId: Long): Result<ArtistDetailInfo> {
        detailCache.get(artistId)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getArtistDetail(artistId)
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val profile = response.data?.artist
            val coverUrl = (
                profile?.coverUrl
                    ?: response.data?.cover
                    ?: profile?.avatar
                    ?: profile?.picUrl
                ).normalizeHttps()
            val avatarUrl = (
                profile?.avatar
                    ?: profile?.picUrl
                    ?: profile?.coverUrl
                    ?: response.data?.cover
                ).normalizeHttps()
            val identifyTags = (profile?.identifyTag.orEmpty() + profile?.identities.orEmpty())
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

            val detail = ArtistDetailInfo(
                id = profile?.id?.takeIf { it > 0L } ?: artistId,
                name = profile?.name?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                coverUrl = coverUrl,
                musicCount = profile?.musicSize,
                albumCount = profile?.albumSize,
                mvCount = profile?.mvSize,
                userId = response.data?.user?.userId?.takeIf { it > 0L },
                alias = profile?.alias?.firstOrNull { it.isNotBlank() }?.trim(),
                avatarUrl = avatarUrl,
                transName = profile?.transNames?.firstOrNull { it.isNotBlank() }?.trim(),
                briefDesc = profile?.briefDesc?.trim()?.takeIf { it.isNotEmpty() },
                identifyTags = identifyTags
            )
            detailCache.put(artistId, detail)
            Result.success(detail)
        }
    }

    override suspend fun getArtistDescription(artistId: Long): Result<ArtistDescription> {
        descriptionCache.get(artistId)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getArtistDescription(artistId)
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val sections = response.introduction
                .mapNotNull { section ->
                    val title = section.title?.trim().orEmpty()
                    val content = section.content?.trim().orEmpty()
                    if (content.isBlank()) {
                        null
                    } else {
                        ArtistDescriptionSection(
                            title = if (title.isBlank()) "艺人经历" else title,
                            content = content
                        )
                    }
                }

            val description = ArtistDescription(
                brief = response.briefDesc?.trim().orEmpty(),
                sections = sections
            )
            descriptionCache.put(artistId, description)
            Result.success(description)
        }
    }

    override suspend fun getArtistTopSongs(artistId: Long): Result<ArtistTopSongsResult> {
        topSongsCache.get(artistId)?.let { return Result.success(it) }
        return safeIoCall {
            // 优先请求热门 50 首接口（保留取消信号）；空结果或失败时回退按热度排序的分页曲目接口
            val topResponse = runCatchingCancellable {
                artistService.getArtistTopSongs(artistId)
            }.getOrNull()

            val rawSongs = if (topResponse != null && topResponse.code == 200 && topResponse.songs.isNotEmpty()) {
                topResponse.songs.take(50)
            } else {
                val fallback = artistService.getArtistSongs(
                    artistId = artistId,
                    order = ArtistSongOrder.HOT.value,
                    limit = 50,
                    offset = 0
                )
                if (fallback.code != 200) {
                    return@safeIoCall Result.failure(Exception("API error code: ${fallback.code}"))
                }
                fallback.songs.take(50)
            }

            val tracks = rawSongs.map(::mapSongToTrack).distinctBy { it.id }
            val publishYears = buildMap {
                rawSongs.forEach { song ->
                    val effectivePublishTime = song.publishTime?.takeIf { it > 0L }
                        ?: song.album?.publishTime?.takeIf { it > 0L }
                    toYear(effectivePublishTime)?.let { year ->
                        put(song.id, year)
                    }
                }
            }
            val result = ArtistTopSongsResult(tracks = tracks, publishYears = publishYears)
            topSongsCache.put(artistId, result)
            Result.success(result)
        }
    }

    override suspend fun getArtistSongs(
        artistId: Long,
        order: ArtistSongOrder,
        limit: Int,
        offset: Int
    ): Result<PagedResult<Track>> = safeIoCall {
        val response = artistService.getArtistSongs(
            artistId = artistId,
            order = order.value,
            limit = limit,
            offset = offset
        )
        if (response.code != 200) {
            return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
        }

        val rawCount = response.songs.size
        val tracks = response.songs
            .map(::mapSongToTrack)
            .distinctBy { it.id }
        val nextOffset = offset + rawCount
        val hasMore = response.more && rawCount > 0

        Result.success(
            PagedResult(
                items = tracks,
                nextOffset = nextOffset,
                hasMore = hasMore
            )
        )
    }

    override suspend fun getArtistDiscography(
        artistId: Long,
        limit: Int,
        offset: Int
    ): Result<ArtistDiscography> {
        val cacheKey = DiscographyCacheKey(artistId = artistId, limit = limit, offset = offset)
        discographyCache.get(cacheKey)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getArtistAlbums(
                artistId = artistId,
                limit = limit,
                offset = offset
            )
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val rawCount = response.hotAlbums.size
            val mapped = response.hotAlbums.map { item -> mapAlbum(item, targetArtistId = artistId) }
            val nextOffset = offset + rawCount
            val hasMore = response.more && rawCount > 0

            val discography = ArtistReleaseClassifier.partition(
                releases = mapped,
                nextOffset = nextOffset,
                hasMore = hasMore,
                nowMs = clockMs()
            )
            discographyCache.put(cacheKey, discography)
            Result.success(discography)
        }
    }

    override suspend fun getArtistLatestRelease(
        artistId: Long,
        scanLimit: Int
    ): Result<ArtistAlbum?> = getArtistDiscography(
        artistId = artistId,
        limit = scanLimit,
        offset = 0
    ).map { it.latestRelease }

    override suspend fun getArtistAlbums(
        artistId: Long,
        limit: Int,
        offset: Int,
        category: ArtistReleaseCategory?
    ): Result<PagedResult<ArtistAlbum>> = getArtistDiscography(
        artistId = artistId,
        limit = limit,
        offset = offset
    ).map { discography ->
        val items = when (category) {
            null -> discography.allReleases
            ArtistReleaseCategory.ALBUM -> discography.studioAlbums
            ArtistReleaseCategory.SINGLE_AND_EP -> discography.singlesAndEps
            ArtistReleaseCategory.LIVE -> discography.liveAlbums
        }
        PagedResult(
            items = items,
            nextOffset = discography.nextOffset,
            hasMore = discography.hasMore
        )
    }

    override suspend fun getAlbumDetail(albumId: Long): Result<ArtistAlbumDetail> {
        albumDetailCache.get(albumId)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getAlbumDetail(albumId)
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val albumItem = response.album
            val album = if (albumItem != null) {
                mapAlbum(
                    album = albumItem.copy(
                        id = albumItem.id.takeIf { it > 0L } ?: albumId,
                        name = albumItem.name.ifBlank { "未知专辑" },
                        size = albumItem.size ?: response.songs.size
                    ),
                    targetArtistId = null
                )
            } else {
                ArtistAlbum(
                    id = albumId,
                    title = "未知专辑",
                    coverUrl = null,
                    publishYear = null,
                    trackCount = response.songs.size
                )
            }
            val tracks = response.songs
                .map(::mapSongToTrack)
                .distinctBy { it.id }
                .map { track ->
                    if (track.coverUrl.isNullOrBlank() && !album.coverUrl.isNullOrBlank()) {
                        track.copy(
                            coverUrl = album.coverUrl,
                            album = track.album.copy(coverUrl = album.coverUrl)
                        )
                    } else {
                        track
                    }
                }

            val artistName = albumItem?.artist?.name?.takeIf { it.isNotBlank() }
                ?: tracks.firstOrNull()?.artists?.joinToString(" / ") { it.name }.orEmpty()

            val detail = ArtistAlbumDetail(
                album = album,
                artistName = artistName,
                description = albumItem?.description?.trim()?.takeIf { it.isNotBlank() },
                tracks = tracks
            )
            albumDetailCache.put(albumId, detail)
            Result.success(detail)
        }
    }

    override suspend fun getArtistFavoritePlaylists(userId: Long): Result<List<ArtistFavoritePlaylist>> {
        favoritePlaylistsCache.get(userId)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getArtistUserPlaylists(uid = userId)
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val playlists = response.playlist
                .filter { it.id > 0L && !it.name.isNullOrBlank() }
                .map { item ->
                    ArtistFavoritePlaylist(
                        id = item.id,
                        name = item.name.orEmpty(),
                        coverUrl = item.coverImgUrl.normalizeHttps(),
                        trackCount = item.trackCount,
                        playCount = item.playCount,
                        // specialType == 5 为账号默认“我喜欢的音乐”歌单
                        isLikedPlaylist = item.specialType == 5
                    )
                }
                .distinctBy { it.id }

            favoritePlaylistsCache.put(userId, playlists)
            Result.success(playlists)
        }
    }

    override suspend fun getSimilarArtists(artistId: Long): Result<List<ArtistSummary>> {
        similarArtistsCache.get(artistId)?.let { return Result.success(it) }
        return safeIoCall {
            val response = artistService.getSimilarArtists(artistId)
            if (response.code != 200) {
                return@safeIoCall Result.failure(Exception("API error code: ${response.code}"))
            }

            val artists = response.artists
                .filter { it.id > 0L && it.id != artistId }
                .map { item ->
                    val subtitle = item.alias.firstOrNull { it.isNotBlank() }?.trim()
                        ?: item.trans?.takeIf { it.isNotBlank() }?.trim()
                        ?: item.musicSize?.takeIf { it > 0 }?.let { "${it} 首单曲" }
                    ArtistSummary(
                        id = item.id,
                        name = item.name?.takeIf { value -> value.isNotBlank() } ?: "Unknown Artist",
                        coverUrl = (item.picUrl ?: item.imageUrl).normalizeHttps(),
                        subtitle = subtitle
                    )
                }
                .distinctBy { it.id }

            similarArtistsCache.put(artistId, artists)
            Result.success(artists)
        }
    }

    private suspend inline fun <T> safeIoCall(
        crossinline block: suspend () -> Result<T>
    ): Result<T> = withContext(Dispatchers.IO) {
        runCatchingCancellable { block() }.fold(
            onSuccess = { it },
            onFailure = { Result.failure(it) }
        )
    }

    private fun mapSongToTrack(song: ArtistSongItemResponse): Track {
        val qualityTags = mutableListOf<AudioQuality>()
        if (song.sq != null) qualityTags.add(AudioQuality.LOSSLESS)
        if (song.hr != null) qualityTags.add(AudioQuality.HIRES)
        if (song.h != null) qualityTags.add(AudioQuality.HIGH)
        if (song.l != null || song.m != null) qualityTags.add(AudioQuality.STANDARD)

        val artists = song.artists.map { artist ->
            Artist(
                id = artist.id ?: 0L,
                name = artist.name?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
                coverUrl = (artist.picUrl ?: artist.imageUrl).normalizeHttps()
            )
        }

        val albumCover = song.album?.coverUrl.normalizeHttps()
        val album = Album(
            id = song.album?.id ?: 0L,
            title = song.album?.name?.takeIf { it.isNotBlank() } ?: "Unknown Album",
            coverUrl = albumCover
        )

        // 优先依据 privilege 状态与可用码率判断可播性；缺失 privilege 时回退检查数字专辑付费标记 fee != 4
        val isPlayable = song.privilege?.let { privilege ->
            val blockedStatus = (privilege.st ?: 0) < 0
            val hasPlayableLevel = (privilege.pl ?: 0L) > 0L
            !blockedStatus && hasPlayableLevel
        } ?: (song.fee != 4)

        return Track(
            id = song.id,
            title = song.name,
            artists = artists,
            album = album,
            qualityTags = qualityTags,
            coverUrl = albumCover,
            durationMs = song.dt,
            isPlayable = isPlayable
        )
    }

    private fun mapAlbum(
        album: ArtistAlbumItemResponse,
        targetArtistId: Long?
    ): ArtistAlbum {
        val validPublishTime = album.publishTime?.takeIf { it > 0L }
        val rawType = album.type?.trim()?.takeIf { it.isNotEmpty() }
        val rawSubType = album.subType?.trim()?.takeIf { it.isNotEmpty() }
        val primaryArtistId = album.artist?.id?.takeIf { it > 0L }
        val artistIds = album.artists
            .mapNotNull { it.id?.takeIf { id -> id > 0L } }
            .ifEmpty { listOfNotNull(primaryArtistId) }
            .distinct()
        val isPrimaryArtist = targetArtistId == null ||
            primaryArtistId == null ||
            primaryArtistId == targetArtistId

        return ArtistAlbum(
            id = album.id,
            title = album.name,
            coverUrl = album.coverUrl.normalizeHttps(),
            publishYear = toYear(validPublishTime),
            trackCount = album.size,
            publishTimeMs = validPublishTime,
            rawType = rawType,
            rawSubType = rawSubType,
            category = ArtistReleaseClassifier.classify(
                title = album.name,
                rawType = rawType,
                rawSubType = rawSubType,
                trackCount = album.size
            ),
            primaryArtistId = primaryArtistId,
            artistIds = artistIds,
            isPrimaryArtist = isPrimaryArtist
        )
    }

    private fun toYear(timestampMs: Long?): Int? {
        val validTimestamp = timestampMs ?: return null
        if (validTimestamp <= 0L) {
            return null
        }

        val calendar = Calendar.getInstance()
        calendar.timeInMillis = validTimestamp
        return calendar.get(Calendar.YEAR)
    }

    private fun String?.normalizeHttps(): String? {
        if (this.isNullOrBlank()) return this
        return if (startsWith("http://")) replaceFirst("http://", "https://") else this
    }

    companion object {
        /** 艺人维度缓存容量（最近访问的 20 位艺人） */
        private const val ARTIST_CACHE_CAPACITY = 20
        /** 发行目录分页缓存容量 */
        private const val DISCOGRAPHY_CACHE_CAPACITY = 30
        /** 专辑详情缓存容量 */
        private const val ALBUM_CACHE_CAPACITY = 24
        /** 短时内存缓存有效期（5 分钟） */
        internal const val CACHE_TTL_MS = 5L * 60L * 1000L
    }
}
