package com.example.seteasecloudmusic.feature.player.presentation

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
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
import com.example.seteasecloudmusic.feature.player.presentation.mesh.MeshAlbum
import com.example.seteasecloudmusic.feature.player.presentation.mesh.MeshGradientRenderer
import com.example.seteasecloudmusic.feature.player.presentation.mesh.runMeshFrames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** 计算纵向压暗渐变在归一化高度 `t`（0..1）处的目标透明度，保持与原 4 段渐变一致。 */
internal fun computeBackdropScrimBaseAlpha(t: Float): Float {
    val clamped = t.coerceIn(0f, 1f)
    return when {
        clamped <= 0.45f -> 0.14f + (0.10f - 0.14f) * (clamped / 0.45f)
        clamped <= 0.78f -> 0.10f + (0.24f - 0.10f) * ((clamped - 0.45f) / (0.78f - 0.45f))
        else -> 0.24f + (0.42f - 0.24f) * ((clamped - 0.78f) / (1.00f - 0.78f))
    }
}

/** 参照 AMLL `dither-scrim.tsx`：用 1px 宽带无偏随机抖动的纵向 alpha 位图消除 OLED 8-bit 量化横带。 */
@Composable
private fun DitheredVerticalScrim(modifier: Modifier = Modifier) {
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
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawImage(
                        image = scrimBitmap,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(scrimBitmap.width, scrimBitmap.height),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                        filterQuality = FilterQuality.None
                    )
                }
        )
    }
}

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
 * 1. 对封面进行 32x32 采样并经过色彩滤镜矩阵（对比度、饱和度、亮度及 4x 模糊）处理
 * 2. 使用双三次 Hermite 曲面网格扭曲，结合 AGSL RuntimeShader 流体旋转、防色带抖动噪点与边缘暗角绘制
 * 3. 切歌时通过余弦曲线在前后纹理间跨帧叠化过渡；关闭流体动画开关时仅保留静态网格与切歌过渡
 */
@Composable
fun AppleMusicBackground(
    coverUrl: String?,
    isPlaying: Boolean = true,
    modifier: Modifier = Modifier,
    fluidAnimationEnabled: Boolean = true
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { MeshGradientRenderer() }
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

    val loadedAlbum by produceState<MeshAlbum?>(initialValue = null, key1 = coverUrl) {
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
                // 网格细分密度（越大曲面越精细，顶点计算开销越高）
                MeshGradientRenderer.prepareAlbum(bitmap, subdivision = 28)
            }
        } else if (coverUrl.isBlank()) {
            value = null
        }
    }

    val activeAlbum = loadedAlbum ?: placeholderAlbum
    val shouldAnimateFluid = resolveFluidBackgroundAnimationActive(
        isPlaying = isPlaying,
        fluidAnimationEnabled = fluidAnimationEnabled
    )

    LaunchedEffect(renderer, shouldAnimateFluid) {
        renderer.isPlaying = shouldAnimateFluid
        frameVersion.intValue++
    }

    LaunchedEffect(renderer, activeAlbum) {
        activeAlbum?.let {
            renderer.setAlbum(it)
            frameVersion.intValue++
        }
    }

    LaunchedEffect(renderer, lifecycleOwner, activeAlbum, shouldAnimateFluid) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            renderer.resetFrameClock()
            runMeshFrames(
                // 流体动画帧间隔（ns，约 30fps，越小越流畅但 GPU 负载越高）
                intervalNanos = 33_333_333L,
                needsAnimation = { renderer.needsAnimation }
            ) { frameNanos ->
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

        // 纵向压暗渐变遮罩（带无偏随机抖动防 8-bit 横带），保障白色歌词与底部控制栏的可读性
        DitheredVerticalScrim(modifier = Modifier.fillMaxSize())
    }
}
