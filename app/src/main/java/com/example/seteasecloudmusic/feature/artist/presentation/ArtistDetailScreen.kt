package com.example.seteasecloudmusic.feature.artist.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import com.example.seteasecloudmusic.core.ui.adaptive.LocalContentBottomPadding
import com.example.seteasecloudmusic.core.ui.adaptive.PredictiveBackMotion
import com.example.seteasecloudmusic.core.ui.adaptive.ScreenLayoutMode
import com.example.seteasecloudmusic.core.ui.adaptive.horizontalCutoutSafePadding
import com.example.seteasecloudmusic.core.ui.adaptive.rememberDeviceCornerRadius
import com.example.seteasecloudmusic.core.ui.adaptive.safeTopBarPadding
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.HorizontalSlideOverlayContainer
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassCircleButton
import com.example.seteasecloudmusic.core.ui.components.ProgressiveTopBlur
import com.example.seteasecloudmusic.core.ui.components.verticalElasticOverscroll
import com.example.seteasecloudmusic.core.ui.navigation.LocalNavigationScrollState
import com.example.seteasecloudmusic.core.ui.navigation.toNavigationViewport
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistAlbum
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistFavoritePlaylist
import com.example.seteasecloudmusic.feature.artist.domain.model.ArtistSummary
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailScreen
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailStyle
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import kotlin.math.roundToInt

private data class ArtistNavTarget(
    val id: Long,
    val name: String,
    val coverUrl: String?
)

private enum class ReleaseSheetType(val title: String) {
    ALBUMS("专辑"),
    SINGLES_AND_EPS("单曲与 EP"),
    LIVE_ALBUMS("现场专辑")
}

/**
 * 歌手详情页路由入口，维护页面内相似歌手跳转返回栈并绑定 ViewModel。
 */
@Composable
fun ArtistDetailRoute(
    artistId: Long,
    artistName: String,
    artistCoverUrl: String?,
    onClose: () -> Unit,
    backHandlerEnabled: Boolean = true,
    viewModel: ArtistDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var artistStack by remember(artistId) {
        mutableStateOf(listOf(ArtistNavTarget(artistId, artistName, artistCoverUrl)))
    }
    val currentTarget = artistStack.last()
    val listState = rememberLazyListState()

    LaunchedEffect(currentTarget.id) {
        listState.scrollToItem(0)
        viewModel.loadArtist(
            artistId = currentTarget.id,
            fallbackName = currentTarget.name,
            fallbackCoverUrl = currentTarget.coverUrl
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.onClosePlaylistDetail()
        }
    }

    val handleBack: () -> Unit = {
        if (artistStack.size > 1) {
            artistStack = artistStack.dropLast(1)
        } else {
            onClose()
        }
    }

    val effectiveUiState = if (uiState.artistId == currentTarget.id) {
        uiState
    } else {
        ArtistDetailUiState(
            artistId = currentTarget.id,
            artistName = currentTarget.name,
            artistCoverUrl = currentTarget.coverUrl,
            isLoading = true
        )
    }

    ArtistDetailScreen(
        uiState = effectiveUiState,
        onClose = handleBack,
        backHandlerEnabled = backHandlerEnabled,
        onPlayFirstSong = viewModel::onPlayFirstSongClick,
        onSongClick = viewModel::onSongClick,
        onMoreSongsClick = viewModel::onOpenHotSongsPlaylistClick,
        onMoreAlbumsClick = viewModel::onLoadMoreReleasesClick,
        onMoreSimilarArtistsClick = viewModel::onLoadAllSimilarArtistsClick,
        onAlbumClick = viewModel::onAlbumClick,
        onFavoritePlaylistClick = viewModel::onFavoritePlaylistClick,
        onClosePlaylistDetail = viewModel::onClosePlaylistDetail,
        onArtistClick = { artist ->
            if (artist.id > 0L && artist.id != currentTarget.id) {
                artistStack = artistStack + ArtistNavTarget(
                    id = artist.id,
                    name = artist.name,
                    coverUrl = artist.coverUrl
                )
            }
        },
        onPlayDetailTrack = viewModel::onPlayTrackInDetail,
        onPlayTrackList = viewModel::onPlayTrackList,
        listState = listState
    )
}

/**
 * 歌手详情页主界面。
 * - 平板横屏 / 平板竖屏 / 手机横屏：全幅沉浸写真 + 居中操作栏 + 「最新发行」与「歌曲排行（3 行横滑列）」并排 + 下方分类发行货架；
 * - 手机竖屏：全幅沉浸写真 + 居中操作栏 + 半透明「最新发行」焦点卡片 + 「歌曲排行」纵列 + 下方分类发行货架；
 * 均支持滚动氛围模糊过渡、顶栏艺人大名连续吸附动效与内嵌歌单/专辑详情覆盖层。
 */
@Composable
fun ArtistDetailScreen(
    uiState: ArtistDetailUiState,
    onClose: () -> Unit,
    onPlayFirstSong: () -> Unit,
    onSongClick: (Track) -> Unit,
    onMoreSongsClick: () -> Unit,
    onMoreAlbumsClick: () -> Unit,
    onMoreSimilarArtistsClick: () -> Unit,
    backHandlerEnabled: Boolean = true,
    onAlbumClick: (ArtistAlbum) -> Unit = {},
    onFavoritePlaylistClick: (ArtistFavoritePlaylist) -> Unit = {},
    onClosePlaylistDetail: () -> Unit = {},
    onArtistClick: (ArtistSummary) -> Unit = {},
    onPlayTrackList: (List<Track>, Int) -> Unit = { _, _ -> },
    onPlayDetailTrack: (Track, List<Track>) -> Unit = { track, tracks ->
        val idx = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        onPlayTrackList(tracks, idx)
    },
    listState: LazyListState = rememberLazyListState()
) {
    val isDark = AppTheme.isDark
    val hasActivePlaylist = uiState.activePlaylistDetail != null
    ArtistLightStatusBarEffect(isDark = isDark)

    val bottom = LocalContentBottomPadding.current
    val density = LocalDensity.current
    val navigationScroll = LocalNavigationScrollState.current
    DisposableEffect(navigationScroll, listState, hasActivePlaylist) {
        if (!hasActivePlaylist) {
            val viewport = listState.toNavigationViewport()
            navigationScroll?.attachDetailViewport(viewport)
            onDispose {
                navigationScroll?.detachDetailViewport(viewport)
            }
        } else {
            onDispose {}
        }
    }

    val ambientDarkColor by rememberArtistAmbientDarkColor(uiState.artistCoverUrl, isDark = isDark)
    val ambientColorState = rememberUpdatedState(ambientDarkColor)
    val statusBarHeight = safeTopBarPadding()
    val artistBackdrop = rememberLayerBackdrop {
        drawRect(ambientColorState.value)
        drawContent()
    }

    // 兼容未填充分离字段的预览/测试状态，优先使用分离后的 5 项数据
    val effectiveTopSongs = remember(uiState.topSongs, uiState.songs) {
        uiState.topSongs.ifEmpty { uiState.songs }
    }
    val effectiveLatestRelease = remember(uiState.latestRelease, uiState.albums) {
        uiState.latestRelease ?: uiState.albums.firstOrNull()
    }
    val hasSeparatedBuckets = uiState.studioAlbums.isNotEmpty() ||
        uiState.singlesAndEps.isNotEmpty() ||
        uiState.liveAlbums.isNotEmpty()
    val effectiveStudioAlbums = remember(uiState.studioAlbums, uiState.albums, hasSeparatedBuckets) {
        if (hasSeparatedBuckets) uiState.studioAlbums else uiState.albums
    }

    // 顶部艺人标题连续吸附动效指标（随列表上滑从 Hero 区缩放并停靠至顶栏中央）
    var heroTitleOffsetFromTopPx by remember(uiState.artistId) { mutableFloatStateOf(0f) }
    var heroTitleLineCount by remember(uiState.artistId) { mutableIntStateOf(1) }
    val dockCenterY = remember(density, statusBarHeight) {
        with(density) { (statusBarHeight + 27.dp).toPx() }
    }
    val morphBandPx = remember(density) {
        with(density) { 54.dp.toPx() }
    }
    val heroTitleCenterY by remember(listState) {
        derivedStateOf {
            val offsetInHero = heroTitleOffsetFromTopPx
            if (offsetInHero <= 0f) {
                Float.POSITIVE_INFINITY
            } else if (listState.firstVisibleItemIndex == 0) {
                offsetInHero - listState.firstVisibleItemScrollOffset
            } else {
                Float.NEGATIVE_INFINITY
            }
        }
    }
    val topBlurAlpha by remember(listState, density) {
        val fadeDistancePx = with(density) { 44.dp.toPx().coerceAtLeast(1f) }
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / fadeDistancePx).coerceIn(0f, 1f)
        }
    }

    var activeReleaseSheet by remember(uiState.artistId) { mutableStateOf<ReleaseSheetType?>(null) }
    var selectedTrackForAction by remember { mutableStateOf<Track?>(null) }

    val lastPlaylistDetail = remember { mutableStateOf<PlaylistDetail?>(null) }
    val lastIsAlbum = remember { mutableStateOf(false) }
    val playlistOpenCounter = remember { mutableIntStateOf(0) }
    LaunchedEffect(uiState.activePlaylistDetail, uiState.isPlaylistDetailAlbum) {
        if (uiState.activePlaylistDetail != null) {
            lastPlaylistDetail.value = uiState.activePlaylistDetail
            lastIsAlbum.value = uiState.isPlaylistDetailAlbum
            playlistOpenCounter.intValue++
        }
    }
    val playlistDetailListState = rememberSaveable(
        uiState.activePlaylistDetail?.id,
        saver = LazyListState.Saver
    ) { LazyListState() }

    val context = LocalContext.current
    val settingsManager = remember(context) { PlayerSettingsManager.getInstance(context) }
    val isPredictiveBackEnabled by settingsManager.predictiveBackEnabled.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    val deviceCorners = rememberDeviceCornerRadius()
    val predictiveTranslationX = remember(uiState.artistId) { Animatable(0f) }
    LaunchedEffect(uiState.artistId) {
        predictiveTranslationX.snapTo(0f)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val metrics = remember(maxWidth, maxHeight) {
            computeArtistLayoutMetrics(contentWidth = maxWidth, contentHeight = maxHeight)
        }
        val isCompactPortrait = metrics.mode == ScreenLayoutMode.COMPACT_PORTRAIT
        val fullWidthPx = with(density) { maxWidth.toPx() }
        val isPredictiveGestureActive = predictiveTranslationX.value > 0.5f
        val canHandleBack = backHandlerEnabled && !hasActivePlaylist

        if (isCompactPortrait && isPredictiveBackEnabled) {
            PredictiveBackHandler(enabled = canHandleBack) { progressFlow ->
                try {
                    progressFlow.collect { backEvent ->
                        val targetTranslationX = PredictiveBackMotion.calculateTranslationX(
                            progress = backEvent.progress,
                            fullWidthPx = fullWidthPx
                        )
                        predictiveTranslationX.snapTo(targetTranslationX)
                    }
                    onClose()
                } catch (e: CancellationException) {
                    coroutineScope.launch {
                        predictiveTranslationX.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.86f,
                                stiffness = 400f
                            )
                        )
                    }
                }
            }
        } else {
            BackHandler(enabled = canHandleBack, onBack = onClose)
        }

        val cornerShape = remember(deviceCorners, isCompactPortrait, isPredictiveGestureActive) {
            if (isCompactPortrait) {
                if (deviceCorners.hasRoundedCorners) {
                    deviceCorners.toShape()
                } else if (isPredictiveGestureActive) {
                    RoundedCornerShape(24.dp)
                } else {
                    RoundedCornerShape(0.dp)
                }
            } else {
                RoundedCornerShape(0.dp)
            }
        }

        val headerFontSize = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) 19.sp else 22.sp

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = predictiveTranslationX.value
                }
                .then(
                    if (isCompactPortrait && (deviceCorners.hasRoundedCorners || isPredictiveGestureActive)) {
                        Modifier
                            .shadow(
                                elevation = if (isPredictiveGestureActive) 24.dp else 20.dp,
                                shape = cornerShape,
                                clip = false
                            )
                            .clip(cornerShape)
                    } else {
                        Modifier
                    }
                ),
            shape = cornerShape,
            color = ambientDarkColor
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // 页面内容层（挂载 artistBackdrop 供顶部玻璃返回按钮与渐进模糊采样）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(artistBackdrop)
                ) {
                    val heroHeightPx = remember(metrics.heroHeight, density) {
                        with(density) { metrics.heroHeight.toPx().coerceAtLeast(1f) }
                    }
                    // 统一单层通栏写真背景：上滑时原图平滑切换至预模糊人像并渐溶入纯氛围底色，彻底杜绝接缝与色差冲突
                    ArtistUnifiedHeroBackdrop(
                        artistCoverUrl = uiState.artistCoverUrl,
                        heroHeight = metrics.heroHeight,
                        ambientDarkColor = ambientDarkColor,
                        isDark = isDark,
                        blurProgressProvider = {
                            if (listState.firstVisibleItemIndex > 0) 1f
                            else (listState.firstVisibleItemScrollOffset / (heroHeightPx * 0.45f)).coerceIn(0f, 1f)
                        },
                        fadeToSolidProgressProvider = {
                            if (listState.firstVisibleItemIndex > 0) 1f
                            else ((listState.firstVisibleItemScrollOffset - heroHeightPx * 0.12f) / (heroHeightPx * 0.88f)).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalCutoutSafePadding()
                            .verticalElasticOverscroll(),
                        state = listState,
                        contentPadding = PaddingValues(
                            top = 0.dp,
                            // 额外预留 64dp，确保底部「关于艺人」介绍与悬浮迷你播放条/展开搜索栏保持舒适间距
                            bottom = bottom + 64.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
                    ) {
                        // 0. 透明 Hero 前景容器：艺人大名 + 单枚居中空心镂空白色圆形播放键
                        item(key = "artist_hero") {
                            ArtistHeroForeground(
                                artistName = uiState.artistName,
                                metrics = metrics,
                                hasSongs = effectiveTopSongs.isNotEmpty(),
                                onPlayHot50 = onPlayFirstSong,
                                titleAlphaProvider = {
                                    val effectiveMorphBandPx = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) {
                                        with(density) { 36.dp.toPx() }
                                    } else {
                                        morphBandPx
                                    }
                                    val currentY = heroTitleCenterY
                                    val startY = dockCenterY + effectiveMorphBandPx
                                    if (currentY > startY) {
                                        1f
                                    } else if (heroTitleLineCount <= 1) {
                                        0f
                                    } else {
                                        val p = ((startY - currentY) / effectiveMorphBandPx).coerceIn(0f, 1f)
                                        (1f - p / 0.25f).coerceIn(0f, 1f)
                                    }
                                },
                                onHeroTitleMetricsChanged = { centerOffsetPx ->
                                    heroTitleOffsetFromTopPx = centerOffsetPx
                                },
                                onTitleLineCount = { count ->
                                    heroTitleLineCount = count
                                }
                            )
                        }

                        if (uiState.isLoading && effectiveTopSongs.isEmpty() && uiState.albums.isEmpty()) {
                            item(key = "loading") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AppLoadingIndicator(
                                        color = ArtistPrimaryText,
                                        strokeWidth = 2.5.dp,
                                        size = 28.dp
                                    )
                                }
                            }
                        }

                        if (uiState.errorMessage != null && effectiveTopSongs.isEmpty()) {
                            item(key = "error") {
                                Text(
                                    text = uiState.errorMessage,
                                    color = if (isDark) Color(0xFFFF8A80) else AppTheme.colors.errorContent,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = metrics.horizontalPadding)
                                )
                            }
                        }

                        // 1 & 2. 最新发行 + 歌曲排行
                        if (metrics.useWideShowcaseLayout) {
                            // 平板横屏 / 平板竖屏 / 手机横屏：左「最新发行」 + 右「歌曲排行（3行横滑列）」并排
                            item(key = "wide_latest_and_top_songs") {
                                WideLatestAndTopSongsRow(
                                    latestRelease = effectiveLatestRelease,
                                    songs = effectiveTopSongs,
                                    publishYears = uiState.songPublishYears,
                                    metrics = metrics,
                                    isSongsLoadingMore = uiState.isSongsLoadingMore,
                                    onLatestReleaseClick = onAlbumClick,
                                    onMoreSongsClick = onMoreSongsClick,
                                    onSongClick = onSongClick,
                                    onMoreTrackClick = { selectedTrackForAction = it }
                                )
                            }
                        } else {
                            // 手机竖屏：半透明磨砂「最新发行」焦点卡片 + 下方「歌曲排行」纵列
                            if (effectiveLatestRelease != null) {
                                item(key = "compact_latest_release") {
                                    CompactLatestReleaseCard(
                                        album = effectiveLatestRelease,
                                        horizontalPadding = metrics.horizontalPadding,
                                        onClick = { onAlbumClick(effectiveLatestRelease) }
                                    )
                                }
                            }

                            item(key = "compact_top_songs") {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ArtistSectionHeader(
                                        title = "歌曲排行",
                                        showChevron = effectiveTopSongs.isNotEmpty(),
                                        isLoadingMore = uiState.isSongsLoadingMore,
                                        onClick = if (effectiveTopSongs.isNotEmpty()) onMoreSongsClick else null,
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    HotSongsSection(
                                        songs = effectiveTopSongs.take(ArtistDetailViewModel.HOT_SONGS_PREVIEW_LIMIT),
                                        publishYears = uiState.songPublishYears,
                                        horizontalPadding = metrics.horizontalPadding,
                                        onSongClick = onSongClick,
                                        onMoreClick = { selectedTrackForAction = it }
                                    )
                                }
                            }
                        }

                        // 3. 专辑（正式专辑 / 精选集）
                        if (effectiveStudioAlbums.isNotEmpty() || (!uiState.isLoading && uiState.singlesAndEps.isEmpty() && uiState.liveAlbums.isEmpty())) {
                            item(key = "studio_albums") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArtistSectionHeader(
                                        title = "专辑",
                                        showChevron = effectiveStudioAlbums.isNotEmpty(),
                                        isLoadingMore = uiState.isAlbumsLoadingMore,
                                        onClick = if (effectiveStudioAlbums.isNotEmpty()) {
                                            { activeReleaseSheet = ReleaseSheetType.ALBUMS }
                                        } else null,
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    ReleaseShelfSection(
                                        albums = effectiveStudioAlbums,
                                        cardWidth = metrics.albumCardWidth,
                                        horizontalPadding = metrics.horizontalPadding,
                                        onAlbumClick = onAlbumClick
                                    )
                                }
                            }
                        }

                        // 4. 单曲与 EP
                        if (uiState.singlesAndEps.isNotEmpty()) {
                            item(key = "singles_and_eps") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArtistSectionHeader(
                                        title = "单曲与 EP",
                                        showChevron = true,
                                        isLoadingMore = uiState.isAlbumsLoadingMore,
                                        onClick = { activeReleaseSheet = ReleaseSheetType.SINGLES_AND_EPS },
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    ReleaseShelfSection(
                                        albums = uiState.singlesAndEps,
                                        cardWidth = metrics.albumCardWidth,
                                        horizontalPadding = metrics.horizontalPadding,
                                        emptyHint = "暂无单曲与 EP",
                                        onAlbumClick = onAlbumClick
                                    )
                                }
                            }
                        }

                        // 5. 现场专辑
                        if (uiState.liveAlbums.isNotEmpty()) {
                            item(key = "live_albums") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArtistSectionHeader(
                                        title = "现场专辑",
                                        showChevron = true,
                                        isLoadingMore = uiState.isAlbumsLoadingMore,
                                        onClick = { activeReleaseSheet = ReleaseSheetType.LIVE_ALBUMS },
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    ReleaseShelfSection(
                                        albums = uiState.liveAlbums,
                                        cardWidth = metrics.albumCardWidth,
                                        horizontalPadding = metrics.horizontalPadding,
                                        emptyHint = "暂无现场专辑",
                                        onAlbumClick = onAlbumClick
                                    )
                                }
                            }
                        }

                        // 6. 艺人爱听（有公开歌单时展示）
                        if (uiState.favoritePlaylists.isNotEmpty()) {
                            item(key = "artist_favorites") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArtistSectionHeader(
                                        title = "艺人爱听",
                                        showChevron = false,
                                        isLoadingMore = false,
                                        onClick = null,
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    ArtistFavoritesSection(
                                        playlists = uiState.favoritePlaylists,
                                        cardWidth = metrics.albumCardWidth,
                                        horizontalPadding = metrics.horizontalPadding,
                                        onPlaylistClick = onFavoritePlaylistClick
                                    )
                                }
                            }
                        }

                        // 7. 相似艺人
                        if (uiState.similarArtists.isNotEmpty() || (!uiState.similarAllLoaded && !uiState.isSimilarLoading)) {
                            item(key = "similar_artists") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ArtistSectionHeader(
                                        title = "相似艺人",
                                        showChevron = !uiState.similarAllLoaded,
                                        isLoadingMore = uiState.isSimilarLoadingMore,
                                        onClick = if (!uiState.similarAllLoaded) onMoreSimilarArtistsClick else null,
                                        horizontalPadding = metrics.horizontalPadding,
                                        fontSize = headerFontSize
                                    )
                                    SimilarArtistsCardSection(
                                        artists = uiState.similarArtists,
                                        horizontalPadding = metrics.horizontalPadding,
                                        onArtistClick = onArtistClick
                                    )
                                }
                            }
                        }

                        // 8. 底部关于艺人 / 百科
                        if (uiState.description != null) {
                            item(key = "description") {
                                DescriptionSection(
                                    uiState = uiState,
                                    horizontalPadding = metrics.horizontalPadding
                                )
                            }
                        }
                    }
                }

                // 顶部渐进高斯模糊 + 艺人标题连续吸附动效 + 左侧液态玻璃返回按钮
                // （必须位于 layerBackdrop 外部作为同级浮层，避免 RenderNode 循环采样）
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                ) {
                    ProgressiveTopBlur(
                        backdrop = artistBackdrop,
                        totalHeight = statusBarHeight + 82.dp,
                        statusBarHeight = statusBarHeight,
                        modifier = Modifier.align(Alignment.TopCenter),
                        alphaProvider = { topBlurAlpha }
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalCutoutSafePadding()
                            .height(48.dp)
                            .align(Alignment.TopCenter)
                            .offset {
                                val effectiveMorphBandPx = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) {
                                    36.dp.toPx()
                                } else {
                                    morphBandPx
                                }
                                val currentY = heroTitleCenterY
                                val startY = dockCenterY + effectiveMorphBandPx
                                val targetY = if (currentY <= startY) {
                                    currentY.coerceAtLeast(dockCenterY)
                                } else {
                                    startY
                                }
                                IntOffset(0, (targetY - 24.dp.toPx()).roundToInt())
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val heroFontSp = metrics.heroTitleFontSize.value
                        val scaleFactor = 18f / heroFontSp
                        val dockedMaxTextWidth = ((maxWidth - 124.dp) / scaleFactor).coerceAtLeast(120.dp)
                        val layoutMaxWidth = minOf(maxWidth - 48.dp, dockedMaxTextWidth)
                        Text(
                            text = uiState.artistName.ifBlank { "未知艺人" },
                            color = ArtistPrimaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = metrics.heroTitleFontSize,
                            lineHeight = metrics.heroTitleLineHeight,
                            letterSpacing = (-0.5).sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = layoutMaxWidth)
                                .graphicsLayer {
                                    val effectiveMorphBandPx = if (metrics.mode == ScreenLayoutMode.PHONE_LANDSCAPE) {
                                        36.dp.toPx()
                                    } else {
                                        morphBandPx
                                    }
                                    val currentY = heroTitleCenterY
                                    val startY = dockCenterY + effectiveMorphBandPx
                                    val inMorph = currentY <= startY
                                    val progress = if (inMorph) {
                                        ((startY - currentY) / effectiveMorphBandPx).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    val scale = lerp(1f, scaleFactor, progress)
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin.Center
                                    alpha = if (!inMorph) {
                                        0f
                                    } else if (heroTitleLineCount <= 1) {
                                        1f
                                    } else {
                                        (progress / 0.25f).coerceIn(0f, 1f)
                                    }
                                }
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalCutoutSafePadding()
                            .padding(
                                top = statusBarHeight + 8.dp,
                                start = metrics.horizontalPadding.coerceAtMost(24.dp),
                                end = metrics.horizontalPadding.coerceAtMost(24.dp)
                            )
                            .align(Alignment.TopCenter)
                    ) {
                        LiquidGlassCircleButton(
                            onClick = onClose,
                            backdrop = artistBackdrop,
                            size = 38.dp,
                            isDarkSurface = isDark,
                            contentDescription = "返回",
                            modifier = Modifier.align(Alignment.CenterStart)
                        ) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = ArtistPrimaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 歌曲排行 / 专辑 / 艺人爱听 统一以歌单详情页形式滑入打开
        HorizontalSlideOverlayContainer(
            visible = uiState.activePlaylistDetail != null,
            animateExit = backHandlerEnabled,
            modifier = Modifier.zIndex(30f)
        ) { isTransitioning ->
            val displayDetail = uiState.activePlaylistDetail ?: lastPlaylistDetail.value
            val displayIsAlbum = if (uiState.activePlaylistDetail != null) {
                uiState.isPlaylistDetailAlbum
            } else {
                lastIsAlbum.value
            }
            displayDetail?.let { detail ->
                key(playlistOpenCounter.intValue) {
                    PlaylistDetailScreen(
                        detail = detail,
                        backdrop = artistBackdrop,
                        onClose = onClosePlaylistDetail,
                        onPlayTrack = { track ->
                            onPlayDetailTrack(track, detail.tracks)
                        },
                        onPlayAll = {
                            onPlayTrackList(detail.tracks, 0)
                        },
                        onShufflePlay = {
                            onPlayTrackList(detail.tracks.shuffled(), 0)
                        },
                        isLoading = uiState.isPlaylistDetailLoading,
                        listState = playlistDetailListState,
                        filterByCurrentUserLikes = false,
                        defaultStyle = PlaylistDetailStyle.APPLE_MUSIC,
                        isAlbum = displayIsAlbum,
                        isTransitioning = isTransitioning
                    )
                }
            }
        }

        // 分类发行「查看全部」弹窗（专辑 / 单曲与 EP / 现场专辑）
        val sheetType = activeReleaseSheet
        if (sheetType != null) {
            val sheetAlbums = when (sheetType) {
                ReleaseSheetType.ALBUMS -> effectiveStudioAlbums
                ReleaseSheetType.SINGLES_AND_EPS -> uiState.singlesAndEps
                ReleaseSheetType.LIVE_ALBUMS -> uiState.liveAlbums
            }
            ArtistReleaseGridSheet(
                title = sheetType.title,
                artistName = uiState.artistName,
                albums = sheetAlbums,
                gridColumns = metrics.releaseSheetGridColumns,
                hasMore = uiState.albumsHasMore,
                isLoadingMore = uiState.isAlbumsLoadingMore,
                containerColor = ambientDarkColor,
                onDismiss = { activeReleaseSheet = null },
                onLoadMore = onMoreAlbumsClick,
                onAlbumClick = { album ->
                    activeReleaseSheet = null
                    onAlbumClick(album)
                }
            )
        }
    }

    val actionTrack = selectedTrackForAction
    if (actionTrack != null) {
        TrackActionSheet(
            track = actionTrack,
            onDismiss = { selectedTrackForAction = null }
        )
    }
}

@Composable
private fun ArtistLightStatusBarEffect(isDark: Boolean) {
    val view = LocalView.current
    val isAppDark by rememberUpdatedState(AppTheme.isDark)
    DisposableEffect(view, isDark) {
        fun findActivity(context: Context): Activity? = when (context) {
            is Activity -> context
            is ContextWrapper -> findActivity(context.baseContext)
            else -> null
        }
        val controller = findActivity(view.context)?.let { WindowCompat.getInsetsController(it.window, view) }
        controller?.isAppearanceLightStatusBars = !isDark
        onDispose {
            controller?.isAppearanceLightStatusBars = !isAppDark
        }
    }
}
