package com.example.seteasecloudmusic.feature.player.data.parser

import com.example.seteasecloudmusic.core.lyric.LyricLine
import com.example.seteasecloudmusic.core.lyric.LyricWord

/**
 * 网易云 YRC / LRC 本地对唱角色自动识别器（参考 MeiloX `DuetDetector`）：
 * 1. 支持识别行首角色前缀（如 `男：`、`女：`、`【周杰伦】`、`林俊杰：`）与独立角色标头行（如 `[00:12.00]A:`）；
 * 2. 自动过滤作词/作曲/编曲/混音等制作人员信息，避免误判；
 * 3. 当 YRC 本身已剥离前缀但同接口返回的 LRC 保留了角色标注时，可借助 `rawLrcForRoles` 按时间段映射对唱左右分边；
 * 4. 剥离行首角色前缀与独立角色标头行，同时完整保留 YRC 逐字时间戳。
 */
object LyricDuetDetector {

    private data class TimedRoleSegment(
        val role: String,
        val startMs: Int,
        val endMs: Int
    )

    private val TIME_TAG_REGEX = Regex("""^\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val LINE_ROLE_PREFIX_REGEX = Regex("""^(?:【([^】]{1,12})】|([^\s:：()（）\[\]【】]{1,10})\s*[：:])\s*""")
    private val STANDALONE_ROLE_LINE_REGEX = Regex("""^(?:【([^】]{1,12})】|([^\s:：()（）\[\]【】]{1,10})\s*[：:])\s*$""")
    private val CREDIT_SEPARATOR_REGEX = Regex("""[/／&＆+、]""")

    private val CHORUS_LABELS = setOf(
        "合", "合唱", "齐唱", "众", "全", "全体", "all", "both", "chorus", "together"
    )

    private val CREDIT_LABELS = setOf(
        "词", "曲", "词曲", "作词", "填词", "作曲", "编曲", "演唱", "原唱", "翻唱",
        "制作", "制作人", "监制", "录音", "录制", "混音", "母带", "和声", "和声编写",
        "吉他", "贝斯", "钢琴", "鼓", "弦乐", "策划", "统筹", "出品", "发行", "版权",
        "op", "sp", "ti", "ar", "al", "by",
        "lyric", "lyrics", "lyricist", "words", "writtenby", "songwriter",
        "music", "composer", "composition", "arrange", "arranger", "arrangement", "arrangedby",
        "album", "original", "vocal", "vocals", "singer", "sungby",
        "producer", "producedby", "recording", "recordedby",
        "mix", "mixing", "mixedby", "mastering", "masteredby"
    )

    /**
     * 对已解析的 [lines] 执行本地对唱角色识别，返回标注了 `isDuet` 并清理了角色前缀的新列表。
     * 若列表本身已有对唱标注（例如来自 TTML），直接原样返回。
     */
    fun applyDuetDetection(
        lines: List<LyricLine>,
        rawLrcForRoles: String? = null
    ): List<LyricLine> {
        if (lines.size < 2 || lines.any { it.isDuet }) return lines

        // 1. 优先直接从已解析行中检测角色前缀或独立角色标头
        detectAndApplyFromLines(lines)?.let { return it }

        // 2. 若 YRC 行本身不含角色前缀，尝试从同曲目 LRC 原文中提取角色时间段并映射
        if (!rawLrcForRoles.isNullOrBlank()) {
            val segments = extractSegmentsFromRawLrc(rawLrcForRoles)
            if (segments != null) {
                return applySegmentsByTimestamp(lines, segments)
            }
        }

        return lines
    }

    private fun detectAndApplyFromLines(lines: List<LyricLine>): List<LyricLine>? {
        val rawTexts = lines.map { line -> line.words.joinToString("") { it.word }.trim() }

        // 1a. 先尝试独立角色标头行（如单独一行 "男:" 后紧跟 <= 1000ms 的歌词行）
        val standaloneRoles = arrayOfNulls<String>(lines.size)
        for (i in lines.indices) {
            val match = STANDALONE_ROLE_LINE_REGEX.find(rawTexts[i]) ?: continue
            val role = normalizeSingerRole(match.groupValues[1].ifBlank { match.groupValues[2] }) ?: continue
            val nextStart = lines.getOrNull(i + 1)?.startTime ?: continue
            if (nextStart - lines[i].startTime in 0..1_000) {
                standaloneRoles[i] = role
            }
        }
        val distinctStandaloneSolo = standaloneRoles.filterNotNull().filterNot { it in CHORUS_LABELS }.distinct()
        if (distinctStandaloneSolo.size >= 2) {
            val roleIsDuet = buildRoleAlignmentMap(standaloneRoles.filterNotNull())
            val result = ArrayList<LyricLine>(lines.size)
            var activeRole: String? = null
            for (i in lines.indices) {
                val markerRole = standaloneRoles[i]
                if (markerRole != null) {
                    activeRole = markerRole
                    continue // 剥离独立角色标头行
                }
                val isDuet = activeRole?.let { roleIsDuet[it] } ?: false
                result.add(lines[i].copy(isDuet = isDuet))
            }
            return result.takeIf { it.any { line -> line.isDuet } }
        }

        // 1b. 再尝试行首角色前缀（如 "男：..."、"【周杰伦】..."）
        val linePrefixes = arrayOfNulls<Pair<String, Int>>(lines.size)
        for (i in lines.indices) {
            val text = rawTexts[i]
            val match = LINE_ROLE_PREFIX_REGEX.find(text) ?: continue
            // 排除整行只有冒号标签没有正文的条目
            if (match.range.last + 1 >= text.length) continue
            val role = normalizeSingerRole(match.groupValues[1].ifBlank { match.groupValues[2] }) ?: continue
            linePrefixes[i] = role to (match.range.last + 1)
        }
        val detectedRoles = linePrefixes.mapNotNull { it?.first }
        val distinctSolo = detectedRoles.filterNot { it in CHORUS_LABELS }.distinct()
        if (distinctSolo.size < 2) return null

        val roleIsDuet = buildRoleAlignmentMap(detectedRoles)
        val result = ArrayList<LyricLine>(lines.size)
        var activeRole: String? = null
        for (i in lines.indices) {
            val prefix = linePrefixes[i]
            val line = lines[i]
            if (prefix != null) {
                activeRole = prefix.first
                val strippedWords = stripPrefixFromWords(line.words, prefix.second)
                val isDuet = roleIsDuet[prefix.first] ?: false
                if (strippedWords.isNotEmpty()) {
                    result.add(line.copy(words = strippedWords, isDuet = isDuet))
                }
            } else {
                // 未标注前缀的续行/和声行沿用当前活跃角色
                val isDuet = activeRole?.let { roleIsDuet[it] } ?: false
                result.add(line.copy(isDuet = isDuet))
            }
        }
        return result.takeIf { it.any { line -> line.isDuet } }
    }

    private fun extractSegmentsFromRawLrc(rawLrc: String): List<TimedRoleSegment>? {
        val timedEntries = mutableListOf<Pair<Int, String>>()
        rawLrc.lineSequence().forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("{")) return@forEach
            val match = TIME_TAG_REGEX.find(trimmed) ?: return@forEach
            val min = match.groupValues[1].toIntOrNull() ?: return@forEach
            val sec = match.groupValues[2].toIntOrNull() ?: return@forEach
            val frac = match.groupValues[3]
            val ms = when (frac.length) {
                1 -> (frac.toIntOrNull() ?: 0) * 100
                2 -> (frac.toIntOrNull() ?: 0) * 10
                3 -> frac.toIntOrNull() ?: 0
                else -> 0
            }
            val timeMs = (min * 60 + sec) * 1000 + ms
            val text = trimmed.substring(match.range.last + 1).trim()
            if (text.isNotEmpty()) {
                timedEntries.add(timeMs to text)
            }
        }
        if (timedEntries.size < 2) return null
        timedEntries.sortBy { it.first }

        // 先尝试独立角色标头
        val standaloneAnchors = mutableListOf<Pair<Int, String>>()
        for (i in timedEntries.indices) {
            val (ts, text) = timedEntries[i]
            val match = STANDALONE_ROLE_LINE_REGEX.find(text) ?: continue
            val role = normalizeSingerRole(match.groupValues[1].ifBlank { match.groupValues[2] }) ?: continue
            val nextTs = timedEntries.getOrNull(i + 1)?.first ?: continue
            if (nextTs - ts in 0..1_000) {
                standaloneAnchors.add(nextTs to role)
            }
        }
        if (standaloneAnchors.map { it.second }.filterNot { it in CHORUS_LABELS }.distinct().size >= 2) {
            return buildTimedSegments(standaloneAnchors)
        }

        // 再尝试行首前缀
        val prefixAnchors = mutableListOf<Pair<Int, String>>()
        for ((ts, text) in timedEntries) {
            val match = LINE_ROLE_PREFIX_REGEX.find(text) ?: continue
            if (match.range.last + 1 >= text.length) continue
            val role = normalizeSingerRole(match.groupValues[1].ifBlank { match.groupValues[2] }) ?: continue
            prefixAnchors.add(ts to role)
        }
        if (prefixAnchors.map { it.second }.filterNot { it in CHORUS_LABELS }.distinct().size >= 2) {
            return buildTimedSegments(prefixAnchors)
        }
        return null
    }

    private fun buildTimedSegments(anchors: List<Pair<Int, String>>): List<TimedRoleSegment> {
        val compacted = mutableListOf<Pair<Int, String>>()
        for (anchor in anchors) {
            if (compacted.lastOrNull()?.second != anchor.second) {
                compacted.add(anchor)
            }
        }
        return compacted.mapIndexed { idx, (startMs, role) ->
            val endMs = compacted.getOrNull(idx + 1)?.first ?: Int.MAX_VALUE
            TimedRoleSegment(role = role, startMs = startMs, endMs = endMs)
        }
    }

    private fun applySegmentsByTimestamp(
        lines: List<LyricLine>,
        segments: List<TimedRoleSegment>
    ): List<LyricLine> {
        val roleIsDuet = buildRoleAlignmentMap(segments.map { it.role })
        val toleranceMs = 150
        return lines.mapNotNull { line ->
            val fullText = line.words.joinToString("") { it.word }.trim()
            if (STANDALONE_ROLE_LINE_REGEX.matches(fullText)) {
                val role = STANDALONE_ROLE_LINE_REGEX.find(fullText)?.let {
                    normalizeSingerRole(it.groupValues[1].ifBlank { it.groupValues[2] })
                }
                if (role != null) return@mapNotNull null
            }
            val seg = segments.firstOrNull { seg ->
                val lower = (seg.startMs - toleranceMs).coerceAtLeast(0)
                val upper = if (seg.endMs == Int.MAX_VALUE) Int.MAX_VALUE else (seg.endMs - toleranceMs)
                line.startTime in lower until upper
            }
            val isDuet = seg?.let { roleIsDuet[it.role] } ?: false
            line.copy(isDuet = isDuet)
        }
    }

    private fun buildRoleAlignmentMap(rolesInOrder: List<String>): Map<String, Boolean> {
        val map = mutableMapOf<String, Boolean>()
        var nextIsDuet = false
        for (role in rolesInOrder) {
            if (role in map) continue
            if (role in CHORUS_LABELS) {
                map[role] = false
            } else {
                map[role] = nextIsDuet
                nextIsDuet = !nextIsDuet
            }
        }
        return map
    }

    private fun normalizeSingerRole(rawLabel: String): String? {
        val role = rawLabel.trim().lowercase()
        if (role.isEmpty()) return null
        val parts = role.split(CREDIT_SEPARATOR_REGEX).filter { it.isNotEmpty() }
        if (parts.isNotEmpty() && parts.all { it.replace(" ", "") in CREDIT_LABELS }) {
            return null
        }
        return role
    }

    /**
     * 按前缀字符长度从逐字列表中剥离角色前缀（保留剩余所有逐字时间戳不变）。
     */
    private fun stripPrefixFromWords(words: List<LyricWord>, prefixLength: Int): List<LyricWord> {
        if (prefixLength <= 0 || words.isEmpty()) return words
        // 计算前导空白偏移（因为前缀正则是在 trim() 后的文本上匹配的）
        var leadingWhitespace = 0
        for (w in words) {
            var allBlank = true
            for (ch in w.word) {
                if (ch.isWhitespace()) {
                    leadingWhitespace++
                } else {
                    allBlank = false
                    break
                }
            }
            if (!allBlank) break
        }
        var remainingToDrop = leadingWhitespace + prefixLength
        val out = ArrayList<LyricWord>(words.size)
        for (w in words) {
            if (remainingToDrop <= 0) {
                out.add(w)
                continue
            }
            if (w.word.length <= remainingToDrop) {
                remainingToDrop -= w.word.length
            } else {
                val sliced = w.word.substring(remainingToDrop).trimStart()
                remainingToDrop = 0
                if (sliced.isNotEmpty()) {
                    out.add(w.copy(word = sliced))
                }
            }
        }
        return out
    }
}
