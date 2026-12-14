package com.example.myapplication.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Immutable
data class VolumeHudState(
    val currentVolume: Int = 0,
    val maxVolume: Int = 15,
    val isMuted: Boolean = false,
    val triggerNonce: Long = 0L
) {
    val fraction: Float
        get() = if (isMuted || maxVolume <= 0) 0f else (currentVolume.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
}

/**
 * Minimalist floating Material 3 Expressive volume pill that replaces Android's system volume HUD
 * while Hummer is in the foreground. Supports hardware volume buttons, tap/drag fine adjustment,
 * and tap-to-mute on the speaker icon.
 */
@Composable
fun MinimalistVolumeOverlay(
    state: VolumeHudState,
    onSetVolumeFraction: (Float) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    var visible by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(state.fraction) }

    LaunchedEffect(state.triggerNonce, isDragging) {
        if (state.triggerNonce == 0L) return@LaunchedEffect
        visible = true
        if (!isDragging) {
            delay(1750L)
            visible = false
        }
    }

    LaunchedEffect(state.fraction, isDragging) {
        if (!isDragging) {
            dragFraction = state.fraction
        }
    }

    val displayedFraction = if (isDragging) dragFraction else state.fraction

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 12.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                initialOffsetY = { -it }
            ) + fadeIn(tween(140)) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(160)
            ),
            exit = slideOutVertically(
                animationSpec = tween(220),
                targetOffsetY = { -it / 2 }
            ) + fadeOut(tween(200)) + scaleOut(
                targetScale = 0.94f,
                animationSpec = tween(200)
            )
        ) {
            MinimalistVolumePill(
                fraction = displayedFraction,
                isMuted = state.isMuted || displayedFraction <= 0.001f,
                isDragging = isDragging,
                onDragStart = { startFraction ->
                    isDragging = true
                    dragFraction = startFraction
                    onSetVolumeFraction(startFraction)
                },
                onDragFraction = { newFraction ->
                    dragFraction = newFraction
                    onSetVolumeFraction(newFraction)
                },
                onDragEnd = {
                    isDragging = false
                },
                onToggleMute = onToggleMute
            )
        }
    }
}

@Composable
internal fun MinimalistVolumePill(
    fraction: Float,
    isMuted: Boolean,
    isDragging: Boolean,
    onDragStart: (Float) -> Unit,
    onDragFraction: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (isDragging) {
            spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
        } else {
            spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy)
        },
        label = "minimalistVolumeFill"
    )

    val percent = (animatedFraction * 100f).roundToInt().coerceIn(0, 100)
    val volumeIcon = when {
        isMuted || percent == 0 -> Icons.AutoMirrored.Rounded.VolumeOff
        percent < 50 -> Icons.AutoMirrored.Rounded.VolumeDown
        else -> Icons.AutoMirrored.Rounded.VolumeUp
    }

    var trackWidthPx by remember { mutableFloatStateOf(1f) }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .width(224.dp)
            .height(42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleMute()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = volumeIcon,
                    contentDescription = if (isMuted) "Unmute volume" else "Mute volume",
                    tint = if (isMuted) colorScheme.onSurfaceVariant else colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Interactive minimalist volume bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp)
                    .onSizeChanged { size ->
                        if (size.width > 0) trackWidthPx = size.width.toFloat()
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val target = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDragStart(target)
                            onDragEnd()
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val target = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                                onDragStart(target)
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val target = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                                onDragFraction(target)
                            }
                        )
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isMuted) colorScheme.onSurfaceVariant else colorScheme.primary)
                    )
                }
            }

            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (isMuted) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(min = 32.dp)
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun MinimalistVolumePillDarkPreview() {
    MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        Box(modifier = Modifier.padding(20.dp)) {
            MinimalistVolumePill(
                fraction = 0.67f,
                isMuted = false,
                isDragging = false,
                onDragStart = {},
                onDragFraction = {},
                onDragEnd = {},
                onToggleMute = {}
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFFEF7FF)
@Composable
private fun MinimalistVolumePillLightPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        Box(modifier = Modifier.padding(20.dp)) {
            MinimalistVolumePill(
                fraction = 0.4f,
                isMuted = false,
                isDragging = false,
                onDragStart = {},
                onDragFraction = {},
                onDragEnd = {},
                onToggleMute = {}
            )
        }
    }
}
