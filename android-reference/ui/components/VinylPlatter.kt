package com.example.myapplication.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive minimalist Material You vinyl turntable platter.
 *
 * - Spins at true angular speed proportional to playback speed (33 1/3 RPM at 1.00x).
 * - Circular drag scrubs the track forward/backward with tactile rotational detents.
 * - Touch & hold brakes the platter like a physical turntable; releasing resumes spin.
 * - Morphing Material You scalloped tonal halo reacts organically to beat & tone energy.
 * - When Developer Options -> Better Visuals is enabled, changing tracks lifts the tonearm
 *   and smoothly replaces the vinyl record with a spring-animated slide/swap transition.
 */
@Composable
fun VinylPlatter(
    trackKey: String?,
    trackChangeDirection: Int,
    betterVisualsEnabled: Boolean,
    isPlaying: Boolean,
    speed: Float,
    audioPulse: Float,
    artwork: Bitmap?,
    hasTrack: Boolean,
    onScrubStart: () -> Unit,
    onScrubDeltaDegrees: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onBrakeChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    var rotationDegrees by remember { mutableFloatStateOf(0f) }
    var haloRotationDegrees by remember { mutableFloatStateOf(0f) }
    var angularVelocity by remember { mutableFloatStateOf(0f) }
    var isScrubbing by remember { mutableStateOf(false) }
    var isTouching by remember { mutableStateOf(false) }
    var isBraking by remember { mutableStateOf(false) }
    var isSwappingRecord by remember { mutableStateOf(false) }

    val latestHasTrack by rememberUpdatedState(hasTrack)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(speed)
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubDelta by rememberUpdatedState(onScrubDeltaDegrees)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)
    val latestOnBrakeChanged by rememberUpdatedState(onBrakeChanged)

    // Briefly lift the tonearm during animated record swap when Better Visuals is active
    LaunchedEffect(trackKey, betterVisualsEnabled) {
        if (betterVisualsEnabled && trackKey != null) {
            isSwappingRecord = true
            delay(360L)
            isSwappingRecord = false
        } else {
            isSwappingRecord = false
        }
    }

    // Trigger platter brake if the user holds a finger steady on the spinning record
    LaunchedEffect(isTouching, isScrubbing, hasTrack) {
        if (isTouching && !isScrubbing && hasTrack) {
            delay(200L)
            if (isTouching && !isScrubbing) {
                isBraking = true
                latestOnBrakeChanged(true)
            }
        }
    }

    // Smooth 60/120fps platter physics loop (33 1/3 RPM = 200 deg/sec at 1.0x)
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dtSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (!isScrubbing) {
                        val targetVelocity = if (latestIsPlaying && !isBraking) {
                            200f * latestSpeed
                        } else {
                            0f
                        }
                        val lerpRate = if (isBraking) 16f else if (targetVelocity > angularVelocity) 7f else 5.5f
                        angularVelocity += (targetVelocity - angularVelocity) * (lerpRate * dtSec).coerceAtMost(1f)
                        if (abs(angularVelocity) < 0.25f && targetVelocity == 0f) {
                            angularVelocity = 0f
                        }
                        rotationDegrees = (rotationDegrees + angularVelocity * dtSec) % 360f
                        if (latestIsPlaying && !isBraking) {
                            haloRotationDegrees = (haloRotationDegrees + 18f * latestSpeed * dtSec) % 360f
                        }
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val smoothPulse by animateFloatAsState(
        targetValue = if (isPlaying && !isBraking) audioPulse.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vinylPulse"
    )

    // Material You shape morph factor: smooth circle when paused -> expressive scalloped aura while playing
    val scallopMorph by animateFloatAsState(
        targetValue = if (isPlaying && hasTrack && !isBraking) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scallopMorph"
    )

    val tonearmAngle by animateFloatAsState(
        targetValue = if (isPlaying && hasTrack && !isBraking && !isSwappingRecord) 24f else 3f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "tonearmAngle"
    )

    val discBaseColor = colorScheme.surfaceContainerHighest
    val discOuterColor = colorScheme.onSurface.copy(alpha = 0.90f)
    val discInnerColor = colorScheme.onSurface.copy(alpha = 0.80f)
    val grooveColor = colorScheme.surface.copy(alpha = 0.10f)
    val sheenColor = colorScheme.surface.copy(alpha = 0.14f)
    val pulseColor = colorScheme.primary
    val secondaryHaloColor = colorScheme.tertiary
    val tonearmColor = colorScheme.onSurfaceVariant
    val tonearmAccent = colorScheme.primary

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestHasTrack) return@awaitEachGesture

                    val center = Offset(size.width / 2f, size.height / 2f)
                    val radius = size.width / 2f
                    val distFromCenter = hypot(down.position.x - center.x, down.position.y - center.y)
                    if (distFromCenter > radius * 0.96f) return@awaitEachGesture

                    isTouching = true
                    var lastAngle = Math.toDegrees(
                        atan2((down.position.y - center.y).toDouble(), (down.position.x - center.x).toDouble())
                    ).toFloat()
                    var totalAngleMoved = 0f
                    var scrubbingStarted = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val currentPos = change.position
                        val d = hypot(currentPos.x - center.x, currentPos.y - center.y)
                        if (d > radius * 0.12f) {
                            val currentAngle = Math.toDegrees(
                                atan2((currentPos.y - center.y).toDouble(), (currentPos.x - center.x).toDouble())
                            ).toFloat()
                            var delta = currentAngle - lastAngle
                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f
                            lastAngle = currentAngle

                            totalAngleMoved += abs(delta)
                            if (!scrubbingStarted && totalAngleMoved > 5f) {
                                scrubbingStarted = true
                                isScrubbing = true
                                if (isBraking) {
                                    isBraking = false
                                    latestOnBrakeChanged(false)
                                }
                                latestOnScrubStart()
                            }

                            if (scrubbingStarted && abs(delta) > 0.05f) {
                                change.consume()
                                rotationDegrees = (rotationDegrees + delta) % 360f
                                latestOnScrubDelta(delta)
                            }
                        }
                    }

                    isTouching = false
                    if (isBraking) {
                        isBraking = false
                        latestOnBrakeChanged(false)
                    }
                    if (scrubbingStarted) {
                        isScrubbing = false
                        latestOnScrubEnd()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // 1. Static recessed turntable platter + Material You morphing scalloped aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val discRadius = maxRadius * 0.85f

            // Expressive Material You morphing scalloped aura behind the platter
            if (scallopMorph > 0.01f || smoothPulse > 0.01f) {
                val baseHaloRadius = discRadius + (maxRadius - discRadius) * (0.38f + smoothPulse * 0.52f)
                val lobeAmp = (maxRadius - discRadius) * (0.28f + smoothPulse * 0.25f) * scallopMorph
                val lobes = 12
                val steps = 96
                val auraPath = Path()
                val phaseRad = Math.toRadians(haloRotationDegrees.toDouble())
                for (i in 0..steps) {
                    val theta = (i.toDouble() / steps) * 2.0 * PI
                    val r = baseHaloRadius + sin(theta * lobes + phaseRad).toFloat() * lobeAmp
                    val px = center.x + cos(theta).toFloat() * r
                    val py = center.y + sin(theta).toFloat() * r
                    if (i == 0) auraPath.moveTo(px, py) else auraPath.lineTo(px, py)
                }
                auraPath.close()
                drawPath(
                    path = auraPath,
                    color = pulseColor.copy(alpha = 0.06f + smoothPulse * 0.14f + scallopMorph * 0.04f)
                )

                // Subtle counter-rotating secondary accent ring
                val innerRingPath = Path()
                val innerBase = discRadius + (maxRadius - discRadius) * (0.18f + smoothPulse * 0.30f)
                val innerLobe = (maxRadius - discRadius) * 0.16f * scallopMorph
                for (i in 0..steps) {
                    val theta = (i.toDouble() / steps) * 2.0 * PI
                    val r = innerBase + cos(theta * 8 - phaseRad * 1.4).toFloat() * innerLobe
                    val px = center.x + cos(theta).toFloat() * r
                    val py = center.y + sin(theta).toFloat() * r
                    if (i == 0) innerRingPath.moveTo(px, py) else innerRingPath.lineTo(px, py)
                }
                innerRingPath.close()
                drawPath(
                    path = innerRingPath,
                    color = secondaryHaloColor.copy(alpha = 0.05f + smoothPulse * 0.09f)
                )
            }

            // Soft recessed platter rim
            drawCircle(
                color = discBaseColor,
                radius = discRadius + 4.dp.toPx(),
                center = center
            )
        }

        // 2. The vinyl disc itself — animated full-record swap when Better Visuals is enabled
        val swapKey = if (betterVisualsEnabled) trackKey else "static-vinyl"
        AnimatedContent(
            targetState = swapKey,
            transitionSpec = {
                if (betterVisualsEnabled) {
                    val dir = if (trackChangeDirection >= 0) 1 else -1
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        initialOffsetX = { fullWidth -> (fullWidth * 0.85f * dir).toInt() }
                    ) + scaleIn(
                        initialScale = 0.78f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(tween(240))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(260),
                        targetOffsetX = { fullWidth -> (-fullWidth * 0.85f * dir).toInt() }
                    ) + scaleOut(
                        targetScale = 0.76f,
                        animationSpec = tween(240)
                    ) + fadeOut(tween(200)))
                } else {
                    fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                }
            },
            label = "vinylRecordSwap",
            modifier = Modifier.fillMaxSize()
        ) { targetDiscKey ->
            val discArtwork = if (targetDiscKey == swapKey) artwork else null
            VinylDiscLayer(
                rotationDegrees = rotationDegrees,
                artwork = discArtwork,
                discOuterColor = discOuterColor,
                discInnerColor = discInnerColor,
                grooveColor = grooveColor,
                sheenColor = sheenColor,
                pulseColor = pulseColor,
                labelBgColor = colorScheme.primaryContainer,
                labelIconColor = colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
                spindleColor = colorScheme.surface
            )
        }

        // 3. Tonearm overlay (always above the vinyl record so the record slides cleanly beneath it)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val pivot = Offset(size.width * 0.89f, size.height * 0.14f)
            rotate(degrees = tonearmAngle, pivot = pivot) {
                val armLength = size.minDimension * 0.44f
                val elbow = Offset(pivot.x - armLength * 0.14f, pivot.y + armLength * 0.78f)
                val stylusTip = Offset(elbow.x - armLength * 0.24f, elbow.y + armLength * 0.22f)

                // Counterweight tail
                drawLine(
                    color = tonearmColor.copy(alpha = 0.55f),
                    start = Offset(pivot.x + 2.dp.toPx(), pivot.y - 10.dp.toPx()),
                    end = pivot,
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Main arm tube
                drawLine(
                    color = tonearmColor,
                    start = pivot,
                    end = elbow,
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Angled headshell
                drawLine(
                    color = tonearmColor,
                    start = elbow,
                    end = stylusTip,
                    strokeWidth = 3.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Stylus indicator dot
                drawCircle(
                    color = tonearmAccent,
                    radius = 3.dp.toPx(),
                    center = stylusTip
                )
            }
            // Tonearm pivot housing
            drawCircle(
                color = colorScheme.surfaceContainerHigh,
                radius = 11.dp.toPx(),
                center = pivot
            )
            drawCircle(
                color = tonearmColor.copy(alpha = 0.7f),
                radius = 4.dp.toPx(),
                center = pivot
            )
        }
    }
}

@Composable
private fun VinylDiscLayer(
    rotationDegrees: Float,
    artwork: Bitmap?,
    discOuterColor: Color,
    discInnerColor: Color,
    grooveColor: Color,
    sheenColor: Color,
    pulseColor: Color,
    labelBgColor: Color,
    labelIconColor: Color,
    spindleColor: Color
) {
    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f
            val discRadius = maxRadius * 0.85f

            rotate(degrees = rotationDegrees, pivot = center) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(discInnerColor, discOuterColor),
                        center = center,
                        radius = discRadius
                    ),
                    radius = discRadius,
                    center = center
                )

                // Anisotropic vinyl sheen
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.12f to sheenColor,
                        0.25f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.62f to sheenColor,
                        0.75f to Color.Transparent,
                        1.0f to Color.Transparent,
                        center = center
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(center.x - discRadius, center.y - discRadius),
                    size = Size(discRadius * 2f, discRadius * 2f)
                )

                // Concentric vinyl grooves
                val grooveStart = discRadius * 0.44f
                val grooveEnd = discRadius * 0.94f
                val grooveCount = 16
                for (i in 0..grooveCount) {
                    val fraction = i / grooveCount.toFloat()
                    val r = grooveStart + (grooveEnd - grooveStart) * fraction
                    val isLeadInBand = i == 0 || i == 7 || i == grooveCount
                    drawCircle(
                        color = grooveColor.copy(alpha = if (isLeadInBand) 0.22f else 0.10f),
                        radius = r,
                        center = center,
                        style = Stroke(width = if (isLeadInBand) 1.1.dp.toPx() else 0.6.dp.toPx())
                    )
                }

                // Strobe index dot
                drawCircle(
                    color = pulseColor.copy(alpha = 0.72f),
                    radius = 2.6.dp.toPx(),
                    center = Offset(center.x, center.y - discRadius * 0.91f)
                )
            }
        }

        // Rotating center vinyl label (album artwork or minimalist tonal disc)
        Box(
            modifier = Modifier
                .fillMaxSize(0.35f)
                .graphicsLayer { rotationZ = rotationDegrees }
                .clip(CircleShape)
                .background(labelBgColor),
            contentAlignment = Alignment.Center
        ) {
            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Album artwork",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Album,
                    contentDescription = null,
                    tint = labelIconColor,
                    modifier = Modifier.size(32.dp)
                )
            }

            // Center turntable spindle pin
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(spindleColor)
            )
        }
    }
}
