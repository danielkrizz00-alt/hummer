package com.example.myapplication.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.LyricLine
import com.example.myapplication.data.TrackLyrics
import kotlinx.coroutines.launch
import kotlin.math.abs

private sealed interface LyricsDisplayItem {
    val itemKey: String

    data class LineEntry(
        val lineIndex: Int,
        val line: LyricLine,
        val effectiveEndMs: Long?
    ) : LyricsDisplayItem {
        override val itemKey: String = "line_${lineIndex}_${line.timestampMs ?: -1L}"
    }

    data class PauseDots(
        val id: String,
        val startMs: Long,
        val endMs: Long
    ) : LyricsDisplayItem {
        override val itemKey: String = "pause_$id"
    }
}

private fun buildLyricsDisplayItems(lyrics: TrackLyrics): List<LyricsDisplayItem> {
    if (!lyrics.isSynced) {
        return lyrics.lines.mapIndexed { idx, line ->
            LyricsDisplayItem.LineEntry(lineIndex = idx, line = line, effectiveEndMs = null)
        }
    }

    val result = mutableListOf<LyricsDisplayItem>()
    val lines = lyrics.lines

    // Intro pause dots if the first lyric begins after >= 3 seconds
    val firstStart = lines.firstOrNull()?.timestampMs
    if (firstStart != null && firstStart >= 3000L) {
        result.add(LyricsDisplayItem.PauseDots(id = "intro", startMs = 0L, endMs = firstStart))
    }

    for (i in lines.indices) {
        val line = lines[i]
        val startMs = line.timestampMs
        val nextStartMs = lines.getOrNull(i + 1)?.timestampMs

        // Determine where this line finishes so instrumental gaps show the 3-dot pause cue
        val explicitEndMs = line.endTimestampMs
            ?: line.words.lastOrNull()?.let { it.endMs ?: (it.startMs + 650L) }
        val estimatedDurationMs = (line.text.length * 72L).coerceIn(2200L, 5200L)
        val effectiveEndMs = when {
            startMs == null -> null
            explicitEndMs != null && explicitEndMs > startMs -> explicitEndMs
            nextStartMs != null && nextStartMs - startMs >= estimatedDurationMs + 3400L ->
                startMs + estimatedDurationMs
            else -> nextStartMs
        }

        result.add(
            LyricsDisplayItem.LineEntry(
                lineIndex = i,
                line = line,
                effectiveEndMs = effectiveEndMs
            )
        )

        if (startMs != null && nextStartMs != null && effectiveEndMs != null) {
            val gapMs = nextStartMs - effectiveEndMs
            val minGapForPause = if (explicitEndMs != null) 2200L else 3200L
            if (gapMs >= minGapForPause) {
                result.add(
                    LyricsDisplayItem.PauseDots(
                        id = "gap_$i",
                        startMs = effectiveEndMs,
                        endMs = nextStartMs
                    )
                )
            }
        }
    }

    return result
}

/**
 * Minimalist Material You lyrics surface supporting:
 * - Standard & Enhanced LRC + TTML embedded lyrics
 * - Word-by-word magnification highlight on supported files
 * - Progressive 3-dot instrumental pause countdown (dim -> bright 1st, 2nd, 3rd)
 * - Stable, zero-jolt scroll layout (no height snap/reset when lines finish)
 * - Intuitive swipe gestures:
 *     - Swipe left / right: Next / Previous track
 *     - Swipe up / down (in stage view): Switch back to Artwork / Vinyl view
 * - Optional Full-Screen expand toggle (where lyrics scroll freely vertically)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlacLyricsView(
    lyrics: TrackLyrics?,
    positionMs: Long,
    isFlacTrack: Boolean,
    onSeekToLine: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isFullScreen: Boolean = false,
    showTechnicalDetails: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null,
    onSwipeNext: (() -> Unit)? = null,
    onSwipePrevious: (() -> Unit)? = null,
    onSwipeToggleArtwork: ((direction: Int) -> Unit)? = null
) {
    val surfaceShape = if (isFullScreen) RoundedCornerShape(0.dp) else RoundedCornerShape(28.dp)
    val surfaceColor = if (isFullScreen) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    val scope = rememberCoroutineScope()
    val dragOffsetX = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }

    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val horizontalThresholdPx = with(density) { 64.dp.toPx() }
    val verticalThresholdPx = with(density) { 54.dp.toPx() }
    val maxVisualOffsetPx = with(density) { 46.dp.toPx() }

    val latestSwipeNext by rememberUpdatedState(onSwipeNext)
    val latestSwipePrevious by rememberUpdatedState(onSwipePrevious)
    val latestSwipeToggleArtwork by rememberUpdatedState(onSwipeToggleArtwork)
    val allowVerticalSwipeSwitch = !isFullScreen && onSwipeToggleArtwork != null
    val hasHorizontalSwipe = onSwipeNext != null || onSwipePrevious != null

    val swipeModifier = if (allowVerticalSwipeSwitch || hasHorizontalSwipe) {
        Modifier.pointerInput(allowVerticalSwipeSwitch, hasHorizontalSwipe) {
            awaitEachGesture {
                // Observe pointer events on Initial pass so drags anywhere over the stage lyrics card
                // work reliably while taps still fall through to clickable lyric lines & buttons.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var totalDx = 0f
                var totalDy = 0f
                var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical, -1 = yield to vertical scroll
                val activePointerId = down.id

                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == activePointerId }
                        ?: event.changes.firstOrNull()
                        ?: break
                    if (!change.pressed) break

                    val delta = change.positionChange()
                    totalDx += delta.x
                    totalDy += delta.y

                    if (lockedAxis == 0) {
                        if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                            lockedAxis = when {
                                hasHorizontalSwipe && abs(totalDx) > abs(totalDy) * 1.15f -> 1
                                allowVerticalSwipeSwitch && abs(totalDy) >= abs(totalDx) -> 2
                                else -> -1
                            }
                        }
                    }

                    if (lockedAxis == 1) {
                        change.consume()
                        val clampedX = (totalDx * 0.36f).coerceIn(-maxVisualOffsetPx, maxVisualOffsetPx)
                        scope.launch { dragOffsetX.snapTo(clampedX) }
                    } else if (lockedAxis == 2) {
                        change.consume()
                        val clampedY = (totalDy * 0.36f).coerceIn(-maxVisualOffsetPx, maxVisualOffsetPx)
                        scope.launch { dragOffsetY.snapTo(clampedY) }
                    }
                }

                when (lockedAxis) {
                    1 -> {
                        if (totalDx <= -horizontalThresholdPx) {
                            latestSwipeNext?.invoke()
                        } else if (totalDx >= horizontalThresholdPx) {
                            latestSwipePrevious?.invoke()
                        }
                    }

                    2 -> {
                        if (abs(totalDy) >= verticalThresholdPx) {
                            latestSwipeToggleArtwork?.invoke(if (totalDy < 0f) 1 else -1)
                        }
                    }
                }

                if (dragOffsetX.value != 0f || dragOffsetY.value != 0f) {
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
        }
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .then(swipeModifier)
            .graphicsLayer {
                translationX = dragOffsetX.value
                translationY = dragOffsetY.value
            },
        shape = surfaceShape,
        color = surfaceColor
    ) {
        if (lyrics == null || lyrics.lines.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize()) {
                EmptyLyricsState(
                    isFlacTrack = isFlacTrack,
                    showTechnicalDetails = showTechnicalDetails
                )
                if (onToggleFullScreen != null) {
                    IconButton(
                        onClick = onToggleFullScreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isFullScreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = if (isFullScreen) "Exit full screen lyrics" else "Full screen lyrics"
                        )
                    }
                }
            }
            return@Surface
        }

        val displayItems = remember(lyrics) { buildLyricsDisplayItems(lyrics) }

        val activeDisplayIndex = remember(displayItems, positionMs, lyrics.isSynced) {
            if (!lyrics.isSynced) {
                -1
            } else {
                var activeIdx = -1
                val leadPos = positionMs + 120L
                for (i in displayItems.indices) {
                    when (val item = displayItems[i]) {
                        is LyricsDisplayItem.PauseDots -> {
                            if (leadPos >= item.startMs && leadPos < item.endMs) {
                                activeIdx = i
                                break
                            }
                        }

                        is LyricsDisplayItem.LineEntry -> {
                            val ts = item.line.timestampMs ?: continue
                            if (ts <= leadPos) {
                                activeIdx = i
                            } else {
                                break
                            }
                        }
                    }
                }
                activeIdx
            }
        }

        val listState = rememberLazyListState()

        // Smooth centered scroll keyed strictly on activeDisplayIndex & lyrics identity so it never resets mid-line
        LaunchedEffect(lyrics, activeDisplayIndex) {
            if (activeDisplayIndex >= 0 && !listState.isScrollInProgress) {
                val viewportHeight = listState.layoutInfo.viewportSize.height
                val focusOffset = if (viewportHeight > 0) -(viewportHeight * 0.28f).toInt() else -120
                listState.animateScrollToItem(
                    index = activeDisplayIndex,
                    scrollOffset = focusOffset
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top source pill + optional Full-Screen expand button
            val badgeLabel = if (showTechnicalDetails) {
                buildString {
                    append("FLAC Vorbis")
                    if (!lyrics.sourceTag.isNullOrBlank()) {
                        append(" · ${lyrics.sourceTag}")
                    }
                    append(
                        when {
                            lyrics.hasWordSync -> " · Word Sync"
                            lyrics.isSynced -> " · Synced"
                            else -> " · Unsynced"
                        }
                    )
                }
            } else {
                when {
                    lyrics.hasWordSync -> "Live Lyrics"
                    lyrics.isSynced -> "Synced Lyrics"
                    else -> "Lyrics"
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }

                if (onToggleFullScreen != null) {
                    IconButton(
                        onClick = onToggleFullScreen,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isFullScreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = if (isFullScreen) "Exit full screen lyrics" else "Full screen lyrics",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }

            val baseFontSize = if (isFullScreen) 24.sp else 20.sp
            val baseLineHeight = if (isFullScreen) 34.sp else 28.sp

            LazyColumn(
                state = listState,
                userScrollEnabled = isFullScreen,
                contentPadding = PaddingValues(
                    start = if (isFullScreen) 24.dp else 18.dp,
                    end = if (isFullScreen) 24.dp else 18.dp,
                    top = 24.dp,
                    bottom = 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = displayItems,
                    key = { _, item -> item.itemKey }
                ) { displayIdx, item ->
                    when (item) {
                        is LyricsDisplayItem.PauseDots -> {
                            val isPauseActive = displayIdx == activeDisplayIndex
                            val progress = if (positionMs < item.startMs) {
                                0f
                            } else if (positionMs >= item.endMs) {
                                1f
                            } else {
                                ((positionMs - item.startMs).toFloat() /
                                    (item.endMs - item.startMs).coerceAtLeast(1L).toFloat())
                                    .coerceIn(0f, 1f)
                            }
                            LyricsPauseDotsRow(
                                isActive = isPauseActive,
                                progress = progress,
                                onClick = { onSeekToLine(item.startMs) }
                            )
                        }

                        is LyricsDisplayItem.LineEntry -> {
                            val line = item.line
                            val isSynced = lyrics.isSynced
                            val isActive = isSynced && displayIdx == activeDisplayIndex
                            val distance = if (isSynced && activeDisplayIndex >= 0) abs(displayIdx - activeDisplayIndex) else 0
                            val isPast = isSynced && activeDisplayIndex >= 0 && displayIdx < activeDisplayIndex

                            val lineScale by animateFloatAsState(
                                targetValue = when {
                                    !isSynced -> 1f
                                    isActive -> 1.03f
                                    distance == 1 -> 0.95f
                                    else -> 0.92f
                                },
                                animationSpec = spring(
                                    dampingRatio = 0.84f,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "lyricScale"
                            )

                            val lineAlpha by animateFloatAsState(
                                targetValue = when {
                                    !isSynced -> 0.92f
                                    isActive -> 1f
                                    isPast -> 0.42f
                                    distance == 1 -> 0.74f
                                    distance == 2 -> 0.56f
                                    else -> 0.44f
                                },
                                animationSpec = tween(durationMillis = 420),
                                label = "lyricAlpha"
                            )

                            val textColor by animateColorAsState(
                                targetValue = when {
                                    !isSynced -> MaterialTheme.colorScheme.onSurface
                                    isActive -> MaterialTheme.colorScheme.onPrimaryContainer
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(durationMillis = 380),
                                label = "lyricLineColor"
                            )

                            val pillBgColor by animateColorAsState(
                                targetValue = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(durationMillis = 380),
                                label = "lyricPillBg"
                            )

                            val accentBarProgress by animateFloatAsState(
                                targetValue = if (isActive) 1f else 0f,
                                animationSpec = tween(durationMillis = 360),
                                label = "lyricBarProgress"
                            )
                            val accentBarColor = MaterialTheme.colorScheme.primary

                            // Fixed horizontal & vertical padding guarantees zero re-wrap or height jump on line change
                            val interactiveModifier = if (line.timestampMs != null) {
                                Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(pillBgColor)
                                    .clickable { onSeekToLine(line.timestampMs) }
                                    .drawBehind {
                                        if (accentBarProgress > 0.01f) {
                                            val barW = 4.dp.toPx()
                                            val barH = (size.height * 0.54f * accentBarProgress)
                                            val topY = (size.height - barH) / 2f
                                            drawRoundRect(
                                                color = accentBarColor.copy(alpha = accentBarProgress),
                                                topLeft = Offset(8.dp.toPx(), topY),
                                                size = Size(barW, barH),
                                                cornerRadius = CornerRadius(barW, barW)
                                            )
                                        }
                                    }
                                    .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
                            } else {
                                Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(pillBgColor)
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            }

                            Box(
                                contentAlignment = Alignment.CenterStart,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(interactiveModifier)
                            ) {
                                if (isActive && line.words.isNotEmpty()) {
                                    // Word-by-word animated highlight (current word slightly larger & brighter)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        line.words.forEachIndexed { wIdx, word ->
                                            val nextWordStart = line.words.getOrNull(wIdx + 1)?.startMs
                                            val wordEnd = word.endMs ?: nextWordStart ?: (word.startMs + 650L)
                                            val isCurrentWord = positionMs + 80L >= word.startMs && positionMs < wordEnd + 90L
                                            val isSungWord = positionMs >= wordEnd + 90L

                                            val wordScale by animateFloatAsState(
                                                targetValue = if (isCurrentWord) 1.15f else 1.0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.68f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                label = "wordScale_$wIdx"
                                            )
                                            val wordColor by animateColorAsState(
                                                targetValue = when {
                                                    isCurrentWord -> MaterialTheme.colorScheme.primary
                                                    isSungWord -> MaterialTheme.colorScheme.onPrimaryContainer
                                                    else -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.50f)
                                                },
                                                animationSpec = tween(durationMillis = 160),
                                                label = "wordColor_$wIdx"
                                            )

                                            Text(
                                                text = word.text,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    fontSize = baseFontSize,
                                                    lineHeight = baseLineHeight,
                                                    fontWeight = if (isCurrentWord) FontWeight.ExtraBold else FontWeight.SemiBold
                                                ),
                                                color = wordColor,
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = wordScale
                                                    scaleY = wordScale
                                                    translationY = if (isCurrentWord) -2.dp.toPx() else 0f
                                                    transformOrigin = TransformOrigin(0.5f, 0.75f)
                                                }
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = line.text.ifBlank { " " },
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontSize = baseFontSize,
                                            lineHeight = baseLineHeight,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = textColor,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                scaleX = lineScale
                                                scaleY = lineScale
                                                alpha = lineAlpha
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Instrumental pause indicator with three dots that start dark and progressively
 * brighten one -> second -> third as the pause counts down to the next lyric line.
 */
@Composable
private fun LyricsPauseDotsRow(
    isActive: Boolean,
    progress: Float,
    onClick: () -> Unit
) {
    val dimColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val brightColor = MaterialTheme.colorScheme.primary

    val rowAlpha by animateFloatAsState(
        targetValue = if (isActive) 1f else 0.26f,
        animationSpec = tween(durationMillis = 320),
        label = "pauseRowAlpha"
    )
    val pillColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 320),
        label = "pausePillColor"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = pillColor,
            modifier = Modifier.graphicsLayer { alpha = rowAlpha }
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                for (dotIndex in 0 until 3) {
                    val segStart = dotIndex * (1f / 3f)
                    val segSpan = 1f / 3f
                    val dotLit = if (isActive) {
                        ((progress - segStart) / segSpan).coerceIn(0f, 1f)
                    } else {
                        0f
                    }

                    val smoothLit by animateFloatAsState(
                        targetValue = dotLit,
                        animationSpec = tween(durationMillis = 120),
                        label = "pauseDot_$dotIndex"
                    )
                    val dotScale = 0.82f + smoothLit * 0.36f
                    val dotColor = lerp(dimColor, brightColor, smoothLit)

                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .graphicsLayer {
                                scaleX = dotScale
                                scaleY = dotScale
                            }
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

/**
 * Full-screen immersive lyrics view with compact top header, swipe-left/right track skipping,
 * swipe-down header dismiss, and bottom transport controls.
 */
@Composable
fun FullScreenLyricsOverlay(
    track: AudioTrack?,
    lyrics: TrackLyrics?,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    audioPulse: Float,
    showTechnicalDetails: Boolean = false,
    onSeekTo: (Long) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onExitFullScreen: () -> Unit
) {
    BackHandler(onBack = onExitFullScreen)

    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 48.dp.toPx() }
    val latestExitFullScreen by rememberUpdatedState(onExitFullScreen)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            // Minimal top track header + close full screen (also swipe down/up to close)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var dy = 0f
                            while (true) {
                                val ev = awaitPointerEvent()
                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) break
                                dy += ch.positionChange().y
                            }
                            if (abs(dy) >= dismissThresholdPx) {
                                latestExitFullScreen()
                            }
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = track?.title ?: "No Track",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(onClick = onExitFullScreen) {
                    Icon(
                        imageVector = Icons.Rounded.CloseFullscreen,
                        contentDescription = "Exit full screen lyrics"
                    )
                }
            }

            // Full-height animated lyrics (vertically scrollable + horizontal swipe skips tracks)
            FlacLyricsView(
                lyrics = lyrics,
                positionMs = positionMs,
                isFlacTrack = track?.isFlac == true,
                onSeekToLine = onSeekTo,
                isFullScreen = true,
                showTechnicalDetails = showTechnicalDetails,
                onToggleFullScreen = null,
                onSwipeNext = onNext,
                onSwipePrevious = onPrevious,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )

            // Compact bottom wavy bar + transport controls
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    WavyPlaybackBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isPlaying = isPlaying,
                        speed = speed,
                        audioPulse = audioPulse,
                        enabled = track != null && durationMs > 0L,
                        onSeekTo = onSeekTo
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onPrevious, enabled = track != null) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        FilledIconButton(
                            onClick = onPlayPause,
                            enabled = track != null,
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.size(54.dp)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        IconButton(onClick = onNext, enabled = track != null) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLyricsState(
    isFlacTrack: Boolean,
    showTechnicalDetails: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.size(36.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (showTechnicalDetails) "No embedded lyrics" else "No lyrics available",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (showTechnicalDetails) {
                if (isFlacTrack) {
                    "This FLAC file does not contain LYRICS, SYNCEDLYRICS, or UNSYNCEDLYRICS Vorbis comments."
                } else {
                    "Load a FLAC file with embedded Vorbis lyrics tags to display synced or plain lyrics here."
                }
            } else {
                "This song doesn't include embedded lyrics. Swipe up or down to return to artwork."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
