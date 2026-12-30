package com.example.seteasecloudmusic.feature.artist.domain.model

/**
 * 网易云歌手发行作品分类与整理工具。
 *
 * 将 `/artist/album` 返回的混合发行列表稳定拆分为 Apple Music 艺人页的四个发行区块：
 * 「最新发行」「专辑」「单曲与 EP」「现场专辑」。
 */
object ArtistReleaseClassifier {

    /** 允许的正常预售/预告超前时间窗口（365 天），用于过滤异常脏时间戳（如 2099 年）。 */
    private const val MAX_FUTURE_PUBLISH_SKEW_MS = 365L * 24L * 60L * 60L * 1000L

    private val LIVE_TITLE_PATTERNS = listOf(
        "演唱会",
        "音乐会",
        "音乐实录",
        "现场实录",
        "现场版",
        "unplugged",
        "(live",
        "（live",
        "[live",
        "【live",
        "live at",
        "live from",
        "live in",
        "in concert"
    )

    private val RELEASE_DESC_COMPARATOR = compareByDescending<ArtistAlbum> { album ->
        val ts = album.publishTimeMs
        when {
            ts != null && ts > 0L -> ts
            album.publishYear != null && album.publishYear > 0 -> album.publishYear.toLong()
            else -> Long.MIN_VALUE
        }
    }

    /**
     * 依据网易云返回的 `type`、`subType`（缺失时按标题与曲目数兜底）判定发行分类。
     */
    fun classify(
        title: String,
        rawType: String?,
        rawSubType: String?,
        trackCount: Int?
    ): ArtistReleaseCategory {
        val type = rawType?.trim().orEmpty()
        val subType = rawSubType?.trim().orEmpty()

        val isSingleOnlyType = type.equals("Single", ignoreCase = true) || type == "单曲"
        val isEpOrSingleType = isSingleOnlyType ||
            type.equals("EP", ignoreCase = true) ||
            type.equals("EP/Single", ignoreCase = true) ||
            type.contains("single", ignoreCase = true) ||
            type.contains("ep", ignoreCase = true) ||
            type.contains("迷你")

        val isLiveByMetadata = subType.contains("现场") ||
            subType.contains("live", ignoreCase = true) ||
            type.contains("现场") ||
            type.contains("live", ignoreCase = true)

        // 当服务端明确给出了非现场的 subType（如录音室版/Remix/伴奏版/DEMO）时，不因歌名含 Live 误判
        val hasExplicitNonLiveSubType = subType.isNotEmpty() && !isLiveByMetadata
        val isLiveByTitle = !hasExplicitNonLiveSubType && matchesLiveTitle(title)

        if (isLiveByMetadata || isLiveByTitle) {
            val isSingleTrackLive = isSingleOnlyType || (isEpOrSingleType && trackCount == 1)
            return if (isSingleTrackLive) {
                ArtistReleaseCategory.SINGLE_AND_EP
            } else {
                ArtistReleaseCategory.LIVE
            }
        }

        if (isEpOrSingleType) {
            return ArtistReleaseCategory.SINGLE_AND_EP
        }

        if (type.isNotEmpty()) {
            return ArtistReleaseCategory.ALBUM
        }

        return if (trackCount != null && trackCount in 1..6) {
            ArtistReleaseCategory.SINGLE_AND_EP
        } else {
            ArtistReleaseCategory.ALBUM
        }
    }

    /**
     * 对一组发行作品执行去重、按发行时间降序排序，并拆分为最新发行与三类发行列表。
     */
    fun partition(
        releases: List<ArtistAlbum>,
        nextOffset: Int = releases.size,
        hasMore: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): ArtistDiscography {
        if (releases.isEmpty()) {
            return ArtistDiscography(
                nextOffset = nextOffset,
                hasMore = hasMore
            )
        }

        val sorted = releases
            .distinctBy { it.id }
            .sortedWith(RELEASE_DESC_COMPARATOR)

        val studioAlbums = ArrayList<ArtistAlbum>()
        val singlesAndEps = ArrayList<ArtistAlbum>()
        val liveAlbums = ArrayList<ArtistAlbum>()
        for (album in sorted) {
            when (album.category) {
                ArtistReleaseCategory.ALBUM -> studioAlbums.add(album)
                ArtistReleaseCategory.SINGLE_AND_EP -> singlesAndEps.add(album)
                ArtistReleaseCategory.LIVE -> liveAlbums.add(album)
            }
        }

        val latestRelease = pickLatestRelease(sorted, nowMs)

        return ArtistDiscography(
            latestRelease = latestRelease,
            studioAlbums = studioAlbums,
            singlesAndEps = singlesAndEps,
            liveAlbums = liveAlbums,
            allReleases = sorted,
            nextOffset = nextOffset,
            hasMore = hasMore
        )
    }

    /**
     * 挑选「最新发行」：排除超长未来异常时间戳，优先取有效发行时间戳且本艺人为主艺人的最新作品。
     */
    fun pickLatestRelease(
        sortedReleasesDesc: List<ArtistAlbum>,
        nowMs: Long = System.currentTimeMillis()
    ): ArtistAlbum? {
        if (sortedReleasesDesc.isEmpty()) return null

        val maxAllowedTs = nowMs + MAX_FUTURE_PUBLISH_SKEW_MS
        val validTimed = sortedReleasesDesc.filter { album ->
            val ts = album.publishTimeMs
            ts != null && ts > 0L && ts <= maxAllowedTs
        }
        val candidates = if (validTimed.isNotEmpty()) validTimed else sortedReleasesDesc
        return candidates.firstOrNull { it.isPrimaryArtist } ?: candidates.firstOrNull()
    }

    private fun matchesLiveTitle(title: String): Boolean {
        val normalized = title.trim().lowercase()
        if (normalized.isEmpty()) return false
        return LIVE_TITLE_PATTERNS.any { pattern -> normalized.contains(pattern) }
    }
}
