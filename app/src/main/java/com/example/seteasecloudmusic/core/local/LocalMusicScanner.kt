package com.example.seteasecloudmusic.core.local

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.AudioQuality
import com.example.seteasecloudmusic.core.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 本地音乐扫描器，负责从系统 MediaStore 与指定物理目录检索音频并提取元数据。
 */
object LocalMusicScanner {

    // 支持扫描的本地音频文件扩展名白名单
    private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "ape", "wma", "dff", "dsf"
    )

    /**
     * 扫描系统 MediaStore 音频库（兼容 Android 10+ 作用域存储）。
     */
    suspend fun scanMediaStore(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val projectionList = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.MIME_TYPE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projectionList.add(MediaStore.Audio.Media.BITRATE)
        }
        val projection = projectionList.toTypedArray()

        // 过滤最小时长（ms）与回收站/待提交条目：排除小于 5 秒的提示音、未发布文件及已移入回收站的音频
        val selection = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                "${MediaStore.Audio.Media.DURATION} >= 5000 AND ${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                "${MediaStore.Audio.Media.DURATION} >= 5000 AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
            else -> "${MediaStore.Audio.Media.DURATION} >= 5000"
        }
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        val queryUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        try {
            context.contentResolver.query(
                queryUri,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val mediaId = cursor.getLong(idCol)
                    val rawTitle = cursor.getString(titleCol) ?: ""
                    val rawArtist = cursor.getString(artistCol) ?: ""
                    val rawAlbum = cursor.getString(albumCol) ?: ""
                    val durationMs = cursor.getLong(durationCol)
                    val dataPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L
                    val fileSizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol).takeIf { it > 0L } else null
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null
                    val rawBitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol).takeIf { it > 0 } else null

                    val physicalFile = dataPath.takeIf { it.isNotBlank() }?.let(::File)
                    if (physicalFile != null && !physicalFile.exists() && physicalFile.parentFile?.canRead() == true) {
                        continue
                    }

                    // 生成 MediaStore Content Uri 作为作用域存储下的兜底播放地址
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId)

                    // 优先提供可用直链
                    val playableUrl = if (physicalFile != null && physicalFile.isFile && physicalFile.canRead()) {
                        dataPath
                    } else {
                        contentUri.toString()
                    }

                    val ext = if (dataPath.isNotBlank()) File(dataPath).extension.lowercase() else ""
                    val filename = if (dataPath.isNotBlank()) File(dataPath).nameWithoutExtension else rawTitle
                    val parsed = parseFilenameFallback(filename)
                    val title = rawTitle.takeIf { it.isNotBlank() && it != "<unknown>" } ?: parsed.first
                    val artistName = rawArtist.takeIf { it.isNotBlank() && it != "<unknown>" } ?: parsed.second
                    val albumName = rawAlbum.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "本地音乐"

                    val localId = if (mediaId > 0) mediaId else (playableUrl.hashCode().toLong() and 0x7FFFFFFF)

                    val albumCoverUri = if (albumId > 0) {
                        ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
                    } else null

                    val quality = when (ext) {
                        "flac", "wav", "ape", "dff", "dsf" -> listOf(AudioQuality.LOSSLESS, AudioQuality.HIRES)
                        else -> listOf(AudioQuality.STANDARD)
                    }

                    val audioFormat = ext.takeIf { it.isNotBlank() }?.uppercase()
                        ?: formatFromMimeType(mimeType)
                    // 部分设备返回的码率单位为 bps，超过 10000 时换算为 kbps；缺失时按文件大小与时长估算
                    val audioBitrateKbps = rawBitrate?.let { if (it > 10000) (it + 500) / 1000 else it }?.takeIf { it > 0 }
                        ?: if (fileSizeBytes != null && durationMs > 0L) {
                            ((fileSizeBytes * 8L) / durationMs).toInt().takeIf { it > 0 }
                        } else null

                    tracks.add(
                        Track(
                            id = localId,
                            title = title,
                            artists = listOf(
                                Artist(
                                    id = localId,
                                    name = artistName,
                                    coverUrl = null
                                )
                            ),
                            album = Album(
                                id = localId,
                                title = albumName,
                                coverUrl = albumCoverUri
                            ),
                            qualityTags = quality,
                            coverUrl = albumCoverUri,
                            durationMs = durationMs,
                            playableUrl = playableUrl,
                            isPlayable = true,
                            audioSourceLabel = "本地音乐 · MediaStore",
                            audioBitrateKbps = audioBitrateKbps,
                            audioFileSizeBytes = fileSizeBytes,
                            audioFormat = audioFormat,
                            audioQualityLevel = "local"
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }

        tracks
    }

    /**
     * 扫描指定物理文件目录下的所有音频文件（递归遍历）
     */
    suspend fun scanDirectory(
        context: Context,
        directory: File,
        fallbackToMediaStore: Boolean = true
    ): List<Track> = withContext(Dispatchers.IO) {
        val directTracks = mutableListOf<Track>()

        if (directory.exists() && directory.isDirectory) {
            val retriever = MediaMetadataRetriever()
            try {
                val audioFiles = directory.walkTopDown()
                    .maxDepth(10) // 目录递归最大深度，避免深层目录树拖慢扫描
                    .filter { it.isFile && SUPPORTED_AUDIO_EXTENSIONS.contains(it.extension.lowercase()) }
                    .toList()

                for (file in audioFiles) {
                    currentCoroutineContext().ensureActive()
                    try {
                        retriever.setDataSource(file.absolutePath)
                        val rawTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        val rawArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        val rawAlbum = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                        val rawDuration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        val rawBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
                        val rawSampleRate = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()
                        } else {
                            null
                        }

                        val durationMs = rawDuration?.toLongOrNull() ?: 0L
                        val fileSizeBytes = file.length().takeIf { it > 0L }
                        val parsed = parseFilenameFallback(file.nameWithoutExtension)
                        val title = rawTitle?.takeIf { it.isNotBlank() } ?: parsed.first
                        val artistName = rawArtist?.takeIf { it.isNotBlank() } ?: parsed.second
                        val albumName = rawAlbum?.takeIf { it.isNotBlank() } ?: "本地音乐"

                        // 添加高位掩码，避免目录扫描生成的本地 ID 与 MediaStore 媒体 ID 冲突
                        val localId = ((file.absolutePath.hashCode().toLong() and 0x7FFFFFFF) or 0x40000000_00000000L)

                        val ext = file.extension.lowercase()
                        val quality = when (ext) {
                            "flac", "wav", "ape", "dff", "dsf" -> listOf(AudioQuality.LOSSLESS, AudioQuality.HIRES)
                            else -> listOf(AudioQuality.STANDARD)
                        }
                        val audioBitrateKbps = rawBitrate?.let { if (it > 10000) (it + 500) / 1000 else it }?.takeIf { it > 0 }
                            ?: if (fileSizeBytes != null && durationMs > 0L) {
                                ((fileSizeBytes * 8L) / durationMs).toInt().takeIf { it > 0 }
                            } else null

                        directTracks.add(
                            Track(
                                id = localId,
                                title = title,
                                artists = listOf(
                                    Artist(
                                        id = localId,
                                        name = artistName,
                                        coverUrl = null
                                    )
                                ),
                                album = Album(
                                    id = localId,
                                    title = albumName,
                                    coverUrl = null
                                ),
                                qualityTags = quality,
                                coverUrl = null,
                                durationMs = durationMs,
                                playableUrl = file.absolutePath,
                                isPlayable = true,
                                audioSourceLabel = "本地音乐 · 目录扫描",
                                audioBitrateKbps = audioBitrateKbps,
                                audioSampleRateHz = rawSampleRate?.takeIf { it > 0 },
                                audioFileSizeBytes = fileSizeBytes,
                                audioFormat = ext.takeIf { it.isNotBlank() }?.uppercase(),
                                audioQualityLevel = "local"
                            )
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // 忽略单个文件解析异常
                    }
                }
            } finally {
                runCatching { retriever.release() }
            }
        }

        // 直接文件遍历受作用域存储限制返回为空时，回退到 MediaStore 按目录名过滤匹配
        if (directTracks.isEmpty() && fallbackToMediaStore) {
            val mediaStoreTracks = scanMediaStore(context)
            val filtered = mediaStoreTracks.filter {
                it.playableUrl?.contains(directory.name, ignoreCase = true) == true ||
                        it.playableUrl?.contains(directory.path, ignoreCase = true) == true
            }
            if (filtered.isNotEmpty()) {
                return@withContext filtered
            }
            return@withContext mediaStoreTracks
        }

        directTracks.sortedBy { it.title.lowercase() }
    }

    /**
     * 文件名回退解析：当 ID3 无元数据时，尝试从 "歌手 - 歌名" 或 "歌名" 解析
     */
    fun parseFilenameFallback(nameWithoutExt: String): Pair<String, String> {
        val cleanName = nameWithoutExt.replace(Regex("^\\d+[.\\-_\\s]+"), "").trim()
        if (cleanName.contains(" - ")) {
            val parts = cleanName.split(" - ", limit = 2)
            val artist = parts[0].trim()
            val title = parts[1].trim()
            if (artist.isNotBlank() && title.isNotBlank()) {
                return title to artist
            }
        }
        return (if (cleanName.isNotBlank()) cleanName else nameWithoutExt) to "未知歌手"
    }

    private fun formatFromMimeType(mimeType: String?): String? {
        return when (mimeType?.lowercase()?.substringBefore(';')?.trim()) {
            "audio/flac", "audio/x-flac" -> "FLAC"
            "audio/mpeg", "audio/mp3" -> "MP3"
            "audio/mp4", "audio/m4a" -> "M4A"
            "audio/aac", "audio/aac-adts" -> "AAC"
            "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
            "audio/ogg", "application/ogg" -> "OGG"
            "audio/opus" -> "OPUS"
            "audio/x-ape", "audio/ape" -> "APE"
            else -> null
        }
    }
}
