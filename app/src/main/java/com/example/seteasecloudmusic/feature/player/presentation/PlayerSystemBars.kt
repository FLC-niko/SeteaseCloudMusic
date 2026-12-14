package com.example.seteasecloudmusic.feature.player.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.seteasecloudmusic.core.ui.adaptive.LocalAdaptiveWindow
import com.example.seteasecloudmusic.core.ui.theme.AppTheme

@Composable
private fun isLandscapePlayerWindow(): Boolean {
    val window = LocalAdaptiveWindow.current
    if (window.width > 0.dp && window.height > 0.dp) {
        return window.width > window.height
    }
    return LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
}

/**
 * 进入全屏播放器时将系统状态栏与导航栏图标设为浅色以适配深色背景，横屏态隐藏状态栏与导航栏（支持滑动临时呼出），退出时恢复应用主题与系统栏显示。
 */
@Composable
internal fun PlayerSystemBars(
    hideSystemBars: Boolean = isLandscapePlayerWindow()
) {
    val view = LocalView.current
    val isAppDark by rememberUpdatedState(AppTheme.isDark)
    DisposableEffect(view, hideSystemBars) {
        fun findActivity(context: Context): Activity? = when (context) {
            is Activity -> context
            is ContextWrapper -> findActivity(context.baseContext)
            else -> null
        }
        val controller = findActivity(view.context)?.let { WindowCompat.getInsetsController(it.window, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false

        var focusListener: ViewTreeObserver.OnWindowFocusChangeListener? = null
        if (hideSystemBars && controller != null) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            val listener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
                if (hasFocus) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                }
            }
            if (view.viewTreeObserver.isAlive) {
                view.viewTreeObserver.addOnWindowFocusChangeListener(listener)
                focusListener = listener
            }
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            focusListener?.let { listener ->
                if (view.viewTreeObserver.isAlive) {
                    view.viewTreeObserver.removeOnWindowFocusChangeListener(listener)
                }
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
            controller?.isAppearanceLightStatusBars = !isAppDark
            controller?.isAppearanceLightNavigationBars = !isAppDark
        }
    }
}
