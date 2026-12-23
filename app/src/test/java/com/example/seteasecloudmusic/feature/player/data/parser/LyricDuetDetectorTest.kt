package com.example.seteasecloudmusic.feature.player.data.parser

import com.example.seteasecloudmusic.core.lyric.LyricLine
import com.example.seteasecloudmusic.core.lyric.LyricWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricDuetDetectorTest {

    @Test
    fun detectsChineseRolePrefixesStripsLabelsAndMapsChorusToStart() {
        val rawLrc = """
            [00:01.00]作词：方文山
            [00:02.00]作曲：周杰伦
            [00:10.00]男：天青色等烟雨
            [00:14.00]而我在等你
            [00:18.00]女：月色被打捞起
            [00:22.00]合：晕开了结局
        """.trimIndent()

        val parsed = LrcParser.parse(rawLrc)
        val result = LyricDuetDetector.applyDuetDetection(parsed, rawLrcForRoles = rawLrc)

        assertEquals(6, result.size)
        // 制作人员行不触发对唱也不剥离
        assertFalse(result[0].isDuet)
        assertFalse(result[1].isDuet)
        // 男（首歌手）左对齐且剥离前缀，后续无前缀续行沿用左对齐
        assertFalse(result[2].isDuet)
        assertEquals("天青色等烟雨", result[2].words.joinToString("") { it.word })
        assertFalse(result[3].isDuet)
        assertEquals("而我在等你", result[3].words.joinToString("") { it.word })
        // 女（第二歌手）右对齐且剥离前缀
        assertTrue(result[4].isDuet)
        assertEquals("月色被打捞起", result[4].words.joinToString("") { it.word })
        // 合（合唱）归左对齐且剥离前缀
        assertFalse(result[5].isDuet)
        assertEquals("晕开了结局", result[5].words.joinToString("") { it.word })
    }

    @Test
    fun ignoresCreditsOnlyLyricsWithoutFalseDuet() {
        val rawLrc = """
            [00:01.00]作词：林夕
            [00:02.00]作曲：陈辉阳
            [00:03.00]编曲：陈辉阳
            [00:04.00]混音：张三
            [00:10.00]十年之前
            [00:14.00]我不认识你
        """.trimIndent()

        val parsed = LrcParser.parse(rawLrc)
        val result = LyricDuetDetector.applyDuetDetection(parsed, rawLrcForRoles = rawLrc)

        assertTrue(result.none { it.isDuet })
        assertEquals("作词：林夕", result[0].words.joinToString("") { it.word })
    }

    @Test
    fun preservesYrcWordTimingsWhenStrippingBracketRolePrefix() {
        val yrcLines = listOf(
            LyricLine(
                startTime = 10_000,
                endTime = 12_000,
                words = listOf(
                    LyricWord("【周杰伦】", 10_000, 10_200),
                    LyricWord("你", 10_200, 10_600),
                    LyricWord("好", 10_600, 12_000)
                )
            ),
            LyricLine(
                startTime = 13_000,
                endTime = 15_000,
                words = listOf(
                    LyricWord("【温岚】世", 13_000, 13_800),
                    LyricWord("界", 13_800, 15_000)
                )
            )
        )

        val result = LyricDuetDetector.applyDuetDetection(yrcLines)
        assertEquals(2, result.size)
        assertFalse(result[0].isDuet)
        assertEquals(listOf("你", "好"), result[0].words.map { it.word })
        assertEquals(10_200, result[0].words.first().startTime)

        assertTrue(result[1].isDuet)
        assertEquals(listOf("世", "界"), result[1].words.map { it.word })
        assertEquals(13_000, result[1].words.first().startTime)
    }

    @Test
    fun mapsRolesFromRawLrcOntoCleanYrcByTimestamp() {
        val yrcLines = listOf(
            LyricLine(words = listOf(LyricWord("第一句", 10_050, 13_000)), startTime = 10_050, endTime = 13_000),
            LyricLine(words = listOf(LyricWord("第二句", 15_020, 18_000)), startTime = 15_020, endTime = 18_000),
            LyricLine(words = listOf(LyricWord("第三句", 20_000, 23_000)), startTime = 20_000, endTime = 23_000)
        )
        val rawLrc = """
            [00:10.00]A: 第一句
            [00:15.00]B: 第二句
            [00:20.00]A: 第三句
        """.trimIndent()

        val result = LyricDuetDetector.applyDuetDetection(yrcLines, rawLrcForRoles = rawLrc)
        assertEquals(3, result.size)
        assertFalse(result[0].isDuet)
        assertTrue(result[1].isDuet)
        assertFalse(result[2].isDuet)
    }

    @Test
    fun detectsStandaloneRoleHeaderLinesAndRemovesMarkers() {
        val rawLrc = """
            [00:10.00]男:
            [00:10.30]轻轻的风
            [00:15.00]女:
            [00:15.20]吹过窗前
        """.trimIndent()

        val parsed = LrcParser.parse(rawLrc)
        val result = LyricDuetDetector.applyDuetDetection(parsed, rawLrcForRoles = rawLrc)

        assertEquals(2, result.size)
        assertFalse(result[0].isDuet)
        assertEquals("轻轻的风", result[0].words.joinToString("") { it.word })
        assertTrue(result[1].isDuet)
        assertEquals("吹过窗前", result[1].words.joinToString("") { it.word })
    }
}
