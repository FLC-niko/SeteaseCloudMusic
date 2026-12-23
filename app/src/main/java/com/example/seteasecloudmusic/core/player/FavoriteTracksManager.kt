package com.example.seteasecloudmusic.core.player

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * 全局曲目“我喜欢的音乐”轻量持久化与状态同步管理器。
 * 确保播放器面板、歌单二级菜单与列表各处的喜欢状态保持实时一致，
 * 并对同曲目高频连点做防抖合并与版本号校验，避免并发竞态与云端频控导致状态错乱回滚。
 */
object FavoriteTracksManager {
    private const val PREFS_NAME = "favorite_tracks_prefs"
    private const val KEY_LIKED_IDS = "liked_track_ids"
    private const val DEFAULT_SYNC_DEBOUNCE_MS = 450L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _likedTrackIds = MutableStateFlow<Set<Long>>(emptySet())
    val likedTrackIds: StateFlow<Set<Long>> = _likedTrackIds.asStateFlow()

    private val syncLock = Any()
    private val pendingSyncJobs = mutableMapOf<Long, Job>()
    private val pendingSyncVersions = mutableMapOf<Long, Long>()
    private val baselineLikedBeforeBurst = mutableMapOf<Long, Boolean>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var hasAuthoritativeWrite = false

    @Volatile
    private var likeApiHandler: (suspend (trackId: Long, like: Boolean) -> Result<Boolean>)? = null

    @Volatile
    internal var syncDebounceMs: Long = DEFAULT_SYNC_DEBOUNCE_MS

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        // 切至 IO 线程异步加载本地红心集合，避免冷启动首帧阻塞主线程
        scope.launch {
            val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getStringSet(KEY_LIKED_IDS, emptySet()) ?: emptySet()
            val loadedIds = saved.mapNotNull { it.toLongOrNull() }.toSet()
            if (loadedIds.isNotEmpty() && !hasAuthoritativeWrite) {
                _likedTrackIds.update { current -> current + loadedIds }
            }
        }
    }

    /**
     * 注册云端喜欢/取消喜欢 API 处理器
     */
    fun setLikeApiHandler(handler: (suspend (trackId: Long, like: Boolean) -> Result<Boolean>)?) {
        likeApiHandler = handler
    }

    fun isLiked(trackId: Long): Boolean {
        return _likedTrackIds.value.contains(trackId)
    }

    /**
     * 批量同步已喜欢的音乐 ID 列表（例如从网络接口 /likelist 或“我喜欢的音乐”歌单加载）
     * @param ids 歌曲 ID 列表
     * @param replace true: 完全覆盖本地集合（保留正在防抖/同步中的曲目最新本地状态）；false: 增量并入本地集合
     */
    fun syncLikedTrackIds(ids: Collection<Long>, replace: Boolean = false) {
        if (ids.isEmpty() && !replace) return
        val updated = synchronized(syncLock) {
            if (replace) {
                hasAuthoritativeWrite = true
            }
            val current = _likedTrackIds.value
            val base = if (replace) ids.toSet() else current + ids
            // 若某些曲目正处于待同步队列中，保留其本地最新状态，避免旧列表拉取覆盖用户刚刚的点击
            val merged = if (replace && baselineLikedBeforeBurst.isNotEmpty()) {
                val mutable = base.toMutableSet()
                baselineLikedBeforeBurst.keys.forEach { pendingId ->
                    if (pendingId in current) mutable.add(pendingId) else mutable.remove(pendingId)
                }
                mutable.toSet()
            } else {
                base
            }
            _likedTrackIds.value = merged
            merged
        }
        persist(updated)
    }

    fun setLiked(trackId: Long, liked: Boolean) {
        val changed = synchronized(syncLock) {
            hasAuthoritativeWrite = true
            pendingSyncJobs.remove(trackId)?.cancel()
            baselineLikedBeforeBurst.remove(trackId)
            pendingSyncVersions[trackId] = (pendingSyncVersions[trackId] ?: 0L) + 1L
            applyLocalLikedLocked(trackId, liked)
        }
        if (changed != null) {
            persist(changed)
        }
    }

    /**
     * 切换喜欢状态。
     * 本地立即乐观更新；同一曲目短时间连续点击自动防抖合并，仅在最终状态与云端基准不同时发送一次请求；
     * 过时请求结果被版本号忽略，仅当前最新请求失败时回滚到连点前的基准状态。
     */
    fun toggleLiked(trackId: Long): Boolean {
        val willBeLiked: Boolean
        val version: Long
        val shouldSyncCloud: Boolean
        val snapshotToPersist: Set<Long>

        synchronized(syncLock) {
            hasAuthoritativeWrite = true
            val current = _likedTrackIds.value
            val wasLiked = trackId in current
            willBeLiked = !wasLiked

            // 记录本轮连续操作前云端已知的基准状态
            if (trackId !in baselineLikedBeforeBurst) {
                baselineLikedBeforeBurst[trackId] = wasLiked
            }
            val baselineLiked = baselineLikedBeforeBurst[trackId] ?: wasLiked

            val updated = if (willBeLiked) current + trackId else current - trackId
            _likedTrackIds.value = updated
            snapshotToPersist = updated

            // 取消上一笔待发或进行中的同曲目同步，递增版本号防止旧响应回写
            pendingSyncJobs.remove(trackId)?.cancel()
            version = (pendingSyncVersions[trackId] ?: 0L) + 1L
            pendingSyncVersions[trackId] = version

            if (willBeLiked == baselineLiked) {
                // 连续点击后回到与云端一致的状态，无需再发起任何网络请求
                baselineLikedBeforeBurst.remove(trackId)
                shouldSyncCloud = false
            } else {
                shouldSyncCloud = likeApiHandler != null
            }
        }

        persist(snapshotToPersist)

        val handler = likeApiHandler
        if (shouldSyncCloud && handler != null) {
            val debounce = syncDebounceMs
            val job = scope.launch {
                if (debounce > 0L) {
                    delay(debounce)
                }
                val isStillLatestBeforeCall = synchronized(syncLock) {
                    pendingSyncVersions[trackId] == version
                }
                if (!isStillLatestBeforeCall) return@launch

                val result = runCatching { handler(trackId, willBeLiked) }
                    .getOrElse { Result.failure(it) }

                val rollbackSnapshot = synchronized(syncLock) {
                    if (pendingSyncVersions[trackId] != version) {
                        return@synchronized null
                    }
                    pendingSyncJobs.remove(trackId)
                    val baseline = baselineLikedBeforeBurst.remove(trackId) ?: !willBeLiked
                    if (result.isFailure) {
                        applyLocalLikedLocked(trackId, baseline)
                    } else {
                        null
                    }
                }
                if (rollbackSnapshot != null) {
                    persist(rollbackSnapshot)
                }
            }
            synchronized(syncLock) {
                if (pendingSyncVersions[trackId] == version) {
                    pendingSyncJobs[trackId] = job
                } else {
                    job.cancel()
                }
            }
        }
        return willBeLiked
    }

    private fun applyLocalLikedLocked(trackId: Long, liked: Boolean): Set<Long>? {
        val current = _likedTrackIds.value
        val updated = if (liked) current + trackId else current - trackId
        if (updated == current) return null
        _likedTrackIds.value = updated
        return updated
    }

    private fun persist(ids: Set<Long>) {
        val ctx = appContext ?: return
        val snapshot = ids.map { it.toString() }.toSet()
        scope.launch {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putStringSet(KEY_LIKED_IDS, snapshot).apply()
        }
    }

    internal fun resetForTest() {
        synchronized(syncLock) {
            pendingSyncJobs.values.forEach { it.cancel() }
            pendingSyncJobs.clear()
            pendingSyncVersions.clear()
            baselineLikedBeforeBurst.clear()
            _likedTrackIds.value = emptySet()
            hasAuthoritativeWrite = false
            likeApiHandler = null
            syncDebounceMs = DEFAULT_SYNC_DEBOUNCE_MS
        }
    }
}
