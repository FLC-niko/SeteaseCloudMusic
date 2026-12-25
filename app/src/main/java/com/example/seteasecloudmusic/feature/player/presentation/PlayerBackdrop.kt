package com.example.seteasecloudmusic.feature.player.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.example.seteasecloudmusic.core.model.Track
import com.example.seteasecloudmusic.core.ui.theme.AppTheme
import com.kyant.backdrop.backdrops.LayerBackdrop

/** 窄屏、大屏与播放弹窗共用的封面动态流体背景采样层。 */
internal val LocalPlayerBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** 窄屏、大屏与播控面板共用的封面背景组件（可随设置开关切换动态流体或静态网格渐变）。 */
@Composable
internal fun PlayerBackdrop(
    track: Track?,
    modifier: Modifier = Modifier,
    isPlaying: Boolean = false,
    fluidAnimationEnabled: Boolean = AppTheme.playerFluidBackgroundEnabled,
    lyricsMix: Float = 0f,
    audioReactiveEnabled: Boolean = AppTheme.playerAudioReactiveBackgroundEnabled
) {
    AppleMusicBackground(
        coverUrl = track?.coverUrl,
        isPlaying = isPlaying,
        modifier = modifier,
        fluidAnimationEnabled = fluidAnimationEnabled,
        lyricsMix = lyricsMix,
        audioReactiveEnabled = audioReactiveEnabled
    )
}
