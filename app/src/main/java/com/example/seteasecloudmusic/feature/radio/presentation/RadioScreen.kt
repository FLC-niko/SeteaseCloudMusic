package com.example.seteasecloudmusic.feature.radio.presentation

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.AppPullToRefresh
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleBorder
import top.yukonga.miuix.kmp.squircle.squircleClip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.seteasecloudmusic.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import com.example.seteasecloudmusic.core.model.Album
import com.example.seteasecloudmusic.core.model.Artist
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.components.AmbientTopPinkBackground
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMorphingTopBar
import com.example.seteasecloudmusic.core.ui.components.AppleMusicTopBarDefaults
import com.example.seteasecloudmusic.core.ui.components.HorizontalSlideOverlayContainer
import com.example.seteasecloudmusic.core.ui.components.RoamStaggeredCoverStack
import com.example.seteasecloudmusic.core.ui.components.UserAvatarButton
import com.example.seteasecloudmusic.core.ui.components.deriveDarkHueFromId
import com.example.seteasecloudmusic.core.ui.components.extractCachedDominantDarkColor
import com.example.seteasecloudmusic.core.ui.components.getCachedDominantDarkColor
import com.example.seteasecloudmusic.core.ui.components.rememberAppleMusicCollapseFraction
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailScreen
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailStyle
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.presentation.trySyncExtractColor
import com.example.seteasecloudmusic.feature.radio.domain.model.ArtistHotSectionData
import com.example.seteasecloudmusic.feature.radio.domain.model.FollowedArtistSectionData
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioArtistHotItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioArtistItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioFollowedArtistNewSongItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioMoodItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioPlaylistItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioRadarItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioRoamItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioToplistItem
import com.example.seteasecloudmusic.feature.radio.domain.model.RadioTrendItem
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.util.Locale

private val RadioBackground: Color
    @Composable
    get() = AppTheme.colors.background
private val RadioTextPrimary: Color
    @Composable
    get() = AppTheme.colors.textPrimary
private val RadioTextSecondary: Color
    @Composable
    get() = AppTheme.colors.textSecondary
private val RadioAccent: Color
    @Composable
    get() = AppTheme.colors.accent
private val RadioCoverBorder: Color
    @Composable
    get() = AppTheme.colors.coverBorder
// 横向滚动方形卡片默认边长（dp）
private val RadioHorizontalCardWidth = 160.dp
// 卡片封面连续曲率圆角半径（dp）
private val RadioCoverCornerRadius = 12.dp

// 排行榜装饰柱状图各柱相对高度比例（0~1）
private val ToplistBarHeights = floatArrayOf(0.42f, 0.78f, 0.56f, 0.96f, 0.64f)
// 雷达卡片顶部渐变遮罩停靠点：0%~24% 由黑 0.22 过渡到透明，衬托左上角播放量
private val RadarTopScrimBrush = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.22f),
    0.24f to Color.Transparent,
    1.0f to Color.Transparent
)
// 艺人热门卡片底部渐变遮罩停靠点：68%~100% 由透明过渡到黑 0.45，衬托左下角艺人名称
private val ArtistHotBottomScrimBrush = Brush.verticalGradient(
    0.0f to Color.Transparent,
    0.68f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.45f)
)
// 趋势/心情卡片双端渐变遮罩停靠点：顶部 0%~22% 压暗 0.28，底部 78%~100% 压暗 0.48
private val OverlayCardScrimBrush = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.28f),
    0.22f to Color.Transparent,
    0.78f to Color.Transparent,
    1.0f to Color.Black.copy(alpha = 0.48f)
)

/**
 * 电台页路由入口，负责前台回调触发、打开详情前的封面同步取色预热以及 ViewModel 状态绑定。
 */
@Composable
fun RadioRoute(
    topContentPadding: Dp,
    bottomContentPadding: Dp = 180.dp, // 底部留白（避让导航底栏与悬浮播放条）
    avatarUrl: String? = null,
    displayName: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onArtistClick: ((artistId: Long, artistName: String, artistCoverUrl: String?) -> Unit)? = null,
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null,
    viewModel: RadioViewModel = hiltViewModel(),
    lazyListState: LazyListState = rememberLazyListState(),
    isForeground: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val appIsDark = AppTheme.isDark

    androidx.compose.runtime.LaunchedEffect(isForeground) {
        if (isForeground) {
            viewModel.onEnterForeground()
        }
    }

    RadioScreenContent(
        uiState = uiState,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        avatarUrl = avatarUrl,
        displayName = displayName,
        onAvatarClick = onAvatarClick,
        onArtistClick = onArtistClick,
        onOpenPlaylistDetail = { id, name, coverUrl ->
            // 点击前尝试同步提取封面主题色，减少详情页展开瞬间色块跳变
            trySyncExtractColor(context, coverUrl, isDark = appIsDark)
            viewModel.openPlaylistDetail(id, name, coverUrl)
        },
        onClosePlaylistDetail = viewModel::closePlaylistDetail,
        onPlayTrackInPlaylist = viewModel::playTrackInPlaylist,
        onPlayAllTracks = viewModel::playAllTracks,
        onPlayToplist = viewModel::playToplist,
        onPlayRadar = viewModel::playRadar,
        onPlayRoam = viewModel::playRoam,
        onPlayPlaylist = viewModel::playPlaylist,
        onPlayArtistHot = viewModel::playArtistHot,
        onPlayTrend = viewModel::playTrend,
        onPlayMood = viewModel::playMood,
        onPlayFollowedNewSong = viewModel::playFollowedNewSong,
        onRetryClick = viewModel::onRetryClick,
        lazyListState = lazyListState,
        isForeground = isForeground,
        onRefreshClick = viewModel::onRefreshClick,
        onTrackLikedChanged = onTrackLikedChanged,
        onTrackAddedToPlaylist = onTrackAddedToPlaylist
    )
}

/**
 * 电台页主内容布局，承载折叠顶栏、9 个横向电台分区及平板分栏/手机全屏歌单详情浮层。
 */
@Composable
internal fun RadioScreenContent(
    uiState: RadioUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    avatarUrl: String? = null,
    displayName: String? = null,
    onAvatarClick: (() -> Unit)? = null,
    onArtistClick: ((artistId: Long, artistName: String, artistCoverUrl: String?) -> Unit)? = null,
    onOpenPlaylistDetail: (playlistId: Long, name: String, coverUrl: String?) -> Unit,
    onClosePlaylistDetail: () -> Unit,
    onPlayTrackInPlaylist: (Track, List<Track>) -> Unit,
    onPlayAllTracks: (List<Track>) -> Unit,
    onPlayToplist: (RadioToplistItem) -> Unit,
    onPlayRadar: (RadioRadarItem) -> Unit,
    onPlayRoam: (RadioRoamItem) -> Unit,
    onPlayPlaylist: (RadioPlaylistItem) -> Unit,
    onPlayArtistHot: (RadioArtistHotItem) -> Unit,
    onPlayTrend: (RadioTrendItem) -> Unit,
    onPlayMood: (RadioMoodItem) -> Unit,
    onPlayFollowedNewSong: (RadioFollowedArtistNewSongItem) -> Unit,
    onRetryClick: () -> Unit,
    lazyListState: LazyListState = rememberLazyListState(),
    isForeground: Boolean = true,
    onRefreshClick: () -> Unit = onRetryClick,
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null
) {
    val statusBarHeight = safeTopBarPadding()
    val collapseFractionState = rememberAppleMusicCollapseFraction(
        lazyListState = lazyListState,
        collapseThresholdDp = AppleMusicTopBarDefaults.CollapseThreshold
    )
    val detailListState = rememberSaveable(uiState.activePlaylistDetail?.id, saver = LazyListState.Saver) { LazyListState() }
    var selectedTrackForAction by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(isForeground) {
        if (!isForeground) {
            selectedTrackForAction = null
        }
    }
    val colors = AppTheme.colors
    val radioBgState = rememberUpdatedState(RadioBackground)
    val radioBackdrop = rememberLayerBackdrop {
        drawRect(radioBgState.value)
        drawContent()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
    val window = LocalAdaptiveWindow.current
    val split = window.showDetailAlongside(uiState.activePlaylistDetail != null, maxWidth, maxHeight)
    val feed: @Composable () -> Unit = {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RadioBackground)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(radioBackdrop)
        ) {
            AmbientTopPinkBackground(baseColor = RadioBackground)
        AdaptiveContent(modifier = Modifier.horizontalCutoutSafePadding()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val radioMetrics = computeRadioLayoutMetrics(maxWidth, maxHeight)
        val sectionTopPadding = radioMetrics.sectionTopPadding
        AppPullToRefresh(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefreshClick,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = statusBarHeight + 56.dp) // 下拉指示器避让折叠顶栏高度
        ) {
        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarHeight + 8.dp,
                bottom = bottomContentPadding
            )
        ) {
            // 大标题占位（实体标题与头像在顶部随滑动连续收缩）
            item(key = "radio_large_title") {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AppleMusicTopBarDefaults.HeaderSpacerHeight)
                )
            }

            if (uiState.isLoading) {
                item(key = "radio_loading") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppLoadingIndicator(
                            color = RadioAccent,
                            strokeWidth = 2.dp,
                            size = 24.dp
                        )
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                item(key = "radio_error") {
                    Card(
                        cornerRadius = 16.dp,
                        colors = CardDefaults.defaultColors(color = colors.errorContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                            .bouncyClickable(pressedScale = BouncyClickableDefaults.LargeCardPressedScale) {
                                onRetryClick()
                            }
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
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "轻触可重新加载",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // 1. 排行榜（宽屏与横屏使用左封面 + 右 Top 3 宽幅榜单卡，手机竖屏维持方形卡）
            if (uiState.toplists.isNotEmpty()) {
                item(key = "section_toplist") {
                    ToplistSection(
                        items = uiState.toplists,
                        metrics = radioMetrics,
                        onOpenDetail = { item -> onOpenPlaylistDetail(item.id, item.name, item.coverUrl) },
                        onPlayClick = onPlayToplist,
                        modifier = Modifier.padding(top = radioMetrics.firstSectionTopPadding)
                    )
                }
            }

            // 2. 雷达歌单 (点击卡片打开歌单详情，点击右下角按钮直接播放)
            if (uiState.radarPlaylists.isNotEmpty()) {
                item(key = "section_radar") {
                    val radarTitle = if (!displayName.isNullOrBlank()) "${displayName} 的雷达歌单" else "雷达歌单"
                    RadarSection(
                        title = radarTitle,
                        items = uiState.radarPlaylists,
                        cardSize = radioMetrics.squareCardSize,
                        cardSpacing = radioMetrics.cardSpacing,
                        onOpenDetail = { item -> onOpenPlaylistDetail(item.id, item.title, item.coverUrl) },
                        onPlayClick = onPlayRadar,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 3. 从你喜欢的歌曲开始漫游 (背景封面取色，上下全为歌名)
            if (uiState.roamItems.isNotEmpty()) {
                item(key = "section_roam") {
                    RoamSection(
                        items = uiState.roamItems,
                        cardWidth = radioMetrics.roamCardWidth,
                        cardHeight = radioMetrics.roamCardHeight,
                        cardSpacing = radioMetrics.cardSpacing,
                        onItemClick = onPlayRoam,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 4. 歌手推荐（排在推荐歌单上面一行）
            if (uiState.recommendedSingers.isNotEmpty()) {
                item(key = "section_singers") {
                    RecommendedSingersSection(
                        singers = uiState.recommendedSingers,
                        avatarSize = radioMetrics.singerAvatarSize,
                        itemWidth = radioMetrics.singerItemWidth,
                        spacing = radioMetrics.singerSpacing,
                        onSingerClick = { artist ->
                            onArtistClick?.invoke(artist.id, artist.name, artist.avatarUrl)
                        },
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 5. 推荐歌单 (点击卡片打开歌单详情，点击右下角按钮直接播放)
            if (uiState.recommendedPlaylists.isNotEmpty()) {
                item(key = "section_recommended_playlists") {
                    RecommendedPlaylistsSection(
                        items = uiState.recommendedPlaylists,
                        cardSize = radioMetrics.squareCardSize,
                        cardSpacing = radioMetrics.cardSpacing,
                        onOpenDetail = { item -> onOpenPlaylistDetail(item.id, item.title, item.coverUrl) },
                        onPlayClick = onPlayPlaylist,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 6. 艺人热门金曲
            if (uiState.artistHotSection.items.isNotEmpty()) {
                item(key = "section_artist_hot") {
                    ArtistHotSection(
                        sectionData = uiState.artistHotSection,
                        cardSize = radioMetrics.squareCardSize,
                        cardSpacing = radioMetrics.cardSpacing,
                        onItemClick = onPlayArtistHot,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 7. 每周新热趋势 (点击卡片打开歌单详情，点击右下角按钮直接播放)
            if (uiState.trends.isNotEmpty()) {
                item(key = "section_trends") {
                    WeeklyTrendsSection(
                        items = uiState.trends,
                        cardSize = radioMetrics.squareCardSize,
                        cardSpacing = radioMetrics.cardSpacing,
                        onOpenDetail = { item -> onOpenPlaylistDetail(item.id, item.title, item.coverUrl) },
                        onPlayClick = onPlayTrend,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 8. 心情氛围（宽屏与横屏切为多列宽格网格，手机竖屏维持横滑）
            if (uiState.moodPlaylists.isNotEmpty()) {
                item(key = "section_mood") {
                    MoodSection(
                        items = uiState.moodPlaylists,
                        metrics = radioMetrics,
                        onOpenDetail = { item -> onOpenPlaylistDetail(item.id, item.title, item.coverUrl) },
                        onPlayClick = onPlayMood,
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 9. 你关注的艺人新动向（仅展示已关注歌手）
            if (uiState.followedArtistSection.items.isNotEmpty()) {
                item(key = "section_followed_artists") {
                    FollowedArtistSection(
                        sectionData = uiState.followedArtistSection,
                        cardWidth = radioMetrics.followedCardWidth,
                        cardHeight = radioMetrics.followedCardHeight,
                        cardSpacing = radioMetrics.cardSpacing,
                        onItemClick = onPlayFollowedNewSong,
                        onItemLongClick = { item ->
                            val targetTrack = item.track ?: if (item.songId > 0L) {
                                Track(
                                    id = item.songId,
                                    title = item.title,
                                    artists = listOf(Artist(id = 0L, name = item.artistName)),
                                    album = Album(
                                        id = 0L,
                                        title = item.albumName,
                                        coverUrl = item.coverUrl
                                    ),
                                    coverUrl = item.coverUrl
                                )
                            } else {
                                null
                            }
                            if (targetTrack != null) {
                                selectedTrackForAction = targetTrack
                            }
                        },
                        modifier = Modifier.padding(top = sectionTopPadding)
                    )
                }
            }

            // 底部间距
            item(key = "radio_bottom_spacer") {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        }
        }
        }
        }

        // 连续一体式折叠顶栏
        AppleMusicMorphingTopBar(
            title = "电台",
            collapseFractionProvider = { collapseFractionState.value },
            statusBarHeight = statusBarHeight,
            backdrop = radioBackdrop,
            contentMaxWidth = AdaptiveLayoutDefaults.WideContentMaxWidth,
            modifier = Modifier.align(Alignment.TopCenter),
            trailingContent = {
                UserAvatarButton(
                    avatarUrl = avatarUrl,
                    displayName = displayName,
                    size = 46.dp, // 顶栏右侧头像直径（dp）
                    onClick = { onAvatarClick?.invoke() }
                )
            }
        )

        val lastPlaylistDetail = remember { mutableStateOf<PlaylistDetail?>(null) }
        val playlistOpenCounter = remember { androidx.compose.runtime.mutableIntStateOf(0) }
        LaunchedEffect(uiState.activePlaylistDetail) {
            if (uiState.activePlaylistDetail != null) {
                lastPlaylistDetail.value = uiState.activePlaylistDetail
                playlistOpenCounter.intValue++
            }
        }
        LaunchedEffect(isForeground) {
            if (!isForeground) {
                lastPlaylistDetail.value = null
            }
        }

        // 内嵌歌单详情浮层（仅非分栏模式使用全屏侧滑）
        if (!split) {
        HorizontalSlideOverlayContainer(
            visible = uiState.activePlaylistDetail != null,
            animateExit = isForeground,
            modifier = Modifier.zIndex(20f)
        ) { isTransitioning ->
            val displayDetail = uiState.activePlaylistDetail ?: lastPlaylistDetail.value
            displayDetail?.let { detail ->
                androidx.compose.runtime.key(playlistOpenCounter.intValue) {
                    PlaylistDetailScreen(
                        detail = detail,
                        isLoading = uiState.isLoadingDetail,
                        listState = detailListState,
                        backdrop = radioBackdrop,
                        onClose = onClosePlaylistDetail,
                        onPlayTrack = { track -> onPlayTrackInPlaylist(track, detail.tracks) },
                        onPlayAll = { onPlayAllTracks(detail.tracks) },
                        onShufflePlay = { onPlayAllTracks(detail.tracks.shuffled()) },
                        onTrackLikedChanged = onTrackLikedChanged,
                        onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                        defaultStyle = PlaylistDetailStyle.FULL_COVER,
                        isTransitioning = isTransitioning
                    )
                }
            }
        }
    }    }
    }
    RetainedMusicFeed(!split) { feed() }
    if (split) {
        val detail = uiState.activePlaylistDetail
        if (detail != null) {
            PlaylistDetailScreen(detail, radioBackdrop, onClosePlaylistDetail,
                { onPlayTrackInPlaylist(it, detail.tracks) }, { onPlayAllTracks(detail.tracks) },
                onShufflePlay = { onPlayAllTracks(detail.tracks.shuffled()) },
                isLoading = uiState.isLoadingDetail, listState = detailListState,
                onTrackLikedChanged = onTrackLikedChanged,
                onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                defaultStyle = PlaylistDetailStyle.FULL_COVER)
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

// 标题通用组件与卡片复用组件
@Composable
private fun SectionHeader(
    title: String,
    onClick: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 2.dp)
    ) {
        leadingContent?.invoke()
        Text(
            text = title,
            fontSize = 21.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.3).sp,
            fontWeight = FontWeight.Bold,
            color = RadioTextPrimary
        )
    }
}

@Composable
private fun RadioPlayCountBadge(
    playCount: Long?,
    modifier: Modifier = Modifier
) {
    if (playCount == null || playCount <= 0L) return
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_headphone),
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = formatPlayCount(playCount),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RadioQuickPlayButton(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(34.dp)
            .then(
                if (onClick != null) {
                    Modifier.bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CompactPressedScale,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_mini_play),
            contentDescription = "播放",
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun RadioCardTitle(
    text: String,
    maxLines: Int = 2,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        color = RadioTextPrimary,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

// 1. 排行榜（宽屏与横屏采用左封面 + 右 Top 3 宽幅榜单卡；手机竖屏维持经典方形卡）
@Composable
private fun ToplistSection(
    items: List<RadioToplistItem>,
    metrics: RadioLayoutMetrics,
    onOpenDetail: (RadioToplistItem) -> Unit,
    onPlayClick: (RadioToplistItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = "排行榜")
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = metrics.horizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(metrics.cardSpacing),
            modifier = Modifier.testTag(if (metrics.useWideToplistCard) "radio_toplist_wide_row" else "radio_toplist_compact_row")
        ) {
            itemsIndexed(
                items = items,
                key = { _, item -> item.id },
                contentType = { _, _ -> if (metrics.useWideToplistCard) "toplist_wide_card" else "toplist_card" }
            ) { index, item ->
                if (metrics.useWideToplistCard) {
                    WideToplistCard(
                        item = item,
                        variant = index,
                        cardWidth = metrics.toplistWideCardWidth,
                        cardHeight = metrics.toplistWideCardHeight,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayClick = { onPlayClick(item) }
                    )
                } else {
                    CompactToplistCard(
                        item = item,
                        variant = index,
                        cardSize = metrics.squareCardSize,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayClick = { onPlayClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WideToplistCard(
    item: RadioToplistItem,
    variant: Int,
    cardWidth: Dp,
    cardHeight: Dp,
    onOpenDetail: () -> Unit,
    onPlayClick: () -> Unit
) {
    val isDark = AppTheme.isDark
    val baseStart = item.gradientColors.getOrNull(0) ?: RadioAccent
    val baseEnd = item.gradientColors.getOrNull(1) ?: shiftColorHsv(baseStart, hueDelta = 24f, satScale = 1.05f, valScale = 0.88f)
    // 右侧歌名列主题配色：从左图双色渐变平滑延伸，浅色模式下柔和通透、深色模式下醇厚不脏
    val panelStartColor = remember(baseStart, isDark) {
        if (isDark) lerp(Color(0xFF1A1A20), baseStart, 0.30f)
        else lerp(Color.White, baseStart, 0.19f)
    }
    val panelEndColor = remember(baseEnd, isDark) {
        if (isDark) lerp(Color(0xFF14141A), baseEnd, 0.24f)
        else lerp(Color.White, baseEnd, 0.13f)
    }
    val panelAccentText = remember(baseStart, isDark) {
        if (isDark) shiftColorHsv(baseStart, hueDelta = 0f, satScale = 0.85f, valScale = 1.18f)
        else shiftColorHsv(baseStart, hueDelta = 0f, satScale = 1.08f, valScale = 0.72f)
    }
    val panelTintBrush = remember(panelStartColor, panelEndColor) {
        Brush.linearGradient(
            colors = listOf(panelStartColor, panelEndColor),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }
    val borderColor = remember(baseStart, isDark) {
        baseStart.copy(alpha = if (isDark) 0.30f else 0.22f)
    }
    val dividerColor = remember(baseStart, isDark) {
        baseStart.copy(alpha = if (isDark) 0.20f else 0.15f)
    }
    val coverSize = cardHeight
    val isCompactCard = cardHeight <= 146.dp

    Box(
        modifier = Modifier
            .size(width = cardWidth, height = cardHeight)
            .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                onOpenDetail()
            }
            .squircleClip(16.dp)
            .background(panelTintBrush)
            .drawWithCache {
                val glowBrush = Brush.radialGradient(
                    colors = listOf(
                        baseEnd.copy(alpha = if (isDark) 0.24f else 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.88f),
                    radius = (size.height * 0.95f).coerceAtLeast(1f)
                )
                onDrawBehind { drawRect(glowBrush) }
            }
            .squircleBorder(0.6.dp, borderColor, 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .squircleClip(16.dp)
            ) {
                ToplistCoverArtwork(
                    item = item,
                    variant = variant,
                    modifier = Modifier.fillMaxSize()
                )

                Text(
                    text = "TOP",
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 9.dp, end = 9.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color.White.copy(alpha = 0.18f))
                        .border(0.5.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )

                Text(
                    text = item.name,
                    color = Color.White,
                    fontSize = if (isCompactCard) 19.sp else 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 10.dp)
                )

                RadioQuickPlayButton(
                    onClick = onPlayClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 5.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp, vertical = if (isCompactCard) 10.dp else 13.dp)
            ) {
                // 顶部元信息行：左侧主题色 TOP 3 徽章 + 右侧播放量
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(baseStart.copy(alpha = if (isDark) 0.26f else 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TOP 3",
                            color = panelAccentText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                            maxLines = 1
                        )
                    }

                    if (item.playCount != null && item.playCount > 0L) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_headphone),
                                contentDescription = null,
                                tint = panelAccentText.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = formatPlayCount(item.playCount),
                                color = panelAccentText.copy(alpha = 0.90f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactCard) 6.dp else 9.dp))

                val topThree = item.topSongs.take(3)
                if (topThree.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "点击查看榜单",
                            color = RadioTextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.SpaceEvenly
                    ) {
                        topThree.forEachIndexed { songIndex, song ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (songIndex == 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(panelAccentText),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "1",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                } else {
                                    Text(
                                        text = "${songIndex + 1}",
                                        color = panelAccentText.copy(alpha = if (songIndex == 1) 0.78f else 0.56f),
                                        fontSize = if (isCompactCard) 12.sp else 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.width(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = song,
                                    color = RadioTextPrimary,
                                    fontSize = if (isCompactCard) 13.sp else 14.sp,
                                    fontWeight = if (songIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (songIndex < topThree.lastIndex) {
                                HorizontalDivider(
                                    color = dividerColor,
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(start = 22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactToplistCard(
    item: RadioToplistItem,
    variant: Int,
    cardSize: Dp,
    onOpenDetail: () -> Unit,
    onPlayClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(cardSize)
            .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                onOpenDetail()
            }
    ) {
        Box(
            modifier = Modifier
                .size(cardSize)
                .squircleClip(RadioCoverCornerRadius)
                .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
        ) {
            ToplistCoverArtwork(
                item = item,
                variant = variant,
                modifier = Modifier.fillMaxSize()
            )

            RadioPlayCountBadge(
                playCount = item.playCount,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 10.dp, top = 10.dp)
            )

            // 右上角迷你榜单标识（阶梯柱状图 + TOP）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 9.dp, end = 9.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Canvas(modifier = Modifier.size(width = 10.dp, height = 9.dp)) {
                    val barW = size.width * 0.24f
                    val gap = size.width * 0.14f
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(0f, size.height * 0.42f),
                        size = Size(barW, size.height * 0.58f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(barW + gap, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.78f),
                        topLeft = Offset((barW + gap) * 2f, size.height * 0.25f),
                        size = Size(barW, size.height * 0.75f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
                Text(
                    text = "TOP",
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp
                )
            }

            // 榜单名称
            Text(
                text = item.name,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 10.dp)
            )

            RadioQuickPlayButton(
                onClick = onPlayClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        // 固定高度 38dp，双行单曲展示，避免跨行折断凌乱
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val firstSong = item.topSongs.firstOrNull()
            if (!firstSong.isNullOrBlank()) {
                RadioCardTitle(
                    text = "1. $firstSong",
                    maxLines = 1
                )
            }
            if (item.topSongs.size > 1) {
                val restSongs = item.topSongs
                    .drop(1)
                    .mapIndexed { songIdx, song -> "${songIdx + 2}. $song" }
                    .joinToString("  ")
                Text(
                    text = restSongs,
                    color = RadioTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 绘制排行榜程序化多层次渐变底图，通过 drawWithCache 预构建画笔以避免绘制期对象分配。
 */
@Composable
private fun ToplistCoverArtwork(
    item: RadioToplistItem,
    variant: Int,
    modifier: Modifier = Modifier
) {
    val baseStart = item.gradientColors.getOrNull(0) ?: Color(0xFFFF9A44)
    val baseEnd = item.gradientColors.getOrNull(1) ?: Color(0xFFFC6076)
    val mode = ((variant % 4) + 4) % 4 // 按卡片序号轮换 4 种渐变方向与光斑分布
    // 基于主色通过 HSV 偏移派生暖色高光、冷色过渡与深色阴影三种调色板变体
    val accentWarm = remember(item.id) {
        shiftColorHsv(baseStart, hueDelta = 26f, satScale = 1.08f, valScale = 1.12f)
    }
    val accentCool = remember(item.id) {
        shiftColorHsv(baseEnd, hueDelta = -34f, satScale = 1.14f, valScale = 0.84f)
    }
    val accentDeep = remember(item.id) {
        shiftColorHsv(baseEnd, hueDelta = 18f, satScale = 1.16f, valScale = 0.68f)
    }

    Box(modifier = modifier) {
        // 多层次色彩流动底图 + 几何装饰元素
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height

                    val (gradStart, gradEnd) = when (mode) {
                        0 -> Offset(0f, 0f) to Offset(w, h)
                        1 -> Offset(w * 0.85f, 0f) to Offset(w * 0.1f, h)
                        2 -> Offset(0f, h * 0.65f) to Offset(w, h * 0.15f)
                        else -> Offset(w * 0.25f, 0f) to Offset(w * 0.9f, h)
                    }
                    val bgBrush = Brush.linearGradient(
                        colors = listOf(baseStart, accentCool, baseEnd),
                        start = gradStart,
                        end = gradEnd
                    )

                    // 3 个径向光斑的中心坐标、相对半径（0.74/0.68/0.52）及透明度
                    val blob1Center = when (mode) {
                        0 -> Offset(w * 0.86f, h * 0.16f)
                        1 -> Offset(w * 0.18f, h * 0.22f)
                        2 -> Offset(w * 0.78f, h * 0.78f)
                        else -> Offset(w * 0.14f, h * 0.74f)
                    }
                    val blob1Radius = (w * 0.74f).coerceAtLeast(1f)
                    val blob1Brush = Brush.radialGradient(
                        colors = listOf(accentWarm.copy(alpha = 0.78f), Color.Transparent),
                        center = blob1Center,
                        radius = blob1Radius
                    )

                    val blob2Center = when (mode) {
                        0 -> Offset(w * 0.16f, h * 0.88f)
                        1 -> Offset(w * 0.84f, h * 0.82f)
                        2 -> Offset(w * 0.20f, h * 0.14f)
                        else -> Offset(w * 0.82f, h * 0.20f)
                    }
                    val blob2Radius = (w * 0.68f).coerceAtLeast(1f)
                    val blob2Brush = Brush.radialGradient(
                        colors = listOf(accentDeep.copy(alpha = 0.74f), Color.Transparent),
                        center = blob2Center,
                        radius = blob2Radius
                    )

                    val blob3Center = when (mode) {
                        0 -> Offset(w * 0.44f, h * 0.48f)
                        1 -> Offset(w * 0.60f, h * 0.36f)
                        2 -> Offset(w * 0.42f, h * 0.60f)
                        else -> Offset(w * 0.56f, h * 0.52f)
                    }
                    val blob3Radius = (w * 0.52f).coerceAtLeast(1f)
                    val blob3Brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        center = blob3Center,
                        radius = blob3Radius
                    )

                    // 倾斜半透明光带旋转角（度）、中心及圆角
                    val ribbonAngle = when (mode) {
                        0 -> -22f
                        1 -> 18f
                        2 -> -14f
                        else -> 24f
                    }
                    val ribbonPivot = Offset(w * 0.5f, h * 0.5f)
                    val ribbonBrush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                    val ribbonTopLeft = Offset(-w * 0.2f, h * 0.34f)
                    val ribbonSize = Size(w * 1.4f, h * 0.28f)
                    val ribbonCorner = CornerRadius(h * 0.14f, h * 0.14f)

                    // 同心圆弧线宽、半径比例（0.40/0.54）与透明度
                    val arcCenter = when (mode % 2) {
                        0 -> Offset(w * 0.92f, h * 0.88f)
                        else -> Offset(w * 0.10f, h * 0.18f)
                    }
                    val arcStrokeInner = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.015f)
                    val arcStrokeOuter = androidx.compose.ui.graphics.drawscope.Stroke(width = w * 0.010f)
                    val arcColorInner = Color.White.copy(alpha = 0.12f)
                    val arcColorOuter = Color.White.copy(alpha = 0.08f)

                    // 左下角装饰柱状图柱宽、柱间距与最大高度比例
                    val barWidth = w * 0.044f
                    val barGap = w * 0.026f
                    val maxBarHeight = h * 0.19f
                    val originX = w * 0.075f
                    val baseY = h * 0.92f
                    val barPivot = Offset(originX, baseY)
                    val barCorner = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)

                    onDrawBehind {
                        drawRect(brush = bgBrush)
                        drawCircle(brush = blob1Brush, center = blob1Center, radius = blob1Radius)
                        drawCircle(brush = blob2Brush, center = blob2Center, radius = blob2Radius)
                        drawCircle(brush = blob3Brush, center = blob3Center, radius = blob3Radius)

                        rotate(degrees = ribbonAngle, pivot = ribbonPivot) {
                            drawRoundRect(
                                brush = ribbonBrush,
                                topLeft = ribbonTopLeft,
                                size = ribbonSize,
                                cornerRadius = ribbonCorner
                            )
                        }

                        drawCircle(
                            color = arcColorInner,
                            radius = w * 0.40f,
                            center = arcCenter,
                            style = arcStrokeInner
                        )
                        drawCircle(
                            color = arcColorOuter,
                            radius = w * 0.54f,
                            center = arcCenter,
                            style = arcStrokeOuter
                        )

                        rotate(degrees = -5f, pivot = barPivot) {
                            for (i in ToplistBarHeights.indices) {
                                val ratio = ToplistBarHeights[i]
                                val bh = maxBarHeight * ratio
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.14f + ratio * 0.12f),
                                    topLeft = Offset(originX + i * (barWidth + barGap), baseY - bh),
                                    size = Size(barWidth, bh),
                                    cornerRadius = barCorner
                                )
                            }
                        }
                    }
                }
        )

        // 倾斜水印角标（TOP / NO.1 / HOT / #1）
        Text(
            text = when (mode) {
                0 -> "TOP"
                1 -> "NO.1"
                2 -> "HOT"
                else -> "#1"
            },
            color = Color.White.copy(alpha = 0.11f),
            fontSize = 36.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp,
            modifier = Modifier
                .align(if (mode % 2 == 0) Alignment.BottomEnd else Alignment.TopStart)
                .offset(
                    x = if (mode % 2 == 0) (-8).dp else 6.dp,
                    y = if (mode % 2 == 0) (-18).dp else 22.dp
                )
                .graphicsLayer {
                    rotationZ = if (mode % 2 == 0) -14f else 12f
                }
        )
    }
}

private fun shiftColorHsv(
    color: Color,
    hueDelta: Float,
    satScale: Float,
    valScale: Float
): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[0] = ((hsv[0] + hueDelta) % 360f + 360f) % 360f
    // 限制饱和度 [0.28, 0.95] 与明度 [0.22, 0.96]，避免色块过灰或过亮影响白字对比度
    hsv[1] = (hsv[1] * satScale).coerceIn(0.28f, 0.95f)
    hsv[2] = (hsv[2] * valScale).coerceIn(0.22f, 0.96f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

// 2. 雷达歌单
@Composable
private fun RadarSection(
    title: String,
    items: List<RadioRadarItem>,
    cardSize: Dp,
    cardSpacing: Dp,
    onOpenDetail: (RadioRadarItem) -> Unit,
    onPlayClick: (RadioRadarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = title)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(items, key = { it.id }, contentType = { "radar_card" }) { item ->
                Column(
                    modifier = Modifier
                        .width(cardSize)
                        .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                            onOpenDetail(item)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(cardSize)
                            .squircleClip(RadioCoverCornerRadius)
                            .background(Color(0xFF222222))
                            .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
                    ) {
                        AsyncImage(
                            model = item.coverUrl?.toCoverThumbnailUrl(320),
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(RadarTopScrimBrush)
                        )

                        // 播放量 (避开封面左上角网易云 Logo 并与其对齐)
                        if (item.playCount != null && item.playCount > 0L) {
                            Text(
                                text = formatPlayCount(item.playCount),
                                color = Color.White.copy(alpha = 0.96f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 33.dp, top = 10.dp)
                            )
                        }

                        RadioQuickPlayButton(
                            onClick = { onPlayClick(item) },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 6.dp, bottom = 5.dp)
                        )
                    }

                    if (item.subtitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        RadioCardTitle(
                            text = item.subtitle,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// 3. 从你喜欢的歌曲开始漫游（背景抽取封面暗色，上下均展示歌名）
@Composable
private fun RoamSection(
    items: List<RadioRoamItem>,
    cardWidth: Dp,
    cardHeight: Dp,
    cardSpacing: Dp,
    onItemClick: (RadioRoamItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = "从你喜欢的歌曲开始漫游")
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(items, key = { it.id }, contentType = { "roam_card" }) { item ->
                RoamCardItem(
                    item = item,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    onClick = { onItemClick(item) }
                )
            }
        }
    }
}

@Composable
private fun RoamCardItem(
    item: RadioRoamItem,
    cardWidth: Dp,
    cardHeight: Dp,
    onClick: () -> Unit
) {
    // 颜色抽取参数：先查暗色主题色缓存，未命中时用 ID 派生暗色占位并在后台异步提取
    val context = LocalContext.current
    val coverUrl = item.coverUrl
    val cachedColor = remember(coverUrl) { getCachedDominantDarkColor(coverUrl) }
    var dominantColor by remember(item.id, cachedColor) {
        mutableStateOf(cachedColor ?: deriveDarkHueFromId(item.id))
    }

    LaunchedEffect(coverUrl, cachedColor) {
        if (cachedColor != null || coverUrl.isNullOrBlank()) return@LaunchedEffect
        extractCachedDominantDarkColor(context, coverUrl)?.let { extracted ->
            dominantColor = extracted
        }
    }

    val animatedBgState = animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 350), // 背景主题色过渡时长（ms）
        label = "roamCardBg"
    )

    // 漫游卡片尺寸按窗口形态自适应
    Box(
        modifier = Modifier
            .size(width = cardWidth, height = cardHeight)
            .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) { onClick() }
            .squircleClip(RadioCoverCornerRadius)
            .drawBehind { drawRect(animatedBgState.value) }
            .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 上半部分：起点歌名与叠放专辑封面
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp)
            ) {
                // 上方歌名
                Text(
                    text = item.songTitle,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 漫游叠图：中间展示主曲目封面，两侧错落叠放第 2/第 3 首伴随曲目封面
                val firstCover = item.coverUrl ?: item.tracks.firstOrNull()?.coverUrl
                val secondCover = item.tracks.getOrNull(1)?.coverUrl ?: firstCover
                val thirdCover = item.tracks.getOrNull(2)?.coverUrl ?: secondCover ?: firstCover

                RoamStaggeredCoverStack(
                    firstCoverUrl = firstCover,
                    secondCoverUrl = secondCover,
                    thirdCoverUrl = thirdCover,
                    contentDescription = item.songTitle
                )
            }

            // 下半部分：半透明底栏（仅底部保留 12.dp 圆角，alpha 0.28 压暗背景衬托伴随曲目名）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .squircleClip(topStart = 0.dp, topEnd = 0.dp, bottomEnd = RadioCoverCornerRadius, bottomStart = RadioCoverCornerRadius)
                    .background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = item.subtitle,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// 4. 歌手推荐（排在推荐歌单上方）
@Composable
private fun RecommendedSingersSection(
    singers: List<RadioArtistItem>,
    avatarSize: Dp,
    itemWidth: Dp,
    spacing: Dp,
    onSingerClick: (RadioArtistItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        ) {
            Text(
                text = "歌手推荐",
                fontSize = 21.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.3).sp,
                fontWeight = FontWeight.Bold,
                color = RadioTextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "发现你可能喜欢的音乐人",
                fontSize = 13.sp,
                color = RadioTextSecondary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing)
        ) {
            items(singers, key = { it.id }, contentType = { "singer_card" }) { artist ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(itemWidth)
                        .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                            onSingerClick(artist)
                        }
                ) {
                    AsyncImage(
                        model = artist.avatarUrl?.toCoverThumbnailUrl(200),
                        contentDescription = artist.name,
                        modifier = Modifier
                            .size(avatarSize)
                            .clip(CircleShape)
                            .background(AppTheme.colors.placeholder)
                            .border(0.5.dp, RadioCoverBorder, CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = artist.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = RadioTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// 5. 推荐歌单（点击卡片打开详情，点击右下角按钮快捷播放）
@Composable
private fun RecommendedPlaylistsSection(
    items: List<RadioPlaylistItem>,
    cardSize: Dp,
    cardSpacing: Dp,
    onOpenDetail: (RadioPlaylistItem) -> Unit,
    onPlayClick: (RadioPlaylistItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = "推荐歌单")
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(items, key = { it.id }, contentType = { "recommended_playlist_card" }) { item ->
                Column(
                    modifier = Modifier
                        .width(cardSize)
                        .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                            onOpenDetail(item)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(cardSize)
                            .squircleClip(RadioCoverCornerRadius)
                            .background(AppTheme.colors.placeholder)
                            .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
                    ) {
                        AsyncImage(
                            model = item.coverUrl?.toCoverThumbnailUrl(320),
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )

                        // 标签 (如 "最近喜欢听" / "十万收藏")
                        if (!item.tag.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.Black.copy(alpha = 0.5f))
                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = item.tag,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        RadioQuickPlayButton(
                            onClick = { onPlayClick(item) },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 6.dp, bottom = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    RadioCardTitle(
                        text = item.title,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

// 6. 艺人热门金曲
@Composable
private fun ArtistHotSection(
    sectionData: ArtistHotSectionData,
    cardSize: Dp,
    cardSpacing: Dp,
    onItemClick: (RadioArtistHotItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(
            title = "${sectionData.leadArtistName} 等艺人热门金曲",
            leadingContent = {
                if (!sectionData.leadArtistAvatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = sectionData.leadArtistAvatarUrl.toCoverThumbnailUrl(80),
                        contentDescription = sectionData.leadArtistName,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(sectionData.items, key = { it.artistId }, contentType = { "artist_hot_card" }) { item ->
                Column(
                    modifier = Modifier
                        .width(cardSize)
                        .bouncyClickable(pressedScale = BouncyClickableDefaults.CardPressedScale) {
                            onItemClick(item)
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(cardSize)
                            .squircleClip(RadioCoverCornerRadius)
                            .background(Color(0xFF333333))
                            .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
                    ) {
                        AsyncImage(
                            model = item.coverUrl?.toCoverThumbnailUrl(320),
                            contentDescription = item.title,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ArtistHotBottomScrimBrush)
                        )

                        RadioPlayCountBadge(
                            playCount = item.playCount,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )

                        // 艺人名称水印
                        Text(
                            text = item.artistName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 10.dp, end = 44.dp, bottom = 10.dp)
                        )

                        RadioQuickPlayButton(
                            onClick = null,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 6.dp, bottom = 5.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    RadioCardTitle(
                        text = item.title,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// 7 & 8 共用方形封面卡（每周新热趋势 / 心情氛围）
/** 趋势与心情共用的方形封面卡，叠加左上角播放量、左下角标签与右下角快捷播放按钮。 */
@Composable
private fun OverlayLabeledCoverCard(
    title: String,
    overlayLabel: String,
    overlayLabelWeight: FontWeight,
    coverUrl: String?,
    playCount: Long?,
    cardSize: Dp = RadioHorizontalCardWidth,
    onOpenDetail: () -> Unit,
    onPlayClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(cardSize)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = onOpenDetail
            )
    ) {
        Box(
            modifier = Modifier
                .size(cardSize)
                .squircleClip(RadioCoverCornerRadius)
                .background(Color(0xFF333333))
                .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
        ) {
            AsyncImage(
                model = coverUrl?.toCoverThumbnailUrl(320),
                contentDescription = title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OverlayCardScrimBrush)
            )

            RadioPlayCountBadge(
                playCount = playCount,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )

            Text(
                text = overlayLabel,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = overlayLabelWeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 10.dp, end = 44.dp, bottom = 10.dp)
            )

            RadioQuickPlayButton(
                onClick = onPlayClick,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp, bottom = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        RadioCardTitle(
            text = title,
            maxLines = 2
        )
    }
}

// 7. 每周新热趋势（点击卡片打开详情，点击右下角按钮快捷播放）
@Composable
private fun WeeklyTrendsSection(
    items: List<RadioTrendItem>,
    cardSize: Dp,
    cardSpacing: Dp,
    onOpenDetail: (RadioTrendItem) -> Unit,
    onPlayClick: (RadioTrendItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = "每周新热趋势")
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(items, key = { it.id }, contentType = { "trend_card" }) { item ->
                OverlayLabeledCoverCard(
                    title = item.title,
                    overlayLabel = item.badge,
                    overlayLabelWeight = FontWeight.ExtraBold,
                    coverUrl = item.coverUrl,
                    playCount = item.playCount,
                    cardSize = cardSize,
                    onOpenDetail = { onOpenDetail(item) },
                    onPlayClick = { onPlayClick(item) }
                )
            }
        }
    }
}

// 8. 心情氛围（宽屏与横屏使用单行横滑 1.52:1 氛围宽卡；手机竖屏维持方形横滑）
@Composable
private fun MoodSection(
    items: List<RadioMoodItem>,
    metrics: RadioLayoutMetrics,
    onOpenDetail: (RadioMoodItem) -> Unit,
    onPlayClick: (RadioMoodItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(title = "心情氛围")
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = metrics.horizontalMargin),
            horizontalArrangement = Arrangement.spacedBy(metrics.cardSpacing),
            modifier = Modifier.testTag(if (metrics.useWideMoodCard) "radio_mood_wide_row" else "radio_mood_compact_row")
        ) {
            items(
                items = items,
                key = { it.id },
                contentType = { if (metrics.useWideMoodCard) "mood_wide_card" else "mood_card" }
            ) { item ->
                if (metrics.useWideMoodCard) {
                    MoodWideCard(
                        item = item,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayClick = { onPlayClick(item) },
                        modifier = Modifier.width(metrics.moodWideCardWidth)
                    )
                } else {
                    OverlayLabeledCoverCard(
                        title = item.title,
                        overlayLabel = item.moodTag,
                        overlayLabelWeight = FontWeight.ExtraBold,
                        coverUrl = item.coverUrl,
                        playCount = item.playCount,
                        cardSize = metrics.squareCardSize,
                        onOpenDetail = { onOpenDetail(item) },
                        onPlayClick = { onPlayClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MoodWideCard(
    item: RadioMoodItem,
    onOpenDetail: () -> Unit,
    onPlayClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1.52f)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = onOpenDetail
            )
            .squircleClip(14.dp)
            .background(Color(0xFF2C2C32))
            .squircleBorder(0.5.dp, RadioCoverBorder, 14.dp)
    ) {
        AsyncImage(
            model = item.coverUrl?.toCoverThumbnailUrl(360),
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.24f),
                        0.32f to Color.Transparent,
                        0.58f to Color.Black.copy(alpha = 0.14f),
                        1.0f to Color.Black.copy(alpha = 0.68f)
                    )
                )
        )

        RadioPlayCountBadge(
            playCount = item.playCount,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 8.dp)
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 44.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.moodTag,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.title.isNotBlank() && item.title != item.moodTag) {
                Text(
                    text = item.title,
                    color = Color.White.copy(alpha = 0.82f),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        RadioQuickPlayButton(
            onClick = onPlayClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp, bottom = 5.dp)
        )
    }
}

// 9. 你关注的艺人新动向（仅展示已关注歌手）
@Composable
private fun FollowedArtistSection(
    sectionData: FollowedArtistSectionData,
    cardWidth: Dp,
    cardHeight: Dp,
    cardSpacing: Dp,
    onItemClick: (RadioFollowedArtistNewSongItem) -> Unit,
    onItemLongClick: (RadioFollowedArtistNewSongItem) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        SectionHeader(
            title = "你关注的艺人新动向",
            leadingContent = {
                if (sectionData.artistAvatars.isNotEmpty()) {
                    // 头部叠放头像组：单头像 24.dp、水平步进偏移 14.dp、1.5.dp 背景描边分隔
                    Box(
                        modifier = Modifier
                            .width((24 + 14 * (sectionData.artistAvatars.size - 1)).dp)
                            .height(24.dp)
                    ) {
                        sectionData.artistAvatars.forEachIndexed { i, url ->
                            AsyncImage(
                                model = url.toCoverThumbnailUrl(80),
                                contentDescription = null,
                                modifier = Modifier
                                    .offset(x = (i * 14).dp)
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, RadioBackground, CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                }
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(cardSpacing)
        ) {
            items(sectionData.items, key = { it.songId }, contentType = { "followed_card" }) { item ->
                FollowedArtistCardItem(
                    item = item,
                    cardWidth = cardWidth,
                    cardHeight = cardHeight,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) }
                )
            }
        }
    }
}

@Composable
private fun FollowedArtistCardItem(
    item: RadioFollowedArtistNewSongItem,
    cardWidth: Dp,
    cardHeight: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    // 颜色抽取参数：优先读取缓存暗色主题色，未命中时使用暖棕兜底并异步抽取
    val context = LocalContext.current
    val coverUrl = item.coverUrl
    val cachedColor = remember(coverUrl) { getCachedDominantDarkColor(coverUrl) }
    var dominantColor by remember(item.songId, cachedColor) {
        mutableStateOf(cachedColor ?: Color(0xFF8B5E3C))
    }

    LaunchedEffect(coverUrl, cachedColor) {
        if (cachedColor != null || coverUrl.isNullOrBlank()) return@LaunchedEffect
        extractCachedDominantDarkColor(context, coverUrl)?.let { extracted ->
            dominantColor = extracted
        }
    }

    val animatedBgState = animateColorAsState(
        targetValue = dominantColor,
        animationSpec = tween(durationMillis = 350), // 背景主题色过渡时长（ms）
        label = "followedCardBg"
    )

    val cardPadding = 12.dp
    val coverSize = (cardHeight - cardPadding * 2).coerceIn(76.dp, 96.dp)

    // 关注艺人横卡尺寸按窗口形态自适应
    Box(
        modifier = Modifier
            .size(width = cardWidth, height = cardHeight)
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.LargeCardPressedScale,
                onLongClick = onLongClick,
                onClick = onClick
            )
            .squircleClip(RadioCoverCornerRadius)
            .drawBehind { drawRect(animatedBgState.value) }
            .squircleBorder(0.5.dp, RadioCoverBorder, RadioCoverCornerRadius)
            .padding(cardPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧专辑封面 + 新单曲角标
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .squircleClip(10.dp)
            ) {
                AsyncImage(
                    model = item.coverUrl?.toCoverThumbnailUrl(240),
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // 新单曲角标（左上 8.dp、右下 6.dp 不对称圆角）
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .clip(RoundedCornerShape(topStart = 8.dp, bottomEnd = 6.dp))
                        .background(Color.Black.copy(alpha = 0.5f))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = item.tag,
                        fontSize = 10.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 右侧文字信息
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.artistName,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "收录于《${item.albumName}》",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(40.dp))
        }

        RadioQuickPlayButton(
            onClick = null,
            modifier = Modifier.align(Alignment.BottomEnd)
        )
    }
}

// 播放量格式化辅助函数
private fun formatPlayCount(playCount: Long?): String {
    if (playCount == null || playCount <= 0L) return "0"
    return when {
        playCount >= 100_000_000L -> {
            val v = playCount / 100_000_000.0
            if (v >= 100) "${v.toLong()}亿"
            else String.format(Locale.getDefault(), "%.1f亿", v).replace(".0亿", "亿")
        }
        playCount >= 10_000L -> {
            val v = playCount / 10_000.0
            if (v >= 100) "${v.toLong()}万"
            else String.format(Locale.getDefault(), "%.1f万", v).replace(".0万", "万")
        }
        else -> playCount.toString()
    }
}
