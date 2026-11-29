package com.example.seteasecloudmusic.core.lyric

/** 已解析歌词仓库接口，直接返回带时间轴和词元结构的 [ParsedLyrics]。 */
interface ParsedLyricsRepository {
    suspend fun getLyrics(songId: Long): Result<ParsedLyrics>
}
