package com.example.seteasecloudmusic.feature.main.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import com.example.seteasecloudmusic.core.ui.adaptive.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import top.yukonga.miuix.kmp.basic.Icon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.seteasecloudmusic.feature.player.presentation.NowPlayingScreen
import com.example.seteasecloudmusic.feature.player.presentation.PlayerViewModel
import com.kyant.shapes.RoundedRectangle
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import com.example.seteasecloudmusic.R
import com.example.seteasecloudmusic.feature.player.presentation.LocalPlayerArtwork
import com.example.seteasecloudmusic.feature.player.presentation.PlayerArtworkPlaceholderColor
import com.example.seteasecloudmusic.feature.player.presentation.isUsable
import com.example.seteasecloudmusic.feature.player.presentation.mix
import com.example.seteasecloudmusic.feature.player.presentation.playerArtworkRect
import com.example.seteasecloudmusic.feature.player.presentation.playerBackgroundAlpha
import com.example.seteasecloudmusic.feature.player.presentation.playerContainerCornerRadius
import com.example.seteasecloudmusic.feature.player.presentation.playerContainerRect
import com.example.seteasecloudmusic.feature.player.presentation.playerContentAlpha
import com.example.seteasecloudmusic.feature.player.presentation.playerTopAnchoredArtworkRect
import com.example.seteasecloudmusic.feature.player.presentation.normalizeHighResCoverUrl
import com.example.seteasecloudmusic.feature.player.presentation.rememberHighResArtworkRequest
import com.example.seteasecloudmusic.feature.player.presentation.rememberPlayerScreenCornerRadiusPx
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.first

@Composable
internal fun NowPlayingTransitionLayer(
    playerViewModel: PlayerViewModel,
    progress: State<Float>,
    artworkUrl: String?,
    sourceContainerBounds: Rect?,
    sourceArtworkBounds: Rect?,
    targetArtworkBounds: Rect?,
    targetArtworkCorner: Dp,
    targetArtworkShadow: Dp,
    targetArtworkTrackTop: Boolean,
    onHostBoundsChanged: (Rect) -> Unit,
    onTargetArtworkBoundsChanged: (Rect) -> Unit,
    onTargetArtworkCornerChanged: (Dp) -> Unit,
    onTargetArtworkShadowChanged: (Dp) -> Unit,
    onTargetArtworkTrackTopChanged: (Boolean) -> Unit,
    onGrabberDragStart: () -> Unit,
    onGrabberDragDelta: (Float) -> Unit,
    onGrabberDragEnd: (Float) -> Unit,
    onClose: () -> Unit
) {
    var hostBounds by remember { mutableStateOf(Rect.Zero) }
    val screenCornerPx = rememberPlayerScreenCornerRadiusPx(hostBounds)

    val canShareArtwork = remember(sourceArtworkBounds, targetArtworkBounds) {
        sourceArtworkBounds?.isUsable() == true && targetArtworkBounds?.isUsable() == true
    }

    val backgroundAlpha = remember(progress) {
        derivedStateOf { playerBackgroundAlpha(progress.value) }
    }
    val contentAlpha = remember(progress) {
        derivedStateOf { playerContentAlpha(progress.value) }
    }
    val targetArtworkAlpha = remember(progress, canShareArtwork) {
        derivedStateOf {
            if (!canShareArtwork) {
                progress.value.coerceIn(0f, 1f)
            } else if (progress.value >= 0.998f) {
                1f
            } else {
                0f
            }
        }
    }
    val enableLightStatusBar by remember(progress) {
        derivedStateOf { progress.value > 0.55f }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(10f)
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInRoot()
                if (hostBounds != bounds) {
                    hostBounds = bounds
                    onHostBoundsChanged(bounds)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val srcContainer = sourceContainerBounds
                    if (p < 0.999f && srcContainer?.isUsable() == true && hostBounds.isUsable()) {
                        val currentContainer = playerContainerRect(srcContainer, hostBounds, p)
                            .translate(-hostBounds.topLeft)
                        val radius = playerContainerCornerRadius(
                            source = srcContainer.height * 0.5f,
                            target = screenCornerPx,
                            progress = p
                        )
                        shape = object : Shape {
                            override fun createOutline(
                                size: Size,
                                layoutDirection: LayoutDirection,
                                density: Density
                            ): Outline = Outline.Rounded(
                                RoundRect(currentContainer, CornerRadius(radius, radius))
                            )
                        }
                        clip = true
                    } else {
                        clip = false
                    }
                }
        ) {
            NowPlayingScreen(
                playerViewModel = playerViewModel,
                onClose = onClose,
                artworkAlpha = targetArtworkAlpha,
                onArtworkBoundsChanged = onTargetArtworkBoundsChanged,
                enableLightStatusBarSwitch = enableLightStatusBar,
                contentAlpha = contentAlpha,
                backgroundAlpha = backgroundAlpha,
                onArtworkCornerRadiusChanged = onTargetArtworkCornerChanged,
                onArtworkShadowChanged = onTargetArtworkShadowChanged,
                onArtworkTrackTopChanged = onTargetArtworkTrackTopChanged,
                onGrabberDragStart = onGrabberDragStart,
                onGrabberDragDelta = onGrabberDragDelta,
                onGrabberDragEnd = onGrabberDragEnd
            )
        }

        if (canShareArtwork && sourceArtworkBounds != null && targetArtworkBounds != null) {
            MovingPlayerArtwork(
                imageUrl = artworkUrl,
                sourceBounds = sourceArtworkBounds,
                targetBounds = targetArtworkBounds,
                sourceContainerBounds = sourceContainerBounds,
                hostBounds = hostBounds,
                targetCorner = targetArtworkCorner,
                targetShadow = targetArtworkShadow,
                trackContainerTop = targetArtworkTrackTop,
                progress = progress,
                visible = targetArtworkAlpha.value < 0.5f
            )
        }
    }
}

@Composable
private fun MovingPlayerArtwork(
    imageUrl: String?,
    sourceBounds: Rect,
    targetBounds: Rect,
    sourceContainerBounds: Rect?,
    hostBounds: Rect,
    targetCorner: Dp,
    targetShadow: Dp,
    trackContainerTop: Boolean,
    progress: State<Float>,
    visible: Boolean
) {
    if (!visible || !sourceBounds.isUsable() || !targetBounds.isUsable()) {
        return
    }

    val density = LocalDensity.current
    val sharedArtwork = LocalPlayerArtwork.current
    val baseWidthDp = with(density) { targetBounds.width.coerceAtLeast(1f).toDp() }
    val baseHeightDp = with(density) { targetBounds.height.coerceAtLeast(1f).toDp() }
    val sourceCornerPx = with(density) { 7.dp.toPx() } // 迷你条封面初始圆角（与 MiniPlayerArtwork 对齐）
    val targetCornerPx = with(density) { targetCorner.toPx() }
    val targetShadowPx = with(density) { targetShadow.toPx() }

    Box(
        modifier = Modifier
            .size(baseWidthDp, baseHeightDp)
            .graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                val worldRect = if (trackContainerTop && sourceContainerBounds?.isUsable() == true && hostBounds.isUsable()) {
                    playerTopAnchoredArtworkRect(
                        source = sourceBounds,
                        target = targetBounds,
                        sourceContainer = sourceContainerBounds,
                        targetContainer = hostBounds,
                        progress = p
                    )
                } else {
                    playerArtworkRect(
                        source = sourceBounds,
                        target = targetBounds,
                        progress = p
                    )
                }
                val localRect = if (hostBounds.isUsable()) {
                    worldRect.translate(-hostBounds.topLeft)
                } else {
                    worldRect
                }

                val currentScaleX = (localRect.width / size.width.coerceAtLeast(1f)).coerceAtLeast(0.001f)
                val currentScaleY = (localRect.height / size.height.coerceAtLeast(1f)).coerceAtLeast(0.001f)

                transformOrigin = TransformOrigin(0f, 0f)
                translationX = localRect.left
                translationY = localRect.top
                scaleX = currentScaleX
                scaleY = currentScaleY
                alpha = 1f

                val visualCornerPx = mix(sourceCornerPx, targetCornerPx, p)
                val localCornerPx = visualCornerPx / minOf(currentScaleX, currentScaleY)
                shape = RoundedRectangle(with(density) { localCornerPx.toDp() })
                clip = true

                shadowElevation = (targetShadowPx * p) / currentScaleX
                // 展开过渡期间封面的环境光与主投影透明度
                ambientShadowColor = Color.Black.copy(alpha = 0.65f)
                spotShadowColor = Color.Black.copy(alpha = 0.80f)
            }
            .background(PlayerArtworkPlaceholderColor),
        contentAlignment = Alignment.Center
    ) {
        if (!imageUrl.isNullOrBlank()) {
            val normalizedUrl = remember(imageUrl) { normalizeHighResCoverUrl(imageUrl) }
            val painter = sharedArtwork?.takeIf { it.first == normalizedUrl }?.second
            if (painter != null) {
                Image(
                    painter = painter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = rememberHighResArtworkRequest(imageUrl),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.High,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Icon(
                painter = painterResource(id = R.drawable.ic_mini_play),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
