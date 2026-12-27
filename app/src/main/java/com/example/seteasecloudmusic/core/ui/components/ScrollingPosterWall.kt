package com.example.seteasecloudmusic.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlin.math.ceil

private val PosterCellFallbackColor = Color(0xFF26262E)
private const val PosterCellThumbPx = 280 // 海报墙单元格缩略图采样尺寸（px）

/** 旋转 30° 动态海报墙的几何网格参数，保证在任意纵长/正方形/宽幅横屏比例下均无四角露底。 */
@Immutable
internal data class PosterWallGridMetrics(
    val colWidth: Dp,
    val colCount: Int,
    val totalRepetitions: Int
)

internal fun computePosterWallGridMetrics(
    width: Dp,
    height: Dp,
    cycleCount: Int
): PosterWallGridMetrics {
    val safeW = width.value.coerceAtLeast(1f)
    val safeH = height.value.coerceAtLeast(1f)
    val safeCycle = cycleCount.coerceAtLeast(1)

    val shortSide = minOf(safeW, safeH)
    val colWidthVal = (shortSide * 0.42f).coerceIn(96f, 168f)

    // 30° 旋转外接包围盒：cos(30°) ≈ 0.8660254，sin(30°) = 0.5；额外留 0.5 列宽安全余量
    val requiredWidth = safeW * 0.8660254f + safeH * 0.5f + colWidthVal * 0.5f
    val rawCols = ceil(requiredWidth / colWidthVal).toInt().coerceAtLeast(5)
    val colCount = if (rawCols % 2 == 0) rawCols + 1 else rawCols

    val cycleHeightVal = colWidthVal * safeCycle
    val requiredHeight = safeW * 0.5f + safeH * 0.8660254f + colWidthVal * 0.5f
    // 奇偶列在 1 个周期内反向平移，需在中心对称可视区外多预留 2 个周期避免顶部/底部露空
    val totalRepetitions = (ceil(requiredHeight / cycleHeightVal).toInt() + 2).coerceAtLeast(3)

    return PosterWallGridMetrics(
        colWidth = colWidthVal.dp,
        colCount = colCount,
        totalRepetitions = totalRepetitions
    )
}

/**
 * 倾斜交替滚动的封面海报墙，支持页面不可见、退后台或按压卡片时暂停帧回调（零重组）。
 *
 * 将原有的 75 个 `Box` + 75 个 `AsyncImage` 合并为去重共享 `Painter`（≤20 个请求）与 5 列轻量 `Canvas`，
 * 大幅降低首帧组合节点数、Coil 并发解码及旋转离屏合成开销。
 */
@Composable
fun ScrollingPosterWall(
    covers: List<String>,
    modifier: Modifier = Modifier,
    isAnimating: Boolean = true,
    isPausedProvider: (() -> Boolean)? = null
) {
    if (covers.isEmpty()) return

    // 可暂停的滚动进度状态：页面切走、滑出视口或退后台时停止帧回调，恢复可见时从当前进度继续以避免跳变与后台空转
    val scrollProgressState = remember { mutableFloatStateOf(0f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLifecycleResumed by remember(lifecycleOwner) {
        lifecycleOwner.lifecycle.currentStateFlow.map { it.isAtLeast(Lifecycle.State.RESUMED) }
    }.collectAsState(initial = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))

    val shouldAnimate = isAnimating && LocalPageVisible.current && isLifecycleResumed
    LaunchedEffect(shouldAnimate) {
        if (!shouldAnimate) return@LaunchedEffect
        var lastFrameNanos = 0L
        // 单周期滚动时长（ns，64 秒；数值越小滚动越快）
        val cycleDurationNanos = 64_000_000_000.0
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (isPausedProvider?.invoke() == true) {
                    // 按压或回弹期间保持时间戳推进但不修改滚动状态，避免触发外层离屏圆角缓冲每帧重绘
                    lastFrameNanos = frameNanos
                } else {
                    if (lastFrameNanos != 0L) {
                        // 单帧时间步长上限 100ms，防止切后台恢复时大幅跳帧
                        val dtNanos = (frameNanos - lastFrameNanos).coerceIn(0L, 100_000_000L)
                        scrollProgressState.floatValue =
                            (scrollProgressState.floatValue + (dtNanos / cycleDurationNanos).toFloat()) % 1f
                    }
                    lastFrameNanos = frameNanos
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.clipToBounds()
    ) {
        val context = LocalContext.current
        val density = LocalDensity.current
        // 限制去重封面池最多 20 张，确保多列宽幅海报墙复用同一批 Painter、不增加解码开销
        val distinctCovers = remember(covers) { covers.distinct().take(20) }

        // 单列周期限制 4~5 张封面以控制并发图片解码数量
        val cycleCount = remember(distinctCovers) {
            maxOf(distinctCovers.size / 3, 4).coerceAtMost(5)
        }

        // 按短边比例决定单格尺寸，并按 30° 旋转外接包围盒自适应列数与垂直循环组数，
        // 避免平板竖屏宽幅横条格子过大，或平板横屏纵幅海报墙四角露底
        val gridMetrics = computePosterWallGridMetrics(
            width = maxWidth,
            height = maxHeight,
            cycleCount = cycleCount
        )
        val colWidth = gridMetrics.colWidth
        val colCount = gridMetrics.colCount
        val totalRepetitions = gridMetrics.totalRepetitions

        val cycleHeight = colWidth * cycleCount
        val cycleHeightPx = with(density) { cycleHeight.toPx() }

        val totalRows = cycleCount * totalRepetitions
        val canvasWidth = colWidth * colCount
        val canvasHeight = colWidth * totalRows

        val columnUrlsList = remember(distinctCovers, cycleCount, colCount) {
            List(colCount) { colIndex ->
                if (distinctCovers.isEmpty()) emptyList()
                else {
                    val count = distinctCovers.size
                    List(cycleCount) { i ->
                        val index = (colIndex * cycleCount + i) % count
                        distinctCovers[index].toCoverThumbnailUrl(PosterCellThumbPx)
                    }
                }
            }
        }

        val uniqueUrls = remember(columnUrlsList) {
            columnUrlsList.flatten().distinct()
        }

        val paintersByUrl = buildMap(uniqueUrls.size) {
            uniqueUrls.forEach { url ->
                key(url) {
                    val request = remember(context, url) {
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(PosterCellThumbPx, PosterCellThumbPx)
                            // 关闭 crossfade 渐变，避免大量小格并发加载时产生额外 alpha 混合开销
                            .crossfade(false)
                            .build()
                    }
                    put(url, rememberAsyncImagePainter(model = request, contentScale = ContentScale.Crop))
                }
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .wrapContentSize(unbounded = true, align = Alignment.Center)
                    .requiredSize(width = canvasWidth, height = canvasHeight)
                    .graphicsLayer {
                        // 海报墙整体顺时针旋转角度（度）
                        rotationZ = 30f
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    repeat(colCount) { colIndex ->
                        val columnUrls = columnUrlsList[colIndex]
                        val columnPainters = columnUrls.map { paintersByUrl[it] }

                        // 5 列交替滚动（倾斜方向为右上到左下）：
                        // colIndex 1（左侧列）和 colIndex 3（右侧列）沿列往左下滚动
                        // colIndex 2（中间列）沿列往右上滚动
                        // 外侧两列（colIndex 0、4）配合交替
                        val isScrollingDown = (colIndex % 2 == 1)

                        Canvas(
                            modifier = Modifier
                                .requiredWidth(colWidth)
                                .requiredHeight(canvasHeight)
                                .graphicsLayer {
                                    val scrollProgress = scrollProgressState.floatValue
                                    translationY = if (isScrollingDown) {
                                        (scrollProgress - 1f) * cycleHeightPx
                                    } else {
                                        -scrollProgress * cycleHeightPx
                                    }
                                }
                        ) {
                            drawRect(color = PosterCellFallbackColor)
                            val cellPx = size.width
                            if (cellPx <= 0f || columnPainters.isEmpty()) return@Canvas

                            var rowIndex = 0
                            repeat(totalRepetitions) {
                                columnPainters.forEach { painter ->
                                    if (painter != null) {
                                        val topY = rowIndex * cellPx
                                        val intrinsic = painter.intrinsicSize
                                        if (intrinsic.isSpecified && intrinsic.width > 0f && intrinsic.height > 0f) {
                                            val scale = maxOf(cellPx / intrinsic.width, cellPx / intrinsic.height)
                                            val drawW = intrinsic.width * scale
                                            val drawH = intrinsic.height * scale
                                            val dx = (cellPx - drawW) * 0.5f
                                            val dy = topY + (cellPx - drawH) * 0.5f
                                            clipRect(
                                                left = 0f,
                                                top = topY,
                                                right = cellPx,
                                                bottom = topY + cellPx
                                            ) {
                                                translate(left = dx, top = dy) {
                                                    with(painter) {
                                                        draw(size = Size(drawW, drawH))
                                                    }
                                                }
                                            }
                                        } else {
                                            translate(left = 0f, top = topY) {
                                                with(painter) {
                                                    draw(size = Size(cellPx, cellPx))
                                                }
                                            }
                                        }
                                    }
                                    rowIndex++
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
