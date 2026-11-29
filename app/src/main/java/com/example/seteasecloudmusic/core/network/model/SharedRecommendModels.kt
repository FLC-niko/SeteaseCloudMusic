package com.example.seteasecloudmusic.core.network.model

import com.google.gson.annotations.SerializedName

/** 通用歌曲条目 DTO（dt/ar/al 与 duration/artists/album 适配不同网易云推荐/电台接口字段名） */
data class RadioSongItemResponse(
    val id: Long = 0L,
    val name: String = "",
    @SerializedName("dt", alternate = ["duration"])
    val dt: Long? = null,
    val fee: Int? = null,
    @SerializedName("ar", alternate = ["artists"])
    val artists: List<RadioArtistReferenceResponse> = emptyList(),
    @SerializedName("al", alternate = ["album"])
    val album: RadioAlbumReferenceResponse? = null
)

/** 歌曲关联歌手引用 DTO */
data class RadioArtistReferenceResponse(
    val id: Long? = null,
    val name: String? = null,
    val picUrl: String? = null
)

/** 歌曲关联专辑引用 DTO */
data class RadioAlbumReferenceResponse(
    val id: Long? = null,
    val name: String? = null,
    val picUrl: String? = null
)

/**
 * /playmode/intelligence/list 心动模式/智能漫游响应
 */
data class RadioIntelligenceResponse(
    val code: Int = 0,
    val message: String? = null,
    val data: List<RadioIntelligenceItemResponse> = emptyList()
)

/** 智能漫游推荐条目 DTO */
data class RadioIntelligenceItemResponse(
    val id: Long = 0L,
    val songInfo: RadioSongItemResponse? = null
)

/**
 * /simi/song 相似音乐/漫游推荐响应
 */
data class RadioSimiSongResponse(
    val code: Int = 0,
    val songs: List<RadioSongItemResponse> = emptyList()
)
