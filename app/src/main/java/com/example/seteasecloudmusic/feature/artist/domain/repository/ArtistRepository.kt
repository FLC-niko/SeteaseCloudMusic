package com.example.seteasecloudmusic.feature.artist.domain.repository

import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbumDetail
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDescription
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDetailInfo
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDiscography
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistFavoritePlaylist
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistReleaseCategory
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSongOrder
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSummary
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistTopSongsResult
import com.example.seteasecloudmusic.feature.artist.domain.model.PagedResult

/**
 * 歌手详情页领域层数据仓库接口。
 */
interface ArtistRepository {
    suspend fun getArtistDetail(artistId: Long): Result<ArtistDetailInfo>

    suspend fun getArtistDescription(artistId: Long): Result<ArtistDescription>

    /** 1. 歌曲排行（热门 50 首）。 */
    suspend fun getArtistTopSongs(artistId: Long): Result<ArtistTopSongsResult>

    suspend fun getArtistSongs(
        artistId: Long,
        order: ArtistSongOrder = ArtistSongOrder.HOT,
        limit: Int = 50, // 默认单页拉取曲目数
        offset: Int = 0
    ): Result<PagedResult<Track>>

    /**
     * 一次拉取并分离返回歌手的「最新发行」「专辑」「单曲与 EP」「现场专辑」。
     */
    suspend fun getArtistDiscography(
        artistId: Long,
        limit: Int = 100, // 默认单次拉取 100 张，确保首屏各分类均有数据
        offset: Int = 0
    ): Result<ArtistDiscography>

    /** 单独获取歌手最新发行（按 publishTime 降序、优先主艺人）。 */
    suspend fun getArtistLatestRelease(
        artistId: Long,
        scanLimit: Int = 50
    ): Result<ArtistAlbum?>

    /**
     * 分页获取歌手发行列表；[category] 非空时仅返回指定分类（专辑 / 单曲与 EP / 现场专辑）。
     */
    suspend fun getArtistAlbums(
        artistId: Long,
        limit: Int = 30, // 默认单页拉取专辑数
        offset: Int = 0,
        category: ArtistReleaseCategory? = null
    ): Result<PagedResult<ArtistAlbum>>

    suspend fun getAlbumDetail(albumId: Long): Result<ArtistAlbumDetail>

    suspend fun getArtistFavoritePlaylists(userId: Long): Result<List<ArtistFavoritePlaylist>>

    suspend fun getSimilarArtists(artistId: Long): Result<List<ArtistSummary>>
}
