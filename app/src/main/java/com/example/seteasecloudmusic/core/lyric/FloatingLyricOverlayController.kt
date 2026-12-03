package com.example.seteasecloudmusic.core.lyric

import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.core.net.toUri
import com.example.seteasecloudmusic.core.settings.PlayerSettingsManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 全局系统悬浮窗歌词控制器：
 * 管理 `TYPE_APPLICATION_OVERLAY` 悬浮窗口的生命周期、权限校验、实时坐标/宽度/颜色更新，
 * 并在播放状态、歌词行切换、预览状态及屏幕旋转时同步刷新窗口布局。
 */
@Singleton
class FloatingLyricOverlayController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val playerSettingsManager: PlayerSettingsManager
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var config: FloatingLyricConfig = playerSettingsManager.floatingLyricConfig.value
    private var isPlaying: Boolean = false
    private var isPreviewActive: Boolean = false
    private var currentLineData: FloatingLyricLineData = FloatingLyricLineData.EMPTY
    private var lastPositionMs: Long = 0L
    private var lastPlaybackSpeed: Float = 1f

    private var overlayView: FloatingLyricView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAttached: Boolean = false
    private var configCallbacksRegistered: Boolean = false

    private val componentCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) {
            runOnMain { syncOverlay() }
        }

        @Deprecated("Deprecated in Java")
        override fun onLowMemory() = Unit
    }

    init {
        mainScope.launch {
            playerSettingsManager.floatingLyricConfig.collect { latest ->
                config = latest
                syncOverlay()
            }
        }
    }

    fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(context)

    fun createOverlayPermissionIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:${context.packageName}".toUri()
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun updatePlaybackState(playing: Boolean) {
        runOnMain {
            if (isPlaying != playing) {
                isPlaying = playing
                syncOverlay()
            }
        }
    }

    fun updateLyric(text: String) {
        val trimmed = text.trim()
        val lineData = if (trimmed.isEmpty()) {
            FloatingLyricLineData.EMPTY
        } else {
            FloatingLyricLineData(text = trimmed)
        }
        updateLyricLine(lineData, lastPositionMs, lastPlaybackSpeed)
    }

    fun updateLyricLine(
        lineData: FloatingLyricLineData,
        positionMs: Long,
        playbackSpeed: Float = 1f
    ) {
        runOnMain {
            lastPositionMs = positionMs.coerceAtLeast(0L)
            lastPlaybackSpeed = if (playbackSpeed > 0f && !playbackSpeed.isNaN()) playbackSpeed else 1f
            if (currentLineData != lineData) {
                currentLineData = lineData
                syncOverlay()
            } else if (isAttached) {
                overlayView?.updatePlaybackClock(lastPositionMs, lastPlaybackSpeed, isPlaying)
            }
        }
    }

    fun updatePlaybackClock(
        positionMs: Long,
        playbackSpeed: Float = 1f,
        playing: Boolean = isPlaying
    ) {
        runOnMain {
            lastPositionMs = positionMs.coerceAtLeast(0L)
            lastPlaybackSpeed = if (playbackSpeed > 0f && !playbackSpeed.isNaN()) playbackSpeed else 1f
            val playingChanged = isPlaying != playing
            isPlaying = playing
            if (playingChanged) {
                syncOverlay()
            } else if (isAttached) {
                overlayView?.updatePlaybackClock(lastPositionMs, lastPlaybackSpeed, isPlaying)
            }
        }
    }

    fun onPlaybackStopped() {
        runOnMain {
            isPlaying = false
            currentLineData = FloatingLyricLineData.EMPTY
            lastPositionMs = 0L
            syncOverlay()
        }
    }

    fun setPreviewActive(active: Boolean) {
        runOnMain {
            if (isPreviewActive != active) {
                isPreviewActive = active
                syncOverlay()
            }
        }
    }

    fun refreshOverlayState() {
        runOnMain { syncOverlay() }
    }

    private inline fun runOnMain(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainScope.launch { block() }
        }
    }

    private fun syncOverlay() {
        val shouldShow = FloatingLyricLayoutCalculator.shouldShowOverlay(
            enabled = config.enabled,
            hasPermission = hasOverlayPermission(),
            isPlaying = isPlaying,
            isPreviewActive = isPreviewActive,
            lyricText = currentLineData.text
        )

        if (!shouldShow) {
            detachOverlay()
            return
        }

        val (screenWidthPx, screenHeightPx) = resolveScreenSizePx()
        val density = context.resources.displayMetrics.density
        val bounds = FloatingLyricLayoutCalculator.calculateWindowBounds(
            config = config,
            screenWidthPx = screenWidthPx,
            screenHeightPx = screenHeightPx,
            density = density
        )
        if (bounds.widthPx <= 0 || bounds.heightPx <= 0) {
            detachOverlay()
            return
        }

        val displayLineData = when {
            currentLineData.text.isNotBlank() && (isPlaying || isPreviewActive) -> currentLineData
            isPreviewActive -> FloatingLyricLineData(text = FloatingLyricConfig.PREVIEW_SAMPLE_LYRIC)
            else -> FloatingLyricLineData.EMPTY
        }

        val view = overlayView ?: FloatingLyricView(context).also { overlayView = it }
        view.setLyricColor(config.colorArgb)
        view.setPreviewOutlineEnabled(isPreviewActive)
        view.setLyricLine(
            lineData = displayLineData,
            positionMs = lastPositionMs,
            playbackSpeed = lastPlaybackSpeed,
            isPlaying = isPlaying
        )

        val params = layoutParams ?: createLayoutParams(bounds).also { layoutParams = it }
        val boundsChanged = params.x != bounds.xPx ||
            params.y != bounds.yPx ||
            params.width != bounds.widthPx ||
            params.height != bounds.heightPx
        params.x = bounds.xPx
        params.y = bounds.yPx
        params.width = bounds.widthPx
        params.height = bounds.heightPx

        if (!isAttached) {
            val added = runCatching {
                windowManager.addView(view, params)
            }.onFailure { e ->
                Log.w(TAG, "Failed to add floating lyric overlay view", e)
            }.isSuccess
            if (added) {
                isAttached = true
                registerConfigCallbacks()
            }
        } else if (boundsChanged) {
            runCatching {
                windowManager.updateViewLayout(view, params)
            }.onFailure { e ->
                Log.w(TAG, "Failed to update floating lyric overlay layout", e)
                isAttached = false
                unregisterConfigCallbacks()
            }
        }
    }

    private fun detachOverlay() {
        val view = overlayView
        if (isAttached && view != null) {
            runCatching {
                windowManager.removeViewImmediate(view)
            }.onFailure { e ->
                Log.w(TAG, "Failed to remove floating lyric overlay view", e)
            }
        }
        isAttached = false
        unregisterConfigCallbacks()
    }

    private fun registerConfigCallbacks() {
        if (!configCallbacksRegistered) {
            runCatching { context.registerComponentCallbacks(componentCallbacks) }
            configCallbacksRegistered = true
        }
    }

    private fun unregisterConfigCallbacks() {
        if (configCallbacksRegistered) {
            runCatching { context.unregisterComponentCallbacks(componentCallbacks) }
            configCallbacksRegistered = false
        }
    }

    private fun createLayoutParams(bounds: FloatingLyricWindowBounds): WindowManager.LayoutParams {
        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

        return WindowManager.LayoutParams(
            bounds.widthPx,
            bounds.heightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = bounds.xPx
            y = bounds.yPx
            windowAnimations = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            } else {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }

    private fun resolveScreenSizePx(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(metrics)
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private companion object {
        private const val TAG = "FloatingLyricOverlay"
    }
}
