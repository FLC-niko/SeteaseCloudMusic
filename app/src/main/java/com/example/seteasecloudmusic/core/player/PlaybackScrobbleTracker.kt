package com.example.seteasecloudmusic.core.player

import com.example.seteasecloudmusic.core.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 听歌打卡（PLV 起播会话 / PLD 有效收听里程碑）协作者。
 * 与 [MusicPlayerController] 共享协程域，统一管理有效收听计时、里程碑防重与切歌结算上报。
 */
internal class PlaybackScrobbleTracker(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val trackPlaybackPreparer: TrackPlaybackPreparer,
    private val nowMs: () -> Long = System::currentTimeMillis
) {
    private var listenStartTimeMs: Long = 0L
    private var accumulatedListenMs: Long = 0L
    private var currentTrackHasScrobbled: Boolean = false

    /** 切换并起播新曲目：重置上一首的打卡计时状态，并异步上报 PLV 建立收听会话。 */
    fun onTrackStarted(track: Track) {
        currentTrackHasScrobbled = false
        accumulatedListenMs = 0L
        listenStartTimeMs = 0L
        triggerScrobbleStart(track)
    }

    /** 播放器开始实际出声时记录本段收听起点。 */
    fun onPlaybackStarted() {
        listenStartTimeMs = nowMs()
    }

    /** 播放器暂停或停止时将本段有效播放时长累计入账。 */
    fun onPlaybackPaused() {
        if (listenStartTimeMs > 0L) {
            accumulatedListenMs += (nowMs() - listenStartTimeMs).coerceAtLeast(0L)
            listenStartTimeMs = 0L
        }
    }

    /** 进度轮询检查：累计播放满 30s 立即触发一次 PLD 打卡上报，同曲目不重复上报。 */
    fun onProgressTick(currentTrack: Track?) {
        if (currentTrackHasScrobbled || currentTrack == null) return
        val currentListenMs = accumulatedListenMs +
            if (listenStartTimeMs > 0L) (nowMs() - listenStartTimeMs).coerceAtLeast(0L) else 0L
        if (currentListenMs >= 30_000L) {
            currentTrackHasScrobbled = true
            val timeToReport = (currentListenMs / 1000L).toInt().coerceAtLeast(30)
            triggerScrobbleForTrack(currentTrack, timeToReport)
        }
    }

    /** 切歌、播完或控制器释放时结算累计有效收听时长，满足阈值后触发打卡上报。 */
    fun flushAndCheckScrobble(trackToScrobble: Track?, positionMs: Int) {
        if (trackToScrobble == null) return

        onPlaybackPaused()

        val actualListenSec = (accumulatedListenMs / 1000L).toInt()
        val durationSec = (trackToScrobble.durationMs ?: 0L) / 1000L

        // 有效收听判定阈值：累计收听 >= 30s，或当前位置过半且累计收听 >= 15s
        val isValidListen = actualListenSec >= 30 ||
            (durationSec > 0 && positionMs / 1000 >= durationSec / 2 && actualListenSec >= 15)

        if (isValidListen) {
            // 上报时长保底 30s
            val timeToReport = actualListenSec.coerceAtLeast(positionMs / 1000).coerceAtLeast(30)
            currentTrackHasScrobbled = true
            triggerScrobbleForTrack(trackToScrobble, timeToReport)
        } else {
            logDebug(">>> Skip scrobble for '${trackToScrobble.title}': listened only ${actualListenSec}s (threshold: >=30s)")
        }

        accumulatedListenMs = 0L
        listenStartTimeMs = 0L
    }

    private fun triggerScrobbleStart(trackToStart: Track) {
        scope.launch(ioDispatcher) {
            val artistName = trackToStart.artists.firstOrNull()?.name ?: ""
            val effectiveId = if (trackToStart.id > 0L) {
                trackToStart.id
            } else {
                trackPlaybackPreparer.resolveOnlineTrackId(trackToStart.title, artistName)
            }

            val totalSec = ((trackToStart.durationMs ?: 0L) / 1000L).toInt()

            if (effectiveId != null && effectiveId > 0L) {
                logDebug(">>> Triggering scrobble PLV (session start) for '${trackToStart.title}' (ID: $effectiveId)")
                trackPlaybackPreparer.scrobbleStart(
                    trackId = effectiveId,
                    sourceId = null,
                    title = trackToStart.title,
                    artist = artistName,
                    totalDurationSeconds = totalSec
                )
            }
        }
    }

    /**
     * 异步执行单曲打卡完成上报（PLD）：
     * 1. 若为在线歌曲（track.id > 0），直接向网易云打卡；
     * 2. 若为本地歌曲（track.id < 0），根据歌曲名与歌手倒查网易云在线曲目 ID，匹配成功后自动打卡；
     * 3. 符合官方规则：本地播放匹配网易云曲库后计入年度报告与收听时长。
     */
    private fun triggerScrobbleForTrack(trackToScrobble: Track, seconds: Int) {
        scope.launch(ioDispatcher) {
            val artistName = trackToScrobble.artists.firstOrNull()?.name ?: ""
            val effectiveId = if (trackToScrobble.id > 0L) {
                trackToScrobble.id
            } else {
                trackPlaybackPreparer.resolveOnlineTrackId(trackToScrobble.title, artistName)
            }

            val totalSec = ((trackToScrobble.durationMs ?: 0L) / 1000L).toInt()

            if (effectiveId != null && effectiveId > 0L) {
                logDebug(">>> Triggering scrobble PLD (milestone/done) for '${trackToScrobble.title}' (Effective ID: $effectiveId), duration: ${seconds}s")
                trackPlaybackPreparer.scrobble(
                    trackId = effectiveId,
                    durationSeconds = seconds,
                    sourceId = null,
                    title = trackToScrobble.title,
                    artist = artistName,
                    totalDurationSeconds = totalSec
                )
            } else {
                logDebug(">>> Skip scrobble for '${trackToScrobble.title}': Not found on NetEase Cloud")
            }
        }
    }

    private fun logDebug(message: String) {
        runCatching { android.util.Log.d("Scrobble", message) }
    }
}
