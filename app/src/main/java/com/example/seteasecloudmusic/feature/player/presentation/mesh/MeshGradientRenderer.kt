package com.example.seteasecloudmusic.feature.player.presentation.mesh

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.MainThread
import androidx.annotation.RequiresApi
import androidx.annotation.WorkerThread
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import com.example.seteasecloudmusic.core.player.PlaybackSpectrum
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 音频频谱映射到流体网格的参数响应（综合 MeiloX 的缩放/对比度/饱和度与 AMLL 的低频流速调节）。
 */
internal data class AudioMeshResponse(
    val uvScale: Float,
    val contrast: Float,
    val saturation: Float,
    val speedMultiplier: Float
)

/**
 * 由平滑后的三频能量与歌词页混合系数计算当前帧流体着色器参数：
 * - `uvScale`: 低频鼓点驱动的轻柔呼吸缩放（歌词页稍收敛，避免文字背景晃动过大）；
 * - `contrast`: 低频能量轻微提升画面层次；
 * - `saturation`: 高频能量提亮色彩，同时在歌词页回调 12% 饱和度以保证白色歌词可读性；
 * - `speedMultiplier`: 参照 AMLL，低频能量温和加快流体旋转推进速率。
 */
internal fun computeAudioMeshResponse(
    smoothedLow: Float,
    smoothedHigh: Float,
    smoothedZoom: Float,
    lyricsMix: Float
): AudioMeshResponse {
    val low = smoothedLow.coerceIn(0f, 1f)
    val high = smoothedHigh.coerceIn(0f, 1f)
    val zoom = smoothedZoom.coerceIn(0f, 1f)
    val mix = lyricsMix.coerceIn(0f, 1f)

    val zoomFactor = 0.33f - 0.05f * mix
    val uvScale = 1f + zoom * zoom * zoomFactor
    val contrast = 1f + low * 0.08f
    val saturation = (1f + high * 0.16f) * (1f - 0.12f * mix)
    val speedMultiplier = 1f + low * 0.85f
    return AudioMeshResponse(
        uvScale = uvScale,
        contrast = contrast,
        saturation = saturation,
        speedMultiplier = speedMultiplier
    )
}

/**
 * 流体渐变网格渲染器资源包：
 * - Android 13+ (API 33+) 使用 AGSL RuntimeShader + 双三次 Hermite 曲面网格 (BHPMesh) 渲染双贴图封面背景
 * - Android 10~12 (API 29~32) 自动降级为双 32x32 预处理纹理 + 旋转镜像 BitmapShader 混合渲染
 */
internal class MeshAlbum internal constructor(
    internal val artworkBitmap: Bitmap,
    internal val lyricsBitmap: Bitmap,
    internal val positions: FloatArray,
    internal val textureCoordinates: FloatArray,
    internal val indices: ShortArray,
    internal val runtimeShader: Any?,
)

@MainThread
internal class MeshGradientRenderer {

    private class MeshState(val album: MeshAlbum, var alpha: Float) {
        var targetAlpha = if (alpha == 1f) 0f else 1f
        val meshPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            blendMode = BlendMode.SRC
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && album.runtimeShader is RuntimeShader) {
                shader = album.runtimeShader
            }
        }
        val fallbackArtworkShader = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            BitmapShader(album.artworkBitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
        } else null
        val fallbackLyricsShader = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            BitmapShader(album.lyricsBitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
        } else null
        val fallbackLyricsPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val fallbackMatrix = Matrix()
        val compositePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val scaledPositions = FloatArray(album.positions.size)
        var viewportSize = IntSize.Zero

        fun resize(size: IntSize) {
            if (viewportSize == size) return
            viewportSize = size
            val width = size.width.toFloat()
            val height = size.height.toFloat()
            val aspect = width / height.coerceAtLeast(1f)
            val scaleX = if (aspect > 1f) 1f else 1f / aspect
            val scaleY = if (aspect > 1f) aspect else 1f
            for (i in album.positions.indices step 2) {
                scaledPositions[i] = (album.positions[i] * scaleX + 1f) * width * 0.5f
                scaledPositions[i + 1] = (1f - album.positions[i + 1] * scaleY) * height * 0.5f
            }
        }
    }

    private val meshStates = mutableListOf<MeshState>()
    private var currentAlbum: MeshAlbum? = null
    // 使用增量相位积分而非 time * speed，避免低频增速或开关切换时产生相位跳变
    private var accumulatedPhase = 0f
    private var lastFrameNanos: Long? = null
    private var revision = 0L
    private var recordedRevision = -1L
    private var recordedLayer: GraphicsLayer? = null
    private var recordedSize = IntSize.Zero
    private val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var vignetteSize = IntSize.Zero

    private var smoothedLow = 0f
    private var smoothedHigh = 0f
    private var smoothedZoom = 0f

    // 流体旋转与渐变速度倍率（越大流动越快）
    var flowSpeed: Float = 0.24f
        set(value) {
            if (field == value) return
            field = value
            revision++
        }

    // 专辑页(0f)与歌词页(1f)双贴图平滑插值系数
    var lyricsMix: Float = 0f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (abs(field - clamped) < 0.0005f) return
            field = clamped
            revision++
        }

    // 是否启用实时音频频谱律动响应
    var audioReactiveEnabled: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            if (!value) {
                spectrum = PlaybackSpectrum.Zero
            }
            revision++
        }

    // 当前帧采样到的音频三频能量（由外部帧循环按 ~30fps 更新）
    var spectrum: PlaybackSpectrum = PlaybackSpectrum.Zero

    var isPlaying: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            resetFrameClock()
        }

    val hasAlbum: Boolean
        get() = meshStates.isNotEmpty()

    private val hasPendingAudioDecay: Boolean
        get() = smoothedLow > 0.001f || smoothedHigh > 0.001f || smoothedZoom > 0.001f

    val needsAnimation: Boolean
        get() = hasAlbum && (isPlaying || meshStates.any { it.targetAlpha != 0f } || hasPendingAudioDecay)

    fun setAlbum(album: MeshAlbum) {
        if (currentAlbum === album) return
        val firstAlbum = meshStates.isEmpty()
        val returningState = meshStates.firstOrNull { it.album === album }
        meshStates.forEach { it.targetAlpha = -1f }
        if (returningState != null) {
            returningState.targetAlpha = 1f
        } else {
            meshStates.add(0, MeshState(album, if (firstAlbum) 1f else 0f))
        }
        currentAlbum = album
        revision++
    }

    fun advanceFrame(frameNanos: Long) {
        val previousFrame = lastFrameNanos
        lastFrameNanos = frameNanos
        val elapsedNanos = if (previousFrame == null) 0L else (frameNanos - previousFrame).coerceAtLeast(0L)
        if (!needsAnimation) return

        // 单帧步长上限 0.1 s，防止主线程卡顿后动画跳变
        val elapsedSeconds = (elapsedNanos / 1e9f).coerceIn(0f, 0.1f)
        updateAudioResponse(elapsedSeconds)
        val audioResponse = currentAudioResponse()

        if (isPlaying) {
            accumulatedPhase = (accumulatedPhase + elapsedSeconds * flowSpeed * audioResponse.speedMultiplier) % PHASE_WRAP_PERIOD
        }

        // 切歌交叉淡入淡出速率（1.4/s 约 0.71 s 完成切换）
        val fadeDelta = elapsedSeconds * 1.4f
        val iterator = meshStates.iterator()
        while (iterator.hasNext()) {
            val state = iterator.next()
            state.alpha += fadeDelta * state.targetAlpha
            if (state.targetAlpha > 0f && state.alpha >= 1f) {
                state.alpha = 1f
                state.targetAlpha = 0f
            }
            if (state.targetAlpha < 0f && state.alpha <= 0f) {
                iterator.remove()
            }
        }
        revision++
    }

    fun resetFrameClock() {
        lastFrameNanos = null
    }

    private fun updateAudioResponse(elapsedSeconds: Float) {
        val active = isPlaying && audioReactiveEnabled
        val targetLow = if (active) spectrum.low.coerceIn(0f, 1f) else 0f
        val targetHigh = if (active) spectrum.high.coerceIn(0f, 1f) else 0f
        val targetZoom = if (active) spectrum.zoomEnergy.coerceIn(0f, 1f) else 0f

        if (elapsedSeconds <= 0f) return
        val blend = 1f - exp(-elapsedSeconds / 0.06f)
        val zoomBlend = 1f - exp(-elapsedSeconds / 0.035f)
        smoothedLow += (targetLow - smoothedLow) * blend
        smoothedHigh += (targetHigh - smoothedHigh) * blend
        smoothedZoom += (targetZoom - smoothedZoom) * zoomBlend

        if (!active) {
            if (smoothedLow < 0.0005f) smoothedLow = 0f
            if (smoothedHigh < 0.0005f) smoothedHigh = 0f
            if (smoothedZoom < 0.0005f) smoothedZoom = 0f
        }
    }

    private fun currentAudioResponse(): AudioMeshResponse = computeAudioMeshResponse(
        smoothedLow = smoothedLow,
        smoothedHigh = smoothedHigh,
        smoothedZoom = smoothedZoom,
        lyricsMix = lyricsMix
    )

    /**
     * 将网格背景录制并缩放绘制到目标 [DrawScope]。
     *
     * @param renderScale 离屏渲染缩放比例（[0.2, 1.0]，默认 0.72，同时受短边 720 px / 长边 1440 px 像素上限约束）
     */
    fun draw(scope: DrawScope, layer: GraphicsLayer, renderScale: Float = 0.72f) = with(scope) {
        if (size.width <= 0f || size.height <= 0f) return@with
        val scale = min(
            renderScale.coerceIn(0.2f, 1f),
            min(
                720f / min(size.width, size.height),
                1440f / max(size.width, size.height)
            )
        )
        val bufferSize = IntSize(
            (size.width * scale).toInt().coerceAtLeast(1),
            (size.height * scale).toInt().coerceAtLeast(1)
        )
        if (recordedLayer !== layer || recordedSize != bufferSize || recordedRevision != revision) {
            layer.clip = true
            layer.compositingStrategy = CompositingStrategy.Offscreen
            layer.record(bufferSize) {
                // 离屏底色，防止边缘透明漏出
                drawRect(Color(0xFF14151A))
                drawIntoCanvas { composeCanvas ->
                    drawMeshes(composeCanvas.nativeCanvas, bufferSize)
                }
            }
            recordedLayer = layer
            recordedSize = bufferSize
            recordedRevision = revision
        }
        withTransform({
            scale(size.width / bufferSize.width, size.height / bufferSize.height, Offset.Zero)
        }) {
            drawLayer(layer)
        }
    }

    private fun drawMeshes(canvas: Canvas, size: IntSize) {
        val time = accumulatedPhase
        val audioResponse = currentAudioResponse()
        for (index in meshStates.lastIndex downTo 0) {
            val state = meshStates[index]
            val alpha = (1f - cos(state.alpha.coerceIn(0f, 1f) * Math.PI.toFloat())) * 0.5f
            if (alpha <= 0f) continue

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && state.album.runtimeShader is RuntimeShader) {
                drawMeshApi33(canvas, size, state, state.album.runtimeShader, time, audioResponse, alpha)
            } else {
                drawMeshFallback(canvas, size, state, time, audioResponse, alpha)
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun drawMeshApi33(
        canvas: Canvas,
        size: IntSize,
        state: MeshState,
        shader: RuntimeShader,
        time: Float,
        audioResponse: AudioMeshResponse,
        alpha: Float
    ) {
        state.resize(size)
        shader.setFloatUniform("lyricsMix", lyricsMix)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform(
            "audioResponse",
            audioResponse.uvScale,
            audioResponse.contrast,
            audioResponse.saturation
        )
        state.compositePaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val saveCount = canvas.saveLayer(
            0f, 0f, size.width.toFloat(), size.height.toFloat(), state.compositePaint
        )
        canvas.drawVertices(
            Canvas.VertexMode.TRIANGLES,
            state.scaledPositions.size,
            state.scaledPositions,
            0,
            state.album.textureCoordinates,
            0,
            null,
            0,
            state.album.indices,
            0,
            state.album.indices.size,
            state.meshPaint
        )
        canvas.restoreToCount(saveCount)
    }

    private fun drawMeshFallback(
        canvas: Canvas,
        size: IntSize,
        state: MeshState,
        time: Float,
        audioResponse: AudioMeshResponse,
        alpha: Float
    ) {
        val artworkShader = state.fallbackArtworkShader ?: return
        val w = size.width.toFloat()
        val h = size.height.toFloat()
        // 放大 1.45 倍以覆盖纹理旋转时的矩形对角区域，并叠加低频轻柔呼吸缩放
        val maxDim = max(w, h) * 1.45f * audioResponse.uvScale
        val texW = state.album.artworkBitmap.width.toFloat().coerceAtLeast(1f)
        val texH = state.album.artworkBitmap.height.toFloat().coerceAtLeast(1f)

        state.fallbackMatrix.reset()
        state.fallbackMatrix.postTranslate(-texW * 0.5f, -texH * 0.5f)
        // 114.59 ≈ 2.0 * 180 / π，与 AGSL Shader 中 time * 2.0 rad 的角速度保持一致
        state.fallbackMatrix.postRotate((time * 114.59156f) % 360f)
        state.fallbackMatrix.postScale(maxDim / texW, maxDim / texH)
        state.fallbackMatrix.postTranslate(w * 0.5f, h * 0.45f)
        artworkShader.setLocalMatrix(state.fallbackMatrix)

        state.meshPaint.shader = artworkShader
        state.compositePaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        val saveCount = canvas.saveLayer(0f, 0f, w, h, state.compositePaint)
        canvas.drawRect(0f, 0f, w, h, state.meshPaint)

        val lyricsShader = state.fallbackLyricsShader
        if (lyricsShader != null && lyricsMix > 0.001f) {
            lyricsShader.setLocalMatrix(state.fallbackMatrix)
            state.fallbackLyricsPaint.shader = lyricsShader
            state.fallbackLyricsPaint.alpha = (lyricsMix * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawRect(0f, 0f, w, h, state.fallbackLyricsPaint)
        }

        if (vignetteSize != size) {
            vignetteSize = size
            // 径向暗角：中心 32% 起渐暗至边缘 35% 不透明度黑色
            vignettePaint.shader = RadialGradient(
                w * 0.5f,
                h * 0.5f,
                max(w, h) * 0.78f,
                intArrayOf(0x00000000, 0x59000000),
                floatArrayOf(0.32f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, w, h, vignettePaint)
        canvas.restoreToCount(saveCount)
    }

    companion object {
        // 1000π 为 Shader 中 sin/cos(time * 2.0) 与降级旋转的整数倍周期，长时间播放回绕零跳变
        private const val PHASE_WRAP_PERIOD = (PI * 1000.0).toFloat()
        private val random = java.util.Random()

        /**
         * 在工作线程预处理封面双贴图纹理并构建网格顶点与 Shader 资源。
         *
         * @param subdivision 每个控制点片元的细分段数（默认 26，越大曲面越平滑）
         */
        @WorkerThread
        fun prepareAlbum(bitmap: Bitmap, subdivision: Int = 26, preset: ControlPointPreset? = null): MeshAlbum {
            val source = if (bitmap.isRecycled) {
                Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(0xFF2B2D38.toInt())
                }
            } else {
                bitmap.copy(Bitmap.Config.ARGB_8888, false)
                    ?: Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(0xFF2B2D38.toInt())
                    }
            }
            val (artworkBitmap, lyricsBitmap) = try {
                AlbumTextureProcessor.processVariants(source)
            } finally {
                if (source !== bitmap && !source.isRecycled) source.recycle()
            }

            // 80% 概率选用预设拓扑，20% 概率随机生成控制点网格
            val selectedPreset = preset ?: if (random.nextFloat() < 0.8f) {
                CONTROL_POINT_PRESETS[random.nextInt(CONTROL_POINT_PRESETS.size)]
            } else {
                generateControlPoints(random = kotlin.random.Random(random.nextLong()))
            }

            val mesh = BHPMesh(selectedPreset.width, selectedPreset.height).apply {
                resetSubdivision(subdivision)
                configureFromPreset(selectedPreset)
            }
            val vertices = checkNotNull(mesh.buffer)
            val vertexCount = vertices.capacity() / 7
            require(vertexCount <= 65536) { "Mesh exceeds Canvas index range" }

            val positions = FloatArray(vertexCount * 2)
            val textureCoordinates = FloatArray(vertexCount * 2)
            for (i in 0 until vertexCount) {
                positions[i * 2] = vertices[i * 7]
                positions[i * 2 + 1] = vertices[i * 7 + 1]
                textureCoordinates[i * 2] = vertices[i * 7 + 5]
                textureCoordinates[i * 2 + 1] = vertices[i * 7 + 6]
            }
            val indexBuffer = mesh.generateIndexBuffer()
            val indices = ShortArray(mesh.indices) { indexBuffer[it].toShort() }

            val runtimeShader: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                createRuntimeShaderApi33(artworkBitmap, lyricsBitmap)
            } else {
                null
            }
            return MeshAlbum(artworkBitmap, lyricsBitmap, positions, textureCoordinates, indices, runtimeShader)
        }

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        private fun createRuntimeShaderApi33(artworkBitmap: Bitmap, lyricsBitmap: Bitmap): RuntimeShader {
            return RuntimeShader(ShaderSource.MESH_SHADER).apply {
                setInputShader(
                    "albumTexture",
                    BitmapShader(artworkBitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
                        setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
                    }
                )
                setInputShader(
                    "lyricsTexture",
                    BitmapShader(lyricsBitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR).apply {
                        setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
                    }
                )
                setFloatUniform("lyricsMix", 0f)
                setFloatUniform("textureSize", artworkBitmap.width.toFloat(), artworkBitmap.height.toFloat())
                setFloatUniform("audioResponse", 1f, 1f, 1f)
            }
        }
    }
}
