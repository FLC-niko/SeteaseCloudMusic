package com.example.seteasecloudmusic.feature.mine.presentation

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.seteasecloudmusic.core.ui.components.AppLoadingIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.adaptive.LocalContentBottomPadding
import com.example.seteasecloudmusic.core.ui.adaptive.horizontalCutoutSafePadding
import com.example.seteasecloudmusic.core.ui.adaptive.safeTopBarPadding
import com.example.seteasecloudmusic.core.ui.components.LiquidGlassCircleButton
import com.example.seteasecloudmusic.core.ui.components.ProgressiveTopBlur
import com.example.seteasecloudmusic.core.ui.components.verticalElasticOverscroll
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.core.ui.components.AppleMusicMoreIcon
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/** 紧凑单栏歌单详情页：支持顶栏标题缩放吸顶、顶部渐进模糊及编辑模式多选/排序。 */
@Composable
internal fun CompactPlaylistDetailScreen(
    detail: PlaylistDetail,
    currentStyle: PlaylistDetailStyle,
    dominantDarkColor: Color,
    pageBaseColor: Color,
    isDark: Boolean,
    backdrop: Backdrop,
    onClose: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onOpenMoreMenu: () -> Unit,
    onTrackMoreClick: (Track) -> Unit,
    isEditMode: Boolean,
    canReorder: Boolean = false,
    isAlbum: Boolean = false,
    selectedTrackIds: Set<Long>,
    onToggleSelect: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onExitEditMode: () -> Unit,
    onEnterEditMode: (Track) -> Unit,
    onTracksReordered: (List<Track>) -> Unit,
    onPlayNextSelected: () -> Unit,
    onAddToPlaylistSelected: () -> Unit,
    onDownloadSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    lazyListState: androidx.compose.foundation.lazy.LazyListState,
    isTransitioning: Boolean = false
) {
    val statusBarHeight = safeTopBarPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val context = LocalContext.current
    val density = LocalDensity.current

    // 页面纯色背景底座（通过 BoxWithConstraints 区分手机竖屏与平板竖屏居中限宽单栏）
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(pageBaseColor)
    ) {
    // 平板竖屏及宽屏单栏（>= 600dp）：保留左右留白居中限宽，防止封面与列表过胖
    // 列表容器最大 560dp（含左右各 16dp 内边距，视觉内容宽 528dp）；海报墙与全屏封面均与列表视觉宽度齐平，
    // 大封面墙则维持 0.68 比例（约 359dp）以保持显著大小层级。
    val isWideSingleColumn = maxWidth >= 600.dp
    val wideContentMaxWidth = minOf(560.dp, (maxWidth - 48.dp).coerceAtLeast(360.dp))
    val wideHeroArtworkWidth = (wideContentMaxWidth - 32.dp).coerceAtLeast(328.dp)

    val isEdgeToEdgeHero = if (isWideSingleColumn) {
        currentStyle == PlaylistDetailStyle.FULL_COVER
    } else {
        currentStyle == PlaylistDetailStyle.POSTER_WALL ||
            currentStyle == PlaylistDetailStyle.DYNAMIC_POSTER_WALL ||
            currentStyle == PlaylistDetailStyle.FULL_COVER
    }
    val useItemHorizontalPadding = isEdgeToEdgeHero || isWideSingleColumn
    var heroTitleOffsetFromTopPx by remember(detail.id, currentStyle, isWideSingleColumn) { mutableFloatStateOf(0f) }
    var heroTitleLineCount by remember(detail.id, currentStyle, isWideSingleColumn) { mutableIntStateOf(1) }
    val contentTopPaddingPx = remember(density, isEdgeToEdgeHero, statusBarHeight) {
        with(density) { (if (isEdgeToEdgeHero) 0.dp else statusBarHeight + 12.dp).toPx() }
    }
    val dockCenterY = remember(density, statusBarHeight) {
        with(density) { (statusBarHeight + 27.dp).toPx() } // 吸顶标题最终停靠中心纵坐标（对齐顶栏按钮行中线）
    }
    val morphBandPx = remember(density) {
        with(density) { 54.dp.toPx() } // 标题上滑缩放与吸顶过渡带高度（dp）
    }
    val heroTitleCenterY by remember(lazyListState, contentTopPaddingPx) {
        derivedStateOf {
            val offsetInHero = heroTitleOffsetFromTopPx
            if (offsetInHero <= 0f) {
                Float.POSITIVE_INFINITY
            } else if (lazyListState.firstVisibleItemIndex == 0) {
                contentTopPaddingPx - lazyListState.firstVisibleItemScrollOffset + offsetInHero
            } else {
                Float.NEGATIVE_INFINITY
            }
        }
    }
    val topViewportInsetPx = with(density) { (statusBarHeight + 54.dp + 44.dp).toPx() } // 拖拽排序顶部安全界（状态栏 + 顶栏 + 全选栏）
    val bottomViewportInsetPx = with(density) { (60.dp + navBottom).toPx() } // 拖拽排序底部安全界（编辑底栏 + 导航栏）

    val dragReorderState = rememberPlaylistDragReorderState(
        lazyListState = lazyListState,
        tracks = detail.tracks,
        topViewportInsetPx = topViewportInsetPx,
        bottomViewportInsetPx = bottomViewportInsetPx,
        onTracksReordered = onTracksReordered
    )

    val constantBottomPadding = maxOf(LocalContentBottomPadding.current, 60.dp + navBottom) + 16.dp
    val pageBaseColorState = rememberUpdatedState(pageBaseColor)
    val playlistTopBackdrop = rememberLayerBackdrop {
        drawRect(pageBaseColorState.value)
        drawContent()
    }
    val topBlurAlphaState = remember(lazyListState, density) {
        val fadeDistancePx = with(density) { 44.dp.toPx().coerceAtLeast(1f) } // 顶部渐进模糊随列表上滑渐显的滚动距离（dp）
        derivedStateOf {
            if (lazyListState.firstVisibleItemIndex > 0) 1f
            else (lazyListState.firstVisibleItemScrollOffset / fadeDistancePx).coerceIn(0f, 1f)
        }
    }

    val isHeroInViewport by remember(lazyListState) {
        derivedStateOf {
            lazyListState.layoutInfo.visibleItemsInfo.any { it.key == "playlist_hero" }
        }
    }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(playlistTopBackdrop)
        ) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalCutoutSafePadding()
                    .playlistReorderGesture(state = dragReorderState, enabled = isEditMode && canReorder)
                    .verticalElasticOverscroll(),
                contentPadding = PaddingValues(
                    top = if (isEdgeToEdgeHero) 0.dp else statusBarHeight + 12.dp,
                    bottom = constantBottomPadding,
                    start = if (useItemHorizontalPadding) 0.dp else 16.dp,
                    end = if (useItemHorizontalPadding) 0.dp else 16.dp
                )
            ) {
            // 1. 顶部封面与标题区（切换编辑模式时保持原列表滚动位置）
            item(key = "playlist_hero") {
                val heroContent: @Composable () -> Unit = {
                    RenderPlaylistHero(
                        style = currentStyle,
                        detail = detail,
                        dominantDarkColor = dominantDarkColor,
                        onPlayAll = onPlayAll,
                        topInset = if (isEdgeToEdgeHero) statusBarHeight else 0.dp,
                        isDark = isDark,
                        artworkHeight = if (isWideSingleColumn && currentStyle == PlaylistDetailStyle.DYNAMIC_POSTER_WALL) {
                            wideHeroArtworkWidth
                        } else {
                            null
                        },
                        useEdgeExtension = currentStyle == PlaylistDetailStyle.FULL_COVER,
                        wideArtworkSize = if (isWideSingleColumn) wideHeroArtworkWidth else null,
                        appleMusicCoverWidthFraction = if (isWideSingleColumn) 1f else null,
                        isHeroAnimating = isHeroInViewport && !isTransitioning,
                        isTransitioning = isTransitioning,
                        titleAlphaProvider = {
                            val currentY = heroTitleCenterY
                            val startY = dockCenterY + morphBandPx
                            if (currentY > startY) {
                                1f
                            } else if (heroTitleLineCount <= 1) {
                                0f
                            } else {
                                // 多行标题在前 25% 过渡带内淡出，交由单行吸顶标题接管
                                val p = ((startY - currentY) / morphBandPx).coerceIn(0f, 1f)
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
                if (isWideSingleColumn && currentStyle != PlaylistDetailStyle.FULL_COVER) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(Modifier.widthIn(max = wideHeroArtworkWidth).fillMaxWidth()) {
                            heroContent()
                        }
                    }
                } else {
                    heroContent()
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 2. 曲目列表（与正常模式共用同一 LazyColumn，原地切换编辑态）
            if (detail.tracks.isEmpty() && isLoading) {
                item(key = "loading_tracks") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AppLoadingIndicator(
                            color = if (isDark) Color.White else PlaylistDetailAccentColor,
                            strokeWidth = 2.5.dp,
                            size = 32.dp
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = detail.tracks,
                    key = { _, track -> track.id }
                ) { index, track ->
                    val isSelected = track.id in selectedTrackIds
                    val isActivelyDragging = dragReorderState.isDragging(track.id)
                    val isElevated = dragReorderState.isElevated(track.id)
                    val highlightAlpha by animateFloatAsState(
                        targetValue = if (isActivelyDragging) 0.10f else 0f, // 拖拽激活条目背景高亮透明度
                        animationSpec = tween(160), // 高亮淡入淡出时长（ms）
                        label = "compactDragBg"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isElevated) 10f else 0f)
                            .graphicsLayer {
                                translationY = dragReorderState.translationYFor(track.id)
                            }
                            .animateItem(
                                placementSpec = if (isActivelyDragging) null else spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                    Column(
                        modifier = Modifier
                            .then(if (isWideSingleColumn) Modifier.widthIn(max = wideContentMaxWidth) else Modifier)
                            .fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .then(if (useItemHorizontalPadding) Modifier.padding(horizontal = 16.dp) else Modifier)
                                .background(
                                    color = if (isDark) Color.White.copy(alpha = highlightAlpha) else Color.Black.copy(alpha = highlightAlpha * 0.5f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            PlaylistDetailTrackRow(
                                index = index + 1,
                                track = track,
                                isDark = isDark,
                                isEditMode = isEditMode,
                                isSelected = isSelected,
                                canReorder = canReorder,
                                showTrackCover = !isAlbum,
                                onClick = { onPlayTrack(track) },
                                onLongClick = { onEnterEditMode(track) },
                                onToggleSelect = { onToggleSelect(track.id) },
                                onMoreClick = { onTrackMoreClick(track) }
                            )
                        }
                        if (index < detail.tracks.lastIndex && !isElevated) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = if (isDark) Color(0x14FFFFFF) else Color.Black.copy(alpha = 0.08f),
                                modifier = Modifier.padding(
                                    start = if (isAlbum) {
                                        if (useItemHorizontalPadding) 54.dp else 38.dp
                                    } else {
                                        if (useItemHorizontalPadding) 108.dp else 92.dp
                                    },
                                    end = if (useItemHorizontalPadding) 20.dp else 4.dp
                                )
                            )
                        }
                    }
                    }
                }
            }
        }
        }

        // 正常模式顶栏：渐进模糊背景、随滚动缩放吸顶的标题与左右液态玻璃按钮
        AnimatedVisibility(
            visible = !isEditMode,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // 顶部渐进高斯模糊（随列表上滑渐显）
                ProgressiveTopBlur(
                    backdrop = playlistTopBackdrop,
                    totalHeight = statusBarHeight + 82.dp,
                    statusBarHeight = statusBarHeight,
                    modifier = Modifier.align(Alignment.TopCenter),
                    alphaProvider = { topBlurAlphaState.value }
                )

                // 吸顶过渡标题：Hero 标题进入过渡带后按 22sp -> 16sp 缩放并停靠于顶栏中央
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .align(Alignment.TopCenter)
                        .offset {
                            val currentY = heroTitleCenterY
                            val startY = dockCenterY + morphBandPx
                            val targetY = if (currentY <= startY) {
                                currentY.coerceAtLeast(dockCenterY)
                            } else {
                                startY
                            }
                            IntOffset(0, (targetY - 22.dp.toPx()).roundToInt())
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val scaleFactor = 16f / 22f // 标题从 Hero 22sp 缩放到顶栏 16sp 的目标比例
                    val dockedMaxTextWidth = ((maxWidth - 124.dp) / scaleFactor).coerceAtLeast(120.dp) // 扣减左右按钮宽度后的最大吸顶文本宽度
                    val layoutMaxWidth = minOf(maxWidth - 48.dp, dockedMaxTextWidth)
                    Text(
                        text = detail.displayTitle,
                        style = MiuixTheme.textStyles.title2.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color.White else PlaylistTextPrimary
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = layoutMaxWidth)
                            .graphicsLayer {
                                val currentY = heroTitleCenterY
                                val startY = dockCenterY + morphBandPx
                                val inMorph = currentY <= startY
                                val progress = if (inMorph) {
                                    ((startY - currentY) / morphBandPx).coerceIn(0f, 1f)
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

                // 左右液态玻璃操作按钮
                val buttonTint = if (isDark) Color.White else Color(0xFF111111)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalCutoutSafePadding()
                        .padding(top = statusBarHeight + 8.dp, start = 16.dp, end = 16.dp)
                        .align(Alignment.TopCenter)
                ) {
                    LiquidGlassCircleButton(
                        onClick = onClose,
                        backdrop = playlistTopBackdrop,
                        size = 38.dp, // 顶栏圆形按钮直径
                        isDarkSurface = isDark,
                        contentDescription = "返回",
                        modifier = Modifier.align(Alignment.CenterStart)
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = null,
                            tint = buttonTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    LiquidGlassCircleButton(
                        onClick = onOpenMoreMenu,
                        backdrop = playlistTopBackdrop,
                        size = 38.dp,
                        isDarkSurface = isDark,
                        contentDescription = "更多操作",
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        AppleMusicMoreIcon(
                            tint = buttonTint,
                            size = 20.dp
                        )
                    }
                }
            }
        }

        // 编辑模式顶部栏（包含操作按钮与全选栏）
        AnimatedVisibility(
            visible = isEditMode,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { -it / 2 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(180)),
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter).zIndex(5f)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                ProgressiveTopBlur(
                    backdrop = playlistTopBackdrop,
                    totalHeight = statusBarHeight + 122.dp,
                    statusBarHeight = statusBarHeight,
                    modifier = Modifier.align(Alignment.TopCenter),
                    // 编辑模式顶栏三层模糊半径（dp）
                    deepBlurRadius = 28.dp,
                    mediumBlurRadius = 15.dp,
                    shallowBlurRadius = 5.dp
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                Modifier.background(pageBaseColor.copy(alpha = 0.92f)) // Android 12 以下纯色半透明兜底遮罩
                            } else {
                                Modifier
                            }
                        )
                        .horizontalCutoutSafePadding()
                        .statusBarsPadding()
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val editTint = if (isDark) Color.White else PlaylistTextPrimary
                    LiquidGlassCircleButton(
                        onClick = onExitEditMode,
                        backdrop = playlistTopBackdrop,
                        size = 38.dp,
                        isDarkSurface = isDark,
                        contentDescription = "返回"
                    ) {
                        Icon(
                            imageVector = MiuixIcons.Back,
                            contentDescription = null,
                            tint = editTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = detail.displayTitle,
                        style = MiuixTheme.textStyles.headline1.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = editTint
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    LiquidGlassCircleButton(
                        onClick = { Toast.makeText(context, "搜索歌曲功能即将推出", Toast.LENGTH_SHORT).show() },
                        backdrop = playlistTopBackdrop,
                        size = 38.dp,
                        isDarkSurface = isDark,
                        contentDescription = "搜索"
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nav_search),
                            contentDescription = null,
                            tint = editTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    LiquidGlassCircleButton(
                        onClick = onOpenMoreMenu,
                        backdrop = playlistTopBackdrop,
                        size = 38.dp,
                        isDarkSurface = isDark,
                        contentDescription = "更多操作"
                    ) {
                        AppleMusicMoreIcon(
                            tint = editTint,
                            size = 20.dp
                        )
                    }
                }

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                Row(
                    modifier = Modifier
                        .then(if (isWideSingleColumn) Modifier.widthIn(max = wideContentMaxWidth) else Modifier)
                        .fillMaxWidth()
                        .height(44.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val allSelected = detail.tracks.isNotEmpty() && selectedTrackIds.size == detail.tracks.size
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSelectAll)
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectionCheckbox(
                            isSelected = allSelected,
                            isDark = isDark
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "全选",
                            style = MiuixTheme.textStyles.body1.copy(
                                fontSize = 15.sp,
                                color = if (isDark) Color.White else PlaylistTextPrimary
                            )
                        )
                    }

                    Text(
                        text = "完成",
                        style = MiuixTheme.textStyles.body1.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PlaylistDetailAccentColor
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExitEditMode)
                            .padding(vertical = 6.dp, horizontal = 8.dp)
                    )
                }
                }

                HorizontalDivider(
                    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f),
                    thickness = 0.5.dp
                )
            }
            }
        }

        // 编辑模式底部多选操作栏
        AnimatedVisibility(
            visible = isEditMode,
            enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(5f)
        ) {
            PlaylistEditBottomBar(
                selectedCount = selectedTrackIds.size,
                isDark = isDark,
                backgroundColor = pageBaseColor,
                onPlayNext = onPlayNextSelected,
                onAddToPlaylist = onAddToPlaylistSelected,
                onDownload = onDownloadSelected,
                onDelete = onDeleteSelected,
                canDelete = canReorder
            )
        }
    }
}

/**
 * 根据风格渲染对应的 Hero 区域
 */
@Composable
internal fun RenderPlaylistHero(
    style: PlaylistDetailStyle,
    detail: PlaylistDetail,
    dominantDarkColor: Color,
    onPlayAll: () -> Unit,
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    isDark: Boolean = true,
    expanded: Boolean = false,
    mediaOnly: Boolean = false,
    artworkHeight: androidx.compose.ui.unit.Dp? = null,
    useEdgeExtension: Boolean = false,
    wideArtworkSize: androidx.compose.ui.unit.Dp? = null,
    appleMusicCoverWidthFraction: Float? = null,
    isHeroAnimating: Boolean = true,
    isTransitioning: Boolean = false,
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
    val onTitlePositioned: ((LayoutCoordinates) -> Unit)? = if (onHeroTitleMetricsChanged != null) {
        { coords ->
            coordsHolder[1] = coords
            reportTitleMetrics()
        }
    } else {
        null
    }

    Box(
        Modifier
            .fillMaxWidth()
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
            .testTag("playlist_hero")
            .semantics { stateDescription = style.title }
    ) {
        when (style) {
            PlaylistDetailStyle.APPLE_MUSIC -> {
                PlaylistHeroAppleMusicSection(
                    detail = detail,
                    dominantDarkColor = dominantDarkColor,
                    isDark = isDark,
                    onPlayAll = onPlayAll,
                    coverWidthFraction = appleMusicCoverWidthFraction ?: if (expanded) 0.88f else 0.68f, // 分屏左栏、平板竖屏与紧凑单栏的大封面宽度占比
                    showControls = !mediaOnly,
                    titleAlphaProvider = titleAlphaProvider,
                    onTitlePositioned = onTitlePositioned,
                    onTitleLineCount = onTitleLineCount
                )
            }
            PlaylistDetailStyle.POSTER_WALL -> {
                PlaylistHeroPosterWallSection(
                    detail = detail,
                    dominantDarkColor = dominantDarkColor,
                    isDark = isDark,
                    onPlayAll = onPlayAll,
                    topInset = topInset,
                    showControls = !mediaOnly,
                    titleAlphaProvider = titleAlphaProvider,
                    onTitlePositioned = onTitlePositioned,
                    onTitleLineCount = onTitleLineCount
                )
            }
            PlaylistDetailStyle.DYNAMIC_POSTER_WALL -> {
                PlaylistHeroDynamicPosterWallSection(
                    detail = detail,
                    dominantDarkColor = dominantDarkColor,
                    isDark = isDark,
                    onPlayAll = onPlayAll,
                    topInset = topInset,
                    showControls = !mediaOnly,
                    artworkHeight = artworkHeight,
                    isAnimating = isHeroAnimating,
                    isTransitioning = isTransitioning,
                    titleAlphaProvider = titleAlphaProvider,
                    onTitlePositioned = onTitlePositioned,
                    onTitleLineCount = onTitleLineCount
                )
            }
            PlaylistDetailStyle.FULL_COVER -> {
                PlaylistHeroFullCoverSection(
                    detail = detail,
                    dominantDarkColor = dominantDarkColor,
                    isDark = isDark,
                    onPlayAll = onPlayAll,
                    topInset = topInset,
                    showControls = !mediaOnly,
                    artworkHeight = artworkHeight,
                    useEdgeExtension = useEdgeExtension,
                    wideArtworkSize = wideArtworkSize,
                    isTransitioning = isTransitioning,
                    titleAlphaProvider = titleAlphaProvider,
                    onTitlePositioned = onTitlePositioned,
                    onTitleLineCount = onTitleLineCount
                )
            }
        }
    }
}
