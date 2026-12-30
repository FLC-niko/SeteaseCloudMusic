package com.example.seteasecloudmusic.feature.artist.domain.usecase

import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDiscography
import com.example.seteasecloudmusic.feature.artist.domain.repository.ArtistRepository
import javax.inject.Inject

/**
 * 校验参数并一次性拉取分离后的歌手发行目录：
 * 「最新发行」「专辑」「单曲与 EP」「现场专辑」。
 */
class GetArtistDiscographyUseCase @Inject constructor(
    private val artistRepository: ArtistRepository
) {
    suspend operator fun invoke(
        artistId: Long,
        limit: Int = 100,
        offset: Int = 0
    ): Result<ArtistDiscography> {
        if (artistId <= 0L) {
            return Result.failure(IllegalArgumentException("invalid artistId"))
        }
        if (limit <= 0 || offset < 0) {
            return Result.failure(IllegalArgumentException("invalid paging params"))
        }
        return artistRepository.getArtistDiscography(
            artistId = artistId,
            limit = limit,
            offset = offset
        )
    }
}
