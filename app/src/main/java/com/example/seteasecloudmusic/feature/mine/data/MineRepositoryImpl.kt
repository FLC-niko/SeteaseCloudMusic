package com.example.seteasecloudmusic.feature.mine.data

import com.example.seteasecloudmusic.core.common.runCatchingCancellable
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.FavoriteTracksManager
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.domain.model.UserPlaylist
import com.example.seteasecloudmusic.feature.mine.domain.model.UserPlaylistsGroup
import com.example.seteasecloudmusic.feature.mine.domain.repository.MineRepository
import com.example.seteasecloudmusic.feature.mine.domain.repository.PlaylistTrackAlreadyExistsException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** “我的”页面数据仓库实现：协调远端 API 请求、本地预览/完整缓存及内存曲目 ID 顺序表。 */
class MineRepositoryImpl @Inject constructor(
    private val mineService: MineService,
    private val mineCacheManager: MineCacheManager
) : MineRepository {

    private val playlistServerTrackIds = ConcurrentHashMap<Long, List<Long>>()

    override fun getCachedUserPlaylists(userId: Long): UserPlaylistsGroup? {
        return mineCacheManager.getUserPlaylists(userId)
    }

    override fun getCachedPlaylistDetailPreview(playlistId: Long): PlaylistDetail? {
        return mineCacheManager.getPlaylistDetailPreview(playlistId)
    }

    override suspend fun getCachedFullPlaylistDetail(playlistId: Long): PlaylistDetail? = withContext(Dispatchers.IO) {
        mineCacheManager.getFullPlaylistDetail(playlistId)
    }

    override fun savePlaylistDetailPreview(detail: PlaylistDetail) {
        mineCacheManager.savePlaylistDetailPreview(detail)
    }

    override suspend fun saveFullPlaylistDetail(detail: PlaylistDetail) {
        withContext(Dispatchers.IO) {
            mineCacheManager.saveFullPlaylistDetail(detail)
        }
    }

    override fun evictPlaylistDetailPreview(playlistId: Long) {
        mineCacheManager.evictPlaylistDetail(playlistId)
    }

    override suspend fun getUserPlaylists(userId: Long): Result<UserPlaylistsGroup> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.getUserPlaylists(uid = userId, timestamp = System.currentTimeMillis())
            if ((response.code ?: 0) != 200) {
                // 异常时若有缓存则优先返回缓存
                val cached = mineCacheManager.getUserPlaylists(userId)
                if (cached != null) return@runCatchingCancellable cached
                throw Exception("获取用户歌单失败: code=${response.code}")
            }

            val allPlaylists = response.playlist ?: emptyList()

            // 识别"我喜欢的音乐"：specialType == 5 或名字含"我喜欢"或首个自建歌单
            val likedItem = allPlaylists.firstOrNull { (it.specialType ?: 0) == 5 }
                ?: allPlaylists.firstOrNull { it.subscribed != true && it.name?.contains("我喜欢") == true }
                ?: allPlaylists.firstOrNull { it.subscribed != true }

            val likedPlaylist = likedItem?.let {
                UserPlaylist(
                    id = it.id ?: 0L,
                    name = "我喜欢的音乐",
                    coverUrl = it.coverImgUrl,
                    trackCount = it.trackCount ?: 0,
                    playCount = it.playCount ?: 0L,
                    isLikedHero = true,
                    creatorName = it.creator?.nickname,
                    description = it.description
                )
            }

            val createdPlaylists = allPlaylists
                .filter { it.subscribed != true && it.id != likedItem?.id }
                .map {
                    UserPlaylist(
                        id = it.id ?: 0L,
                        name = it.name ?: "未知歌单",
                        coverUrl = it.coverImgUrl,
                        trackCount = it.trackCount ?: 0,
                        playCount = it.playCount ?: 0L,
                        isLikedHero = false,
                        creatorName = it.creator?.nickname,
                        description = it.description
                    )
                }

            val favoritedPlaylists = allPlaylists
                .filter { it.subscribed == true }
                .map {
                    UserPlaylist(
                        id = it.id ?: 0L,
                        name = it.name ?: "未知歌单",
                        coverUrl = it.coverImgUrl,
                        trackCount = it.trackCount ?: 0,
                        playCount = it.playCount ?: 0L,
                        isLikedHero = false,
                        creatorName = it.creator?.nickname,
                        description = it.description
                    )
                }

            val group = UserPlaylistsGroup(
                likedPlaylist = likedPlaylist,
                createdPlaylists = createdPlaylists,
                favoritedPlaylists = favoritedPlaylists
            )

            // 持久化到本地缓存
            mineCacheManager.saveUserPlaylists(userId, group)

            group
        }.recoverCatching { err ->
            val cached = mineCacheManager.getUserPlaylists(userId)
            cached ?: throw err
        }
    }

    override suspend fun getPlaylistDetail(playlistId: Long): Result<PlaylistDetail> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.getPlaylistDetail(id = playlistId, timestamp = System.currentTimeMillis())
            if ((response.code ?: 0) != 200) {
                val cached = mineCacheManager.getFullPlaylistDetail(playlistId)
                if (cached != null) return@runCatchingCancellable cached
                throw Exception("获取歌单详情失败: code=${response.code}")
            }

            val pl = response.playlist ?: throw Exception("歌单详情为空")
            val initialTracks = (pl.tracks ?: emptyList()).map(::mapPlaylistTrack)
            val allServerIds = (pl.trackIds ?: emptyList()).mapNotNull { it.id?.takeIf { id -> id > 0L } }

            // 网易云 /playlist/detail 对部分歌单仅在 tracks 返回前 20/1000 首，完整 ID 列表在 trackIds；
            // 若发现存在缺失曲目 ID，通过 /song/detail 分批补全为完整歌单。
            val tracks = resolveCompletePlaylistTracks(
                initialTracks = initialTracks,
                allTrackIds = allServerIds,
                fetchTracksByIds = { batchIds ->
                    runCatchingCancellable {
                        val detailResp = mineService.getSongDetails(
                            ids = batchIds.joinToString(","),
                            timestamp = System.currentTimeMillis()
                        )
                        if ((detailResp.code ?: 0) == 200) {
                            (detailResp.songs ?: emptyList()).map(::mapPlaylistTrack)
                        } else {
                            emptyList()
                        }
                    }.getOrDefault(emptyList())
                }
            )

            val detail = PlaylistDetail(
                id = pl.id ?: 0L,
                name = pl.name ?: "歌单详情",
                coverUrl = pl.coverImgUrl,
                description = pl.description,
                trackCount = (pl.trackCount ?: tracks.size).coerceAtLeast(tracks.size),
                playCount = pl.playCount ?: 0L,
                creatorName = pl.creator?.nickname,
                tracks = tracks
            )

            if (allServerIds.isNotEmpty()) {
                playlistServerTrackIds[playlistId] = allServerIds
            } else if (tracks.isNotEmpty()) {
                playlistServerTrackIds[playlistId] = tracks.map { it.id }
            }

            // 持久化完整歌单缓存与首屏 20 首轻量预览
            mineCacheManager.saveFullPlaylistDetail(detail)

            detail
        }.recoverCatching { err ->
            val cached = mineCacheManager.getFullPlaylistDetail(playlistId)
            cached ?: throw err
        }
    }

    override suspend fun getLikelist(userId: Long): Result<List<Long>> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.getLikelist(uid = userId)
            if ((response.code ?: 0) != 200) {
                throw Exception("获取喜欢音乐列表失败: code=${response.code}")
            }
            val ids = response.ids ?: emptyList()
            FavoriteTracksManager.syncLikedTrackIds(ids, replace = true)
            ids
        }
    }

    override suspend fun likeTrack(trackId: Long, like: Boolean, syncLocalState: Boolean): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.likeTrack(id = trackId, like = like)
            if ((response.code ?: 0) != 200) {
                throw Exception("喜欢/取消喜欢失败: code=${response.code}")
            }
            if (syncLocalState) {
                FavoriteTracksManager.setLiked(trackId, like)
            }
            like
        }
    }

    override suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.updatePlaylistTracks(
                op = "add",
                pid = playlistId,
                tracks = trackId.toString(),
                timestamp = System.currentTimeMillis()
            )
            if (response.isAlreadyExists) {
                throw PlaylistTrackAlreadyExistsException("歌单中已存在该歌曲")
            }
            if (response.isSuccess) {
                mineCacheManager.evictPlaylistDetail(playlistId)
                Unit
            } else {
                val errMsg = response.errorMessage ?: "添加失败"
                throw Exception(errMsg)
            }
        }
    }

    override suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            if (trackIds.isEmpty()) return@runCatchingCancellable Unit
            val response = mineService.updatePlaylistTracks(
                op = "add",
                pid = playlistId,
                tracks = trackIds.joinToString(","),
                timestamp = System.currentTimeMillis()
            )
            if (response.isSuccess || response.isAlreadyExists) {
                mineCacheManager.evictPlaylistDetail(playlistId)
                Unit
            } else {
                throw Exception(response.errorMessage ?: "添加失败")
            }
        }
    }

    override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.updatePlaylistTracks(
                op = "del",
                pid = playlistId,
                tracks = trackId.toString()
            )
            if (response.isSuccess) {
                mineCacheManager.evictPlaylistDetail(playlistId)
                Unit
            } else {
                throw Exception(response.errorMessage ?: "移除失败")
            }
        }
    }

    override suspend fun removeTracksFromPlaylist(playlistId: Long, trackIds: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            if (trackIds.isEmpty()) return@runCatchingCancellable Unit
            val response = mineService.updatePlaylistTracks(
                op = "del",
                pid = playlistId,
                tracks = trackIds.joinToString(",")
            )
            if (response.isSuccess) {
                val removedSet = trackIds.toHashSet()
                playlistServerTrackIds[playlistId]?.let { existing ->
                    playlistServerTrackIds[playlistId] = existing.filterNot { it in removedSet }
                }
                mineCacheManager.evictPlaylistDetail(playlistId)
                Unit
            } else {
                throw Exception(response.errorMessage ?: "移除失败")
            }
        }
    }

    override suspend fun createPlaylist(name: String, privacy: Int): Result<UserPlaylist> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            val response = mineService.createPlaylist(name = name, privacy = privacy)
            if ((response.code ?: 0) != 200) {
                throw Exception("新建歌单失败: code=${response.code}")
            }
            val pl = response.playlist
            UserPlaylist(
                id = pl?.id ?: response.id ?: 0L,
                name = pl?.name ?: name,
                coverUrl = pl?.coverImgUrl,
                trackCount = pl?.trackCount ?: 0,
                playCount = pl?.playCount ?: 0L,
                isLikedHero = false,
                creatorName = pl?.creator?.nickname,
                description = pl?.description
            )
        }
    }

    override suspend fun updatePlaylistTrackOrder(playlistId: Long, trackIds: List<Long>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatchingCancellable {
            if (trackIds.isEmpty()) return@runCatchingCancellable Unit
            val passedSet = trackIds.toHashSet()
            val tailIds = playlistServerTrackIds[playlistId]?.filterNot { it in passedSet }.orEmpty()
            val finalIds = trackIds + tailIds
            val idsJson = finalIds.joinToString(prefix = "[", postfix = "]", separator = ",")
            val response = mineService.updatePlaylistTrackOrder(
                pid = playlistId,
                ids = idsJson,
                timestamp = System.currentTimeMillis()
            )
            if ((response.code ?: 0) == 200) {
                playlistServerTrackIds[playlistId] = finalIds
                mineCacheManager.evictPlaylistDetail(playlistId)
                Unit
            } else {
                throw Exception(response.message ?: "同步歌曲排序失败: code=${response.code}")
            }
        }
    }

    private fun mapPlaylistTrack(track: PlaylistTrackItemResponse): Track {
        return Track(
            id = track.id ?: 0L,
            title = track.name?.takeIf { it.isNotBlank() } ?: "未知歌曲",
            artists = (track.ar ?: emptyList()).map { ar ->
                Artist(
                    id = ar.id ?: 0L,
                    name = ar.name?.takeIf { it.isNotBlank() } ?: "未知歌手",
                    coverUrl = null
                )
            },
            album = Album(
                id = track.al?.id ?: 0L,
                title = track.al?.name?.takeIf { it.isNotBlank() } ?: "未知专辑",
                coverUrl = track.al?.picUrl
            ),
            coverUrl = track.al?.picUrl,
            durationMs = track.dt ?: 0L,
            playableUrl = null,
            isPlayable = (track.fee ?: 0) != 4
        )
    }

    companion object {
        private const val SONG_DETAIL_BATCH_SIZE = 300 // /song/detail 单次批量补全曲目 ID 上限（越大请求越少但单次 URL 越长）

        /** 按 [allTrackIds] 顺序合并 [initialTracks] 并分批串行拉取缺失曲目。 */
        internal suspend fun resolveCompletePlaylistTracks(
            initialTracks: List<Track>,
            allTrackIds: List<Long>,
            batchSize: Int = SONG_DETAIL_BATCH_SIZE,
            fetchTracksByIds: suspend (List<Long>) -> List<Track>
        ): List<Track> {
            if (allTrackIds.isEmpty()) {
                return initialTracks.distinctBy { it.id }
            }

            val trackMap = LinkedHashMap<Long, Track>(initialTracks.size.coerceAtLeast(allTrackIds.size))
            initialTracks.forEach { track ->
                if (track.id > 0L && track.id !in trackMap) {
                    trackMap[track.id] = track
                }
            }

            val missingIds = allTrackIds.distinct().filter { it > 0L && it !in trackMap }
            if (missingIds.isNotEmpty()) {
                missingIds.chunked(batchSize.coerceAtLeast(1)).forEach { batch ->
                    val fetched = fetchTracksByIds(batch)
                    fetched.forEach { track ->
                        if (track.id > 0L && track.id !in trackMap) {
                            trackMap[track.id] = track
                        }
                    }
                }
            }

            val orderedTracks = ArrayList<Track>(allTrackIds.size)
            val seenIds = HashSet<Long>(allTrackIds.size)
            allTrackIds.forEach { id ->
                if (seenIds.add(id)) {
                    trackMap[id]?.let { orderedTracks.add(it) }
                }
            }
            initialTracks.forEach { track ->
                if (track.id > 0L && seenIds.add(track.id)) {
                    orderedTracks.add(track)
                }
            }
            return orderedTracks
        }
    }
}
