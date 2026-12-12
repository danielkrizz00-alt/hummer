package com.example.myapplication.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.ArtistParser
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.playback.EqState
import com.example.myapplication.playback.VinylPitchMath
import com.example.myapplication.ui.PlayerUiState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Horizontal / Landscape Walkman-inspired portable stereo cassette deck UI.
 */
@Composable
fun WalkmanLandscapePlayer(
    uiState: PlayerUiState,
    audioPulse: Float,
    toneMetrics: AudioToneMetrics,
    eqState: EqState,
    effectiveHapticMode: HapticMotorMode,
    sleepTimerBadge: String?,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onQuartzLockSnapped: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenFullScreenLyrics: () -> Unit,
    onToggleVinylPlatter: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCoupledSongs: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit = {},
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAppTour: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val progressFraction = if (uiState.durationMs > 0L) {
        (uiState.positionMs.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val chassisBrush = Brush.linearGradient(
        colors = listOf(
            colorScheme.surfaceContainerHigh,
            colorScheme.surfaceContainer,
            colorScheme.surfaceContainerHighest
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(chassisBrush)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT DECK: Classic Cassette Window (or Lyrics toggle) + VU Meter
            Column(
                modifier = Modifier
                    .weight(1.22f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val ledColor by animateColorAsState(
                            targetValue = if (uiState.isPlaying) Color(0xFFFF6D2C) else colorScheme.outline,
                            animationSpec = tween(250),
                            label = "walkmanLed"
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ledColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "HUMMER",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 2.4.sp
                            ),
                            color = colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.showTechnicalDetails) "STEREO · HI-RES" else "STEREO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    if (uiState.currentTrack != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = colorScheme.primaryContainer
                        ) {
                            Text(
                                text = uiState.currentTrack.displayQualityBadge(uiState.showTechnicalDetails),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = uiState.showLyrics,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "walkmanWindowMode"
                    ) { showLyrics ->
                        if (showLyrics) {
                            FlacLyricsView(
                                lyrics = uiState.lyrics,
                                positionMs = uiState.positionMs,
                                isFlacTrack = uiState.currentTrack?.isFlac == true,
                                onSeekToLine = onSeekTo,
                                showTechnicalDetails = uiState.showTechnicalDetails,
                                onToggleFullScreen = onOpenFullScreenLyrics,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious,
                                onSwipeToggleArtwork = { onToggleLyrics() },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            WalkmanCassetteWindow(
                                trackTitle = uiState.currentTrack?.title ?: "NO CASSETTE INSERTED",
                                trackArtist = uiState.currentTrack?.artist ?: "Select a track from Library",
                                trackAlbum = uiState.currentTrack?.album,
                                artwork = uiState.artwork,
                                isPlaying = uiState.isPlaying,
                                speed = uiState.speed,
                                progressFraction = progressFraction,
                                onArtistClick = {
                                    uiState.currentTrack?.artist?.let { raw ->
                                        onOpenArtist(ArtistParser.extract(raw).primaryArtist)
                                    }
                                },
                                onAlbumClick = {
                                    uiState.currentTrack?.album?.takeIf { it.isNotBlank() }?.let(onOpenAlbum)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                WalkmanLedVuBar(
                    toneMetrics = toneMetrics,
                    isPlaying = uiState.isPlaying,
                    effectiveHapticMode = effectiveHapticMode,
                    isPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
                    showTechnicalDetails = uiState.showTechnicalDetails
                )
            }

            // RIGHT DECK: Controls, Counter, Wavy Progress, Pitch Dial
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF141B17)
                        ) {
                            Text(
                                text = "${formatDurationMs(uiState.positionMs)} / ${formatDurationMs(uiState.durationMs)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color(0xFF8FF5B0),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }

                        PlayerHamburgerMenu(
                            showLyrics = uiState.showLyrics,
                            hasLyrics = uiState.lyrics != null && uiState.lyrics.lines.isNotEmpty(),
                            showVinylPlatter = uiState.showVinylPlatter,
                            isLandscapeDeck = true,
                            effectiveHapticMode = effectiveHapticMode,
                            isCurrentTrackPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
                            showTechnicalDetails = uiState.showTechnicalDetails,
                            queueCount = uiState.queueTracks.size,
                            coupledCount = uiState.coupledSongs.size,
                            eqEnabled = eqState.enabled,
                            eqPresetName = eqState.presetName,
                            crossfadeDurationSec = uiState.crossfadeDurationSec,
                            autoMixEnabled = uiState.autoMixEnabled,
                            sleepTimerBadge = sleepTimerBadge,
                            onOpenLibrary = onOpenLibrary,
                            onOpenQueue = onOpenQueue,
                            onOpenCoupledSongs = onOpenCoupledSongs,
                            onToggleLyrics = onToggleLyrics,
                            onToggleVinylPlatter = onToggleVinylPlatter,
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenCrossfade = onOpenCrossfade,
                            onOpenSleepTimer = onOpenSleepTimer,
                            onOpenHaptics = onOpenHaptics,
                            onOpenLabs = onOpenLabs,
                            onOpenChangelog = onOpenChangelog,
                            onOpenAppTour = onOpenAppTour
                        )
                    }

                    WavyPlaybackBar(
                        positionMs = uiState.positionMs,
                        durationMs = uiState.durationMs,
                        isPlaying = uiState.isPlaying,
                        speed = uiState.speed,
                        audioPulse = audioPulse,
                        enabled = uiState.currentTrack != null && uiState.durationMs > 0L,
                        onSeekTo = onSeekTo,
                        showTimeLabels = false
                    )

                    val playCorner by animateDpAsState(
                        targetValue = if (uiState.isPlaying) 14.dp else 26.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "walkmanPlayMorph"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconToggleButton(
                            checked = uiState.shuffleEnabled,
                            onCheckedChange = { onToggleShuffle() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onPrevious,
                            enabled = uiState.currentTrack != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = "Previous",
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = onPlayPause,
                            enabled = uiState.currentTrack != null,
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFFC44214),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(52.dp)
                        ) {
                            AnimatedContent(
                                targetState = uiState.isPlaying,
                                transitionSpec = {
                                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))) togetherWith
                                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                                },
                                label = "walkmanPlayIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = onNext,
                            enabled = uiState.currentTrack != null,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Next",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "TAPE SPEED / PITCH",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.8.sp
                                ),
                                color = colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f×", uiState.speed),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = colorScheme.primary
                            )
                        }
                        Slider(
                            value = uiState.speed,
                            onValueChange = { raw ->
                                val snapped = if (abs(raw - 1.0f) < 0.024f) 1.0f else raw
                                val crossed = snapped == 1.0f && abs(uiState.speed - 1.0f) >= 0.005f
                                onSpeedChanged(snapped)
                                if (crossed) onQuartzLockSnapped()
                            },
                            valueRange = VinylPitchMath.MIN_SPEED..VinylPitchMath.MAX_SPEED,
                            colors = SliderDefaults.colors(
                                thumbColor = colorScheme.primary,
                                activeTrackColor = colorScheme.primary,
                                inactiveTrackColor = colorScheme.surfaceContainerHighest
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WalkmanCassetteWindow(
    trackTitle: String,
    trackArtist: String,
    trackAlbum: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    speed: Float,
    progressFraction: Float,
    onArtistClick: () -> Unit,
    onAlbumClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(speed)

    var reelRotation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && latestIsPlaying) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    reelRotation = (reelRotation - 165f * latestSpeed * dt) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }
    val primaryColor = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF1A1E21),
        border = BorderStroke(2.dp, Color(0xFF394249)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Cassette sticker label strip at top of cartridge (clickable artist & album)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF3EFE6),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (imageBitmap != null) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Cassette cover art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onAlbumClick)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = trackTitle,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF1A1C1A),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = trackArtist,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color(0xFF355947),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clickable(onClick = onArtistClick)
                            )
                            if (!trackAlbum.isNullOrBlank()) {
                                Text(
                                    text = " · ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF545A55)
                                )
                                Text(
                                    text = trackAlbum,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF545A55),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clickable(onClick = onAlbumClick)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFB3390E)
                    ) {
                        Text(
                            text = "SIDE A",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                fontSize = 10.sp
                            ),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val w = size.width
                val h = size.height
                val cy = h * 0.52f
                val leftCx = w * 0.28f
                val rightCx = w * 0.72f
                val hubRadius = (minOf(w * 0.14f, h * 0.34f)).coerceAtLeast(16.dp.toPx())

                drawRoundRect(
                    color = Color(0xFF0E1113),
                    topLeft = Offset(w * 0.08f, h * 0.08f),
                    size = Size(w * 0.84f, h * 0.84f),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )

                val minPack = hubRadius * 1.18f
                val maxPack = hubRadius * 2.05f
                val leftPackRadius = maxPack - (maxPack - minPack) * progressFraction
                val rightPackRadius = minPack + (maxPack - minPack) * progressFraction

                drawCircle(
                    color = Color(0xFF2D221D),
                    radius = leftPackRadius.coerceAtMost(h * 0.44f),
                    center = Offset(leftCx, cy)
                )
                drawCircle(
                    color = Color(0xFF2D221D),
                    radius = rightPackRadius.coerceAtMost(h * 0.44f),
                    center = Offset(rightCx, cy)
                )

                drawLine(
                    color = Color(0xFF564238),
                    start = Offset(leftCx - leftPackRadius.coerceAtMost(h * 0.40f) * 0.6f, cy + h * 0.32f),
                    end = Offset(rightCx + rightPackRadius.coerceAtMost(h * 0.40f) * 0.6f, cy + h * 0.32f),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val midStart = w * 0.43f
                val midEnd = w * 0.57f
                drawLine(
                    color = Color(0xFF4F5961),
                    start = Offset(midStart, cy),
                    end = Offset(midEnd, cy),
                    strokeWidth = 1.5.dp.toPx()
                )

                listOf(Offset(leftCx, cy), Offset(rightCx, cy)).forEach { hubCenter ->
                    rotate(degrees = reelRotation, pivot = hubCenter) {
                        drawCircle(
                            color = Color(0xFFE6E9EC),
                            radius = hubRadius,
                            center = hubCenter
                        )
                        drawCircle(
                            color = Color(0xFF1A1E21),
                            radius = hubRadius * 0.56f,
                            center = hubCenter
                        )
                        for (t in 0 until 6) {
                            val angle = t * (PI / 3.0)
                            val inner = Offset(
                                hubCenter.x + cos(angle).toFloat() * hubRadius * 0.45f,
                                hubCenter.y + sin(angle).toFloat() * hubRadius * 0.45f
                            )
                            val outer = Offset(
                                hubCenter.x + cos(angle).toFloat() * hubRadius * 0.78f,
                                hubCenter.y + sin(angle).toFloat() * hubRadius * 0.78f
                            )
                            drawLine(
                                color = Color(0xFFE6E9EC),
                                start = inner,
                                end = outer,
                                strokeWidth = 2.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                        drawCircle(
                            color = primaryColor,
                            radius = 2.2.dp.toPx(),
                            center = Offset(hubCenter.x, hubCenter.y - hubRadius * 0.80f)
                        )
                    }
                }

                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(w * 0.14f, h * 0.14f),
                    end = Offset(w * 0.34f, h * 0.84f),
                    strokeWidth = 10.dp.toPx(),
                    cap = StrokeCap.Round
                )

                drawRoundRect(
                    color = Color(0xFF56626B),
                    topLeft = Offset(w * 0.08f, h * 0.08f),
                    size = Size(w * 0.84f, h * 0.84f),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun WalkmanLedVuBar(
    toneMetrics: AudioToneMetrics,
    isPlaying: Boolean,
    effectiveHapticMode: HapticMotorMode,
    isPreAnalyzed: Boolean,
    showTechnicalDetails: Boolean = false
) {
    val bass by animateFloatAsState(
        targetValue = if (isPlaying) toneMetrics.bassEnergy.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vuBass"
    )
    val mid by animateFloatAsState(
        targetValue = if (isPlaying) toneMetrics.midEnergy.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vuMid"
    )
    val high by animateFloatAsState(
        targetValue = if (isPlaying) toneMetrics.highEnergy.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vuHigh"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "VU",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
        ) {
            val segments = 12
            val gap = 3.dp.toPx()
            val segW = (size.width - gap * (segments - 1)) / segments
            val level = ((bass * 0.5f + mid * 0.35f + high * 0.25f) * 1.15f).coerceIn(0f, 1f)
            val litCount = (level * segments).toInt()
            for (i in 0 until segments) {
                val activeColor = when {
                    i >= 9 -> Color(0xFFFF5252)
                    i >= 6 -> Color(0xFFFFB74D)
                    else -> Color(0xFF66E29A)
                }
                val isLit = i < litCount
                drawRoundRect(
                    color = if (isLit) activeColor else Color(0xFF2B3136),
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
            }
        }

        val modeLabel = if (showTechnicalDetails) {
            buildString {
                append(
                    when (effectiveHapticMode) {
                        HapticMotorMode.LRA_HD -> "LRA"
                        HapticMotorMode.STANDARD_FALLBACK -> "ERM"
                        else -> "OFF"
                    }
                )
                if (isPreAnalyzed) append(" · PRE")
            }
        } else {
            when (effectiveHapticMode) {
                HapticMotorMode.LRA_HD -> "HD FEEL"
                HapticMotorMode.STANDARD_FALLBACK -> "FEEL"
                else -> "OFF"
            }
        }
        Text(
            text = modeLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.primary
        )
    }
}
