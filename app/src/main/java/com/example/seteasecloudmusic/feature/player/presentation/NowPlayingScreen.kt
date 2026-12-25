package com.example.seteasecloudmusic.feature.player.presentation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.seteasecloudmusic.core.player.PlayerStatus
import com.example.seteasecloudmusic.core.ui.components.LocalGlassBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp

/**
 * 全屏播放器入口容器，负责配置系统栏浅深色状态、共享流体背景采样层与内容渲染。
 */
@Composable
fun NowPlayingScreen(
    playerViewModel: PlayerViewModel,
    onClose: () -> Unit,
    artworkAlpha: State<Float>,
    onArtworkBoundsChanged: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    enableLightStatusBarSwitch: Boolean = true,
    contentAlpha: State<Float>? = null,
    backgroundAlpha: State<Float>? = null,
    onArtworkCornerRadiusChanged: (Dp) -> Unit = {},
    onArtworkShadowChanged: (Dp) -> Unit = {},
    onArtworkTrackTopChanged: (Boolean) -> Unit = {},
    onGrabberDragStart: (() -> Unit)? = null,
    onGrabberDragDelta: ((Float) -> Unit)? = null,
    onGrabberDragEnd: ((Float) -> Unit)? = null
) {
    if (enableLightStatusBarSwitch) {
        PlayerSystemBars()
    }
    val state by playerViewModel.playbackState.collectAsStateWithLifecycle()
    val background = rememberLayerBackdrop { drawContent() }
    var isLyricsPage by rememberSaveable { mutableStateOf(false) }
    val lyricsMix by animateFloatAsState(
        targetValue = if (isLyricsPage) 1f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "playerBackdropLyricsMix"
    )
    Box(modifier.fillMaxSize()) {
        PlayerBackdrop(
            track = state.currentTrack,
            modifier = Modifier.graphicsLayer { alpha = backgroundAlpha?.value ?: 1f }.layerBackdrop(background),
            isPlaying = state.status == PlayerStatus.PLAYING || state.status == PlayerStatus.BUFFERING,
            lyricsMix = lyricsMix
        )
        CompositionLocalProvider(LocalPlayerBackdrop provides background, LocalGlassBackdrop provides background) {
    NativePlayerScreen(
        playerViewModel = playerViewModel,
        onClose = onClose,
        artworkAlpha = artworkAlpha,
        onArtworkBoundsChanged = onArtworkBoundsChanged,
        modifier = Modifier.fillMaxSize(),
        contentAlpha = contentAlpha,
        backgroundAlpha = backgroundAlpha,
        onArtworkCornerRadiusChanged = onArtworkCornerRadiusChanged,
        onArtworkShadowChanged = onArtworkShadowChanged,
        onArtworkTrackTopChanged = onArtworkTrackTopChanged,
        onGrabberDragStart = onGrabberDragStart,
        onGrabberDragDelta = onGrabberDragDelta,
        onGrabberDragEnd = onGrabberDragEnd,
        onLyricsPageChanged = { isLyricsPage = it }
    )
        }
    }
}
