package com.example.seteasecloudmusic.core.player

import com.example.seteasecloudmusic.core.common.runCatchingCancellable
import com.example.seteasecloudmusic.core.model.Track
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * 相邻曲目静默预加载协作者：
 * 顺序模式预加载下一首/上一首；随机模式预加载随机下一首与最近历史曲目，
 * 并在预热成功后通过 [onTrackPrepared] 原子回写到当前队列状态。
 */
internal class TrackPrefetchCoordinator(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val trackPlaybackPreparer: TrackPlaybackPreparer,
    private val stateProvider: () -> PlaybackState,
    private val lastHistoryIndexProvider: () -> Int?,
    private val plannedNextShuffleIndexProvider: () -> Int? = { null },
    private val onRetryableFailure: () -> Unit = {},
    private val onTrackPrepared: (index: Int, preparedTrack: Track) -> Unit
) {
    private var prefetchJob: Job? = null
    private var prefetchRequestId: Long = 0L

    /** 取消正在进行的预加载任务并递增请求代数，避免旧预热结果覆盖新队列。 */
    fun invalidate() {
        prefetchRequestId += 1L
        prefetchJob?.cancel()
        prefetchJob = null
    }

    /** 预加载相邻曲目播放直链并写回队列状态。 */
    fun prefetchNeighbors(currentIndex: Int) {
        invalidate()
        val requestId = prefetchRequestId
        prefetchJob = scope.launch(ioDispatcher) {
            val state = stateProvider()
            val queue = state.queueTracks
            if (queue.isEmpty()) return@launch

            when (state.playbackMode) {
                PlaybackMode.SEQUENTIAL,
                PlaybackMode.REPEAT_ONE -> {
                    // 优先预加载下一首
                    val nextIndex = (currentIndex + 1) % queue.size
                    prefetchAt(queue, nextIndex, requestId)

                    // 预加载上一首
                    val prevIndex = if (currentIndex - 1 < 0) queue.size - 1 else currentIndex - 1
                    prefetchAt(queue, prevIndex, requestId)
                }
                PlaybackMode.SHUFFLE -> {
                    if (queue.size > 1) {
                        val candidates = queue.indices.filter { it != currentIndex }
                        val plannedNext = plannedNextShuffleIndexProvider()
                            ?.takeIf { it in queue.indices && it != currentIndex }
                        val nextRandom = plannedNext ?: candidates.random()
                        prefetchAt(queue, nextRandom, requestId)
                    }
                    val lastHistoryIndex = lastHistoryIndexProvider()
                    if (lastHistoryIndex != null && lastHistoryIndex in queue.indices) {
                        prefetchAt(queue, lastHistoryIndex, requestId)
                    }
                }
            }
        }
    }

    private suspend fun prefetchAt(queue: List<Track>, index: Int, requestId: Long) {
        val target = queue[index]
        val firstAttempt = runCatchingCancellable { trackPlaybackPreparer(target) }.getOrNull()
        val finalResult = if (firstAttempt?.isFailure == true &&
            isTransientIoFailure(firstAttempt.exceptionOrNull()) &&
            scope.isActive &&
            requestId == prefetchRequestId
        ) {
            // 后台预热偶发网络抖动时，驱逐失效连接池并静默重试一次，避免切歌瞬间才冷拉直链
            onRetryableFailure()
            delay(PREFETCH_RETRY_DELAY_MS)
            if (!scope.isActive || requestId != prefetchRequestId) return
            runCatchingCancellable { trackPlaybackPreparer(target) }.getOrNull()
        } else {
            firstAttempt
        }
        finalResult?.onSuccess { preparedTrack ->
            if (!scope.isActive || requestId != prefetchRequestId) return@onSuccess
            onTrackPrepared(index, preparedTrack)
        }
    }

    companion object {
        private const val PREFETCH_RETRY_DELAY_MS = 2_000L

        internal fun isTransientIoFailure(error: Throwable?): Boolean {
            if (error == null) return false
            return generateSequence(error) { it.cause }.any { it is IOException }
        }
    }
}

/**
 * 剥离短时效的在线播放直链（http/https 签名 URL），只保留本地文件路径。
 * 用于播放状态持久化与恢复：过期直链直接复用会被 CDN 拒绝（HTTP 403）。
 */
internal fun Track.withoutExpiredRemoteUrl(): Track {
    val url = playableUrl ?: return this
    return if (url.startsWith("http://") || url.startsWith("https://")) {
        val isStaleLosslessMp3 = audioFormat.equals("MP3", ignoreCase = true) && (
            (audioBitrateKbps ?: 0) > 320 ||
                audioQualityLevel?.lowercase() in setOf("lossless", "hires", "jymaster")
            )
        copy(
            playableUrl = null,
            audioFormat = if (isStaleLosslessMp3) null else audioFormat
        )
    } else {
        this
    }
}
