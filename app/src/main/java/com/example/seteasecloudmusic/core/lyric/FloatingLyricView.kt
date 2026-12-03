package com.example.seteasecloudmusic.core.lyric

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.SystemClock
import android.text.TextPaint
import android.util.TypedValue
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.graphics.ColorUtils
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * 轻量级纯原生 Canvas 悬浮歌词视图：
 * - 柔和轻微阴影提升可读性；
 * - 逐字歌词存在时，根据播放时钟逐帧平滑追随当前演唱位置，唱至末尾后自动停驻；
 * - 无逐字歌词时，按行时长单次线性滚动并在末尾静止（不再循环回滚）；
 * - 预览态下绘制半透明边界指示框以便精确调节位置与宽度，常规播放时背景完全透明。
 */
internal class FloatingLyricView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density
    private val horizontalPaddingPx = (6f * density).toInt()
    private val borderRadiusPx = 8f * density
    private val borderStrokeWidthPx = 1f * density
    private val shadowRadiusPx = 1.1f * density
    private val shadowDyPx = 0.4f * density
    private val maxFadeWidthPx = 14f * density
    private val marqueeEndExtraPx = 2f * density

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            13.5f,
            context.resources.displayMetrics
        )
        typeface = Typeface.create(Typeface.DEFAULT, 600, false)
        color = FloatingLyricConfig.DEFAULT_COLOR_ARGB
    }

    private val previewFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val previewStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = borderStrokeWidthPx
    }
    private val previewRect = RectF()

    private val edgeFadePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private var leftFadeShader: Shader? = null
    private var rightFadeShader: Shader? = null
    private var activeFadeWidthPx: Float = 0f

    private var currentLineData: FloatingLyricLineData = FloatingLyricLineData.EMPTY
    private var measuredWordSpans: List<MeasuredWordSpan> = emptyList()
    private var currentColorArgb: Int = FloatingLyricConfig.DEFAULT_COLOR_ARGB
    private var previewOutlineEnabled: Boolean = false

    private var textWidthPx: Float = 0f
    private var scrollOffsetPx: Float = 0f
    private var maxScrollPx: Float = 0f
    private var textAlpha: Int = 255

    private var clockAnchorPositionMs: Long = 0L
    private var clockAnchorElapsedMs: Long = 0L
    private var clockPlaybackSpeed: Float = 1f
    private var clockIsPlaying: Boolean = false
    private var lastFrameElapsedMs: Long = 0L
    private var wordTrackingScheduled: Boolean = false

    private var marqueeAnimator: ValueAnimator? = null
    private var fadeInAnimator: ValueAnimator? = null
    private var pendingMarqueeStart: Runnable? = null

    private val wordTrackFrameRunnable = object : Runnable {
        override fun run() {
            wordTrackingScheduled = false
            if (!isAttachedToWindow || visibility != VISIBLE) return
            if (!currentLineData.hasWordTiming || measuredWordSpans.isEmpty() || maxScrollPx <= 1f || !clockIsPlaying) {
                return
            }

            val nowElapsed = SystemClock.elapsedRealtime()
            val dtSec = if (lastFrameElapsedMs > 0L) {
                ((nowElapsed - lastFrameElapsedMs).coerceIn(1L, 100L)) / 1000f
            } else {
                0.016f
            }
            lastFrameElapsedMs = nowElapsed

            val estimatedPosMs = estimateCurrentPositionMs(nowElapsed)
            val availableWidth = availableTextWidthPx()
            val targetScrollPx = FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(
                positionMs = estimatedPosMs,
                spans = measuredWordSpans,
                textWidthPx = textWidthPx,
                availableWidthPx = availableWidth,
                maxScrollPx = maxScrollPx
            )

            val diff = targetScrollPx - scrollOffsetPx
            if (abs(diff) < 0.35f) {
                scrollOffsetPx = targetScrollPx
            } else {
                val alpha = 1f - exp(-dtSec * 14f)
                scrollOffsetPx = (scrollOffsetPx + diff * alpha).coerceIn(0f, maxScrollPx)
            }
            invalidate()

            val lastWordEnd = measuredWordSpans.last().endTimeMs.toLong()
            if (estimatedPosMs > lastWordEnd + 350L && abs(targetScrollPx - scrollOffsetPx) < 0.35f) {
                scrollOffsetPx = targetScrollPx
                invalidate()
                return
            }

            wordTrackingScheduled = true
            postOnAnimation(this)
        }
    }

    init {
        setPadding(horizontalPaddingPx, 0, horizontalPaddingPx, 0)
        setWillNotDraw(false)
        applyColorAndShadow(currentColorArgb)
    }

    fun setLyricColor(argb: Int) {
        val opaque = argb or 0xFF000000.toInt()
        if (opaque == currentColorArgb) return
        currentColorArgb = opaque
        applyColorAndShadow(opaque)
        invalidate()
    }

    fun setPreviewOutlineEnabled(enabled: Boolean) {
        if (previewOutlineEnabled == enabled) return
        previewOutlineEnabled = enabled
        invalidate()
    }

    fun setLyricLine(
        lineData: FloatingLyricLineData,
        positionMs: Long,
        playbackSpeed: Float,
        isPlaying: Boolean
    ) {
        updateClockAnchor(positionMs, playbackSpeed, isPlaying)

        val lineChanged = lineData.text != currentLineData.text ||
            lineData.startTimeMs != currentLineData.startTimeMs ||
            lineData.endTimeMs != currentLineData.endTimeMs ||
            lineData.wordTimings != currentLineData.wordTimings

        if (lineChanged) {
            currentLineData = lineData
            textWidthPx = if (lineData.text.isEmpty()) 0f else textPaint.measureText(lineData.text)
            measuredWordSpans = measureWordSpans(lineData)
            restartFadeIn()
            reconfigureScrolling(snapToCurrentWord = true)
            invalidate()
        } else if (currentLineData.hasWordTiming && maxScrollPx > 1f) {
            if (clockIsPlaying) {
                ensureWordTrackingRunning()
            } else {
                stopWordTracking()
            }
        }
    }

    fun updatePlaybackClock(
        positionMs: Long,
        playbackSpeed: Float,
        isPlaying: Boolean
    ) {
        updateClockAnchor(positionMs, playbackSpeed, isPlaying)
        if (currentLineData.hasWordTiming && maxScrollPx > 1f && measuredWordSpans.isNotEmpty()) {
            val target = FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(
                positionMs = positionMs,
                spans = measuredWordSpans,
                textWidthPx = textWidthPx,
                availableWidthPx = availableTextWidthPx(),
                maxScrollPx = maxScrollPx
            )
            if (abs(target - scrollOffsetPx) > 24f && target < scrollOffsetPx) {
                // 向回拖动进度条时立即同步或唤醒追随
                scrollOffsetPx = target
                invalidate()
            }
            if (clockIsPlaying) {
                ensureWordTrackingRunning()
            } else {
                stopWordTracking()
            }
        }
    }

    private fun updateClockAnchor(positionMs: Long, playbackSpeed: Float, isPlaying: Boolean) {
        clockAnchorPositionMs = positionMs.coerceAtLeast(0L)
        clockAnchorElapsedMs = SystemClock.elapsedRealtime()
        clockPlaybackSpeed = if (playbackSpeed > 0f && !playbackSpeed.isNaN()) playbackSpeed else 1f
        clockIsPlaying = isPlaying
    }

    private fun estimateCurrentPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        if (!clockIsPlaying) return clockAnchorPositionMs
        val elapsedDelta = (nowElapsedMs - clockAnchorElapsedMs).coerceAtLeast(0L)
        return clockAnchorPositionMs + (elapsedDelta * clockPlaybackSpeed).roundToLong()
    }

    private fun measureWordSpans(lineData: FloatingLyricLineData): List<MeasuredWordSpan> {
        if (!lineData.hasWordTiming || lineData.text.isEmpty()) return emptyList()
        val text = lineData.text
        val len = text.length
        return lineData.wordTimings.mapNotNull { timing ->
            val start = timing.startCharIndex.coerceIn(0, len)
            val end = timing.endCharIndex.coerceIn(start, len)
            if (end <= start) {
                null
            } else {
                val startX = if (start == 0) 0f else textPaint.measureText(text, 0, start)
                val endX = textPaint.measureText(text, 0, end)
                MeasuredWordSpan(
                    startX = startX,
                    endX = endX,
                    startTimeMs = timing.startTimeMs,
                    endTimeMs = timing.endTimeMs
                )
            }
        }
    }

    private fun availableTextWidthPx(): Float {
        return (width - paddingLeft - paddingRight).coerceAtLeast(0).toFloat()
    }

    private fun applyColorAndShadow(opaqueColor: Int) {
        textPaint.color = opaqueColor
        val luminance = ColorUtils.calculateLuminance(opaqueColor)
        val shadowColor = if (luminance < 0.25) {
            Color.argb(38, 255, 255, 255)
        } else {
            Color.argb(42, 0, 0, 0)
        }
        textPaint.setShadowLayer(shadowRadiusPx, 0f, shadowDyPx, shadowColor)

        previewFillPaint.color = if (luminance < 0.35) {
            Color.argb(56, 255, 255, 255)
        } else {
            Color.argb(46, 0, 0, 0)
        }
        previewStrokePaint.color = ColorUtils.setAlphaComponent(opaqueColor, 140)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        previewRect.set(
            borderStrokeWidthPx * 0.5f,
            borderStrokeWidthPx * 0.5f,
            (w - borderStrokeWidthPx * 0.5f).coerceAtLeast(borderStrokeWidthPx),
            (h - borderStrokeWidthPx * 0.5f).coerceAtLeast(borderStrokeWidthPx)
        )
        val fadeWidth = min(maxFadeWidthPx, w * 0.2f).coerceAtLeast(0f)
        activeFadeWidthPx = fadeWidth
        if (fadeWidth > 0f && w > 0) {
            leftFadeShader = LinearGradient(
                0f, 0f, fadeWidth, 0f,
                Color.TRANSPARENT, Color.BLACK,
                Shader.TileMode.CLAMP
            )
            rightFadeShader = LinearGradient(
                w - fadeWidth, 0f, w.toFloat(), 0f,
                Color.BLACK, Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        } else {
            leftFadeShader = null
            rightFadeShader = null
        }
        reconfigureScrolling(snapToCurrentWord = true)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        reconfigureScrolling(snapToCurrentWord = false)
    }

    override fun onDetachedFromWindow() {
        cancelScrolling()
        fadeInAnimator?.cancel()
        fadeInAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility != VISIBLE) {
            cancelScrolling()
        } else {
            reconfigureScrolling(snapToCurrentWord = true)
        }
    }

    private fun restartFadeIn() {
        fadeInAnimator?.cancel()
        if (currentLineData.text.isEmpty()) {
            textAlpha = 255
            return
        }
        textAlpha = 60
        fadeInAnimator = ValueAnimator.ofInt(60, 255).apply {
            duration = 160L
            addUpdateListener { anim ->
                textAlpha = anim.animatedValue as Int
                invalidate()
            }
            start()
        }
    }

    private fun stopWordTracking() {
        if (wordTrackingScheduled) {
            removeCallbacks(wordTrackFrameRunnable)
            wordTrackingScheduled = false
        }
    }

    private fun ensureWordTrackingRunning() {
        if (!wordTrackingScheduled && isAttachedToWindow && visibility == VISIBLE) {
            lastFrameElapsedMs = SystemClock.elapsedRealtime()
            wordTrackingScheduled = true
            postOnAnimation(wordTrackFrameRunnable)
        }
    }

    private fun cancelLineMarquee() {
        pendingMarqueeStart?.let { removeCallbacks(it) }
        pendingMarqueeStart = null
        marqueeAnimator?.cancel()
        marqueeAnimator = null
    }

    private fun cancelScrolling() {
        cancelLineMarquee()
        stopWordTracking()
    }

    private fun reconfigureScrolling(snapToCurrentWord: Boolean) {
        cancelScrolling()
        val availableWidth = availableTextWidthPx()
        if (currentLineData.text.isEmpty() || availableWidth <= 0f || textWidthPx <= availableWidth) {
            maxScrollPx = 0f
            scrollOffsetPx = 0f
            return
        }
        maxScrollPx = (textWidthPx - availableWidth + marqueeEndExtraPx).coerceAtLeast(0f)
        if (maxScrollPx <= 1f) {
            scrollOffsetPx = 0f
            return
        }

        if (currentLineData.hasWordTiming && measuredWordSpans.isNotEmpty()) {
            if (snapToCurrentWord) {
                scrollOffsetPx = FloatingLyricScrollCalculator.calculateWordTimedScrollOffset(
                    positionMs = estimateCurrentPositionMs(),
                    spans = measuredWordSpans,
                    textWidthPx = textWidthPx,
                    availableWidthPx = availableWidth,
                    maxScrollPx = maxScrollPx
                )
            } else {
                scrollOffsetPx = scrollOffsetPx.coerceIn(0f, maxScrollPx)
            }
            if (isAttachedToWindow && visibility == VISIBLE && clockIsPlaying) {
                ensureWordTrackingRunning()
            }
        } else {
            scrollOffsetPx = 0f
            if (isAttachedToWindow && visibility == VISIBLE) {
                scheduleSinglePassLineMarquee()
            }
        }
    }

    private fun scheduleSinglePassLineMarquee() {
        val targetMax = maxScrollPx
        if (targetMax <= 1f || !isAttachedToWindow || visibility != VISIBLE) return
        val spec = FloatingLyricScrollCalculator.calculateLineMarqueeSpec(
            maxScrollPx = targetMax,
            lineStartTimeMs = currentLineData.startTimeMs,
            lineEndTimeMs = currentLineData.endTimeMs,
            density = density
        )
        val runnable = Runnable {
            if (!isAttachedToWindow || visibility != VISIBLE || targetMax <= 1f) return@Runnable
            marqueeAnimator = ValueAnimator.ofFloat(0f, targetMax).apply {
                duration = spec.durationMs
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    scrollOffsetPx = anim.animatedValue as Float
                    invalidate()
                }
                addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        marqueeAnimator = null
                    }
                })
                start()
            }
        }
        pendingMarqueeStart = runnable
        postDelayed(runnable, spec.initialDelayMs)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        if (previewOutlineEnabled) {
            canvas.drawRoundRect(previewRect, borderRadiusPx, borderRadiusPx, previewFillPaint)
            canvas.drawRoundRect(previewRect, borderRadiusPx, borderRadiusPx, previewStrokePaint)
        }

        val text = currentLineData.text
        if (text.isEmpty()) return

        val availableWidth = availableTextWidthPx()
        val fontMetrics = textPaint.fontMetrics
        val baseline = height * 0.5f - (fontMetrics.ascent + fontMetrics.descent) * 0.5f
        val drawX = if (textWidthPx <= availableWidth) {
            paddingLeft + (availableWidth - textWidthPx) * 0.5f
        } else {
            paddingLeft - scrollOffsetPx
        }

        textPaint.alpha = textAlpha

        val needLeftFade = maxScrollPx > 1f && scrollOffsetPx > 1f && leftFadeShader != null
        val needRightFade = maxScrollPx > 1f && scrollOffsetPx < maxScrollPx - 1f && rightFadeShader != null

        if (needLeftFade || needRightFade) {
            val saveCount = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
            canvas.clipRect(paddingLeft.toFloat(), 0f, (width - paddingRight).toFloat(), height.toFloat())
            canvas.drawText(text, drawX, baseline, textPaint)
            if (needLeftFade) {
                edgeFadePaint.shader = leftFadeShader
                canvas.drawRect(0f, 0f, activeFadeWidthPx, height.toFloat(), edgeFadePaint)
            }
            if (needRightFade) {
                edgeFadePaint.shader = rightFadeShader
                canvas.drawRect(width - activeFadeWidthPx, 0f, width.toFloat(), height.toFloat(), edgeFadePaint)
            }
            edgeFadePaint.shader = null
            canvas.restoreToCount(saveCount)
        } else {
            canvas.save()
            canvas.clipRect(paddingLeft.toFloat(), 0f, (width - paddingRight).toFloat(), height.toFloat())
            canvas.drawText(text, drawX, baseline, textPaint)
            canvas.restore()
        }
    }
}
