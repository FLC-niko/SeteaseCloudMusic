package com.example.seteasecloudmusic.feature.artist.domain.usecase

import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.repository.ArtistRepository
import javax.inject.Inject

/** 校验歌手 ID 并获取歌手「最新发行」作品。 */
class GetArtistLatestReleaseUseCase @Inject constructor(
    private val artistRepository: ArtistRepository
) {
    suspend operator fun invoke(
        artistId: Long,
        scanLimit: Int = 50
    ): Result<ArtistAlbum?> {
        if (artistId <= 0L) {
            return Result.failure(IllegalArgumentException("invalid artistId"))
        }
        if (scanLimit <= 0) {
            return Result.failure(IllegalArgumentException("invalid scanLimit"))
        }
        return artistRepository.getArtistLatestRelease(
            artistId = artistId,
            scanLimit = scanLimit
        )
    }
}
