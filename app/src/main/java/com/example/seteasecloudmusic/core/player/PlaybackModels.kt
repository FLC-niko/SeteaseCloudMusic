package com.example.seteasecloudmusic.core.player

import com.example.seteasecloudmusic.core.model.Track

enum class PlayerStatus { IDLE, BUFFERING, PLAYING, PAUSED, ENDED, ERROR }

enum class PlaybackMode {
    SEQUENTIAL,  // 顺序播放 / 列表循环
    SHUFFLE,     // 随机播放
    REPEAT_ONE;  // 单曲循环

    fun next(): PlaybackMode = when (this) {
        SEQUENTIAL -> SHUFFLE
        SHUFFLE -> REPEAT_ONE
        REPEAT_ONE -> SEQUENTIAL
    }
}

data class PlaybackState(
    val status: PlayerStatus = PlayerStatus.IDLE,
    val currentTrack: Track? = null,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val errorMessage: String? = null,
    val queueTracks: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val playbackMode: PlaybackMode = PlaybackMode.SEQUENTIAL,
    val queueSource: String? = null
)
