package com.example.seteasecloudmusic.feature.player.presentation.mesh

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.ColorUtils

/**
 * 流体背景封面取色预处理管线（参考 AMLL + MeiloX）：
 * 1. 缩放至 32x32 纹理
 * 2. 浮点空间合并色彩变换 + 高饱和大红/玫红柔化压制（避免红封面在音频律动时刺眼过曝）
 * 3. 输出双贴图变体：
 *    - `artworkTexture`（专辑页）：4 轮盒式模糊，过渡更平顺柔和，不抢大封面主体；
 *    - `lyricsTexture`（歌词页）：2 轮盒式模糊，保留略多空间层次，衬托白色歌词立体感。
 */
internal object AlbumTextureProcessor {
    private const val MAX_RED_SATURATION = 0.6f
    private const val MAX_RED_LUMINANCE = 0.16

    fun process(bitmap: Bitmap): Bitmap = processVariants(bitmap).first

    /**
     * 一次性生成专辑页（4 轮模糊）与歌词页（2 轮模糊）两份 32x32 预处理纹理。
     * 两份纹理共享相同色彩处理基底，可在 Shader 中平滑插值（`lyricsMix`）。
     */
    fun processVariants(bitmap: Bitmap): Pair<Bitmap, Bitmap> {
        val base = prepareColorBase(bitmap)
        val lyricsTexture = soften(base, passes = 2)
        val artworkCopy = lyricsTexture.copy(Bitmap.Config.ARGB_8888, false)
            ?: Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF282830.toInt()) }
        val artworkTexture = soften(artworkCopy, passes = 2)
        return artworkTexture to lyricsTexture
    }

    private fun prepareColorBase(bitmap: Bitmap): Bitmap {
        if (bitmap.isRecycled) {
            return Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
                eraseColor(0xFF282830.toInt())
            }
        }
        val w = 32
        val h = 32
        val img = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        try {
            img.getPixels(pixels, 0, w, 0, 0, w, h)
        } finally {
            if (img !== bitmap) img.recycle()
        }

        val hsl = FloatArray(3)
        for (i in pixels.indices) {
            val source = pixels[i]
            val original = transformColor(source, saturation = 3.0f)
            ColorUtils.colorToHSL(source, hsl)
            val strength = redCorrectionStrength(hsl[0], hsl[1])
            if (strength <= 0f) {
                pixels[i] = original
                continue
            }

            ColorUtils.colorToHSL(transformColor(source, saturation = 1.25f), hsl)
            hsl[1] = hsl[1].coerceAtMost(MAX_RED_SATURATION)
            val softened = ColorUtils.HSLToColor(hsl)
            var scale = 1f
            if (ColorUtils.calculateLuminance(softened) > MAX_RED_LUMINANCE) {
                var lo = 0f
                var hi = 1f
                repeat(10) {
                    val mid = (lo + hi) * 0.5f
                    val candidate = Color.rgb(
                        (Color.red(softened) * mid).toInt(),
                        (Color.green(softened) * mid).toInt(),
                        (Color.blue(softened) * mid).toInt()
                    )
                    if (ColorUtils.calculateLuminance(candidate) <= MAX_RED_LUMINANCE) {
                        lo = mid
                    } else {
                        hi = mid
                    }
                }
                scale = lo
            }
            pixels[i] = Color.argb(
                255,
                (Color.red(original) + (Color.red(softened) * scale - Color.red(original)) * strength).toInt().coerceIn(0, 255),
                (Color.green(original) + (Color.green(softened) * scale - Color.green(original)) * strength).toInt().coerceIn(0, 255),
                (Color.blue(original) + (Color.blue(softened) * scale - Color.blue(original)) * strength).toInt().coerceIn(0, 255)
            )
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }

    private fun transformColor(source: Int, saturation: Float): Int {
        var r = Color.red(source).toFloat()
        var g = Color.green(source).toFloat()
        var b = Color.blue(source).toFloat()

        // 1. contrast(0.4)
        r = (r - 128f) * 0.4f + 128f
        g = (g - 128f) * 0.4f + 128f
        b = (b - 128f) * 0.4f + 128f

        // 2. saturate(saturation)
        val gray = r * 0.3f + g * 0.59f + b * 0.11f
        r = gray + (r - gray) * saturation
        g = gray + (g - gray) * saturation
        b = gray + (b - gray) * saturation

        // 3. contrast(1.7)
        r = (r - 128f) * 1.7f + 128f
        g = (g - 128f) * 1.7f + 128f
        b = (b - 128f) * 1.7f + 128f

        // 4. brightness(0.75)
        r *= 0.75f
        g *= 0.75f
        b *= 0.75f

        return Color.argb(
            255,
            r.toInt().coerceIn(0, 255),
            g.toInt().coerceIn(0, 255),
            b.toInt().coerceIn(0, 255)
        )
    }

    private fun redCorrectionStrength(hue: Float, saturation: Float): Float {
        val hueWeight = when {
            hue <= 10f || hue >= 320f -> 1f
            hue < 25f -> smoothStep((25f - hue) / 15f)
            hue > 300f -> smoothStep((hue - 300f) / 20f)
            else -> 0f
        }
        val satWeight = smoothStep(((saturation - 0.45f) / 0.30f).coerceIn(0f, 1f))
        return hueWeight * satWeight
    }

    private fun smoothStep(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    private fun soften(bitmap: Bitmap, passes: Int): Bitmap {
        var texture = bitmap
        repeat(passes) {
            texture = boxBlurPass(texture, 2)
        }
        return texture
    }

    private fun boxBlurPass(bitmap: Bitmap, radius: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val src = IntArray(w * h)
        bitmap.getPixels(src, 0, w, 0, 0, w, h)

        val r = radius.coerceAtLeast(1)
        val invSize = 1f / (r * 2 + 1)

        val hR = FloatArray(w * h)
        val hG = FloatArray(w * h)
        val hB = FloatArray(w * h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var rr = 0f
                var gg = 0f
                var bb = 0f
                for (kx in -r..r) {
                    val sx = (x + kx).coerceIn(0, w - 1)
                    val pixel = src[y * w + sx]
                    rr += Color.red(pixel).toFloat()
                    gg += Color.green(pixel).toFloat()
                    bb += Color.blue(pixel).toFloat()
                }
                val idx = y * w + x
                hR[idx] = rr * invSize
                hG[idx] = gg * invSize
                hB[idx] = bb * invSize
            }
        }

        val dst = IntArray(w * h)
        for (x in 0 until w) {
            for (y in 0 until h) {
                var rr = 0f
                var gg = 0f
                var bb = 0f
                for (ky in -r..r) {
                    val sy = (y + ky).coerceIn(0, h - 1)
                    val idx = sy * w + x
                    rr += hR[idx]
                    gg += hG[idx]
                    bb += hB[idx]
                }
                dst[y * w + x] = Color.argb(
                    255,
                    (rr * invSize + 0.5f).toInt().coerceIn(0, 255),
                    (gg * invSize + 0.5f).toInt().coerceIn(0, 255),
                    (bb * invSize + 0.5f).toInt().coerceIn(0, 255)
                )
            }
        }

        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(dst, 0, w, 0, 0, w, h)
        if (bitmap !== result) bitmap.recycle()
        return result
    }
}

