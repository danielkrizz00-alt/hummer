package com.example.myapplication.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.myapplication.haptics.HapticMotorMode

/**
 * Streamlined Material 3 hamburger menu.
 *
 * Gesture-driven actions (such as swiping up/down between Artwork & Lyrics and
 * tapping the lyrics expand button) are intentionally omitted in Artwork mode
 * to keep the menu crisp and uncluttered.
 */
@Composable
fun PlayerHamburgerMenu(
    showLyrics: Boolean,
    hasLyrics: Boolean,
    showVinylPlatter: Boolean,
    isLandscapeDeck: Boolean,
    effectiveHapticMode: HapticMotorMode,
    isCurrentTrackPreAnalyzed: Boolean,
    queueCount: Int,
    eqEnabled: Boolean,
    eqPresetName: String,
    crossfadeDurationSec: Int = 0,
    autoMixEnabled: Boolean = false,
    coupledCount: Int = 0,
    sleepTimerBadge: String?,
    onOpenLibrary: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCoupledSongs: () -> Unit = {},
    onToggleLyrics: () -> Unit,
    onToggleVinylPlatter: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit = {},
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenChangelog: () -> Unit,
    modifier: Modifier = Modifier,
    showTechnicalDetails: Boolean = false,
    onOpenAppTour: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        FilledTonalIconButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(14.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
        ) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "Open menu"
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = "Library",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                onClick = {
                    expanded = false
                    onOpenLibrary()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Up Next",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (queueCount > 0) {
                    { MenuBadge(text = "$queueCount", highlighted = true) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onOpenQueue()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Coupled Songs",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = null,
                        tint = if (coupledCount > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (coupledCount > 0) {
                    { MenuBadge(text = "$coupledCount", highlighted = true) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onOpenCoupledSongs()
                }
            )

            // Only show a Lyrics entry when in Vinyl Platter or Landscape Deck mode
            // (in Artwork mode, swiping up/down switches directly between Artwork & Lyrics).
            if (showVinylPlatter || isLandscapeDeck) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (showLyrics) {
                                if (isLandscapeDeck) "Cassette Deck" else "Vinyl Platter"
                            } else {
                                if (showTechnicalDetails) "FLAC Lyrics" else "Lyrics"
                            },
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (showLyrics) Icons.Rounded.Album else Icons.Rounded.Lyrics,
                            contentDescription = null,
                            tint = if (showLyrics || hasLyrics) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = if (hasLyrics && !showLyrics) {
                        { MenuBadge(text = if (showTechnicalDetails) "SYNC" else "Ready", highlighted = true) }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onToggleLyrics()
                    }
                )
            }

            if (!isLandscapeDeck) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (showVinylPlatter) "Album Artwork" else "Vinyl Platter",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (showVinylPlatter) Icons.Rounded.Image else Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onToggleVinylPlatter()
                    }
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Equalizer",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = null,
                        tint = if (eqEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (eqEnabled) {
                    { MenuBadge(text = eqPresetName.take(8).uppercase(), highlighted = true) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onOpenEqualizer()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (autoMixEnabled) "AutoMix & Fade" else "Crossfade",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Waves,
                        contentDescription = null,
                        tint = if (autoMixEnabled || crossfadeDurationSec > 0) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = when {
                    autoMixEnabled -> {
                        { MenuBadge(text = "AUTO", highlighted = true) }
                    }
                    crossfadeDurationSec > 0 -> {
                        { MenuBadge(text = "${crossfadeDurationSec}s", highlighted = true) }
                    }
                    else -> null
                },
                onClick = {
                    expanded = false
                    onOpenCrossfade()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = null,
                        tint = if (sleepTimerBadge != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (sleepTimerBadge != null) {
                    { MenuBadge(text = sleepTimerBadge, highlighted = true) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onOpenSleepTimer()
                }
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = if (showTechnicalDetails) "Haptic Engine" else "Haptics",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = if (effectiveHapticMode != HapticMotorMode.OFF) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    val modeText = if (showTechnicalDetails) {
                        when (effectiveHapticMode) {
                            HapticMotorMode.LRA_HD -> if (isCurrentTrackPreAnalyzed) "LRA·PRE" else "LRA"
                            HapticMotorMode.STANDARD_FALLBACK -> "ERM"
                            HapticMotorMode.OFF, HapticMotorMode.AUTO -> "OFF"
                        }
                    } else {
                        when (effectiveHapticMode) {
                            HapticMotorMode.LRA_HD -> "HD"
                            HapticMotorMode.STANDARD_FALLBACK -> "On"
                            HapticMotorMode.OFF, HapticMotorMode.AUTO -> "Off"
                        }
                    }
                    MenuBadge(
                        text = modeText,
                        highlighted = effectiveHapticMode != HapticMotorMode.OFF && effectiveHapticMode != HapticMotorMode.AUTO
                    )
                },
                onClick = {
                    expanded = false
                    onOpenHaptics()
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Labs",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = if (autoMixEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (autoMixEnabled) {
                    { MenuBadge(text = "MIX", highlighted = true) }
                } else {
                    null
                },
                onClick = {
                    expanded = false
                    onOpenLabs()
                }
            )

            // Compact footer row for What's New & App Tour
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MenuFooterChip(
                    icon = Icons.Rounded.NewReleases,
                    label = "What's New",
                    onClick = {
                        expanded = false
                        onOpenChangelog()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (onOpenAppTour != null) {
                    MenuFooterChip(
                        icon = Icons.Rounded.Explore,
                        label = "App Tour",
                        onClick = {
                            expanded = false
                            onOpenAppTour()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuFooterChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MenuBadge(
    text: String,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (highlighted) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
