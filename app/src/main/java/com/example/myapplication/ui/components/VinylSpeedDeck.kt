package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.playback.VinylPitchMath
import java.util.Locale
import kotlin.math.abs

/**
 * Minimalist Material You speed control card.
 * Pitch is physically linked to playback speed (pitch ratio == speed ratio).
 * Displays friendly labels by default, or full turntable specs (RPM, A4 Hz, 33⅓/45, Inertia)
 * when Technical Details mode is enabled in Developer Options.
 */
@Composable
fun VinylSpeedDeck(
    speed: Float,
    motorInertiaEnabled: Boolean,
    showTechnicalDetails: Boolean = false,
    onSpeedChanged: (Float) -> Unit,
    onQuartzLockSnapped: () -> Unit,
    onToggleMotorInertia: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semitones = remember(speed) { VinylPitchMath.semitonesForSpeed(speed) }
    val rpm = remember(speed) { VinylPitchMath.rpmForSpeed(speed) }
    val hz = remember(speed) { VinylPitchMath.referenceHzForSpeed(speed) }
    val isQuartzLocked = abs(speed - 1.0f) < 0.005f

    val speedText = remember(speed) { String.format(Locale.US, "%.2f×", speed) }
    val pitchText = remember(semitones, showTechnicalDetails, isQuartzLocked) {
        if (!showTechnicalDetails && isQuartzLocked) {
            "Normal"
        } else {
            val sign = if (semitones > 0.005f) "+" else ""
            if (showTechnicalDetails) {
                String.format(Locale.US, "%s%.2f st", sign, semitones)
            } else {
                String.format(Locale.US, "%s%.1f st", sign, semitones)
            }
        }
    }
    val rpmText = remember(rpm) { String.format(Locale.US, "%.1f RPM", rpm) }
    val hzText = remember(hz) { String.format(Locale.US, "%.0f Hz", hz) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            // Minimalist tabular readout row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricReadout(
                    label = if (showTechnicalDetails) "SPEED" else "Speed",
                    value = speedText,
                    highlighted = !isQuartzLocked
                )
                MetricReadout(
                    label = if (showTechnicalDetails) "PITCH (LINKED)" else "Pitch",
                    value = pitchText,
                    highlighted = !isQuartzLocked,
                    alignment = if (showTechnicalDetails) Alignment.CenterHorizontally else Alignment.End
                )
                if (showTechnicalDetails) {
                    MetricReadout(
                        label = "PLATTER · A4",
                        value = "$rpmText · $hzText",
                        highlighted = false,
                        alignment = Alignment.End
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Continuous varispeed fader with soft magnetic snap at 1.00x
            Slider(
                value = speed,
                onValueChange = { raw ->
                    val snapped = if (abs(raw - 1.0f) < 0.022f) 1.0f else raw
                    val crossedIntoLock = snapped == 1.0f && abs(speed - 1.0f) >= 0.005f
                    onSpeedChanged(snapped)
                    if (crossedIntoLock) {
                        onQuartzLockSnapped()
                    }
                },
                valueRange = VinylPitchMath.MIN_SPEED..VinylPitchMath.MAX_SPEED,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier.fillMaxWidth()
            )

            // Speed presets + Smooth Stop / Motor Inertia toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SpeedPresetChip(
                    label = if (showTechnicalDetails) "0.80×" else "Slow",
                    selected = abs(speed - 0.80f) < 0.015f,
                    onClick = { onSpeedChanged(0.80f) },
                    modifier = Modifier.weight(1f)
                )
                SpeedPresetChip(
                    label = if (showTechnicalDetails) "33⅓" else "Normal",
                    selected = isQuartzLocked,
                    onClick = {
                        onSpeedChanged(1.0f)
                        onQuartzLockSnapped()
                    },
                    modifier = Modifier.weight(1f)
                )
                SpeedPresetChip(
                    label = if (showTechnicalDetails) "45" else "Fast",
                    selected = abs(speed - VinylPitchMath.RPM_45_SPEED) < 0.015f,
                    onClick = { onSpeedChanged(VinylPitchMath.RPM_45_SPEED) },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = motorInertiaEnabled,
                    onClick = onToggleMotorInertia,
                    label = {
                        Text(
                            text = if (showTechnicalDetails) "Inertia" else "Fade",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = null,
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun SpeedPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    maxLines = 1
                )
            }
        },
        shape = RoundedCornerShape(12.dp),
        border = null,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = modifier
    )
}

@Composable
private fun MetricReadout(
    label: String,
    value: String,
    highlighted: Boolean,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
