package com.example.seteasecloudmusic.feature.search.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveAlertDialog
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import com.example.seteasecloudmusic.core.ui.components.BouncyClickableDefaults
import com.example.seteasecloudmusic.core.ui.components.HorizontalSlideOverlayContainer
import com.example.seteasecloudmusic.core.ui.components.bouncyClickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.components.AmbientTopPinkBackground
import com.example.seteasecloudmusic.core.ui.components.GlassSliderDefaults
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassSegmentedBar
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import com.example.seteasecloudmusic.core.ui.components.ProgressiveTopBlur
import com.example.seteasecloudmusic.core.ui.components.verticalElasticOverscroll
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailScreen
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailStyle
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionSheet
import com.example.seteasecloudmusic.feature.search.domain.HotSearchItem
import com.example.seteasecloudmusic.feature.search.domain.SearchSuggestions
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.util.Locale

private val PageBackground: Color
    @Composable
    get() = AppTheme.colors.background
private val PrimaryText: Color
    @Composable
    get() = AppTheme.colors.textPrimary
private val SecondaryText: Color
    @Composable
    get() = AppTheme.colors.textSecondary
private val DividerColor: Color
    @Composable
    get() = AppTheme.colors.divider
private val TabActiveBg: Color
    @Composable
    get() = AppTheme.colors.accent
private val TabActiveText = Color.White

/** 搜索结果分类标签。 */
private enum class SearchTab(val title: String) {
    BEST("最佳结果"),
    SONG("歌曲"),
    ARTIST("艺人"),
    ALBUM("专辑"),
    PLAYLIST("歌单")
}

private sealed interface SearchRowItem {
    val key: String

    data class Song(
        val track: Track
    ) : SearchRowItem {
        override val key: String = "song_${track.id}"
    }

    data class Album(
        val id: Long,
        val title: String,
        val artistName: String,
        val coverUrl: String?
    ) : SearchRowItem {
        override val key: String = "album_$id"
    }

    data class Artist(
        val id: Long,
        val name: String,
        val coverUrl: String?
    ) : SearchRowItem {
        override val key: String = "artist_$id"
    }

    data class Playlist(
        val id: Long,
        val name: String,
        val trackCount: Int,
        val coverUrl: String?
    ) : SearchRowItem {
        override val key: String = "playlist_$id"
    }

    data class Suggestion(
        val keyword: String
    ) : SearchRowItem {
        override val key: String = "suggest_$keyword"
    }
}

/**
 * 搜索页面入口：连接 [SearchViewModel] 状态与 [SearchScreenContent] 界面。
 */
@Composable
fun SearchRoute(
    viewModel: SearchViewModel,
    topContentPadding: Dp = 18.dp, // 列表顶部内容内边距（为顶部搜索框预留空间）
    bottomContentPadding: Dp = 180.dp, // 列表底部内容内边距（为迷你播放器与导航栏预留空间）
    onArtistClick: (Long, String, String?) -> Unit = { _, _, _ -> },
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null,
    isForeground: Boolean = true,
    topHeader: @Composable () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreenContent(
        uiState = uiState,
        topContentPadding = topContentPadding,
        bottomContentPadding = bottomContentPadding,
        onSearchSubmit = { viewModel.onSearchSubmit() },
        onSuggestionClick = { viewModel.onSuggestionClick(it) },
        onHotSearchClick = { viewModel.onHotSearchClick(it) },
        onHistoryClick = { viewModel.onHistoryClick(it) },
        onClearHistory = { viewModel.onClearHistory() },
        onRemoveHistory = { viewModel.onRemoveHistory(it) },
        onArtistClick = onArtistClick,
        onTrackClick = { viewModel.onTrackClick(it) },
        onRetryClick = { viewModel.onRetryClick() },
        onAlbumClick = { id, title, artistName, coverUrl ->
            viewModel.openAlbumDetail(id, title, artistName, coverUrl)
        },
        onPlaylistClick = { id, name, trackCount, coverUrl ->
            viewModel.openPlaylistDetail(id, name, trackCount, coverUrl)
        },
        onClosePlaylistDetail = { viewModel.closePlaylistDetail() },
        onPlayPlaylistTrack = { track, tracks ->
            val idx = tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            viewModel.playTrackList(tracks, idx)
        },
        onPlayPlaylistAll = { tracks -> viewModel.playTrackList(tracks, 0) },
        onShufflePlaylist = { tracks -> viewModel.playTrackList(tracks.shuffled(), 0) },
        onTrackLikedChanged = onTrackLikedChanged,
        onTrackAddedToPlaylist = onTrackAddedToPlaylist,
        isForeground = isForeground,
        topHeader = topHeader
    )
}

/**
 * 搜索页主视图：根据输入与提交状态切换空态（历史+热搜）、实时联想建议、分类搜索结果，
 * 并在宽屏分栏或全屏弹层中承载歌单/专辑详情页。
 */
@Composable
fun SearchScreenContent(
    uiState: SearchUiState,
    topContentPadding: Dp,
    bottomContentPadding: Dp = 180.dp, // 底部滚动留白（避开底部导航与迷你播放器）
    onSearchSubmit: () -> Unit = {},
    onSuggestionClick: (String) -> Unit = {},
    onHotSearchClick: (String) -> Unit = onSuggestionClick,
    onHistoryClick: (String) -> Unit = onSuggestionClick,
    onClearHistory: () -> Unit = {},
    onRemoveHistory: (String) -> Unit = {},
    onArtistClick: (Long, String, String?) -> Unit = { _, _, _ -> },
    onTrackClick: (Track) -> Unit = {},
    onRetryClick: () -> Unit = {},
    onAlbumClick: (Long, String, String, String?) -> Unit = { _, _, _, _ -> },
    onPlaylistClick: (Long, String, Int, String?) -> Unit = { _, _, _, _ -> },
    onClosePlaylistDetail: () -> Unit = {},
    onPlayPlaylistTrack: (Track, List<Track>) -> Unit = { _, _ -> },
    onPlayPlaylistAll: (List<Track>) -> Unit = {},
    onShufflePlaylist: (List<Track>) -> Unit = {},
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null,
    isForeground: Boolean = true,
    topHeader: @Composable () -> Unit = {}
) {
    val searchBgState = rememberUpdatedState(PageBackground)
    val searchBackdrop = rememberLayerBackdrop {
        drawRect(searchBgState.value)
        drawContent()
    }

    var selectedTab by rememberSaveable(uiState.query) { mutableStateOf(SearchTab.BEST) }

    val items = remember(uiState, selectedTab) {
        buildSearchItems(uiState = uiState, selectedTab = selectedTab)
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    val handleSelect = { action: () -> Unit ->
        keyboardController?.hide()
        focusManager.clearFocus()
        action()
    }
    val statusBarHeight = safeTopBarPadding()
    // 结果区顶部内边距：在顶栏基础上额外为 44.dp 分类切换条及上下留白预留 58.dp
    val resultsTopPadding = topContentPadding + 58.dp

    val lastPlaylistDetail = remember { mutableStateOf<PlaylistDetail?>(null) }
    val lastIsAlbum = remember { mutableStateOf(false) }
    val lastOpenedPlaylistId = remember { mutableStateOf<Long?>(null) }
    val playlistOpenCounter = remember { mutableIntStateOf(0) }
    var selectedTrackForAction by remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(uiState.activePlaylistDetail, uiState.isActiveDetailAlbum) {
        val current = uiState.activePlaylistDetail
        if (current != null) {
            if (lastOpenedPlaylistId.value != current.id) {
                playlistOpenCounter.intValue++
                lastOpenedPlaylistId.value = current.id
            }
            lastPlaylistDetail.value = current
            lastIsAlbum.value = uiState.isActiveDetailAlbum
        } else {
            lastOpenedPlaylistId.value = null
        }
    }
    LaunchedEffect(isForeground) {
        if (!isForeground) {
            lastPlaylistDetail.value = null
            lastIsAlbum.value = false
            selectedTrackForAction = null
        }
    }
    val detailListState = rememberSaveable(uiState.activePlaylistDetail?.id, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
    ) {
        val window = LocalAdaptiveWindow.current
        val searchMetrics = computeSearchLayoutMetrics(maxWidth, maxHeight)
        val split = window.showDetailAlongside(uiState.activePlaylistDetail != null, maxWidth, maxHeight)

        val feedContent: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PageBackground)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(searchBackdrop)
                ) {
                    AmbientTopPinkBackground(baseColor = PageBackground)
                    Box(modifier = Modifier.fillMaxSize().horizontalCutoutSafePadding()) {
                    when {
                        // 1. 用户尚未输入：展示空白状态（顶部搜索历史 + 底部热搜列表）
                        uiState.query.isEmpty() -> {
                            if (searchMetrics.singleColumnMaxWidth != Dp.Unspecified) {
                                AdaptiveContent(maxWidth = searchMetrics.singleColumnMaxWidth) {
                                    InitialSearchPage(
                                        history = uiState.searchHistory,
                                        hotSearches = uiState.hotSearches,
                                        isHotSearchLoading = uiState.isHotSearchLoading,
                                        topContentPadding = topContentPadding,
                                        bottomContentPadding = bottomContentPadding,
                                        onHistoryClick = { handleSelect { onHistoryClick(it) } },
                                        onClearHistory = onClearHistory,
                                        onRemoveHistory = onRemoveHistory,
                                        onHotSearchClick = { handleSelect { onHotSearchClick(it) } },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                InitialSearchPage(
                                    history = uiState.searchHistory,
                                    hotSearches = uiState.hotSearches,
                                    isHotSearchLoading = uiState.isHotSearchLoading,
                                    topContentPadding = topContentPadding,
                                    bottomContentPadding = bottomContentPadding,
                                    onHistoryClick = { handleSelect { onHistoryClick(it) } },
                                    onClearHistory = onClearHistory,
                                    onRemoveHistory = onRemoveHistory,
                                    onHotSearchClick = { handleSelect { onHotSearchClick(it) } },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // 2. 用户开始输入但尚未提交正式搜索：即时展示联想搜索建议
                        !uiState.isSearchSubmitted -> {
                            if (searchMetrics.singleColumnMaxWidth != Dp.Unspecified) {
                                AdaptiveContent(maxWidth = searchMetrics.singleColumnMaxWidth) {
                                    SearchSuggestionsSection(
                                        query = uiState.query,
                                        suggestions = uiState.suggestions,
                                        isLoading = uiState.isSuggestionLoading,
                                        topContentPadding = topContentPadding,
                                        bottomContentPadding = bottomContentPadding,
                                        onSearchSubmit = { handleSelect { onSearchSubmit() } },
                                        onSuggestionClick = { handleSelect { onSuggestionClick(it) } },
                                        onTrackClick = onTrackClick,
                                        onTrackMoreClick = { track -> handleSelect { selectedTrackForAction = track } },
                                        onArtistClick = { id, name, cover -> handleSelect { onArtistClick(id, name, cover) } },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                SearchSuggestionsSection(
                                    query = uiState.query,
                                    suggestions = uiState.suggestions,
                                    isLoading = uiState.isSuggestionLoading,
                                    topContentPadding = topContentPadding,
                                    bottomContentPadding = bottomContentPadding,
                                    onSearchSubmit = { handleSelect { onSearchSubmit() } },
                                    onSuggestionClick = { handleSelect { onSuggestionClick(it) } },
                                    onTrackClick = onTrackClick,
                                    onTrackMoreClick = { track -> handleSelect { selectedTrackForAction = track } },
                                    onArtistClick = { id, name, cover -> handleSelect { onArtistClick(id, name, cover) } },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        // 3. 用户提交搜索后：展示搜索结果（顶部分类标签浮于模糊区之上）
                        else -> {
                            when {
                                uiState.isLoading -> {
                                    ResultLoadingSection(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = resultsTopPadding, bottom = bottomContentPadding)
                                    )
                                }

                                shouldShowResultError(uiState) -> {
                                    ResultErrorSection(
                                        errorMessage = uiState.errorMessage ?: "搜索失败",
                                        onRetryClick = onRetryClick,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = resultsTopPadding, bottom = bottomContentPadding)
                                    )
                                }

                                items.isEmpty() -> {
                                    EmptyResultsSection(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = resultsTopPadding, bottom = bottomContentPadding)
                                    )
                                }

                                else -> {
                                    SearchResultsList(
                                        items = items,
                                        artworkGrid = selectedTab == SearchTab.ARTIST || selectedTab == SearchTab.ALBUM || selectedTab == SearchTab.PLAYLIST,
                                        topContentPadding = resultsTopPadding,
                                        bottomContentPadding = bottomContentPadding,
                                        onRowClick = onSuggestionClick,
                                        onArtistClick = { id, name, cover -> handleSelect { onArtistClick(id, name, cover) } },
                                        onTrackClick = onTrackClick,
                                        onTrackMoreClick = { track -> handleSelect { selectedTrackForAction = track } },
                                        onAlbumClick = { album ->
                                            handleSelect {
                                                onAlbumClick(album.id, album.title, album.artistName, album.coverUrl)
                                            }
                                        },
                                        onPlaylistClick = { playlist ->
                                            handleSelect {
                                                onPlaylistClick(playlist.id, playlist.name, playlist.trackCount, playlist.coverUrl)
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                    }
                }

                // 顶部渐进高斯模糊（由顶至底模糊半径递减）
                ProgressiveTopBlur(
                    backdrop = searchBackdrop,
                    totalHeight = if (uiState.isSearchSubmitted) topContentPadding + 64.dp else topContentPadding + 18.dp, // 模糊区总高度（提交搜索后需覆盖分类标签栏）
                    statusBarHeight = statusBarHeight,
                    modifier = Modifier.align(Alignment.TopCenter),
                    deepBlurRadius = 26.dp, // 顶部深层模糊半径（dp，越大越朦胧）
                    mediumBlurRadius = 13.dp, // 中段过渡层模糊半径（dp）
                    shallowBlurRadius = 4.5.dp // 底部浅层过渡模糊半径（dp，越小边缘衔接越柔和）
                )

                if (uiState.isSearchSubmitted) {
                    SearchTabsRow(
                        backdrop = searchBackdrop,
                        selectedTab = selectedTab,
                        onSelect = { selectedTab = it },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .horizontalCutoutSafePadding()
                            .then(
                                if (searchMetrics.tabsMaxWidth != Dp.Unspecified) {
                                    Modifier.widthIn(max = searchMetrics.tabsMaxWidth)
                                } else {
                                    Modifier
                                }
                            )
                            .fillMaxWidth()
                            .padding(top = topContentPadding + 4.dp, start = 16.dp, end = 16.dp) // 分类标签栏外边距
                    )
                }

                topHeader()
            }
        }

        RetainedMusicFeed(!split) { feedContent() }

        if (split) {
            uiState.activePlaylistDetail?.let { detail ->
                val glassBackdrop = LocalGlassBackdrop.current ?: searchBackdrop
                PlaylistDetailScreen(
                    detail = detail,
                    backdrop = glassBackdrop,
                    onClose = onClosePlaylistDetail,
                    onPlayTrack = { track -> onPlayPlaylistTrack(track, detail.tracks) },
                    onPlayAll = { onPlayPlaylistAll(detail.tracks) },
                    onShufflePlay = { onShufflePlaylist(detail.tracks) },
                    onTrackLikedChanged = onTrackLikedChanged,
                    onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                    isLoading = uiState.isLoadingDetail,
                    listState = detailListState,
                    filterByCurrentUserLikes = false,
                    defaultStyle = PlaylistDetailStyle.APPLE_MUSIC,
                    isAlbum = uiState.isActiveDetailAlbum
                )
            }
        } else {
            HorizontalSlideOverlayContainer(
                visible = uiState.activePlaylistDetail != null,
                animateExit = isForeground,
                modifier = Modifier.zIndex(20f)
            ) { isTransitioning ->
                val displayDetail = uiState.activePlaylistDetail ?: lastPlaylistDetail.value
                val displayIsAlbum = if (uiState.activePlaylistDetail != null) {
                    uiState.isActiveDetailAlbum
                } else {
                    lastIsAlbum.value
                }
                displayDetail?.let { detail ->
                    key(playlistOpenCounter.intValue) {
                        val glassBackdrop = LocalGlassBackdrop.current ?: searchBackdrop
                        PlaylistDetailScreen(
                            detail = detail,
                            backdrop = glassBackdrop,
                            onClose = onClosePlaylistDetail,
                            onPlayTrack = { track -> onPlayPlaylistTrack(track, detail.tracks) },
                            onPlayAll = { onPlayPlaylistAll(detail.tracks) },
                            onShufflePlay = { onShufflePlaylist(detail.tracks) },
                            onTrackLikedChanged = onTrackLikedChanged,
                            onTrackAddedToPlaylist = onTrackAddedToPlaylist,
                            isLoading = uiState.isLoadingDetail,
                            listState = detailListState,
                            filterByCurrentUserLikes = false,
                            defaultStyle = PlaylistDetailStyle.APPLE_MUSIC,
                            isAlbum = displayIsAlbum,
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

@Composable
private fun SearchTabsRow(
    backdrop: Backdrop,
    selectedTab: SearchTab,
    onSelect: (SearchTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = remember { SearchTab.entries }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelectedTab by rememberUpdatedState(selectedTab)
    val selectedIndex = tabs.indexOf(currentSelectedTab).coerceAtLeast(0)

    LiquidGlassSegmentedBar(
        backdrop = backdrop,
        itemCount = tabs.size,
        selectedIndex = selectedIndex,
        onSelect = { settledIndex -> currentOnSelect(tabs[settledIndex]) },
        modifier = modifier.fillMaxWidth(),
        barHeight = 44.dp, // 分类切换条高度
        cornerRadius = 22.dp, // 胶囊圆角半径（取高度一半）
        maxPressScale = GlassSliderDefaults.CompactMaxPressScale // 按压高亮滑块的最大放大倍率
    ) { isInsideSlider ->
        Row(modifier = Modifier.fillMaxSize()) {
            tabs.forEach { tab ->
                val itemModifier = if (!isInsideSlider) {
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            currentOnSelect(tab)
                        }
                } else {
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                }
                Box(
                    modifier = itemModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.title,
                        style = MiuixTheme.textStyles.footnote1.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isInsideSlider) FontWeight.Bold else FontWeight.Medium,
                            color = if (isInsideSlider) TabActiveBg else PrimaryText
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    items: List<SearchRowItem>,
    artworkGrid: Boolean,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onRowClick: (String) -> Unit,
    onArtistClick: (Long, String, String?) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onAlbumClick: (SearchRowItem.Album) -> Unit,
    onPlaylistClick: (SearchRowItem.Playlist) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val renderRow: @Composable (SearchRowItem) -> Unit = { item ->
            when (item) {
                is SearchRowItem.Song -> SongRow(
                    track = item.track,
                    onClick = { onTrackClick(item.track) },
                    onMoreClick = { onTrackMoreClick(item.track) }
                )

                is SearchRowItem.Album -> AlbumRow(
                    title = item.title,
                    artistName = item.artistName,
                    coverUrl = item.coverUrl,
                    onClick = { onAlbumClick(item) }
                )

                is SearchRowItem.Artist -> ArtistRow(
                    name = item.name,
                    coverUrl = item.coverUrl,
                    onClick = {
                        onArtistClick(item.id, item.name, item.coverUrl)
                    }
                )

                is SearchRowItem.Playlist -> PlaylistRow(
                    name = item.name,
                    trackCount = item.trackCount,
                    coverUrl = item.coverUrl,
                    onClick = { onPlaylistClick(item) }
                )

                is SearchRowItem.Suggestion -> SuggestionRow(
                    keyword = item.keyword,
                    onClick = { onRowClick(item.keyword) }
                )
            }
    }
    BoxWithConstraints(modifier) {
        val metrics = computeSearchLayoutMetrics(maxWidth, maxHeight)
        // 宽屏网格阈值：容器宽度 >= 500.dp 时艺人/专辑/歌单分类切为网格卡片展示
        val useGrid = artworkGrid && maxWidth >= 500.dp
        var previousGrid by rememberSaveable { mutableStateOf(useGrid) }
        LaunchedEffect(useGrid) {
            if (previousGrid != useGrid) {
                if (useGrid) gridState.scrollToItem(listState.firstVisibleItemIndex.coerceAtMost((items.size - 1).coerceAtLeast(0)), listState.firstVisibleItemScrollOffset)
                else listState.scrollToItem(gridState.firstVisibleItemIndex.coerceAtMost((items.size - 1).coerceAtLeast(0)), gridState.firstVisibleItemScrollOffset)
            }
            previousGrid = useGrid
        }
        val suggestions = remember(items) { items.filterIsInstance<SearchRowItem.Suggestion>() }
        val songs = remember(items) { items.filterIsInstance<SearchRowItem.Song>() }
        val entities = remember(items) {
            items.filter { it is SearchRowItem.Artist || it is SearchRowItem.Album || it is SearchRowItem.Playlist }
        }
        val mixedResults = songs.isNotEmpty() && entities.isNotEmpty()
        val resultsList: @Composable (List<SearchRowItem>, String?) -> Unit = { results, sectionTitle ->
            LazyColumn(
                Modifier.fillMaxSize().verticalElasticOverscroll(),
                state = listState,
                contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
            ) {
                if (!sectionTitle.isNullOrBlank()) {
                    item(key = "section_title_$sectionTitle") {
                        SmallTitle(
                            text = sectionTitle,
                            textColor = SecondaryText,
                            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
                        )
                    }
                }
                items(results, key = { it.key }) { item ->
                    renderRow(item)
                    HorizontalDivider(Modifier.padding(start = 84.dp, end = 20.dp), color = DividerColor)
                }
            }
        }

        if (metrics.useTwoPaneBestResults && mixedResults && !artworkGrid) {
            // 平板横屏 / 手机横屏最佳结果双栏：
            // 左栏放紧凑相关搜索胶囊 + 艺人/专辑/歌单（平板 2 列小卡、手机横屏紧凑行），彻底告别无图巨型占位块；
            // 右栏放单列歌曲列表。
            AdaptiveContent(maxWidth = metrics.contentMaxWidth) {
                AdaptiveTwoPane(
                    Modifier
                        .fillMaxSize()
                        .testTag("search_two_pane_best"),
                    primaryFraction = metrics.leftPaneFraction,
                    gap = 20.dp,
                    primary = {
                        LazyColumn(
                            Modifier
                                .fillMaxSize()
                                .verticalElasticOverscroll(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                top = topContentPadding + 10.dp,
                                end = 8.dp,
                                bottom = bottomContentPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (suggestions.isNotEmpty()) {
                                item(key = "best_suggestions_chips") {
                                    SearchSuggestionChipsBlock(
                                        suggestions = suggestions,
                                        onClick = onRowClick
                                    )
                                }
                            }
                            item(key = "best_entities_header") {
                                SmallTitle(
                                    text = "艺人、专辑与歌单",
                                    textColor = SecondaryText,
                                    insideMargin = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            if (metrics.leftEntityGridColumns >= 2) {
                                val rows = entities.chunked(2)
                                items(rows, key = { row -> row.joinToString("_") { it.key } }) { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        rowItems.forEach { entity ->
                                            Box(Modifier.weight(1f)) {
                                                SearchArtworkCard(
                                                    item = entity,
                                                    onQuery = onRowClick,
                                                    onArtist = onArtistClick,
                                                    onTrack = onTrackClick,
                                                    onAlbum = onAlbumClick,
                                                    onPlaylist = onPlaylistClick,
                                                    cornerRadius = 14.dp,
                                                    titleFontSizeSp = 14f
                                                )
                                            }
                                        }
                                        if (rowItems.size < 2) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            } else {
                                items(entities, key = { it.key }) { entity ->
                                    renderRow(entity)
                                    HorizontalDivider(
                                        Modifier.padding(start = 80.dp, end = 8.dp),
                                        color = DividerColor
                                    )
                                }
                            }
                        }
                    },
                    secondary = { resultsList(songs, "歌曲") }
                )
            }
        } else if (!metrics.useTwoPaneBestResults && mixedResults && !artworkGrid) {
            // 平板竖屏与手机竖屏统一采用「相关搜索胶囊 → 艺人/专辑/歌单横滑小卡 → 歌曲列表」单栏布局
            val portraitBestContent: @Composable () -> Unit = {
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .verticalElasticOverscroll()
                        .testTag(
                            if (metrics.mode == SearchLayoutMode.TABLET_PORTRAIT) {
                                "search_tablet_portrait_best"
                            } else {
                                "search_compact_portrait_best"
                            }
                        ),
                    state = listState,
                    contentPadding = PaddingValues(top = topContentPadding + 8.dp, bottom = bottomContentPadding)
                ) {
                    if (suggestions.isNotEmpty()) {
                        item(key = "portrait_suggestions_chips") {
                            Box(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                SearchSuggestionChipsBlock(
                                    suggestions = suggestions,
                                    onClick = onRowClick
                                )
                            }
                        }
                    }
                    item(key = "portrait_entities_header") {
                        SmallTitle(
                            text = "艺人、专辑与歌单",
                            textColor = SecondaryText,
                            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp)
                        )
                    }
                    item(key = "portrait_entities_shelf") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(if (metrics.mode == SearchLayoutMode.COMPACT_PORTRAIT) 12.dp else 14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(entities, key = { it.key }) { entity ->
                                Box(Modifier.width(metrics.portraitEntityShelfCardWidth)) {
                                    SearchArtworkCard(
                                        item = entity,
                                        onQuery = onRowClick,
                                        onArtist = onArtistClick,
                                        onTrack = onTrackClick,
                                        onAlbum = onAlbumClick,
                                        onPlaylist = onPlaylistClick,
                                        cornerRadius = 14.dp,
                                        titleFontSizeSp = if (metrics.mode == SearchLayoutMode.COMPACT_PORTRAIT) 13.5f else 14f
                                    )
                                }
                            }
                        }
                    }
                    item(key = "portrait_songs_header") {
                        SmallTitle(
                            text = "歌曲",
                            textColor = SecondaryText,
                            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                        )
                    }
                    items(songs, key = { it.key }) { song ->
                        renderRow(song)
                        HorizontalDivider(Modifier.padding(start = 84.dp, end = 20.dp), color = DividerColor)
                    }
                }
            }
            if (metrics.singleColumnMaxWidth != Dp.Unspecified) {
                AdaptiveContent(maxWidth = metrics.singleColumnMaxWidth) { portraitBestContent() }
            } else {
                portraitBestContent()
            }
        } else if (useGrid) {
            val gridContent: @Composable () -> Unit = {
                LazyVerticalGrid(
                    GridCells.Adaptive(metrics.gridMinCellWidth), // 网格卡片最小自适应列宽（dp，决定每行列数）
                    Modifier.fillMaxSize(),
                    state = gridState,
                    contentPadding = PaddingValues(start = 20.dp, top = topContentPadding + 20.dp, end = 20.dp, bottom = bottomContentPadding),
                    horizontalArrangement = Arrangement.spacedBy(18.dp), // 网格卡片水平间距
                    verticalArrangement = Arrangement.spacedBy(22.dp) // 网格卡片垂直间距
                ) {
                    items(items, key = { it.key }) { item ->
                        SearchArtworkCard(item, onRowClick, onArtistClick, onTrackClick, onAlbumClick, onPlaylistClick)
                    }
                }
            }
            if (metrics.contentMaxWidth != Dp.Unspecified) {
                AdaptiveContent(maxWidth = metrics.contentMaxWidth) { gridContent() }
            } else {
                gridContent()
            }
        } else if (metrics.singleColumnMaxWidth != Dp.Unspecified) {
            AdaptiveContent(maxWidth = metrics.singleColumnMaxWidth) { resultsList(items, null) }
        } else {
            resultsList(items, null)
        }
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchSuggestionChipsBlock(
    suggestions: List<SearchRowItem.Suggestion>,
    onClick: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SmallTitle(
            text = "相关搜索",
            textColor = SecondaryText,
            insideMargin = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            suggestions.forEach { suggestion ->
                Surface(
                    color = AppTheme.colors.surfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CardPressedScale
                    ) { onClick(suggestion.keyword) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nav_search),
                            contentDescription = null,
                            tint = SecondaryText,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = suggestion.keyword,
                            fontSize = 13.sp,
                            color = PrimaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchArtworkCard(
    item: SearchRowItem,
    onQuery: (String) -> Unit,
    onArtist: (Long, String, String?) -> Unit,
    onTrack: (Track) -> Unit,
    onAlbum: (SearchRowItem.Album) -> Unit,
    onPlaylist: (SearchRowItem.Playlist) -> Unit,
    cornerRadius: Dp = 18.dp,
    titleFontSizeSp: Float = 15.5f
) {
    val image: String?
    val title: String
    val subtitle: String
    val action: () -> Unit
    when (item) {
        is SearchRowItem.Artist -> { image = item.coverUrl; title = item.name; subtitle = "艺人"; action = { onArtist(item.id, item.name, image) } }
        is SearchRowItem.Album -> { image = item.coverUrl; title = item.title; subtitle = item.artistName; action = { onAlbum(item) } }
        is SearchRowItem.Playlist -> { image = item.coverUrl; title = item.name; subtitle = "${item.trackCount} 首歌曲"; action = { onPlaylist(item) } }
        is SearchRowItem.Song -> { image = item.track.coverUrl; title = item.track.title; subtitle = item.track.artists.joinToString(" / ") { it.name }; action = { onTrack(item.track) } }
        is SearchRowItem.Suggestion -> { image = null; title = item.keyword; subtitle = "搜索建议"; action = { onQuery(title) } }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .bouncyClickable(
                pressedScale = BouncyClickableDefaults.CardPressedScale,
                onClick = action
            )
            .padding(2.dp)
    ) {
        // 1:1 封面容器：艺人使用圆形裁剪，其余使用超椭圆圆角
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(if (item is SearchRowItem.Artist) Modifier.clip(CircleShape) else Modifier.squircleClip(cornerRadius))
                .background(AppTheme.colors.placeholder),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_nav_search),
                contentDescription = null,
                tint = SecondaryText,
                modifier = Modifier.size(28.dp)
            )
            if (!image.isNullOrBlank()) {
                AsyncImage(model = image, contentDescription = title, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            fontSize = titleFontSizeSp.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = PrimaryText
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = SecondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SongRow(
    track: Track,
    onClick: () -> Unit,
    onMoreClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(start = 16.dp, end = 7.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(
            imageUrl = track.coverUrl ?: track.album.coverUrl,
            size = 56.dp, // 列表行封面尺寸
            isCircle = false
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = track.title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "歌曲 · ${track.artists.joinToString("/") { it.name }.ifBlank { "未知艺人" }}",
                fontSize = 11.sp,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            track.matchedLyric?.takeIf { it.isNotBlank() }?.let { matchedLyric ->
                Text(
                    text = "歌词：\"$matchedLyric\"",
                    fontSize = 12.sp,
                    color = SecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = MiuixIcons.More,
                contentDescription = "更多操作",
                tint = PrimaryText,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AlbumRow(
    title: String,
    artistName: String,
    coverUrl: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(
            imageUrl = coverUrl,
            size = 56.dp,
            isCircle = false
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "专辑 · $artistName",
                fontSize = 11.sp,
                color = SecondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = MiuixIcons.ChevronForward,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun ArtistRow(
    name: String,
    coverUrl: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(
            imageUrl = coverUrl,
            size = 56.dp,
            isCircle = true
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "艺人",
                fontSize = 11.sp,
                color = SecondaryText
            )
        }

        Icon(
            imageVector = MiuixIcons.ChevronForward,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun PlaylistRow(
    name: String,
    trackCount: Int,
    coverUrl: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(
            imageUrl = coverUrl,
            size = 56.dp,
            isCircle = false
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrimaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "播放列表 · $trackCount 首",
                fontSize = 11.sp,
                color = SecondaryText
            )
        }

        Icon(
            imageVector = MiuixIcons.ChevronForward,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun SuggestionRow(
    keyword: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_nav_search),
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(20.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = keyword,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun Artwork(
    imageUrl: String?,
    size: Dp,
    isCircle: Boolean
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .size(size)
            .then(if (isCircle) Modifier.clip(CircleShape) else Modifier.squircleClip(10.dp)) // 圆形头像或 10.dp 超椭圆封面圆角
            .background(colors.placeholder),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_nav_search),
            contentDescription = null,
            tint = if (colors.isDark) Color.White.copy(alpha = 0.65f) else Color.White,
            modifier = Modifier.size(size * 0.45f)
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
fun ResultLoadingSection(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AppLoadingIndicator(color = SecondaryText, strokeWidth = 2.dp)
    }
}

@Composable
fun ResultErrorSection(
    errorMessage: String,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_cloud_off),
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(text = "搜索遇到问题", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = PrimaryText)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = errorMessage,
            fontSize = 13.sp,
            color = SecondaryText,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "提示：请检查设备网络状态后重试",
            fontSize = 12.sp,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetryClick,
            colors = ButtonDefaults.buttonColorsPrimary()
        ) {
            Icon(painter = painterResource(R.drawable.ic_refresh), contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("重新搜索")
        }
    }
}

@Composable
private fun InitialSearchPage(
    history: List<String>,
    hotSearches: List<HotSearchItem>,
    isHotSearchLoading: Boolean,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onHistoryClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    onHotSearchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .verticalElasticOverscroll(),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
    ) {
        // 顶部搜索历史
        if (history.isNotEmpty()) {
            item(key = "search_history") {
                SearchHistorySection(
                    history = history,
                    onHistoryClick = onHistoryClick,
                    onClearHistory = onClearHistory,
                    onRemoveHistory = onRemoveHistory
                )
            }
        }

        // 下方热搜列表：直接展示在搜索历史下方，弹出键盘时底部抬起覆盖
        item(key = "hot_search") {
            HotSearchSection(
                hotSearches = hotSearches,
                isLoading = isHotSearchLoading,
                onHotSearchClick = onHotSearchClick
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchHistorySection(
    history: List<String>,
    onHistoryClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRemoveHistory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearDialog by remember { mutableStateOf(false) }

    if (showClearDialog) {
        AdaptiveAlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = "清空搜索历史",
            text = "确定要清空全部搜索历史吗？",
            confirmText = "清空",
            confirmColor = TabActiveBg,
            onConfirm = {
                onClearHistory()
                showClearDialog = false
            },
            dismissText = "取消",
            onDismiss = { showClearDialog = false }
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmallTitle(
                text = "搜索历史",
                textColor = PrimaryText,
                insideMargin = PaddingValues(0.dp)
            )
            Icon(
                painter = painterResource(id = R.drawable.ic_delete_history),
                contentDescription = "清空搜索历史",
                tint = SecondaryText,
                modifier = Modifier
                    .size(19.dp)
                    .bouncyClickable(pressedScale = BouncyClickableDefaults.CompactPressedScale) {
                        showClearDialog = true
                    }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 搜索历史标签流式布局（展示条数上限由 SearchHistoryManager.MAX_HISTORY_COUNT 控制）
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp), // 历史标签水平间距
            verticalArrangement = Arrangement.spacedBy(8.dp), // 历史标签垂直间距
            modifier = Modifier.fillMaxWidth()
        ) {
            history.forEach { keyword ->
                Surface(
                    color = AppTheme.colors.surfaceVariant,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.bouncyClickable(
                        pressedScale = BouncyClickableDefaults.CardPressedScale
                    ) { onHistoryClick(keyword) }
                ) {
                    Text(
                        text = keyword,
                        fontSize = 13.sp,
                        color = PrimaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp) // 历史标签内部留白
                    )
                }
            }
        }
    }
}

@Composable
private fun HotSearchSection(
    hotSearches: List<HotSearchItem>,
    isLoading: Boolean,
    onHotSearchClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        SmallTitle(
            text = "热搜榜",
            textColor = PrimaryText,
            insideMargin = PaddingValues(0.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (isLoading && hotSearches.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp), // 热搜加载态占位高度
                contentAlignment = Alignment.Center
            ) {
                AppLoadingIndicator(
                    color = SecondaryText,
                    strokeWidth = 2.dp,
                    size = 24.dp
                )
            }
        } else {
            val colors = AppTheme.colors
            // 展示接口返回的全部热搜条目（不额外截断）
            hotSearches.forEachIndexed { index, item ->
                val rank = index + 1
                val isTopThree = rank <= 3 // 前 3 名序号与标题加粗并使用强调色
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onHotSearchClick(item.searchWord) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rank.toString(),
                        fontSize = 16.sp,
                        fontWeight = if (isTopThree) FontWeight.Bold else FontWeight.Medium,
                        color = if (isTopThree) colors.accent else colors.textSecondary,
                        modifier = Modifier.width(32.dp),
                        textAlign = TextAlign.Start
                    )

                    Column(
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.searchWord,
                                fontSize = 15.sp,
                                fontWeight = if (isTopThree) FontWeight.SemiBold else FontWeight.Normal,
                                color = PrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (!item.iconUrl.isNullOrBlank()) {
                                Spacer(modifier = Modifier.width(6.dp))
                                AsyncImage(
                                    model = item.iconUrl,
                                    contentDescription = null,
                                    modifier = Modifier.height(14.dp),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }

                        if (item.content.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.content,
                                fontSize = 12.sp,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (item.score > 0) {
                        Text(
                            text = formatHotScore(item.score),
                            fontSize = 12.sp,
                            color = colors.textTertiary
                        )
                    }
                }
            }
        }
    }
}

private fun formatHotScore(score: Long): String {
    return when {
        score >= 10_000 -> String.format(Locale.CHINA, "%.1f万", score / 10000.0)
        score > 0 -> score.toString()
        else -> ""
    }
}

@Composable
private fun SearchSuggestionsSection(
    query: String,
    suggestions: SearchSuggestions,
    isLoading: Boolean,
    topContentPadding: Dp,
    bottomContentPadding: Dp,
    onSearchSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    onArtistClick: (Long, String, String?) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .verticalElasticOverscroll(),
        contentPadding = PaddingValues(top = topContentPadding, bottom = bottomContentPadding)
    ) {
        // 第一项：直接搜索输入的当前关键词
        item(key = "suggest_current_query") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSearchSubmit() }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_search),
                    contentDescription = null,
                    tint = TabActiveBg,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = buildAnnotatedString {
                        append("搜索 “")
                        withStyle(style = SpanStyle(color = TabActiveBg, fontWeight = FontWeight.SemiBold)) {
                            append(query)
                        }
                        append("”")
                    },
                    fontSize = 16.sp,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp, end = 20.dp),
                color = DividerColor
            )
        }

        // 匹配建议关键词列表
        items(suggestions.allMatch, key = { "suggest_match_$it" }) { keyword ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSuggestionClick(keyword) }
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_nav_search),
                    contentDescription = null,
                    tint = SecondaryText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = keyword,
                    fontSize = 16.sp,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 54.dp, end = 20.dp),
                color = DividerColor
            )
        }

        // 单曲联想
        if (suggestions.songs.isNotEmpty()) {
            items(suggestions.songs, key = { "suggest_song_${it.id}" }) { track ->
                SongRow(
                    track = track,
                    onClick = { onTrackClick(track) },
                    onMoreClick = { onTrackMoreClick(track) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 84.dp, end = 20.dp),
                    color = DividerColor
                )
            }
        }

        // 艺人联想
        if (suggestions.artists.isNotEmpty()) {
            items(suggestions.artists, key = { "suggest_artist_${it.id}" }) { artist ->
                ArtistRow(
                    name = artist.name,
                    coverUrl = artist.coverUrl,
                    onClick = { onArtistClick(artist.id, artist.name, artist.coverUrl) }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 84.dp, end = 20.dp),
                    color = DividerColor
                )
            }
        }
    }
}

@Composable
fun EmptyResultsSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "没有找到匹配结果",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryText
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "可以试试更短的关键词",
            fontSize = 13.sp,
            color = SecondaryText
        )
    }
}

private fun buildSearchItems(
    uiState: SearchUiState,
    selectedTab: SearchTab
): List<SearchRowItem> {
    val tracks = uiState.tracks

    // 建立歌手头像索引表，优先从搜索歌手列表与建议歌手列表中提取真实头像
    val artistAvatarMap = mutableMapOf<Long, String>()
    uiState.artists.forEach { artist ->
        artist.coverUrl?.takeIf { it.isNotBlank() }?.let { artistAvatarMap[artist.id] = it }
    }
    uiState.suggestions.artists.forEach { suggestion ->
        suggestion.coverUrl?.takeIf { it.isNotBlank() }?.let { artistAvatarMap.putIfAbsent(suggestion.id, it) }
    }

    val artists: List<SearchRowItem.Artist> = if (uiState.artists.isNotEmpty()) {
        uiState.artists.map {
            SearchRowItem.Artist(
                id = it.id,
                name = it.name,
                coverUrl = it.coverUrl ?: artistAvatarMap[it.id]
            )
        }
    } else {
        tracks
            .flatMap { track ->
                track.artists.map { artist ->
                    SearchRowItem.Artist(
                        id = artist.id,
                        name = artist.name,
                        coverUrl = artistAvatarMap[artist.id] ?: artist.coverUrl
                    )
                }
            }
            .distinctBy { it.id }
    }

    val albums = tracks
        .map {
            SearchRowItem.Album(
                id = it.album.id,
                title = it.album.title,
                artistName = it.artists.firstOrNull()?.name ?: "未知艺人",
                coverUrl = it.album.coverUrl ?: it.coverUrl
            )
        }
        .distinctBy { if (it.id > 0L) it.id else it.title }

    val playlists = (if (uiState.playlists.isNotEmpty()) {
        uiState.playlists.map {
            SearchRowItem.Playlist(
                id = it.id,
                name = it.name,
                trackCount = it.trackCount,
                coverUrl = it.coverUrl
            )
        }
    } else {
        uiState.suggestions.playlists.map {
            SearchRowItem.Playlist(
                id = it.id,
                name = it.name,
                trackCount = it.trackCount,
                coverUrl = it.coverUrl
            )
        }
    }).distinctBy { it.id }

    return when (selectedTab) {
        SearchTab.BEST -> {
            val mixed = mutableListOf<SearchRowItem>()
            // 1) 关键词联想建议展示上限（最多 3 条）
            mixed += uiState.suggestions.allMatch.take(3).map { SearchRowItem.Suggestion(it) }
            // 2) 最佳结果中的歌曲展示上限（最多 8 首）
            mixed += tracks.take(8).map { SearchRowItem.Song(it) }
            // 3) 艺人展示上限（最多 4 位）
            mixed += artists.take(4)
            // 4) 专辑展示上限（最多 4 张）
            mixed += albums.take(4)
            // 5) 歌单展示上限（最多 4 个）
            mixed += playlists.take(4)
            mixed
        }

        SearchTab.SONG -> tracks.map { SearchRowItem.Song(it) }
        SearchTab.ARTIST -> artists
        SearchTab.ALBUM -> albums
        SearchTab.PLAYLIST -> playlists
    }
}

fun shouldShowInitialEmptyState(uiState: SearchUiState): Boolean =
    uiState.query.isEmpty()

fun shouldShowResultError(uiState: SearchUiState): Boolean =
    uiState.query.isNotEmpty() &&
        !uiState.isLoading &&
        uiState.errorMessage != null &&
        uiState.tracks.isEmpty()

fun formatDuration(durationMs: Long): String {
    val seconds = (durationMs / 1000) % 60
    val minutes = (durationMs / 1000 / 60) % 60
    val hours = durationMs / 1000 / 60 / 60
    return when {
        hours > 0 -> String.format("%d:%02d:%02d", hours, minutes, seconds)
        else -> String.format("%d:%02d", minutes, seconds)
    }
}

fun SearchSuggestions.isNotEmpty(): Boolean =
    songs.isNotEmpty() || artists.isNotEmpty() || playlists.isNotEmpty() || allMatch.isNotEmpty()
