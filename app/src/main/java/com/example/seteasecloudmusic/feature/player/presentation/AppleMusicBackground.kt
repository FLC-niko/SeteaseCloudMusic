package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.seteasecloudmusic.core.player.PlaybackSpectrum
import com.example.seteasecloudmusic.core.player.PlaybackSpectrumBus
import com.example.seteasecloudmusic.core.player.SpectrumEnvelope
import com.example.seteasecloudmusic.feature.player.presentation.mesh.MeshAlbum
import com.example.seteasecloudmusic.feature.player.presentation.mesh.MeshGradientRenderer
import com.example.seteasecloudmusic.feature.player.presentation.mesh.runMeshFrames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * 封面亮度采样器（参考 MeiloX `CoverBrightness`）：
 * 对居中正方形区域按线性 sRGB 计算 WCAG 相对亮度（0..1），用于亮封面自适应压暗保护白色文字可读性。
 */
internal object CoverBrightness {
    /** 黑白文字达到同等 WCAG 对比度的亮度分界线（约 0.179）。 */
    const val DARK_LUMINANCE_THRESHOLD = 0.17912878f
    private const val MAX_SAMPLES_PER_SIDE = 64

    private val linearSrgb = FloatArray(256) { channel ->
        val value = channel / 255.0
        (if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)).toFloat()
    }

    fun averageLuminance(argb: IntArray, width: Int, height: Int): Float? {
        if (width <= 0 || height <= 0 || width.toLong() * height > argb.size) return null
        val side = min(width, height)
        val left = (width - side) / 2
        val top = (height - side) / 2
        val samples = min(side, MAX_SAMPLES_PER_SIDE)
        var weightedLuminance = 0.0
        var alphaWeight = 0.0
        for (row in 0 until samples) {
            val y = top + ((row + 0.5) * side / samples).toInt()
            for (column in 0 until samples) {
                val x = left + ((column + 0.5) * side / samples).toInt()
                val pixel = argb[y * width + x]
                val alpha = (pixel ushr 24) / 255.0
                if (alpha == 0.0) continue
                val red = linearSrgb[(pixel ushr 16) and 0xFF]
                val green = linearSrgb[(pixel ushr 8) and 0xFF]
                val blue = linearSrgb[pixel and 0xFF]
                weightedLuminance += alpha * (0.2126 * red + 0.7152 * green + 0.0722 * blue)
                alphaWeight += alpha
            }
        }
        return if (alphaWeight > 0.0) (weightedLuminance / alphaWeight).toFloat() else null
    }

    fun averageLuminance(bitmap: Bitmap): Float? {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return null
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        return averageLuminance(pixels, width, height)
    }
}

/**
 * 依据封面相对亮度计算额外自适应压暗透明度：
 * - 暗/常规封面（`<= 0.18`）：返回 `0f`，保持原有通透感；
 * - 浅色/纯白封面（`0.18..0.85`）：平滑递增至 `0.26f`，保证白色歌词与控件清晰可读。
 */
internal fun computeCoverExtraScrimAlpha(averageLuminance: Float?): Float {
    val lum = averageLuminance ?: return 0f
    if (lum <= CoverBrightness.DARK_LUMINANCE_THRESHOLD) return 0f
    val normalized = ((lum - CoverBrightness.DARK_LUMINANCE_THRESHOLD) / (0.85f - CoverBrightness.DARK_LUMINANCE_THRESHOLD))
        .coerceIn(0f, 1f)
    return normalized * 0.26f
}

/** 计算纵向压暗渐变在归一化高度 `t`（0..1）处的目标透明度，保持与原 4 段渐变一致。 */
internal fun computeBackdropScrimBaseAlpha(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    return when {
        clamped <= 0.45f -> 0.14f + (0.10f - 0.14f) * (clamped / 0.45f)
        clamped <= 0.78f -> 0.10f + (0.24f - 0.10f) * ((clamped - 0.45f) / (0.78f - 0.45f))
        else -> 0.24f + (0.42f - 0.24f) * ((clamped - 0.78f) / (1.00f - 0.78f))
    }
}

/** 参照 AMLL `dither-scrim.tsx`：用 1px 宽带无偏随机抖动的纵向 alpha 位图消除 OLED 8-bit 量化横带，并支持亮封面平滑叠加压暗。 */
@Composable
private fun DitheredVerticalScrim(
    extraDimAlpha: Float,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.coerceAtLeast(1)
        val scrimBitmap = remember(heightPx) {
            val rows = heightPx.coerceAtMost(4096)
            val pixels = IntArray(rows)
            val denom = (rows - 1).coerceAtLeast(1).toFloat()
            val rng = Random(rows * 31 + 17)
            for (y in 0 until rows) {
                val base = computeBackdropScrimBaseAlpha(y / denom)
                val alphaByte = floor(base * 255f + rng.nextFloat()).toInt().coerceIn(0, 255)
                pixels[y] = alphaByte shl 24
            }
            Bitmap.createBitmap(pixels, 1, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        // 顶部柔和 0.85x、歌词与控制区 1.0x 的无偏抖动额外压暗蒙版，随 extraDimAlpha 平滑淡入淡出（零逐帧位图重建）
        val adaptiveDimBitmap = remember(heightPx) {
            val rows = heightPx.coerceAtMost(4096)
            val pixels = IntArray(rows)
            val denom = (rows - 1).coerceAtLeast(1).toFloat()
            val rng = Random(rows * 53 + 29)
            for (y in 0 until rows) {
                val t = y / denom
                val profile = 0.85f + 0.15f * t
                val alphaByte = floor(profile * 255f + rng.nextFloat()).toInt().coerceIn(0, 255)
                pixels[y] = alphaByte shl 24
            }
            Bitmap.createBitmap(pixels, 1, rows, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
                    drawImage(
                        image = scrimBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(scrimBitmap.width, scrimBitmap.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.None
                    )
                    val adaptiveAlpha = extraDimAlpha.coerceIn(0f, 0.35f)
                    if (adaptiveAlpha > 0.002f) {
                        drawImage(
                            image = adaptiveDimBitmap,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(adaptiveDimBitmap.width, adaptiveDimBitmap.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = dstSize,
                            alpha = adaptiveAlpha,
                            filterQuality = FilterQuality.None
                        )
                    }
                }
        )
    }
}

private data class PreparedCoverBackdrop(
    val meshAlbum: MeshAlbum,
    val averageLuminance: Float?
)

/**
 * 解析当前是否应驱动流体背景持续流动动画：仅在歌曲播放中且流体背景开关开启时流动；
 * 关闭开关后保留静态封面网格渐变与切歌交叉淡入淡出过渡。
 */
internal fun resolveFluidBackgroundAnimationActive(
    isPlaying: Boolean,
    fluidAnimationEnabled: Boolean
): Boolean = isPlaying && fluidAnimationEnabled

/**
 * 封面动态取色流体网格背景：
 * 1. 对封面进行 32x32 采样并生成专辑页（4 轮模糊）与歌词页（2 轮模糊）双贴图，同时采样中心亮度
 * 2. 使用双三次 Hermite 曲面网格扭曲，结合 AGSL RuntimeShader 流体旋转、双贴图平滑过渡、
 *    可选的实时音频频谱律动、防色带抖动噪点与边缘暗角绘制
 * 3. 切歌时通过余弦曲线在前后纹理间跨帧叠化过渡，并随封面明暗平滑调整压暗遮罩保证白色歌词可读性
 */
@Composable
fun AppleMusicBackground(
    coverUrl: String?,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
    fluidAnimationEnabled: Boolean = true,
    lyricsMix: Float = 0f,
    audioReactiveEnabled: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { MeshGradientRenderer() }
    val spectrumEnvelope = remember { SpectrumEnvelope() }
    val powerScratch = remember { FloatArray(3) }
    val meshLayer = rememberGraphicsLayer()
    val frameVersion = remember { mutableIntStateOf(0) }

    val placeholderAlbum by produceState<MeshAlbum?>(initialValue = null, key1 = renderer) {
        value = withContext(Dispatchers.Default) {
            val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                eraseColor(0xFF343844.toInt())
            }
            try {
                // 无封面占位背景的网格细分密度
                MeshGradientRenderer.prepareAlbum(bmp, subdivision = 24)
            } finally {
                bmp.recycle()
            }
        }
    }

    val loadedCover by produceState<PreparedCoverBackdrop?>(initialValue = null, key1 = coverUrl) {
        if (coverUrl.isNullOrBlank()) {
            value = null
            return@produceState
        }
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(coverUrl)
                    // 封面取色降采样尺寸（px，影响取色精度与解码开销）
                    .size(256)
                    .memoryCacheKey("$coverUrl#mesh_256")
                    .allowHardware(false)
                    .build()
                val result = context.imageLoader.execute(request)
                if (result is SuccessResult) {
                    val drawable = result.drawable
                    if (drawable is BitmapDrawable && drawable.bitmap != null) {
                        drawable.bitmap
                    } else {
                        val w = drawable.intrinsicWidth.coerceAtLeast(1).coerceAtMost(256)
                        val h = drawable.intrinsicHeight.coerceAtLeast(1).coerceAtMost(256)
                        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { bmp ->
                            val canvas = android.graphics.Canvas(bmp)
                            drawable.setBounds(0, 0, w, h)
                            drawable.draw(canvas)
                        }
                    }
                } else null
            }.getOrNull()
        }
        if (bitmap != null) {
            value = withContext(Dispatchers.Default) {
                val luminance = runCatching { CoverBrightness.averageLuminance(bitmap) }.getOrNull()
                // 网格细分密度（越大曲面越精细，顶点计算开销越高）
                val meshAlbum = MeshGradientRenderer.prepareAlbum(bitmap, subdivision = 28)
                PreparedCoverBackdrop(meshAlbum = meshAlbum, averageLuminance = luminance)
            }
        } else if (coverUrl.isBlank()) {
            value = null
        }
    }

    val activeAlbum = loadedCover?.meshAlbum ?: placeholderAlbum
    val animatedExtraScrimAlpha by animateFloatAsState(
        targetValue = computeCoverExtraScrimAlpha(loadedCover?.averageLuminance),
        animationSpec = tween(durationMillis = 600),
        label = "coverBrightnessScrim"
    )
    val shouldAnimateFluid = resolveFluidBackgroundAnimationActive(
        isPlaying = isPlaying,
        fluidAnimationEnabled = fluidAnimationEnabled
    )
    val shouldAnimateAudioReactive = shouldAnimateFluid && audioReactiveEnabled

    LaunchedEffect(renderer, shouldAnimateFluid) {
        renderer.isPlaying = shouldAnimateFluid
        if (!shouldAnimateFluid) {
            spectrumEnvelope.reset()
            renderer.spectrum = PlaybackSpectrum.Zero
        }
        frameVersion.intValue++
    }

    LaunchedEffect(renderer, lyricsMix) {
        renderer.lyricsMix = lyricsMix
        frameVersion.intValue++
    }

    LaunchedEffect(renderer, audioReactiveEnabled) {
        renderer.audioReactiveEnabled = audioReactiveEnabled
        if (!audioReactiveEnabled) {
            spectrumEnvelope.reset()
            renderer.spectrum = PlaybackSpectrum.Zero
        }
        frameVersion.intValue++
    }

    LaunchedEffect(renderer, activeAlbum) {
        activeAlbum?.let {
            renderer.setAlbum(it)
            frameVersion.intValue++
        }
    }

    // 仅在界面可见（STARTED）且开启频谱律动播放时注册订阅，切后台或关开关时立即停跑 PCM IIR 分析
    LaunchedEffect(lifecycleOwner, shouldAnimateAudioReactive) {
        if (!shouldAnimateAudioReactive) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            PlaybackSpectrumBus.retainObserver()
            try {
                awaitCancellation()
            } finally {
                PlaybackSpectrumBus.releaseObserver()
            }
        }
    }

    LaunchedEffect(renderer, lifecycleOwner, activeAlbum, shouldAnimateFluid, audioReactiveEnabled) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            renderer.resetFrameClock()
            var lastSampleNanos: Long? = null
            runMeshFrames(
                // 流体动画帧间隔（ns，约 30fps，越小越流畅但 GPU 负载越高）
                intervalNanos = 33_333_333L,
                needsAnimation = { renderer.needsAnimation }
            ) { frameNanos ->
                val prevSample = lastSampleNanos
                lastSampleNanos = frameNanos
                if (shouldAnimateAudioReactive) {
                    val dtSeconds = if (prevSample == null) {
                        1f / 30f
                    } else {
                        ((frameNanos - prevSample).coerceAtLeast(0L) / 1e9f).coerceIn(0f, 0.25f)
                    }
                    PlaybackSpectrumBus.samplePower(powerScratch)
                    renderer.spectrum = spectrumEnvelope.update(powerScratch, dtSeconds)
                } else {
                    spectrumEnvelope.reset()
                    renderer.spectrum = PlaybackSpectrum.Zero
                }
                renderer.advanceFrame(frameNanos)
                frameVersion.intValue++
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    frameVersion.intValue
                    if (renderer.hasAlbum) {
                        // 离屏渲染缩放比例（降低像素填充率并柔化网格边缘）
                        renderer.draw(this, meshLayer, renderScale = 0.72f)
                    } else {
                        drawRect(Color(0xFF1C2029))
                    }
                }
        )

        // 纵向压暗渐变遮罩（带无偏随机抖动防 8-bit 横带 + 亮封面自适应压暗），保障白色歌词与底部控制栏的可读性
        DitheredVerticalScrim(
            extraDimAlpha = animatedExtraScrimAlpha,
            modifier = Modifier.fillMaxSize()
        )
    }
}
