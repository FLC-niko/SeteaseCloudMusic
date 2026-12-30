package com.example.seteasecloudmusic.feature.artist.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.classifyScreenLayoutMode

/**
 * 艺人详情页在四档 [ScreenLayoutMode] 下的专属排版参数。
 *
 * - [ScreenLayoutMode.TABLET_LANDSCAPE]：按可用视口高度反算 Hero 高度，让首屏「最新发行 + 歌曲排行」底部刚好落到屏底、不漏出下方专辑行，把更多垂直空间留给通栏艺人写真；
 * - [ScreenLayoutMode.TABLET_PORTRAIT]：拉高 Hero 高度至接近方图比例，保证人物头像完整呈现并将下方内容顺延下移；
 * - [ScreenLayoutMode.PHONE_LANDSCAPE]：套用平板横排结构并按矮屏收敛高度；
 * - [ScreenLayoutMode.COMPACT_PORTRAIT]：采用手机竖屏通栏头图 + 半透明「最新发行」焦点卡片 + 纵列「歌曲排行」。
 */
@Immutable
internal data class ArtistLayoutMetrics(
    val mode: ScreenLayoutMode,
    val useWideShowcaseLayout: Boolean,
    val horizontalPadding: Dp,
    val sectionGap: Dp,
    val heroHeight: Dp,
    val heroTitleFontSize: TextUnit,
    val heroTitleLineHeight: TextUnit,
    val playButtonSize: Dp,
    val topRowGap: Dp,
    val latestReleaseWeight: Float,
    val topSongsWeight: Float,
    val latestReleaseCoverSize: Dp,
    val topSongsRowsPerColumn: Int,
    val topSongsColumnWidth: Dp,
    val topSongsTrackCoverSize: Dp,
    val albumCardWidth: Dp,
    val releaseSheetGridColumns: Int
)

internal fun computeArtistLayoutMetrics(
    contentWidth: Dp,
    contentHeight: Dp
): ArtistLayoutMetrics {
    val safeW = contentWidth.coerceAtLeast(1.dp)
    val safeH = contentHeight.coerceAtLeast(1.dp)
    val mode = classifyScreenLayoutMode(safeW, safeH)

    return when (mode) {
        ScreenLayoutMode.TABLET_LANDSCAPE -> {
            val sectionGap = 20.dp
            val trackCoverSize = 48.dp
            // 首排（标题 36dp + 间距 10dp + 3 行单曲约 182dp）总高约 228dp，预留 14dp 贴近屏底
            val firstRowHeight = 46.dp + (trackCoverSize + 12.dp) * 3 + 2.dp
            val fittedHeroHeight = (safeH - firstRowHeight - sectionGap - 14.dp)
                .coerceIn(300.dp, safeH * 0.74f)

            ArtistLayoutMetrics(
                mode = mode,
                useWideShowcaseLayout = true,
                horizontalPadding = 28.dp,
                sectionGap = sectionGap,
                heroHeight = fittedHeroHeight,
                heroTitleFontSize = 36.sp,
                heroTitleLineHeight = 42.sp,
                playButtonSize = 64.dp,
                topRowGap = 28.dp,
                latestReleaseWeight = 0.38f,
                topSongsWeight = 0.62f,
                latestReleaseCoverSize = if (safeW >= 1000.dp) 156.dp else 140.dp,
                topSongsRowsPerColumn = 3,
                topSongsColumnWidth = if (safeW >= 1000.dp) 320.dp else 284.dp,
                topSongsTrackCoverSize = trackCoverSize,
                albumCardWidth = if (safeW >= 1000.dp) 176.dp else 160.dp,
                releaseSheetGridColumns = if (safeW >= 920.dp) 4 else 3
            )
        }

        ScreenLayoutMode.TABLET_PORTRAIT -> {
            val sectionGap = 24.dp
            val trackCoverSize = 48.dp
            val firstRowHeight = 46.dp + (trackCoverSize + 12.dp) * 3 + 2.dp
            // 平板竖屏优先保证通栏方图/人像完整（约 0.90 屏宽），同时保证首排最新发行与歌曲排行仍在首屏内
            val portraitTargetHero = minOf(
                safeW * 0.90f,
                safeH - firstRowHeight - sectionGap - 18.dp
            ).coerceIn(440.dp, 760.dp)

            ArtistLayoutMetrics(
                mode = mode,
                useWideShowcaseLayout = true,
                horizontalPadding = 24.dp,
                sectionGap = sectionGap,
                heroHeight = portraitTargetHero,
                heroTitleFontSize = 36.sp,
                heroTitleLineHeight = 42.sp,
                playButtonSize = 64.dp,
                topRowGap = 22.dp,
                latestReleaseWeight = 0.45f,
                topSongsWeight = 0.55f,
                latestReleaseCoverSize = 136.dp,
                topSongsRowsPerColumn = 3,
                topSongsColumnWidth = 288.dp,
                topSongsTrackCoverSize = trackCoverSize,
                albumCardWidth = 168.dp,
                releaseSheetGridColumns = 3
            )
        }

        ScreenLayoutMode.PHONE_LANDSCAPE -> ArtistLayoutMetrics(
            mode = mode,
            useWideShowcaseLayout = true,
            horizontalPadding = 20.dp,
            sectionGap = 18.dp,
            heroHeight = (safeH * 0.58f).coerceIn(200.dp, 280.dp),
            heroTitleFontSize = 30.sp,
            heroTitleLineHeight = 36.sp,
            playButtonSize = 54.dp,
            topRowGap = 20.dp,
            latestReleaseWeight = 0.42f,
            topSongsWeight = 0.58f,
            latestReleaseCoverSize = 108.dp,
            topSongsRowsPerColumn = 3,
            topSongsColumnWidth = 264.dp,
            topSongsTrackCoverSize = 42.dp,
            albumCardWidth = 144.dp,
            releaseSheetGridColumns = 3
        )

        ScreenLayoutMode.COMPACT_PORTRAIT -> ArtistLayoutMetrics(
            mode = mode,
            useWideShowcaseLayout = false,
            horizontalPadding = 20.dp,
            sectionGap = 24.dp,
            heroHeight = (safeH * 0.48f).coerceIn(320.dp, 440.dp),
            heroTitleFontSize = 32.sp,
            heroTitleLineHeight = 38.sp,
            playButtonSize = 62.dp,
            topRowGap = 16.dp,
            latestReleaseWeight = 1f,
            topSongsWeight = 1f,
            latestReleaseCoverSize = 84.dp,
            topSongsRowsPerColumn = 5,
            topSongsColumnWidth = 0.dp,
            topSongsTrackCoverSize = 48.dp,
            albumCardWidth = 156.dp,
            releaseSheetGridColumns = 2
        )
    }
}
