package com.example.myapplication.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Default full album artwork display for the player stage.
 * Supports intuitive 2D gestures:
 * - Swipe left / right: Next / Previous track
 * - Swipe up / down: Switch to Lyrics view
 * Features subtle audio-pulse breathing and optional Better Visuals transitions between tracks.
 */
@Composable
fun TrackArtworkCard(
    trackId: String?,
    trackChangeDirection: Int,
    betterVisualsEnabled: Boolean,
    artwork: Bitmap?,
    title: String,
    isPlaying: Boolean,
    audioPulse: Float,
    modifier: Modifier = Modifier,
    onSwipeNext: () -> Unit = {},
    onSwipePrevious: () -> Unit = {},
    onSwipeToggleLyrics: (direction: Int) -> Unit = {}
) {
    val pulseScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f + (audioPulse.coerceIn(0f, 1f) * 0.018f) else 0.96f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "artworkPulseScale"
    )

    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }

    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val horizontalThresholdPx = with(density) { 64.dp.toPx() }
    val verticalThresholdPx = with(density) { 54.dp.toPx() }
    val maxVisualOffsetPx = with(density) { 52.dp.toPx() }

    val latestOnSwipeNext by rememberUpdatedState(onSwipeNext)
    val latestOnSwipePrevious by rememberUpdatedState(onSwipePrevious)
    val latestOnSwipeToggleLyrics by rememberUpdatedState(onSwipeToggleLyrics)

    val gestureModifier = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalDx = 0f
            var totalDy = 0f
            var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
            val activePointerId = down.id

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == activePointerId }
                    ?: event.changes.firstOrNull()
                    ?: break
                if (!change.pressed) break

                val delta = change.positionChange()
                totalDx += delta.x
                totalDy += delta.y

                if (lockedAxis == 0) {
                    if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                        lockedAxis = if (abs(totalDx) >= abs(totalDy)) 1 else 2
                    }
                }

                if (lockedAxis == 1) {
                    change.consume()
                    val clampedX = (totalDx * 0.42f).coerceIn(-maxVisualOffsetPx, maxVisualOffsetPx)
                    scope.launch { dragOffsetX.snapTo(clampedX) }
                } else if (lockedAxis == 2) {
                    change.consume()
                    val clampedY = (totalDy * 0.42f).coerceIn(-maxVisualOffsetPx, maxVisualOffsetPx)
                    scope.launch { dragOffsetY.snapTo(clampedY) }
                }
            }

            when (lockedAxis) {
                1 -> {
                    if (totalDx <= -horizontalThresholdPx) {
                        latestOnSwipeNext()
                    } else if (totalDx >= horizontalThresholdPx) {
                        latestOnSwipePrevious()
                    }
                }

                2 -> {
                    if (abs(totalDy) >= verticalThresholdPx) {
                        latestOnSwipeToggleLyrics(if (totalDy < 0f) 1 else -1)
                    }
                }
            }

            scope.launch {
                launch {
                    dragOffsetX.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
                launch {
                    dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        )
                    )
                }
            }
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(gestureModifier)
            .graphicsLayer {
                translationX = dragOffsetX.value
                translationY = dragOffsetY.value
                rotationZ = (dragOffsetX.value / maxVisualOffsetPx.coerceAtLeast(1f)) * 4.5f
            },
        contentAlignment = Alignment.Center
    ) {
        if (betterVisualsEnabled) {
            AnimatedContent(
                targetState = trackId to artwork,
                transitionSpec = {
                    val dir = if (trackChangeDirection >= 0) 1 else -1
                    (slideInHorizontally(tween(340)) { w -> dir * (w / 2) } +
                        fadeIn(tween(260)) +
                        scaleIn(tween(320), initialScale = 0.90f)) togetherWith
                        (slideOutHorizontally(tween(280)) { w -> -dir * (w / 2) } +
                            fadeOut(tween(220)) +
                            scaleOut(tween(260), targetScale = 0.90f))
                },
                label = "artworkTrackTransition"
            ) { (_, art) ->
                ArtworkCardBody(
                    artwork = art,
                    title = title,
                    pulseScale = pulseScale
                )
            }
        } else {
            ArtworkCardBody(
                artwork = artwork,
                title = title,
                pulseScale = pulseScale
            )
        }
    }
}

@Composable
private fun ArtworkCardBody(
    artwork: Bitmap?,
    title: String,
    pulseScale: Float
) {
    val shape = RoundedCornerShape(30.dp)
    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxSize(0.90f)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            )
            .clip(shape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                shape = shape
            )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "$title album artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.secondaryContainer
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                            modifier = Modifier.size(84.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
