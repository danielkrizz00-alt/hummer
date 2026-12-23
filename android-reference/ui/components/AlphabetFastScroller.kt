package com.example.myapplication.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Extracts the uppercase alphabetical index letter (A-Z, or '#' for digits/symbols)
 * from a song title, album name, or artist name.
 */
fun alphabeticalLetterFor(label: String): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return "#"
    val ch = trimmed.first().uppercaseChar()
    return if (ch.isLetter()) ch.toString() else "#"
}

/**
 * Vertical side fast-scroll slider for Library lists & grids.
 *
 * Dragging or tapping along the right rail jumps smoothly to the corresponding item
 * and reveals a floating Material 3 letter bubble showing the current alphabetical section.
 */
@Composable
fun AlphabetFastScroller(
    itemCount: Int,
    firstVisibleIndexProvider: () -> Int,
    letterForIndex: (Int) -> String,
    onScrollToIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (itemCount <= 1) return

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var showBubbleAfterTap by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var activeLetter by remember { mutableStateOf("") }

    val thumbHeightDp = 46.dp
    val thumbHeightPx = with(density) { thumbHeightDp.toPx() }
    val bubbleSizeDp = 62.dp
    val bubbleSizePx = with(density) { bubbleSizeDp.toPx() }
    val bubbleOffsetXPx = with(density) { -42.dp.roundToPx() }

    val maxIndexFloat = (itemCount - 1).coerceAtLeast(1).toFloat()

    // Helper evaluated ONLY in Layout phase (Modifier.offset { ... }) so scrolling the list
    // causes ZERO recompositions of AlphabetFastScroller!
    fun computeThumbTopPx(): Float {
        val usable = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val fraction = if (isDragging || showBubbleAfterTap) {
            dragFraction
        } else {
            (firstVisibleIndexProvider().toFloat() / maxIndexFloat).coerceIn(0f, 1f)
        }
        return (fraction * usable).coerceIn(0f, usable)
    }

    // Auto-hide the bubble briefly after a tap gesture
    LaunchedEffect(showBubbleAfterTap) {
        if (showBubbleAfterTap) {
            delay(750)
            showBubbleAfterTap = false
        }
    }

    fun jumpToY(yPx: Float, isTap: Boolean = false) {
        val usable = (trackHeightPx - thumbHeightPx).coerceAtLeast(1f)
        val rawFraction = ((yPx - thumbHeightPx / 2f) / usable).coerceIn(0f, 1f)
        dragFraction = rawFraction
        val targetIndex = (rawFraction * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
        val letter = letterForIndex(targetIndex)
        if (letter != activeLetter) {
            activeLetter = letter
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        onScrollToIndex(targetIndex)
        if (isTap) {
            showBubbleAfterTap = true
        }
    }

    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 7.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "fastScrollThumbWidth"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (isDragging || showBubbleAfterTap) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        },
        animationSpec = tween(160),
        label = "fastScrollThumbColor"
    )

    val bubbleVisible = (isDragging || showBubbleAfterTap) && activeLetter.isNotEmpty()

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .onSizeChanged { size ->
                if (size.height > 0) {
                    trackHeightPx = size.height.toFloat()
                }
            }
    ) {
        // Floating alphabetical indicator bubble beside the slider thumb
        AnimatedVisibility(
            visible = bubbleVisible,
            enter = fadeIn(tween(110)) + scaleIn(
                initialScale = 0.72f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.8f, animationSpec = tween(160)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset {
                    val thumbTop = computeThumbTopPx()
                    val bubbleTop = (thumbTop + (thumbHeightPx - bubbleSizePx) / 2f)
                        .coerceIn(0f, (trackHeightPx - bubbleSizePx).coerceAtLeast(0f))
                    IntOffset(x = bubbleOffsetXPx, y = bubbleTop.roundToInt())
                }
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 28.dp,
                    topEnd = 28.dp,
                    bottomStart = 28.dp,
                    bottomEnd = 8.dp
                ),
                color = MaterialTheme.colorScheme.primaryContainer,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.size(bubbleSizeDp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = activeLetter,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        // Interactive right-edge slider rail & thumb
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(30.dp)
                .pointerInput(itemCount, trackHeightPx) {
                    detectTapGestures { offset ->
                        jumpToY(offset.y, isTap = true)
                    }
                }
                .pointerInput(itemCount, trackHeightPx) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            showBubbleAfterTap = false
                            jumpToY(offset.y)
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            jumpToY(change.position.y)
                        },
                        onDragEnd = {
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                }
        ) {
            // Subtle vertical track line
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 3.dp)
                    .width(4.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
            )

            // Draggable slider thumb (reads scroll index only in Layout phase)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(x = 0, y = computeThumbTopPx().roundToInt()) }
                    .padding(end = 1.dp)
                    .width(thumbWidth)
                    .height(thumbHeightDp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(thumbColor)
            )
        }
    }
}
