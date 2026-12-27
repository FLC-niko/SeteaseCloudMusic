package com.example.seteasecloudmusic.feature.mine.presentation

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveAlertDialog
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.player.FavoriteTracksManager
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import com.example.seteasecloudmusic.core.ui.adaptive.AdaptiveTwoPane
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.core.ui.adaptive.LocalContentBottomPadding
import com.example.seteasecloudmusic.core.ui.adaptive.MusicPaneHeader
import com.example.seteasecloudmusic.core.ui.adaptive.horizontalCutoutSafePadding
import com.example.seteasecloudmusic.core.ui.adaptive.rememberDeviceCornerRadius
import com.example.seteasecloudmusic.core.ui.adaptive.safeTopBarPadding
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassCircleButton
import com.example.seteasecloudmusic.core.ui.components.ProgressiveTopBlur
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.core.player.PlayerEntryPoints
import com.example.seteasecloudmusic.core.ui.navigation.LocalNavigationScrollState
import com.example.seteasecloudmusic.core.ui.navigation.toNavigationViewport
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val PlaylistPageBg: Color
    @Composable
    get() = AppTheme.colors.backgroundSecondary
internal val PlaylistTextPrimary: Color
    @Composable
    get() = AppTheme.colors.textPrimary
private val PlaylistTextSecondary: Color
    @Composable
    get() = AppTheme.colors.textSecondary
private val PlaylistDividerColor: Color
    @Composable
    get() = AppTheme.colors.divider
internal val PlaylistDetailAccentColor: Color
    @Composable
    get() = AppTheme.colors.accent

// 歌单详情页本地样式与背景偏好存储键
private const val PREFS_NAME = "app_settings_prefs"
private const val KEY_PLAYLIST_STYLE = "playlist_detail_style"
private const val KEY_PLAYLIST_COLOR_BACKGROUND = "playlist_color_background_enabled"

internal fun playlistStylePrefKey(playlistId: Long): String = "${KEY_PLAYLIST_STYLE}_$playlistId"

internal fun playlistColorBackgroundPrefKey(playlistId: Long?): String =
    if (playlistId != null) "${KEY_PLAYLIST_COLOR_BACKGROUND}_$playlistId" else KEY_PLAYLIST_COLOR_BACKGROUND

/** 从本地偏好读取指定歌单的详情页视觉风格，未配置时回退至 [defaultStyle]。 */
internal fun loadPlaylistDetailStyle(
    prefs: android.content.SharedPreferences,
    playlistId: Long,
    defaultStyle: PlaylistDetailStyle
): PlaylistDetailStyle {
    val saved = prefs.getString(playlistStylePrefKey(playlistId), null)
    return PlaylistDetailStyle.values().firstOrNull { it.id == saved } ?: defaultStyle
}

/**
 * 歌单 / 专辑详情页主入口。
 *
 * 根据窗口尺寸与 `embedded` 标记自适应切换紧凑单栏、双栏分屏及嵌入式右栏布局；
 * 支持预测性返回手势、封面动态取色背景、多选批量操作及拖拽排序编辑模式。
 */
@Composable
fun PlaylistDetailScreen(
    detail: PlaylistDetail,
    backdrop: Backdrop,
    onClose: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    onShufflePlay: (() -> Unit)? = null,
    isLoading: Boolean = false,
    embedded: Boolean = false,
    listState: androidx.compose.foundation.lazy.LazyListState = rememberLazyListState(),
    onTrackLikedChanged: ((Track, Boolean) -> Unit)? = null,
    onTrackAddedToPlaylist: ((Long, Track) -> Unit)? = null,
    onTracksAddedToPlaylist: ((Long, List<Track>) -> Unit)? = null,
    onTracksReordered: ((List<Track>) -> Unit)? = null,
    onDeleteTracks: ((Set<Long>) -> Unit)? = null,
    filterByCurrentUserLikes: Boolean = true,
    defaultStyle: PlaylistDetailStyle = PlaylistDetailStyle.APPLE_MUSIC,
    isAlbum: Boolean = false,
    isTransitioning: Boolean = false
) {
    val bottom = LocalContentBottomPadding.current
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }

    // 识别「我喜欢的音乐」歌单，按实时红心集合过滤曲目列表
    val isLikedPlaylist = remember(detail.name, detail.id, filterByCurrentUserLikes) {
        filterByCurrentUserLikes && (
            detail.name.contains("喜欢") || (detail.id != LOCAL_PLAYLIST_ID && detail.description?.contains("红心") == true)
        )
    }

    val likedTrackIds by FavoriteTracksManager.likedTrackIds.collectAsState()

    val effectiveTracks = remember(detail.tracks, isLikedPlaylist, likedTrackIds) {
        if (isLikedPlaylist && likedTrackIds.isNotEmpty()) {
            detail.tracks.filter { it.id in likedTrackIds }
        } else {
            detail.tracks
        }
    }

    // 编辑模式下的本地曲目副本（退出或执行批量操作时按需提交排序变更）
    var localTracks by remember(detail.id) { mutableStateOf(effectiveTracks) }

    var isEditMode by remember { mutableStateOf(false) }
    val canReorder = onTracksReordered != null && detail.id != LOCAL_PLAYLIST_ID
    val canDelete = canReorder && onDeleteTracks != null
    var selectedTrackIds by remember { mutableStateOf(emptySet<Long>()) }
    var showBatchAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    // 非编辑状态下同步外部曲目列表更新，避免覆盖拖拽中的临时顺序
    LaunchedEffect(effectiveTracks) {
        if (!isEditMode) {
            localTracks = effectiveTracks
        }
    }

    // 进入编辑模式时隐藏全局底部播放条与导航栏，避免与批量操作底栏重叠
    DisposableEffect(isEditMode) {
        PlayerEntryPoints.setBottomChromeHidden(isEditMode)
        onDispose {
            PlayerEntryPoints.setBottomChromeHidden(false)
        }
    }

    // 将详情页列表滚动状态挂载到导航栏，支持滚动联动显隐
    val navigationScroll = LocalNavigationScrollState.current
    DisposableEffect(navigationScroll, listState) {
        val viewport = listState.toNavigationViewport()
        navigationScroll?.attachDetailViewport(viewport)
        onDispose {
            navigationScroll?.detachDetailViewport(viewport)
        }
    }

    // 「我喜欢的音乐」优先取首曲封面，确保红心变更后封面与取色同步更新
    val firstTrackCoverUrl = remember(localTracks) {
        localTracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
            ?: localTracks.firstOrNull { !it.album.coverUrl.isNullOrBlank() }?.album?.coverUrl
    }
    val resolvedCoverUrl = remember(isLikedPlaylist, firstTrackCoverUrl, detail.coverUrl) {
        if (isLikedPlaylist) firstTrackCoverUrl else detail.coverUrl
    }

    val currentDetail = remember(detail, localTracks, resolvedCoverUrl) {
        detail.copy(
            coverUrl = resolvedCoverUrl,
            tracks = localTracks,
            trackCount = if (isLikedPlaylist) localTracks.size else detail.trackCount.coerceAtLeast(localTracks.size)
        )
    }

    val stylePrefKey = remember(detail.id) { playlistStylePrefKey(detail.id) }
    var currentStyle by remember(prefs, stylePrefKey, defaultStyle) {
        mutableStateOf(loadPlaylistDetailStyle(prefs, detail.id, defaultStyle))
    }

    var showMoreSheet by remember { mutableStateOf(false) }
    var selectedTrackForAction by remember { mutableStateOf<Track?>(null) }

    val commitReorderIfNeeded: () -> Unit = {
        if (localTracks.map { it.id } != effectiveTracks.map { it.id }) {
            onTracksReordered?.invoke(localTracks)
        }
    }

    val handlePlayNextSelected: () -> Unit = {
        if (selectedTrackIds.isEmpty()) {
            Toast.makeText(context, "请先选择歌曲", Toast.LENGTH_SHORT).show()
        } else {
            val selected = localTracks.filter { it.id in selectedTrackIds }
            PlayerEntryPoints.playerController().insertNextBatch(selected)
            Toast.makeText(context, "已添加 ${selected.size} 首歌曲到下一首播放", Toast.LENGTH_SHORT).show()
            commitReorderIfNeeded()
            isEditMode = false
            selectedTrackIds = emptySet()
        }
    }

    val handleAddToPlaylistSelected: () -> Unit = {
        if (selectedTrackIds.isEmpty()) {
            Toast.makeText(context, "请先选择歌曲", Toast.LENGTH_SHORT).show()
        } else {
            showBatchAddToPlaylistSheet = true
        }
    }

    val handleDownloadSelected: () -> Unit = {
        if (selectedTrackIds.isEmpty()) {
            Toast.makeText(context, "请先选择歌曲", Toast.LENGTH_SHORT).show()
        } else {
            val selected = localTracks.filter { it.id in selectedTrackIds }
            val downloadManager = PlayerEntryPoints.downloadManagerOrNull()
            if (downloadManager == null) {
                Toast.makeText(context, "下载服务未初始化", Toast.LENGTH_SHORT).show()
            } else {
                val res = downloadManager.enqueueBatch(selected, playlistName = detail.name)
                val skipped = res.alreadyDownloadedCount + res.alreadyInQueueCount + res.localSkippedCount
                val message = when {
                    res.enqueuedCount > 0 && skipped > 0 ->
                        "已将 ${res.enqueuedCount} 首歌曲加入下载队列（跳过 $skipped 首已下载/队列/本地曲目）"
                    res.enqueuedCount > 0 ->
                        "已将 ${res.enqueuedCount} 首歌曲加入下载队列"
                    else ->
                        "所选歌曲均已下载或在队列中"
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            }
            commitReorderIfNeeded()
            isEditMode = false
            selectedTrackIds = emptySet()
        }
    }

    val handleDeleteSelected: () -> Unit = {
        if (!canDelete) {
            Toast.makeText(context, "当前歌单不支持删除歌曲", Toast.LENGTH_SHORT).show()
        } else if (selectedTrackIds.isEmpty()) {
            Toast.makeText(context, "请先选择歌曲", Toast.LENGTH_SHORT).show()
        } else {
            showDeleteConfirmDialog = true
        }
    }

    val handleToggleSelect: (Long) -> Unit = { trackId ->
        selectedTrackIds = if (trackId in selectedTrackIds) {
            selectedTrackIds - trackId
        } else {
            selectedTrackIds + trackId
        }
    }

    val handleSelectAll: () -> Unit = {
        val allSelected = localTracks.isNotEmpty() && selectedTrackIds.size == localTracks.size
        selectedTrackIds = if (allSelected) emptySet() else localTracks.map { it.id }.toSet()
    }

    val handleEnterEditMode: (Track) -> Unit = { track ->
        isEditMode = true
        selectedTrackIds = setOf(track.id)
    }

    val handleExitEditMode: () -> Unit = {
        commitReorderIfNeeded()
        isEditMode = false
        selectedTrackIds = emptySet()
    }

    val handleTracksReordered: (List<Track>) -> Unit = { reordered ->
        localTracks = reordered
    }

    val handleStyleChange: (PlaylistDetailStyle) -> Unit = { newStyle ->
        currentStyle = newStyle
        prefs.edit().putString(stylePrefKey, newStyle.id).apply()
    }

    val colorBgPrefKey = remember(detail.id) { playlistColorBackgroundPrefKey(detail.id) }
    var useColorBackground by remember(prefs, colorBgPrefKey) {
        mutableStateOf(prefs.getBoolean(colorBgPrefKey, true))
    }

    val handleToggleColorBackground: (Boolean) -> Unit = { enabled ->
        useColorBackground = enabled
        prefs.edit().putBoolean(colorBgPrefKey, enabled).apply()
    }

    val appIsDark = AppTheme.isDark
    val dominantColor by rememberCoverDominantDarkColor(currentDetail.coverUrl, isDark = appIsDark)
    val solidBackgroundColor = if (useColorBackground) dominantColor.copy(alpha = 1f) else AppTheme.colors.background
    // 背景相对亮度阈值（低于 0.32 判定为深色背景，前景色切换为浅色）
    val isDark = solidBackgroundColor.luminance() < 0.32f
    val heroMaskColor = solidBackgroundColor

    val handleShuffle: () -> Unit = {
        if (onShufflePlay != null) {
            onShufflePlay()
        } else {
            val shuffled = detail.tracks.shuffled()
            if (shuffled.isNotEmpty()) {
                onPlayTrack(shuffled.first())
            }
        }
    }

    val settingsManager = remember(context) { PlayerSettingsManager.getInstance(context) }
    val isPredictiveBackEnabled by settingsManager.predictiveBackEnabled.collectAsStateWithLifecycle()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    val predictiveTranslationX = remember(detail.id) { Animatable(0f) }

    LaunchedEffect(detail.id) {
        predictiveTranslationX.snapTo(0f)
    }

    val deviceCorners = rememberDeviceCornerRadius()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenMaxWidth = maxWidth
        val screenMaxHeight = maxHeight
        // 宽屏双栏分屏布局断点（横屏/方屏大尺寸：宽 >= 660dp、高 >= 480dp 且宽 >= 高，与 showDetailAlongside 一致）
        // 平板竖屏统一走 CompactPlaylistDetailScreen 居中限宽单栏布局
        val split = !embedded && screenMaxWidth >= 660.dp && screenMaxHeight >= 480.dp && screenMaxWidth >= screenMaxHeight
        val expandedDark = isDark
        val paneDark = isDark
        val isCardMode = !embedded && !split
        val fullWidthPx = with(density) { screenMaxWidth.toPx() }
        // 预测性返回位移判定阈值（px）
        val isPredictiveGestureActive = predictiveTranslationX.value > 0.5f

        // 编辑模式下返回键优先退出多选排序；卡片模式接入预测性返回右滑手势
        if (isEditMode) {
            BackHandler(enabled = true) {
                handleExitEditMode()
            }
        } else if (isCardMode && isPredictiveBackEnabled) {
            PredictiveBackHandler(enabled = true) { progressFlow ->
                try {
                    progressFlow.collect { backEvent ->
                        val targetTranslationX = com.example.seteasecloudmusic.core.ui.adaptive.PredictiveBackMotion.calculateTranslationX(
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
                                dampingRatio = 0.86f, // 取消返回手势回弹阻尼比（越小回弹越明显）
                                stiffness = 400f // 取消返回手势弹簧刚度
                            )
                        )
                    }
                }
            }
        } else {
            BackHandler(onBack = onClose)
        }

        val cornerShape = remember(deviceCorners, isCardMode, isPredictiveGestureActive) {
            if (isCardMode && isPredictiveGestureActive) {
                if (deviceCorners.hasRoundedCorners) {
                    deviceCorners.toShape()
                } else {
                    RoundedCornerShape(24.dp) // 无硬件圆角设备在拖动返回时的临时卡片圆角
                }
            } else {
                RectangleShape
            }
        }

        // 不透明纯色页面底座；仅在预测性返回手势拖动期间挂载圆角裁剪与投影，避免滑入阶段触发全屏离屏阴影开销
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (split) "expanded_playlist_surface" else "playlist_detail_surface")
                .graphicsLayer {
                    translationX = predictiveTranslationX.value
                }
                .then(
                    if (isCardMode && isPredictiveGestureActive) {
                        Modifier
                            .shadow(
                                elevation = 24.dp,
                                shape = cornerShape,
                                clip = false
                            )
                            .clip(cornerShape)
                    } else {
                        Modifier
                    }
                ),
            shape = cornerShape,
            color = solidBackgroundColor
        ) {
            if (embedded || split) {
                val statusBarHeight = safeTopBarPadding()
                val songsTopInset = if (split) statusBarHeight else 0.dp
                val isSplitFullCover = split && currentStyle == PlaylistDetailStyle.FULL_COVER
                val solidBackgroundColorState = rememberUpdatedState(solidBackgroundColor)
                val songsTopBackdrop = rememberLayerBackdrop {
                    drawRect(solidBackgroundColorState.value)
                    drawContent()
                }
                val splitFullCoverBackdrop = rememberLayerBackdrop {
                    drawRect(solidBackgroundColorState.value)
                    drawContent()
                }
                val songsTopBlurAlpha by remember(listState, density) {
                    val fadeDistancePx = with(density) { 40.dp.toPx().coerceAtLeast(1f) } // 分栏曲目列表顶部模糊渐显滚动距离
                    derivedStateOf {
                        if (listState.firstVisibleItemIndex > 0) 1f
                        else (listState.firstVisibleItemScrollOffset / fadeDistancePx).coerceIn(0f, 1f)
                    }
                }
                val songs: @Composable () -> Unit = {
                    val splitBottomInsetPx = with(density) { (64.dp + bottom).toPx() } // 拖拽排序底部安全留白（避让底部悬浮编辑栏）
                    val dragReorderState = rememberPlaylistDragReorderState(
                        lazyListState = listState,
                        tracks = currentDetail.tracks,
                        topViewportInsetPx = 0f,
                        bottomViewportInsetPx = splitBottomInsetPx,
                        onTracksReordered = handleTracksReordered
                    )

                    Box(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize()) {
                            AnimatedVisibility(
                                visible = isEditMode,
                                enter = expandVertically(tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(200)),
                                exit = shrinkVertically(tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(160))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = songsTopInset)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val allSelected = currentDetail.tracks.isNotEmpty() && selectedTrackIds.size == currentDetail.tracks.size
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(onClick = handleSelectAll)
                                                .padding(vertical = 6.dp, horizontal = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            SelectionCheckbox(isSelected = allSelected, isDark = paneDark)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "全选",
                                                fontSize = 15.sp,
                                                color = if (paneDark) Color.White else PlaylistTextPrimary
                                            )
                                        }

                                        Text(
                                            text = "完成",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = PlaylistDetailAccentColor,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(onClick = handleExitEditMode)
                                                .padding(vertical = 6.dp, horizontal = 8.dp)
                                        )
                                    }
                                    HorizontalDivider(
                                        color = if (paneDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                                        thickness = 0.5.dp
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                LazyColumn(
                                    Modifier
                                        .fillMaxSize()
                                        .then(if (!isSplitFullCover) Modifier.layerBackdrop(songsTopBackdrop) else Modifier)
                                        .playlistReorderGesture(state = dragReorderState, enabled = isEditMode && canReorder),
                                    state = listState,
                                    contentPadding = PaddingValues(
                                        top = if (isEditMode) 12.dp else songsTopInset + 12.dp,
                                        bottom = 64.dp + bottom + 16.dp
                                    )
                                ) {
                                item(key = "detail_title") {
                                    if (embedded) {
                                        MusicPaneHeader(currentDetail.displayTitle,
                                            "${currentDetail.trackCount.coerceAtLeast(currentDetail.tracks.size)} 首歌曲", onClose,
                                            onMore = { showMoreSheet = true })
                                    } else {
                                        Text("${currentDetail.trackCount.coerceAtLeast(currentDetail.tracks.size)} 首歌曲",
                                            color = if (expandedDark) Color.White.copy(alpha = 0.65f) else Color.Black.copy(alpha = 0.56f),
                                            fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                                    }
                                }
                                if (embedded) {
                                    item(key = "playlist_hero") {
                                        Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                                            RenderPlaylistHero(
                                                style = currentStyle,
                                                detail = currentDetail,
                                                dominantDarkColor = heroMaskColor,
                                                onPlayAll = onPlayAll,
                                                isDark = isDark
                                            )
                                        }
                                    }
                                }
                                if (isLoading && currentDetail.tracks.isEmpty()) {
                                    item {
                                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                            AppLoadingIndicator(color = if (paneDark) Color.White else PlaylistDetailAccentColor)
                                        }
                                    }
                                }
                                itemsIndexed(currentDetail.tracks, key = { _, track -> track.id }) { index, track ->
                                    val isSelected = track.id in selectedTrackIds
                                    val isActivelyDragging = dragReorderState.isDragging(track.id)
                                    val isElevated = dragReorderState.isElevated(track.id)
                                    val highlightAlpha by animateFloatAsState(
                                        targetValue = if (isActivelyDragging) 0.10f else 0f, // 拖拽激活条目背景高亮透明度
                                        animationSpec = tween(160), // 拖拽高亮淡入淡出时长（ms）
                                        label = "splitDragBg"
                                    )

                                    Column(
                                        modifier = Modifier
                                            .zIndex(if (isElevated) 10f else 0f)
                                            .graphicsLayer {
                                                translationY = dragReorderState.translationYFor(track.id)
                                            }
                                            .animateItem(
                                                placementSpec = if (isActivelyDragging) null else spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy, // 重排位移动画无回弹阻尼
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp)
                                                .background(
                                                    color = if (paneDark) Color.White.copy(alpha = highlightAlpha) else Color.Black.copy(alpha = highlightAlpha * 0.5f),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                        ) {
                                            PlaylistDetailTrackRow(
                                                index = index + 1,
                                                track = track,
                                                isDark = paneDark,
                                                isEditMode = isEditMode,
                                                isSelected = isSelected,
                                                canReorder = canReorder,
                                                showTrackCover = !isAlbum,
                                                onClick = { onPlayTrack(track) },
                                                onLongClick = { handleEnterEditMode(track) },
                                                onToggleSelect = { handleToggleSelect(track.id) },
                                                onMoreClick = { selectedTrackForAction = track }
                                            )
                                        }
                                        if (!isElevated) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(
                                                    start = if (isAlbum) 50.dp else 104.dp,
                                                    end = 20.dp
                                                ),
                                                thickness = 0.5.dp,
                                                color = if (paneDark) Color(0x14FFFFFF) else Color.Black.copy(alpha = 0.08f)
                                            )
                                        }
                                    }
                                }
                            }
                            if (split && !isEditMode && !isSplitFullCover) {
                                ProgressiveTopBlur(
                                    backdrop = songsTopBackdrop,
                                    totalHeight = songsTopInset + 32.dp,
                                    statusBarHeight = songsTopInset,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    alphaProvider = { songsTopBlurAlpha },
                                    // 分屏右栏顶部渐进模糊三层半径（dp）
                                    deepBlurRadius = 20.dp,
                                    mediumBlurRadius = 10.dp,
                                    shallowBlurRadius = 4.dp
                                )
                            }
                            }
                        }

                        AnimatedVisibility(
                            visible = isEditMode,
                            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
                            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
                            modifier = Modifier.align(Alignment.BottomCenter).zIndex(5f)
                        ) {
                            PlaylistEditBottomBar(
                                selectedCount = selectedTrackIds.size,
                                isDark = paneDark,
                                backgroundColor = solidBackgroundColor,
                                onPlayNext = handlePlayNextSelected,
                                onAddToPlaylist = handleAddToPlaylistSelected,
                                onDownload = handleDownloadSelected,
                                onDelete = handleDeleteSelected,
                                canDelete = canDelete
                            )
                        }
                    }
                }
                if (split && isSplitFullCover) {
                    val splitPrimaryFraction = 0.44f // 双栏分屏主栏（封面区）宽度占比
                    val splitPaneGap = 24.dp
                    val primaryScrollState = rememberScrollState()
                    val primaryBlurAlpha by remember(primaryScrollState, density) {
                        val fadeDistancePx = with(density) { 40.dp.toPx().coerceAtLeast(1f) }
                        derivedStateOf {
                            (primaryScrollState.value / fadeDistancePx).coerceIn(0f, 1f)
                        }
                    }
                    val fullCoverMetrics = computeSplitFullCoverMetrics(
                        containerWidth = screenMaxWidth,
                        containerHeight = screenMaxHeight,
                        bottomInset = bottom,
                        primaryFraction = splitPrimaryFraction,
                        paneGap = splitPaneGap
                    )
                    val effectiveFullCoverUrl = remember(currentDetail.coverUrl, currentDetail.tracks) {
                        currentDetail.coverUrl?.takeIf { it.isNotBlank() }
                            ?: currentDetail.tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
                    }
                    val leftPaneWidth = ((screenMaxWidth - splitPaneGap) * splitPrimaryFraction).coerceAtLeast(240.dp)
                    val rightPaneWidth = (screenMaxWidth - leftPaneWidth - splitPaneGap).coerceAtLeast(0.dp)

                    Box(Modifier.fillMaxSize()) {
                        // 底层整页画布（左上角完整原图 + 向右/向下柔和色彩外延，跨分栏无缝漫延到曲目列表背后）
                        Box(
                            Modifier
                                .fillMaxSize()
                                .layerBackdrop(splitFullCoverBackdrop)
                        ) {
                            EdgeExtendedArtwork(
                                coverUrl = effectiveFullCoverUrl,
                                metrics = fullCoverMetrics,
                                backgroundColor = heroMaskColor,
                                isDark = expandedDark,
                                topProtectionInset = statusBarHeight,
                                contentDescription = currentDetail.name,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        translationY = -primaryScrollState.value.toFloat()
                                    }
                            )

                            AdaptiveTwoPane(
                                Modifier
                                    .fillMaxSize()
                                    .horizontalCutoutSafePadding()
                                    .testTag("expanded_playlist_panes"),
                                primaryFraction = splitPrimaryFraction,
                                gap = splitPaneGap,
                                primary = {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .verticalScroll(primaryScrollState)
                                            .padding(bottom = bottom + 16.dp),
                                        horizontalAlignment = Alignment.Start
                                    ) {
                                        Spacer(Modifier.height(fullCoverMetrics.artworkSize + 14.dp))
                                        Box(
                                            Modifier
                                                .width(fullCoverMetrics.artworkSize)
                                                .padding(horizontal = 16.dp)
                                                .testTag("playlist_hero")
                                                .semantics { stateDescription = currentStyle.title }
                                        ) {
                                            PlaylistHeroTitleAndPlayButton(
                                                detail = currentDetail,
                                                totalCount = currentDetail.trackCount.coerceAtLeast(currentDetail.tracks.size),
                                                isDark = expandedDark && heroMaskColor.luminance() < 0.7f,
                                                onPlayAll = onPlayAll,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                },
                                secondary = songs
                            )
                        }

                        // 左栏顶栏渐进模糊与悬浮玻璃返回/更多按钮（直接折射背后真实原图）
                        Box(
                            Modifier
                                .width(leftPaneWidth)
                                .horizontalCutoutSafePadding()
                                .align(Alignment.TopStart)
                        ) {
                            ProgressiveTopBlur(
                                backdrop = splitFullCoverBackdrop,
                                totalHeight = statusBarHeight + 82.dp,
                                statusBarHeight = statusBarHeight,
                                modifier = Modifier.align(Alignment.TopCenter),
                                alphaProvider = { primaryBlurAlpha },
                                deepBlurRadius = 22.dp,
                                mediumBlurRadius = 11.dp,
                                shallowBlurRadius = 4.dp
                            )
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = statusBarHeight)
                                    .align(Alignment.TopCenter)
                            ) {
                                ExpandedPlaylistToolbar(expandedDark, splitFullCoverBackdrop, onClose) { showMoreSheet = true }
                            }
                        }

                        // 右栏顶栏渐进模糊（未进入编辑态时对漫延背景与滚动歌曲列表统一模糊）
                        if (!isEditMode && rightPaneWidth > 0.dp) {
                            Box(
                                Modifier
                                    .width(rightPaneWidth)
                                    .align(Alignment.TopEnd)
                            ) {
                                ProgressiveTopBlur(
                                    backdrop = splitFullCoverBackdrop,
                                    totalHeight = songsTopInset + 32.dp,
                                    statusBarHeight = songsTopInset,
                                    modifier = Modifier.align(Alignment.TopCenter),
                                    alphaProvider = { songsTopBlurAlpha },
                                    deepBlurRadius = 20.dp,
                                    mediumBlurRadius = 10.dp,
                                    shallowBlurRadius = 4.dp
                                )
                            }
                        }
                    }
                } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .horizontalCutoutSafePadding()
                        .then(if (embedded) Modifier.statusBarsPadding() else Modifier)
                ) {
                    if (split) {
                        val splitPrimaryFraction = 0.44f // 双栏分屏主栏（封面区）宽度占比
                        val splitPaneGap = 24.dp
                        val leftPaneWidth = ((screenMaxWidth - splitPaneGap) * splitPrimaryFraction).coerceAtLeast(240.dp)
                        val leftInnerWidth = (leftPaneWidth - 40.dp).coerceIn(220.dp, 560.dp)
                        val maxSplitHeroHeight = (screenMaxHeight - statusBarHeight - 68.dp - bottom - 150.dp).coerceAtLeast(320.dp)
                        val splitHeroBoxMaxWidth = if (currentStyle == PlaylistDetailStyle.POSTER_WALL) {
                            minOf(560.dp, maxSplitHeroHeight)
                        } else {
                            560.dp
                        }
                        val splitDynamicArtworkHeight = minOf(leftInnerWidth, maxSplitHeroHeight)

                        AdaptiveTwoPane(
                            Modifier.fillMaxSize().testTag("expanded_playlist_panes"),
                            primaryFraction = splitPrimaryFraction,
                            gap = splitPaneGap,
                            primary = {
                                val primaryScrollState = rememberScrollState()
                                val primaryBgState = rememberUpdatedState(solidBackgroundColor)
                                val primaryTopBackdrop = rememberLayerBackdrop {
                                    drawRect(primaryBgState.value)
                                    drawContent()
                                }
                                val primaryBlurAlpha by remember(primaryScrollState, density) {
                                    val fadeDistancePx = with(density) { 40.dp.toPx().coerceAtLeast(1f) } // 分屏左栏顶部模糊渐显滚动距离
                                    derivedStateOf {
                                        (primaryScrollState.value / fadeDistancePx).coerceIn(0f, 1f)
                                    }
                                }
                                Box(Modifier.fillMaxSize()) {
                                    Column(
                                        Modifier
                                            .fillMaxSize()
                                            .layerBackdrop(primaryTopBackdrop)
                                            .verticalScroll(primaryScrollState)
                                            .padding(
                                                start = 20.dp,
                                                end = 20.dp,
                                                top = statusBarHeight + 68.dp,
                                                bottom = bottom + 16.dp
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(Modifier.widthIn(max = splitHeroBoxMaxWidth).fillMaxWidth()) { // 分屏左栏封面区最大宽度上限
                                            RenderPlaylistHero(
                                                style = currentStyle,
                                                detail = currentDetail,
                                                dominantDarkColor = heroMaskColor,
                                                onPlayAll = onPlayAll,
                                                isDark = expandedDark,
                                                expanded = true,
                                                artworkHeight = if (currentStyle == PlaylistDetailStyle.DYNAMIC_POSTER_WALL) {
                                                    splitDynamicArtworkHeight
                                                } else {
                                                    null
                                                }
                                            )
                                        }
                                    }
                                    ProgressiveTopBlur(
                                        backdrop = primaryTopBackdrop,
                                        totalHeight = statusBarHeight + 82.dp,
                                        statusBarHeight = statusBarHeight,
                                        modifier = Modifier.align(Alignment.TopCenter),
                                        alphaProvider = { primaryBlurAlpha },
                                        // 分屏左栏顶部渐进模糊三层半径（dp）
                                        deepBlurRadius = 22.dp,
                                        mediumBlurRadius = 11.dp,
                                        shallowBlurRadius = 4.dp
                                    )
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(top = statusBarHeight)
                                            .align(Alignment.TopCenter)
                                    ) {
                                        ExpandedPlaylistToolbar(expandedDark, primaryTopBackdrop, onClose) { showMoreSheet = true }
                                    }
                                }
                            },
                            secondary = songs
                        )
                    } else {
                        songs()
                    }
                }
                }
            } else {
                CompactPlaylistDetailScreen(
                    detail = currentDetail,
                    currentStyle = currentStyle,
                    dominantDarkColor = heroMaskColor,
                    pageBaseColor = solidBackgroundColor,
                    isDark = isDark,
                    backdrop = backdrop,
                    onClose = onClose,
                    onPlayTrack = onPlayTrack,
                    onPlayAll = onPlayAll,
                    onShufflePlay = handleShuffle,
                    onOpenMoreMenu = { showMoreSheet = true },
                    onTrackMoreClick = { selectedTrackForAction = it },
                    isEditMode = isEditMode,
                    canReorder = canReorder,
                    isAlbum = isAlbum,
                    selectedTrackIds = selectedTrackIds,
                    onToggleSelect = handleToggleSelect,
                    onSelectAll = handleSelectAll,
                    onExitEditMode = handleExitEditMode,
                    onEnterEditMode = handleEnterEditMode,
                    onTracksReordered = handleTracksReordered,
                    onPlayNextSelected = handlePlayNextSelected,
                    onAddToPlaylistSelected = handleAddToPlaylistSelected,
                    onDownloadSelected = handleDownloadSelected,
                    onDeleteSelected = handleDeleteSelected,
                    isLoading = isLoading,
                    lazyListState = listState,
                    isTransitioning = isTransitioning
                )
            }

            // 歌曲更多操作二级菜单底栏（竖置三点点击后弹出的抽屉）
            selectedTrackForAction?.let { track ->
                TrackActionSheet(
                    track = track,
                    currentPlaylistId = currentDetail.id,
                    onDismiss = { selectedTrackForAction = null },
                    onToggleLiked = { t, willBeLiked ->
                        onTrackLikedChanged?.invoke(t, willBeLiked)
                    },
                    onTrackAddedToPlaylist = { playlistId, t ->
                        onTrackAddedToPlaylist?.invoke(playlistId, t)
                    }
                )
            }

            // 批量收藏到歌单底栏弹窗
            if (showBatchAddToPlaylistSheet) {
                val selectedTracks = remember(localTracks, selectedTrackIds) {
                    localTracks.filter { it.id in selectedTrackIds }
                }
                AddToPlaylistBatchSheet(
                    tracks = selectedTracks,
                    currentPlaylistId = currentDetail.id,
                    onDismiss = { showBatchAddToPlaylistSheet = false },
                    onTracksAdded = { targetPlaylistId, addedTracks ->
                        onTracksAddedToPlaylist?.invoke(targetPlaylistId, addedTracks)
                        showBatchAddToPlaylistSheet = false
                        isEditMode = false
                        selectedTrackIds = emptySet()
                    }
                )
            }

            // 删除确认对话框
            if (showDeleteConfirmDialog) {
                val deleteMessage = if (currentDetail.id == LOCAL_PLAYLIST_ID) {
                    "确定要从本地音乐列表中移除选中的 ${selectedTrackIds.size} 首歌曲吗？"
                } else if (isLikedPlaylist) {
                    "确定要从我喜欢的音乐中移除选中的 ${selectedTrackIds.size} 首歌曲吗？"
                } else {
                    "确定要从歌单「${currentDetail.name}」中删除选中的 ${selectedTrackIds.size} 首歌曲吗？"
                }

                AdaptiveAlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = false },
                    title = "删除歌曲",
                    text = deleteMessage,
                    confirmText = "删除",
                    confirmColor = PlaylistDetailAccentColor,
                    onConfirm = {
                        val count = selectedTrackIds.size
                        onDeleteTracks?.invoke(selectedTrackIds)
                        localTracks = localTracks.filterNot { it.id in selectedTrackIds }
                        selectedTrackIds = emptySet()
                        isEditMode = false
                        showDeleteConfirmDialog = false
                        Toast.makeText(context, "已删除 $count 首歌曲", Toast.LENGTH_SHORT).show()
                    },
                    dismissText = "取消",
                    onDismiss = { showDeleteConfirmDialog = false }
                )
            }

            // 更多操作与歌单壁纸二级菜单底栏
            if (showMoreSheet) {
                PlaylistMoreActionSheet(
                    currentStyle = currentStyle,
                    useColorBackground = useColorBackground,
                    onToggleColorBackground = handleToggleColorBackground,
                    onSelectStyle = handleStyleChange,
                    onDismiss = { showMoreSheet = false },
                    onEnterEditMode = {
                        isEditMode = true
                        if (selectedTrackIds.isEmpty() && localTracks.isNotEmpty()) {
                            selectedTrackIds = setOf(localTracks.first().id)
                        }
                    }
                )
            }
        }
    }
}

/** 侧栏与详情共用取色背景；偏好变化只在实际切换时通知导航层。 */
@Composable
internal fun rememberPlaylistColorBackgroundEnabled(playlistId: Long? = null): Boolean {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    val prefKey = remember(playlistId) { playlistColorBackgroundPrefKey(playlistId) }
    var enabled by remember(prefs, prefKey) { mutableStateOf(prefs.getBoolean(prefKey, true)) }
    DisposableEffect(prefs, prefKey) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == prefKey) enabled = prefs.getBoolean(prefKey, true)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return enabled
}

@Composable
private fun ExpandedPlaylistToolbar(
    isDark: Boolean,
    backdrop: Backdrop? = null,
    onClose: () -> Unit,
    onMore: () -> Unit
) {
    val sideControls = LocalAdaptiveWindow.current.useNavigationRail && !LocalAdaptiveWindow.current.sideControlsAtStart
    val tint = if (isDark) Color.White else PlaylistTextPrimary
    val button: @Composable (Boolean, () -> Unit) -> Unit = { back, action ->
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            LiquidGlassCircleButton(
                onClick = action,
                backdrop = backdrop,
                size = 38.dp,
                isDarkSurface = isDark,
                contentDescription = if (back) "返回" else "更多操作"
            ) {
                if (back) {
                    Icon(MiuixIcons.Back, null, Modifier.size(20.dp), tint = tint)
                } else {
                    AppleMusicMoreIcon(tint = tint, size = 20.dp)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!sideControls) button(true, onClose)
        Spacer(Modifier.weight(1f))
        button(false, onMore)
        if (sideControls) { Spacer(Modifier.width(8.dp)); button(true, onClose) }
    }
}
