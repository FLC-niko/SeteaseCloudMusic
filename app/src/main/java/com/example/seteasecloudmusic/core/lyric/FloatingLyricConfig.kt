package com.example.seteasecloudmusic.core.lyric

import androidx.compose.runtime.Immutable
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** 悬浮窗歌词预设颜色项。 */
@Immutable
data class FloatingLyricColorPreset(
    val name: String,
    val colorArgb: Int
)

/** 悬浮窗歌词内置 13 档精选预设颜色（配合第 14 个自定义取色球组成 2×7 色板）。 */
val FloatingLyricColorPresets: List<FloatingLyricColorPreset> = listOf(
    FloatingLyricColorPreset("珊瑚红", 0xFFE57368.toInt()),
    FloatingLyricColorPreset("暖橘橙", 0xFFE69A5C.toInt()),
    FloatingLyricColorPreset("嫩草绿", 0xFFA3C754.toInt()),
    FloatingLyricColorPreset("翠绿", 0xFF64CC6E.toInt()),
    FloatingLyricColorPreset("薄荷青", 0xFF42C49A.toInt()),
    FloatingLyricColorPreset("晴空蓝", 0xFF60B2EE.toInt()),
    FloatingLyricColorPreset("靛蓝紫", 0xFF8C7CE6.toInt()),
    FloatingLyricColorPreset("薰衣草紫", 0xFFB08AD9.toInt()),
    FloatingLyricColorPreset("兰花粉", 0xFFD682BA.toInt()),
    FloatingLyricColorPreset("樱花粉", 0xFFE3789B.toInt()),
    FloatingLyricColorPreset("绯红", 0xFFE56A7A.toInt()),
    FloatingLyricColorPreset("深炭灰", 0xFF5C5C5E.toInt()),
    FloatingLyricColorPreset("纯白", 0xFFFFFFFF.toInt())
)

/** 悬浮窗歌词持久化配置模型（位置、宽度均为 0f..1f 归一化比例，颜色为不透明 ARGB）。 */
@Immutable
data class FloatingLyricConfig(
    val enabled: Boolean = false,
    val xFraction: Float = DEFAULT_X_FRACTION,
    val yFraction: Float = DEFAULT_Y_FRACTION,
    val widthFraction: Float = DEFAULT_WIDTH_FRACTION,
    val colorArgb: Int = DEFAULT_COLOR_ARGB
) {
    /** 清洗非法浮点值并将颜色强制修正为完全不透明 ARGB。 */
    fun sanitized(): FloatingLyricConfig {
        val safeX = if (xFraction.isNaN()) DEFAULT_X_FRACTION else xFraction.coerceIn(0f, 1f)
        val safeY = if (yFraction.isNaN()) DEFAULT_Y_FRACTION else yFraction.coerceIn(0f, 1f)
        val safeW = if (widthFraction.isNaN()) DEFAULT_WIDTH_FRACTION else widthFraction.coerceIn(0f, 1f)
        val safeColor = colorArgb or 0xFF000000.toInt()
        return copy(
            xFraction = safeX,
            yFraction = safeY,
            widthFraction = safeW,
            colorArgb = safeColor
        )
    }

    /** 是否仍处于默认外观参数（用于控制“恢复默认”按钮显隐）。 */
    fun isDefaultAppearance(): Boolean {
        val safe = sanitized()
        return abs(safe.xFraction - DEFAULT_X_FRACTION) <= 0.005f &&
            abs(safe.yFraction - DEFAULT_Y_FRACTION) <= 0.005f &&
            abs(safe.widthFraction - DEFAULT_WIDTH_FRACTION) <= 0.005f &&
            safe.colorArgb == DEFAULT_COLOR_ARGB
    }

    /** 当前颜色是否命中内置 13 档预设色之一。 */
    fun isPresetColor(): Boolean {
        val opaqueColor = colorArgb or 0xFF000000.toInt()
        return FloatingLyricColorPresets.any { it.colorArgb == opaqueColor }
    }

    companion object {
        const val DEFAULT_X_FRACTION: Float = 0.22f
        const val DEFAULT_Y_FRACTION: Float = 0.05f
        const val DEFAULT_WIDTH_FRACTION: Float = 0.20f
        const val DEFAULT_COLOR_ARGB: Int = 0xFFE57368.toInt()

        const val MIN_WIDTH_DP: Float = 56f
        const val WINDOW_HEIGHT_DP: Float = 28f
        const val STATUS_BAR_FINE_ZONE_DP: Float = 64f
        const val STATUS_BAR_FINE_ZONE_FRACTION: Float = 0.25f

        const val PREVIEW_SAMPLE_LYRIC: String = "悬浮窗歌词效果预览 · SeteaseCloudMusic"

        fun formatColorLabel(colorArgb: Int): String {
            val opaque = colorArgb or 0xFF000000.toInt()
            FloatingLyricColorPresets.firstOrNull { it.colorArgb == opaque }?.let { return it.name }
            return "#${(opaque and 0xFFFFFF).toString(16).uppercase().padStart(6, '0')}"
        }
    }
}

/** 悬浮窗在屏幕坐标系中的像素矩形。 */
data class FloatingLyricWindowBounds(
    val xPx: Int,
    val yPx: Int,
    val widthPx: Int,
    val heightPx: Int
)

/** 纯函数布局与可见性计算器，隔离 WindowManager 便于单元测试验证边界。 */
object FloatingLyricLayoutCalculator {

    fun calculateWindowBounds(
        config: FloatingLyricConfig,
        screenWidthPx: Int,
        screenHeightPx: Int,
        density: Float
    ): FloatingLyricWindowBounds {
        if (screenWidthPx <= 0 || screenHeightPx <= 0 || density <= 0f || density.isNaN()) {
            return FloatingLyricWindowBounds(0, 0, 0, 0)
        }

        val safe = config.sanitized()
        val heightPx = (FloatingLyricConfig.WINDOW_HEIGHT_DP * density)
            .roundToInt()
            .coerceIn(1, screenHeightPx)
        val minWidthPx = (FloatingLyricConfig.MIN_WIDTH_DP * density)
            .roundToInt()
            .coerceIn(1, screenWidthPx)
        val maxWidthPx = screenWidthPx.coerceAtLeast(minWidthPx)
        val widthPx = (minWidthPx + (maxWidthPx - minWidthPx) * safe.widthFraction)
            .roundToInt()
            .coerceIn(minWidthPx, maxWidthPx)

        val maxX = (screenWidthPx - widthPx).coerceAtLeast(0)
        val xPx = (maxX * safe.xFraction).roundToInt().coerceIn(0, maxX)

        // 分段连续映射：0..0.25 映射到状态栏高精度微调区（0..64dp），0.25..1 映射到其余全屏高度
        val maxY = (screenHeightPx - heightPx).coerceAtLeast(0)
        val fineZoneMaxY = (FloatingLyricConfig.STATUS_BAR_FINE_ZONE_DP * density)
            .roundToInt()
            .coerceIn(0, maxY)
        val rawY = if (safe.yFraction <= FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION) {
            val localFraction = safe.yFraction / FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION
            (fineZoneMaxY * localFraction).roundToInt()
        } else {
            val remainingFraction = (safe.yFraction - FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION) /
                (1f - FloatingLyricConfig.STATUS_BAR_FINE_ZONE_FRACTION)
            (fineZoneMaxY + (maxY - fineZoneMaxY) * remainingFraction).roundToInt()
        }
        val yPx = rawY.coerceIn(0, maxY)

        return FloatingLyricWindowBounds(
            xPx = xPx,
            yPx = yPx,
            widthPx = widthPx,
            heightPx = heightPx
        )
    }

    fun shouldShowOverlay(
        enabled: Boolean,
        hasPermission: Boolean,
        isPlaying: Boolean,
        isPreviewActive: Boolean,
        lyricText: String
    ): Boolean {
        if (!enabled || !hasPermission) return false
        return isPreviewActive || (isPlaying && lyricText.isNotBlank())
    }

    fun resolveDisplayText(
        isPlaying: Boolean,
        isPreviewActive: Boolean,
        lyricText: String
    ): String {
        val trimmed = lyricText.trim()
        return when {
            trimmed.isNotEmpty() && (isPlaying || isPreviewActive) -> trimmed
            isPreviewActive -> FloatingLyricConfig.PREVIEW_SAMPLE_LYRIC
            else -> ""
        }
    }
}

/** 悬浮窗逐字歌词单个词元的字符区间与起止时间戳（基于裁剪后整行文本）。 */
data class FloatingLyricWordTiming(
    val startCharIndex: Int,
    val endCharIndex: Int,
    val startTimeMs: Int,
    val endTimeMs: Int
)

/** 悬浮窗展示单行歌词的完整数据（文本、行起止时间及可选逐字时间轴）。 */
data class FloatingLyricLineData(
    val text: String = "",
    val startTimeMs: Int = 0,
    val endTimeMs: Int = 0,
    val wordTimings: List<FloatingLyricWordTiming> = emptyList()
) {
    val hasWordTiming: Boolean
        get() = wordTimings.size > 1

    companion object {
        val EMPTY = FloatingLyricLineData()
    }
}

/** 已按当前字体测量的逐字像素区间与时间轴。 */
data class MeasuredWordSpan(
    val startX: Float,
    val endX: Float,
    val startTimeMs: Int,
    val endTimeMs: Int
)

/** 非逐字歌词的单次滚屏参数（起滚延迟与持续时长）。 */
data class LineMarqueeSpec(
    val initialDelayMs: Long,
    val durationMs: Long
)

/** 纯函数滚屏计算器：提取逐字时间轴、计算逐字追随偏移及整行单次滚屏参数。 */
object FloatingLyricScrollCalculator {

    const val WORD_ANCHOR_VIEWPORT_FRACTION: Float = 0.30f

    fun fromLyricLine(line: LyricLine?, hasWordTiming: Boolean): FloatingLyricLineData {
        if (line == null || line.words.isEmpty()) return FloatingLyricLineData.EMPTY

        val rawBuilder = StringBuilder()
        val rawRanges = ArrayList<Triple<Int, Int, LyricWord>>(line.words.size)
        for (word in line.words) {
            val start = rawBuilder.length
            rawBuilder.append(word.word)
            val end = rawBuilder.length
            if (end > start) {
                rawRanges.add(Triple(start, end, word))
            }
        }
        val raw = rawBuilder.toString()
        val trimStart = raw.indexOfFirst { !it.isWhitespace() }
        if (trimStart < 0) return FloatingLyricLineData.EMPTY
        val trimEnd = raw.indexOfLast { !it.isWhitespace() } + 1
        val trimmedText = raw.substring(trimStart, trimEnd)

        val timings = if (hasWordTiming && line.words.size > 1) {
            val mapped = ArrayList<FloatingLyricWordTiming>(rawRanges.size)
            for ((rawStart, rawEnd, word) in rawRanges) {
                val clampedStart = maxOf(rawStart, trimStart) - trimStart
                val clampedEnd = minOf(rawEnd, trimEnd) - trimStart
                if (clampedEnd > clampedStart) {
                    val wordStart = word.startTime.coerceAtLeast(0)
                    val wordEnd = word.endTime.coerceAtLeast(wordStart)
                    mapped.add(
                        FloatingLyricWordTiming(
                            startCharIndex = clampedStart,
                            endCharIndex = clampedEnd,
                            startTimeMs = wordStart,
                            endTimeMs = wordEnd
                        )
                    )
                }
            }
            if (mapped.size > 1 && mapped.last().endTimeMs > mapped.first().startTimeMs) {
                mapped
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }

        val lineStart = line.startTime.coerceAtLeast(0)
        val lineEnd = line.endTime.coerceAtLeast(lineStart)
        return FloatingLyricLineData(
            text = trimmedText,
            startTimeMs = lineStart,
            endTimeMs = lineEnd,
            wordTimings = timings
        )
    }

    fun calculateWordTimedScrollOffset(
        positionMs: Long,
        spans: List<MeasuredWordSpan>,
        textWidthPx: Float,
        availableWidthPx: Float,
        maxScrollPx: Float,
        anchorFraction: Float = WORD_ANCHOR_VIEWPORT_FRACTION
    ): Float {
        if (maxScrollPx <= 0f || availableWidthPx <= 0f || spans.isEmpty()) return 0f

        val sungX = when {
            positionMs <= spans.first().startTimeMs -> 0f
            positionMs >= spans.last().endTimeMs -> textWidthPx
            else -> {
                var lastEndedX = 0f
                var resolvedX = 0f
                var found = false
                for (span in spans) {
                    if (positionMs < span.startTimeMs) {
                        resolvedX = lastEndedX
                        found = true
                        break
                    }
                    if (positionMs <= span.endTimeMs) {
                        val duration = span.endTimeMs - span.startTimeMs
                        val progress = if (duration > 0) {
                            (positionMs - span.startTimeMs).toFloat() / duration.toFloat()
                        } else {
                            1f
                        }
                        resolvedX = span.startX + (span.endX - span.startX) * progress.coerceIn(0f, 1f)
                        found = true
                        break
                    }
                    lastEndedX = span.endX
                }
                if (found) resolvedX else lastEndedX
            }
        }

        return (sungX - availableWidthPx * anchorFraction).coerceIn(0f, maxScrollPx)
    }

    fun calculateLineMarqueeSpec(
        maxScrollPx: Float,
        lineStartTimeMs: Int,
        lineEndTimeMs: Int,
        density: Float
    ): LineMarqueeSpec {
        val safeDensity = density.coerceAtLeast(1f)
        val defaultSpeed = 36f * safeDensity
        val minSpeed = 20f * safeDensity
        val maxSpeed = 60f * safeDensity
        val lineDurationMs = (lineEndTimeMs - lineStartTimeMs).toLong()

        return if (lineDurationMs > 0L) {
            val delayMs = (lineDurationMs * 0.15f).roundToLong().coerceIn(150L, 600L)
            val tailHoldMs = (lineDurationMs * 0.12f).roundToLong().coerceIn(150L, 500L)
            val targetScrollMs = (lineDurationMs - delayMs - tailHoldMs).coerceAtLeast(800L)
            val minDurationMs = ((maxScrollPx / maxSpeed) * 1000f).roundToLong().coerceAtLeast(800L)
            val maxDurationMs = ((maxScrollPx / minSpeed) * 1000f).roundToLong().coerceAtLeast(minDurationMs)
            LineMarqueeSpec(
                initialDelayMs = delayMs,
                durationMs = targetScrollMs.coerceIn(minDurationMs, maxDurationMs)
            )
        } else {
            val durationMs = ((maxScrollPx / defaultSpeed) * 1000f).roundToLong().coerceAtLeast(800L)
            LineMarqueeSpec(initialDelayMs = 600L, durationMs = durationMs)
        }
    }
}
