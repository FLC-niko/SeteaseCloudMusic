package com.example.seteasecloudmusic.core.player

import android.content.ComponentName
import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.seteasecloudmusic.core.common.runCatchingCancellable
import com.example.seteasecloudmusic.core.common.toUserFriendlyMessage
import com.example.seteasecloudmusic.core.cache.PlaybackCacheManager
import com.example.seteasecloudmusic.core.cache.SavedPlaybackState
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.network.ApiHttpException
import com.example.seteasecloudmusic.core.network.HttpConnectionPoolRegistry
import com.example.seteasecloudmusic.core.network.NetworkMonitor
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import com.example.seteasecloudmusic.core.settings.TrackClickBehavior
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局音乐播放控制器（单例）。
 * 负责维护播放队列、与 [MusicService] 的 MediaController 连接、播放直链预加载与异常重试、
 * 播放进度同步、本地状态持久化及听歌打卡上报。
 */
@Singleton
class MusicPlayerController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val trackPlaybackPreparer: TrackPlaybackPreparer,
    private val playbackCacheManager: PlaybackCacheManager,
    private val networkMonitor: NetworkMonitor,
    private val connectionPoolRegistry: HttpConnectionPoolRegistry,
    private val playerSettingsManager: PlayerSettingsManager
) {
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
    // 控制器自己的协程域：用于异步连接服务、拉 URL、更新状态
    private val scope = CoroutineScope(SupervisorJob() + mainDispatcher)

    // Media3 控制端（连接到 MusicService 的 MediaSession）
    private var controller: MediaController? = null
    private var connectionFuture: ListenableFuture<MediaController>? = null
    private var reconnectJob: Job? = null

    // MusicService 进程内直连 Player 引用（当后台 MediaController IPC 断连或延迟时作为保底通道）
    private var servicePlayer: Player? = null
    private var lastEndedTrackKey: String? = null

    // 进度轮询任务：每 500ms 同步一次 position/duration 到 UI
    private var progressJob: Job? = null
    private var playJob: Job? = null
    private var latestPlayRequestId: Long = 0L
    private var lastPersistTimeMs: Long = 0L

    // 历史播放足迹栈：记录实际听过的曲目顺序，切上一首时按真实顺序依次倒序返回
    private val playbackHistory = ArrayDeque<Int>()
    // 随机播放模式下预先锁定的下一首队列索引，确保预加载的曲目与切歌实际播放的曲目一致
    private var plannedNextShuffleIndex: Int? = null
    private var pendingPlayItem: Pair<MediaItem, Int>? = null
    private var isConnecting: Boolean = false
    private var reconnectRequested = false

    // 可恢复播放源错误重试计数（配合重试上限与退避延迟避免死循环）
    private var streamUrlRetryCount = 0
    // 因网络切换/断网中断播放后待网络恢复时自动续播标记（用户主动暂停/停止时清除）
    private var pendingNetworkRecovery = false
    private var networkRecoveryJob: Job? = null
    private var bufferingStallJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    // 切歌请求代际号与缓冲卡死看门狗任务
    private var seekGraceUntilMs: Long = 0L
    private var seekBufferingGraceJob: Job? = null

    // 听歌打卡（PLV/PLD）协作者
    private val scrobbleTracker = PlaybackScrobbleTracker(
        scope = scope,
        ioDispatcher = ioDispatcher,
        trackPlaybackPreparer = trackPlaybackPreparer
    )

    // 相邻曲目静默预加载协作者
    private val prefetchCoordinator = TrackPrefetchCoordinator(
        scope = scope,
        ioDispatcher = ioDispatcher,
        trackPlaybackPreparer = trackPlaybackPreparer,
        stateProvider = { _playbackState.value },
        lastHistoryIndexProvider = { playbackHistory.lastOrNull() },
        plannedNextShuffleIndexProvider = { plannedNextShuffleIndex },
        onRetryableFailure = { connectionPoolRegistry.evictAll() },
        onTrackPrepared = { targetIndex, preparedTrack ->
            _playbackState.update { current ->
                val q = current.queueTracks.toMutableList()
                if (targetIndex in q.indices) {
                    q[targetIndex] = preparedTrack
                }
                current.copy(queueTracks = q)
            }
        }
    )

    init {
        // 切至 IO 线程异步恢复上次持久化的播放队列与进度，避免冷启动在主线程同步反序列化大队列 JSON
        scope.launch(ioDispatcher) {
            val saved = playbackCacheManager.getSavedPlaybackState()
            if (saved != null && saved.queueTracks.isNotEmpty() && saved.currentQueueIndex in saved.queueTracks.indices) {
                // 在线签名直链具有短时效，冷启动恢复时清除旧直链（首次起播重新解析），本地文件路径保留
                val restoredQueue = saved.queueTracks.map { it.withoutExpiredRemoteUrl() }
                val track = restoredQueue.getOrNull(saved.currentQueueIndex)
                _playbackState.update { current ->
                    // 若用户在异步恢复完成前已主动点播了新曲目，则不覆盖当前播放态
                    if (current.queueTracks.isNotEmpty() || current.currentTrack != null) {
                        current
                    } else {
                        current.copy(
                            status = PlayerStatus.PAUSED,
                            currentTrack = track,
                            currentPositionMs = saved.currentPositionMs,
                            durationMs = saved.durationMs,
                            queueTracks = restoredQueue,
                            currentQueueIndex = saved.currentQueueIndex,
                            playbackMode = saved.playbackMode
                        )
                    }
                }
            }
        }

        // 连接由首帧后的分阶段预热或实际播放命令触发，避免冷启动首帧提前拉起 MusicService 与 ExoPlayer
        scope.launch {
            networkMonitor.networkChanged.collect {
                scheduleNetworkRecoveryCheck()
            }
        }
    }

    private fun activePlayer(): Player? = controller?.takeIf { it.isConnected } ?: servicePlayer

    // 监听 Media3 播放器状态变化并映射到 PlaybackState
    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val c = activePlayer() ?: return
            val state = _playbackState.value
            val currentStatus = state.status
            if (shouldIgnoreStalePlayerStateEvent(
                    playbackState = playbackState,
                    currentStatus = currentStatus,
                    activeMediaId = c.currentMediaItem?.mediaId,
                    currentTrackId = state.currentTrack?.id
                )
            ) {
                return
            }

            val withinSeekGrace = isWithinSeekBufferingGrace()
            val mapped = resolveMappedStatusForPlaybackState(
                playbackState = playbackState,
                isPlaying = c.isPlaying,
                playWhenReady = c.playWhenReady,
                playbackSuppressionReason = c.playbackSuppressionReason,
                currentStatus = currentStatus,
                withinSeekGrace = withinSeekGrace
            )

            if (playbackState == Player.STATE_ENDED) {
                stopProgressTicker()
                cancelSeekBufferingGrace()
                cancelBufferingStallWatchdog()
                handleTrackEnded()
                return
            }

            if (playbackState == Player.STATE_READY) {
                cancelSeekBufferingGrace()
            }

            if (mapped == PlayerStatus.BUFFERING) {
                scheduleBufferingStallWatchdog()
            } else {
                cancelBufferingStallWatchdog()
            }

            val activeMediaId = c.currentMediaItem?.mediaId
            _playbackState.update { current ->
                val matchesActiveTrack = shouldReusePlayerMediaItem(activeMediaId, current.currentTrack?.id)
                val pos = if (!matchesActiveTrack) {
                    current.currentPositionMs
                } else if (
                    (mapped == PlayerStatus.BUFFERING || (playbackState == Player.STATE_BUFFERING && withinSeekGrace)) &&
                    current.currentPositionMs > 0 &&
                    c.currentPosition <= 0L
                ) {
                    current.currentPositionMs
                } else {
                    c.currentPosition.toInt().coerceAtLeast(0)
                }
                val dur = if (matchesActiveTrack) {
                    c.duration.takeIf { d -> d > 0 }?.toInt() ?: current.durationMs
                } else {
                    current.durationMs
                }
                current.copy(
                    status = mapped,
                    currentPositionMs = pos,
                    durationMs = dur
                )
            }

            if (mapped == PlayerStatus.PLAYING) startProgressTicker() else stopProgressTicker()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val c = activePlayer()
            val withinSeekGrace = isWithinSeekBufferingGrace()
            val keepCurrentStatusOnFalse = !isPlaying && c != null && shouldKeepStatusOnIsPlayingFalse(
                currentStatus = _playbackState.value.status,
                playbackState = c.playbackState,
                playWhenReady = c.playWhenReady,
                playbackSuppressionReason = c.playbackSuppressionReason,
                withinSeekGrace = withinSeekGrace
            )
            _playbackState.update { current ->
                if (!isPlaying && (
                        keepCurrentStatusOnFalse ||
                        current.status == PlayerStatus.BUFFERING ||
                        current.status == PlayerStatus.ERROR
                    )
                ) {
                    current
                } else {
                    current.copy(status = if (isPlaying) PlayerStatus.PLAYING else PlayerStatus.PAUSED)
                }
            }
            if (isPlaying) {
                cancelSeekBufferingGrace()
                streamUrlRetryCount = 0
                pendingNetworkRecovery = false
                cancelBufferingStallWatchdog()
                scrobbleTracker.onPlaybackStarted()
                startProgressTicker()
            } else {
                if (_playbackState.value.status != PlayerStatus.PLAYING) {
                    // 切歌缓冲或异常态必须立即停止进度轮询，防止继续把上一首歌的进度写入新曲目
                    stopProgressTicker()
                }
                if (!keepCurrentStatusOnFalse) {
                    scrobbleTracker.onPlaybackPaused()
                    stopProgressTicker()
                    persistCurrentState()
                }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val selectedAudioFormat = tracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                ?.let { group ->
                    (0 until group.length)
                        .firstOrNull { group.isTrackSelected(it) }
                        ?.let { group.getTrackFormat(it) }
                } ?: return

            val detectedFormat = mapMimeTypeToAudioFormat(
                sampleMimeType = selectedAudioFormat.sampleMimeType,
                containerMimeType = selectedAudioFormat.containerMimeType,
                codecs = selectedAudioFormat.codecs
            )
            val detectedSampleRate = selectedAudioFormat.sampleRate.takeIf { it > 0 }
            if (detectedFormat == null && detectedSampleRate == null) return

            _playbackState.update { state ->
                val currentTrack = state.currentTrack ?: return@update state
                val nextFormat = detectedFormat ?: currentTrack.audioFormat
                val nextSampleRate = currentTrack.audioSampleRateHz ?: detectedSampleRate
                if (nextFormat == currentTrack.audioFormat && nextSampleRate == currentTrack.audioSampleRateHz) {
                    return@update state
                }
                val updatedTrack = currentTrack.copy(
                    audioFormat = nextFormat,
                    audioSampleRateHz = nextSampleRate
                )
                val updatedQueue = if (state.currentQueueIndex in state.queueTracks.indices &&
                    state.queueTracks[state.currentQueueIndex].id == updatedTrack.id
                ) {
                    state.queueTracks.toMutableList().apply { this[state.currentQueueIndex] = updatedTrack }
                } else {
                    state.queueTracks
                }
                state.copy(
                    currentTrack = updatedTrack,
                    queueTracks = updatedQueue
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            stopProgressTicker()
            cancelBufferingStallWatchdog()

            val currentTrack = _playbackState.value.currentTrack
            val isRemoteTrack = currentTrack != null && !isLocalPlayableUrl(currentTrack.playableUrl)
            val isRecoverableSourceError = isRecoverablePlaybackError(error.errorCode)

            // 可恢复流媒体错误重试上限（单次播放请求最多重解析直链重试 MAX_STREAM_RETRY_COUNT 次，并附带退避延迟）
            if (isRecoverableSourceError && isRemoteTrack) {
                if (streamUrlRetryCount < MAX_STREAM_RETRY_COUNT) {
                    val attempt = ++streamUrlRetryCount
                    connectionPoolRegistry.evictAll()
                    trackPlaybackPreparer.invalidateTrackUrl(currentTrack.id)
                    retryPlaybackWithFreshUrl(delayMs = resolveStreamRetryDelayMs(attempt))
                    return
                }
                pendingNetworkRecovery = true
            } else {
                pendingNetworkRecovery = false
            }

            _playbackState.update {
                it.copy(status = PlayerStatus.ERROR, errorMessage = error.toUserFriendlyMessage("播放"))
            }
        }
    }

    private val mediaControllerListener = object : MediaController.Listener {
        override fun onDisconnected(disconnectedController: MediaController) {
            handleControllerDisconnected(disconnectedController)
        }
    }

    /** 建立到 MusicService 的连接 */
    fun connect() {
        if (!scope.isActive || isConnecting) return
        if (controller?.isConnected == true) return

        controller?.let { detachController(it) }
        isConnecting = true
        val token = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, token)
            .setListener(mediaControllerListener)
            .buildAsync()
        connectionFuture = future

        future.addListener(
            {
                // 旧连接被替换或释放后，旧 Future 的回调不能再接管当前控制器。
                if (connectionFuture !== future) return@addListener

                connectionFuture = null
                isConnecting = false

                var connectedController: MediaController? = null
                var failure: Throwable? = null
                try {
                    connectedController = future.get()
                } catch (e: Throwable) {
                    failure = e
                }

                if (!scope.isActive) {
                    connectedController?.release()
                } else if (connectedController != null && connectedController.isConnected) {
                    attachController(connectedController)
                } else {
                    _playbackState.update {
                        it.copy(
                            status = PlayerStatus.ERROR,
                            errorMessage = failure.toUserFriendlyMessage("连接播放器服务")
                        )
                    }
                    scheduleReconnectIfNeeded()
                }
            },
            context.mainExecutor
        )
    }

    fun bindServicePlayer(player: Player) {
        servicePlayer = player
    }

    fun unbindServicePlayer(player: Player?) {
        if (servicePlayer === player) {
            servicePlayer = null
        }
    }

    fun onServicePlayerEnded() {
        handleTrackEnded()
    }

    private fun handleTrackEnded() {
        val state = _playbackState.value
        val current = state.currentTrack
        // 以队列位置 + 曲目 ID + 请求 ID 去重，防止 MediaController 与 ServicePlayer 双通道重复触发切歌
        val endedKey = "${state.currentQueueIndex}_${current?.id ?: -1L}_$latestPlayRequestId"
        if (lastEndedTrackKey == endedKey) return
        lastEndedTrackKey = endedKey

        val dur = state.durationMs
        scrobbleTracker.flushAndCheckScrobble(current, dur)
        playNextInternal(isAutoAdvance = true)
    }

    /**
     * MusicService 被系统销毁后，由服务显式通知控制器。
     * Controller 是应用级单例，不能随着某一次 Service 实例一起失效。
     */
    fun onServiceDestroyed(shouldReconnect: Boolean) {
        if (!scope.isActive) return

        reconnectJob?.cancel()
        reconnectJob = null
        connectionFuture?.let { MediaController.releaseFuture(it) }
        connectionFuture = null
        isConnecting = false

        val state = _playbackState.value
        reconnectRequested = shouldReconnect
        if (shouldReconnect) {
            val track = state.currentTrack
            val url = track?.playableUrl
            pendingPlayItem = if (track != null && !url.isNullOrBlank()) {
                buildMediaItem(track, url) to state.currentPositionMs
            } else {
                null
            }
            _playbackState.update { it.copy(status = PlayerStatus.PAUSED) }
        } else {
            pendingPlayItem = null
        }

        controller?.let { detachController(it) }
        stopProgressTicker()
        scheduleReconnectIfNeeded()
    }

    private fun attachController(connectedController: MediaController) {
        if (!scope.isActive || controller != null) {
            connectedController.release()
            return
        }

        controller = connectedController
        connectedController.addListener(playerListener)

        // 若存在连接建立前挂起的待播项，连接就绪后立即起播
        val pendingItem = pendingPlayItem
        if (pendingItem != null) {
            val (item, seekMs) = pendingItem
            if (seekMs > 0) {
                connectedController.setMediaItem(item, seekMs.toLong())
            } else {
                connectedController.setMediaItem(item)
            }
            connectedController.prepare()
            connectedController.play()
            pendingPlayItem = null
            reconnectRequested = false
        } else if (reconnectRequested) {
            reconnectRequested = false
            val state = _playbackState.value
            if (state.currentQueueIndex in state.queueTracks.indices) {
                playQueueIndex(state.currentQueueIndex, state.currentPositionMs)
            }
        } else {
            val state = _playbackState.value
            if (shouldReusePlayerMediaItem(
                    connectedController.currentMediaItem?.mediaId,
                    state.currentTrack?.id
                )
            ) {
                val syncedStatus = resolveMappedStatusForPlaybackState(
                    playbackState = connectedController.playbackState,
                    isPlaying = connectedController.isPlaying,
                    playWhenReady = connectedController.playWhenReady,
                    playbackSuppressionReason = connectedController.playbackSuppressionReason,
                    currentStatus = state.status,
                    withinSeekGrace = false
                )
                _playbackState.update { it.copy(status = syncedStatus) }
                if (syncedStatus == PlayerStatus.PLAYING) {
                    streamUrlRetryCount = 0
                    pendingNetworkRecovery = false
                    startProgressTicker()
                } else if (syncedStatus == PlayerStatus.BUFFERING) {
                    scheduleBufferingStallWatchdog()
                }
            }
        }
    }

    private fun handleControllerDisconnected(disconnectedController: MediaController) {
        if (controller !== disconnectedController) return

        val state = _playbackState.value
        val shouldReconnect = state.currentTrack != null &&
            state.status in setOf(PlayerStatus.PLAYING, PlayerStatus.BUFFERING)
        reconnectRequested = shouldReconnect
        persistCurrentState()
        detachController(disconnectedController)
        stopProgressTicker()

        if (shouldReconnect) {
            _playbackState.update { it.copy(status = PlayerStatus.PAUSED) }
            scheduleReconnectIfNeeded()
        }
    }

    private fun detachController(controllerToDetach: MediaController) {
        if (controller === controllerToDetach) {
            controller = null
        }
        controllerToDetach.removeListener(playerListener)
        controllerToDetach.release()
    }

    private fun scheduleReconnectIfNeeded() {
        if (!reconnectRequested || !scope.isActive) return

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(SERVICE_RECONNECT_DELAY_MS)
            if (reconnectRequested && controller == null && !isConnecting) {
                connect()
            }
        }
    }

    fun replaceQueueAndPlay(
        tracks: List<Track>,
        startIndex: Int = 0,
        queueSource: String? = null,
        playbackMode: PlaybackMode? = null
    ) {
        val snapshot = tracks.toList()
        if (snapshot.isEmpty()) {
            _playbackState.update {
                it.copy(status = PlayerStatus.ERROR, errorMessage = "播放列表为空")
            }
            return
        }
        if (startIndex !in snapshot.indices) {
            _playbackState.update {
                it.copy(
                    status = PlayerStatus.ERROR,
                    errorMessage = "播放序号无效"
                )
            }
            return
        }

        playbackHistory.clear()
        plannedNextShuffleIndex = null

        _playbackState.update {
            it.copy(
                queueTracks = snapshot,
                currentQueueIndex = startIndex,
                currentPositionMs = 0,
                errorMessage = null,
                queueSource = queueSource,
                playbackMode = playbackMode ?: it.playbackMode
            )
        }

        playQueueIndex(startIndex, initialSeekMs = 0)
    }

    fun play(track: Track) {
        replaceQueueAndPlay(listOf(track), startIndex = 0)
    }

    /**
     * 处理列表中的单曲点击播放，依据 [PlayerSettingsManager.trackClickBehavior] 决定：
     * - [TrackClickBehavior.REPLACE_QUEUE]：用目标列表替换当前播放列表并从 [startIndex] 开始播放；
     * - [TrackClickBehavior.INSERT_SINGLE]：保留现有播放列表，仅将所选曲目插入当前位置（已在列表中则直接定位）并立即播放。
     */
    fun playTrackFromList(
        tracks: List<Track>,
        startIndex: Int = 0,
        queueSource: String? = null
    ) {
        val snapshot = tracks.toList()
        if (snapshot.isEmpty()) {
            _playbackState.update {
                it.copy(status = PlayerStatus.ERROR, errorMessage = "播放列表为空")
            }
            return
        }
        if (startIndex !in snapshot.indices) {
            _playbackState.update {
                it.copy(
                    status = PlayerStatus.ERROR,
                    errorMessage = "播放序号无效"
                )
            }
            return
        }

        when (playerSettingsManager.trackClickBehavior.value) {
            TrackClickBehavior.REPLACE_QUEUE -> {
                replaceQueueAndPlay(snapshot, startIndex, queueSource)
            }
            TrackClickBehavior.INSERT_SINGLE -> {
                insertAndPlay(snapshot[startIndex])
            }
        }
    }

    /**
     * 处理无所属列表的单曲点击播放（如艺人新歌卡片），遵循当前点击歌曲播放行为设置。
     */
    fun playSingleTrack(track: Track) {
        playTrackFromList(listOf(track), startIndex = 0)
    }

    /**
     * 将单曲插入当前播放列表紧随当前曲目之后的位置（若已在队列中则直接定位，不重复添加）并立即播放。
     */
    fun insertAndPlay(track: Track) {
        val state = _playbackState.value
        val previousQueue = state.queueTracks
        val previousIndex = state.currentQueueIndex

        if (previousQueue.isEmpty()) {
            replaceQueueAndPlay(listOf(track), startIndex = 0, queueSource = null)
            return
        }

        val resolution = resolveSingleTrackInsertAndPlay(
            currentQueue = previousQueue,
            currentIndex = previousIndex,
            track = track
        )

        if (resolution.isAlreadyCurrent) {
            when (state.status) {
                PlayerStatus.PLAYING,
                PlayerStatus.BUFFERING -> return
                PlayerStatus.PAUSED,
                PlayerStatus.IDLE -> {
                    resume()
                    return
                }
                PlayerStatus.ENDED,
                PlayerStatus.ERROR -> {
                    playQueueIndex(resolution.targetIndex, initialSeekMs = 0)
                    return
                }
            }
        }

        val updatedHistory = updateHistoryForSingleTrackJump(
            history = playbackHistory,
            previousIndex = previousIndex,
            previousQueueSize = previousQueue.size,
            insertedAtIndex = resolution.insertedAtIndex
        )
        playbackHistory.clear()
        playbackHistory.addAll(updatedHistory)
        plannedNextShuffleIndex = null

        _playbackState.update {
            it.copy(
                queueTracks = resolution.updatedQueue,
                currentQueueIndex = resolution.targetIndex,
                currentPositionMs = 0,
                errorMessage = null
            )
        }

        playQueueIndex(resolution.targetIndex, initialSeekMs = 0)
    }

    /**
     * 将歌曲插入到当前播放队列中紧接着当前播放曲目的位置（下一首播放）
     */
    fun insertNext(track: Track) {
        val state = _playbackState.value
        val queue = state.queueTracks.toMutableList()
        if (queue.isEmpty()) {
            replaceQueueAndPlay(listOf(track), startIndex = 0)
            return
        }

        val currentIndex = state.currentQueueIndex
        val existingIndex = queue.indexOfFirst { it.id == track.id }

        if (existingIndex == currentIndex && currentIndex != -1) {
            return
        }

        var newCurrentIndex = currentIndex
        if (existingIndex != -1) {
            queue.removeAt(existingIndex)
            if (existingIndex < currentIndex) {
                newCurrentIndex--
            }
        }

        val insertIndex = if (newCurrentIndex in queue.indices) newCurrentIndex + 1 else queue.size
        queue.add(insertIndex, track)

        _playbackState.update {
            it.copy(
                queueTracks = queue,
                currentQueueIndex = newCurrentIndex
            )
        }

        plannedNextShuffleIndex = null
        prefetchNeighbors(newCurrentIndex)
        persistCurrentState()
    }

    /**
     * 批量将多首歌曲插入到当前播放队列中紧接着当前播放曲目的位置（下一首播放）
     */
    fun insertNextBatch(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val state = _playbackState.value
        val queue = state.queueTracks.toMutableList()
        if (queue.isEmpty()) {
            replaceQueueAndPlay(tracks, startIndex = 0)
            return
        }

        val currentIndex = state.currentQueueIndex
        val currentPlayingTrackId = if (currentIndex in queue.indices) queue[currentIndex].id else -1L

        // 过滤掉当前正在播放的曲目，避免打断当前播放
        val toInsert = tracks.filter { it.id != currentPlayingTrackId }
        if (toInsert.isEmpty()) return

        val toInsertIds = toInsert.map { it.id }.toSet()
        val newQueue = mutableListOf<Track>()
        var newCurrentIndex = currentIndex

        for (i in queue.indices) {
            val item = queue[i]
            if (item.id in toInsertIds) {
                if (i < currentIndex) {
                    newCurrentIndex--
                }
            } else {
                newQueue.add(item)
            }
        }

        val insertIndex = if (newCurrentIndex in newQueue.indices) newCurrentIndex + 1 else newQueue.size
        newQueue.addAll(insertIndex, toInsert)

        _playbackState.update {
            it.copy(
                queueTracks = newQueue,
                currentQueueIndex = newCurrentIndex
            )
        }

        plannedNextShuffleIndex = null
        prefetchNeighbors(newCurrentIndex)
        persistCurrentState()
    }

    /**
     * 歌单首屏预览起播后，完整歌单到达时在后台补全播放队列（不打断当前播放曲目）。
     */
    fun upgradeQueueIfMatchingSource(expectedQueueSource: String, fullTracks: List<Track>) {
        if (fullTracks.isEmpty()) return
        val state = _playbackState.value
        if (state.queueSource != expectedQueueSource || state.queueTracks.isEmpty()) return
        val currentIdx = state.currentQueueIndex
        val currentTrack = state.queueTracks.getOrNull(currentIdx) ?: return

        val upgraded = mergeUpgradedQueue(
            currentQueue = state.queueTracks,
            currentIndex = currentIdx,
            fullTracks = fullTracks
        ) ?: return

        val (newQueue, newIndex) = upgraded
        var applied = false
        _playbackState.update { current ->
            if (current.queueSource == expectedQueueSource &&
                current.currentQueueIndex in current.queueTracks.indices &&
                current.queueTracks[current.currentQueueIndex].id == currentTrack.id
            ) {
                applied = true
                current.copy(
                    queueTracks = newQueue,
                    currentQueueIndex = newIndex
                )
            } else {
                current
            }
        }
        if (applied) {
            plannedNextShuffleIndex = null
            prefetchNeighbors(newIndex)
            persistCurrentState()
        }
    }

    fun playNext() {
        playNextInternal(isAutoAdvance = false)
    }

    fun playPrevious(forcePreviousSong: Boolean = false) {
        val state = _playbackState.value
        val queue = state.queueTracks
        if (queue.isEmpty()) return

        // 上一首回到开头阈值（ms，超过 3000ms 时优先从头重播当前曲目；手势强切上一首除外）
        if (!forcePreviousSong && state.currentPositionMs > 3000) {
            seekTo(0)
            return
        }

        // 优先从历史足迹栈中弹出最近听过的曲目返回（随机模式下按实际播放顺序回退）
        if (playbackHistory.isNotEmpty()) {
            val prevIndex = playbackHistory.removeLast()
            if (prevIndex in queue.indices && prevIndex != state.currentQueueIndex) {
                playQueueIndex(prevIndex, initialSeekMs = 0)
                return
            }
        }

        // 无历史记录时，顺序与单曲循环模式取前一首，随机模式回到当前曲目开头
        val prevIndex = when (state.playbackMode) {
            PlaybackMode.SHUFFLE -> {
                seekTo(0)
                return
            }
            PlaybackMode.SEQUENTIAL,
            PlaybackMode.REPEAT_ONE -> {
                val idx = state.currentQueueIndex - 1
                if (idx < 0) queue.size - 1 else idx
            }
        }
        playQueueIndex(prevIndex, initialSeekMs = 0)
    }

    fun playQueueIndexAt(index: Int) {
        val state = _playbackState.value
        val queue = state.queueTracks
        if (index !in queue.indices) return
        if (index == state.currentQueueIndex && state.status == PlayerStatus.PLAYING) {
            return
        }
        if (index == state.currentQueueIndex && (state.status == PlayerStatus.PAUSED || state.status == PlayerStatus.IDLE)) {
            resume()
            return
        }
        _playbackState.update {
            it.copy(
                currentQueueIndex = index,
                currentPositionMs = 0,
                errorMessage = null
            )
        }
        playQueueIndex(index, initialSeekMs = 0)
    }

    fun removeQueueTrackAt(index: Int) {
        val state = _playbackState.value
        val queue = state.queueTracks.toMutableList()
        if (index !in queue.indices) return

        val currentIndex = state.currentQueueIndex
        queue.removeAt(index)
        plannedNextShuffleIndex = null

        if (queue.isEmpty()) {
            stop()
            _playbackState.update {
                it.copy(
                    queueTracks = emptyList(),
                    currentTrack = null,
                    currentQueueIndex = -1,
                    status = PlayerStatus.IDLE,
                    currentPositionMs = 0,
                    durationMs = 0
                )
            }
            return
        }

        val newCurrentIndex = when {
            index < currentIndex -> currentIndex - 1
            index == currentIndex -> {
                val nextIdx = index.coerceAtMost(queue.lastIndex)
                _playbackState.update {
                    it.copy(
                        queueTracks = queue,
                        currentQueueIndex = nextIdx,
                        currentPositionMs = 0
                    )
                }
                playQueueIndex(nextIdx, initialSeekMs = 0)
                return
            }
            else -> currentIndex
        }

        _playbackState.update {
            it.copy(
                queueTracks = queue,
                currentQueueIndex = newCurrentIndex
            )
        }
    }

    fun clearQueue() {
        plannedNextShuffleIndex = null
        stop()
        _playbackState.update {
            it.copy(
                queueTracks = emptyList(),
                currentTrack = null,
                currentQueueIndex = -1,
                status = PlayerStatus.IDLE,
                currentPositionMs = 0,
                durationMs = 0
            )
        }
    }

    fun togglePlaybackMode() {
        plannedNextShuffleIndex = null
        val nextMode = _playbackState.value.playbackMode.next()
        _playbackState.update { it.copy(playbackMode = nextMode) }
        prefetchNeighbors(_playbackState.value.currentQueueIndex)
        persistCurrentState()
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        plannedNextShuffleIndex = null
        _playbackState.update { it.copy(playbackMode = mode) }
        prefetchNeighbors(_playbackState.value.currentQueueIndex)
        persistCurrentState()
    }

    fun replayCurrent() {
        val state = _playbackState.value
        when {
            state.currentQueueIndex in state.queueTracks.indices -> {
                playQueueIndex(state.currentQueueIndex, initialSeekMs = state.currentPositionMs)
            }

            state.currentTrack != null -> {
                play(state.currentTrack)
            }
        }
    }

    fun pause() {
        pendingNetworkRecovery = false
        networkRecoveryJob?.cancel()
        networkRecoveryJob = null
        cancelSeekBufferingGrace()
        cancelBufferingStallWatchdog()
        activePlayer()?.pause()
        persistCurrentState()
    }

    fun resume() {
        pendingNetworkRecovery = false
        val c = activePlayer()
        val state = _playbackState.value
        if (c != null && shouldReusePlayerMediaItem(c.currentMediaItem?.mediaId, state.currentTrack?.id)) {
            c.play()
        } else if (state.currentQueueIndex in state.queueTracks.indices) {
            // 冷启动恢复播放或队列切歌尚未加载媒体源时，按记录的进度起播
            playQueueIndex(state.currentQueueIndex, initialSeekMs = state.currentPositionMs)
        } else {
            c?.play()
        }
    }

    fun stop() {
        pendingNetworkRecovery = false
        networkRecoveryJob?.cancel()
        networkRecoveryJob = null
        cancelSeekBufferingGrace()
        cancelBufferingStallWatchdog()
        activePlayer()?.stop()
        persistCurrentState()
    }

    fun seekTo(positionMs: Int) {
        cancelBufferingStallWatchdog()
        cancelSeekBufferingGrace()
        val c = activePlayer()
        val shouldPreservePlayingDuringSeek =
            _playbackState.value.status == PlayerStatus.PLAYING ||
                (c != null && c.playWhenReady && c.playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE)
        if (shouldPreservePlayingDuringSeek) {
            armSeekBufferingGrace()
        }
        c?.seekTo(positionMs.toLong())
        _playbackState.update { it.copy(currentPositionMs = positionMs) }
        persistCurrentState()
    }

    private fun isWithinSeekBufferingGrace(): Boolean =
        seekGraceUntilMs > 0L && android.os.SystemClock.elapsedRealtime() < seekGraceUntilMs

    private fun armSeekBufferingGrace() {
        seekGraceUntilMs = android.os.SystemClock.elapsedRealtime() + SEEK_BUFFERING_GRACE_MS
        seekBufferingGraceJob?.cancel()
        seekBufferingGraceJob = scope.launch {
            delay(SEEK_BUFFERING_GRACE_MS)
            seekGraceUntilMs = 0L
            val c = activePlayer() ?: return@launch
            if (c.playbackState == Player.STATE_BUFFERING && c.playWhenReady) {
                _playbackState.update { current ->
                    if (current.status == PlayerStatus.PLAYING) {
                        current.copy(status = PlayerStatus.BUFFERING)
                    } else {
                        current
                    }
                }
                stopProgressTicker()
                scheduleBufferingStallWatchdog()
            }
        }
    }

    private fun cancelSeekBufferingGrace() {
        seekGraceUntilMs = 0L
        seekBufferingGraceJob?.cancel()
        seekBufferingGraceJob = null
    }

    /**
     * 保持当前播放进度重新解析当前在线曲目直链，用于音质切换后热重载
     */
    fun reloadCurrentTrackWithQuality() {
        val state = _playbackState.value
        val current = state.currentTrack ?: return
        val pos = state.currentPositionMs
        val isLocal = current.playableUrl?.let {
            it.startsWith("content://") || it.startsWith("file://") || (it.startsWith("/") && !it.startsWith("http"))
        } ?: false

        if (isLocal) return

        playJob?.cancel()
        val requestId = nextPlayRequestId()
        playJob = scope.launch {
            _playbackState.update { it.copy(status = PlayerStatus.BUFFERING) }
            val prepared = withContext(ioDispatcher) {
                trackPlaybackPreparer(current.copy(playableUrl = null))
            }
            if (isStaleRequest(requestId)) return@launch

            prepared.fold(
                onSuccess = { newTrack ->
                    val url = newTrack.playableUrl
                    if (!url.isNullOrBlank()) {
                        val item = buildMediaItem(newTrack, url)
                        val c = activePlayer()
                        if (c != null) {
                            if (pos > 0) {
                                c.setMediaItem(item, pos.toLong())
                            } else {
                                c.setMediaItem(item)
                            }
                            c.prepare()
                            c.play()
                        } else {
                            pendingPlayItem = item to pos
                            reconnectRequested = true
                            connect()
                        }
                        _playbackState.update {
                            val idx = it.currentQueueIndex
                            val updatedQueue = if (idx in it.queueTracks.indices) {
                                it.queueTracks.toMutableList().apply { this[idx] = newTrack }
                            } else {
                                it.queueTracks
                            }
                            it.copy(
                                currentTrack = newTrack,
                                queueTracks = updatedQueue,
                                status = PlayerStatus.BUFFERING
                            )
                        }
                    }
                },
                onFailure = { err ->
                    _playbackState.update {
                        it.copy(status = PlayerStatus.ERROR, errorMessage = err.toUserFriendlyMessage("切换音质"))
                    }
                }
            )
        }
    }

    fun release() {
        val prevTrack = _playbackState.value.currentTrack
        val prevPos = _playbackState.value.currentPositionMs
        scrobbleTracker.flushAndCheckScrobble(prevTrack, prevPos)

        persistCurrentState()
        stopProgressTicker()
        cancelSeekBufferingGrace()
        cancelBufferingStallWatchdog()
        networkRecoveryJob?.cancel()
        networkRecoveryJob = null
        pendingNetworkRecovery = false
        playJob?.cancel()
        playJob = null
        invalidatePrefetch()
        reconnectRequested = false
        reconnectJob?.cancel()
        reconnectJob = null
        connectionFuture?.let { MediaController.releaseFuture(it) }
        connectionFuture = null
        isConnecting = false
        controller?.let { detachController(it) }
        pendingPlayItem = null
        scope.cancel()
    }

    private fun buildMediaItem(track: Track, url: String): MediaItem {
        val artistName = track.artists.joinToString(" / ") { it.name }.ifBlank { "未知歌手" }
        val albumName = track.album.title.ifBlank { track.title }
        val coverUri = track.coverUrl?.toUri()
        val mediaUri = if (url.startsWith("/") && !url.startsWith("http")) {
            android.net.Uri.fromFile(java.io.File(url))
        } else {
            url.toUri()
        }

        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(mediaUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setDisplayTitle(track.title)
                    .setArtist(artistName)
                    .setSubtitle(artistName)
                    .setDescription(artistName)
                    .setAlbumTitle(albumName)
                    .setArtworkUri(coverUri)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .build()
            )
            .build()
    }

    private fun playQueueIndex(
        index: Int,
        initialSeekMs: Int = 0,
        resetRetryCount: Boolean = true,
        initialDelayMs: Long = 0L
    ) {
        val queue = _playbackState.value.queueTracks
        if (index !in queue.indices) {
            _playbackState.update {
                it.copy(status = PlayerStatus.ERROR, errorMessage = "播放序号无效")
            }
            return
        }

        val track = queue[index]
        plannedNextShuffleIndex = null
        invalidatePrefetch()
        stopProgressTicker()
        cancelSeekBufferingGrace()
        cancelBufferingStallWatchdog()
        playJob?.cancel()
        if (resetRetryCount) {
            streamUrlRetryCount = 0
        }
        pendingNetworkRecovery = false
        val requestId = nextPlayRequestId()

        val prevTrack = _playbackState.value.currentTrack
        val prevPos = _playbackState.value.currentPositionMs
        val isDifferentTrackId = prevTrack?.id != track.id
        if (prevTrack != null && isDifferentTrackId) {
            scrobbleTracker.flushAndCheckScrobble(prevTrack, prevPos)
        }

        // 首次切入或切换新曲目时重置打卡状态并上报 PLV 会话建立；同曲目失败重试时不重复上报
        if (resetRetryCount || isDifferentTrackId) {
            scrobbleTracker.onTrackStarted(track)
        }

        // 同步切到 BUFFERING 并重置目标曲目的进度与时长，避免上一首歌的进度/时长残留在新曲目上
        _playbackState.update {
            it.copy(
                status = PlayerStatus.BUFFERING,
                currentTrack = track,
                currentQueueIndex = index,
                currentPositionMs = initialSeekMs,
                durationMs = if (isDifferentTrackId || it.durationMs <= 0) {
                    track.durationMs?.toInt()?.coerceAtLeast(0) ?: 0
                } else {
                    it.durationMs
                },
                errorMessage = null
            )
        }

        val directUrl = track.playableUrl?.takeIf {
            it.isNotBlank() && track.isPlayable && !trackPlaybackPreparer.isStreamUrlExpired(it)
        }
        val needsEnrichment = directUrl != null &&
            track.audioBitrateKbps == null &&
            track.audioSourceLabel == null
        val hasImmediatePlayableUrl = directUrl != null && !needsEnrichment

        // 需要异步解析新直链时仅暂停当前曲目，不调用 stop()/clearMediaItems()，以免清空时间线或退出前台服务
        val isDifferentTrack = prevTrack != null &&
            (prevTrack.id != track.id || prevTrack.playableUrl != track.playableUrl)
        if (isDifferentTrack) {
            pendingPlayItem = null
            activePlayer()?.let { player ->
                // MusicService 直连通道可能已先收到 STATE_ENDED，而 MediaController IPC 快照仍停留在 STATE_READY；
                // 优先采信 servicePlayer 的 STATE_ENDED，避免自动切歌时误发 pause() 将 playWhenReady 置为 false。
                val effectivePlayerState = if (servicePlayer?.playbackState == Player.STATE_ENDED) {
                    Player.STATE_ENDED
                } else {
                    player.playbackState
                }
                val action = resolveTrackSwitchPreparationAction(
                    isDifferentTrack = true,
                    hasImmediatePlayableUrl = hasImmediatePlayableUrl,
                    currentPlayerState = effectivePlayerState,
                    isPlayerPlaying = player.isPlaying,
                    isPlayerPlayWhenReady = player.playWhenReady
                )
                if (action == TrackSwitchPreparationAction.PAUSE_PREVIOUS) {
                    player.pause()
                }
            }
        }

        playJob = scope.launch {
            if (initialDelayMs > 0L) {
                delay(initialDelayMs)
                if (isStaleRequest(requestId)) {
                    return@launch
                }
            }

            // 命中未过期直链时直接起播；若缺少码率/音源信息则在后台补全后再播
            if (directUrl != null) {
                val enrichedTrack = if (needsEnrichment) {
                    val preparedTrack = withContext(ioDispatcher) {
                        runCatchingCancellable { trackPlaybackPreparer(track) }.getOrNull()?.getOrNull()
                    }
                    if (isStaleRequest(requestId)) {
                        return@launch
                    }
                    preparedTrack ?: track
                } else {
                    track
                }
                val resolvedUrl = enrichedTrack.playableUrl?.takeIf { it.isNotBlank() } ?: directUrl
                val item = buildMediaItem(enrichedTrack, resolvedUrl)

                _playbackState.update { current ->
                    val updatedQueue = current.queueTracks.toMutableList()
                    if (index in updatedQueue.indices) {
                        updatedQueue[index] = enrichedTrack
                    }
                    current.copy(
                        currentTrack = enrichedTrack,
                        queueTracks = updatedQueue,
                        status = PlayerStatus.BUFFERING
                    )
                }

                playOrEnqueueMediaItem(item, initialSeekMs)

                persistCurrentState()
                prefetchNeighbors(index)
                return@launch
            }

            // 未命中可用直链时，通过 TrackPlaybackPreparer 解析播放地址
            val prepared = withContext(ioDispatcher) { trackPlaybackPreparer(track) }
            if (isStaleRequest(requestId)) {
                return@launch
            }

            prepared
                .onSuccess { t ->
                    if (isStaleRequest(requestId)) {
                        return@onSuccess
                    }

                    val url = t.playableUrl
                    if (url.isNullOrBlank() || !t.isPlayable) {
                        pendingNetworkRecovery = false
                        _playbackState.update {
                            it.copy(status = PlayerStatus.ERROR, errorMessage = "该歌曲暂无法播放")
                        }
                        return@onSuccess
                    }

                    val item = buildMediaItem(t, url)

                    _playbackState.update { current ->
                        val updatedQueue = current.queueTracks.toMutableList()
                        if (index in updatedQueue.indices) {
                            updatedQueue[index] = t
                        }
                        current.copy(
                            currentTrack = t,
                            queueTracks = updatedQueue,
                            status = PlayerStatus.BUFFERING
                        )
                    }

                    playOrEnqueueMediaItem(item, initialSeekMs)

                    persistCurrentState()

                    // 在后台预加载相邻曲目的播放直链
                    prefetchNeighbors(index)
                }
                .onFailure { e ->
                    if (isStaleRequest(requestId)) {
                        return@onFailure
                    }
                    val isRemote = !isLocalPlayableUrl(track.playableUrl)
                    val recoverable = isRemote &&
                        isRecoverablePreparationError(e, isOnline = networkMonitor.checkOnlineStatus())
                    // 后台切歌解析直链遭遇瞬态网络超时/断连时，主动驱逐失效连接池并按退避策略自动重试，
                    // 避免单次半开 socket 超时即直接中断播放并进入 ERROR 态。
                    if (recoverable && streamUrlRetryCount < MAX_STREAM_RETRY_COUNT) {
                        val attempt = ++streamUrlRetryCount
                        connectionPoolRegistry.evictAll()
                        trackPlaybackPreparer.invalidateTrackUrl(track.id)
                        playQueueIndex(
                            index = index,
                            initialSeekMs = initialSeekMs,
                            resetRetryCount = false,
                            initialDelayMs = resolveStreamRetryDelayMs(attempt)
                        )
                        return@onFailure
                    }
                    stopProgressTicker()
                    cancelBufferingStallWatchdog()
                    pendingNetworkRecovery = recoverable
                    _playbackState.update {
                        it.copy(status = PlayerStatus.ERROR, errorMessage = e.toUserFriendlyMessage("播放歌曲"))
                    }
                    persistCurrentState()
                }
        }
    }

    private fun playOrEnqueueMediaItem(item: MediaItem, initialSeekMs: Int) {
        val player = activePlayer()
        if (player != null) {
            pendingPlayItem = null
            if (initialSeekMs > 0) {
                player.setMediaItem(item, initialSeekMs.toLong())
            } else {
                player.setMediaItem(item)
            }
            player.prepare()
            player.play()
            if (controller?.isConnected != true) {
                connect()
            }
        } else {
            pendingPlayItem = item to initialSeekMs
            connect()
        }
    }

    /**
     * 播放源出现可恢复网络/HTTP 错误时，清除失效直链并重新解析播放地址，从当前进度续播
     * （受 streamUrlRetryCount 重试上限约束，防止死循环）
     */
    private fun retryPlaybackWithFreshUrl(delayMs: Long = 0L) {
        val state = _playbackState.value
        val index = state.currentQueueIndex
        if (index !in state.queueTracks.indices) return

        val refreshedQueue = state.queueTracks.toMutableList()
        refreshedQueue[index] = refreshedQueue[index].withoutExpiredRemoteUrl()
        _playbackState.update { it.copy(queueTracks = refreshedQueue) }

        playQueueIndex(
            index = index,
            initialSeekMs = state.currentPositionMs,
            resetRetryCount = false,
            initialDelayMs = delayMs
        )
    }

    /**
     * 网络切换或重连防抖处理：
     * 1. 清空旧网络缓存直链及队列中相邻曲目的旧网络预拉链接
     * 2. 若当前正在播放，按新网络质量重新预热相邻曲目
     * 3. 若因网络错误停在 ERROR 或切网后长时间卡在 BUFFERING，自动重解析直链从原进度续播
     */
    private fun scheduleNetworkRecoveryCheck() {
        networkRecoveryJob?.cancel()
        networkRecoveryJob = scope.launch {
            delay(NETWORK_CHANGE_DEBOUNCE_MS)
            handleNetworkChanged()
        }
    }

    private suspend fun handleNetworkChanged() {
        val isOnline = networkMonitor.checkOnlineStatus()
        if (!isOnline) return

        trackPlaybackPreparer.invalidateAllTrackUrls()

        var queueUpdated = false
        var currentIndex = -1
        var currentStatus = PlayerStatus.IDLE
        _playbackState.update { state ->
            val stripped = stripRemoteUrlsExceptCurrent(state.queueTracks, state.currentQueueIndex)
            currentIndex = state.currentQueueIndex
            currentStatus = state.status
            if (stripped != state.queueTracks) {
                queueUpdated = true
                state.copy(queueTracks = stripped)
            } else {
                state
            }
        }
        if (queueUpdated) {
            persistCurrentState()
        }
        if (currentStatus == PlayerStatus.PLAYING && currentIndex >= 0) {
            prefetchNeighbors(currentIndex)
        }

        val snapshot = _playbackState.value
        val playerPlayWhenReady = activePlayer()?.playWhenReady == true
        if (!shouldAttemptNetworkRecovery(
                status = snapshot.status,
                currentTrack = snapshot.currentTrack,
                pendingNetworkRecovery = pendingNetworkRecovery,
                isOnline = isOnline,
                isPlayerPlayWhenReady = playerPlayWhenReady
            )
        ) {
            return
        }

        val targetTrack = snapshot.currentTrack ?: return
        if (snapshot.status == PlayerStatus.ERROR && pendingNetworkRecovery) {
            pendingNetworkRecovery = false
            streamUrlRetryCount = 0
            connectionPoolRegistry.evictAll()
            trackPlaybackPreparer.invalidateTrackUrl(targetTrack.id)
            retryPlaybackWithFreshUrl(delayMs = 0L)
            return
        }

        if (snapshot.status == PlayerStatus.BUFFERING && playJob?.isActive != true && playerPlayWhenReady) {
            val requestIdSnapshot = latestPlayRequestId
            val trackIdSnapshot = targetTrack.id
            val positionSnapshot = snapshot.currentPositionMs
            delay(NETWORK_BUFFERING_GRACE_MS)
            val afterGrace = _playbackState.value
            val stillPlayWhenReady = activePlayer()?.playWhenReady == true
            if (afterGrace.status == PlayerStatus.BUFFERING &&
                afterGrace.currentTrack?.id == trackIdSnapshot &&
                latestPlayRequestId == requestIdSnapshot &&
                afterGrace.currentPositionMs == positionSnapshot &&
                stillPlayWhenReady &&
                networkMonitor.checkOnlineStatus()
            ) {
                streamUrlRetryCount = 0
                connectionPoolRegistry.evictAll()
                trackPlaybackPreparer.invalidateTrackUrl(trackIdSnapshot)
                retryPlaybackWithFreshUrl(delayMs = 0L)
            }
        }
    }

    /**
     * 缓冲卡死看门狗：在线曲目维持 playWhenReady 且停留在 STATE_BUFFERING 超过阈值且进度未前进时，
     * 主动失效旧直链并以退避计数内重试拉流，避免半开 socket 永久卡死在缓冲态。
     */
    private fun scheduleBufferingStallWatchdog() {
        cancelBufferingStallWatchdog()
        val state = _playbackState.value
        val track = state.currentTrack ?: return
        if (isLocalPlayableUrl(track.playableUrl)) return
        if (playJob?.isActive == true || activePlayer()?.playWhenReady != true) return

        val trackIdSnapshot = track.id
        val requestIdSnapshot = latestPlayRequestId
        val positionSnapshot = state.currentPositionMs

        bufferingStallJob = scope.launch {
            delay(BUFFERING_STALL_RECOVERY_MS)
            val latest = _playbackState.value
            val player = activePlayer()
            if (latest.status == PlayerStatus.BUFFERING &&
                latest.currentTrack?.id == trackIdSnapshot &&
                latestPlayRequestId == requestIdSnapshot &&
                latest.currentPositionMs == positionSnapshot &&
                player?.playWhenReady == true &&
                playJob?.isActive != true &&
                networkMonitor.checkOnlineStatus() &&
                streamUrlRetryCount < MAX_STREAM_RETRY_COUNT
            ) {
                streamUrlRetryCount++
                connectionPoolRegistry.evictAll()
                trackPlaybackPreparer.invalidateTrackUrl(trackIdSnapshot)
                retryPlaybackWithFreshUrl(delayMs = 0L)
            }
        }
    }

    private fun cancelBufferingStallWatchdog() {
        bufferingStallJob?.cancel()
        bufferingStallJob = null
    }

    private fun persistCurrentState() {
        val state = _playbackState.value
        if (state.queueTracks.isNotEmpty() && state.currentQueueIndex in state.queueTracks.indices) {
            val snapshot = SavedPlaybackState(
                // 剥离短时效在线签名直链后再落盘，避免冷启动恢复出过期 URL
                queueTracks = state.queueTracks.map { it.withoutExpiredRemoteUrl() },
                currentQueueIndex = state.currentQueueIndex,
                currentPositionMs = state.currentPositionMs,
                durationMs = state.durationMs,
                playbackMode = state.playbackMode
            )
            scope.launch(ioDispatcher) {
                playbackCacheManager.savePlaybackState(snapshot)
            }
        }
    }

    private fun playNextInternal(isAutoAdvance: Boolean = false): Boolean {
        val state = _playbackState.value
        val queue = state.queueTracks
        if (queue.isEmpty()) {
            _playbackState.update {
                it.copy(status = PlayerStatus.ENDED, errorMessage = null)
            }
            return false
        }

        // 记录当前曲目到历史足迹栈，供上一首逐一回溯（单曲循环自动重播时避免重复写入）
        val isAutoRepeating = isAutoAdvance && state.playbackMode == PlaybackMode.REPEAT_ONE
        if (!isAutoRepeating && state.currentQueueIndex in queue.indices) {
            playbackHistory.addLast(state.currentQueueIndex)
            // 历史播放足迹栈最大保留条数
            if (playbackHistory.size > 50) {
                playbackHistory.removeFirst()
            }
        }

        // 随机播放去重窗口：优先消费已预热的随机下一首，缺失时再按最近 8 首去重抽取
        val recentHistory = playbackHistory.takeLast(queue.size.coerceAtMost(8)).toSet()
        val plannedNext = plannedNextShuffleIndex
        plannedNextShuffleIndex = null
        val nextIndex = resolveNextQueueIndexWithPlan(
            queueSize = queue.size,
            currentIndex = state.currentQueueIndex,
            playbackMode = state.playbackMode,
            isAutoAdvance = isAutoAdvance,
            plannedShuffleIndex = plannedNext,
            recentHistory = recentHistory
        ) ?: return false

        playQueueIndex(nextIndex, initialSeekMs = 0)
        return true
    }

    private fun nextPlayRequestId(): Long {
        latestPlayRequestId += 1L
        return latestPlayRequestId
    }

    private fun isStaleRequest(requestId: Long): Boolean = requestId != latestPlayRequestId

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val c = activePlayer() ?: break
                val snapshot = _playbackState.value
                if (snapshot.status != PlayerStatus.PLAYING) {
                    break
                }
                val activeMediaId = c.currentMediaItem?.mediaId
                if (shouldSyncPlayerProgress(snapshot.status, activeMediaId, snapshot.currentTrack?.id)) {
                    val pos = c.currentPosition.toInt().coerceAtLeast(0)
                    val dur = c.duration.takeIf { d -> d > 0 }?.toInt() ?: 0
                    _playbackState.update { current ->
                        if (shouldSyncPlayerProgress(current.status, activeMediaId, current.currentTrack?.id)) {
                            current.copy(
                                currentPositionMs = pos,
                                durationMs = if (dur > 0) dur else current.durationMs
                            )
                        } else {
                            current
                        }
                    }

                    // 有效收听里程碑阈值（ms）：累计播放满 30s 立即触发一次 PLD 打卡上报
                    scrobbleTracker.onProgressTick(_playbackState.value.currentTrack)

                    // 本地进度持久化节流间隔（ms，越小落盘越频繁）
                    val now = System.currentTimeMillis()
                    if (now - lastPersistTimeMs > 3000L) {
                        lastPersistTimeMs = now
                        persistCurrentState()
                    }
                }

                // 播放进度轮询间隔（ms，越小进度条刷新越细但主线程调度更频繁）
                delay(500L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun prefetchNeighbors(currentIndex: Int) {
        val state = _playbackState.value
        val queue = state.queueTracks
        plannedNextShuffleIndex = if (state.playbackMode == PlaybackMode.SHUFFLE && queue.size > 1 && currentIndex in queue.indices) {
            val recentHistory = (playbackHistory.takeLast(queue.size.coerceAtMost(8)) + currentIndex).toSet()
            resolveNextQueueIndex(
                queueSize = queue.size,
                currentIndex = currentIndex,
                playbackMode = PlaybackMode.SHUFFLE,
                isAutoAdvance = true,
                recentHistory = recentHistory
            )
        } else {
            null
        }
        prefetchCoordinator.prefetchNeighbors(currentIndex)
    }

    private fun invalidatePrefetch() {
        prefetchCoordinator.invalidate()
    }

    internal enum class TrackSwitchPreparationAction {
        NONE,
        PAUSE_PREVIOUS
    }

    companion object {
        const val QUEUE_SOURCE_PRIVATE_DJ = "PRIVATE_DJ"
        private const val SERVICE_RECONNECT_DELAY_MS = 500L // 服务断连后延迟重连间隔（ms，防止高频重复拉起服务）
        internal const val MAX_STREAM_RETRY_COUNT = 3
        private const val NETWORK_CHANGE_DEBOUNCE_MS = 600L
        private const val NETWORK_BUFFERING_GRACE_MS = 1_500L
        private const val BUFFERING_STALL_RECOVERY_MS = 8_000L

        internal fun isLocalPlayableUrl(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            return url.startsWith("content:") ||
                url.startsWith("file:") ||
                (url.startsWith("/") && !url.startsWith("http"))
        }

        internal fun isRecoverablePlaybackError(errorCode: Int): Boolean =
            errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED

        internal fun isRecoverablePreparationError(error: Throwable, isOnline: Boolean): Boolean {
            if (error is ApiHttpException && error.httpStatusCode in 400..499) {
                return false
            }
            val hasIoCause = generateSequence(error) { it.cause }.any { it is IOException }
            return hasIoCause || !isOnline
        }

        internal fun shouldSyncPlayerProgress(
            status: PlayerStatus,
            activeMediaId: String?,
            currentTrackId: Long?
        ): Boolean = status == PlayerStatus.PLAYING && shouldReusePlayerMediaItem(activeMediaId, currentTrackId)

        internal fun resolveNextQueueIndexWithPlan(
            queueSize: Int,
            currentIndex: Int,
            playbackMode: PlaybackMode,
            isAutoAdvance: Boolean,
            plannedShuffleIndex: Int?,
            recentHistory: Set<Int> = emptySet(),
            randomPicker: (List<Int>) -> Int = { candidates -> candidates.random() }
        ): Int? {
            if (queueSize <= 0) return null
            if (playbackMode == PlaybackMode.SHUFFLE &&
                plannedShuffleIndex != null &&
                plannedShuffleIndex in 0 until queueSize &&
                (queueSize <= 1 || plannedShuffleIndex != currentIndex)
            ) {
                return plannedShuffleIndex
            }
            return resolveNextQueueIndex(
                queueSize = queueSize,
                currentIndex = currentIndex,
                playbackMode = playbackMode,
                isAutoAdvance = isAutoAdvance,
                recentHistory = recentHistory,
                randomPicker = randomPicker
            )
        }

        internal fun resolveStreamRetryDelayMs(attempt: Int): Long =
            if (attempt <= 1) 1_000L else 2_500L

        /** 清理队列中除当前正在播放曲目之外的旧网络直链，防止切网后切歌复用失效 CDN URL。 */
        internal fun stripRemoteUrlsExceptCurrent(queue: List<Track>, currentIndex: Int): List<Track> {
            if (queue.isEmpty()) return queue
            return queue.mapIndexed { idx, track ->
                if (idx == currentIndex) track else track.withoutExpiredRemoteUrl()
            }
        }

        internal fun shouldAttemptNetworkRecovery(
            status: PlayerStatus,
            currentTrack: Track?,
            pendingNetworkRecovery: Boolean,
            isOnline: Boolean,
            isPlayerPlayWhenReady: Boolean
        ): Boolean {
            if (!isOnline || currentTrack == null || isLocalPlayableUrl(currentTrack.playableUrl)) {
                return false
            }
            if (status == PlayerStatus.ERROR && pendingNetworkRecovery) {
                return true
            }
            return status == PlayerStatus.BUFFERING && isPlayerPlayWhenReady
        }

        /** 根据播放模式计算下一首队列索引；[isAutoAdvance] 为 true 时单曲循环维持当前曲目。 */
        internal fun resolveNextQueueIndex(
            queueSize: Int,
            currentIndex: Int,
            playbackMode: PlaybackMode,
            isAutoAdvance: Boolean,
            recentHistory: Set<Int> = emptySet(),
            randomPicker: (List<Int>) -> Int = { candidates -> candidates.random() }
        ): Int? {
            if (queueSize <= 0) return null
            return when (playbackMode) {
                PlaybackMode.REPEAT_ONE -> {
                    if (isAutoAdvance && currentIndex in 0 until queueSize) {
                        currentIndex
                    } else {
                        (currentIndex + 1) % queueSize
                    }
                }
                PlaybackMode.SHUFFLE -> {
                    if (queueSize > 1) {
                        val candidates = (0 until queueSize).filter { it != currentIndex }
                        val unplayedCandidates = candidates.filter { it !in recentHistory }
                        if (unplayedCandidates.isNotEmpty()) {
                            randomPicker(unplayedCandidates)
                        } else {
                            randomPicker(candidates)
                        }
                    } else {
                        0
                    }
                }
                PlaybackMode.SEQUENTIAL -> (currentIndex + 1) % queueSize
            }
        }

        fun playlistQueueSource(playlistId: Long): String = "PLAYLIST:$playlistId"

        internal fun mapMimeTypeToAudioFormat(
            sampleMimeType: String?,
            containerMimeType: String? = null,
            codecs: String? = null
        ): String? {
            val sample = sampleMimeType?.trim()?.lowercase()
            val container = containerMimeType?.trim()?.lowercase()
            val codec = codecs?.trim()?.lowercase()
            return when (sample) {
                MimeTypes.AUDIO_FLAC -> "FLAC"
                MimeTypes.AUDIO_MPEG -> "MP3"
                MimeTypes.AUDIO_AAC -> if (container == MimeTypes.AUDIO_MP4) "M4A" else "AAC"
                MimeTypes.AUDIO_ALAC -> "ALAC"
                MimeTypes.AUDIO_OPUS -> "OPUS"
                MimeTypes.AUDIO_VORBIS -> "OGG"
                MimeTypes.AUDIO_WAV, MimeTypes.AUDIO_RAW -> "WAV"
                MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 (Atmos)"
                MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
                MimeTypes.AUDIO_AC3 -> "AC-3"
                MimeTypes.AUDIO_AC4 -> "AC-4"
                else -> when {
                    codec?.startsWith("flac") == true || container == MimeTypes.AUDIO_FLAC -> "FLAC"
                    codec?.startsWith("mp4a") == true || container == MimeTypes.AUDIO_MP4 -> "M4A"
                    container == MimeTypes.AUDIO_MPEG -> "MP3"
                    container == MimeTypes.AUDIO_OGG -> "OGG"
                    container == MimeTypes.AUDIO_WAV -> "WAV"
                    else -> null
                }
            }
        }

        /** 判定切歌准备阶段是否需要先暂停上一首（仅在需要异步拉取新直链且当前仍在播放时暂停） */
        internal fun resolveTrackSwitchPreparationAction(
            isDifferentTrack: Boolean,
            hasImmediatePlayableUrl: Boolean,
            currentPlayerState: Int,
            isPlayerPlaying: Boolean,
            isPlayerPlayWhenReady: Boolean
        ): TrackSwitchPreparationAction {
            if (!isDifferentTrack || hasImmediatePlayableUrl) {
                return TrackSwitchPreparationAction.NONE
            }
            if (currentPlayerState == Player.STATE_ENDED || currentPlayerState == Player.STATE_IDLE) {
                return TrackSwitchPreparationAction.NONE
            }
            return if (isPlayerPlaying || isPlayerPlayWhenReady) {
                TrackSwitchPreparationAction.PAUSE_PREVIOUS
            } else {
                TrackSwitchPreparationAction.NONE
            }
        }

        internal const val SEEK_BUFFERING_GRACE_MS = 450L

        /**
         * 将 Media3 `playbackState` 映射为业务 [PlayerStatus]：
         * - 播放中拖动/跳转进度的短缓冲窗口（[withinSeekGrace]）保持 [PlayerStatus.PLAYING]，避免播放键与封面抖动；
         * - `STATE_READY` 下若 `playWhenReady` 且无音频焦点压制，即使 `isPlaying` 尚未同步置位也保持 [PlayerStatus.PLAYING]。
         */
        internal fun resolveMappedStatusForPlaybackState(
            playbackState: Int,
            isPlaying: Boolean,
            playWhenReady: Boolean,
            playbackSuppressionReason: Int,
            currentStatus: PlayerStatus,
            withinSeekGrace: Boolean
        ): PlayerStatus = when (playbackState) {
            Player.STATE_IDLE -> PlayerStatus.IDLE
            Player.STATE_BUFFERING -> if (withinSeekGrace && playWhenReady && currentStatus == PlayerStatus.PLAYING) {
                PlayerStatus.PLAYING
            } else {
                PlayerStatus.BUFFERING
            }
            Player.STATE_READY -> if (isPlaying || (playWhenReady && playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_NONE)) {
                PlayerStatus.PLAYING
            } else {
                PlayerStatus.PAUSED
            }
            Player.STATE_ENDED -> PlayerStatus.ENDED
            else -> PlayerStatus.ERROR
        }

        /**
         * Media3 在 Seek 或短暂缓冲时会先回调 `onIsPlayingChanged(false)` 而 `playWhenReady` 仍为 `true`。
         * 此时并非用户主动暂停，应保留当前状态避免瞬闪 `PAUSED`。
         */
        internal fun shouldKeepStatusOnIsPlayingFalse(
            currentStatus: PlayerStatus,
            playbackState: Int,
            playWhenReady: Boolean,
            playbackSuppressionReason: Int,
            withinSeekGrace: Boolean
        ): Boolean {
            if (currentStatus == PlayerStatus.BUFFERING || currentStatus == PlayerStatus.ERROR) {
                return true
            }
            if (!playWhenReady || playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE) {
                return false
            }
            return playbackState == Player.STATE_BUFFERING ||
                (withinSeekGrace && playbackState == Player.STATE_READY)
        }

        /** 过滤切歌或缓冲期间来自旧媒体项或瞬态 IDLE 的陈旧状态回调 */
        internal fun shouldIgnoreStalePlayerStateEvent(
            playbackState: Int,
            currentStatus: PlayerStatus,
            activeMediaId: String?,
            currentTrackId: Long?
        ): Boolean {
            if (playbackState == Player.STATE_IDLE &&
                (currentStatus == PlayerStatus.BUFFERING || currentStatus == PlayerStatus.ERROR)
            ) {
                return true
            }
            if ((currentStatus == PlayerStatus.BUFFERING || currentStatus == PlayerStatus.ERROR) &&
                playbackState != Player.STATE_ENDED &&
                !shouldReusePlayerMediaItem(activeMediaId, currentTrackId)
            ) {
                return true
            }
            return false
        }

        internal fun shouldReusePlayerMediaItem(activeMediaId: String?, currentTrackId: Long?): Boolean {
            if (activeMediaId.isNullOrBlank() || currentTrackId == null) return false
            return activeMediaId == currentTrackId.toString()
        }

        /** 将完整歌单合入当前队列：保持顺序子序列时替换为完整列表，否则保留当前序并在末尾追加缺失曲目 */
        internal fun mergeUpgradedQueue(
            currentQueue: List<Track>,
            currentIndex: Int,
            fullTracks: List<Track>
        ): Pair<List<Track>, Int>? {
            val currentTrack = currentQueue.getOrNull(currentIndex) ?: return null
            val distinctFull = fullTracks.distinctBy { it.id }
            val fullIndexById = HashMap<Long, Int>(distinctFull.size)
            distinctFull.forEachIndexed { index, track ->
                fullIndexById[track.id] = index
            }
            val currentInFullIndex = fullIndexById[currentTrack.id] ?: return null

            val currentIdSet = currentQueue.map { it.id }.toHashSet()
            val missingTracks = distinctFull.filter { it.id !in currentIdSet }
            if (missingTracks.isEmpty() && currentQueue.size == distinctFull.size) {
                return null
            }

            val mappedIndices = currentQueue.mapNotNull { fullIndexById[it.id] }
            val isSequentialOrder = mappedIndices.size == currentQueue.size &&
                mappedIndices.zipWithNext().all { (a, b) -> a < b }

            return if (isSequentialOrder) {
                distinctFull to currentInFullIndex
            } else {
                (currentQueue + missingTracks.shuffled()) to currentIndex
            }
        }

        internal data class SingleTrackPlayResolution(
            val updatedQueue: List<Track>,
            val targetIndex: Int,
            val insertedAtIndex: Int?,
            val isAlreadyCurrent: Boolean
        )

        /**
         * 计算“仅插入当前歌曲并播放”模式下的目标队列与目标播放索引：
         * - 队列为空时以单曲初始化；
         * - 目标曲目已在当前队列中时，保留原队列顺序并直接跳转至其所在位置（避免重复与打乱原序）；
         * - 目标曲目不在队列中时，紧随当前播放曲目后方插入并立即播放。
         */
        internal fun resolveSingleTrackInsertAndPlay(
            currentQueue: List<Track>,
            currentIndex: Int,
            track: Track
        ): SingleTrackPlayResolution {
            if (currentQueue.isEmpty()) {
                return SingleTrackPlayResolution(
                    updatedQueue = listOf(track),
                    targetIndex = 0,
                    insertedAtIndex = 0,
                    isAlreadyCurrent = false
                )
            }

            val existingIndex = currentQueue.indexOfFirst { it.id == track.id }
            if (existingIndex != -1) {
                return SingleTrackPlayResolution(
                    updatedQueue = currentQueue,
                    targetIndex = existingIndex,
                    insertedAtIndex = null,
                    isAlreadyCurrent = existingIndex == currentIndex && currentIndex in currentQueue.indices
                )
            }

            val insertIndex = if (currentIndex in currentQueue.indices) currentIndex + 1 else currentQueue.size
            val updatedQueue = currentQueue.toMutableList().apply { add(insertIndex, track) }
            return SingleTrackPlayResolution(
                updatedQueue = updatedQueue,
                targetIndex = insertIndex,
                insertedAtIndex = insertIndex,
                isAlreadyCurrent = false
            )
        }

        /**
         * 单曲插入或跳转播放前维护历史足迹栈：
         * 若发生了插入，将所有 `>= insertedAtIndex` 的历史索引后移一位，并把跳转前曲目压入栈顶。
         */
        internal fun updateHistoryForSingleTrackJump(
            history: Collection<Int>,
            previousIndex: Int,
            previousQueueSize: Int,
            insertedAtIndex: Int?,
            maxHistorySize: Int = 50
        ): List<Int> {
            val result = ArrayList<Int>(history.size + 1)
            for (idx in history) {
                result.add(if (insertedAtIndex != null && idx >= insertedAtIndex) idx + 1 else idx)
            }
            if (previousIndex in 0 until previousQueueSize) {
                val adjustedPrevious = if (insertedAtIndex != null && previousIndex >= insertedAtIndex) {
                    previousIndex + 1
                } else {
                    previousIndex
                }
                result.add(adjustedPrevious)
            }
            return if (result.size > maxHistorySize) {
                result.takeLast(maxHistorySize)
            } else {
                result
            }
        }
    }
}
