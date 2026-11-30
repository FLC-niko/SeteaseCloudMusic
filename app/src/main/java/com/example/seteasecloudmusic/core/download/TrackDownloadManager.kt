package com.example.seteasecloudmusic.core.download

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.seteasecloudmusic.core.local.LocalMusicRepository
import com.example.seteasecloudmusic.core.local.LocalTrackMatcher
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局歌曲下载调度器：负责单曲/批量入队、去重校验、暂停/重试/删除以及下载结果事件广播。
 */
@Singleton
class TrackDownloadManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val taskStore: DownloadTaskStore,
    private val playerSettingsManager: PlayerSettingsManager,
    private val localMusicRepository: LocalMusicRepository
) {
    val tasksFlow: StateFlow<List<DownloadTask>> = taskStore.tasksFlow
    val localTracksFlow: StateFlow<List<Track>> = localMusicRepository.localTracksFlow

    private val _eventsFlow = MutableSharedFlow<DownloadEvent>(extraBufferCapacity = 16)
    val eventsFlow: SharedFlow<DownloadEvent> = _eventsFlow.asSharedFlow()

    internal fun notifyEvent(event: DownloadEvent) {
        _eventsFlow.tryEmit(event)
    }

    fun isLocalTrack(track: Track): Boolean {
        if (track.id <= 0L) return true
        if (track.audioQualityLevel == "local") return true
        val url = track.playableUrl ?: return false
        return url.startsWith("content:") || url.startsWith("file:") || url.startsWith("/")
    }

    /** 检查音频路径或 MediaStore URI 是否真实存在于存储中（排除已删除或移入回收站的条目）。 */
    fun isUriAccessible(uriString: String?): Boolean {
        val raw = uriString?.trim()?.takeIf { it.isNotBlank() } ?: return false
        return when {
            raw.startsWith("/") -> File(raw).let { it.isFile && it.length() > 0L }
            raw.startsWith("file://") -> {
                val filePath = Uri.parse(raw).path
                !filePath.isNullOrBlank() && File(filePath).let { it.isFile && it.length() > 0L }
            }
            raw.startsWith("content://") -> isContentUriAccessible(Uri.parse(raw))
            else -> false
        }
    }

    @Suppress("DEPRECATION")
    private fun isContentUriAccessible(uri: Uri): Boolean {
        val projection = buildList {
            add(MediaStore.MediaColumns.DATA)
            add(MediaStore.MediaColumns.SIZE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.MediaColumns.IS_TRASHED)
            }
        }.toTypedArray()

        val queryOk = runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (!cursor.moveToFirst()) return@use false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val trashedCol = cursor.getColumnIndex(MediaStore.MediaColumns.IS_TRASHED)
                    if (trashedCol >= 0 && cursor.getInt(trashedCol) == 1) {
                        return@use false
                    }
                }
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                if (sizeCol >= 0 && !cursor.isNull(sizeCol) && cursor.getLong(sizeCol) <= 0L) {
                    return@use false
                }
                val dataCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                val dataPath = if (dataCol >= 0) cursor.getString(dataCol) else null
                if (!dataPath.isNullOrBlank()) {
                    val file = File(dataPath)
                    if (file.isFile) return@use file.length() > 0L
                    if (!file.exists() && file.parentFile?.canRead() == true) {
                        return@use false
                    }
                }
                true
            } ?: false
        }.getOrDefault(false)

        if (!queryOk) return false
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length != 0L
            } == true
        }.getOrDefault(false)
    }

    /** 在本地曲库中查找与 [track] 匹配且文件真实可访问的本地曲目，同时清理已失效的残留索引。 */
    fun findAccessibleLocalMatch(track: Track): Track? {
        return findAccessibleLocalMatch(
            track = track,
            localTracks = localMusicRepository.localTracksFlow.value,
            isUriAccessible = ::isUriAccessible,
            onStaleTrackFound = { staleId -> localMusicRepository.removeTracks(setOf(staleId)) }
        )
    }

    /** 清理文件已被外部删除且本地曲库中也无匹配文件的已完成下载记录。 */
    fun pruneDeletedCompletedTasks() {
        val completedTasks = taskStore.tasksFlow.value.filter { it.status == DownloadStatus.COMPLETED }
        for (task in completedTasks) {
            if (!isUriAccessible(task.mediaStoreUri) && findAccessibleLocalMatch(task.toMatchTrack()) == null) {
                taskStore.remove(task.trackId)
            }
        }
    }

    fun isDownloadedOnDisk(task: DownloadTask): Boolean {
        if (task.status != DownloadStatus.COMPLETED) return false
        return isUriAccessible(task.mediaStoreUri)
    }

    fun enqueue(
        track: Track,
        playlistName: String = DEFAULT_PLAYLIST_NAME
    ): DownloadEnqueueResult {
        if (isLocalTrack(track)) {
            return DownloadEnqueueResult.ALREADY_LOCAL
        }
        val existing = taskStore.getByTrackId(track.id)
        if (existing != null && existing.status in DownloadTaskStore.ACTIVE_STATES) {
            return DownloadEnqueueResult.ALREADY_IN_QUEUE
        }
        if (findAccessibleLocalMatch(track) != null) {
            return DownloadEnqueueResult.ALREADY_DOWNLOADED
        }

        val requestId = UUID.randomUUID()
        val task = buildTask(
            track = track,
            playlistName = playlistName,
            requestedQuality = playerSettingsManager.downloadAudioQuality.value.levelKey,
            requestId = requestId.toString(),
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        taskStore.upsertAll(listOf(task))
        enqueueWork(track.id, playlistName, task.downloadDirectory, requestId)
        return DownloadEnqueueResult.ENQUEUED
    }

    fun enqueueBatch(
        tracks: List<Track>,
        playlistName: String = DEFAULT_PLAYLIST_NAME
    ): DownloadBatchEnqueueResult {
        val uniqueTracks = tracks.distinctBy { it.id }
        var alreadyDownloaded = 0
        var alreadyInQueue = 0
        var localSkipped = 0
        val toEnqueue = mutableListOf<Pair<DownloadTask, UUID>>()
        val preferredQuality = playerSettingsManager.downloadAudioQuality.value.levelKey

        for (track in uniqueTracks) {
            if (isLocalTrack(track)) {
                localSkipped++
                continue
            }
            val existing = taskStore.getByTrackId(track.id)
            if (existing != null && existing.status in DownloadTaskStore.ACTIVE_STATES) {
                alreadyInQueue++
                continue
            }
            if (findAccessibleLocalMatch(track) != null) {
                alreadyDownloaded++
                continue
            }
            val requestId = UUID.randomUUID()
            val task = buildTask(
                track = track,
                playlistName = playlistName,
                requestedQuality = preferredQuality,
                requestId = requestId.toString(),
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            toEnqueue += task to requestId
        }

        if (toEnqueue.isNotEmpty()) {
            DownloadWorker.createNotificationChannel(context)
            taskStore.upsertAll(toEnqueue.map { it.first })
            toEnqueue.forEach { (task, requestId) ->
                enqueueWork(task.trackId, playlistName, task.downloadDirectory, requestId)
            }
        }

        return DownloadBatchEnqueueResult(
            enqueuedCount = toEnqueue.size,
            alreadyDownloadedCount = alreadyDownloaded,
            alreadyInQueueCount = alreadyInQueue,
            localSkippedCount = localSkipped
        )
    }

    fun pause(trackId: Long) {
        val task = taskStore.getByTrackId(trackId) ?: return
        taskStore.updateStatus(trackId, DownloadStatus.PAUSED)
        cancelWork(trackId, task.requestId)
    }

    fun resume(trackId: Long): Boolean {
        val task = taskStore.getByTrackId(trackId) ?: return false
        if (findAccessibleLocalMatch(task.toMatchTrack()) != null) return false
        val requestId = UUID.randomUUID()
        val downloadDir = playerSettingsManager.downloadDirectoryPath.value
        val refreshed = task.copy(
            status = DownloadStatus.PENDING,
            progress = 0,
            downloadDirectory = downloadDir,
            requestedQuality = playerSettingsManager.downloadAudioQuality.value.levelKey,
            errorMessage = null,
            requestId = requestId.toString(),
            updatedAt = System.currentTimeMillis()
        )
        taskStore.upsertAll(listOf(refreshed))
        enqueueWork(trackId, refreshed.playlistName, downloadDir, requestId)
        return true
    }

    fun deleteTask(trackId: Long, deleteFile: Boolean = false) {
        val task = taskStore.getByTrackId(trackId) ?: return
        taskStore.updateStatus(trackId, DownloadStatus.PAUSED)
        cancelWork(trackId, task.requestId)
        if (deleteFile) {
            task.mediaStoreUri?.takeIf { it.isNotBlank() }?.let { uriString ->
                runCatching {
                    if (uriString.startsWith("content://")) {
                        context.contentResolver.delete(Uri.parse(uriString), null, null)
                    } else {
                        val filePath = if (uriString.startsWith("file://")) Uri.parse(uriString).path else uriString
                        if (!filePath.isNullOrBlank()) File(filePath).delete()
                    }
                }
            }
        }
        taskStore.remove(trackId)
    }

    fun clearFinished() {
        taskStore.clearFinished()
    }

    private fun buildTask(
        track: Track,
        playlistName: String,
        requestedQuality: String,
        requestId: String,
        createdAt: Long
    ): DownloadTask {
        val artistText = track.artists.joinToString("/") { it.name }.ifBlank { "未知歌手" }
        val albumText = track.album.title.ifBlank { "未知专辑" }
        val cover = (track.coverUrl ?: track.album.coverUrl)?.takeIf { it.isNotBlank() }
        val downloadDir = playerSettingsManager.downloadDirectoryPath.value
        return DownloadTask(
            trackId = track.id,
            title = track.title.ifBlank { "未命名歌曲" },
            artist = artistText,
            album = albumText,
            coverUrl = cover,
            durationMs = track.durationMs ?: 0L,
            playlistName = playlistName.ifBlank { DEFAULT_PLAYLIST_NAME },
            downloadDirectory = downloadDir,
            requestedQuality = requestedQuality,
            status = DownloadStatus.PENDING,
            progress = 0,
            requestId = requestId,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis()
        )
    }

    private fun enqueueWork(
        trackId: Long,
        playlistName: String,
        downloadDirectory: String,
        requestId: UUID
    ) {
        DownloadWorker.createNotificationChannel(context)
        val uniqueWorkName = WORK_NAME_PREFIX + trackId
        val inputData = Data.Builder()
            .putLong(DownloadWorker.KEY_TRACK_ID, trackId)
            .putString(DownloadWorker.KEY_PLAYLIST_NAME, playlistName)
            .putString(DownloadWorker.KEY_DOWNLOAD_DIRECTORY, downloadDirectory)
            .build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setId(requestId)
            .addTag(WORK_TAG)
            .addTag(uniqueWorkName)
            .setInputData(inputData)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(uniqueWorkName, ExistingWorkPolicy.REPLACE, request)
    }

    private fun cancelWork(trackId: Long, requestId: String) {
        val manager = WorkManager.getInstance(context)
        val uuid = runCatching { UUID.fromString(requestId) }.getOrNull()
        if (uuid != null) {
            manager.cancelWorkById(uuid)
        }
        manager.cancelUniqueWork(WORK_NAME_PREFIX + trackId)
    }

    companion object {
        private const val WORK_NAME_PREFIX = "download_track_"
        private const val WORK_TAG = "track_download"
        const val DEFAULT_PLAYLIST_NAME = "默认下载"

        internal fun findAccessibleLocalMatch(
            track: Track,
            localTracks: List<Track>,
            isUriAccessible: (String?) -> Boolean,
            onStaleTrackFound: (Long) -> Unit = {}
        ): Track? {
            if (localTracks.isEmpty()) return null
            val candidates = localTracks.toMutableList()
            while (candidates.isNotEmpty()) {
                val matched = LocalTrackMatcher.findMatchingLocalTrack(track, candidates) ?: return null
                if (isUriAccessible(matched.playableUrl)) {
                    return matched
                }
                onStaleTrackFound(matched.id)
                candidates.removeAll { it.id == matched.id }
            }
            return null
        }
    }
}
