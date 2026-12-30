package com.example.seteasecloudmusic.feature.artist.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.seteasecloudmusic.core.common.toUserFriendlyMessage
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.MusicPlayerController
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDescription
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDetailInfo
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistFavoritePlaylist
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseClassifier
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSongOrder
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSummary
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetAlbumDetailUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistDescriptionUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistDetailUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistDiscographyUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistFavoritePlaylistsUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistSongsUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetArtistTopSongsUseCase
import com.example.seteasecloudmusic.feature.artist.domain.usecase.GetSimilarArtistsUseCase
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.domain.usecase.GetPlaylistDetailUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 歌手详情页 UI 状态快照。
 */
data class ArtistDetailUiState(
    val artistId: Long = 0L,
    val artistName: String = "",
    val artistCoverUrl: String? = null,
    val detail: ArtistDetailInfo? = null,
    val description: ArtistDescription? = null,
    val songs: List<Track> = emptyList(),
    /** 1. 歌曲排行（热门 50 首，独立保存避免全量曲目分页混入） */
    val topSongs: List<Track> = emptyList(),
    val songPublishYears: Map<Long, Int> = emptyMap(),
    /** 全部发行作品（按发行时间降序，兼容现有专辑列表展示） */
    val albums: List<ArtistAlbum> = emptyList(),
    /** 2. 最新发行（按 publishTime 降序、优先主艺人） */
    val latestRelease: ArtistAlbum? = null,
    /** 3. 专辑（正式专辑与精选集，不含现场专辑） */
    val studioAlbums: List<ArtistAlbum> = emptyList(),
    /** 4. 单曲与 EP（Single / EP） */
    val singlesAndEps: List<ArtistAlbum> = emptyList(),
    /** 5. 现场专辑（演唱会实录、现场专辑与现场 EP） */
    val liveAlbums: List<ArtistAlbum> = emptyList(),
    val favoritePlaylists: List<ArtistFavoritePlaylist> = emptyList(),
    val similarArtists: List<ArtistSummary> = emptyList(),
    val songsOffset: Int = 0,
    val songsHasMore: Boolean = true,
    val songsAllLoaded: Boolean = false,
    val isSongsLoadingMore: Boolean = false,
    val albumsOffset: Int = 0,
    val albumsHasMore: Boolean = true,
    val albumsAllLoaded: Boolean = false,
    val isAlbumsLoadingMore: Boolean = false,
    val similarAllLoaded: Boolean = false,
    val isSimilarLoadingMore: Boolean = false,
    val isFavoritesLoading: Boolean = false,
    val isSimilarLoading: Boolean = false,
    val isDescriptionLoading: Boolean = false,
    val activePlaylistDetail: PlaylistDetail? = null,
    val isPlaylistDetailAlbum: Boolean = false,
    val isPlaylistDetailLoading: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

/**
 * 歌手详情页 ViewModel。
 * 负责并发加载歌手基础资料、百科、热门歌曲、专辑、爱听歌单与相似歌手，
 * 管理分页加载、歌单/专辑内嵌详情页状态及播放队列替换。
 */
@HiltViewModel
class ArtistDetailViewModel @Inject constructor(
    private val getArtistDetailUseCase: GetArtistDetailUseCase,
    private val getArtistDescriptionUseCase: GetArtistDescriptionUseCase,
    private val getArtistTopSongsUseCase: GetArtistTopSongsUseCase,
    private val getArtistSongsUseCase: GetArtistSongsUseCase,
    private val getArtistDiscographyUseCase: GetArtistDiscographyUseCase,
    private val getAlbumDetailUseCase: GetAlbumDetailUseCase,
    private val getArtistFavoritePlaylistsUseCase: GetArtistFavoritePlaylistsUseCase,
    private val getPlaylistDetailUseCase: GetPlaylistDetailUseCase,
    private val getSimilarArtistsUseCase: GetSimilarArtistsUseCase,
    private val musicPlayerController: MusicPlayerController
) : ViewModel() {
    companion object {
        /** 通用预览列表展示条数上限 */
        const val PREVIEW_LIMIT = 8
        /** 歌手页“热门热曲”区块首屏展示条数 */
        const val HOT_SONGS_PREVIEW_LIMIT = 5
        /** 热门播放与热门歌单截取曲目上限（首） */
        const val HOT_PLAY_LIMIT = 50
        /** 加载更多歌曲时的单页拉取条数 */
        private const val SONGS_PAGE_LIMIT = 50
        /** 首屏预加载的发行条数（扩大至 100 条确保正式专辑、单曲与 EP、现场专辑首屏均有数据） */
        private const val ALBUMS_INITIAL_LIMIT = 100
        /** 加载更多发行时的单页拉取条数 */
        private const val ALBUMS_PAGE_LIMIT = 100
        /** 虚拟热门歌单 ID 负向偏移基数（避免与真实歌单/专辑 ID 冲突） */
        private const val SYNTHETIC_HOT_PLAYLIST_OFFSET = 1_000_000L
        /** 虚拟专辑歌单 ID 负向偏移基数（避免与真实歌单/热门 ID 冲突） */
        private const val SYNTHETIC_ALBUM_PLAYLIST_OFFSET = 2_000_000L
    }

    private val _uiState = MutableStateFlow(ArtistDetailUiState())
    val uiState = _uiState.asStateFlow()

    private var currentArtistId: Long? = null
    // 请求代次递增 ID，用于丢弃切换歌手前未完成的异步结果
    private var artistRequestId = 0L
    private var initialLoadJob: Job? = null
    private var songsLoadMoreJob: Job? = null
    private var albumsLoadMoreJob: Job? = null
    private var similarLoadMoreJob: Job? = null
    private var albumDetailJob: Job? = null
    private var playlistDetailJob: Job? = null

    fun loadArtist(
        artistId: Long,
        fallbackName: String,
        fallbackCoverUrl: String?
    ) {
        if (artistId <= 0L) {
            return
        }
        val state = _uiState.value
        if (
            currentArtistId == artistId &&
            (state.detail != null || state.songs.isNotEmpty() || state.albums.isNotEmpty())
        ) {
            // 同一歌手已有数据时跳过全量刷新，仅重置未关闭的内嵌歌单/专辑详情覆盖层
            albumDetailJob?.cancel()
            playlistDetailJob?.cancel()
            if (state.activePlaylistDetail != null || state.isPlaylistDetailLoading) {
                _uiState.update {
                    it.copy(
                        activePlaylistDetail = null,
                        isPlaylistDetailLoading = false
                    )
                }
            }
            return
        }

        val requestId = ++artistRequestId
        currentArtistId = artistId
        initialLoadJob?.cancel()
        songsLoadMoreJob?.cancel()
        albumsLoadMoreJob?.cancel()
        similarLoadMoreJob?.cancel()
        albumDetailJob?.cancel()
        playlistDetailJob?.cancel()

        _uiState.value = ArtistDetailUiState(
            artistId = artistId,
            artistName = fallbackName,
            artistCoverUrl = fallbackCoverUrl,
            isLoading = true,
            isFavoritesLoading = true,
            isSimilarLoading = true,
            isDescriptionLoading = true
        )

        initialLoadJob = viewModelScope.launch {
            // 核心首屏三路并发：基础资料、热门 50 首、分类发行目录
            val detailDeferred = async { getArtistDetailUseCase(artistId) }
            val topSongsDeferred = async { getArtistTopSongsUseCase(artistId) }
            val discographyDeferred = async {
                getArtistDiscographyUseCase(
                    artistId = artistId,
                    limit = ALBUMS_INITIAL_LIMIT,
                    offset = 0
                )
            }

            // 次级区块独立异步加载，不阻塞首屏主内容渲染
            launch {
                val descriptionResult = getArtistDescriptionUseCase(artistId)
                if (!isActive || requestId != artistRequestId) return@launch
                val desc = descriptionResult.getOrNull()
                _uiState.update { prev ->
                    if (requestId != artistRequestId || prev.artistId != artistId) {
                        prev
                    } else {
                        val effectiveDesc = when {
                            desc != null && (desc.brief.isNotBlank() || desc.sections.isNotEmpty()) -> desc
                            prev.description != null -> prev.description
                            !prev.detail?.briefDesc.isNullOrBlank() -> ArtistDescription(
                                brief = prev.detail.briefDesc.orEmpty(),
                                sections = emptyList()
                            )
                            else -> desc
                        }
                        prev.copy(
                            description = effectiveDesc,
                            isDescriptionLoading = false
                        )
                    }
                }
            }

            launch {
                val userId = detailDeferred.await().getOrNull()?.userId
                val favorites = if (userId != null) {
                    getArtistFavoritePlaylistsUseCase(userId).getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                if (!isActive || requestId != artistRequestId) return@launch
                _uiState.update { prev ->
                    if (requestId != artistRequestId || prev.artistId != artistId) {
                        prev
                    } else {
                        prev.copy(
                            favoritePlaylists = favorites,
                            isFavoritesLoading = false
                        )
                    }
                }
            }

            launch {
                val similarResult = getSimilarArtistsUseCase(artistId)
                if (!isActive || requestId != artistRequestId) return@launch
                val loaded = similarResult.isSuccess
                val similarArtists = similarResult.getOrNull().orEmpty()
                _uiState.update { prev ->
                    if (requestId != artistRequestId || prev.artistId != artistId) {
                        prev
                    } else {
                        prev.copy(
                            similarArtists = if (loaded) similarArtists else prev.similarArtists,
                            similarAllLoaded = loaded,
                            isSimilarLoading = false
                        )
                    }
                }
            }

            val detailResult = detailDeferred.await()
            val topSongsResult = topSongsDeferred.await()
            val discographyResult = discographyDeferred.await()

            if (!isActive || requestId != artistRequestId) {
                return@launch
            }

            val detail = detailResult.getOrNull()
            val topSongs = topSongsResult.getOrNull()
            val songs = topSongs?.tracks.orEmpty()
            val discography = discographyResult.getOrNull()

            // 当热门歌曲接口未返回单曲 publishTime 时，用已拉取到的专辑发行年份按 albumId 回填
            val albumYearById = buildMap {
                discography?.allReleases.orEmpty().forEach { album ->
                    album.publishYear?.let { year -> put(album.id, year) }
                }
            }
            val mergedSongPublishYears = buildMap {
                putAll(topSongs?.publishYears.orEmpty())
                songs.forEach { track ->
                    if (!containsKey(track.id)) {
                        albumYearById[track.album.id]?.let { year ->
                            put(track.id, year)
                        }
                    }
                }
            }

            val hasMoreSongs = detail?.musicCount?.let { total -> total > songs.size }
                ?: (songs.size >= HOT_PLAY_LIMIT)

            val firstError = listOf(
                detailResult.exceptionOrNull(),
                topSongsResult.exceptionOrNull(),
                discographyResult.exceptionOrNull()
            ).firstOrNull { it != null }?.toUserFriendlyMessage("加载歌手信息")

            _uiState.update { prev ->
                if (requestId != artistRequestId || prev.artistId != artistId) {
                    prev
                } else {
                    val fallbackDesc = prev.description
                        ?: detail?.briefDesc?.takeIf { it.isNotBlank() }?.let { brief ->
                            ArtistDescription(brief = brief, sections = emptyList())
                        }
                    prev.copy(
                        artistName = detail?.name ?: prev.artistName,
                        artistCoverUrl = detail?.coverUrl ?: prev.artistCoverUrl,
                        detail = detail,
                        description = fallbackDesc,
                        songs = songs,
                        topSongs = songs,
                        songPublishYears = mergedSongPublishYears,
                        // 全量分页续拉接口 `/artist/songs` 从 offset=0 开始合并去重，避免与 `/artist/top/song` 排序差异导致漏歌
                        songsOffset = 0,
                        songsHasMore = hasMoreSongs,
                        songsAllLoaded = !hasMoreSongs,
                        albums = discography?.allReleases ?: emptyList(),
                        latestRelease = discography?.latestRelease,
                        studioAlbums = discography?.studioAlbums ?: emptyList(),
                        singlesAndEps = discography?.singlesAndEps ?: emptyList(),
                        liveAlbums = discography?.liveAlbums ?: emptyList(),
                        albumsOffset = discography?.nextOffset ?: 0,
                        albumsHasMore = discography?.hasMore ?: false,
                        albumsAllLoaded = !(discography?.hasMore ?: false),
                        isLoading = false,
                        errorMessage = if (songs.isEmpty() && discography == null && detail == null) firstError else null
                    )
                }
            }
        }
    }

    fun onLoadAllSongsClick() {
        val state = _uiState.value
        if (
            state.artistId <= 0L ||
            state.isSongsLoadingMore ||
            state.songsAllLoaded ||
            !state.songsHasMore
        ) {
            return
        }

        songsLoadMoreJob?.cancel()
        val requestId = artistRequestId
        songsLoadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isSongsLoadingMore = true) }

            val result = getArtistSongsUseCase(
                artistId = state.artistId,
                order = ArtistSongOrder.HOT,
                limit = SONGS_PAGE_LIMIT,
                offset = state.songsOffset
            )

            if (!isActive || requestId != artistRequestId || _uiState.value.artistId != state.artistId) {
                return@launch
            }

            result.onSuccess { page ->
                if (requestId != artistRequestId) return@onSuccess
                _uiState.update { prev ->
                    val merged = (prev.songs + page.items).distinctBy { it.id }
                    val albumYearById = buildMap {
                        prev.albums.forEach { album ->
                            album.publishYear?.let { year -> put(album.id, year) }
                        }
                    }
                    val updatedPublishYears = buildMap {
                        putAll(prev.songPublishYears)
                        page.items.forEach { track ->
                            if (!containsKey(track.id)) {
                                albumYearById[track.album.id]?.let { year ->
                                    put(track.id, year)
                                }
                            }
                        }
                    }
                    prev.copy(
                        songs = merged,
                        songPublishYears = updatedPublishYears,
                        songsOffset = page.nextOffset,
                        songsHasMore = page.hasMore,
                        songsAllLoaded = !page.hasMore,
                        isSongsLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { throwable ->
                if (requestId != artistRequestId) return@onFailure
                _uiState.update {
                    it.copy(
                        isSongsLoadingMore = false,
                        errorMessage = throwable.toUserFriendlyMessage("加载歌手歌曲")
                    )
                }
            }
        }
    }

    fun onOpenHotSongsPlaylistClick() {
        val state = _uiState.value
        val hotTracks = state.topSongs
            .ifEmpty { state.songs }
            .distinctBy { it.id }
            .take(HOT_PLAY_LIMIT)
        if (hotTracks.isEmpty()) {
            onLoadAllSongsClick()
            return
        }
        albumDetailJob?.cancel()
        playlistDetailJob?.cancel()
        val syntheticId = -state.artistId - SYNTHETIC_HOT_PLAYLIST_OFFSET
        _uiState.update {
            it.copy(
                activePlaylistDetail = PlaylistDetail(
                    id = syntheticId,
                    name = "${state.artistName.ifBlank { "艺人" }} · 热门 ${hotTracks.size} 首",
                    coverUrl = state.artistCoverUrl ?: hotTracks.firstOrNull()?.coverUrl,
                    description = null,
                    trackCount = hotTracks.size,
                    playCount = 0L,
                    creatorName = state.artistName.ifBlank { null },
                    tracks = hotTracks
                ),
                isPlaylistDetailAlbum = false,
                isPlaylistDetailLoading = false
            )
        }
    }

    fun onLoadMoreReleasesClick() {
        onLoadAllAlbumsClick()
    }

    fun onLoadAllAlbumsClick() {
        val state = _uiState.value
        if (
            state.artistId <= 0L ||
            state.isAlbumsLoadingMore ||
            state.albumsAllLoaded ||
            !state.albumsHasMore
        ) {
            return
        }

        albumsLoadMoreJob?.cancel()
        val requestId = artistRequestId
        albumsLoadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isAlbumsLoadingMore = true) }

            val result = getArtistDiscographyUseCase(
                artistId = state.artistId,
                limit = ALBUMS_PAGE_LIMIT,
                offset = state.albumsOffset
            )

            if (!isActive || requestId != artistRequestId || _uiState.value.artistId != state.artistId) {
                return@launch
            }

            result.onSuccess { page ->
                if (requestId != artistRequestId) return@onSuccess
                _uiState.update { prev ->
                    val repartitioned = ArtistReleaseClassifier.partition(
                        releases = prev.albums + page.allReleases,
                        nextOffset = page.nextOffset,
                        hasMore = page.hasMore
                    )
                    prev.copy(
                        albums = repartitioned.allReleases,
                        latestRelease = repartitioned.latestRelease,
                        studioAlbums = repartitioned.studioAlbums,
                        singlesAndEps = repartitioned.singlesAndEps,
                        liveAlbums = repartitioned.liveAlbums,
                        albumsOffset = repartitioned.nextOffset,
                        albumsHasMore = repartitioned.hasMore,
                        albumsAllLoaded = !repartitioned.hasMore,
                        isAlbumsLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { throwable ->
                if (requestId != artistRequestId) return@onFailure
                _uiState.update {
                    it.copy(
                        isAlbumsLoadingMore = false,
                        errorMessage = throwable.toUserFriendlyMessage("加载歌手专辑")
                    )
                }
            }
        }
    }

    fun onLoadAllSimilarArtistsClick() {
        val state = _uiState.value
        if (
            state.artistId <= 0L ||
            state.isSimilarLoading ||
            state.isSimilarLoadingMore ||
            state.similarAllLoaded
        ) {
            return
        }

        similarLoadMoreJob?.cancel()
        val requestId = artistRequestId
        similarLoadMoreJob = viewModelScope.launch {
            _uiState.update { it.copy(isSimilarLoadingMore = true) }

            val result = getSimilarArtistsUseCase(state.artistId)
            if (!isActive || requestId != artistRequestId || _uiState.value.artistId != state.artistId) {
                return@launch
            }
            result.onSuccess { artists ->
                if (requestId != artistRequestId) return@onSuccess
                _uiState.update {
                    it.copy(
                        similarArtists = artists,
                        similarAllLoaded = true,
                        isSimilarLoading = false,
                        isSimilarLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { throwable ->
                if (requestId != artistRequestId) return@onFailure
                _uiState.update {
                    it.copy(
                        isSimilarLoading = false,
                        isSimilarLoadingMore = false,
                        errorMessage = throwable.toUserFriendlyMessage("加载相似歌手")
                    )
                }
            }
        }
    }

    fun onAlbumClick(album: ArtistAlbum) {
        if (album.id <= 0L) return
        albumDetailJob?.cancel()
        playlistDetailJob?.cancel()
        val requestId = artistRequestId
        val fallbackArtist = _uiState.value.artistName
        val syntheticAlbumId = -album.id - SYNTHETIC_ALBUM_PLAYLIST_OFFSET
        _uiState.update {
            it.copy(
                activePlaylistDetail = PlaylistDetail(
                    id = syntheticAlbumId,
                    name = album.title,
                    coverUrl = album.coverUrl,
                    description = null,
                    trackCount = album.trackCount ?: 0,
                    playCount = 0L,
                    creatorName = fallbackArtist.ifBlank { null },
                    tracks = emptyList()
                ),
                isPlaylistDetailAlbum = true,
                isPlaylistDetailLoading = true
            )
        }
        albumDetailJob = viewModelScope.launch {
            val result = getAlbumDetailUseCase(album.id)
            if (!isActive || requestId != artistRequestId) return@launch
            result.onSuccess { detail ->
                _uiState.update { prev ->
                    if (prev.activePlaylistDetail?.id == syntheticAlbumId) {
                        prev.copy(
                            activePlaylistDetail = PlaylistDetail(
                                id = syntheticAlbumId,
                                name = detail.album.title,
                                coverUrl = detail.album.coverUrl ?: album.coverUrl,
                                description = detail.description,
                                trackCount = detail.tracks.size,
                                playCount = 0L,
                                creatorName = detail.artistName.ifBlank { fallbackArtist.ifBlank { null } },
                                tracks = detail.tracks
                            ),
                            isPlaylistDetailLoading = false
                        )
                    } else {
                        prev
                    }
                }
            }.onFailure {
                _uiState.update { prev ->
                    if (prev.activePlaylistDetail?.id == syntheticAlbumId) {
                        prev.copy(isPlaylistDetailLoading = false)
                    } else {
                        prev
                    }
                }
            }
        }
    }

    fun onFavoritePlaylistClick(playlist: ArtistFavoritePlaylist) {
        if (playlist.id <= 0L) return
        albumDetailJob?.cancel()
        playlistDetailJob?.cancel()
        val requestId = artistRequestId
        val fallbackArtist = _uiState.value.artistName.ifBlank { "TA" }
        val normalizedName: (String) -> String = { raw ->
            if (playlist.isLikedPlaylist || raw.endsWith("喜欢的音乐")) {
                "$fallbackArtist 爱听的音乐"
            } else {
                raw
            }
        }
        val cached = getPlaylistDetailUseCase.getCachedPreview(playlist.id)
        val preview = cached?.copy(name = normalizedName(cached.name)) ?: PlaylistDetail(
            id = playlist.id,
            name = normalizedName(playlist.name),
            coverUrl = playlist.coverUrl,
            description = null,
            trackCount = playlist.trackCount,
            playCount = playlist.playCount,
            creatorName = fallbackArtist,
            tracks = emptyList()
        )
        _uiState.update {
            it.copy(
                activePlaylistDetail = preview,
                isPlaylistDetailAlbum = false,
                isPlaylistDetailLoading = preview.tracks.isEmpty()
            )
        }
        playlistDetailJob = viewModelScope.launch {
            // 按预览缓存 -> 全量磁盘缓存 -> 网络最新结果依次升级，并同步刷新匹配的播放队列
            val queueSource = MusicPlayerController.playlistQueueSource(playlist.id)
            val fullDiskCached = getPlaylistDetailUseCase.getCachedFull(playlist.id)
            if (!isActive || requestId != artistRequestId) return@launch
            if (fullDiskCached != null && fullDiskCached.tracks.size > preview.tracks.size) {
                _uiState.update { prev ->
                    if (prev.activePlaylistDetail?.id == playlist.id) {
                        prev.copy(
                            activePlaylistDetail = fullDiskCached.copy(name = normalizedName(fullDiskCached.name)),
                            isPlaylistDetailLoading = false
                        )
                    } else {
                        prev
                    }
                }
                musicPlayerController.upgradeQueueIfMatchingSource(queueSource, fullDiskCached.tracks)
            }

            val result = getPlaylistDetailUseCase(playlist.id)
            if (!isActive || requestId != artistRequestId) return@launch
            result.onSuccess { detail ->
                _uiState.update { prev ->
                    if (prev.activePlaylistDetail?.id == playlist.id) {
                        prev.copy(
                            activePlaylistDetail = detail.copy(name = normalizedName(detail.name)),
                            isPlaylistDetailLoading = false
                        )
                    } else {
                        prev
                    }
                }
                musicPlayerController.upgradeQueueIfMatchingSource(queueSource, detail.tracks)
            }.onFailure {
                _uiState.update { prev ->
                    if (prev.activePlaylistDetail?.id == playlist.id) {
                        prev.copy(isPlaylistDetailLoading = false)
                    } else {
                        prev
                    }
                }
            }
        }
    }

    fun onClosePlaylistDetail() {
        albumDetailJob?.cancel()
        playlistDetailJob?.cancel()
        _uiState.update {
            it.copy(
                activePlaylistDetail = null,
                isPlaylistDetailAlbum = false,
                isPlaylistDetailLoading = false
            )
        }
    }

    /**
     * 播放艺人热门 50 首（从第一首开始替换播放队列）。
     */
    fun onPlayFirstSongClick() {
        val state = _uiState.value
        val hot50 = state.topSongs
            .ifEmpty { state.songs }
            .distinctBy { it.id }
            .take(HOT_PLAY_LIMIT)
        if (hot50.isEmpty()) return
        musicPlayerController.replaceQueueAndPlay(hot50, 0)
    }

    fun onSongClick(track: Track) {
        val tracks = _uiState.value.songs.distinctBy { it.id }
        if (tracks.isEmpty()) {
            return
        }

        val index = tracks.indexOfFirst { it.id == track.id }
        if (index !in tracks.indices) {
            return
        }

        musicPlayerController.playTrackFromList(tracks, index)
    }

    fun onPlayTrackInDetail(track: Track, tracks: List<Track>) {
        val distinct = tracks.distinctBy { it.id }
        if (distinct.isEmpty()) return
        val safeIndex = distinct.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val activePlaylistId = _uiState.value.activePlaylistDetail
            ?.takeIf { !_uiState.value.isPlaylistDetailAlbum && it.id > 0L }
            ?.id
        val queueSource = activePlaylistId?.let(MusicPlayerController::playlistQueueSource)
        musicPlayerController.playTrackFromList(distinct, safeIndex, queueSource = queueSource)
    }

    fun onPlayTrackList(tracks: List<Track>, startIndex: Int = 0) {
        val distinct = tracks.distinctBy { it.id }
        if (distinct.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, distinct.lastIndex)
        val activePlaylistId = _uiState.value.activePlaylistDetail
            ?.takeIf { !_uiState.value.isPlaylistDetailAlbum && it.id > 0L }
            ?.id
        val queueSource = activePlaylistId?.let(MusicPlayerController::playlistQueueSource)
        musicPlayerController.replaceQueueAndPlay(distinct, safeIndex, queueSource = queueSource)
    }
}
