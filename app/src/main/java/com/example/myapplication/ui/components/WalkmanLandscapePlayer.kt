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
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Path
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
 * Redesigned Landscape Cassette Mode — Modern Hi-Fi Walkman Deck in Material 3 Expressive.
 *
 * Left Bay: Anodized translucent cassette deck with realistic coiled tape packs, twin rotary hubs,
 * optical tape-window scale, tape-guide rollers, clickable J-Card metadata label, and dual-channel
 * stereo peak VU meter (seamlessly flips to synced FLAC Lyrics).
 *
 * Right Console: OLED timecode counter, quick Like & Lyrics buttons, wavy tape scrubber,
 * sculpted morphing mechanical transport keys, and quartz-locked pitch/speed control.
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
    onToggleLikeTrack: (String) -> Unit = {},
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
    val activeTrack = uiState.currentTrack
    val isCurrentLiked = activeTrack != null && activeTrack.id in uiState.likedTrackIds
    val progressFraction = if (uiState.durationMs > 0L) {
        (uiState.positionMs.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val speedModified = abs(uiState.speed - 1.0f) >= 0.005f
    val semitones = VinylPitchMath.semitonesForSpeed(uiState.speed)

    // Brushed obsidian-graphite anodized deck backdrop tinted lightly with Material You primary
    val chassisBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF101316),
            Color(0xFF171B20),
            Color(0xFF0E1114)
        ),
        start = Offset.Zero,
        end = Offset(1400f, 900f)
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
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // LEFT BAY: Precision Cassette Cartridge (or Live Lyrics) + Dual Stereo VU Meter
            Column(
                modifier = Modifier
                    .weight(1.32f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Minimal metallic bay header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val ledColor by animateColorAsState(
                            targetValue = if (uiState.isPlaying) Color(0xFF4CE88A) else Color(0xFF56606A),
                            animationSpec = tween(240),
                            label = "deckPowerLed"
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ledColor)
                        )
                        Text(
                            text = "HUMMER",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 3.sp
                            ),
                            color = Color(0xFFECEFF1)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF222830),
                            border = BorderStroke(1.dp, Color(0xFF333B46))
                        ) {
                            Text(
                                text = if (uiState.showTechnicalDetails) "WM-PRO · TYPE IV" else "STEREO DECK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = Color(0xFF9AA5B1),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (activeTrack != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = colorScheme.primary.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = activeTrack.displayQualityBadge(uiState.showTechnicalDetails),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    ),
                                    color = colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                // Main Cassette Bay (flips smoothly between Cassette Shell and Live Lyrics)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = uiState.showLyrics,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "cassetteBayMode"
                    ) { showLyrics ->
                        if (showLyrics) {
                            FlacLyricsView(
                                lyrics = uiState.lyrics,
                                positionMs = uiState.positionMs,
                                isFlacTrack = activeTrack?.isFlac == true,
                                onSeekToLine = onSeekTo,
                                showTechnicalDetails = uiState.showTechnicalDetails,
                                onToggleFullScreen = onOpenFullScreenLyrics,
                                onSwipeNext = onNext,
                                onSwipePrevious = onPrevious,
                                onSwipeToggleArtwork = { onToggleLyrics() },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            RedesignedCassetteShell(
                                trackTitle = activeTrack?.title ?: "NO CASSETTE LOADED",
                                trackArtist = activeTrack?.artist ?: "Open Library to insert a track",
                                trackAlbum = activeTrack?.album,
                                artwork = uiState.artwork,
                                isPlaying = uiState.isPlaying,
                                speed = uiState.speed,
                                progressFraction = progressFraction,
                                accentColor = colorScheme.primary,
                                onArtistClick = {
                                    activeTrack?.artist?.let { raw ->
                                        onOpenArtist(ArtistParser.extract(raw).primaryArtist)
                                    }
                                },
                                onAlbumClick = {
                                    activeTrack?.album?.takeIf { it.isNotBlank() }?.let(onOpenAlbum)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Dual-Channel Stereo Peak LED VU Bar
                RedesignedStereoVuMeter(
                    toneMetrics = toneMetrics,
                    isPlaying = uiState.isPlaying,
                    effectiveHapticMode = effectiveHapticMode,
                    isPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
                    showTechnicalDetails = uiState.showTechnicalDetails,
                    accentColor = colorScheme.primary
                )
            }

            // RIGHT CONSOLE: OLED Counter, Quick Actions, Wavy Scrubber, Tactile Transport Keys & Pitch Control
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF191E24),
                border = BorderStroke(1.dp, Color(0xFF2C343F)),
                modifier = Modifier
                    .weight(0.92f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Row: OLED Tape Counter + Like + Lyrics + Hamburger Menu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Recessed OLED timecode display
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0A0F0D),
                            border = BorderStroke(1.dp, Color(0xFF24352B))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = formatDurationMs(uiState.positionMs),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF7CF7AC)
                                )
                                Text(
                                    text = "/ ${formatDurationMs(uiState.durationMs)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color(0xFF7CF7AC).copy(alpha = 0.55f)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (activeTrack != null) {
                                IconButton(
                                    onClick = { onToggleLikeTrack(activeTrack.id) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isCurrentLiked) {
                                            Icons.Rounded.Favorite
                                        } else {
                                            Icons.Rounded.FavoriteBorder
                                        },
                                        contentDescription = if (isCurrentLiked) "Unlike song" else "Like song",
                                        tint = if (isCurrentLiked) colorScheme.primary else Color(0xFFA9B4C0),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onToggleLyrics,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lyrics,
                                    contentDescription = if (uiState.showLyrics) "Show cassette" else "Show lyrics",
                                    tint = if (uiState.showLyrics) colorScheme.primary else Color(0xFFA9B4C0),
                                    modifier = Modifier.size(20.dp)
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
                    }

                    // Recessed Wavy Playback Scrubber Channel
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF12161B),
                        border = BorderStroke(1.dp, Color(0xFF232A33)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                            WavyPlaybackBar(
                                positionMs = uiState.positionMs,
                                durationMs = uiState.durationMs,
                                isPlaying = uiState.isPlaying,
                                speed = uiState.speed,
                                audioPulse = audioPulse,
                                enabled = activeTrack != null && uiState.durationMs > 0L,
                                onSeekTo = onSeekTo,
                                showTimeLabels = false
                            )
                        }
                    }

                    // Sculpted Mechanical Transport Keys (Expressive Shape-Morphing)
                    val playCorner by animateDpAsState(
                        targetValue = if (uiState.isPlaying) 14.dp else 28.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "deckPlayMorph"
                    )
                    val shuffleCorner by animateDpAsState(
                        targetValue = if (uiState.shuffleEnabled) 12.dp else 22.dp,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "deckShuffleMorph"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconToggleButton(
                            checked = uiState.shuffleEnabled,
                            onCheckedChange = { onToggleShuffle() },
                            shape = RoundedCornerShape(shuffleCorner),
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                containerColor = Color(0xFF242B33),
                                contentColor = Color(0xFFB8C2CC),
                                checkedContainerColor = colorScheme.primaryContainer,
                                checkedContentColor = colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle",
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        FilledTonalIconButton(
                            onClick = onPrevious,
                            enabled = activeTrack != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color(0xFF242B33),
                                contentColor = Color(0xFFECEFF1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastRewind,
                                contentDescription = "Previous",
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = onPlayPause,
                            enabled = activeTrack != null,
                            shape = RoundedCornerShape(playCorner),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color(0xFFE0521E),
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(54.dp)
                        ) {
                            AnimatedContent(
                                targetState = uiState.isPlaying,
                                transitionSpec = {
                                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))) togetherWith
                                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                                },
                                label = "deckPlayIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }

                        FilledTonalIconButton(
                            onClick = onNext,
                            enabled = activeTrack != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = Color(0xFF242B33),
                                contentColor = Color(0xFFECEFF1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FastForward,
                                contentDescription = "Next",
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    // Quartz-Locked Speed & Pitch Control Strip
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF12161B),
                        border = BorderStroke(1.dp, Color(0xFF232A33)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "TAPE SPEED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.sp,
                                        fontSize = 10.sp
                                    ),
                                    color = Color(0xFF8C97A3)
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.2f× · %+.1f st",
                                            uiState.speed,
                                            semitones
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (speedModified) colorScheme.primary else Color(0xFFD0D8E0)
                                    )
                                    if (speedModified) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = colorScheme.primaryContainer,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    onSpeedChanged(1.0f)
                                                    onQuartzLockSnapped()
                                                }
                                        ) {
                                            Text(
                                                text = "1×",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                ),
                                                color = colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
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
                                    inactiveTrackColor = Color(0xFF2A323C)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RedesignedCassetteShell(
    trackTitle: String,
    trackArtist: String,
    trackAlbum: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    speed: Float,
    progressFraction: Float,
    accentColor: Color,
    onArtistClick: () -> Unit,
    onAlbumClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(speed)

    var reelRotation by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && latestIsPlaying) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    reelRotation = (reelRotation - 160f * latestSpeed * dt) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val imageBitmap = remember(artwork) { artwork?.asImageBitmap() }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF1A2026),
        border = BorderStroke(1.5.dp, Color(0xFF333D48)),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF232A32), Color(0xFF171C22), Color(0xFF12161B))
                    )
                )
        ) {
            // Subtle metallic shell corner screws
            Canvas(modifier = Modifier.fillMaxSize()) {
                val inset = 10.dp.toPx()
                val screwR = 3.2.dp.toPx()
                val corners = listOf(
                    Offset(inset, inset),
                    Offset(size.width - inset, inset),
                    Offset(inset, size.height - inset),
                    Offset(size.width - inset, size.height - inset)
                )
                corners.forEach { center ->
                    drawCircle(color = Color(0xFF0E1216), radius = screwR + 1.dp.toPx(), center = center)
                    drawCircle(color = Color(0xFF45505C), radius = screwR, center = center)
                    drawLine(
                        color = Color(0xFF171C22),
                        start = Offset(center.x - screwR * 0.6f, center.y - screwR * 0.6f),
                        end = Offset(center.x + screwR * 0.6f, center.y + screwR * 0.6f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Printed Retro-Modern Cassette Sticker Label (J-Card Header)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF4EFE4),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Signature thin color stripe along top edge of label
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.5.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFFE0521E), accentColor, Color(0xFF2E5C48))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF23282B))
                                    .clickable(onClick = onAlbumClick),
                                contentAlignment = Alignment.Center
                            ) {
                                if (imageBitmap != null) {
                                    Image(
                                        bitmap = imageBitmap,
                                        contentDescription = "Cassette cover art",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Album,
                                        contentDescription = null,
                                        tint = Color(0xFF9EA8B0),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = trackTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = Color(0xFF15181B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = trackArtist,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFF265341),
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
                                            color = Color(0xFF616863)
                                        )
                                        Text(
                                            text = trackAlbum,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF4F5752),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .clickable(onClick = onAlbumClick)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = Color(0xFF1A1E22)
                                ) {
                                    Text(
                                        text = "A",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Black,
                                            fontFamily = FontFamily.Monospace
                                        ),
                                        color = Color(0xFFF4EFE4),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "90 MIN",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 9.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF6A706C)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Smoked Acrylic Tape Window with Dual Spools, Coiled Tape Rings, Optical Gauge & Guide Rollers
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val w = size.width
                    val h = size.height
                    val windowLeft = w * 0.04f
                    val windowTop = h * 0.04f
                    val windowW = w * 0.92f
                    val windowH = h * 0.86f
                    val cy = windowTop + windowH * 0.46f
                    val leftCx = w * 0.27f
                    val rightCx = w * 0.73f
                    val hubRadius = minOf(w * 0.125f, windowH * 0.34f).coerceAtLeast(16.dp.toPx())

                    // Deep smoked acrylic cavity
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF0A0D10), Color(0xFF11161B), Color(0xFF090B0E)),
                            startY = windowTop,
                            endY = windowTop + windowH
                        ),
                        topLeft = Offset(windowLeft, windowTop),
                        size = Size(windowW, windowH),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())
                    )

                    // Dynamic coiled magnetic tape packs (radius shifts left -> right as song plays)
                    val minPack = hubRadius * 1.18f
                    val maxPack = minOf(hubRadius * 2.15f, windowH * 0.45f)
                    val leftPackR = (maxPack - (maxPack - minPack) * progressFraction).coerceAtLeast(minPack)
                    val rightPackR = (minPack + (maxPack - minPack) * progressFraction).coerceAtLeast(minPack)

                    fun drawTapePack(cx: Float, radius: Float) {
                        val center = Offset(cx, cy)
                        drawCircle(color = Color(0xFF2B1F19), radius = radius, center = center)
                        // Subtle concentric tape winding grooves
                        val rings = 4
                        for (rIdx in 1..rings) {
                            val r = hubRadius + (radius - hubRadius) * (rIdx / rings.toFloat())
                            drawCircle(
                                color = Color(0xFF3F2E25).copy(alpha = 0.55f),
                                radius = r,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        drawCircle(
                            color = Color(0xFF513C31),
                            radius = radius,
                            center = center,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }

                    drawTapePack(leftCx, leftPackR)
                    drawTapePack(rightCx, rightPackR)

                    // Lower magnetic tape path running across twin guide rollers & read head bridge
                    val rollerY = windowTop + windowH * 0.84f
                    val leftRollerX = w * 0.16f
                    val rightRollerX = w * 0.84f
                    val tapePath = Path().apply {
                        moveTo(leftCx - leftPackR * 0.55f, cy + leftPackR * 0.72f)
                        lineTo(leftRollerX, rollerY)
                        lineTo(rightRollerX, rollerY)
                        lineTo(rightCx + rightPackR * 0.55f, cy + rightPackR * 0.72f)
                    }
                    drawPath(
                        path = tapePath,
                        color = Color(0xFF6B4F40),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Guide rollers
                    listOf(Offset(leftRollerX, rollerY), Offset(rightRollerX, rollerY)).forEach { pt ->
                        drawCircle(color = Color(0xFF39434D), radius = 4.5.dp.toPx(), center = pt)
                        drawCircle(color = Color(0xFF14191F), radius = 2.dp.toPx(), center = pt)
                    }

                    // Center optical tape-gauge pill with ticks & glowing progress fill
                    val gaugeW = w * 0.22f
                    val gaugeH = 16.dp.toPx()
                    val gaugeLeft = (w - gaugeW) / 2f
                    val gaugeTop = cy - gaugeH / 2f
                    drawRoundRect(
                        color = Color(0xFF192027),
                        topLeft = Offset(gaugeLeft, gaugeTop),
                        size = Size(gaugeW, gaugeH),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.82f),
                        topLeft = Offset(gaugeLeft + 2.dp.toPx(), gaugeTop + 2.dp.toPx()),
                        size = Size(
                            ((gaugeW - 4.dp.toPx()) * progressFraction).coerceAtLeast(3.dp.toPx()),
                            gaugeH - 4.dp.toPx()
                        ),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    // Graduated ticks above optical gauge
                    val tickY = gaugeTop - 6.dp.toPx()
                    for (tick in 0..6) {
                        val tx = gaugeLeft + (gaugeW * (tick / 6f))
                        val tickH = if (tick % 3 == 0) 4.dp.toPx() else 2.2.dp.toPx()
                        drawLine(
                            color = Color(0xFF6D7A87),
                            start = Offset(tx, tickY),
                            end = Offset(tx, tickY - tickH),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }

                    // Twin Precision 6-Tooth Rotary Reel Hubs
                    listOf(Offset(leftCx, cy), Offset(rightCx, cy)).forEach { hubCenter ->
                        rotate(degrees = reelRotation, pivot = hubCenter) {
                            // Outer machined flange
                            drawCircle(
                                color = Color(0xFFE7ECF0),
                                radius = hubRadius,
                                center = hubCenter
                            )
                            drawCircle(
                                color = Color(0xFF14181C),
                                radius = hubRadius * 0.62f,
                                center = hubCenter
                            )
                            // 6 drive teeth
                            for (t in 0 until 6) {
                                val angle = t * (PI / 3.0)
                                val inner = Offset(
                                    hubCenter.x + cos(angle).toFloat() * hubRadius * 0.42f,
                                    hubCenter.y + sin(angle).toFloat() * hubRadius * 0.42f
                                )
                                val outer = Offset(
                                    hubCenter.x + cos(angle).toFloat() * hubRadius * 0.72f,
                                    hubCenter.y + sin(angle).toFloat() * hubRadius * 0.72f
                                )
                                drawLine(
                                    color = Color(0xFFE7ECF0),
                                    start = inner,
                                    end = outer,
                                    strokeWidth = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                            // Center capstan spindle pin
                            drawCircle(
                                color = Color(0xFF45505C),
                                radius = hubRadius * 0.22f,
                                center = hubCenter
                            )
                            // Accent rotation tracker dot
                            drawCircle(
                                color = accentColor,
                                radius = 2.4.dp.toPx(),
                                center = Offset(hubCenter.x, hubCenter.y - hubRadius * 0.80f)
                            )
                        }
                    }

                    // Subtle diagonal acrylic sheen across glass window
                    drawLine(
                        color = Color.White.copy(alpha = 0.06f),
                        start = Offset(windowLeft + windowW * 0.14f, windowTop + 4.dp.toPx()),
                        end = Offset(windowLeft + windowW * 0.34f, windowTop + windowH - 4.dp.toPx()),
                        strokeWidth = 14.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Machined window frame border
                    drawRoundRect(
                        color = Color(0xFF414C58),
                        topLeft = Offset(windowLeft, windowTop),
                        size = Size(windowW, windowH),
                        cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                        style = Stroke(width = 1.3.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun RedesignedStereoVuMeter(
    toneMetrics: AudioToneMetrics,
    isPlaying: Boolean,
    effectiveHapticMode: HapticMotorMode,
    isPreAnalyzed: Boolean,
    showTechnicalDetails: Boolean,
    accentColor: Color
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

    val leftLevel = ((bass * 0.56f + mid * 0.34f + high * 0.18f) * 1.15f).coerceIn(0f, 1f)
    val rightLevel = ((bass * 0.42f + mid * 0.40f + high * 0.28f) * 1.15f).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF12161B),
        border = BorderStroke(1.dp, Color(0xFF252D36)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "L",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    ),
                    color = Color(0xFF8C97A3)
                )
                Text(
                    text = "R",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    ),
                    color = Color(0xFF8C97A3)
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(16.dp)
            ) {
                val segments = 18
                val gapX = 2.5.dp.toPx()
                val gapY = 3.dp.toPx()
                val segW = (size.width - gapX * (segments - 1)) / segments
                val segH = (size.height - gapY) / 2f

                fun drawChannelRow(y: Float, level: Float) {
                    val litCount = (level * segments).toInt()
                    for (i in 0 until segments) {
                        val activeColor = when {
                            i >= 14 -> Color(0xFFFF5A5F)
                            i >= 10 -> Color(0xFFFFB74D)
                            else -> Color(0xFF5BE697)
                        }
                        val isLit = i < litCount
                        drawRoundRect(
                            color = if (isLit) activeColor else Color(0xFF232A32),
                            topLeft = Offset(i * (segW + gapX), y),
                            size = Size(segW, segH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    }
                }

                drawChannelRow(0f, leftLevel)
                drawChannelRow(segH + gapY, rightLevel)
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
                    if (isPreAnalyzed) append("·PRE")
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = accentColor
            )
        }
    }
}
