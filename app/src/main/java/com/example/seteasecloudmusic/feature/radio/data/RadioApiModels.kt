package com.example.seteasecloudmusic.feature.radio.data

import com.example.seteasecloudmusic.core.network.model.RadioSongItemResponse

/**
 * /top/artists 热门歌手响应
 */
data class RadioTopArtistsResponse(
    val code: Int = 0,
    val more: Boolean = false,
    val artists: List<RadioTopArtistItemResponse> = emptyList()
)

/** 热门歌手条目 DTO */
data class RadioTopArtistItemResponse(
    val id: Long = 0L,
    val name: String = "",
    val picUrl: String? = null,
    val img1v1Url: String? = null
)

/**
 * /artist/top/song 歌手热门歌曲响应
 */
data class RadioArtistTopSongResponse(
    val code: Int = 0,
    val songs: List<RadioSongItemResponse> = emptyList()
)

/**
 * /artist/sublist 关注的歌手响应
 */
data class RadioArtistSublistResponse(
    val code: Int = 0,
    val count: Int = 0,
    val data: List<RadioTopArtistItemResponse> = emptyList()
)

/**
 * /artist/new/song 关注的歌手新歌响应
 */
data class RadioArtistNewSongResponse(
    val code: Int = 0,
    val data: List<RadioArtistNewSongItemResponse> = emptyList()
)

/** 关注歌手新歌条目 DTO */
data class RadioArtistNewSongItemResponse(
    val id: Long = 0L,
    val song: RadioSongItemResponse? = null
)

/**
 * /top/song 新歌速递响应
 */
data class RadioTopSongResponse(
    val code: Int = 0,
    val data: List<RadioSongItemResponse> = emptyList()
)


