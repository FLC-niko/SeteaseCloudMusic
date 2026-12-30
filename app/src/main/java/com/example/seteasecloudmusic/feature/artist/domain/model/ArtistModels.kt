package com.example.seteasecloudmusic.feature.artist.domain.model

import com.example.seteasecloudmusic.core.model.Track

/** 歌手基础资料与统计信息。 */
data class ArtistDetailInfo(
    val id: Long,
    val name: String,
    val coverUrl: String?,
    val musicCount: Int?,
    val albumCount: Int?,
    val mvCount: Int?,
    val userId: Long? = null,
    val alias: String? = null,
    val avatarUrl: String? = null,
    val transName: String? = null,
    val briefDesc: String? = null,
    val identifyTags: List<String> = emptyList()
)

/** 歌手百科与分段经历。 */
data class ArtistDescription(
    val brief: String,
    val sections: List<ArtistDescriptionSection>
)

data class ArtistDescriptionSection(
    val title: String,
    val content: String
)

/**
 * 艺人发行作品分类（对应 Apple Music 艺人页：专辑 / 单曲与 EP / 现场专辑）。
 */
enum class ArtistReleaseCategory {
    /** 正式专辑（含录音室专辑、精选集等非现场专辑） */
    ALBUM,
    /** 单曲与 EP（Single / EP，含现场单曲） */
    SINGLE_AND_EP,
    /** 现场专辑（演唱会实录、现场专辑与现场 EP） */
    LIVE
}

data class ArtistAlbum(
    val id: Long,
    val title: String,
    val coverUrl: String?,
    val publishYear: Int?,
    val trackCount: Int?,
    val publishTimeMs: Long? = null,
    val rawType: String? = null,
    val rawSubType: String? = null,
    val category: ArtistReleaseCategory = ArtistReleaseCategory.ALBUM,
    val primaryArtistId: Long? = null,
    val artistIds: List<Long> = emptyList(),
    val isPrimaryArtist: Boolean = true
)

/**
 * 歌手已分离分类的发行目录，直接对应 Apple Music 艺人页的
 * 「最新发行」「专辑」「单曲与 EP」「现场专辑」四个发行区块。
 */
data class ArtistDiscography(
    val latestRelease: ArtistAlbum? = null,
    val studioAlbums: List<ArtistAlbum> = emptyList(),
    val singlesAndEps: List<ArtistAlbum> = emptyList(),
    val liveAlbums: List<ArtistAlbum> = emptyList(),
    val allReleases: List<ArtistAlbum> = emptyList(),
    val nextOffset: Int = 0,
    val hasMore: Boolean = false
)

data class ArtistSummary(
    val id: Long,
    val name: String,
    val coverUrl: String?,
    val subtitle: String? = null
)

data class ArtistFavoritePlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String?,
    val trackCount: Int,
    val playCount: Long,
    val isLikedPlaylist: Boolean = false
)

data class ArtistTopSongsResult(
    val tracks: List<Track>,
    val publishYears: Map<Long, Int> = emptyMap()
)

data class ArtistAlbumDetail(
    val album: ArtistAlbum,
    val artistName: String,
    val description: String?,
    val tracks: List<Track>
)

/** 歌手歌曲列表排序方式。 */
enum class ArtistSongOrder(val value: String) {
    HOT("hot"),
    TIME("time")
}

/** 通用分页结果包装。 */
data class PagedResult<T>(
    val items: List<T>,
    val nextOffset: Int,
    val hasMore: Boolean
)
