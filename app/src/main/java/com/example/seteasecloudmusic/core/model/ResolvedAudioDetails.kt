package com.example.seteasecloudmusic.core.model

/** 解析后的曲目音质与来源展示详情，供播放器页与曲目操作面板复用。 */
data class ResolvedAudioDetails(
    val summaryBadge: String,
    val sourceTag: String,
    val formatTag: String,
    val bitrateTag: String,
    val sourceText: String,
    val qualityText: String,
    val formatText: String,
    val bitrateText: String,
    val sampleRateText: String,
    val fileSizeText: String,
    val lyricSourceText: String,
    val albumText: String,
    val identifierLabel: String,
    val identifierValue: String
)
