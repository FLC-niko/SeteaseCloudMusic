package com.example.seteasecloudmusic.feature.player.presentation

import com.example.seteasecloudmusic.core.model.ResolvedAudioDetails
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.MusicPlayerController
import com.example.seteasecloudmusic.core.settings.OnlineAudioQuality
import com.example.seteasecloudmusic.core.lyric.LyricSource
import com.example.seteasecloudmusic.core.lyric.ParsedLyrics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private data class LocalAudioProbeResult(
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val fileSizeBytes: Long? = null,
    val format: String? = null
)

@Composable
internal fun rememberResolvedTrackAudioDetails(
    track: Track?,
    currentQuality: OnlineAudioQuality,
    isLocalTrack: Boolean,
    parsedLyrics: ParsedLyrics,
    queueSource: String?
): ResolvedAudioDetails? {
    if (track == null) return null

    val context = LocalContext.current
    var probedLocal by remember(track.id, track.playableUrl) {
        mutableStateOf<LocalAudioProbeResult?>(null)
    }

    LaunchedEffect(track.id, track.playableUrl, isLocalTrack) {
        val url = track.playableUrl
        val needsProbe = isLocalTrack && !url.isNullOrBlank() && (
            track.audioBitrateKbps == null ||
                track.audioSampleRateHz == null ||
                track.audioFileSizeBytes == null ||
                track.audioFormat == null
            )
        if (needsProbe) {
            probedLocal = probeLocalAudioMetadata(context, url, track.durationMs)
        } else {
            probedLocal = null
        }
    }

    return remember(track, currentQuality, isLocalTrack, parsedLyrics.source, queueSource, probedLocal) {
        resolveTrackAudioDetails(
            track = track,
            currentQuality = currentQuality,
            isLocalTrack = isLocalTrack,
            parsedLyrics = parsedLyrics,
            queueSource = queueSource,
            probedBitrateKbps = probedLocal?.bitrateKbps,
            probedSampleRateHz = probedLocal?.sampleRateHz,
            probedFileSizeBytes = probedLocal?.fileSizeBytes,
            probedFormat = probedLocal?.format
        )
    }
}

internal fun resolveTrackAudioDetails(
    track: Track,
    currentQuality: OnlineAudioQuality,
    isLocalTrack: Boolean,
    parsedLyrics: ParsedLyrics,
    queueSource: String?,
    probedBitrateKbps: Int? = null,
    probedSampleRateHz: Int? = null,
    probedFileSizeBytes: Long? = null,
    probedFormat: String? = null
): ResolvedAudioDetails {
    val rawUrl = track.playableUrl
    val effectiveQualityLevel = if (isLocalTrack) {
        "local"
    } else {
        track.audioQualityLevel?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
            ?: currentQuality.levelKey
    }

    val actualFileSizeBytes = track.audioFileSizeBytes?.takeIf { it > 0L }
        ?: probedFileSizeBytes?.takeIf { it > 0L }
    val durationMs = track.durationMs?.takeIf { it > 0L }

    val actualBitrateKbps = track.audioBitrateKbps?.takeIf { it > 0 }
        ?: probedBitrateKbps?.takeIf { it > 0 }
        ?: if (actualFileSizeBytes != null && durationMs != null) {
            ((actualFileSizeBytes * 8L) / durationMs).toInt().takeIf { it > 0 }
        } else {
            null
        }

    val urlFormat = extractAudioFormatFromPathOrUrl(rawUrl)
    val rawTrackFormat = track.audioFormat?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
    val rawProbedFormat = probedFormat?.trim()?.takeIf { it.isNotBlank() }?.uppercase(Locale.ROOT)
    val isLosslessOnlineStream = !isLocalTrack && (
        effectiveQualityLevel in setOf("lossless", "hires", "jymaster") ||
            (actualBitrateKbps != null && actualBitrateKbps > 320)
        )
    // 规避接口或缓存误报为 "MP3" 的情况：若 URL 含无损后缀或码率/档位属于无损流，优先采用真实格式
    val actualFormat = when {
        !isLocalTrack && rawTrackFormat == "MP3" && urlFormat in LosslessAudioFormats -> urlFormat
        isLosslessOnlineStream && rawTrackFormat == "MP3" -> urlFormat ?: rawProbedFormat?.takeUnless { it == "MP3" }
        else -> rawTrackFormat ?: rawProbedFormat ?: urlFormat
    }

    val actualSampleRateHz = track.audioSampleRateHz?.takeIf { it > 0 }
        ?: probedSampleRateHz?.takeIf { it > 0 }

    val sourceText = when {
        !track.audioSourceLabel.isNullOrBlank() -> {
            if (!isLocalTrack &&
                queueSource == MusicPlayerController.QUEUE_SOURCE_PRIVATE_DJ &&
                track.audioSourceLabel == "网易云音乐 · 在线流媒体"
            ) {
                "网易云音乐 · 私人 DJ 漫游"
            } else {
                track.audioSourceLabel
            }
        }
        isLocalTrack -> "本地音乐 · 设备存储"
        queueSource == MusicPlayerController.QUEUE_SOURCE_PRIVATE_DJ -> "网易云音乐 · 私人 DJ 漫游"
        else -> "网易云音乐 · 在线流媒体"
    }

    val sourceTag = when {
        sourceText.contains("智能匹配") -> "本地省流"
        isLocalTrack -> "本地音源"
        queueSource == MusicPlayerController.QUEUE_SOURCE_PRIVATE_DJ -> "私人 DJ"
        else -> "在线流媒体"
    }

    val qualityText = when (effectiveQualityLevel) {
        "local" -> if (actualFormat in LosslessAudioFormats) "本地无损音频" else "本地原盘音频"
        "hires", "jymaster" -> "Hi-Res 超清母带"
        "lossless" -> "SQ 无损音质"
        "sky" -> "Dolby Atmos 杜比全景声"
        "exhigh" -> "极高音质 (HQ)"
        "standard" -> "标准音质"
        else -> currentQuality.title
    }

    val formatText = when (actualFormat) {
        "M4A" -> "AAC / M4A"
        null -> when (effectiveQualityLevel) {
            "hires", "jymaster", "lossless" -> "FLAC (预设)"
            "sky" -> "Dolby Atmos / E-AC-3"
            "exhigh", "standard" -> "MP3 / AAC"
            else -> "未知格式"
        }
        else -> actualFormat
    }

    val formatTag = actualFormat ?: when (effectiveQualityLevel) {
        "hires", "jymaster", "lossless" -> "FLAC"
        "sky" -> "ATMOS"
        "exhigh", "standard" -> "MP3/AAC"
        else -> "AUDIO"
    }

    val bitrateText = when {
        actualBitrateKbps != null -> "$actualBitrateKbps kbps"
        effectiveQualityLevel == "hires" || effectiveQualityLevel == "jymaster" -> "1411+ kbps (预设)"
        effectiveQualityLevel == "lossless" -> "约 900-1411 kbps"
        effectiveQualityLevel == "sky" -> "约 768 kbps (Dolby)"
        effectiveQualityLevel == "exhigh" -> "320 kbps (预设)"
        effectiveQualityLevel == "standard" -> "128 kbps (预设)"
        else -> "待播放解析"
    }

    val bitrateTag = when {
        actualBitrateKbps != null -> "$actualBitrateKbps kbps"
        effectiveQualityLevel == "hires" || effectiveQualityLevel == "jymaster" -> "Hi-Res"
        effectiveQualityLevel == "lossless" -> "Lossless"
        effectiveQualityLevel == "sky" -> "Dolby"
        effectiveQualityLevel == "exhigh" -> "320 kbps"
        effectiveQualityLevel == "standard" -> "128 kbps"
        else -> "本地文件"
    }

    val sampleRateText = when {
        actualSampleRateHz != null -> String.format(Locale.US, "%.1f kHz", actualSampleRateHz / 1000.0)
        effectiveQualityLevel == "hires" || effectiveQualityLevel == "jymaster" -> "最高 192.0 kHz"
        effectiveQualityLevel == "lossless" -> "44.1 / 48.0 kHz"
        effectiveQualityLevel == "sky" -> "48.0 kHz"
        effectiveQualityLevel == "exhigh" || effectiveQualityLevel == "standard" -> "44.1 kHz"
        else -> "待播放解析"
    }

    val fileSizeText = when {
        actualFileSizeBytes != null -> formatAudioFileSize(actualFileSizeBytes)
        actualBitrateKbps != null && durationMs != null -> {
            val estBytes = (actualBitrateKbps.toLong() * durationMs) / 8L
            "约 ${formatAudioFileSize(estBytes)}"
        }
        else -> "待起播获取"
    }

    val lyricSourceText = when (parsedLyrics.source) {
        LyricSource.TTML_DB -> "AMLL TTML 逐字词库"
        LyricSource.YRC -> "网易云 YRC 逐字歌词"
        LyricSource.LRC -> "网易云 LRC 歌词"
        LyricSource.NONE -> "暂无歌词"
    }

    val albumText = track.album.title.ifBlank { "未知专辑" }

    val identifierLabel = if (isLocalTrack) "文件路径" else "歌曲 ID"
    val identifierValue = if (isLocalTrack) {
        rawUrl?.takeIf { it.isNotBlank() } ?: "本地存储 (${track.id})"
    } else {
        val host = extractHttpHost(rawUrl)
        if (host != null) "${track.id} · $host" else track.id.toString()
    }

    val summaryBadge = when {
        isLocalTrack && actualFormat != null && actualBitrateKbps != null -> "本地 · $actualFormat · $actualBitrateKbps kbps"
        isLocalTrack && actualFormat != null -> "本地 · $actualFormat"
        isLocalTrack -> "本地音频"
        actualFormat != null && actualBitrateKbps != null -> "$actualFormat · $actualBitrateKbps kbps"
        actualFormat != null -> "$actualFormat · ${currentQuality.badgeText}"
        else -> currentQuality.badgeText
    }

    return ResolvedAudioDetails(
        summaryBadge = summaryBadge,
        sourceTag = sourceTag,
        formatTag = formatTag,
        bitrateTag = bitrateTag,
        sourceText = sourceText,
        qualityText = qualityText,
        formatText = formatText,
        bitrateText = bitrateText,
        sampleRateText = sampleRateText,
        fileSizeText = fileSizeText,
        lyricSourceText = lyricSourceText,
        albumText = albumText,
        identifierLabel = identifierLabel,
        identifierValue = identifierValue
    )
}

private val KnownAudioExtensions = setOf(
    "flac", "mp3", "m4a", "aac", "wav", "ogg", "opus", "ape", "dff", "dsf", "wma", "alac"
)

private val LosslessAudioFormats = setOf(
    "FLAC", "WAV", "APE", "ALAC", "DFF", "DSF"
)

private fun extractAudioFormatFromPathOrUrl(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val pathPart = url.substringBefore('?').substringBefore('#')
    val fileName = pathPart.substringAfterLast('/', "")
    val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
    return if (ext in KnownAudioExtensions) ext.uppercase(Locale.ROOT) else null
}

private fun extractHttpHost(url: String?): String? {
    if (url.isNullOrBlank()) return null
    if (!url.startsWith("http://") && !url.startsWith("https://")) return null
    val host = url.substringAfter("://", "")
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore(':')
        .trim()
    return host.takeIf { it.isNotBlank() }
}

private fun formatAudioFileSize(bytes: Long): String {
    return when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}

private suspend fun probeLocalAudioMetadata(
    context: Context,
    url: String,
    fallbackDurationMs: Long?
): LocalAudioProbeResult = withContext(Dispatchers.IO) {
    var fileSizeBytes: Long? = null
    var bitrateKbps: Int? = null
    var sampleRateHz: Int? = null
    var format: String? = extractAudioFormatFromPathOrUrl(url)

    try {
        when {
            url.startsWith("content:") -> {
                val uri = Uri.parse(url)
                runCatching {
                    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        val col = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (col >= 0 && cursor.moveToFirst()) {
                            fileSizeBytes = cursor.getLong(col).takeIf { it > 0L }
                        }
                    }
                }
                if (fileSizeBytes == null) {
                    runCatching {
                        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                            fileSizeBytes = afd.length.takeIf { it > 0L }
                        }
                    }
                }
            }
            url.startsWith("file:") || url.startsWith("/") -> {
                val file = File(url.removePrefix("file://"))
                if (file.exists()) {
                    fileSizeBytes = file.length().takeIf { it > 0L }
                }
            }
        }

        val retriever = MediaMetadataRetriever()
        var durationMs = fallbackDurationMs
        try {
            if (url.startsWith("content:") || url.startsWith("file:")) {
                retriever.setDataSource(context, Uri.parse(url))
            } else {
                retriever.setDataSource(url)
            }
            val rawBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()
            bitrateKbps = rawBitrate?.let { if (it > 10000) (it + 500) / 1000 else it }?.takeIf { it > 0 }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                    ?.toIntOrNull()?.takeIf { it > 0 }
            }
            if (durationMs == null || durationMs <= 0L) {
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            }
            if (format == null) {
                val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.lowercase(Locale.ROOT)
                format = when {
                    mime == null -> null
                    mime.contains("flac") -> "FLAC"
                    mime.contains("mpeg") || mime.contains("mp3") -> "MP3"
                    mime.contains("mp4") || mime.contains("m4a") -> "M4A"
                    mime.contains("aac") -> "AAC"
                    mime.contains("wav") -> "WAV"
                    mime.contains("ogg") -> "OGG"
                    mime.contains("opus") -> "OPUS"
                    else -> null
                }
            }
        } finally {
            runCatching { retriever.release() }
        }

        if (sampleRateHz == null) {
            val extractor = MediaExtractor()
            try {
                if (url.startsWith("content:") || url.startsWith("file:")) {
                    extractor.setDataSource(context, Uri.parse(url), null)
                } else {
                    extractor.setDataSource(url)
                }
                for (i in 0 until extractor.trackCount) {
                    val trackFormat = extractor.getTrackFormat(i)
                    val mime = trackFormat.getString(MediaFormat.KEY_MIME)
                    if (mime?.startsWith("audio/") == true && trackFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        sampleRateHz = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).takeIf { it > 0 }
                        if (format == null) {
                            format = when {
                                mime.contains("flac") -> "FLAC"
                                mime.contains("mpeg") -> "MP3"
                                mime.contains("mp4a") -> "AAC"
                                mime.contains("raw") -> "WAV"
                                mime.contains("opus") -> "OPUS"
                                mime.contains("vorbis") -> "OGG"
                                else -> null
                            }
                        }
                        break
                    }
                }
            } finally {
                runCatching { extractor.release() }
            }
        }

        val resolvedSize = fileSizeBytes
        val resolvedDuration = durationMs
        if (bitrateKbps == null && resolvedSize != null && resolvedDuration != null && resolvedDuration > 0L) {
            bitrateKbps = ((resolvedSize * 8L) / resolvedDuration).toInt().takeIf { it > 0 }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        // 探测失败时静默降级至已有元数据
    }

    LocalAudioProbeResult(
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        fileSizeBytes = fileSizeBytes,
        format = format
    )
}

