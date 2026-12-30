package com.example.seteasecloudmusic.feature.mine.presentation

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.example.seteasecloudmusic.core.ui.components.ScrollingPosterWall
import com.example.seteasecloudmusic.feature.mine.domain.model.PlaylistDetail
import com.example.seteasecloudmusic.core.ui.components.AppleMusicPlayTriangleIcon
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawPlainBackdrop
import com.kyant.backdrop.effects.blur

// 播放胶囊按钮强调色
private val PlaylistAccentColor = Color(0xFFFA233B)

// 全屏封面底部边缘模糊遮罩（在 68%~100% 高度区间内过渡到不透明模糊）
private val BottomEdgeBlurMask = Brush.verticalGradient(
    0.00f to Color.Transparent,
    0.68f to Color.Transparent,
    0.80f to Color.Black.copy(alpha = 0.65f),
    0.88f to Color.Black,
    1.00f to Color.Black
)

/** 歌单展示标题（将后缀型喜欢的音乐歌单统一规范为「我喜欢的音乐」）。 */
val PlaylistDetail.displayTitle: String
    get() = if (name.endsWith("喜欢的音乐")) "我喜欢的音乐" else name

/**
 * 风格 1：大封面墙（居中大封面立体投影、主标题与圆角三角胶囊播放键）。
 */
@Composable
fun PlaylistHeroAppleMusicSection(
    detail: PlaylistDetail,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    dominantDarkColor: Color = AppTheme.colors.background,
    isDark: Boolean = true,
    coverWidthFraction: Float = 0.68f,
    showArtwork: Boolean = true,
    showControls: Boolean = true,
    titleAlphaProvider: () -> Float = { 1f },
    onTitlePositioned: ((LayoutCoordinates) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null
) {
    val totalCount = detail.trackCount.coerceAtLeast(detail.tracks.size)
    // 将微调占位色预混合到当前页面不透明底色，避免半透明容器在封面加载前透出硬件投影的内圈镂空网格
    val artworkPlaceholderColor = remember(dominantDarkColor, isDark) {
        val overlay = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
        overlay.compositeOver(dominantDarkColor.copy(alpha = 1f))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 居中大正方形封面与立体投影
        if (showArtwork) Box(
            modifier = Modifier
                .fillMaxWidth(coverWidthFraction)
                .aspectRatio(1f)
                .shadow(
                    elevation = 26.dp, // 封面投影高度（dp）
                    shape = RoundedCornerShape(18.dp), // 封面圆角半径
                    clip = false,
                    spotColor = Color.Black.copy(alpha = 0.72f),
                    ambientColor = Color.Black.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(artworkPlaceholderColor),
            contentAlignment = Alignment.Center
        ) {
            if (!detail.coverUrl.isNullOrBlank()) {
                val thumbPx = if (coverWidthFraction >= 0.85f) 720 else 480
                AsyncImage(
                    model = detail.coverUrl.toCoverThumbnailUrl(thumbPx), // 大封面采样尺寸（px）
                    contentDescription = detail.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                CoverPlaceholderBox()
            }
        }

        if (!showControls) return@Column

        Spacer(modifier = Modifier.height(18.dp))

        PlaylistHeroTitleAndPlayButton(
            detail = detail,
            totalCount = totalCount,
            isDark = isDark,
            onPlayAll = onPlayAll,
            titleAlphaProvider = titleAlphaProvider,
            onTitlePositioned = onTitlePositioned,
            onTitleLineCount = onTitleLineCount,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 风格 2：静态海报墙（4x4 多封面拼贴网格，底缘向下外延柔光模糊至标题与播放键区域，不遮挡海报主体）。
 */
@Composable
fun PlaylistHeroPosterWallSection(
    detail: PlaylistDetail,
    dominantDarkColor: Color,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    isDark: Boolean = true,
    showControls: Boolean = true,
    titleAlphaProvider: () -> Float = { 1f },
    onTitlePositioned: ((LayoutCoordinates) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null
) {
    val wallCovers = remember(detail) {
        val tracksCovers = detail.tracks.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }
        if (tracksCovers.isNotEmpty()) tracksCovers else listOfNotNull(detail.coverUrl)
    }
    val totalCount = detail.trackCount.coerceAtLeast(detail.tracks.size)
    val maskColor = dominantDarkColor
    val effectiveDark = isDark && maskColor.luminance() < 0.7f
    val posterShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    val extensionHeight = 128.dp
    val supportsDownwardBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val maskColorState = rememberUpdatedState(maskColor)
    val posterBackdrop = rememberLayerBackdrop {
        drawRect(maskColorState.value)
        drawContent()
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 4x4 网格真实高度 = 宽度 + 3 条 1dp 横向分割线
        val gridHeight = maxWidth + 3.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeight + extensionHeight)
                .align(Alignment.TopCenter)
                .then(
                    if (topInset > 0.dp) Modifier.clipToBounds() else Modifier.clip(posterShape)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (supportsDownwardBlur) Modifier.layerBackdrop(posterBackdrop) else Modifier)
            ) {
                // 底层：向下外延镜像带（向上延伸 16dp 完整垫在底缘羽化区之下，彻底杜绝底色从羽化缝透出形成白带）
                if (supportsDownwardBlur) {
                    PosterGridMirroredExtensionStrip(
                        covers = wallCovers,
                        dominantDarkColor = dominantDarkColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(extensionHeight + 16.dp)
                            .align(Alignment.TopCenter)
                            .offset(y = gridHeight - 16.dp)
                            .blur(6.dp, BlurredEdgeTreatment.Rectangle)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(extensionHeight + 2.dp)
                            .align(Alignment.TopCenter)
                            .offset(y = gridHeight - 2.dp)
                            .background(maskColor)
                    )
                }

                // 顶层：完整清晰的 4x4 网格，仅在最底缘 8dp（始终完全覆盖在底层镜像带之上）做微羽化无缝融合
                PosterCoverGrid(
                    covers = wallCovers,
                    dominantDarkColor = dominantDarkColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .then(
                            if (supportsDownwardBlur) {
                                Modifier
                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        val featherPx = 8.dp.toPx()
                                        val startY = (size.height - featherPx).coerceAtLeast(0f)
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0f to Color.Black,
                                                1f to Color.Transparent,
                                                startY = startY,
                                                endY = size.height
                                            ),
                                            topLeft = Offset(0f, startY),
                                            size = Size(size.width, size.height - startY),
                                            blendMode = BlendMode.DstIn
                                        )
                                    }
                            } else {
                                Modifier
                            }
                        )
                )
            }

            if (supportsDownwardBlur) {
                DownwardBlurExtensionOverlay(
                    backdrop = posterBackdrop,
                    maskColor = maskColor,
                    extensionHeight = extensionHeight,
                    enableBlur = true,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            } else {
                // Android 10-11 无实时模糊兜底：仅做轻度底缘接缝淡出
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = gridHeight - 24.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                1f to maskColor
                            )
                        )
                )
            }
        }

        if (showControls) {
            PlaylistHeroTitleAndPlayButton(
                detail = detail,
                totalCount = totalCount,
                isDark = effectiveDark,
                onPlayAll = onPlayAll,
                titleAlphaProvider = titleAlphaProvider,
                onTitlePositioned = onTitlePositioned,
                onTitleLineCount = onTitleLineCount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = gridHeight + 12.dp, bottom = 6.dp)
            )
        }
    }
}

/**
 * 风格 3：动态海报墙（30° 倾斜交替多列滚动封面墙，底缘向下实时外延柔光模糊至标题与播放键区域，不遮挡海报主体）。
 */
@Composable
fun PlaylistHeroDynamicPosterWallSection(
    detail: PlaylistDetail,
    dominantDarkColor: Color,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    isDark: Boolean = true,
    showControls: Boolean = true,
    artworkHeight: Dp? = null,
    isAnimating: Boolean = true,
    isTransitioning: Boolean = false,
    titleAlphaProvider: () -> Float = { 1f },
    onTitlePositioned: ((LayoutCoordinates) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null
) {
    val wallCovers = remember(detail) {
        val tracksCovers = detail.tracks.mapNotNull { it.coverUrl?.takeIf(String::isNotBlank) }
        if (tracksCovers.isNotEmpty()) tracksCovers else listOfNotNull(detail.coverUrl)
    }
    val totalCount = detail.trackCount.coerceAtLeast(detail.tracks.size)
    val maskColor = dominantDarkColor
    // 结合背景亮度判断前景色，避免浅色取色背景上出现低对比度白字
    val effectiveDark = isDark && maskColor.luminance() < 0.7f
    val artworkShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    val extensionHeight = 128.dp
    val maskColorState = rememberUpdatedState(maskColor)
    val wallBackdrop = rememberLayerBackdrop {
        drawRect(maskColorState.value)
        drawContent()
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 动态海报墙主体清晰区高度：顶格模式按 ~1:1 比例（350dp+状态栏），非顶格卡片模式按容器宽度等比 1:1
        val artworkBoxHeight = artworkHeight
            ?: if (topInset > 0.dp) 350.dp + topInset else maxWidth.coerceIn(300.dp, 540.dp)
        val totalWallHeight = artworkBoxHeight + extensionHeight

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalWallHeight)
                .align(Alignment.TopCenter)
                .then(
                    if (topInset > 0.dp) Modifier.clipToBounds() else Modifier.clip(artworkShape)
                )
        ) {
            ScrollingPosterWall(
                covers = wallCovers,
                isAnimating = isAnimating,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!isTransitioning) Modifier.layerBackdrop(wallBackdrop) else Modifier)
            )

            DownwardBlurExtensionOverlay(
                backdrop = wallBackdrop,
                maskColor = maskColor,
                extensionHeight = extensionHeight,
                enableBlur = !isTransitioning,
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            TopProtectionScrim(topInset = topInset)
        }

        if (showControls) {
            // 标题与播放按钮落在主体底缘下方 12dp 的向外模糊过渡区，完全不遮挡海报主体
            PlaylistHeroTitleAndPlayButton(
                detail = detail,
                totalCount = totalCount,
                isDark = effectiveDark,
                onPlayAll = onPlayAll,
                titleAlphaProvider = titleAlphaProvider,
                onTitlePositioned = onTitlePositioned,
                onTitleLineCount = onTitleLineCount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = artworkBoxHeight + 12.dp, bottom = 6.dp)
            )
        }
    }
}

/**
 * 风格 4：全屏封面（顶部全宽封面，底部通过渐变融入取色背景，保留歌单名与播放键）。
 */
@Composable
fun PlaylistHeroFullCoverSection(
    detail: PlaylistDetail,
    dominantDarkColor: Color,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    isDark: Boolean = true,
    showControls: Boolean = true,
    artworkHeight: Dp? = null,
    useEdgeExtension: Boolean = false,
    wideArtworkSize: Dp? = null,
    isTransitioning: Boolean = false,
    titleAlphaProvider: () -> Float = { 1f },
    onTitlePositioned: ((LayoutCoordinates) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null
) {
    val effectiveCoverUrl = remember(detail.coverUrl, detail.tracks) {
        detail.coverUrl?.takeIf { it.isNotBlank() }
            ?: detail.tracks.firstOrNull { !it.coverUrl.isNullOrBlank() }?.coverUrl
    }
    val totalCount = detail.trackCount.coerceAtLeast(detail.tracks.size)
    val maskColor = dominantDarkColor
    val effectiveDark = isDark && maskColor.luminance() < 0.7f

    // 无损向外延展模式：
    // - 平板竖屏（wideArtworkSize != null）：原图 1:1 居中限宽完整展示，向左/右/下三侧无损延展柔和氛围；
    // - 手机竖屏（wideArtworkSize == null）：原图 1:1 顶格全宽完整展示，向下无损延展柔和氛围至标题与播放键区。
    if (useEdgeExtension) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val metrics = if (wideArtworkSize != null) {
                computePortraitWideFullCoverMetrics(
                    containerWidth = maxWidth,
                    artworkSize = wideArtworkSize,
                    bottomExtensionHeight = 148.dp
                )
            } else {
                computePhonePortraitFullCoverMetrics(
                    containerWidth = maxWidth,
                    bottomExtensionHeight = 136.dp
                )
            }
            val totalBackdropHeight = metrics.artworkSize + metrics.bottomSpread
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(totalBackdropHeight)
                    .align(Alignment.TopCenter)
            ) {
                EdgeExtendedArtwork(
                    coverUrl = effectiveCoverUrl,
                    metrics = metrics,
                    backgroundColor = maskColor,
                    isDark = effectiveDark,
                    topProtectionInset = topInset,
                    contentDescription = detail.name
                )
            }
            if (showControls) {
                PlaylistHeroTitleAndPlayButton(
                    detail = detail,
                    totalCount = totalCount,
                    isDark = effectiveDark,
                    onPlayAll = onPlayAll,
                    titleAlphaProvider = titleAlphaProvider,
                    onTitlePositioned = onTitlePositioned,
                    onTitleLineCount = onTitleLineCount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = metrics.artworkSize + 12.dp, bottom = 6.dp)
                )
            }
        }
        return
    }

    val artworkShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    val smoothScrimBrush = remember(maskColor) {
        buildSmoothHeroScrimBrush(maskColor)
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // 全屏封面默认高度（沉浸顶栏模式 380dp + 状态栏，非全宽卡片模式按宽度等比 1:1）
        val artworkBoxHeight = artworkHeight
            ?: if (topInset > 0.dp) 380.dp + topInset else maxWidth.coerceIn(300.dp, 500.dp)
        // 顶部全宽封面容器（底部留白 8dp 配合遮罩下延，避免弹性缩放时露出底边接缝）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(artworkBoxHeight)
                .align(Alignment.TopCenter)
                .background(maskColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 8.dp)
                    .then(
                        if (topInset > 0.dp) Modifier.clipToBounds() else Modifier.clip(artworkShape)
                    )
            ) {
                if (!effectiveCoverUrl.isNullOrBlank()) {
                    val modelUrl = effectiveCoverUrl.toCoverThumbnailUrl(720) // 全屏封面采样尺寸（px）
                    AsyncImage(
                        model = modelUrl,
                        contentDescription = detail.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )

                    if (!isTransitioning && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        AsyncImage(
                            model = modelUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .blur(10.dp, BlurredEdgeTreatment.Rectangle) // 底部边缘模糊半径（仅 Android 12+）
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    drawRect(brush = BottomEdgeBlurMask, blendMode = BlendMode.DstIn)
                                }
                        )
                    }
                } else {
                    CoverPlaceholderBox()
                }

                TopProtectionScrim(topInset = topInset)
            }

            // 底部 smoothstep 曲线垂直渐变遮罩（下延 4dp 覆盖容器底边）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset(y = 4.dp)
                    .background(brush = smoothScrimBrush)
            )
        }

        if (showControls) {
            val contentTopPadding = (artworkBoxHeight - 58.dp)
                .coerceAtLeast(if (topInset > 0.dp) topInset + 160.dp else 180.dp)
            PlaylistHeroTitleAndPlayButton(
                detail = detail,
                totalCount = totalCount,
                isDark = effectiveDark,
                onPlayAll = onPlayAll,
                titleAlphaProvider = titleAlphaProvider,
                onTitlePositioned = onTitlePositioned,
                onTitleLineCount = onTitleLineCount,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = contentTopPadding, bottom = 6.dp)
            )
        }
    }
}

/** 歌单 Hero 标题与全曲播放胶囊按钮。 */
@Composable
internal fun PlaylistHeroTitleAndPlayButton(
    detail: PlaylistDetail,
    totalCount: Int,
    isDark: Boolean,
    onPlayAll: () -> Unit,
    titleAlphaProvider: () -> Float = { 1f },
    onTitlePositioned: ((LayoutCoordinates) -> Unit)? = null,
    onTitleLineCount: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = detail.displayTitle,
            style = MiuixTheme.textStyles.title2.copy(
                fontSize = 22.sp, // Hero 标题字号（吸顶后缩放到 16sp）
                fontWeight = FontWeight.Bold,
                color = if (isDark) Color.White else Color(0xFF111111)
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = if (onTitleLineCount != null) {
                { result -> onTitleLineCount(result.lineCount) }
            } else {
                null
            },
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .graphicsLayer { alpha = titleAlphaProvider() }
                .let { base ->
                    if (onTitlePositioned != null) base.onGloballyPositioned(onTitlePositioned) else base
                }
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            onClick = onPlayAll,
            enabled = totalCount > 0,
            shape = RoundedCornerShape(24.dp),
            color = PlaylistAccentColor,
            border = null,
            shadowElevation = 2.dp,
            modifier = Modifier.height(48.dp) // 播放胶囊按钮高度
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 38.dp), // 播放按钮左右内边距
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                AppleMusicPlayTriangleIcon(
                    tint = Color.White,
                    size = 15.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "播放",
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
            }
        }
    }
}

/**
 * 海报墙底部向外延伸的三档渐进模糊与五次平滑融色层：
 * - 从海报底缘上方 32dp 开始以 6dp → 14dp → 22dp 连续级联虚化，平滑过渡零突兀、无泛光；
 * - 色彩按五次平滑曲线向下方延展融入背景色，上/左/右不外延。
 */
@Composable
private fun DownwardBlurExtensionOverlay(
    backdrop: Backdrop,
    maskColor: Color,
    extensionHeight: Dp,
    enableBlur: Boolean,
    modifier: Modifier = Modifier
) {
    val seamOverlap = 32.dp
    val totalHeight = extensionHeight + seamOverlap
    val seamFraction = (seamOverlap / totalHeight).coerceIn(0.12f, 0.30f)

    // 三档轻→中→深级联模糊，拉宽过渡带避免从清晰突变到重模糊产生泛光与断层
    val shallowBlurMask = remember(seamFraction) {
        buildQuinticAlphaMaskBrush(startPos = 0f, endPos = (seamFraction + 0.02f).coerceAtMost(0.32f))
    }
    val mediumBlurMask = remember(seamFraction) {
        buildQuinticAlphaMaskBrush(
            startPos = (seamFraction * 0.5f).coerceAtLeast(0f),
            endPos = (seamFraction + 0.14f).coerceAtMost(0.45f)
        )
    }
    val deepBlurMask = remember(seamFraction) {
        buildQuinticAlphaMaskBrush(
            startPos = (seamFraction + 0.02f).coerceAtMost(0.35f),
            endPos = (seamFraction + 0.36f).coerceAtMost(0.72f)
        )
    }
    val colorFadeBrush = remember(maskColor, seamFraction) {
        buildQuinticDownwardScrimBrush(
            targetColor = maskColor,
            startPos = (seamFraction * 0.5f).coerceAtLeast(0f),
            endPos = 0.96f
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        if (enableBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = shallowBlurMask, blendMode = BlendMode.DstIn)
                    }
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(6.dp.toPx(), TileMode.Clamp) }
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = mediumBlurMask, blendMode = BlendMode.DstIn)
                    }
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(14.dp.toPx(), TileMode.Clamp) }
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = deepBlurMask, blendMode = BlendMode.DstIn)
                    }
                    .drawPlainBackdrop(
                        backdrop = backdrop,
                        shape = { RectangleShape },
                        effects = { blur(22.dp.toPx(), TileMode.Clamp) }
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(brush = colorFadeBrush)
        )
    }
}

private fun buildQuinticAlphaMaskBrush(startPos: Float, endPos: Float): Brush {
    val steps = 10
    val stops = Array(steps + 2) { idx ->
        when (idx) {
            0 -> 0f to Color.Transparent
            steps + 1 -> 1f to Color.Black
            else -> {
                val t = (idx - 1).toFloat() / (steps - 1).toFloat()
                val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
                val pos = startPos + (endPos - startPos) * t
                pos to Color.Black.copy(alpha = eased)
            }
        }
    }
    return Brush.verticalGradient(colorStops = stops)
}

private fun buildQuinticDownwardScrimBrush(targetColor: Color, startPos: Float, endPos: Float): Brush {
    val steps = 12
    val stops = Array(steps + 2) { idx ->
        when (idx) {
            0 -> 0f to Color.Transparent
            steps + 1 -> 1f to targetColor
            else -> {
                val t = (idx - 1).toFloat() / (steps - 1).toFloat()
                val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
                val pos = startPos + (endPos - startPos) * t
                pos to targetColor.copy(alpha = eased)
            }
        }
    }
    return Brush.verticalGradient(colorStops = stops)
}

/** 静态海报墙底部的垂直镜像外延素材带（第 4 行上下翻转 + 第 3 行补足高度，无网格线，供向下渐进模糊层采样）。 */
@Composable
private fun PosterGridMirroredExtensionStrip(
    covers: List<String>,
    dominantDarkColor: Color,
    modifier: Modifier = Modifier
) {
    val row4Urls = remember(covers) {
        List(4) { col ->
            val idx = 12 + col
            if (covers.isNotEmpty()) covers[idx % covers.size].toCoverThumbnailUrl(180) else null
        }
    }
    val row3Urls = remember(covers) {
        List(4) { col ->
            val idx = 8 + col
            if (covers.isNotEmpty()) covers[idx % covers.size].toCoverThumbnailUrl(180) else null
        }
    }

    Box(modifier = modifier.clipToBounds()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 第 4 行垂直镜像，紧贴网格底缘实现四列像素级色彩无缝续接
            Row(modifier = Modifier.fillMaxWidth()) {
                row4Urls.forEach { url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(dominantDarkColor.copy(alpha = 0.25f))
                    ) {
                        if (!url.isNullOrBlank()) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    // 微微放大裁去封面自带的 1~2px 白边，避免镜像衔接时放大成横白线
                                    .graphicsLayer {
                                        scaleX = 1.06f
                                        scaleY = -1.08f
                                    },
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
            // 窄屏下当单行高小于外延高度时，用第 3 行自然补齐底部区域
            Row(modifier = Modifier.fillMaxWidth()) {
                row3Urls.forEach { url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(dominantDarkColor.copy(alpha = 0.25f))
                    ) {
                        if (!url.isNullOrBlank()) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 顶部状态栏与操作按钮区域的半透明暗角保护遮罩。 */
@Composable
private fun TopProtectionScrim(topInset: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(topInset + 72.dp) // 顶部暗角遮罩高度（状态栏高度 + 72dp）
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Black.copy(alpha = 0.22f), // 顶部暗角最大透明度
                    1.0f to Color.Transparent
                )
            )
    )
}

@Composable
internal fun CoverPlaceholderBox() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF28364A), Color(0xFF161F2E))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = MiuixIcons.Music,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(68.dp)
        )
    }
}

/** 构建从 62% 到 92% 高度按 smoothstep 曲线过渡至目标背景色的垂直渐变画刷。 */
private fun buildSmoothHeroScrimBrush(targetColor: Color): Brush {
    val startPos = 0.62f // 遮罩渐变起始位置（占封面高度比例）
    val endPos = 0.92f // 遮罩达到完全不透明的位置比例
    val steps = 12 // smoothstep 分段采样数（越大过渡越平滑）
    val stops = Array(steps + 2) { index ->
        when (index) {
            0 -> 0.00f to Color.Transparent
            steps + 1 -> 1.00f to targetColor
            else -> {
                val t = (index - 1).toFloat() / (steps - 1).toFloat()
                val eased = t * t * (3f - 2f * t)
                val pos = startPos + (endPos - startPos) * t
                pos to targetColor.copy(alpha = eased)
            }
        }
    }
    return Brush.verticalGradient(colorStops = stops)
}

/**
 * 4x4 拼贴封面网格（1:1 正方形单元格与主题适配网格线）。
 */
@Composable
private fun PosterCoverGrid(
    covers: List<String>,
    dominantDarkColor: Color,
    modifier: Modifier = Modifier
) {
    val displayItems = remember(covers) {
        val total = 16
        List(total) { index ->
            if (covers.isNotEmpty()) covers[index % covers.size].toCoverThumbnailUrl(180) else null // 单格缩略图采样尺寸（px）
        }
    }
    val gridLineColor = if (AppTheme.isDark) Color(0xFF1C1C1E) else Color.White

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
    ) {
        repeat(4) { rowIndex ->
            if (rowIndex > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(gridLineColor)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth()
            ) {
                repeat(4) { colIndex ->
                    val itemIndex = rowIndex * 4 + colIndex
                    val url = displayItems.getOrNull(itemIndex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clipToBounds()
                            .background(dominantDarkColor.copy(alpha = 0.20f))
                            .drawWithContent {
                                drawContent()
                                // 列间 1dp 竖向分割线（前 3 列右侧通高绘制，由外层底缘羽化与渐进模糊自然柔化收尾）
                                if (colIndex < 3) {
                                    val strokePx = 1.dp.toPx()
                                    drawLine(
                                        color = gridLineColor,
                                        start = Offset(size.width - strokePx / 2, 0f),
                                        end = Offset(size.width - strokePx / 2, size.height),
                                        strokeWidth = strokePx
                                    )
                                }
                            }
                    ) {
                        if (!url.isNullOrBlank()) {
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}
