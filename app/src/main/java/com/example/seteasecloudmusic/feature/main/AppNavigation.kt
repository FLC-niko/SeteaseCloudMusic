package com.example.seteasecloudmusic.feature.main

import com.example.seteasecloudmusic.core.player.PlayerEntryPoints
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.seteasecloudmusic.feature.main.navigation.horizontalChromeFrame
import com.example.seteasecloudmusic.feature.main.navigation.horizontalMiniPlayerFrame
import com.example.seteasecloudmusic.core.ui.navigation.LocalNavigationScrollState
import com.example.seteasecloudmusic.core.ui.navigation.NavigationScrollState
import com.example.seteasecloudmusic.core.ui.navigation.rememberNavigationScrollState
import com.example.seteasecloudmusic.feature.main.navigation.rememberMiniPlayerChromeMotion
import com.example.seteasecloudmusic.core.ui.navigation.toNavigationViewport
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.key
import android.widget.Toast
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.components.UserAvatarButton
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.feature.auth.presentation.AuthViewModel
import com.example.seteasecloudmusic.feature.artist.presentation.ArtistDetailRoute
import com.example.seteasecloudmusic.feature.home.presentation.HomeRoute
import com.example.seteasecloudmusic.feature.home.presentation.HomeViewModel
import com.example.seteasecloudmusic.feature.mine.presentation.LocalTrackNavigation
import com.example.seteasecloudmusic.feature.mine.presentation.MineRoute
import com.example.seteasecloudmusic.feature.mine.presentation.MineViewModel
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailScreen
import com.example.seteasecloudmusic.feature.mine.presentation.PlaylistDetailStyle
import com.example.seteasecloudmusic.feature.mine.presentation.TrackActionNavigator
import com.example.seteasecloudmusic.feature.radio.presentation.RadioRoute
import com.example.seteasecloudmusic.feature.radio.presentation.RadioViewModel
import com.example.seteasecloudmusic.feature.search.presentation.SearchRoute
import com.example.seteasecloudmusic.feature.search.presentation.SearchViewModel
import com.example.seteasecloudmusic.feature.player.presentation.PlayerViewModel
import com.example.seteasecloudmusic.core.ui.components.Ios26NetworkOfflineDialog
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import com.example.seteasecloudmusic.core.ui.components.LocalPageVisible
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassPanel
import com.example.seteasecloudmusic.core.ui.components.GlassDefaults
import com.example.seteasecloudmusic.core.ui.components.GlassSliderDefaults
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassActiveDroplet
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassActiveTabsRecorder
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassDualColorTabs
import com.example.seteasecloudmusic.core.ui.components.interactiveGlassHighlight
import com.example.seteasecloudmusic.core.ui.components.liquidGlass
import com.example.seteasecloudmusic.core.ui.components.liquidSegmentDrag
import com.example.seteasecloudmusic.core.ui.components.rememberLiquidSegmentState
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.shapes.RoundedRectangle
import androidx.compose.animation.core.Spring
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.res.painterResource
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.feature.player.presentation.LocalPlayerArtwork
import com.example.seteasecloudmusic.feature.player.presentation.PlaylistQueueSheet
import com.example.seteasecloudmusic.feature.player.presentation.isUsable
import com.example.seteasecloudmusic.feature.player.presentation.playerBackgroundAlpha
import com.example.seteasecloudmusic.feature.player.presentation.normalizeHighResCoverUrl
import com.example.seteasecloudmusic.feature.player.presentation.rememberHighResArtworkRequest
import androidx.compose.ui.graphics.FilterQuality
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.example.seteasecloudmusic.feature.main.components.AccountFullScreenOverlay
import com.example.seteasecloudmusic.feature.main.components.BottomBarTabsLayer
import com.example.seteasecloudmusic.feature.main.components.LeftBarLiquidGlassContainer
import com.example.seteasecloudmusic.feature.main.components.MiniPlayerBoundsHolder
import com.example.seteasecloudmusic.feature.main.components.NowPlayingTransitionLayer
import com.example.seteasecloudmusic.feature.main.components.SearchButtonLiquidGlassContainer
import com.example.seteasecloudmusic.feature.main.components.SearchMiniPlayerBar
import com.example.seteasecloudmusic.feature.main.components.SearchPageTopHeader
import com.example.seteasecloudmusic.feature.main.components.SearchQueryInputContent

/**
 * 应用主导航外壳模块：组织一级页面容器、悬浮底栏/侧栏、迷你播放条及全屏播放页与账号抽屉覆盖层。
 */

/**
 * 底部导航栏的数据模型
 *
 * @property title 导航项显示的文字标题
 * @property iconRes 导航项未选中时显示的图标资源（空心）
 * @property selectedIconRes 导航项选中高亮时显示的图标资源（填充实心）
 */
data class BottomNavItem(
    val title: String,
    val iconRes: Int,
    val selectedIconRes: Int
)

/**
 * 左侧主导航条承载的三个一级入口。
 * 保持在文件级常量以稳定对象引用，便于 Compose 跳过依赖它的子组件。
 */
private val MainNavItems = listOf(
    BottomNavItem("首页", R.drawable.ic_nav_home, R.drawable.ic_nav_home_filled),
    BottomNavItem("电台", R.drawable.ic_nav_radio, R.drawable.ic_nav_radio_filled),
    BottomNavItem("我的", R.drawable.ic_nav_mine, R.drawable.ic_nav_mine_filled)
)

/** 左侧主导航条只承载 0~2，3 是右侧搜索按钮对应的页面。 */
private const val SEARCH_PAGE_INDEX = 3

internal fun lerpDp(start: Dp, stop: Dp, fraction: Float): Dp = start + (stop - start) * fraction
internal fun lerpColor(start: Color, stop: Color, fraction: Float): Color = androidx.compose.ui.graphics.lerp(start, stop, fraction)


/**
 * 应用的主导航根组件：串联自适应侧栏/悬浮底栏、页面内容舞台、迷你播放条、全屏播放页过渡层、账号抽屉及断网弹窗。
 */
@Composable
fun AppNavigation(
    avatarUrl: String? = null,
    displayName: String? = null,
    onAvatarClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val window = LocalAdaptiveWindow.current
    val useRail = window.useNavigationRail
    val railPadding = if (useRail) window.sideControlWidth else 0.dp
    val railStartPadding = if (window.sideControlsAtStart) railPadding else 0.dp
    val railEndPadding = if (window.sideControlsAtStart) 0.dp else railPadding
    val navigationState: AppNavigationState = viewModel()
    val homeViewModel: HomeViewModel = hiltViewModel()
    val radioViewModel: RadioViewModel = hiltViewModel()
    val mineViewModel: MineViewModel = hiltViewModel()
    val searchViewModel: SearchViewModel = hiltViewModel()
    val playerViewModel: PlayerViewModel = hiltViewModel()
    val authViewModel: AuthViewModel = hiltViewModel()
    val mainViewModel: MainViewModel = hiltViewModel()

    // 注意：这里刻意不订阅 searchViewModel.uiState 与 playerViewModel.playbackState。
    // 二者都是高频变化的流（输入每个字符 / 播放位置每 500ms），一旦在外壳作用域读取，
    // 整个导航外壳（含玻璃 Backdrop、导航项、正在播放、账号抽屉等覆盖层）都会被重组。
    // 真正的消费者在各自的子组件内部订阅：SearchQueryField / SearchMiniPlayerBar。
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val showOfflineDialog by mainViewModel.showOfflineDialog.collectAsStateWithLifecycle()
    val isRetrying by mainViewModel.isRetrying.collectAsStateWithLifecycle()
    val dialogTitle by mainViewModel.dialogTitle.collectAsStateWithLifecycle()
    val dialogDescription by mainViewModel.dialogDescription.collectAsStateWithLifecycle()

    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var showPlaylistQueueSheet by rememberSaveable { mutableStateOf(false) }
    val miniPlayerBoundsRef = remember { MiniPlayerBoundsHolder() }
    var nowPlayingBoundsRevision by remember { mutableIntStateOf(0) }
    var frozenOpeningContainerBounds by remember { mutableStateOf<Rect?>(null) }
    var frozenOpeningArtworkBounds by remember { mutableStateOf<Rect?>(null) }
    var nowPlayingHostBounds by remember { mutableStateOf<Rect?>(null) }
    var nowPlayingArtworkBounds by remember { mutableStateOf<Rect?>(null) }
    var nowPlayingArtworkCorner by remember { mutableStateOf(14.dp) }
    var nowPlayingArtworkShadow by remember { mutableStateOf(26.dp) }
    var nowPlayingArtworkTrackTop by remember { mutableStateOf(false) }
    var nowPlayingArtworkUrl by remember { mutableStateOf<String?>(null) }
    val nowPlayingProgress = remember { Animatable(if (showNowPlaying) 1f else 0f) }
    val nowPlayingScope = rememberCoroutineScope()
    var nowPlayingAnimJob by remember { mutableStateOf<Job?>(null) }
    val rootDensity = LocalDensity.current
    val rootContext = LocalContext.current

    // 仅在曲目封面 URL 变化时发射，避免每 500ms 播放进度更新触发导航外壳重组
    val activeArtworkUrlFlow = remember(playerViewModel) {
        playerViewModel.playbackState
            .map { state -> state.currentTrack?.coverUrl ?: state.currentTrack?.album?.coverUrl }
            .distinctUntilChanged()
    }
    val activeArtworkUrl by activeArtworkUrlFlow.collectAsStateWithLifecycle(initialValue = null)

    // 起播或网络超时进入 ERROR 状态时弹出提示，避免界面静默停在暂停图标
    val playbackErrorFlow = remember(playerViewModel) {
        playerViewModel.playbackState
            .map { state -> (state.status == PlayerStatus.ERROR) to state.errorMessage }
            .distinctUntilChanged()
    }
    val playbackError by playbackErrorFlow.collectAsStateWithLifecycle(initialValue = false to null)
    LaunchedEffect(playbackError) {
        val (isError, message) = playbackError
        if (isError && !message.isNullOrBlank()) {
            Toast.makeText(rootContext, message, Toast.LENGTH_SHORT).show()
        }
    }
    val hasSearchPlaylistDetailFlow = remember(searchViewModel) {
        searchViewModel.uiState
            .map { it.activePlaylistDetail != null }
            .distinctUntilChanged()
    }
    val hasSearchPlaylistDetail by hasSearchPlaylistDetailFlow.collectAsStateWithLifecycle(initialValue = false)
    val effectiveArtworkUrl = activeArtworkUrl ?: nowPlayingArtworkUrl
    // 仅在全屏播放页打开时加载高分辨率封面，避免与冷启动列表大图争抢解码与带宽；未打开时迷你播放条使用 128px 缩略图
    val highResArtworkRequest = rememberHighResArtworkRequest(
        effectiveArtworkUrl.takeIf { showNowPlaying }
    )
    val sharedArtworkPainter = if (highResArtworkRequest != null) {
        rememberAsyncImagePainter(
            model = highResArtworkRequest,
            filterQuality = FilterQuality.High
        )
    } else null
    val sharedArtworkPair = remember(effectiveArtworkUrl, sharedArtworkPainter) {
        val normalized = normalizeHighResCoverUrl(effectiveArtworkUrl)
        if (!normalized.isNullOrBlank() && sharedArtworkPainter != null) {
            normalized to sharedArtworkPainter
        } else null
    }

    var showAccountSheet by rememberSaveable { mutableStateOf(false) }
    var mountAccountOverlay by remember { mutableStateOf(showAccountSheet) }
    var selectedArtist by navigationState::selectedArtist
    val albumOverlayState by mainViewModel.albumOverlayState.collectAsStateWithLifecycle()
    val currentShowNowPlaying by rememberUpdatedState(showNowPlaying)
    var artistRequestSeq by remember { mutableLongStateOf(0L) }

    fun openPlayer(artworkUrl: String?) {
        playerViewModel.ensureServiceConnected()
        nowPlayingAnimJob?.cancel()
        if (!artworkUrl.isNullOrBlank()) {
            nowPlayingArtworkUrl = artworkUrl
        }
        frozenOpeningContainerBounds = miniPlayerBoundsRef.container
        frozenOpeningArtworkBounds = miniPlayerBoundsRef.artwork
        val wasOpen = showNowPlaying
        showNowPlaying = true
        nowPlayingAnimJob = nowPlayingScope.launch {
            if (!wasOpen) {
                nowPlayingProgress.snapTo(0f)
                // 等待全屏播放页完成首帧布局以获取精确目标封面 Rect
                withFrameNanos { }
            }
            nowPlayingProgress.animateTo(
                targetValue = 1f,
                // 播放页展开弹簧：无回弹阻尼、刚度 310f（越大展开越快）
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 310f,
                    visibilityThreshold = 0.0005f
                )
            )
            frozenOpeningContainerBounds = null
            frozenOpeningArtworkBounds = null
        }
    }

    fun closePlayer(initialVelocity: Float = 0f) {
        nowPlayingAnimJob?.cancel()
        frozenOpeningContainerBounds = null
        frozenOpeningArtworkBounds = null
        nowPlayingAnimJob = nowPlayingScope.launch {
            nowPlayingProgress.animateTo(
                targetValue = 0f,
                initialVelocity = initialVelocity,
                // 播放页收起弹簧：无回弹阻尼、刚度 320f
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 320f,
                    visibilityThreshold = 0.001f
                )
            )
            showNowPlaying = false
            nowPlayingArtworkBounds = null
        }
    }

    LaunchedEffect(window.width, window.height, window.separatingFold) {
        miniPlayerBoundsRef.container = null
        miniPlayerBoundsRef.artwork = null
        frozenOpeningContainerBounds = null
        frozenOpeningArtworkBounds = null
        nowPlayingArtworkBounds = null
    }

    LaunchedEffect(authViewModel.dismissSheet) {
        authViewModel.dismissSheet.collect {
            showAccountSheet = false
        }
    }

    LaunchedEffect(showAccountSheet) {
        if (showAccountSheet) {
            mountAccountOverlay = true
        }
    }

    // 背景底色会参与毛玻璃采样，决定整个导航栏的基础明度。
    val isDark = AppTheme.isDark
    val colors = AppTheme.colors
    val backgroundColorState = rememberUpdatedState(colors.background)

    // 右侧独立搜索按钮使用单独的动画状态，避免和主导航条互相影响。
    val searchAnimationScope = rememberCoroutineScope()
    val searchProgressAnimation = remember { Animatable(0f) }

    // 搜索展开后的关闭按钮按下动画状态
    val closeAnimationScope = rememberCoroutineScope()
    val closeProgressAnimation = remember { Animatable(0f) }

    // 按钮按压反馈弹簧参数（阻尼比 0.8f，刚度 500f）
    val animationSpec = remember { spring<Float>(0.8f, 500f, 0.001f) }

    val backdrop = rememberLayerBackdrop {
        drawRect(backgroundColorState.value)
        drawContent()
    }
    val bottomTabsBackdrop = rememberLayerBackdrop()
    val combinedTabBackdrop = rememberCombinedBackdrop(backdrop, bottomTabsBackdrop)

    // 记录当前选中的导航项：
    // 0~2 对应左侧主导航条，3 对应右侧搜索按钮。
    val selectedIndexState = rememberSaveable { mutableIntStateOf(0) }
    var lastActiveTab by rememberSaveable { mutableIntStateOf(0) }

    // 底栏 3D 放大镜水滴分阶段挂载与着色器预热状态：
    // 首帧先跳过离屏录制与水滴着色器，待首屏稳定后在空闲窗口执行 2 帧隐形预热，避免首次按压才临时编译导致掉帧
    var mountBottomDroplet by remember { mutableStateOf(false) }
    var isWarmingUpDroplet by remember { mutableStateOf(false) }

    // 分阶段按顺序预热后台任务，彻底错开冷启动首帧的 CPU / GPU / 网络争抢
    LaunchedEffect(Unit) {
        // 等待首屏两帧完成绘制并稳定上屏
        withFrameNanos { }
        withFrameNanos { }
        delay(350L)

        // 阶段 1：挂载底栏 3D 水滴层并执行 2 帧隐形预热，提前编译折射与高光着色器
        mountBottomDroplet = true
        isWarmingUpDroplet = true
        withFrameNanos { }
        withFrameNanos { }
        isWarmingUpDroplet = false

        // 阶段 2：静默连接后台播放服务并补拉当前恢复曲目的歌词
        delay(250L)
        playerViewModel.ensureServiceConnected()

        // 阶段 3：后台同步“我的”页歌单、红心列表并启动本地音乐索引扫描
        delay(550L)
        mineViewModel.ensureBackgroundWarmup()

        // 阶段 4：后台预热搜索热榜
        delay(450L)
        searchViewModel.ensureHotSearchesLoaded()

        // 阶段 5：最后错峰预热“电台”9 大分区数据
        delay(650L)
        radioViewModel.ensureLoaded()
    }

    LaunchedEffect(selectedIndexState.intValue) {
        val currentIdx = selectedIndexState.intValue
        if (currentIdx != SEARCH_PAGE_INDEX) {
            lastActiveTab = currentIdx
        }
        // 用户在后台预热尚未轮到前主动切换页面时，立即按需触发对应页面初始化，零额外等待
        when (currentIdx) {
            1 -> radioViewModel.ensureLoaded()
            2 -> mineViewModel.ensureBackgroundWarmup()
            SEARCH_PAGE_INDEX -> searchViewModel.ensureHotSearchesLoaded()
        }
    }

    val leftSegmentState = rememberLiquidSegmentState(
        itemCount = MainNavItems.size,
        selectedIndex = lastActiveTab
    )

    val isSearchExpanded by remember {
        derivedStateOf { selectedIndexState.intValue == SEARCH_PAGE_INDEX }
    }
    var pendingSearchAutoFocus by remember { mutableStateOf(false) }

    LaunchedEffect(isSearchExpanded) {
        if (!isSearchExpanded) {
            pendingSearchAutoFocus = false
        }
    }

    val searchProgressState = animateFloatAsState(
        targetValue = if (isSearchExpanded) 1f else 0f,
        // 搜索按钮展开/收起形态过渡弹簧
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.8f),
        label = "searchProgress"
    )

    val showGlassSlider = !isSearchExpanded
    val sliderAlphaState = animateFloatAsState(
        targetValue = if (showGlassSlider) 1f else 0f,
        // 展开搜索时立即隐藏滑块，收起时弹簧渐显
        animationSpec = if (isSearchExpanded) snap() else spring(stiffness = 500f, dampingRatio = 0.8f),
        label = "sliderAlpha"
    )

    BackHandler(enabled = isSearchExpanded) {
        searchViewModel.onClearQuery()
        selectedIndexState.intValue = lastActiveTab
    }

    // 共享底栏与迷你条几何参数（统一按此比例计算圆角与槽位）
    val horizontalPadding = 20.dp // 底栏及迷你播放条左右外边距
    val navBarHeight = 54.dp // 底部导航胶囊与搜索圆形按钮统一高度
    val mainSearchGap = 12.dp // 正常态主导航条与右侧搜索按钮的间距
    val miniPlayerNavGap = 12.dp // 展开态迷你播放条与底部导航栏之间的垂直间距
    val searchButtonWidth = navBarHeight
    val statusBarTopPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val searchContentTopPadding = statusBarTopPadding + 86.dp // 顶部安全区与大标题预留偏移
    // 使用 RoundedRectangle 实现 G² 连续圆角，与底栏半高对齐
    val cornerRadius = navBarHeight / 2

    // 键盘（IME）弹出时底栏与迷你播放条的平滑上抬偏移
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)
    val navBarsBottomPx = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    // 键盘高度减去已经由 navigationBars inset 处理的底部距离
    val targetImeOffsetDp = with(LocalDensity.current) {
        (imeBottomPx - navBarsBottomPx).coerceAtLeast(0).toDp()
    }
    val animatedImeOffset by animateDpAsState(
        targetValue = targetImeOffsetDp,
        // IME 上抬弹簧参数（阻尼比 0.8f，刚度 500f）
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "imeOffset"
    )

    // 一级页面列表状态：供 NavigationScrollState 监听滚动以驱动底栏紧凑态
    val homeListState = rememberLazyListState()
    val radioListState = rememberLazyListState()
    val mineListState = rememberLazyListState()

    val activeViewport = remember(selectedIndexState.intValue, homeListState, radioListState, mineListState) {
        when (selectedIndexState.intValue) {
            0 -> homeListState.toNavigationViewport()
            1 -> radioListState.toNavigationViewport()
            2 -> mineListState.toNavigationViewport()
            else -> null
        }
    }

    val navigationScroll = rememberNavigationScrollState(
        viewport = activeViewport,
        enabled = !useRail && !isSearchExpanded && !showNowPlaying
    )

    val shouldCompactMiniPlayer = !useRail && navigationScroll.compactTarget && !isSearchExpanded && !showNowPlaying
    val miniPlayerCenterTravel = navBarHeight + miniPlayerNavGap
    val miniPlayerChromeMotion = rememberMiniPlayerChromeMotion(
        compact = shouldCompactMiniPlayer,
        playerVisible = showNowPlaying,
        centerTravel = miniPlayerCenterTravel
    )
    val isPlayerOpaque by remember {
        derivedStateOf { showNowPlaying && nowPlayingProgress.value >= 0.999f }
    }

    val trackNavigator = remember(selectedIndexState, mainViewModel) {
        TrackActionNavigator(
            onOpenArtist = { artistId, artistName, artistCoverUrl ->
                val targetPage = selectedIndexState.intValue
                if (currentShowNowPlaying) closePlayer()
                mainViewModel.closeAlbumDetail(targetPage)
                selectedArtist = SelectedArtist(
                    id = artistId,
                    name = artistName,
                    coverUrl = artistCoverUrl,
                    pageIndex = targetPage,
                    requestId = ++artistRequestSeq
                )
            },
            onOpenAlbum = { albumId, albumTitle, artistName, coverUrl ->
                val targetPage = selectedIndexState.intValue
                if (currentShowNowPlaying) closePlayer()
                mainViewModel.openAlbumDetail(
                    pageIndex = targetPage,
                    albumId = albumId,
                    title = albumTitle,
                    artistName = artistName,
                    coverUrl = coverUrl
                )
            }
        )
    }

    // 根层叠容器：自下而上依次为页面内容、迷你播放条、导航栏、播放页与各类浮层
    val horizontalSafeInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalContentBottomPadding provides (if (useRail) 112.dp else 150.dp), // 页面底部安全留白（需覆盖底栏与迷你播放条）
        LocalPlayerArtwork provides sharedArtworkPair,
        LocalNavigationScrollState provides navigationScroll,
        LocalTrackNavigation provides trackNavigator
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 底层页面内容与毛玻璃采样层
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                // 全屏播放页完全不透明覆盖时跳过底层页面树与毛玻璃取景层绘制，节省 GPU/RenderThread 开销
                .drawWithContent { if (!isPlayerOpaque) drawContent() }
                // 监听列表滚动驱动底栏与迷你播放器变动
                .nestedScroll(navigationScroll.nestedScrollConnection)
                // 毛玻璃取景层：内容先渲染到此底层纹理，再供上层悬浮玻璃组件模糊采样
                .layerBackdrop(backdrop)
        ) {
            if (useRail) {
                ExpandedChromeBackground(atStart = window.sideControlsAtStart)
                ExpandedPlaylistChromeBackground(selectedIndexState, homeViewModel, radioViewModel, mineViewModel, searchViewModel)
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(horizontalSafeInsets)
                    .padding(start = railStartPadding, end = railEndPadding)
                    .testTag("chrome_content")
            ) {
            AppPageContent(
                selectedIndex = selectedIndexState,
                isHostForeground = !isPlayerOpaque && !showAccountSheet,
                topContentPadding = searchContentTopPadding,
                imeOffset = animatedImeOffset,
                avatarUrl = authUiState.authSession?.avatarUrl,
                displayName = authUiState.authSession?.nickname,
                homeViewModel = homeViewModel,
                radioViewModel = radioViewModel,
                mineViewModel = mineViewModel,
                searchViewModel = searchViewModel,
                onAccountClick = { showAccountSheet = true },
                onSearchAvatarClick = {
                    showAccountSheet = true
                    onAvatarClick?.invoke()
                },
                selectedArtist = selectedArtist,
                onArtistClick = { pageIndex, artistId, artistName, artistCoverUrl ->
                    selectedArtist = SelectedArtist(
                        id = artistId,
                        name = artistName,
                        coverUrl = artistCoverUrl,
                        pageIndex = pageIndex,
                        requestId = ++artistRequestSeq
                    )
                },
                onCloseArtist = { closingPageIndex ->
                    if (closingPageIndex == null || selectedArtist?.pageIndex == closingPageIndex) {
                        selectedArtist = null
                    }
                },
                albumOverlayState = albumOverlayState,
                onCloseAlbumOverlay = { closingPageIndex ->
                    mainViewModel.closeAlbumDetail(closingPageIndex)
                },
                onPlayAlbumTracks = mainViewModel::playAlbumTracks,
                homeListState = homeListState,
                radioListState = radioListState,
                mineListState = mineListState
            )
            }
        }
        if (useRail && isSearchExpanded && selectedArtist?.pageIndex != SEARCH_PAGE_INDEX && albumOverlayState?.pageIndex != SEARCH_PAGE_INDEX && !hasSearchPlaylistDetail) {
            Box(Modifier.fillMaxWidth().windowInsetsPadding(horizontalSafeInsets)
                .padding(start = railStartPadding + 20.dp, end = railEndPadding + 20.dp)
                .statusBarsPadding().padding(top = 68.dp), contentAlignment = Alignment.TopCenter) {
                // 宽屏模式搜索页悬浮输入栏（最大宽度 680.dp、高度 54.dp、胶囊圆角 27.dp）
                LiquidGlassPanel(Modifier.widthIn(max = 680.dp).fillMaxWidth().height(54.dp), cornerRadius = 27.dp) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_nav_search), null, Modifier.size(20.dp), tint = colors.accent)
                        Spacer(Modifier.width(10.dp))
                        SearchQueryInputContent(
                            viewModel = searchViewModel,
                            enabled = true,
                            autoFocusOnExpand = pendingSearchAutoFocus,
                            onAutoFocusConsumed = { pendingSearchAutoFocus = false },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
        // 悬浮底部导航栏与搜索按钮
        val isBottomChromeHidden by PlayerEntryPoints.isBottomChromeHidden.collectAsStateWithLifecycle()
        val bottomChromeHideProgressState = animateFloatAsState(
            targetValue = if (isBottomChromeHidden) 1f else 0f,
            // 底部导航与迷你条整体显隐弹簧（无回弹、刚度 340f）
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 340f),
            label = "bottomChromeHideProgress"
        )
        val isBottomChromeVisible by remember {
            derivedStateOf { bottomChromeHideProgressState.value < 0.999f }
        }
        if (!useRail && isBottomChromeVisible) {
        AdaptiveOverlayPane(Modifier.fillMaxSize().zIndex(2f)) {
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .zIndex(2f)
                .drawWithContent { if (!isPlayerOpaque) drawContent() }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                // 底栏上下边距（底部预留 6.dp 悬浮感并叠加键盘偏移）
                .padding(top = 16.dp, bottom = 6.dp + animatedImeOffset)
                .horizontalChromeFrame(horizontalPadding)
                .height(navBarHeight).testTag("horizontal_glass_dock")
                .graphicsLayer {
                    val playerOpenSink = (nowPlayingProgress.value * 1.25f).coerceIn(0f, 1f) // 播放页展开时底栏提前加速淡出
                    val hideProgress = bottomChromeHideProgressState.value
                    val hintScale = 1f - 0.05f * navigationScroll.scrollHintProgress.value // 滚动提示触发时轻微缩小（最大 5%）
                    alpha = (1f - playerOpenSink) * (1f - hideProgress)
                    translationY = playerOpenSink * 48.dp.toPx() + hideProgress * 150.dp.toPx()
                    scaleX = hintScale
                    scaleY = hintScale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
        ) {
            val totalWidth = maxWidth
            val ballSize = navBarHeight
            val normalLeftWidth = totalWidth - ballSize - mainSearchGap

            val searchGap = 10.dp // 搜索展开态下两侧圆形按钮与中间搜索框的间距
            val searchBarStartX = totalWidth - ballSize // 搜索按钮收起态起始 X（右侧圆钮位置）
            val searchBarTargetX = ballSize + searchGap // 搜索栏展开态目标 X（紧邻左侧主导航圆钮）
            val searchBarTargetWidth = totalWidth - (ballSize * 2) - (searchGap * 2) // 搜索栏展开态宽度

            val isLeftBarCompactClickable by remember {
                derivedStateOf { isSearchExpanded || navigationScroll.compactProgress.value > 0.5f }
            }
            val isLeftBarDragEnabled by remember {
                derivedStateOf {
                    !isSearchExpanded &&
                        searchProgressState.value < 0.05f &&
                        navigationScroll.compactProgress.value < 0.05f
                }
            }
            val showCloseButton by remember {
                derivedStateOf { searchProgressState.value > 0.01f }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                val thumbAlphaProvider: () -> Float = {
                    if (isSearchExpanded) {
                        0f
                    } else {
                        val collapseProgress = maxOf(
                            searchProgressState.value,
                            navigationScroll.compactProgress.value
                        )
                        // 滑块水滴在底栏收起进度达到 35% 前完成淡出
                        val thumbExpansionAlpha = ((1f - collapseProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                        sliderAlphaState.value * thumbExpansionAlpha
                    }
                }

                val outerBarLayerBlock: GraphicsLayerScope.() -> Unit = {
                    val progress = leftSegmentState.pressProgress.value.coerceIn(0f, 1f)
                    if (size.width > 0f) {
                        val maxScale = (size.width + 10f.dp.toPx()) / size.width // 主导航条按压时横向最多额外放大 10.dp
                        val scale = lerp(1f, maxScale, progress)
                        scaleX = scale
                        scaleY = scale
                    }
                }

                val selectedTabsLayer: @Composable BoxScope.() -> Unit = {
                    BottomBarTabsLayer(
                        items = MainNavItems,
                        normalLeftWidth = normalLeftWidth,
                        ballSize = ballSize,
                        lastActiveTab = lastActiveTab,
                        selectedIndex = selectedIndexState.intValue,
                        isSearchExpanded = isSearchExpanded,
                        searchProgressState = searchProgressState,
                        compactProgress = navigationScroll.compactProgress,
                        isSelectedLayer = true
                    )
                }

                // 左侧主导航条：包含首页/电台/我的，搜索展开或列表下滚时两边缩减为圆形按钮
                Box(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val collapseProgress = maxOf(
                                searchProgressState.value,
                                navigationScroll.compactProgress.value
                            )
                            val widthPx = lerpDp(normalLeftWidth, ballSize, collapseProgress)
                                .roundToPx()
                                .coerceIn(0, constraints.maxWidth)
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = widthPx, maxWidth = widthPx)
                            )
                            layout(widthPx, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .fillMaxHeight().testTag("bottom_navigation_button")
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = isLeftBarCompactClickable
                        ) {
                            if (isSearchExpanded) {
                                searchViewModel.onClearQuery()
                                selectedIndexState.intValue = lastActiveTab
                            } else if (navigationScroll.compactProgress.value > 0.5f) {
                                navigationScroll.expand()
                            }
                        }
                        .liquidSegmentDrag(
                            state = leftSegmentState,
                            itemCount = MainNavItems.size,
                            selectedIndex = lastActiveTab,
                            onSettle = {
                                if (selectedIndexState.intValue == it) {
                                    // 重复点击当前已选中的 Tab 时收起歌单与艺人页
                                    when (it) {
                                        0 -> homeViewModel.closePlaylistDetail()
                                        1 -> radioViewModel.closePlaylistDetail()
                                        2 -> mineViewModel.closePlaylistDetail()
                                    }
                                    if (selectedArtist?.pageIndex == it) {
                                        selectedArtist = null
                                    }
                                }
                                selectedIndexState.intValue = it
                                lastActiveTab = it
                            },
                            // 搜索展开或处于紧凑态时底栏交给 clickable 处理（点击展开），不响应滑动切换
                            enabled = isLeftBarDragEnabled
                        )
                ) {
                    LeftBarLiquidGlassContainer(
                        backdrop = backdrop,
                        cornerRadius = cornerRadius,
                        layerBlock = outerBarLayerBlock,
                        highlightEnabled = isLeftBarDragEnabled,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // 静息双色切割：滑块外主图标色、滑块内强调色填充
                        LiquidGlassDualColorTabs(
                            state = leftSegmentState,
                            containerWidth = normalLeftWidth,
                            containerHeight = navBarHeight,
                            cornerRadius = cornerRadius,
                            alphaProvider = thumbAlphaProvider,
                            unselectedContent = {
                                BottomBarTabsLayer(
                                    items = MainNavItems,
                                    normalLeftWidth = normalLeftWidth,
                                    ballSize = ballSize,
                                    lastActiveTab = lastActiveTab,
                                    selectedIndex = selectedIndexState.intValue,
                                    isSearchExpanded = isSearchExpanded,
                                    searchProgressState = searchProgressState,
                                    compactProgress = navigationScroll.compactProgress,
                                    isSelectedLayer = false
                                )
                            },
                            selectedContent = selectedTabsLayer
                        )
                    }

                    // 首屏稳定后由分阶段预热挂载并提前编译着色器；若用户在预热前抢先按压则立即挂载响应
                    val shouldMountDroplet by remember {
                        derivedStateOf {
                            mountBottomDroplet ||
                                leftSegmentState.isDragging ||
                                leftSegmentState.pressProgress.value > 0.001f
                        }
                    }
                    if (shouldMountDroplet) {
                        // 离屏激活录制层（同级节点）：按压/拖动（或预热帧）时将柔和玻璃底板与高亮红 Tab 写入 bottomTabsBackdrop
                        LiquidGlassActiveTabsRecorder(
                            pageBackdrop = backdrop,
                            activeTabsBackdrop = bottomTabsBackdrop,
                            state = leftSegmentState,
                            containerWidth = normalLeftWidth,
                            containerHeight = navBarHeight,
                            cornerRadius = cornerRadius,
                            layerBlock = outerBarLayerBlock,
                            alphaProvider = thumbAlphaProvider,
                            isWarmingUp = isWarmingUpDroplet,
                            modifier = Modifier.align(Alignment.TopStart),
                            selectedContent = selectedTabsLayer
                        )

                        // 激活态 3D 放大镜水滴滑块（同级兄弟节点，不被外框裁剪，折射下方高亮图标/文字与玻璃表面）
                        LiquidGlassActiveDroplet(
                            combinedBackdrop = combinedTabBackdrop,
                            state = leftSegmentState,
                            containerWidth = normalLeftWidth,
                            containerHeight = navBarHeight,
                            cornerRadius = cornerRadius,
                            maxPressScale = GlassSliderDefaults.MaxPressScale,
                            alphaProvider = thumbAlphaProvider,
                            isWarmingUp = isWarmingUpDroplet,
                            modifier = Modifier.align(Alignment.TopStart)
                        )
                    }
                }

                // 搜索按钮与展开态搜索栏：从右侧圆形按钮向左侧展开为输入长条
                val searchInteractionSource = remember { MutableInteractionSource() }

                LaunchedEffect(searchInteractionSource) {
                    searchInteractionSource.interactions.collect { interaction ->
                        when (interaction) {
                            is PressInteraction.Press -> {
                                searchAnimationScope.launch { searchProgressAnimation.animateTo(1f, animationSpec) }
                            }
                            is PressInteraction.Release, is PressInteraction.Cancel -> {
                                searchAnimationScope.launch { searchProgressAnimation.animateTo(0f, animationSpec) }
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                lerpDp(searchBarStartX, searchBarTargetX, searchProgressState.value).roundToPx(),
                                0
                            )
                        }
                        .layout { measurable, constraints ->
                            val widthPx = lerpDp(ballSize, searchBarTargetWidth, searchProgressState.value)
                                .roundToPx()
                                .coerceIn(0, constraints.maxWidth)
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = widthPx, maxWidth = widthPx)
                            )
                            layout(widthPx, placeable.height) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .fillMaxHeight().testTag("bottom_search_button")
                        .clickable(
                            interactionSource = searchInteractionSource,
                            indication = null,
                            enabled = !isSearchExpanded
                        ) {
                            navigationScroll.expand()
                            lastActiveTab = selectedIndexState.intValue
                            pendingSearchAutoFocus = true
                            selectedIndexState.intValue = SEARCH_PAGE_INDEX
                        }
                ) {
                    SearchButtonLiquidGlassContainer(
                        backdrop = backdrop,
                        cornerRadius = cornerRadius,
                        pressProgressAnimation = searchProgressAnimation,
                        highlightEnabled = !isSearchExpanded,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val showSearchInput by remember {
                            derivedStateOf { searchProgressState.value > 0.15f }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .layout { measurable, constraints ->
                                    val startPx = lerpDp((ballSize - 20.dp) / 2, 16.dp, searchProgressState.value).roundToPx()
                                    val endPx = 16.dp.roundToPx()
                                    val maxW = (constraints.maxWidth - startPx - endPx).coerceAtLeast(0)
                                    val placeable = measurable.measure(
                                        constraints.copy(minWidth = 0, maxWidth = maxW)
                                    )
                                    layout(constraints.maxWidth, placeable.height) {
                                        placeable.placeRelative(startPx, (constraints.maxHeight - placeable.height) / 2)
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val iconTint = if (isSearchExpanded) {
                                lerpColor(colors.iconSecondary, colors.accent, searchProgressState.value)
                            } else {
                                colors.iconSecondary
                            }
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nav_search),
                                contentDescription = "搜索",
                                tint = iconTint,
                                modifier = Modifier.layout { measurable, _ ->
                                    val px = lerpDp(20.dp, 17.dp, searchProgressState.value).roundToPx().coerceAtLeast(1)
                                    val placeable = measurable.measure(Constraints.fixed(px, px))
                                    layout(px, px) { placeable.place(0, 0) }
                                }
                            )

                            if (showSearchInput) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            alpha = ((searchProgressState.value - 0.2f) / 0.8f).coerceIn(0f, 1f)
                                        },
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    SearchQueryInputContent(
                                        viewModel = searchViewModel,
                                        enabled = isSearchExpanded,
                                        autoFocusOnExpand = pendingSearchAutoFocus,
                                        onAutoFocusConsumed = { pendingSearchAutoFocus = false },
                                        modifier = Modifier.fillMaxWidth().fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }
                }

                // 右侧关闭按钮：搜索展开时在右下角搜索位缩放出现
                if (showCloseButton) {
                    val closeInteractionSource = remember { MutableInteractionSource() }

                    LaunchedEffect(closeInteractionSource) {
                        closeInteractionSource.interactions.collect { interaction ->
                            when (interaction) {
                                is PressInteraction.Press -> {
                                    closeAnimationScope.launch { closeProgressAnimation.animateTo(1f, animationSpec) }
                                }
                                is PressInteraction.Release, is PressInteraction.Cancel -> {
                                    closeAnimationScope.launch { closeProgressAnimation.animateTo(0f, animationSpec) }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .offset { IntOffset((totalWidth - ballSize).roundToPx(), 0) }
                            .size(ballSize)
                            .drawWithContent {
                                if (searchProgressState.value > 0.01f) {
                                    drawContent()
                                }
                            }
                            .liquidGlass(
                                backdrop = backdrop,
                                cornerRadius = cornerRadius,
                                surfaceAlpha = GlassDefaults.SurfaceAlphaBright,
                                isDarkSurface = isDark,
                                bloomExtraDegrees = -45f, // 边缘高光偏转角度（度）
                                layerBlock = {
                                    val progress = closeProgressAnimation.value.coerceIn(0f, 1f)
                                    val appearScale = searchProgressState.value.coerceIn(0f, 1f)
                                    alpha = appearScale
                                    if (appearScale > 0.01f && size.width > 0f) {
                                        val maxScale = (size.width + 4f.dp.toPx()) / size.width // 关闭按钮按压时最多额外放大 4.dp
                                        val pressScale = lerp(1f, maxScale, progress)
                                        scaleX = appearScale * pressScale
                                        scaleY = appearScale * pressScale
                                    }
                                }
                            )
                            .interactiveGlassHighlight(
                                shape = RoundedRectangle(cornerRadius),
                                enabled = isSearchExpanded,
                                isDarkSurface = isDark
                            )
                            .clickable(
                                interactionSource = closeInteractionSource,
                                indication = null,
                                enabled = isSearchExpanded
                            ) {
                                searchViewModel.onClearQuery()
                                selectedIndexState.intValue = lastActiveTab
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_nav_close),
                            contentDescription = "关闭搜索",
                            tint = colors.iconPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        }
        }

        // 迷你播放条常规态距底部偏移（底栏高度 + 间距 + 键盘偏移）
        val normalMiniPlayerBottom = (if (useRail) 18.dp else 6.dp + navBarHeight + miniPlayerNavGap) + animatedImeOffset
        // 迷你播放条高度（侧栏模式 60.dp，底栏模式与底栏等高）
        val currentMiniPlayerHeight = if (useRail) 60.dp else navBarHeight

        if (isBottomChromeVisible && !useRail) {
            val sharesArtworkNow = if (showNowPlaying) {
                nowPlayingBoundsRevision // 仅在打开/关闭全屏播放页时订阅坐标变更
                val activeSourceArtwork = frozenOpeningArtworkBounds ?: miniPlayerBoundsRef.artwork
                activeSourceArtwork?.isUsable() == true && nowPlayingArtworkBounds?.isUsable() == true
            } else {
                false
            }
            AdaptiveOverlayPane(Modifier.fillMaxSize().zIndex(1f)) {
            SearchMiniPlayerBar(
                backdrop = backdrop,
                cornerRadius = if (useRail) 30.dp else cornerRadius,
                playbackStateFlow = playerViewModel.playbackState,
                contentProgress = miniPlayerChromeMotion.contentProgress,
                playerTransitionProgress = nowPlayingProgress.asState(),
                enabled = !showNowPlaying && !isBottomChromeHidden,
                onPlayPauseClick = { playerViewModel.onPlayPause() },
                onPlaylistClick = { showPlaylistQueueSheet = true },
                onNextClick = { playerViewModel.onNext() },
                onPreviousClick = { playerViewModel.onPrevious(forcePreviousSong = true) },
                onBarClick = { artworkUrl ->
                    if (!showNowPlaying) {
                        openPlayer(artworkUrl)
                    }
                },
                onContainerBoundsChanged = { bounds ->
                    if (miniPlayerBoundsRef.container != bounds) {
                        miniPlayerBoundsRef.container = bounds
                        if (showNowPlaying) nowPlayingBoundsRevision++
                    }
                },
                onArtworkBoundsChanged = { bounds ->
                    if (miniPlayerBoundsRef.artwork != bounds) {
                        miniPlayerBoundsRef.artwork = bounds
                        if (showNowPlaying) nowPlayingBoundsRevision++
                    }
                },
                hideArtwork = sharesArtworkNow || (showNowPlaying && nowPlayingProgress.value > 0.02f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(1f)
                    .drawWithContent { if (!isPlayerOpaque) drawContent() }
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(
                        start = railStartPadding,
                        end = railEndPadding,
                        bottom = normalMiniPlayerBottom
                    )
                    .offset {
                        IntOffset(
                            0,
                            (miniPlayerChromeMotion.verticalProgress.value * miniPlayerCenterTravel.toPx()).roundToInt()
                        )
                    }
                    .horizontalMiniPlayerFrame(
                        progressProvider = { miniPlayerChromeMotion.horizontalProgress.value },
                        horizontalPadding = horizontalPadding,
                        buttonSize = navBarHeight
                    )
                    .height(currentMiniPlayerHeight)
                    .graphicsLayer {
                        val shellFade = if (showNowPlaying) {
                            // 播放页展开期间提前淡出迷你播放条外壳
                            (1f - playerBackgroundAlpha(nowPlayingProgress.value) * 1.15f).coerceIn(0f, 1f)
                        } else 1f
                        val hideProgress = bottomChromeHideProgressState.value
                        val hintScale = 1f - 0.05f * navigationScroll.scrollHintProgress.value // 滚动提示触发时轻微缩小（最大 5%）
                        alpha = shellFade * (1f - hideProgress)
                        translationY = hideProgress * 180.dp.toPx() // 隐藏底部组件时向下移出视口距离
                        scaleX = hintScale
                        scaleY = hintScale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
            )
        }

        }
        if (useRail && !showNowPlaying) {
            MusicNavigationRail(selectedIndexState.intValue, { index ->
                if (index == SEARCH_PAGE_INDEX && isSearchExpanded) {
                    searchViewModel.onClearQuery()
                    selectedIndexState.intValue = lastActiveTab
                } else {
                    if (selectedIndexState.intValue == index) {
                        when (index) {
                            0 -> homeViewModel.closePlaylistDetail()
                            1 -> radioViewModel.closePlaylistDetail()
                            2 -> mineViewModel.closePlaylistDetail()
                        }
                        if (selectedArtist?.pageIndex == index) {
                            selectedArtist = null
                        }
                    }
                    if (index == SEARCH_PAGE_INDEX &&
                        !isSearchExpanded &&
                        selectedArtist?.pageIndex != SEARCH_PAGE_INDEX &&
                        albumOverlayState?.pageIndex != SEARCH_PAGE_INDEX &&
                        !hasSearchPlaylistDetail
                    ) {
                        pendingSearchAutoFocus = true
                    }
                    selectedIndexState.intValue = index
                }
            }, backdrop, Modifier.align(if (window.sideControlsAtStart) Alignment.CenterStart else Alignment.CenterEnd).zIndex(2f),
                header = {
                    UserAvatarButton(authUiState.authSession?.avatarUrl, authUiState.authSession?.nickname,
                        { showAccountSheet = true }, size = 44.dp, sideControl = true)
                }, miniPlayer = { inOverflow, closeOverflow ->
                    SideMiniPlayer(playerViewModel.playbackState, backdrop,
                        { closeOverflow(); openPlayer(it) }, { closeOverflow(); playerViewModel.onPlayPause() }, { closeOverflow(); showPlaylistQueueSheet = true },
                        {
                            val next = if (inOverflow) null else it
                            if (miniPlayerBoundsRef.container != next) {
                                miniPlayerBoundsRef.container = next
                                if (showNowPlaying) nowPlayingBoundsRevision++
                            }
                        },
                        {
                            val next = if (inOverflow) null else it
                            if (miniPlayerBoundsRef.artwork != next) {
                                miniPlayerBoundsRef.artwork = next
                                if (showNowPlaying) nowPlayingBoundsRevision++
                            }
                        })
                })
        }
        if (showNowPlaying) {
            nowPlayingBoundsRevision
            val activeSourceContainer = frozenOpeningContainerBounds ?: miniPlayerBoundsRef.container
            val activeSourceArtwork = frozenOpeningArtworkBounds ?: miniPlayerBoundsRef.artwork
            NowPlayingTransitionLayer(
                playerViewModel = playerViewModel,
                progress = nowPlayingProgress.asState(),
                artworkUrl = effectiveArtworkUrl,
                sourceContainerBounds = activeSourceContainer,
                sourceArtworkBounds = activeSourceArtwork,
                targetArtworkBounds = nowPlayingArtworkBounds,
                targetArtworkCorner = nowPlayingArtworkCorner,
                targetArtworkShadow = nowPlayingArtworkShadow,
                targetArtworkTrackTop = nowPlayingArtworkTrackTop,
                onHostBoundsChanged = { bounds ->
                    if (nowPlayingHostBounds != bounds) {
                        nowPlayingHostBounds = bounds
                    }
                },
                onTargetArtworkBoundsChanged = { bounds ->
                    if (nowPlayingArtworkBounds != bounds) {
                        nowPlayingArtworkBounds = bounds
                    }
                },
                onTargetArtworkCornerChanged = { corner ->
                    if (nowPlayingArtworkCorner != corner) {
                        nowPlayingArtworkCorner = corner
                    }
                },
                onTargetArtworkShadowChanged = { shadow ->
                    if (nowPlayingArtworkShadow != shadow) {
                        nowPlayingArtworkShadow = shadow
                    }
                },
                onTargetArtworkTrackTopChanged = { trackTop ->
                    if (nowPlayingArtworkTrackTop != trackTop) {
                        nowPlayingArtworkTrackTop = trackTop
                    }
                },
                onGrabberDragStart = {
                    nowPlayingAnimJob?.cancel()
                    frozenOpeningContainerBounds = null
                    frozenOpeningArtworkBounds = null
                },
                onGrabberDragDelta = { deltaPx ->
                    val hostH = nowPlayingHostBounds?.height ?: with(rootDensity) { window.height.toPx() }
                    val miniH = miniPlayerBoundsRef.container?.height ?: with(rootDensity) { navBarHeight.toPx() }
                    val travelPx = (hostH - miniH).coerceAtLeast(1f)
                    val nextP = (nowPlayingProgress.value - deltaPx / travelPx).coerceIn(0f, 1f)
                    nowPlayingScope.launch {
                        nowPlayingProgress.snapTo(nextP)
                    }
                },
                onGrabberDragEnd = { velocityY ->
                    val hostH = nowPlayingHostBounds?.height ?: with(rootDensity) { window.height.toPx() }
                    val miniH = miniPlayerBoundsRef.container?.height ?: with(rootDensity) { navBarHeight.toPx() }
                    val travelPx = (hostH - miniH).coerceAtLeast(1f)
                    val progressVelocity = -velocityY / travelPx
                    // 下拉关闭速度阈值（580.dp/s）、上推回弹速度阈值（-260.dp/s）与进度阈值（0.78f）
                    val flingClosePx = with(rootDensity) { 580.dp.toPx() }
                    val flingOpenPx = -with(rootDensity) { 260.dp.toPx() }
                    val shouldClose = velocityY > flingClosePx ||
                        (velocityY >= flingOpenPx && nowPlayingProgress.value < 0.78f)
                    if (shouldClose) {
                        closePlayer(initialVelocity = progressVelocity)
                    } else {
                        nowPlayingAnimJob?.cancel()
                        nowPlayingAnimJob = nowPlayingScope.launch {
                            nowPlayingProgress.animateTo(
                                targetValue = 1f,
                                initialVelocity = progressVelocity,
                                // 松手回弹展开播放页的弹簧参数（无回弹阻尼、刚度 360f）
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = 360f,
                                    visibilityThreshold = 0.0005f
                                )
                            )
                        }
                    }
                },
                onClose = { closePlayer() }
            )
        }

        if (showPlaylistQueueSheet) {
            val playbackState by playerViewModel.playbackState.collectAsStateWithLifecycle()
            PlaylistQueueSheet(
                playbackState = playbackState,
                onTrackClick = { index ->
                    playerViewModel.playQueueTrackAt(index)
                },
                onRemoveTrack = { index ->
                    playerViewModel.removeQueueTrackAt(index)
                },
                onClearQueue = {
                    playerViewModel.clearQueue()
                },
                onTogglePlaybackMode = {
                    playerViewModel.togglePlaybackMode()
                },
                onDismiss = {
                    showPlaylistQueueSheet = false
                }
            )
        }

        if (mountAccountOverlay) {
            AccountFullScreenOverlay(
                visible = showAccountSheet,
                backdrop = backdrop,
                onDismissRequest = { showAccountSheet = false },
                onDismissed = { mountAccountOverlay = false },
                viewModel = authViewModel,
                modifier = Modifier.zIndex(12f)
            )
        }

        BackHandler(enabled = showNowPlaying) { closePlayer() }

        // 液态玻璃断网重试弹窗（采样底层页面 Backdrop）
        Ios26NetworkOfflineDialog(
            isVisible = showOfflineDialog,
            backdrop = backdrop,
            isRetrying = isRetrying,
            title = dialogTitle,
            description = dialogDescription,
            onRetry = { mainViewModel.retry() },
            onDismiss = { mainViewModel.dismissOfflineDialog() }
        )
    }
    }
}

/**
 * 一级页面内容区域（首页 / 电台 / 我的 / 搜索）。
 *
 * 单独抽成组件是为了收窄重组范围：[selectedIndex] 以 [State] 形式传入并在组件内部读取，
 * 切换页面时仅此区域重组，外部导航栏、迷你播放条及各类浮层不受影响。
 *
 * 已访问页面保留在组合树中而不销毁重建，避免反复触发组件释放/重建及内部玻璃图层资源的开销；
 * 非当前页通过 [drawWithContent] 跳过绘制，并通过 [offset] 移出父容器范围以跳过触摸命中测试。
 */
/**
 * 一级页面横向切页过渡描述
 *
 * @property fromIndex 切出页索引
 * @property toIndex 切入页索引
 * @property direction 页面移动方向：1 为目标页索引更大（切入页从右向左滑入，切出页向左滑出）；-1 为目标页索引更小（切入页从左向右滑入，切出页向右滑出）
 */
private data class PageSlideTransition(
    val fromIndex: Int,
    val toIndex: Int,
    val direction: Int
)

@Composable
private fun AppPageContent(
    selectedIndex: State<Int>,
    isHostForeground: Boolean,
    topContentPadding: Dp,
    imeOffset: Dp,
    avatarUrl: String?,
    displayName: String?,
    homeViewModel: HomeViewModel,
    radioViewModel: RadioViewModel,
    mineViewModel: MineViewModel,
    searchViewModel: SearchViewModel,
    onAccountClick: () -> Unit,
    onSearchAvatarClick: () -> Unit,
    selectedArtist: SelectedArtist?,
    onArtistClick: (Int, Long, String, String?) -> Unit,
    onCloseArtist: (Int?) -> Unit,
    albumOverlayState: GlobalAlbumOverlayState?,
    onCloseAlbumOverlay: (Int?) -> Unit,
    onPlayAlbumTracks: (List<Track>, Int) -> Unit,
    homeListState: LazyListState,
    radioListState: LazyListState,
    mineListState: LazyListState
) {
    val index = selectedIndex.value
    val colors = AppTheme.colors
    val bottomContentPadding = LocalContentBottomPadding.current + imeOffset
    val pageBackgroundColor = when (index) {
        2 -> colors.backgroundSecondary
        else -> colors.background
    }
    val animatedPageBackgroundColor by animateColorAsState(
        targetValue = pageBackgroundColor,
        // 页面背景色切换弹簧（阻尼比 0.9f，刚度 450f）
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 450f),
        label = "pageBgColor"
    )

    // 页面常驻会保留搜索输入框节点，切离搜索页时显式清除焦点以同步收起软键盘
    val focusManager = LocalFocusManager.current
    LaunchedEffect(index) {
        if (index != SEARCH_PAGE_INDEX) {
            focusManager.clearFocus(force = true)
        }
    }

    // 一级页面横向切换动画状态
    var displayedIndex by rememberSaveable { mutableIntStateOf(index) }
    var transitionState by remember { mutableStateOf<PageSlideTransition?>(null) }
    val slideProgress = remember { Animatable(0f) }

    LaunchedEffect(index) {
        if (index != displayedIndex) {
            val from = displayedIndex
            val to = index
            val dir = if (to > from) 1 else -1
            transitionState = PageSlideTransition(fromIndex = from, toIndex = to, direction = dir)
            slideProgress.snapTo(0f)
            try {
                slideProgress.animateTo(
                    targetValue = 1f,
                    // 一级页面横向切页弹簧参数（阻尼比 0.92f，刚度 340f）
                    animationSpec = spring(
                        dampingRatio = 0.92f,
                        stiffness = 340f
                    )
                )
            } finally {
                displayedIndex = to
                transitionState = null
                // 切页动画完成后退出切出页的歌单页和艺人页（滑动期间保持二级页随宿主一起滑出）
                when (from) {
                    0 -> homeViewModel.closePlaylistDetail()
                    1 -> radioViewModel.closePlaylistDetail()
                    2 -> mineViewModel.closePlaylistDetail()
                    3 -> searchViewModel.closePlaylistDetail()
                }
                onCloseArtist(from)
                onCloseAlbumOverlay(from)
            }
        }
    }

    // 已访问过的页面集合。用普通 Set 而非 snapshot 状态：只在组合期读写，不驱动额外重组
    val mountedPages = remember { mutableSetOf(index) }
    mountedPages.add(index)
    mountedPages.add(displayedIndex)
    transitionState?.let {
        mountedPages.add(it.fromIndex)
        mountedPages.add(it.toIndex)
    }

    val density = LocalDensity.current
    var containerWidthPx by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(animatedPageBackgroundColor)
            .onSizeChanged { containerWidthPx = it.width.toFloat() }
    ) {
        mountedPages.forEach { pageIndex ->
            val transition = transitionState
            val isTarget = pageIndex == (transition?.toIndex ?: displayedIndex)
            val isFrom = transition != null && pageIndex == transition.fromIndex
            val isVisible = isTarget || isFrom

            key(pageIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent { if (isVisible) drawContent() }
                        .offset {
                            IntOffset(0, if (isVisible) 0 else OFFSCREEN_PAGE_OFFSET_PX)
                        }
                        .zIndex(if (isTarget) 1f else 0f)
                        .graphicsLayer {
                            if (transition != null && isVisible) {
                                val width = if (containerWidthPx > 0f) {
                                    containerWidthPx
                                } else {
                                    with(density) { 360.dp.toPx() }
                                }
                                val progress = slideProgress.value
                                val dir = transition.direction
                                translationX = when {
                                    isTarget -> dir * width * (1f - progress)
                                    isFrom -> -dir * width * progress
                                    else -> 0f
                                }
                            } else {
                                translationX = 0f
                            }
                        }
                ) {
                    val pageArtist = selectedArtist?.takeIf { it.pageIndex == pageIndex }
                    val pageAlbum = albumOverlayState?.takeIf { it.pageIndex == pageIndex }
                    val isPageForeground = isHostForeground && displayedIndex == pageIndex && transitionState == null
                    val isPageContentVisible = isHostForeground && isVisible && pageArtist == null && pageAlbum == null
                    CompositionLocalProvider(LocalPageVisible provides isPageContentVisible) {
                    when (pageIndex) {
                        0 -> HomeRoute(
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            avatarUrl = avatarUrl,
                            displayName = displayName,
                            onAvatarClick = onAccountClick,
                            viewModel = homeViewModel,
                            lazyListState = homeListState,
                            isForeground = isPageForeground
                        )

                        1 -> RadioRoute(
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            avatarUrl = avatarUrl,
                            displayName = displayName,
                            onAvatarClick = onAccountClick,
                            onArtistClick = { artistId, artistName, artistCoverUrl ->
                                onArtistClick(1, artistId, artistName, artistCoverUrl)
                            },
                            viewModel = radioViewModel,
                            lazyListState = radioListState,
                            isForeground = isPageForeground
                        )

                        2 -> MineRoute(
                            topContentPadding = topContentPadding,
                            bottomContentPadding = bottomContentPadding,
                            onLoginClick = onAccountClick,
                            viewModel = mineViewModel,
                            lazyListState = mineListState,
                            isForeground = isPageForeground
                        )

                        3 -> SearchRoute(
                            viewModel = searchViewModel,
                            topContentPadding = topContentPadding + (if (LocalAdaptiveWindow.current.useNavigationRail) 60.dp else 0.dp),
                            bottomContentPadding = bottomContentPadding,
                            onArtistClick = { artistId, artistName, artistCoverUrl ->
                                onArtistClick(3, artistId, artistName, artistCoverUrl)
                            },
                            onTrackLikedChanged = mineViewModel::onTrackLikedChanged,
                            onTrackAddedToPlaylist = mineViewModel::onTrackAddedToPlaylist,
                            isForeground = isPageForeground,
                            topHeader = {
                                SearchPageTopHeader(
                                    avatarUrl = avatarUrl,
                                    displayName = displayName,
                                    onAvatarClick = onSearchAvatarClick
                                )
                            }
                        )

                        else -> AppPageBackground()
                    }
                    }

                    val lastArtist = remember { mutableStateOf<SelectedArtist?>(null) }
                    val artistOpenCounter = remember { mutableIntStateOf(0) }
                    LaunchedEffect(pageArtist) {
                        if (pageArtist != null) {
                            lastArtist.value = pageArtist
                            artistOpenCounter.intValue++
                        }
                    }
                    LaunchedEffect(isPageForeground) {
                        if (!isPageForeground && pageArtist == null) {
                            lastArtist.value = null
                        }
                    }

                    AnimatedVisibility(
                        visible = pageArtist != null,
                        enter = slideInHorizontally(
                            initialOffsetX = { fullWidth -> fullWidth },
                            // 艺人详情页滑入弹簧参数（阻尼比 0.92f，刚度 260f）
                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 260f)
                        ),
                        exit = if (isPageForeground) {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> fullWidth },
                                // 艺人详情页滑出弹簧参数（阻尼比 0.92f，刚度 300f）
                                animationSpec = spring(dampingRatio = 0.92f, stiffness = 300f)
                            )
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(25f)
                    ) {
                        val displayArtist = pageArtist ?: lastArtist.value
                        displayArtist?.let { artist ->
                            key(artistOpenCounter.intValue) {
                                ArtistDetailRoute(
                                    artistId = artist.id,
                                    artistName = artist.name,
                                    artistCoverUrl = artist.coverUrl,
                                    onClose = { onCloseArtist(pageIndex) },
                                    backHandlerEnabled = isPageForeground && pageArtist != null && pageAlbum == null
                                )
                            }
                        }
                    }

                    val lastAlbum = remember { mutableStateOf<GlobalAlbumOverlayState?>(null) }
                    val lastOpenedAlbumId = remember { mutableStateOf<Long?>(null) }
                    val albumOpenCounter = remember { mutableIntStateOf(0) }
                    val fallbackAlbumBackdrop = rememberLayerBackdrop { drawContent() }
                    LaunchedEffect(pageAlbum) {
                        if (pageAlbum != null) {
                            if (lastOpenedAlbumId.value != pageAlbum.detail.id) {
                                albumOpenCounter.intValue++
                                lastOpenedAlbumId.value = pageAlbum.detail.id
                            }
                            lastAlbum.value = pageAlbum
                        } else {
                            lastOpenedAlbumId.value = null
                        }
                    }
                    LaunchedEffect(isPageForeground) {
                        if (!isPageForeground && pageAlbum == null) {
                            lastAlbum.value = null
                        }
                    }
                    val albumDetailListState = rememberSaveable(
                        pageAlbum?.detail?.id,
                        saver = LazyListState.Saver
                    ) {
                        LazyListState()
                    }

                    AnimatedVisibility(
                        visible = pageAlbum != null,
                        enter = slideInHorizontally(
                            initialOffsetX = { fullWidth -> fullWidth },
                            // 专辑详情页滑入弹簧参数（阻尼比 0.92f，刚度 260f）
                            animationSpec = spring(dampingRatio = 0.92f, stiffness = 260f)
                        ),
                        exit = if (isPageForeground) {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> fullWidth },
                                // 专辑详情页滑出弹簧参数（阻尼比 0.92f，刚度 300f）
                                animationSpec = spring(dampingRatio = 0.92f, stiffness = 300f)
                            )
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(30f)
                    ) {
                        val displayAlbum = pageAlbum ?: lastAlbum.value
                        displayAlbum?.let { albumState ->
                            key(albumOpenCounter.intValue) {
                                val glassBackdrop = LocalGlassBackdrop.current ?: fallbackAlbumBackdrop
                                PlaylistDetailScreen(
                                    detail = albumState.detail,
                                    backdrop = glassBackdrop,
                                    onClose = { onCloseAlbumOverlay(pageIndex) },
                                    onPlayTrack = { track ->
                                        val idx = albumState.detail.tracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                        onPlayAlbumTracks(albumState.detail.tracks, idx)
                                    },
                                    onPlayAll = { onPlayAlbumTracks(albumState.detail.tracks, 0) },
                                    onShufflePlay = { onPlayAlbumTracks(albumState.detail.tracks.shuffled(), 0) },
                                    onTrackLikedChanged = mineViewModel::onTrackLikedChanged,
                                    onTrackAddedToPlaylist = mineViewModel::onTrackAddedToPlaylist,
                                    isLoading = pageAlbum?.isLoading ?: false,
                                    listState = albumDetailListState,
                                    filterByCurrentUserLikes = false,
                                    defaultStyle = PlaylistDetailStyle.APPLE_MUSIC,
                                    isAlbum = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 隐藏页被挪出的距离（px）。取远大于任何屏幕高度的值，
 * 保证其整体落在父容器之外，从而不参与命中测试。
 */
private const val OFFSCREEN_PAGE_OFFSET_PX = 100_000

/**
 * 一级页面默认主题背景占位容器。
 *
 * @param modifier 修饰符
 */
@Composable
private fun AppPageBackground(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colors.background)
    )
}
