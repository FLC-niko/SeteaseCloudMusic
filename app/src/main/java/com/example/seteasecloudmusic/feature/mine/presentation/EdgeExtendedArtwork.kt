package com.example.seteasecloudmusic.feature.mine.presentation

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.seteasecloudmusic.core.common.toCoverThumbnailUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 封面边缘外延几何参数：完整保留原图在矩形内的构图与尺寸，仅向启用方向延展新的柔和氛围区域。
 */
@Immutable
internal data class ExtendedArtworkMetrics(
    val artworkLeft: Dp,
    val artworkTop: Dp,
    val artworkSize: Dp,
    val extendLeft: Boolean,
    val extendTop: Boolean,
    val extendRight: Boolean,
    val extendBottom: Boolean,
    val leftSpread: Dp = 0.dp,
    val topSpread: Dp = 0.dp,
    val rightSpread: Dp = 0.dp,
    val bottomSpread: Dp = 0.dp
)

/** 计算平板横屏双栏模式下左上角贴顶贴左的全屏封面外延几何。 */
internal fun computeSplitFullCoverMetrics(
    containerWidth: Dp,
    containerHeight: Dp,
    bottomInset: Dp,
    primaryFraction: Float = 0.44f,
    paneGap: Dp = 24.dp
): ExtendedArtworkMetrics {
    val leftPaneWidth = ((containerWidth - paneGap) * primaryFraction).coerceAtLeast(240.dp)
    // 预留底部标题、播放按钮与悬浮底栏空间，保证一屏内封面与控制区均衡呈现
    val maxHeightDrivenSize = (containerHeight - bottomInset - 156.dp).coerceAtLeast(260.dp)
    val artworkSize = minOf(leftPaneWidth, maxHeightDrivenSize, 520.dp)
    val remainingRight = (containerWidth - artworkSize).coerceAtLeast(0.dp)
    val remainingBottom = (containerHeight - artworkSize).coerceAtLeast(0.dp)
    return ExtendedArtworkMetrics(
        artworkLeft = 0.dp,
        artworkTop = 0.dp,
        artworkSize = artworkSize,
        extendLeft = false,
        extendTop = false,
        extendRight = true,
        extendBottom = true,
        // 宽范围柔和扩散，避免在分栏区形成收口过急的暗块轮廓
        rightSpread = (remainingRight * 0.96f).coerceIn(320.dp, 580.dp),
        bottomSpread = (remainingBottom * 1.15f).coerceIn(220.dp, 380.dp)
    )
}

/** 计算平板竖屏居中限宽模式下全屏封面的外延几何（居中原图不撑胖，向左、向右、向下自然延展）。 */
internal fun computePortraitWideFullCoverMetrics(
    containerWidth: Dp,
    artworkSize: Dp = 528.dp,
    bottomExtensionHeight: Dp = 148.dp
): ExtendedArtworkMetrics {
    val clampedArtwork = minOf(artworkSize, (containerWidth - 64.dp).coerceAtLeast(300.dp))
    val sideSpace = ((containerWidth - clampedArtwork) / 2f).coerceAtLeast(0.dp)
    // 左右延展略超屏幕边缘，避免在两侧留白中间形成截断的暗色圆角矩形框
    val wideSideSpread = (sideSpace * 1.55f).coerceIn(160.dp, 380.dp)
    return ExtendedArtworkMetrics(
        artworkLeft = sideSpace,
        artworkTop = 0.dp,
        artworkSize = clampedArtwork,
        extendLeft = sideSpace > 1.dp,
        extendTop = false,
        extendRight = sideSpace > 1.dp,
        extendBottom = true,
        leftSpread = wideSideSpread,
        rightSpread = wideSideSpread,
        bottomSpread = bottomExtensionHeight.coerceAtLeast(136.dp)
    )
}

/** 计算手机竖屏全宽模式下全屏封面的外延几何（1:1 顶格全宽原图，仅向下无损延展柔和氛围至标题与播放键区）。 */
internal fun computePhonePortraitFullCoverMetrics(
    containerWidth: Dp,
    bottomExtensionHeight: Dp = 136.dp
): ExtendedArtworkMetrics = ExtendedArtworkMetrics(
    artworkLeft = 0.dp,
    artworkTop = 0.dp,
    artworkSize = containerWidth.coerceAtLeast(240.dp),
    extendLeft = false,
    extendTop = false,
    extendRight = false,
    extendBottom = true,
    bottomSpread = bottomExtensionHeight.coerceAtLeast(120.dp)
)

/**
 * 镜像扩边并预模糊后的双档外延纹理（[softBlur] 像素严格对齐原图且四周各含 50% 镜像扩边，
 * [ambientBlur] 为大幅柔和雾化层，彻底杜绝 1D clamp 拉丝条纹）。
 */
@Immutable
private data class PreparedExtensionBitmaps(
    val softBlur: Bitmap,
    val ambientBlur: Bitmap
)

// Android 13+ AGSL 无条纹、无矩形框渐进外延着色器：
// 1. 采样带 50% 镜像扩边的二维柔和纹理（杜绝 1D 夹取造成的水平/垂直拉丝条纹）；
// 2. 使用可分离五次平滑曲线（一阶与二阶导数在边缘处均为 0），消除马赫带与圆角矩形轮廓。
private const val EDGE_EXTENSION_AGSL = """
uniform shader softBlur;
uniform shader ambientBlur;
uniform float4 artworkRect; // (left, top, right, bottom) in px
uniform float4 spreads;     // (left, top, right, bottom) spread in px; <= 0 disables that side
uniform float4 bgColor;     // target background color
uniform float2 softSize;    // softBlur bitmap size in px
uniform float2 ambientSize; // ambientBlur bitmap size in px
uniform float maxRightOpacity;

float smootherstep(float edge0, float edge1, float x) {
    float t = clamp((x - edge0) / max(edge1 - edge0, 0.0001), 0.0, 1.0);
    return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
}

// 对纹理坐标小数部分做三次平滑，消除低分辨率纹理放大后的双线性网格折痕
float2 smoothSampleCoord(float2 coord, float2 texSize) {
    float2 clamped = clamp(coord, float2(0.5), texSize - float2(0.5));
    float2 p = clamped - float2(0.5);
    float2 i = floor(p);
    float2 f = p - i;
    f = f * f * (3.0 - 2.0 * f);
    return i + f + float2(0.5);
}

half4 main(float2 fragCoord) {
    float left = artworkRect.x;
    float top = artworkRect.y;
    float right = artworkRect.z;
    float bottom = artworkRect.w;
    float width = max(right - left, 1.0);
    float height = max(bottom - top, 1.0);

    // 停用方向直接输出背景色
    if ((spreads.x <= 0.0 && fragCoord.x < left) ||
        (spreads.y <= 0.0 && fragCoord.y < top) ||
        (spreads.z <= 0.0 && fragCoord.x > right) ||
        (spreads.w <= 0.0 && fragCoord.y > bottom)) {
        return half4(bgColor);
    }

    float dx = 0.0;
    if (fragCoord.x < left && spreads.x > 0.0) {
        dx = (left - fragCoord.x) / spreads.x;
    } else if (fragCoord.x > right && spreads.z > 0.0) {
        dx = (fragCoord.x - right) / spreads.z;
    }

    float dy = 0.0;
    if (fragCoord.y < top && spreads.y > 0.0) {
        dy = (top - fragCoord.y) / spreads.y;
    } else if (fragCoord.y > bottom && spreads.w > 0.0) {
        dy = (fragCoord.y - bottom) / spreads.w;
    }

    if (dx >= 1.0 || dy >= 1.0) {
        return half4(bgColor);
    }

    // 相对原图的归一化坐标 uv（原图内为 [0..1]，镜像扩边覆盖 [-0.5..1.5]）
    float2 uv = float2((fragCoord.x - left) / width, (fragCoord.y - top) / height);
    // 映射到镜像扩边纹理空间 [0..1]：原图 [0..1] 精确落在 [0.25..0.75]
    float2 puv = clamp((uv + float2(0.5)) * 0.5, float2(0.01), float2(0.99));

    float outDist = max(dx, dy);

    half4 nearCol = softBlur.eval(smoothSampleCoord(puv * softSize, softSize));

    // 远端雾化层配合随距离扩大的 5 点大范围二维采样，彻底抹平边缘文字/花纹条纹
    float2 ambCenter = puv * ambientSize;
    float tapRadius = (1.5 + outDist * 5.0);
    half4 farCol = ambientBlur.eval(smoothSampleCoord(ambCenter, ambientSize)) * 0.36
        + ambientBlur.eval(smoothSampleCoord(ambCenter + float2(tapRadius, 0.0), ambientSize)) * 0.16
        + ambientBlur.eval(smoothSampleCoord(ambCenter - float2(tapRadius, 0.0), ambientSize)) * 0.16
        + ambientBlur.eval(smoothSampleCoord(ambCenter + float2(0.0, tapRadius), ambientSize)) * 0.16
        + ambientBlur.eval(smoothSampleCoord(ambCenter - float2(0.0, tapRadius), ambientSize)) * 0.16;

    // 刚越过原图边沿即迅速过渡到丝滑的二维大雾化层，杜绝文字与纹理拉丝
    float blurMix = smootherstep(0.0, 0.32, outDist);
    half4 extCol = mix(nearCol, farCol, half(blurMix));

    // 可分离五次平滑曲线衰减（C2 连续：边缘斜率与曲率均为 0，且对角自然隐去无圆角矩形框）
    float fadeX = 1.0 - smootherstep(0.0, 1.0, dx);
    float fadeY = 1.0 - smootherstep(0.0, 1.0, dy);
    float alpha = fadeX * fadeY;

    // 横屏右侧曲目列表区适当柔化远端，保障歌名与副标题高对比度可读
    if (fragCoord.x > right && spreads.z > 0.0 && maxRightOpacity < 0.999) {
        float rightAtten = mix(1.0, maxRightOpacity, smootherstep(0.08, 0.65, dx));
        alpha *= rightAtten;
    }

    half4 mixed = mix(half4(bgColor), extCol, half(clamp(alpha, 0.0, 1.0)));
    // 1/255 轻量抖动，消除大面积柔和渐变下的 8-bit 阶梯色带
    float dither = (fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    return half4(clamp(mixed.rgb + half3(dither), half3(0.0), half3(1.0)), mixed.a);
}
"""

private const val EDGE_FEATHER_FRACTION = 0.12f

/**
 * 封面原图无损外延氛围组件：
 * - 在 [metrics] 指定的矩形内 100% 原始尺寸清晰展示原图，仅在延展侧最外缘做 C2 连续微羽化衔接；
 * - 在原图边界之外，基于镜像扩边的二维多级模糊纹理向启用方向延展柔和氛围并平滑融入 [backgroundColor]。
 */
@Composable
internal fun EdgeExtendedArtwork(
    coverUrl: String?,
    metrics: ExtendedArtworkMetrics,
    backgroundColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    topProtectionInset: Dp = 0.dp,
    contentDescription: String? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val prepared by produceState<PreparedExtensionBitmaps?>(initialValue = null, key1 = coverUrl) {
        if (coverUrl.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(coverUrl.toCoverThumbnailUrl(256))
                    .size(128, 128)
                    .memoryCacheKey("${coverUrl}#edge_ext_v2_128")
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request)
                val rawBitmap = if (result is SuccessResult) {
                    val drawable = result.drawable
                    if (drawable is BitmapDrawable && drawable.bitmap != null) {
                        drawable.bitmap
                    } else {
                        val w = drawable.intrinsicWidth.coerceIn(1, 128)
                        val h = drawable.intrinsicHeight.coerceIn(1, 128)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                            val c = android.graphics.Canvas(bmp)
                            drawable.setBounds(0, 0, w, h)
                            drawable.draw(c)
                        }
                    }
                } else {
                    null
                }
                rawBitmap?.let { src ->
                    withContext(Dispatchers.Default) {
                        buildExtensionBitmaps(src)
                    }
                }
            }.getOrNull()
        }
    }

    val leftPx = with(density) { metrics.artworkLeft.toPx() }
    val topPx = with(density) { metrics.artworkTop.toPx() }
    val sizePx = with(density) { metrics.artworkSize.toPx() }
    val rightPx = leftPx + sizePx
    val bottomPx = topPx + sizePx

    val leftSpreadPx = if (metrics.extendLeft) with(density) { metrics.leftSpread.toPx() } else 0f
    val topSpreadPx = if (metrics.extendTop) with(density) { metrics.topSpread.toPx() } else 0f
    val rightSpreadPx = if (metrics.extendRight) with(density) { metrics.rightSpread.toPx() } else 0f
    val bottomSpreadPx = if (metrics.extendBottom) with(density) { metrics.bottomSpread.toPx() } else 0f

    val leftFeatherBrush = remember {
        Brush.horizontalGradient(colorStops = buildEdgeFeatherStops(EDGE_FEATHER_FRACTION, fromStart = true))
    }
    val rightFeatherBrush = remember {
        Brush.horizontalGradient(colorStops = buildEdgeFeatherStops(EDGE_FEATHER_FRACTION, fromStart = false))
    }
    val topFeatherBrush = remember {
        Brush.verticalGradient(colorStops = buildEdgeFeatherStops(EDGE_FEATHER_FRACTION, fromStart = true))
    }
    val bottomFeatherBrush = remember {
        Brush.verticalGradient(colorStops = buildEdgeFeatherStops(EDGE_FEATHER_FRACTION, fromStart = false))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        // 1. 外延氛围底层（延展到原图边界之外，平滑融入 backgroundColor）
        val bitmaps = prepared
        if (bitmaps != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                EdgeExtensionAgslCanvas(
                    bitmaps = bitmaps,
                    artworkRect = Rect(leftPx, topPx, rightPx, bottomPx),
                    leftSpreadPx = leftSpreadPx,
                    topSpreadPx = topSpreadPx,
                    rightSpreadPx = rightSpreadPx,
                    bottomSpreadPx = bottomSpreadPx,
                    backgroundColor = backgroundColor,
                    maxRightOpacity = if (metrics.extendLeft) 1.0f else if (isDark) 0.90f else 0.78f,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                EdgeExtensionFallbackCanvas(
                    bitmaps = bitmaps,
                    artworkRect = Rect(leftPx, topPx, rightPx, bottomPx),
                    leftSpreadPx = leftSpreadPx,
                    topSpreadPx = topSpreadPx,
                    rightSpreadPx = rightSpreadPx,
                    bottomSpreadPx = bottomSpreadPx,
                    backgroundColor = backgroundColor,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // 2. 清晰原图层（严格位于 artworkRect，100% 原始构图尺寸，仅在延展侧最外缘做五次曲线微羽化无缝衔接）
        Box(
            modifier = Modifier
                .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
                .size(metrics.artworkSize)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    if (metrics.extendLeft) {
                        drawRect(brush = leftFeatherBrush, blendMode = BlendMode.DstIn)
                    }
                    if (metrics.extendRight) {
                        drawRect(brush = rightFeatherBrush, blendMode = BlendMode.DstIn)
                    }
                    if (metrics.extendTop) {
                        drawRect(brush = topFeatherBrush, blendMode = BlendMode.DstIn)
                    }
                    if (metrics.extendBottom) {
                        drawRect(brush = bottomFeatherBrush, blendMode = BlendMode.DstIn)
                    }
                }
        ) {
            if (!coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = coverUrl.toCoverThumbnailUrl(720),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                CoverPlaceholderBox()
            }
        }

        // 3. 顶部状态栏区域的轻度暗角保护（浅色模式下保持极克制，避免在浅背景顶部出现灰带）
        if (topProtectionInset > 0.dp) {
            val scrimAlpha = if (isDark) 0.20f else 0.08f
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(topProtectionInset + 64.dp)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = scrimAlpha),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }
    }
}

/** 生成五次 S 曲线（C2 连续）窄带羽化渐变色标，消除线性羽化折角。 */
private fun buildEdgeFeatherStops(
    featherFraction: Float,
    fromStart: Boolean
): Array<Pair<Float, Color>> {
    val steps = 10
    return if (fromStart) {
        Array(steps + 2) { idx ->
            when (idx) {
                0 -> 0f to Color.Transparent
                steps + 1 -> 1f to Color.Black
                else -> {
                    val t = idx.toFloat() / steps.toFloat()
                    val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
                    (featherFraction * t) to Color.Black.copy(alpha = eased)
                }
            }
        }
    } else {
        Array(steps + 2) { idx ->
            when (idx) {
                0 -> 0f to Color.Black
                steps + 1 -> 1f to Color.Transparent
                else -> {
                    val t = (idx - 1).toFloat() / steps.toFloat()
                    val eased = 1f - (t * t * t * (t * (t * 6f - 15f) + 10f))
                    (1f - featherFraction + featherFraction * t) to Color.Black.copy(alpha = eased)
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun EdgeExtensionAgslCanvas(
    bitmaps: PreparedExtensionBitmaps,
    artworkRect: Rect,
    leftSpreadPx: Float,
    topSpreadPx: Float,
    rightSpreadPx: Float,
    bottomSpreadPx: Float,
    backgroundColor: Color,
    maxRightOpacity: Float,
    modifier: Modifier = Modifier
) {
    val runtimeShader = remember { RuntimeShader(EDGE_EXTENSION_AGSL) }
    val softShader = remember(bitmaps.softBlur) {
        BitmapShader(bitmaps.softBlur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            // RuntimeShader 输入 BitmapShader 默认使用最近邻采样，必须显式启用线性插值以消除像素网格纹
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }
    val ambientShader = remember(bitmaps.ambientBlur) {
        BitmapShader(bitmaps.ambientBlur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
            filterMode = BitmapShader.FILTER_MODE_LINEAR
        }
    }

    Canvas(modifier = modifier) {
        runtimeShader.setInputShader("softBlur", softShader)
        runtimeShader.setInputShader("ambientBlur", ambientShader)
        runtimeShader.setFloatUniform(
            "artworkRect",
            artworkRect.left,
            artworkRect.top,
            artworkRect.right,
            artworkRect.bottom
        )
        runtimeShader.setFloatUniform(
            "spreads",
            leftSpreadPx,
            topSpreadPx,
            rightSpreadPx,
            bottomSpreadPx
        )
        runtimeShader.setFloatUniform(
            "bgColor",
            backgroundColor.red,
            backgroundColor.green,
            backgroundColor.blue,
            backgroundColor.alpha
        )
        runtimeShader.setFloatUniform(
            "softSize",
            bitmaps.softBlur.width.toFloat(),
            bitmaps.softBlur.height.toFloat()
        )
        runtimeShader.setFloatUniform(
            "ambientSize",
            bitmaps.ambientBlur.width.toFloat(),
            bitmaps.ambientBlur.height.toFloat()
        )
        runtimeShader.setFloatUniform("maxRightOpacity", maxRightOpacity)

        drawRect(brush = ShaderBrush(runtimeShader))
    }
}

@Composable
private fun EdgeExtensionFallbackCanvas(
    bitmaps: PreparedExtensionBitmaps,
    artworkRect: Rect,
    leftSpreadPx: Float,
    topSpreadPx: Float,
    rightSpreadPx: Float,
    bottomSpreadPx: Float,
    backgroundColor: Color,
    modifier: Modifier = Modifier
) {
    val shader = remember(bitmaps.ambientBlur) {
        BitmapShader(bitmaps.ambientBlur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }
    val paint = remember(shader) {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
    }
    val matrix = remember { Matrix() }

    Canvas(modifier = modifier) {
        // ambientBlur 含 50% 四周镜像扩边，因此其总宽对应 2 * artworkRect.width
        val bw = bitmaps.ambientBlur.width.toFloat().coerceAtLeast(1f)
        val bh = bitmaps.ambientBlur.height.toFloat().coerceAtLeast(1f)
        val fullW = artworkRect.width * 2f
        val fullH = artworkRect.height * 2f
        matrix.reset()
        matrix.setScale(fullW / bw, fullH / bh)
        matrix.postTranslate(artworkRect.left - artworkRect.width * 0.5f, artworkRect.top - artworkRect.height * 0.5f)
        shader.setLocalMatrix(matrix)

        drawIntoCanvas { canvas ->
            val clipLeft = if (leftSpreadPx > 0f) (artworkRect.left - leftSpreadPx).coerceAtLeast(0f) else artworkRect.left
            val clipTop = if (topSpreadPx > 0f) (artworkRect.top - topSpreadPx).coerceAtLeast(0f) else artworkRect.top
            val clipRight = if (rightSpreadPx > 0f) (artworkRect.right + rightSpreadPx).coerceAtMost(size.width) else artworkRect.right
            val clipBottom = if (bottomSpreadPx > 0f) (artworkRect.bottom + bottomSpreadPx).coerceAtMost(size.height) else artworkRect.bottom
            canvas.nativeCanvas.drawRect(clipLeft, clipTop, clipRight, clipBottom, paint)
        }

        // 各启用延展方向的平滑淡出至背景色
        if (leftSpreadPx > 0f && artworkRect.left > 0f) {
            val startX = (artworkRect.left - leftSpreadPx).coerceAtLeast(0f)
            val width = artworkRect.left - startX
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = buildSmoothFadeStops(backgroundColor, reverse = true),
                    startX = startX,
                    endX = artworkRect.left
                ),
                topLeft = Offset(startX, 0f),
                size = Size(width, size.height)
            )
            if (startX > 0f) {
                drawRect(color = backgroundColor, size = Size(startX, size.height))
            }
        }
        if (rightSpreadPx > 0f && artworkRect.right < size.width) {
            val endX = (artworkRect.right + rightSpreadPx).coerceAtMost(size.width)
            drawRect(
                brush = Brush.horizontalGradient(
                    colorStops = buildSmoothFadeStops(backgroundColor, reverse = false),
                    startX = artworkRect.right,
                    endX = endX
                ),
                topLeft = Offset(artworkRect.right, 0f),
                size = Size(endX - artworkRect.right, size.height)
            )
            if (endX < size.width) {
                drawRect(
                    color = backgroundColor,
                    topLeft = Offset(endX, 0f),
                    size = Size(size.width - endX, size.height)
                )
            }
        }
        if (bottomSpreadPx > 0f && artworkRect.bottom < size.height) {
            val endY = (artworkRect.bottom + bottomSpreadPx).coerceAtMost(size.height)
            drawRect(
                brush = Brush.verticalGradient(
                    colorStops = buildSmoothFadeStops(backgroundColor, reverse = false),
                    startY = artworkRect.bottom,
                    endY = endY
                ),
                topLeft = Offset(0f, artworkRect.bottom),
                size = Size(size.width, endY - artworkRect.bottom)
            )
            if (endY < size.height) {
                drawRect(
                    color = backgroundColor,
                    topLeft = Offset(0f, endY),
                    size = Size(size.width, size.height - endY)
                )
            }
        }
    }
}

private fun buildSmoothFadeStops(targetColor: Color, reverse: Boolean): Array<Pair<Float, Color>> {
    val steps = 10
    return Array(steps + 1) { idx ->
        val t = idx.toFloat() / steps.toFloat()
        val u = if (reverse) 1f - t else t
        val eased = u * u * u * (u * (u * 6f - 15f) + 10f)
        t to targetColor.copy(alpha = eased)
    }
}

/**
 * 构建与原图像素 1:1 对齐的镜像扩边双档柔和纹理：
 * - 中心 96x96 严格对齐原图（不拉伸偏移），四周各 48px 镜像反射扩边（共 192x192）；
 * - 反射轴内缩 1px 避开压缩杂边；
 * - [softBlur] 用于紧邻原图边缘的无痕光学柔焦衔接；
 * - [ambientBlur] 降采样后大幅模糊（等效 44px 模糊半径），彻底消除花纹/文字条纹。
 */
private fun buildExtensionBitmaps(source: Bitmap): PreparedExtensionBitmaps {
    val side = min(source.width, source.height).coerceAtLeast(1)
    val startX = (source.width - side) / 2
    val startY = (source.height - side) / 2
    val square = if (source.width == side && source.height == side) {
        source
    } else {
        Bitmap.createBitmap(source, startX, startY, side, side)
    }

    val coreSize = 96
    val pad = 48
    val paddedSize = coreSize + pad * 2 // 192
    val core = if (square.width != coreSize || square.height != coreSize) {
        Bitmap.createScaledBitmap(square, coreSize, coreSize, true).also {
            if (square !== source) square.recycle()
        }
    } else {
        square
    }

    val corePixels = IntArray(coreSize * coreSize)
    core.getPixels(corePixels, 0, coreSize, 0, 0, coreSize, coreSize)
    if (core !== source) core.recycle()

    val paddedPixels = IntArray(paddedSize * paddedSize)
    val maxIdx = coreSize - 1
    for (py in 0 until paddedSize) {
        val sy = mirrorEdgeIndex(py - pad, maxIdx)
        val srcRow = sy * coreSize
        val dstRow = py * paddedSize
        for (px in 0 until paddedSize) {
            val sx = mirrorEdgeIndex(px - pad, maxIdx)
            paddedPixels[dstRow + px] = corePixels[srcRow + sx]
        }
    }

    val paddedBitmap = Bitmap.createBitmap(paddedSize, paddedSize, Bitmap.Config.ARGB_8888).apply {
        setPixels(paddedPixels, 0, paddedSize, 0, 0, paddedSize, paddedSize)
    }

    val softBlur = separableBoxBlur(paddedBitmap, radius = 10, passes = 3)
    paddedBitmap.recycle()

    // 降采样到 96x96 再做大半径模糊（等效 192x192 上约 44px 半径），彻底化开边缘文字与纹理
    val ambientDown = Bitmap.createScaledBitmap(softBlur, 96, 96, true)
    val ambientBlur = separableBoxBlur(ambientDown, radius = 22, passes = 3)
    ambientDown.recycle()

    return PreparedExtensionBitmaps(softBlur = softBlur, ambientBlur = ambientBlur)
}

/** 以内缩 1px 的边界为轴进行对称镜像映射，避免最外圈 1px 压缩杂边同时保持主体区域像素零偏移。 */
private fun mirrorEdgeIndex(coord: Int, maxIndex: Int): Int {
    if (maxIndex <= 2) return coord.coerceIn(0, maxIndex)
    if (coord in 1 until maxIndex) return coord
    val span = maxIndex - 2
    var v = coord - 1
    if (v < 0) v = -v
    val period = span * 2
    v %= period
    if (v > span) v = period - v
    return (v + 1).coerceIn(0, maxIndex)
}

/** 轻量可分离多次盒式模糊（近似高斯模糊，全 API 版本一致）。 */
private fun separableBoxBlur(source: Bitmap, radius: Int, passes: Int): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= 1 || h <= 1 || radius <= 0) {
        return source.copy(Bitmap.Config.ARGB_8888, false)
    }
    val pixels = IntArray(w * h)
    val temp = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    val r = radius.coerceAtMost(min(w, h) - 1)
    val window = r * 2 + 1

    val halfWindow = window / 2

    repeat(passes) {
        // 水平模糊
        for (y in 0 until h) {
            val rowOffset = y * w
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val c = pixels[rowOffset + k.coerceIn(0, w - 1)]
                aSum += (c ushr 24) and 0xFF
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (x in 0 until w) {
                temp[rowOffset + x] =
                    (((aSum + halfWindow) / window) shl 24) or
                    (((rSum + halfWindow) / window) shl 16) or
                    (((gSum + halfWindow) / window) shl 8) or
                    ((bSum + halfWindow) / window)
                val outC = pixels[rowOffset + (x - r).coerceIn(0, w - 1)]
                val inC = pixels[rowOffset + (x + r + 1).coerceIn(0, w - 1)]
                aSum += ((inC ushr 24) and 0xFF) - ((outC ushr 24) and 0xFF)
                rSum += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                gSum += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                bSum += (inC and 0xFF) - (outC and 0xFF)
            }
        }
        // 垂直模糊
        for (x in 0 until w) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (k in -r..r) {
                val c = temp[k.coerceIn(0, h - 1) * w + x]
                aSum += (c ushr 24) and 0xFF
                rSum += (c ushr 16) and 0xFF
                gSum += (c ushr 8) and 0xFF
                bSum += c and 0xFF
            }
            for (y in 0 until h) {
                pixels[y * w + x] =
                    (((aSum + halfWindow) / window) shl 24) or
                    (((rSum + halfWindow) / window) shl 16) or
                    (((gSum + halfWindow) / window) shl 8) or
                    ((bSum + halfWindow) / window)
                val outC = temp[(y - r).coerceIn(0, h - 1) * w + x]
                val inC = temp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                aSum += ((inC ushr 24) and 0xFF) - ((outC ushr 24) and 0xFF)
                rSum += ((inC ushr 16) and 0xFF) - ((outC ushr 16) and 0xFF)
                gSum += ((inC ushr 8) and 0xFF) - ((outC ushr 8) and 0xFF)
                bSum += (inC and 0xFF) - (outC and 0xFF)
            }
        }
    }

    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, w, 0, 0, w, h)
    }
}
