package com.example.myapplication.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.haptics.HapticHardwareCapabilities
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.haptics.HapticSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HapticSettingsSheet(
    settings: HapticSettings,
    capabilities: HapticHardwareCapabilities,
    effectiveMode: HapticMotorMode,
    isCurrentTrackPreAnalyzed: Boolean,
    showTechnicalDetails: Boolean = false,
    onSelectMotorMode: (HapticMotorMode) -> Unit,
    onToggleMediaHaptics: (Boolean) -> Unit,
    onToggleToneAdaptiveHaptics: (Boolean) -> Unit,
    onTogglePlatterHaptics: (Boolean) -> Unit,
    onIntensityChanged: (Float) -> Unit,
    onSensitivityChanged: (Float) -> Unit,
    onTestPulse: () -> Unit,
    onOpenLabs: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = if (showTechnicalDetails) "Haptic Engine" else "Haptics",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Hardware capabilities pill
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (showTechnicalDetails) {
                                capabilities.summaryLabel
                            } else {
                                when (effectiveMode) {
                                    HapticMotorMode.LRA_HD -> "HD Haptics Ready"
                                    HapticMotorMode.STANDARD_FALLBACK -> "Standard Vibration"
                                    else -> "Haptics Off"
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (showTechnicalDetails) {
                                buildString {
                                    append("Active profile: ${effectiveMode.title}")
                                    if (isCurrentTrackPreAnalyzed) {
                                        append(" · Pre-analyzed map active")
                                    }
                                }
                            } else {
                                when (effectiveMode) {
                                    HapticMotorMode.LRA_HD -> "Rich music-reactive feedback enabled"
                                    HapticMotorMode.STANDARD_FALLBACK -> "Classic beat feedback enabled"
                                    else -> "Turn on a profile below to feel the beat"
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = if (showTechnicalDetails) "Motor Profile" else "Feel Profile",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))

            val modes = HapticMotorMode.entries
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = settings.motorMode == mode,
                        onClick = { onSelectMotorMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                        icon = {},
                        label = {
                            Text(
                                text = if (showTechnicalDetails) {
                                    when (mode) {
                                        HapticMotorMode.STANDARD_FALLBACK -> "Standard"
                                        else -> mode.title
                                    }
                                } else {
                                    when (mode) {
                                        HapticMotorMode.AUTO -> "Auto"
                                        HapticMotorMode.LRA_HD -> "HD"
                                        HapticMotorMode.STANDARD_FALLBACK -> "Standard"
                                        HapticMotorMode.OFF -> "Off"
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (showTechnicalDetails) {
                    settings.motorMode.subtitle
                } else {
                    when (settings.motorMode) {
                        HapticMotorMode.AUTO -> "Automatically chooses the best vibration feel for your phone."
                        HapticMotorMode.LRA_HD -> "Crisp, detailed beat and texture feedback."
                        HapticMotorMode.STANDARD_FALLBACK -> "Classic rhythmic vibration pulses."
                        HapticMotorMode.OFF -> "All playback vibrations are turned off."
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))

            HapticToggleRow(
                title = if (showTechnicalDetails) "Media-Reactive Beat Haptics" else "Beat Feedback",
                subtitle = if (showTechnicalDetails) {
                    "Real-time low, mid, and high transient pulses from decoded PCM"
                } else {
                    "Feel kicks, percussion, and rhythm live as your music plays"
                },
                checked = settings.mediaHapticsEnabled,
                enabled = effectiveMode != HapticMotorMode.OFF,
                onCheckedChange = onToggleMediaHaptics
            )

            Spacer(modifier = Modifier.height(12.dp))

            HapticToggleRow(
                title = if (showTechnicalDetails) "Tone-Adaptive Haptic Shaping" else "Dynamic Texture",
                subtitle = if (showTechnicalDetails) {
                    "Matches vibration texture to sub-bass drops, snares, bright hats, and warm grooves"
                } else {
                    "Adapts vibration feel to deep bass, crisp snares, and warm grooves"
                },
                checked = settings.toneAdaptiveHapticsEnabled,
                enabled = effectiveMode != HapticMotorMode.OFF && settings.mediaHapticsEnabled,
                onCheckedChange = onToggleToneAdaptiveHaptics
            )

            Spacer(modifier = Modifier.height(12.dp))

            HapticToggleRow(
                title = if (showTechnicalDetails) "Vinyl Platter & Controls" else "Touch & Controls",
                subtitle = if (showTechnicalDetails) {
                    "Rotational scrub detents, quartz lock notch, and spin inertia"
                } else {
                    "Subtle taps when scrubbing, changing speed, or tapping buttons"
                },
                checked = settings.uiPlatterHapticsEnabled,
                enabled = effectiveMode != HapticMotorMode.OFF,
                onCheckedChange = onTogglePlatterHaptics
            )

            Spacer(modifier = Modifier.height(20.dp))

            LabeledSlider(
                label = "Intensity",
                valueText = "${(settings.intensity * 100).roundToInt()}%",
                value = settings.intensity,
                valueRange = 0.15f..1.0f,
                enabled = effectiveMode != HapticMotorMode.OFF,
                onValueChange = onIntensityChanged
            )

            Spacer(modifier = Modifier.height(12.dp))

            LabeledSlider(
                label = "Beat Sensitivity",
                valueText = "${(settings.sensitivity * 100).roundToInt()}%",
                value = settings.sensitivity,
                valueRange = 0.0f..1.0f,
                enabled = effectiveMode != HapticMotorMode.OFF && settings.mediaHapticsEnabled,
                onValueChange = onSensitivityChanged
            )

            Spacer(modifier = Modifier.height(20.dp))

            FilledTonalButton(
                onClick = onTestPulse,
                enabled = effectiveMode != HapticMotorMode.OFF,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Test ${effectiveMode.title} Multi-Tone Pulse",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenLabs()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Science,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Labs & Pre-Analysis",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun HapticToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled
        )
    }
}
