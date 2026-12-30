package com.example.seteasecloudmusic.feature.artist.presentation

import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveModalSheet
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppleMusicCutoutPlayCircle
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistFavoritePlaylist
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSummary
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import java.util.Calendar
import java.util.Locale

// 歌手页主题适配颜色（供主页面与区块复用）
internal val ArtistPrimaryText: Color
    @Composable
    get() = if (AppTheme.isDark) Color.White else Color(0xFF111111)
internal val ArtistSecondaryText: Color
    @Composable
    get() = if (AppTheme.isDark) Color(0xA6FFFFFF) else Color.Black.copy(alpha = 0.56f)
internal val ArtistCardSurface: Color
    @Composable
    get() = if (AppTheme.isDark) Color(0x1CFFFFFF) else Color.White.copy(alpha = 0.55f)
internal val ArtistCardBorder: Color
    @Composable
    get() = if (AppTheme.isDark) Color(0x22FFFFFF) else Color.Black.copy(alpha = 0.08f)
internal val ArtistDividerColor: Color
    @Composable
    get() = if (AppTheme.isDark) Color(0x18FFFFFF) else Color.Black.copy(alpha = 0.08f)
internal val ArtistSubtleSurface: Color
    @Composable
    get() = if (AppTheme.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
internal val ArtistPillSurface: Color
    @Composable
    get() = if (AppTheme.isDark) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.08f)
internal val ArtistAccentRed: Color
    @Composable
    get() = AppTheme.colors.accent

/**
 * 统一单层通栏写真背景：
 * 静止时展示完整高清人物写真（偏上对齐防止裁掉头顶），随列表上滑在 GPU 侧平滑交叉过渡到预模糊图与纯氛围色，
 * 底部恒定使用 Smoothstep 溶入 [ambientDarkColor]，从结构上彻底消除上滑时的横线接缝与色差冲突。
 */
@Composable
internal fun ArtistUnifiedHeroBackdrop(
    artistCoverUrl: String?,
    heroHeight: Dp,
    ambientDarkColor: Color,
    isDark: Boolean,
    blurProgressProvider: () -> Float,
    fadeToSolidProgressProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    val portraitAlignment = remember { BiasAlignment(0f, -0.45f) }
    val smoothBottomScrimBrush = remember(ambientDarkColor) {
        buildSmoothHeroScrimBrush(ambientDarkColor)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clipToBounds()
    ) {
        if (!artistCoverUrl.isNullOrBlank()) {
            // 1. 清晰原图（随滚动淡出）
            AsyncImage(
                model = artistCoverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = portraitAlignment,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val fade = fadeToSolidProgressProvider().coerceIn(0f, 1f)
                        val blur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            blurProgressProvider().coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        alpha = (1f - blur) * (1f - fade)
                    }
            )

            // 2. 预模糊柔和底图（恒定模糊半径零逐帧重分配，随滚动淡入后再渐溶入纯氛围底色）
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AsyncImage(
                    model = artistCoverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = portraitAlignment,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(44.dp, BlurredEdgeTreatment.Unbounded)
                        .graphicsLayer {
                            val blur = blurProgressProvider().coerceIn(0f, 1f)
                            val fade = fadeToSolidProgressProvider().coerceIn(0f, 1f)
                            alpha = blur * (1f - fade)
                        }
                )
            }
        }

        // 3. 顶部状态栏与返回按钮可读性保护渐变
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .align(Alignment.TopCenter)
                .graphicsLayer {
                    alpha = 1f - fadeToSolidProgressProvider().coerceIn(0f, 1f)
                }
                .background(
                    Brush.verticalGradient(
                        0.0f to if (isDark) Color.Black.copy(alpha = 0.28f) else ambientDarkColor.copy(alpha = 0.42f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // 4. 底部 Smoothstep 曲线垂直溶色遮罩，确保底边与页面纯氛围底色 100% 无缝衔接
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush = smoothBottomScrimBrush)
        )
    }
}

/**
 * Hero 前景交互容器（透明底，覆盖在 [ArtistUnifiedHeroBackdrop] 之上）：
 * 仅展示居中艺人大名与单枚空心镂空白色圆形播放键。
 */
@Composable
internal fun ArtistHeroForeground(
    artistName: String,
    metrics: ArtistLayoutMetrics,
    hasSongs: Boolean,
    onPlayHot50: () -> Unit,
    isDark: Boolean = AppTheme.isDark,
    titleAlphaProvider: () -> Float = { 1f },
    onHeroTitleMetricsChanged: ((centerOffsetFromTopPx: Float) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null
) {
    val coordsHolder = remember { arrayOfNulls<LayoutCoordinates>(2) }
    val reportTitleMetrics = {
        val root = coordsHolder[0]
        val title = coordsHolder[1]
        if (root != null && title != null && root.isAttached && title.isAttached) {
            val topY = root.localPositionOf(title, Offset.Zero).y
            onHeroTitleMetricsChanged?.invoke(topY + title.size.height / 2f)
        }
    }

    val playInteractionSource = remember { MutableInteractionSource() }
    val isPlayPressed by playInteractionSource.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 650f),
        label = "artistPlayButtonScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(metrics.heroHeight)
            .let { base ->
                if (onHeroTitleMetricsChanged != null) {
                    base.onGloballyPositioned { coords ->
                        coordsHolder[0] = coords
                        reportTitleMetrics()
                    }
                } else {
                    base
                }
            }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    horizontal = metrics.horizontalPadding,
                    vertical = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 10.dp else 16.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 10.dp else 14.dp
            )
        ) {
            Text(
                text = artistName.ifBlank { "未知艺人" },
                color = ArtistPrimaryText,
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    fontSize = metrics.heroTitleFontSize,
                    lineHeight = metrics.heroTitleLineHeight,
                    letterSpacing = (-0.5).sp,
                    textAlign = TextAlign.Center,
                    shadow = if (isDark) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.28f),
                            offset = Offset(0f, 2f),
                            blurRadius = 12f
                        )
                    } else null
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = if (onTitleLineCount != null) {
                    { result -> onTitleLineCount(result.lineCount) }
                } else {
                    null
                },
                modifier = Modifier
                    .graphicsLayer { alpha = titleAlphaProvider() }
                    .let { base ->
                        if (onHeroTitleMetricsChanged != null) {
                            base.onGloballyPositioned { coords ->
                                coordsHolder[1] = coords
                                reportTitleMetrics()
                            }
                        } else {
                            base
                        }
                    }
            )

            // 单枚居中白色圆形播放键，中央圆角三角透明镂空透出底层氛围色
            Box(
                modifier = Modifier
                    .size(metrics.playButtonSize)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f),
                        spotColor = Color.Black.copy(alpha = 0.16f),
                        clip = false
                    )
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = playInteractionSource,
                        indication = null,
                        enabled = hasSongs,
                        onClick = onPlayHot50
                    )
            ) {
                AppleMusicCutoutPlayCircle(
                    modifier = Modifier.fillMaxSize(),
                    circleColor = Color.White,
                    borderColor = if (isDark) null else Color.Black.copy(alpha = 0.06f)
                )
            }
        }
    }
}

/**
 * 构建基于 Smoothstep 三次缓动的底部垂直渐变遮罩，消除渐变起止处色带断层。
 */
internal fun buildSmoothHeroScrimBrush(ambientColor: Color): Brush {
    val startPos = 0.34f
    val endPos = 0.96f
    val steps = 12
    val stops = Array(steps + 2) { index ->
        when (index) {
            0 -> 0.00f to Color.Transparent
            steps + 1 -> 1.00f to ambientColor
            else -> {
                val t = (index - 1).toFloat() / (steps - 1).toFloat()
                val eased = t * t * (3f - 2f * t)
                val pos = startPos + (endPos - startPos) * t
                pos to ambientColor.copy(alpha = eased)
            }
        }
    }
    return Brush.verticalGradient(colorStops = stops)
}

/**
 * 平板横竖屏 & 手机横屏专属上排双栏：左侧「最新发行」+ 右侧「歌曲排行 >」（3 行一列可横向滑动）。
 */
@Composable
internal fun WideLatestAndTopSongsRow(
    latestRelease: ArtistAlbum?,
    songs: List<Track>,
    publishYears: Map<Long, Int>,
    metrics: ArtistLayoutMetrics,
    isSongsLoadingMore: Boolean,
    onLatestReleaseClick: (ArtistAlbum) -> Unit,
    onMoreSongsClick: () -> Unit,
    onSongClick: (Track) -> Unit,
    onMoreTrackClick: (Track) -> Unit
) {
    val headerFontSize = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 19.sp else 22.sp
    val songColumns = remember(songs, metrics.topSongsRowsPerColumn) {
        songs.take(15).chunked(metrics.topSongsRowsPerColumn)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = metrics.horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(metrics.topRowGap),
        verticalAlignment = Alignment.Top
    ) {
        if (latestRelease != null) {
            Column(
                modifier = Modifier.weight(metrics.latestReleaseWeight),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArtistSectionHeader(
                    title = "最新发行",
                    showChevron = false,
                    isLoadingMore = false,
                    onClick = null,
                    horizontalPadding = 0.dp,
                    fontSize = headerFontSize
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyClickable(
                            pressedScale = BouncyClickableDefaults.CardPressedScale,
                            onClick = { onLatestReleaseClick(latestRelease) }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 12.dp else 14.dp
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .size(metrics.latestReleaseCoverSize)
                            .squircleClip(14.dp)
                            .background(ArtistCardSurface)
                            .squircleBorder(0.5.dp, ArtistCardBorder, 14.dp)
                    ) {
                        AsyncImage(
                            model = latestRelease.coverUrl.toCoverThumbnailUrl(360),
                            contentDescription = latestRelease.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val dateText = remember(latestRelease.publishTimeMs, latestRelease.publishYear) {
                            formatReleaseDate(latestRelease)
                        }
                        if (dateText != null) {
                            Text(
                                text = dateText,
                                color = ArtistSecondaryText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = latestRelease.title,
                            color = ArtistPrimaryText,
                            fontSize = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 14.sp else 15.sp,
                            lineHeight = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 19.sp else 21.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        val countText = remember(latestRelease.trackCount, latestRelease.rawType) {
                            formatReleaseTrackCount(latestRelease)
                        }
                        if (countText != null) {
                            Text(
                                text = countText,
                                color = ArtistSecondaryText,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(if (latestRelease != null) metrics.topSongsWeight else 1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ArtistSectionHeader(
                title = "歌曲排行",
                showChevron = songs.isNotEmpty(),
                isLoadingMore = isSongsLoadingMore,
                onClick = if (songs.isNotEmpty()) onMoreSongsClick else null,
                horizontalPadding = 0.dp,
                fontSize = headerFontSize
            )

            if (songColumns.isEmpty()) {
                Text(
                    text = "暂无热门歌曲",
                    color = ArtistSecondaryText,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyRow(
                    contentPadding = PaddingValues(end = metrics.horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(
                        if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 14.dp else 20.dp
                    )
                ) {
                    items(
                        items = songColumns,
                        key = { col -> col.first().id }
                    ) { columnSongs ->
                        Column(modifier = Modifier.width(metrics.topSongsColumnWidth)) {
                            columnSongs.forEachIndexed { idx, song ->
                                ArtistTrackRow(
                                    track = song,
                                    publishYear = publishYears[song.id],
                                    onClick = { onSongClick(song) },
                                    onMoreClick = { onMoreTrackClick(song) },
                                    coverSize = metrics.topSongsTrackCoverSize,
                                    horizontalStartPadding = 0.dp,
                                    horizontalEndPadding = 0.dp,
                                    verticalPadding = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 5.dp else 6.dp
                                )
                                if (idx < columnSongs.lastIndex) {
                                    HorizontalDivider(
                                        color = ArtistDividerColor,
                                        thickness = 0.5.dp,
                                        modifier = Modifier.padding(start = metrics.topSongsTrackCoverSize + 12.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 手机竖屏专属：Hero 下方的通透磨砂「最新发行」焦点卡片（参照 Apple Music iOS 艺人页）。
 */
@Composable
internal fun CompactLatestReleaseCard(
    album: ArtistAlbum,
    horizontalPadding: Dp,
    onClick: () -> Unit
) {
    val isDark = AppTheme.isDark
    val cardBg = if (isDark) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.22f)
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.38f)
    val dateText = remember(album.publishTimeMs, album.publishYear) {
        formatReleaseDate(album)
    }
    val countText = remember(album.trackCount, album.rawType) {
        formatReleaseTrackCount(album)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = onClick
            )
            .squircleClip(20.dp)
            .background(cardBg)
            .squircleBorder(0.5.dp, cardBorder, 20.dp)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .squircleClip(12.dp)
                .background(ArtistSubtleSurface)
                .squircleBorder(0.5.dp, ArtistCardBorder, 12.dp)
        ) {
            AsyncImage(
                model = album.coverUrl.toCoverThumbnailUrl(260),
                contentDescription = album.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (dateText != null) {
                Text(
                    text = dateText,
                    color = ArtistSecondaryText,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = album.title,
                color = ArtistPrimaryText,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (countText != null) {
                Text(
                    text = countText,
                    color = ArtistSecondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ArtistSectionHeader(
    title: String,
    showChevron: Boolean,
    isLoadingMore: Boolean,
    onClick: (() -> Unit)?,
    horizontalPadding: Dp = 20.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 22.sp
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = horizontalPadding, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = ArtistPrimaryText,
            fontSize = fontSize,
            lineHeight = (fontSize.value + 6f).sp,
            letterSpacing = (-0.3).sp,
            fontWeight = FontWeight.Bold
        )
        if (showChevron) {
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = MiuixIcons.ChevronForward,
                contentDescription = "查看更多",
                tint = ArtistSecondaryText,
                modifier = Modifier.size(22.dp)
            )
        }
        if (isLoadingMore) {
            Spacer(modifier = Modifier.width(8.dp))
            AppLoadingIndicator(
                color = ArtistPrimaryText,
                strokeWidth = 1.8.dp,
                size = 14.dp
            )
        }
    }
}

@Composable
internal fun HotSongsSection(
    songs: List<Track>,
    publishYears: Map<Long, Int>,
    horizontalPadding: Dp,
    onSongClick: (Track) -> Unit,
    onMoreClick: (Track) -> Unit
) {
    if (songs.isEmpty()) {
        EmptySectionHint(text = "暂无热门歌曲", horizontalPadding = horizontalPadding)
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        songs.forEachIndexed { index, song ->
            ArtistTrackRow(
                track = song,
                publishYear = publishYears[song.id],
                onClick = { onSongClick(song) },
                onMoreClick = { onMoreClick(song) },
                horizontalStartPadding = horizontalPadding,
                horizontalEndPadding = (horizontalPadding - 12.dp).coerceAtLeast(4.dp)
            )
            if (index < songs.lastIndex) {
                HorizontalDivider(
                    color = ArtistDividerColor,
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = horizontalPadding + 60.dp, end = horizontalPadding)
                )
            }
        }
    }
}

@Composable
internal fun ArtistTrackRow(
    track: Track,
    publishYear: Int?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    coverSize: Dp = 48.dp,
    horizontalStartPadding: Dp = 20.dp,
    horizontalEndPadding: Dp = 8.dp,
    verticalPadding: Dp = 8.dp
) {
    val subtitle = remember(track, publishYear) {
        val albumTitle = track.album.title.takeIf { it.isNotBlank() && it != "Unknown Album" }
        val artistText = track.artists.joinToString(" / ") { it.name }
        when {
            albumTitle != null && publishYear != null -> "$albumTitle · ${publishYear}年"
            albumTitle != null -> albumTitle
            artistText.isNotBlank() -> artistText
            else -> "未知专辑"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                start = horizontalStartPadding,
                end = horizontalEndPadding,
                top = verticalPadding,
                bottom = verticalPadding
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(coverSize)
                .squircleClip(10.dp)
                .background(ArtistCardSurface)
        ) {
            AsyncImage(
                model = (track.coverUrl ?: track.album.coverUrl).toCoverThumbnailUrl(180),
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = ArtistPrimaryText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = ArtistSecondaryText,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onMoreClick) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = "更多操作",
                tint = ArtistSecondaryText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun ReleaseShelfSection(
    albums: List<ArtistAlbum>,
    cardWidth: Dp,
    horizontalPadding: Dp,
    emptyHint: String = "暂无专辑",
    onAlbumClick: (ArtistAlbum) -> Unit
) {
    if (albums.isEmpty()) {
        EmptySectionHint(text = emptyHint, horizontalPadding = horizontalPadding)
        return
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(items = albums, key = { it.id }) { album ->
            AlbumCard(
                album = album,
                modifier = Modifier.width(cardWidth),
                onClick = { onAlbumClick(album) }
            )
        }
    }
}

@Composable
internal fun AlbumCard(
    album: ArtistAlbum,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.bouncyClickable(
            pressedScale = BouncyClickableDefaults.CardPressedScale,
            onClick = onClick
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .squircleClip(12.dp)
                .background(ArtistCardSurface)
                .squircleBorder(0.5.dp, ArtistCardBorder, 12.dp)
        ) {
            AsyncImage(
                model = album.coverUrl.toCoverThumbnailUrl(360),
                contentDescription = album.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = album.title,
            color = ArtistPrimaryText,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.publishYear?.toString() ?: "未知年份",
            color = ArtistSecondaryText,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ArtistFavoritesSection(
    playlists: List<ArtistFavoritePlaylist>,
    cardWidth: Dp,
    horizontalPadding: Dp,
    onPlaylistClick: (ArtistFavoritePlaylist) -> Unit
) {
    if (playlists.isEmpty()) return

    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(items = playlists, key = { it.id }) { playlist ->
            val displayTitle = if (playlist.isLikedPlaylist) "TA 喜欢的音乐" else playlist.name
            val subtitle = "${playlist.trackCount}首 · ${formatPlayCount(playlist.playCount)}播放"
            Column(
                modifier = Modifier
                    .width(cardWidth)
                    .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                        onPlaylistClick(playlist)
                    }
            ) {
                Box(
                    modifier = Modifier
                        .size(cardWidth)
                        .squircleClip(12.dp)
                        .background(ArtistCardSurface)
                        .squircleBorder(0.5.dp, ArtistCardBorder, 12.dp)
                ) {
                    AsyncImage(
                        model = playlist.coverUrl.toCoverThumbnailUrl(320),
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (playlist.isLikedPlaylist) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_heart_filled),
                                contentDescription = null,
                                tint = ArtistAccentRed,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "红心精选",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = displayTitle,
                    color = ArtistPrimaryText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = ArtistSecondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 相似艺人横向卡片列表（圆形头像 + 艺人名 + 副标 + 底部胶囊入口）。
 */
@Composable
internal fun SimilarArtistsCardSection(
    artists: List<ArtistSummary>,
    horizontalPadding: Dp,
    onArtistClick: (ArtistSummary) -> Unit
) {
    if (artists.isEmpty()) {
        EmptySectionHint(text = "暂无更多艺人", horizontalPadding = horizontalPadding)
        return
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items = artists, key = { it.id }) { artist ->
            Column(
                modifier = Modifier
                    .width(142.dp)
                    .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                        onArtistClick(artist)
                    }
                    .squircleClip(18.dp)
                    .background(ArtistCardSurface)
                    .squircleBorder(0.5.dp, ArtistCardBorder, 18.dp)
                    .padding(horizontal = 12.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .background(ArtistSubtleSurface)
                        .border(0.75.dp, ArtistCardBorder, CircleShape)
                ) {
                    AsyncImage(
                        model = artist.coverUrl.toCoverThumbnailUrl(200),
                        contentDescription = artist.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = artist.name,
                    color = ArtistPrimaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = artist.subtitle?.takeIf { it.isNotBlank() } ?: "歌手",
                    color = ArtistSecondaryText,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(ArtistPillSurface)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "进入主页",
                        color = ArtistPrimaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

/**
 * 页面底部百科区块：默认仅展示前 8 行，超出部分支持点击展开/收起。
 */
@Composable
internal fun DescriptionSection(
    uiState: ArtistDetailUiState,
    horizontalPadding: Dp = 20.dp
) {
    val description = uiState.description ?: return
    val isDark = AppTheme.isDark
    val primaryColor = ArtistPrimaryText
    val briefColor = if (isDark) Color.White.copy(alpha = 0.76f) else Color.Black.copy(alpha = 0.72f)
    val contentColor = if (isDark) Color.White.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.68f)
    val wikiText = remember(description, primaryColor, briefColor, contentColor) {
        buildArtistWikiAnnotatedString(description, primaryColor, briefColor, contentColor)
    }

    if (wikiText.isEmpty()) return

    var expanded by remember(uiState.artistId) { mutableStateOf(false) }
    var canExpand by remember(uiState.artistId, wikiText) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "关于 ${uiState.artistName.ifBlank { "艺人" }}",
            color = ArtistPrimaryText,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.3).sp
        )

        Text(
            text = wikiText,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 8,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { result ->
                if (!expanded) {
                    canExpand = result.hasVisualOverflow
                }
            }
        )

        if (canExpand || expanded) {
            Text(
                text = if (expanded) "收起" else "展开全部",
                color = if (isDark) Color.White.copy(alpha = 0.90f) else Color(0xFF111111),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .squircleClip(8.dp)
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

/**
 * 分类发行「查看全部」网格弹窗（支持专辑 / 单曲与 EP / 现场专辑与加载更多）。
 */
@Composable
internal fun ArtistReleaseGridSheet(
    title: String,
    artistName: String,
    albums: List<ArtistAlbum>,
    gridColumns: Int,
    hasMore: Boolean,
    isLoadingMore: Boolean,
    containerColor: Color,
    onDismiss: () -> Unit,
    onLoadMore: () -> Unit,
    onAlbumClick: (ArtistAlbum) -> Unit
) {
    AdaptiveModalSheet(
        onDismissRequest = onDismiss,
        containerColor = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = title,
                        color = ArtistPrimaryText,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = artistName,
                        color = ArtistSecondaryText,
                        fontSize = 13.sp
                    )
                }
                if (hasMore) {
                    Text(
                        text = if (isLoadingMore) "加载中..." else "加载更多",
                        color = ArtistPrimaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(ArtistCardSurface)
                            .clickable(enabled = !isLoadingMore, onClick = onLoadMore)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            HorizontalDivider(color = ArtistDividerColor, thickness = 0.5.dp)

            LazyVerticalGrid(
                columns = GridCells.Fixed(gridColumns.coerceAtLeast(2)),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(items = albums, key = { it.id }) { album ->
                    AlbumCard(
                        album = album,
                        onClick = { onAlbumClick(album) }
                    )
                }
            }
        }
    }
}

@Composable
internal fun EmptySectionHint(
    text: String,
    horizontalPadding: Dp = 20.dp
) {
    Text(
        text = text,
        color = ArtistSecondaryText,
        fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 4.dp)
    )
}

private fun buildArtistWikiAnnotatedString(
    description: com.example.seteasecloudmusic.feature.artist.domain.model.ArtistDescription,
    primaryColor: Color,
    briefColor: Color,
    contentColor: Color
) = buildAnnotatedString {
    var hasPrevious = false
    if (description.brief.isNotBlank()) {
        withStyle(SpanStyle(color = briefColor)) {
            append(description.brief)
        }
        hasPrevious = true
    }
    description.sections.forEach { section ->
        if (section.content.isBlank() && section.title.isBlank()) return@forEach
        if (hasPrevious) {
            append("\n\n")
        }
        if (section.title.isNotBlank()) {
            withStyle(
                SpanStyle(
                    color = primaryColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(section.title)
            }
            if (section.content.isNotBlank()) {
                append("\n")
            }
        }
        if (section.content.isNotBlank()) {
            withStyle(SpanStyle(color = contentColor)) {
                append(section.content)
            }
        }
        hasPrevious = true
    }
}

internal fun formatReleaseDate(album: ArtistAlbum): String? {
    val ts = album.publishTimeMs
    if (ts != null && ts > 0L) {
        val cal = Calendar.getInstance().apply { timeInMillis = ts }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return "${year}年${month}月${day}日"
    }
    return album.publishYear?.takeIf { it > 0 }?.let { "${it}年" }
}

internal fun formatReleaseTrackCount(album: ArtistAlbum): String? {
    val count = album.trackCount?.takeIf { it > 0 }
    return when {
        count != null -> "$count 首歌可用"
        !album.rawType.isNullOrBlank() -> album.rawType
        else -> null
    }
}

private fun formatPlayCount(count: Long): String {
    return when {
        count >= 100_000_000L -> String.format(Locale.US, "%.1f亿", count / 100_000_000.0)
        count >= 10_000L -> String.format(Locale.US, "%.1f万", count / 10_000.0)
        else -> count.toString()
    }
}
