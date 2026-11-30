package com.example.seteasecloudmusic.core.download

/** 下载场景解析出的完整可用音源直链及元信息。 */
data class ResolvedDownloadTrackUrl(
    val url: String,
    val actualLevel: String,
    val formatHint: String? = null,
    val fileSizeBytes: Long? = null
)

/** 下载直链解析接口，由 data 层实现并通过 Hilt 绑定，避免下载模块反向依赖业务 feature。 */
interface DownloadTrackUrlResolver {
    /** 解析下载用的完整音源直链：过滤试听片段，并按音质梯度自动向下降级。 */
    suspend fun resolveDownloadTrackUrl(
        trackId: Long,
        preferredLevel: String = "hires"
    ): Result<ResolvedDownloadTrackUrl>
}
