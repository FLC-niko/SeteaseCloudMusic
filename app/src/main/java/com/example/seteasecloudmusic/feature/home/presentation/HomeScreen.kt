package com.example.seteasecloudmusic.feature.home.presentation

import com.example.seteasecloudmusic.core.ui.components.ScrollingPosterWall

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailScreen
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailStyle
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.example.seteasecloudmusic.core.ui.components.HorizontalSlideOverlayContainer
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import com.example.seteasecloudmusic.feature.home.domain.repository.RadarPlaylistData
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import com.example.seteasecloudmusic.core.ui.components.bouncyPressClickable
import com.example.seteasecloudmusic.core.ui.components.rememberBouncyPressState
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.seteasecloudmusic.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import com.example.seteasecloudmusic.core.ui.components.AmbientTopPinkBackground
import com.example.seteasecloudmusic.core.ui.components.AppPullToRefresh
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMorphingTopBar
import com.example.seteasecloudmusic.core.ui.components.AppleMusicTopBarDefaults
import com.example.seteasecloudmusic.core.ui.components.LocalPageVisible
import com.example.seteasecloudmusic.core.ui.components.RoamStaggeredCoverStack
import com.example.seteasecloudmusic.core.ui.components.UserAvatarButton
import com.example.seteasecloudmusic.core.ui.components.deriveDarkHueFromId
import com.example.seteasecloudmusic.core.ui.components.extractCachedBottomEdgeColor
import com.example.seteasecloudmusic.core.ui.components.extractCachedDominantDarkColor
import com.example.seteasecloudmusic.core.ui.components.getCachedBottomEdgeColor
import com.example.seteasecloudmusic.core.ui.components.getCachedDominantDarkColor
import com.example.seteasecloudmusic.core.ui.components.rememberAppleMusicCollapseFraction
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive

private val HomeBackground: Color
    @Composable
    get() = AppTheme.colors.background
private val HomePrimary: Color
    @Composable
    get() = AppTheme.colors.textPrimary
private val HomeSecondary: Color
    @Composable
    get() = AppTheme.colors.textSecondary
private val HomeDivider: Color
    @Composable
    get() = AppTheme.colors.divider
private val HomeAccent: Color
    @Composable
    get() = AppTheme.colors.accent
// 海报墙加载前或空白间隙的深色底色
private val PosterWallSurface = Color(0xFF1C1C22)

/**
 * 首页路由入口：绑定 [HomeViewModel] 状态，处理推荐卡片点击播放与歌单详情打开。
 */
@Composable
fun HomeRoute(
    topContentPadding: Dp,
    // 底部留白高度（为悬浮底栏与迷你播放器预留空间）
    bottomContentPadding: Dp = 180.dp,
    avatarUrl: String? = null,
    displayName: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onPosterWallClick: ((tracks: List<Track>, title: String, coverUrl: String?) -> Unit)? = null,
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null,
    viewModel: HomeViewModel = hiltViewModel(),
    lazyListState: LazyListState = rememberLazyListState(),
    isForeground: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    HomeScreenContent(
        uiState = uiState,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        avatarUrl = avatarUrl,
        displayName = displayName,
        onAvatarClick = onAvatarClick,
        onTrackClick = { track -> viewModel.onTrackClick(track, uiState.tracks) },
        onFavoriteTrackClick = { track -> viewModel.onTrackClick(track, uiState.favoriteTracks) },
        onCardPlayClick = { card ->
            when (card.type) {
                BigCardType.DAILY_RECOMMEND -> viewModel.playAll(uiState.tracks, 0)
                BigCardType.RADAR_PLAYLIST -> viewModel.playAll(uiState.radarTracks, 0)
                BigCardType.HEART_MODE -> {
                    Toast.makeText(context, "正在开启心动模式", Toast.LENGTH_SHORT).show()
                    viewModel.playHeartMode()
                }
                BigCardType.PRIVATE_DJ -> viewModel.playPrivateDj()
                BigCardType.SIMI_SONGS -> viewModel.playSimiSongs()
                BigCardType.NEW_SONG_RADAR -> viewModel.playAll(
                    if (uiState.newSongRadarTracks.isNotEmpty()) uiState.newSongRadarTracks else uiState.tracks,
                    0
                )
            }
        },
        onRetryClick = viewModel::onRetryClick,
        onRefreshClick = viewModel::onRefreshClick,
        onPosterWallClick = { tracks, title, coverUrl ->
            if (onPosterWallClick != null) {
                onPosterWallClick(tracks, title, coverUrl)
            } else {
                viewModel.openPlaylistDetail(tracks, title, coverUrl)
            }
        },
        onClosePlaylistDetail = viewModel::closePlaylistDetail,
        onPlaylistTrackClick = { track, tracks -> viewModel.onTrackClick(track, tracks) },
        onPlayAll = { tracks -> viewModel.playAll(tracks, 0) },
        onShufflePlay = { tracks -> viewModel.playAll(tracks.shuffled(), 0) },
        lazyListState = lazyListState,
        isForeground = isForeground,
        onTrackLikedChanged = onTrackLikedChanged,
        onTrackAddedToPlaylist = onTrackAddedToPlaylist
    )
}

/**
 * 首页主界面布局：包含渐进模糊顶栏、每日推荐海报墙、喜好歌曲分页列表及推荐歌单大卡片。
 */
@Composable
internal fun HomeScreenContent(
    uiState: HomeUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    avatarUrl: String? = null,
    displayName: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onTrackClick: (Track) -> Unit,
    onFavoriteTrackClick: (Track) -> Unit,
    onCardPlayClick: (BigCardItem) -> Unit,
    onRetryClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onPosterWallClick: (tracks: List<Track>, title: String, coverUrl: String?) -> Unit,
    onClosePlaylistDetail: () -> Unit = {},
    onPlaylistTrackClick: (Track, List<Track>) -> Unit = { track, _ -> onTrackClick(track) },
    onPlayAll: (List<Track>) -> Unit = {},
    onShufflePlay: (List<Track>) -> Unit = {},
    lazyListState: LazyListState = rememberLazyListState(),
    isForeground: Boolean = true,
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null
) {
    val statusBarHeight = safeTopBarPadding()
    val collapseFractionState = rememberAppleMusicCollapseFraction(
        lazyListState = lazyListState,
        collapseThresholdDp = AppleMusicTopBarDefaults.CollapseThreshold
    )
    val lastPlaylistDetail = remember { mutableStateOf<PlaylistDetail?>(null) }
    val playlistOpenCounter = remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var selectedTrackForAction by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(uiState.activePlaylistDetail) {
        if (uiState.activePlaylistDetail != null) {
            lastPlaylistDetail.value = uiState.activePlaylistDetail
            playlistOpenCounter.intValue++
        }
    }
    LaunchedEffect(isForeground) {
        if (!isForeground) {
            lastPlaylistDetail.value = null
            selectedTrackForAction = null
        }
    }
    val detailListState = rememberSaveable(uiState.activePlaylistDetail?.id, saver = LazyListState.Saver) { LazyListState() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(HomeBackground)
    ) {
        val window = LocalAdaptiveWindow.current
        val split = window.showDetailAlongside(uiState.activePlaylistDetail != null, maxWidth, maxHeight)

        val isPosterWallInViewport by remember(lazyListState) {
            derivedStateOf {
                lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "daily_recommend_wall" }
            }
        }
        val isPosterWallAnimating = LocalPageVisible.current &&
            isForeground &&
            (split || uiState.activePlaylistDetail == null) &&
            isPosterWallInViewport

        val homeBgColor = HomeBackground
        val homeBgColorState = rememberUpdatedState(homeBgColor)
        val colors = AppTheme.colors

        val feedContent: @Composable () -> Unit = {
            val homeBackdrop = rememberLayerBackdrop {
                drawRect(homeBgColorState.value)
                drawContent()
            }
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(homeBackdrop)) {
                    AmbientTopPinkBackground(baseColor = HomeBackground)
                AdaptiveContent(modifier = Modifier.horizontalCutoutSafePadding()) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val tabletTopPadding = statusBarHeight + 8.dp
                val tabletSpreadTopGap = 6.dp
                val tabletTopInset = tabletTopPadding + AppleMusicTopBarDefaults.HeaderSpacerHeight + tabletSpreadTopGap
                // 底部安全留白：与「我的」页双栏保持同一底边基准，精确避让单行悬浮底栏
                val tabletBottomClearance = maxOf(bottomContentPadding, navBottomInset + 76.dp)
                val tabletSpreadHeight = remember(
                    constraints.maxHeight,
                    tabletTopPadding,
                    tabletSpreadTopGap,
                    tabletBottomClearance,
                    density
                ) {
                    with(density) {
                        val topPx = tabletTopPadding.roundToPx()
                        val headerPx = AppleMusicTopBarDefaults.HeaderSpacerHeight.roundToPx()
                        val topGapPx = tabletSpreadTopGap.roundToPx()
                        val bottomPx = tabletBottomClearance.roundToPx()
                        val exactPx = (constraints.maxHeight - topPx - headerPx - topGapPx - bottomPx)
                            .coerceAtLeast(1)
                        val dpValue = exactPx.toDp()
                        // 防止浮点换算 roundToPx 反弹 +1px 导致 LazyColumn 出现 1px 可上滑余量
                        if (dpValue.roundToPx() > exactPx) (exactPx - 1).coerceAtLeast(1).toDp() else dpValue
                    }
                }
                val homeMetrics = computeHomeLayoutMetrics(
                    contentWidth = maxWidth,
                    contentHeight = maxHeight,
                    topInset = tabletTopInset,
                    bottomInset = tabletBottomClearance
                )
                LaunchedEffect(homeMetrics.mode) {
                    if (homeMetrics.tabletFillViewportHeight &&
                        (lazyListState.firstVisibleItemIndex != 0 || lazyListState.firstVisibleItemScrollOffset != 0)
                    ) {
                        lazyListState.scrollToItem(0, 0)
                    }
                }
                val handleBigCardClick: (BigCardItem) -> Unit = { card ->
                    when (card.type) {
                        BigCardType.HEART_MODE,
                        BigCardType.PRIVATE_DJ,
                        BigCardType.SIMI_SONGS -> onCardPlayClick(card)
                        else -> {
                            val targetTracks = when (card.type) {
                                BigCardType.DAILY_RECOMMEND -> uiState.tracks
                                BigCardType.RADAR_PLAYLIST -> uiState.radarTracks
                                BigCardType.NEW_SONG_RADAR -> if (uiState.newSongRadarTracks.isNotEmpty()) uiState.newSongRadarTracks else uiState.tracks
                                BigCardType.HEART_MODE, BigCardType.PRIVATE_DJ, BigCardType.SIMI_SONGS -> emptyList()
                            }
                            if (targetTracks.isNotEmpty()) {
                                onPosterWallClick(targetTracks, card.title, card.coverUrl)
                            } else {
                                onCardPlayClick(card)
                            }
                        }
                    }
                }
                AppPullToRefresh(
                    isRefreshing = uiState.isLoading && uiState.tracks.isNotEmpty(),
                    onRefresh = onRefreshClick,
                    modifier = Modifier.fillMaxSize(),
                    // 下拉指示器顶部偏移（状态栏高度 + 顶栏高度 56dp）
                    contentPadding = PaddingValues(top = statusBarHeight + 56.dp)
                ) {
                LazyColumn(
                    state = lazyListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        // 列表顶部内边距（状态栏高度 + 8dp 间距）
                        top = tabletTopPadding,
                        bottom = if (homeMetrics.tabletFillViewportHeight) tabletBottomClearance else bottomContentPadding
                    )
                ) {
            item(key = "large_page_title") {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppleMusicTopBarDefaults.HeaderSpacerHeight)
                )
            }

            if (uiState.isLoading && uiState.tracks.isEmpty()) {
                item(key = "home_top_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppLoadingIndicator(
                            color = HomeAccent,
                            strokeWidth = 2.dp,
                            size = 24.dp
                        )
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                item(key = "home_error_message") {
                    Card(
                        cornerRadius = 16.dp,
                        colors = CardDefaults.defaultColors(color = colors.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_warning),
                                contentDescription = null,
                                tint = colors.errorIcon,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = uiState.errorMessage,
                                    color = colors.errorContent,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                Text(
                                    text = "提示：可轻触页面上方刷新按钮重新获取",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            when (homeMetrics.mode) {
                ScreenLayoutMode.TABLET_LANDSCAPE -> {
                    item(key = "daily_recommend_wall") {
                        val tabletBigCards = rememberHomeBigCards(
                            tracks = uiState.tracks,
                            favoriteTracks = uiState.favoriteTracks,
                            radarTracks = uiState.radarTracks,
                            radarPlaylist = uiState.radarPlaylist,
                            newSongRadarTracks = uiState.newSongRadarTracks,
                            newSongRadarPlaylist = uiState.newSongRadarPlaylist,
                            privateDjTracks = uiState.privateDjTracks,
                            simiSongsTracks = uiState.simiSongsTracks,
                            likedCoverUrl = uiState.likedMusicCoverUrl,
                            privateDjCoverUrl = uiState.privateDjCoverUrl
                        )
                        HomeTabletLandscapeSpread(
                            leftWidth = homeMetrics.leftPosterWidth,
                            gap = homeMetrics.columnGap,
                            startPadding = homeMetrics.horizontalMargin,
                            leftTopOffset = homeMetrics.posterTopOffset,
                            targetHeight = tabletSpreadHeight,
                            minSectionGap = homeMetrics.minRightSectionGap,
                            preferredSectionGap = homeMetrics.rightSectionGap,
                            minCardHeight = homeMetrics.minBigCardHeight,
                            maxCardHeight = homeMetrics.maxBigCardHeight,
                            minCardWidth = homeMetrics.bigCardWidth,
                            maxCardWidth = homeMetrics.maxBigCardWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = tabletSpreadTopGap)
                                .testTag("home_tablet_landscape_spread"),
                            left = {
                                DailyRecommendPosterWall(
                                    tracks = uiState.tracks,
                                    onClick = { onPosterWallClick(uiState.tracks, "每日推荐", uiState.tracks.firstOrNull()?.coverUrl) },
                                    isAnimating = isPosterWallAnimating,
                                    modifier = Modifier.fillMaxSize()
                                )
                            },
                            topRight = {
                                FavoriteRecommendedSongsSection(
                                    title = uiState.favoriteSectionTitle,
                                    tracks = uiState.favoriteTracks,
                                    onTrackClick = onFavoriteTrackClick,
                                    onTrackLongClick = { selectedTrackForAction = it },
                                    startContentPadding = 0.dp,
                                    endContentPadding = 44.dp,
                                    coverSize = homeMetrics.favoriteCoverSize,
                                    rowVerticalPadding = homeMetrics.favoriteRowVerticalPadding,
                                    rowsPerColumn = homeMetrics.favoriteRowsPerColumn,
                                    compactHeader = homeMetrics.compactSectionHeaders,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            },
                            bottomRightHeader = {
                                BigCardPlaylistsHeader(
                                    startContentPadding = 0.dp,
                                    endContentPadding = homeMetrics.horizontalMargin,
                                    compact = homeMetrics.compactSectionHeaders
                                )
                            },
                            bottomRightCards = { resolvedCardWidth, resolvedCardHeight ->
                                BigCardPlaylistsRow(
                                    cards = tabletBigCards,
                                    onCardClick = handleBigCardClick,
                                    onCardPlayClick = onCardPlayClick,
                                    startContentPadding = 0.dp,
                                    endContentPadding = homeMetrics.horizontalMargin,
                                    cardWidth = resolvedCardWidth,
                                    cardHeight = resolvedCardHeight,
                                    cardSpacing = homeMetrics.bigCardSpacing,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }
                }

                ScreenLayoutMode.PHONE_LANDSCAPE -> {
                    item(key = "daily_recommend_wall") {
                        HomeSyncedTwoColumnLayout(
                            leftWidth = homeMetrics.leftPosterWidth,
                            gap = homeMetrics.columnGap,
                            startPadding = homeMetrics.horizontalMargin,
                            leftTopOffset = homeMetrics.posterTopOffset,
                            minHeight = homeMetrics.minSyncedPosterHeight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .testTag("home_phone_landscape_top"),
                            left = {
                                DailyRecommendPosterWall(
                                    tracks = uiState.tracks,
                                    onClick = { onPosterWallClick(uiState.tracks, "每日推荐", uiState.tracks.firstOrNull()?.coverUrl) },
                                    isAnimating = isPosterWallAnimating,
                                    modifier = Modifier.fillMaxSize()
                                )
                            },
                            right = {
                                FavoriteRecommendedSongsSection(
                                    title = uiState.favoriteSectionTitle,
                                    tracks = uiState.favoriteTracks,
                                    onTrackClick = onFavoriteTrackClick,
                                    onTrackLongClick = { selectedTrackForAction = it },
                                    startContentPadding = 0.dp,
                                    endContentPadding = 44.dp,
                                    coverSize = homeMetrics.favoriteCoverSize,
                                    rowVerticalPadding = homeMetrics.favoriteRowVerticalPadding,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        )
                    }

                    item(key = "big_card_playlists_section") {
                        BigCardPlaylistsSection(
                            tracks = uiState.tracks,
                            favoriteTracks = uiState.favoriteTracks,
                            radarTracks = uiState.radarTracks,
                            radarPlaylist = uiState.radarPlaylist,
                            newSongRadarTracks = uiState.newSongRadarTracks,
                            newSongRadarPlaylist = uiState.newSongRadarPlaylist,
                            privateDjTracks = uiState.privateDjTracks,
                            simiSongsTracks = uiState.simiSongsTracks,
                            likedCoverUrl = uiState.likedMusicCoverUrl,
                            privateDjCoverUrl = uiState.privateDjCoverUrl,
                            onCardClick = handleBigCardClick,
                            onCardPlayClick = onCardPlayClick,
                            cardWidth = homeMetrics.bigCardWidth,
                            cardHeight = homeMetrics.bigCardHeight,
                            cardSpacing = homeMetrics.bigCardSpacing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp, bottom = 12.dp)
                        )
                    }
                }

                ScreenLayoutMode.TABLET_PORTRAIT,
                ScreenLayoutMode.COMPACT_PORTRAIT -> {
                    item(key = "daily_recommend_wall") {
                        val posterSizingModifier = if (homeMetrics.mode == ScreenLayoutMode.TABLET_PORTRAIT) {
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = homeMetrics.horizontalMargin, vertical = 10.dp)
                                .height(homeMetrics.tabletPortraitBannerHeight)
                                .testTag("home_tablet_portrait_banner")
                        } else {
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = homeMetrics.horizontalMargin, vertical = 10.dp)
                                .aspectRatio(1.08f)
                        }
                        DailyRecommendPosterWall(
                            tracks = uiState.tracks,
                            onClick = { onPosterWallClick(uiState.tracks, "每日推荐", uiState.tracks.firstOrNull()?.coverUrl) },
                            isAnimating = isPosterWallAnimating,
                            modifier = posterSizingModifier
                        )
                    }

                    item(key = "favorite_recommended_songs_section") {
                        FavoriteRecommendedSongsSection(
                            title = uiState.favoriteSectionTitle,
                            tracks = uiState.favoriteTracks,
                            onTrackClick = onFavoriteTrackClick,
                            onTrackLongClick = { selectedTrackForAction = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 18.dp)
                        )
                    }

                    item(key = "big_card_playlists_section") {
                        BigCardPlaylistsSection(
                            tracks = uiState.tracks,
                            favoriteTracks = uiState.favoriteTracks,
                            radarTracks = uiState.radarTracks,
                            radarPlaylist = uiState.radarPlaylist,
                            newSongRadarTracks = uiState.newSongRadarTracks,
                            newSongRadarPlaylist = uiState.newSongRadarPlaylist,
                            privateDjTracks = uiState.privateDjTracks,
                            simiSongsTracks = uiState.simiSongsTracks,
                            likedCoverUrl = uiState.likedMusicCoverUrl,
                            privateDjCoverUrl = uiState.privateDjCoverUrl,
                            onCardClick = handleBigCardClick,
                            onCardPlayClick = onCardPlayClick,
                            cardWidth = homeMetrics.bigCardWidth,
                            cardHeight = homeMetrics.bigCardHeight,
                            cardSpacing = homeMetrics.bigCardSpacing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 28.dp, bottom = 16.dp)
                        )
                    }
                }
            }
        }
                }
                }

        }
        }
        // 顶部渐进式高斯模糊导航栏
        HomeCollapsedTopBar(
            collapseFractionProvider = { collapseFractionState.value },
            statusBarHeight = statusBarHeight,
            backdrop = homeBackdrop,
            avatarUrl = avatarUrl,
            displayName = displayName,
            onAvatarClick = onAvatarClick,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
    }

    RetainedMusicFeed(!split) { feedContent() }
    if (split) {
        uiState.activePlaylistDetail?.let { detail ->
            val fallbackBackdrop = rememberLayerBackdrop { drawContent() }
            val glassBackdrop = LocalGlassBackdrop.current ?: fallbackBackdrop
            PlaylistDetailScreen(
                detail, glassBackdrop, onClosePlaylistDetail,
                { track -> onPlaylistTrackClick(track, detail.tracks) },
                { onPlayAll(detail.tracks) },
                onShufflePlay = { onShufflePlay(detail.tracks) },
                listState = detailListState,
                onTrackLikedChanged = onTrackLikedChanged,
                onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                defaultStyle = homeDetailDefaultStyle(detail)
            )
        }
    } else {
        HorizontalSlideOverlayContainer(
            visible = uiState.activePlaylistDetail != null,
            animateExit = isForeground,
            modifier = Modifier.zIndex(20f)
        ) { isTransitioning ->
            val displayDetail = uiState.activePlaylistDetail ?: lastPlaylistDetail.value
            displayDetail?.let { detail ->
                androidx.compose.runtime.key(playlistOpenCounter.intValue) {
                    val fallbackBackdrop = rememberLayerBackdrop { drawContent() }
                    val glassBackdrop = LocalGlassBackdrop.current ?: fallbackBackdrop
                    PlaylistDetailScreen(
                        detail = detail,
                        isLoading = false,
                        listState = detailListState,
                        backdrop = glassBackdrop,
                        onClose = onClosePlaylistDetail,
                        onPlayTrack = { track -> onPlaylistTrackClick(track, detail.tracks) },
                        onPlayAll = { onPlayAll(detail.tracks) },
                        onShufflePlay = { onShufflePlay(detail.tracks) },
                        onTrackLikedChanged = onTrackLikedChanged,
                        onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                        defaultStyle = homeDetailDefaultStyle(detail),
                        isTransitioning = isTransitioning
                    )
                }
            }
        }
    }

    selectedTrackForAction?.let { track ->
        TrackActionSheet(
            track = track,
            onDismiss = { selectedTrackForAction = null },
            onToggleLiked = { t, willBeLiked ->
                onTrackLikedChanged?.invoke(t, willBeLiked)
            },
            onTrackAddedToPlaylist = { playlistId, t ->
                onTrackAddedToPlaylist?.invoke(playlistId, t)
            }
        )
    }
    }
}

internal fun homeDetailDefaultStyle(detail: PlaylistDetail): PlaylistDetailStyle =
    if (detail.id == -1001L || detail.name == "每日推荐") {
        PlaylistDetailStyle.DYNAMIC_POSTER_WALL
    } else {
        PlaylistDetailStyle.FULL_COVER
    }

@Composable
private fun HomeCollapsedTopBar(
    collapseFractionProvider: () -> Float,
    statusBarHeight: Dp,
    backdrop: Backdrop,
    avatarUrl: String?,
    displayName: String?,
    onAvatarClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    AppleMusicMorphingTopBar(
        title = "首页",
        collapseFractionProvider = collapseFractionProvider,
        statusBarHeight = statusBarHeight,
        backdrop = backdrop,
        contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
        modifier = modifier,
        trailingContent = {
            UserAvatarButton(
                avatarUrl = avatarUrl,
                displayName = displayName,
                // 顶栏右侧头像尺寸
                size = 46.dp,
                onClick = { onAvatarClick?.invoke() }
            )
        }
    )
}

private enum class HomeTabletSpreadSlot {
    LeftPoster,
    RightTopFavorites,
    RightBottomHeader,
    RightBottomCards
}

/**
 * 平板横屏一屏填满双栏容器：
 * 先按真实字体与屏幕缩放实测右上「专属精选」及右下「推荐歌单」标题高度，
 * 再将剩余高度精确分配给推荐歌单卡片并同步拉伸左栏「每日推荐」海报墙，
 * 保证左右双栏顶底光学齐平、填满顶栏至悬浮底栏间的全部可视高度且刚好不能上滑。
 */
@Composable
private fun HomeTabletLandscapeSpread(
    leftWidth: Dp,
    gap: Dp,
    startPadding: Dp,
    leftTopOffset: Dp,
    targetHeight: Dp,
    minSectionGap: Dp,
    preferredSectionGap: Dp,
    minCardHeight: Dp,
    maxCardHeight: Dp,
    minCardWidth: Dp,
    maxCardWidth: Dp,
    modifier: Modifier = Modifier,
    left: @Composable () -> Unit,
    topRight: @Composable () -> Unit,
    bottomRightHeader: @Composable () -> Unit,
    bottomRightCards: @Composable (cardWidth: Dp, cardHeight: Dp) -> Unit
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val totalWidth = constraints.maxWidth
        val startPx = startPadding.roundToPx().coerceIn(0, totalWidth)
        val gapPx = gap.roundToPx().coerceAtMost((totalWidth - startPx).coerceAtLeast(0))
        val maxLeftPx = (totalWidth - startPx - gapPx).coerceAtLeast(0)
        val leftPx = leftWidth.roundToPx().coerceIn(0, maxLeftPx)
        val rightX = startPx + leftPx + gapPx
        val rightPx = (totalWidth - rightX).coerceAtLeast(0)
        val targetHeightPx = targetHeight.roundToPx().coerceAtLeast(1)

        val rightUnboundedConstraints = Constraints(
            minWidth = rightPx,
            maxWidth = rightPx,
            minHeight = 0,
            maxHeight = Constraints.Infinity
        )
        val favPlaceables = subcompose(HomeTabletSpreadSlot.RightTopFavorites, topRight).map {
            it.measure(rightUnboundedConstraints)
        }
        val favHeightPx = favPlaceables.maxOfOrNull { it.height } ?: 0

        val bottomHeaderPlaceables = subcompose(HomeTabletSpreadSlot.RightBottomHeader, bottomRightHeader).map {
            it.measure(rightUnboundedConstraints)
        }
        val bottomHeaderHeightPx = bottomHeaderPlaceables.maxOfOrNull { it.height } ?: 0

        val minGapPx = minSectionGap.roundToPx().coerceAtLeast(0)
        val preferredGapPx = preferredSectionGap.roundToPx().coerceAtLeast(minGapPx)
        val minCardPx = minCardHeight.roundToPx().coerceAtLeast(1)
        val maxCardPx = maxCardHeight.roundToPx().coerceAtLeast(minCardPx)

        val availableWithPreferredGap = targetHeightPx - favHeightPx - preferredGapPx - bottomHeaderHeightPx
        val availableWithMinGap = targetHeightPx - favHeightPx - minGapPx - bottomHeaderHeightPx
        val resolvedCardHeightPx = when {
            availableWithPreferredGap >= minCardPx -> availableWithPreferredGap.coerceAtMost(maxCardPx)
            availableWithMinGap >= minCardPx -> availableWithMinGap.coerceAtMost(maxCardPx)
            else -> minCardPx
        }
        val resolvedCardHeightDp = resolvedCardHeightPx.toDp()
        val resolvedCardWidthDp = maxOf(
            minCardWidth,
            (resolvedCardHeightDp * 0.75f).coerceIn(minCardWidth, maxCardWidth)
        )

        val bottomCardsPlaceables = subcompose(HomeTabletSpreadSlot.RightBottomCards) {
            bottomRightCards(resolvedCardWidthDp, resolvedCardHeightDp)
        }.map {
            it.measure(rightUnboundedConstraints)
        }
        val bottomCardsHeightPx = bottomCardsPlaceables.maxOfOrNull { it.height } ?: resolvedCardHeightPx

        val minRequiredRightPx = favHeightPx + minGapPx + bottomHeaderHeightPx + bottomCardsHeightPx
        val totalHeight = maxOf(targetHeightPx, minRequiredRightPx)
        val bottomHeaderY = (totalHeight - bottomHeaderHeightPx - bottomCardsHeightPx)
            .coerceAtLeast(favHeightPx + minGapPx)
        val bottomCardsY = bottomHeaderY + bottomHeaderHeightPx

        val topOffsetPx = leftTopOffset.roundToPx().coerceIn(0, (totalHeight - 1).coerceAtLeast(0))
        val leftHeightPx = (totalHeight - topOffsetPx).coerceAtLeast(1)
        val leftPlaceables = subcompose(HomeTabletSpreadSlot.LeftPoster, left).map {
            it.measure(Constraints.fixed(leftPx, leftHeightPx))
        }

        layout(totalWidth, totalHeight) {
            leftPlaceables.forEach { it.placeRelative(startPx, topOffsetPx) }
            favPlaceables.forEach { it.placeRelative(rightX, 0) }
            bottomHeaderPlaceables.forEach { it.placeRelative(rightX, bottomHeaderY) }
            bottomCardsPlaceables.forEach { it.placeRelative(rightX, bottomCardsY) }
        }
    }
}

/**
 * 首页左右同步等高双栏容器：先测量右栏真实内容高度（兼容内部 HorizontalPager / LazyRow，不触发 IntrinsicSize），
 * 再按右栏高度精确同步左栏每日推荐海报墙，使其顶底光学齐平且不溢出。
 */
@Composable
private fun HomeSyncedTwoColumnLayout(
    leftWidth: Dp,
    gap: Dp,
    startPadding: Dp,
    leftTopOffset: Dp,
    minHeight: Dp,
    modifier: Modifier = Modifier,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit
) {
    Layout(
        modifier = modifier,
        content = {
            Box(Modifier.fillMaxSize()) { left() }
            Box(Modifier.fillMaxWidth()) { right() }
        }
    ) { measurables, constraints ->
        val totalWidth = constraints.maxWidth
        val startPx = startPadding.roundToPx().coerceIn(0, totalWidth)
        val gapPx = gap.roundToPx().coerceAtMost((totalWidth - startPx).coerceAtLeast(0))
        val maxLeftPx = (totalWidth - startPx - gapPx).coerceAtLeast(0)
        val leftPx = leftWidth.roundToPx().coerceIn(0, maxLeftPx)
        val rightX = startPx + leftPx + gapPx
        val rightPx = (totalWidth - rightX).coerceAtLeast(0)

        val rightPlaceable = measurables[1].measure(
            Constraints(
                minWidth = rightPx,
                maxWidth = rightPx,
                minHeight = 0,
                maxHeight = Constraints.Infinity
            )
        )

        val totalHeight = maxOf(rightPlaceable.height, minHeight.roundToPx())
        val topOffsetPx = leftTopOffset.roundToPx().coerceIn(0, (totalHeight - 1).coerceAtLeast(0))
        val leftHeightPx = (totalHeight - topOffsetPx).coerceAtLeast(1)
        val leftPlaceable = measurables[0].measure(Constraints.fixed(leftPx, leftHeightPx))

        layout(totalWidth, totalHeight) {
            leftPlaceable.placeRelative(startPx, topOffsetPx)
            rightPlaceable.placeRelative(rightX, 0)
        }
    }
}

@Composable
private fun DailyRecommendPosterWall(
    tracks: List<Track>,
    onClick: () -> Unit,
    isAnimating: Boolean = true,
    modifier: Modifier = Modifier
) {
    val wallCovers = remember(tracks) {
        tracks.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }
    }
    val pressState = rememberBouncyPressState(pressedScale = BouncyClickableDefaults.LargeCardPressedScale)

    Box(
        modifier = modifier
            .bouncyPressClickable(
                state = pressState,
                onClick = onClick
            )
            // 海报墙卡片超椭圆圆角
            .squircleClip(24.dp)
            .background(PosterWallSurface)
    ) {
        ScrollingPosterWall(
            covers = wallCovers,
            isAnimating = isAnimating,
            isPausedProvider = { pressState.isAnimating },
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        // 底部标题可读性暗角渐变：从 50% 高度开始过渡至 72% 不透明黑
                        0.50f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.72f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "每日推荐",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5f).sp
            )
            Text(
                text = "今天，听点喜欢的",
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun DailyTrackRow(
    track: Track,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .squircleClip(10.dp)
                .background(AppTheme.colors.placeholder),
            contentAlignment = Alignment.Center
        ) {
            if (!track.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = track.coverUrl,
                    contentDescription = "歌曲封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = HomePrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artists.joinToString(" / ") { it.name }.ifBlank { "未知歌手" },
                color = HomeSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.album.title,
                color = HomeSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeErrorState(
    message: String?,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_warning),
                contentDescription = null,
                tint = colors.errorIcon,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = message ?: "获取每日推荐失败",
                color = colors.errorContent,
                fontSize = 13.sp
            )
            Button(
                onClick = onRetryClick,
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                Text(text = "重试")
            }
        }
    }
}

@Composable
private fun HomeEmptyState(
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "暂无每日推荐",
                color = HomePrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "请先确认登录状态，然后刷新",
                color = HomeSecondary,
                fontSize = 12.sp
            )
            Button(
                onClick = onRefreshClick,
                colors = ButtonDefaults.buttonColorsPrimary()
            ) {
                Text(text = "刷新")
            }
        }
    }
}

enum class BigCardType {
    DAILY_RECOMMEND,
    RADAR_PLAYLIST,
    HEART_MODE,
    PRIVATE_DJ,
    SIMI_SONGS,
    NEW_SONG_RADAR
}

data class BigCardItem(
    val type: BigCardType,
    val title: String,
    val subtitle: String,
    val coverUrl: String? = null,
    val previewTracks: List<Track> = emptyList(),
    val defaultGradient: List<Color>
)

/**
 * 单行自适应字号标题：超出可用宽度时按步长缩小字号，保持单行显示
 */
@Composable
private fun AutoFitSingleLineTitle(
    text: String,
    modifier: Modifier = Modifier,
    maxFontSize: TextUnit = 20.sp,
    minFontSize: TextUnit = 11.sp,
    color: Color = HomePrimary,
    fontWeight: FontWeight = FontWeight.Bold
) {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier) {
        val availableWidthPx = constraints.maxWidth
        val calculatedFontSize = remember(text, availableWidthPx, density) {
            if (availableWidthPx <= 0) {
                maxFontSize
            } else {
                val maxStyle = TextStyle(
                    fontSize = maxFontSize,
                    fontWeight = fontWeight
                )
                val fullResult = textMeasurer.measure(
                    text = text,
                    style = maxStyle,
                    maxLines = 1,
                    softWrap = false
                )
                val fullWidth = fullResult.size.width

                if (fullWidth <= availableWidthPx) {
                    maxFontSize
                } else {
                    // 按宽度比例初算字号，乘 0.98 预留微小边距
                    val ratio = availableWidthPx.toFloat() / fullWidth.toFloat()
                    var currentSp = (maxFontSize.value * ratio * 0.98f)
                        .coerceIn(minFontSize.value, maxFontSize.value)

                    // 若仍超宽则以 0.5sp 为步长递减至单行可容纳
                    while (currentSp > minFontSize.value) {
                        val testWidth = textMeasurer.measure(
                            text = text,
                            style = TextStyle(fontSize = currentSp.sp, fontWeight = fontWeight),
                            maxLines = 1,
                            softWrap = false
                        ).size.width
                        if (testWidth <= availableWidthPx) {
                            break
                        }
                        currentSp -= 0.5f
                    }
                    currentSp.sp
                }
            }
        }

        Text(
            text = text,
            color = color,
            fontSize = calculatedFontSize,
            fontWeight = fontWeight,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FavoriteRecommendedSongsSection(
    title: String,
    tracks: List<Track>,
    onTrackClick: (Track) -> Unit,
    onTrackLongClick: (Track) -> Unit = {},
    modifier: Modifier = Modifier,
    startContentPadding: Dp = 20.dp,
    endContentPadding: Dp = 44.dp,
    coverSize: Dp = 54.dp,
    rowVerticalPadding: Dp = 8.dp,
    rowsPerColumn: Int = 4,
    compactHeader: Boolean = false
) {
    val displayTracks = if (tracks.isNotEmpty()) tracks else remember {
        listOf(
            Track(
                id = 2650821035L,
                title = "如果",
                artists = listOf(Artist(id = 1L, name = "菠萝赛东 / Bo Peep")),
                album = Album(id = 1L, title = "如果", coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg"),
                coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg",
                recommendReason = "❤️ 悲伤联盟"
            ),
            Track(
                id = 1827600686L,
                title = "都市传说",
                artists = listOf(Artist(id = 2L, name = "Bo Peep")),
                album = Album(id = 2L, title = "都市传说", coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg"),
                coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg",
                recommendReason = "超76%人播放"
            ),
            Track(
                id = 2101344445L,
                title = "梦影",
                artists = listOf(Artist(id = 3L, name = "黄霄雲")),
                album = Album(id = 3L, title = "梦影", coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg"),
                coverUrl = "http://p1.music.126.net/6y-UleORITEDbvrOLV0Q8A==/5639395138885805.jpg",
                recommendReason = "Hi-Res"
            )
        )
    }

    val songColumns = remember(displayTracks, rowsPerColumn) {
        // 最多展示 18 首，按形态每列 rowsPerColumn 首横向分页
        displayTracks.take(18).chunked(rowsPerColumn.coerceAtLeast(1))
    }

    val pagerState = rememberPagerState(pageCount = { songColumns.size })

    Column(modifier = modifier) {
        AutoFitSingleLineTitle(
            text = title,
            color = HomePrimary,
            maxFontSize = 20.sp,
            minFontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = startContentPadding,
                    end = 20.dp,
                    top = if (compactHeader) 2.dp else 6.dp,
                    bottom = if (compactHeader) 3.dp else 6.dp
                )
        )

        Spacer(modifier = Modifier.height(if (compactHeader) 3.dp else 6.dp))

        HorizontalPager(
            state = pagerState,
            pageSize = object : PageSize {
                override fun androidx.compose.ui.unit.Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int {
                    // 按每栏最小宽度 300dp 计算同屏可显示列数
                    val columns = (availableSpace / 300.dp.roundToPx()).coerceAtLeast(1)
                    return (availableSpace - pageSpacing * (columns - 1)) / columns
                }
            },
            // 右侧预留 44dp 露出下一页边缘，列间距 16dp
            contentPadding = PaddingValues(start = startContentPadding, end = endContentPadding),
            pageSpacing = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val columnTracks = songColumns[page]
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                columnTracks.forEachIndexed { index, track ->
                    SongRecommendRowItem(
                        track = track,
                        onClick = { onTrackClick(track) },
                        onLongClick = { onTrackLongClick(track) },
                        onPlayClick = { onTrackClick(track) },
                        coverSize = coverSize,
                        verticalPadding = rowVerticalPadding
                    )
                    if (index < columnTracks.lastIndex) {
                        HorizontalDivider(
                            color = HomeDivider,
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = coverSize + 12.dp, end = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRecommendRowItem(
    track: Track,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverSize: Dp = 54.dp,
    verticalPadding: Dp = 8.dp
) {
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val coverUrl = (track.coverUrl ?: track.album.coverUrl)?.takeIf { it.isNotBlank() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                hapticFeedbackEnabled = false,
                onClick = onClick,
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                // 喜好推荐单曲缩略图尺寸与圆角
                .size(coverSize)
                .squircleClip(8.dp)
                .background(AppTheme.colors.placeholder),
            contentAlignment = Alignment.Center
        ) {
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl.toCoverThumbnailUrl(180),
                    contentDescription = "歌曲封面",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                color = HomePrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!track.recommendReason.isNullOrBlank()) {
                    SongTagBadge(tag = track.recommendReason)
                }
                Text(
                    text = track.artists.joinToString(" / ") { it.name }.ifBlank { "未知歌手" },
                    color = HomeSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = onPlayClick,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_mini_play),
                contentDescription = "播放",
                tint = HomeSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SongTagBadge(tag: String) {
    val cleanTag = tag.removePrefix("❤️").trim()
    val isVip = cleanTag.equals("VIP", ignoreCase = true)
    val hasHeart = tag.contains("❤️") || cleanTag.contains("红心") || cleanTag.contains("悲伤联盟")
    val isHiRes = cleanTag.equals("Hi-Res", ignoreCase = true) || cleanTag.equals("HiRes", ignoreCase = true)

    val colors = AppTheme.colors
    val badgeBg = colors.tagContainer
    val textColor = colors.tagContent

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(badgeBg)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (hasHeart) {
                Icon(
                    painter = painterResource(R.drawable.ic_heart_filled),
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(9.dp)
                )
            }
            Text(
                text = cleanTag,
                color = textColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun rememberHomeBigCards(
    tracks: List<Track>,
    favoriteTracks: List<Track>,
    radarTracks: List<Track>,
    radarPlaylist: RadarPlaylistData?,
    newSongRadarTracks: List<Track>,
    newSongRadarPlaylist: RadarPlaylistData?,
    privateDjTracks: List<Track>,
    simiSongsTracks: List<Track>,
    likedCoverUrl: String?,
    privateDjCoverUrl: String?
): List<BigCardItem> {
    val defaultRecommendCover = favoriteTracks.firstOrNull()?.coverUrl
        ?: tracks.firstOrNull()?.coverUrl

    val djCover = privateDjCoverUrl?.takeIf { it.isNotBlank() }
        ?: privateDjTracks.firstOrNull()?.coverUrl
        ?: defaultRecommendCover

    val simiDisplayTracks = remember(simiSongsTracks, favoriteTracks, tracks) {
        when {
            simiSongsTracks.isNotEmpty() -> simiSongsTracks
            favoriteTracks.isNotEmpty() -> favoriteTracks
            else -> tracks
        }
    }
    val simiLeadTrack = simiDisplayTracks.firstOrNull()
    val simiCompanionText = remember(simiDisplayTracks) {
        val titles = simiDisplayTracks.map { it.title }.filter { it.isNotBlank() }.take(3)
        if (titles.isNotEmpty()) titles.joinToString("、") else "从你喜欢的歌听起"
    }

    return remember(
        tracks,
        favoriteTracks,
        radarTracks,
        radarPlaylist,
        newSongRadarTracks,
        newSongRadarPlaylist,
        likedCoverUrl,
        djCover,
        simiDisplayTracks,
        simiLeadTrack,
        simiCompanionText
    ) {
        listOf(
            BigCardItem(
                type = BigCardType.RADAR_PLAYLIST,
                title = "雷达歌单",
                subtitle = radarPlaylist?.description?.ifBlank { "反复聆听你爱的歌" } ?: "反复聆听你爱的歌",
                coverUrl = radarPlaylist?.coverUrl ?: radarTracks.firstOrNull()?.coverUrl ?: tracks.getOrNull(1)?.coverUrl,
                defaultGradient = listOf(Color(0xFF8A2387), Color(0xFFE94057), Color(0xFFF27121))
            ),
            BigCardItem(
                type = BigCardType.HEART_MODE,
                title = "心动模式",
                subtitle = "红心歌曲和相似推荐",
                coverUrl = likedCoverUrl ?: tracks.getOrNull(0)?.coverUrl,
                defaultGradient = listOf(Color(0xFF2C3E50), Color(0xFFFD746C))
            ),
            BigCardItem(
                type = BigCardType.PRIVATE_DJ,
                title = "私人 DJ",
                subtitle = "你的全天候音乐助理",
                coverUrl = djCover,
                defaultGradient = listOf(Color(0xFF141E30), Color(0xFF243B55))
            ),
            BigCardItem(
                type = BigCardType.NEW_SONG_RADAR,
                title = "新歌雷达",
                subtitle = newSongRadarPlaylist?.description?.ifBlank { "发现最新发行的好歌" } ?: "发现最新发行的好歌",
                coverUrl = newSongRadarPlaylist?.coverUrl
                    ?: newSongRadarTracks.firstOrNull()?.coverUrl
                    ?: tracks.getOrNull(4)?.coverUrl
                    ?: tracks.getOrNull(2)?.coverUrl,
                defaultGradient = listOf(Color(0xFF1A2A6C), Color(0xFFB21F1F), Color(0xFFFDBB2D))
            ),
            BigCardItem(
                type = BigCardType.SIMI_SONGS,
                title = "相似歌曲",
                subtitle = simiCompanionText,
                coverUrl = simiLeadTrack?.coverUrl,
                previewTracks = simiDisplayTracks.take(3),
                defaultGradient = listOf(Color(0xFF9E8B83), Color(0xFF7A6861))
            )
        )
    }
}

@Composable
private fun BigCardPlaylistsHeader(
    startContentPadding: Dp = 20.dp,
    endContentPadding: Dp = 20.dp,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "推荐歌单",
            color = HomePrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                start = startContentPadding,
                end = endContentPadding,
                top = if (compact) 2.dp else 6.dp,
                bottom = if (compact) 3.dp else 6.dp
            )
        )
        Spacer(modifier = Modifier.height(if (compact) 4.dp else 8.dp))
    }
}

@Composable
private fun BigCardPlaylistsRow(
    cards: List<BigCardItem>,
    onCardClick: (BigCardItem) -> Unit,
    onCardPlayClick: (BigCardItem) -> Unit,
    modifier: Modifier = Modifier,
    startContentPadding: Dp = 20.dp,
    endContentPadding: Dp = 20.dp,
    cardWidth: Dp = 160.dp,
    cardHeight: Dp = 215.dp,
    cardSpacing: Dp = 14.dp
) {
    LazyRow(
        contentPadding = PaddingValues(start = startContentPadding, end = endContentPadding),
        horizontalArrangement = Arrangement.spacedBy(cardSpacing),
        modifier = modifier
    ) {
        items(cards, key = { it.type.name }) { card ->
            BigCardPlaylistItem(
                card = card,
                onClick = { onCardClick(card) },
                onPlayClick = { onCardPlayClick(card) },
                cardWidth = cardWidth,
                cardHeight = cardHeight,
                modifier = Modifier
            )
        }
    }
}

@Composable
private fun BigCardPlaylistsSection(
    tracks: List<Track>,
    favoriteTracks: List<Track>,
    radarTracks: List<Track>,
    radarPlaylist: RadarPlaylistData?,
    newSongRadarTracks: List<Track>,
    newSongRadarPlaylist: RadarPlaylistData?,
    privateDjTracks: List<Track>,
    simiSongsTracks: List<Track>,
    likedCoverUrl: String?,
    privateDjCoverUrl: String?,
    onCardClick: (BigCardItem) -> Unit,
    onCardPlayClick: (BigCardItem) -> Unit,
    modifier: Modifier = Modifier,
    startContentPadding: Dp = 20.dp,
    endContentPadding: Dp = 20.dp,
    cardWidth: Dp = 160.dp,
    cardHeight: Dp = 215.dp,
    cardSpacing: Dp = 14.dp
) {
    val cards = rememberHomeBigCards(
        tracks = tracks,
        favoriteTracks = favoriteTracks,
        radarTracks = radarTracks,
        radarPlaylist = radarPlaylist,
        newSongRadarTracks = newSongRadarTracks,
        newSongRadarPlaylist = newSongRadarPlaylist,
        privateDjTracks = privateDjTracks,
        simiSongsTracks = simiSongsTracks,
        likedCoverUrl = likedCoverUrl,
        privateDjCoverUrl = privateDjCoverUrl
    )

    Column(modifier = modifier) {
        BigCardPlaylistsHeader(
            startContentPadding = startContentPadding,
            endContentPadding = endContentPadding
        )
        BigCardPlaylistsRow(
            cards = cards,
            onCardClick = onCardClick,
            onCardPlayClick = onCardPlayClick,
            startContentPadding = startContentPadding,
            endContentPadding = endContentPadding,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            cardSpacing = cardSpacing,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BigCardPlaylistItem(
    card: BigCardItem,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 160.dp,
    cardHeight: Dp = 215.dp
) {
    if (card.type == BigCardType.SIMI_SONGS) {
        SimiSongsRoamStyleCard(
            card = card,
            onClick = onClick,
            onPlayClick = onPlayClick,
            cardWidth = cardWidth,
            cardHeight = cardHeight,
            modifier = modifier
        )
        return
    }

    val context = LocalContext.current
    val coverUrl = card.coverUrl
    val fallbackExtendColor = remember(card.type, card.defaultGradient) {
        if (card.type == BigCardType.PRIVATE_DJ && coverUrl.isNullOrBlank()) {
            Color(0xFF7A7C80)
        } else {
            card.defaultGradient.lastOrNull() ?: Color(0xFF262C30)
        }
    }
    val cachedExtendColor = remember(coverUrl) { getCachedBottomEdgeColor(coverUrl) }
    var extendColor by remember(card.type, coverUrl, cachedExtendColor) {
        mutableStateOf(cachedExtendColor ?: fallbackExtendColor)
    }

    LaunchedEffect(coverUrl, cachedExtendColor) {
        if (cachedExtendColor != null || coverUrl.isNullOrBlank()) return@LaunchedEffect
        extractCachedBottomEdgeColor(context, coverUrl)?.let { extracted ->
            extendColor = extracted
        }
    }

    val animatedExtendColor by animateColorAsState(
        targetValue = extendColor,
        // 卡片底部取色背景过渡时长（ms）
        animationSpec = tween(durationMillis = 350),
        label = "bigCardExtendBg"
    )

    Box(
        modifier = modifier
            // 推荐歌单大卡片宽高与超椭圆圆角
            .width(cardWidth)
            .height(cardHeight)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = onClick
            )
            .squircleClip(18.dp)
            .drawBehind { drawRect(animatedExtendColor) }
    ) {
        // 顶部 1:1 完整正方形封面，避免左右裁剪
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .align(Alignment.TopCenter)
        ) {
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = coverUrl.toCoverThumbnailUrl(360),
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (card.type == BigCardType.PRIVATE_DJ) {
                // 私人 DJ 无封面时的手绘线条默认插画
                PrivateDjCardArtwork()
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(card.defaultGradient))
                )
            }
        }

        // 封面下沿到底部取色区域的纵向渐变遮罩（54% 处开始过渡，74% 处完全转为背景色）
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.54f to Color.Transparent,
                        0.66f to animatedExtendColor.copy(alpha = 0.70f),
                        0.74f to animatedExtendColor,
                        1.0f to animatedExtendColor
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(
                    horizontal = 14.dp,
                    vertical = when {
                        cardHeight < 192.dp -> 10.dp
                        cardHeight < 208.dp -> 12.dp
                        else -> 14.dp
                    }
                ),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = card.title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = card.subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onPlayClick
                    )
                    .clip(CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_mini_play),
                    contentDescription = "播放",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * 首页「相似歌曲」卡片：复用电台页「从你喜欢的歌曲开始漫游」的视觉样式
 * （封面主色提取背景 + 顶部歌名 + 中部三张错落叠放封面 + 底部深色半透明底栏与直接播放）
 */
@Composable
private fun SimiSongsRoamStyleCard(
    card: BigCardItem,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 160.dp,
    cardHeight: Dp = 215.dp
) {
    val context = LocalContext.current
    val leadTrack = card.previewTracks.firstOrNull()
    val firstCover = leadTrack?.coverUrl ?: card.coverUrl
    val secondCover = card.previewTracks.getOrNull(1)?.coverUrl ?: firstCover
    val thirdCover = card.previewTracks.getOrNull(2)?.coverUrl ?: secondCover ?: firstCover
    val seedId = leadTrack?.id ?: 0L
    val cachedColor = remember(firstCover) { getCachedDominantDarkColor(firstCover) }
    var dominantColor by remember(seedId, cachedColor) {
        mutableStateOf(cachedColor ?: deriveDarkHueFromId(seedId))
    }

    LaunchedEffect(firstCover, cachedColor) {
        if (cachedColor != null || firstCover.isNullOrBlank()) return@LaunchedEffect
        extractCachedDominantDarkColor(context, firstCover)?.let { extracted ->
            dominantColor = extracted
        }
    }

    val animatedBgState = animateColorAsState(
        targetValue = dominantColor,
        // 相似歌曲卡片主色背景过渡时长（ms）
        animationSpec = tween(durationMillis = 350),
        label = "simiSongsRoamBg"
    )

    val topSongTitle = leadTrack?.title?.takeIf { it.isNotBlank() } ?: "从你喜欢的歌听起"

    Box(
        modifier = modifier
            // 卡片尺寸、超椭圆圆角与描边宽度
            .width(cardWidth)
            .height(cardHeight)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = onClick
            )
            .squircleClip(18.dp)
            .drawBehind { drawRect(animatedBgState.value) }
            .squircleBorder(0.5.dp, AppTheme.colors.coverBorder, 18.dp)
    ) {
        val isCompactCard = cardHeight < 204.dp
        val coverStackScale = (cardHeight / 206.dp).coerceIn(0.78f, 1f)
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 上半部分：起点歌名 + 三张错落叠放专辑封面，随卡片高度居中并按需微缩防裁切
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(top = if (isCompactCard) 10.dp else 12.dp, bottom = if (isCompactCard) 4.dp else 6.dp)
            ) {
                Text(
                    text = topSongTitle,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    RoamStaggeredCoverStack(
                        firstCoverUrl = firstCover,
                        secondCoverUrl = secondCover,
                        thirdCoverUrl = thirdCover,
                        contentDescription = topSongTitle,
                        modifier = Modifier.graphicsLayer {
                            scaleX = coverStackScale
                            scaleY = coverStackScale
                        }
                    )
                }
            }

            // 下半部分：半透明深色底栏（标题、关联歌名与播放按钮）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // 底部信息栏半透明暗色底不透明度
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 14.dp, vertical = if (isCompactCard) 10.dp else 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = card.title,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = card.subtitle,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .bouncyClickable(
                                pressedScale = BouncyClickableDefaults.CompactPressedScale,
                                onClick = onPlayClick
                            )
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_mini_play),
                            contentDescription = "播放",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivateDjCardArtwork() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFE2E3E5), Color(0xFFCDCECF), Color(0xFFBCBDC0))
                )
            )
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeColor = Color(0xFF4A4B4D).copy(alpha = 0.65f)
            val lightLineColor = Color(0xFF6B6C6F).copy(alpha = 0.35f)

            // 顶部横向手绘草图线条
            drawRect(
                color = Color(0xFF2C2D2F),
                topLeft = androidx.compose.ui.geometry.Offset(16.dp.toPx(), 22.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(size.width * 0.7f, 3.5.dp.toPx())
            )
            // 装饰草图刻度线
            drawLine(
                color = strokeColor,
                start = androidx.compose.ui.geometry.Offset(16.dp.toPx(), 18.dp.toPx()),
                end = androidx.compose.ui.geometry.Offset(26.dp.toPx(), 18.dp.toPx()),
                strokeWidth = 1.5.dp.toPx()
            )

            // 中心唱片/DJ 艺术草图同心圆弧
            val centerX = size.width * 0.5f
            val centerY = size.height * 0.38f
            drawCircle(
                color = lightLineColor,
                radius = 36.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(centerX, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = lightLineColor,
                radius = 24.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(centerX, centerY),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = strokeColor,
                radius = 12.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(centerX, centerY)
            )

            // 耳机外拱手绘曲线
            drawArc(
                color = Color(0xFF333333),
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(centerX - 46.dp.toPx(), centerY - 40.dp.toPx()),
                size = androidx.compose.ui.geometry.Size(92.dp.toPx(), 80.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx())
            )
        }

        // 顶部编号 "01" 手绘标注
        Text(
            text = "01",
            color = Color(0xFF333333).copy(alpha = 0.75f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp)
        )
    }
}
