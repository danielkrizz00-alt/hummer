package com.example.myapplication.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material You Expressive wavy playback progress bar.
 *
 * - Smoothly morphs from a flat track when paused into a flowing sine wave while playing.
 * - Wave travel speed follows turntable playback speed and gently responds to live audio pulse.
 * - Morphing pill thumb expands smoothly on touch and supports tap-to-seek & drag scrubbing.
 */
@Composable
fun WavyPlaybackBar(
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    audioPulse: Float,
    enabled: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    showTimeLabels: Boolean = true
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val displayFraction = if (isDragging) {
        dragFraction
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val displayPositionMs = if (isDragging) {
        (dragFraction * safeDuration).toLong()
    } else {
        positionMs
    }

    val latestEnabled by rememberUpdatedState(enabled)
    val latestSafeDuration by rememberUpdatedState(safeDuration)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(speed)

    // Continuous smooth wave phase driven by frame clock ONLY while actively playing
    var wavePhase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && latestIsPlaying) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    wavePhase = (wavePhase + dt * 6.2f * latestSpeed.coerceIn(0.4f, 1.8f)) % (2f * PI.toFloat())
                }
                lastNanos = frameNanos
            }
        }
    }
    val wavePath = remember { Path() }

    val targetWaveAmp = when {
        !enabled -> 0f
        isPlaying && !isDragging -> (3.6f + audioPulse.coerceIn(0f, 1f) * 1.4f)
        isPlaying && isDragging -> 1.8f
        else -> 0f
    }
    val waveAmplitudeDp by animateFloatAsState(
        targetValue = targetWaveAmp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "wavyAmplitude"
    )

    val thumbHeight by animateDpAsState(
        targetValue = when {
            isDragging -> 22.dp
            isPlaying -> 18.dp
            else -> 14.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbHeight"
    )
    val thumbWidth by animateDpAsState(
        targetValue = when {
            isDragging -> 6.dp
            isPlaying -> 4.5.dp
            else -> 14.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "thumbWidth"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (!latestEnabled) return@detectTapGestures
                        val pad = 8.dp.toPx()
                        val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                        val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                        latestOnSeekTo((frac * latestSafeDuration).toLong())
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (!latestEnabled) return@detectHorizontalDragGestures
                            val pad = 8.dp.toPx()
                            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                            dragFraction = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                            isDragging = true
                        },
                        onHorizontalDrag = { change, _ ->
                            if (!latestEnabled || !isDragging) return@detectHorizontalDragGestures
                            change.consume()
                            val pad = 8.dp.toPx()
                            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                            dragFraction = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            if (isDragging) {
                                latestOnSeekTo((dragFraction * latestSafeDuration).toLong())
                                isDragging = false
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(34.dp)) {
                val pad = 8.dp.toPx()
                val centerY = size.height / 2f
                val startX = pad
                val endX = (size.width - pad).coerceAtLeast(startX + 1f)
                val totalWidth = endX - startX
                val thumbX = startX + totalWidth * displayFraction
                val trackStroke = 3.8.dp.toPx()
                val gapHalf = (thumbWidth.toPx() / 2f) + 5.dp.toPx()

                // Inactive flat track to the right of the thumb
                val inactiveStart = (thumbX + gapHalf).coerceAtMost(endX)
                if (inactiveStart < endX) {
                    drawLine(
                        color = inactiveColor,
                        start = Offset(inactiveStart, centerY),
                        end = Offset(endX, centerY),
                        strokeWidth = trackStroke,
                        cap = StrokeCap.Round
                    )
                }

                // Active wavy track to the left of the thumb
                val activeEnd = (thumbX - gapHalf).coerceAtLeast(startX)
                if (activeEnd > startX + 1f) {
                    val ampPx = waveAmplitudeDp.dp.toPx()
                    if (ampPx < 0.25f) {
                        drawLine(
                            color = activeColor,
                            start = Offset(startX, centerY),
                            end = Offset(activeEnd, centerY),
                            strokeWidth = trackStroke,
                            cap = StrokeCap.Round
                        )
                    } else {
                        val wavelengthPx = 28.dp.toPx()
                        val twoPiOverLambda = (2.0 * PI / wavelengthPx).toFloat()
                        val taperWidthPx = 14.dp.toPx()
                        wavePath.rewind()
                        val stepPx = 4f
                        var x = startX
                        var first = true
                        while (x <= activeEnd) {
                            // Smooth taper near the start & thumb so endpoints connect cleanly
                            val distFromStart = (x - startX) / taperWidthPx
                            val distFromEnd = (activeEnd - x) / taperWidthPx
                            val taper = minOf(1f, distFromStart.coerceAtLeast(0f), distFromEnd.coerceAtLeast(0f))
                            val y = centerY + sin((x - startX) * twoPiOverLambda - wavePhase) * ampPx * taper
                            if (first) {
                                wavePath.moveTo(x, y)
                                first = false
                            } else {
                                wavePath.lineTo(x, y)
                            }
                            x += stepPx
                        }
                        wavePath.lineTo(activeEnd, centerY)
                        drawPath(
                            path = wavePath,
                            color = activeColor,
                            style = Stroke(
                                width = trackStroke,
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                    }
                }

                // Morphing Material You vertical pill / circle thumb
                val tW = thumbWidth.toPx()
                val tH = thumbHeight.toPx()
                drawRoundRect(
                    color = if (enabled) activeColor else inactiveColor,
                    topLeft = Offset(thumbX - tW / 2f, centerY - tH / 2f),
                    size = Size(tW, tH),
                    cornerRadius = CornerRadius(tW / 2f, tW / 2f)
                )
            }
        }

        if (showTimeLabels) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(displayPositionMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDurationMs(durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
