package com.example.myapplication.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.SubdirectoryArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.AppTourContent
import com.example.myapplication.ui.components.HummerBrandLogo
import com.example.myapplication.ui.theme.MyApplicationTheme

@Composable
fun FirstRunSetupScreen(
    selectedFolderName: String?,
    scanSubfolders: Boolean,
    onPickFolder: () -> Unit,
    onToggleScanSubfolders: (Boolean) -> Unit,
    onContinueWithFolder: () -> Unit,
    onUseEntireDevice: () -> Unit
) {
    // Step 0 = Interactive App Tour, Step 1 = Music Library Folder Setup.
    // If a folder is already selected (e.g. returning from system picker), stay on folder setup.
    var showFolderSetup by rememberSaveable {
        mutableStateOf(!selectedFolderName.isNullOrBlank())
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        AnimatedContent(
            targetState = showFolderSetup,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally(tween(280)) { it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 4 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(280)) { -it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
                }
            },
            label = "firstRunOnboardingStep"
        ) { onFolderStep ->
            if (!onFolderStep) {
                AppTourContent(
                    finishButtonLabel = "Set Up My Music",
                    skipButtonLabel = "Skip",
                    onFinish = { showFolderSetup = true },
                    onSkip = { showFolderSetup = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                MusicFolderSetupStep(
                    selectedFolderName = selectedFolderName,
                    scanSubfolders = scanSubfolders,
                    onBackToTour = { showFolderSetup = false },
                    onPickFolder = onPickFolder,
                    onToggleScanSubfolders = onToggleScanSubfolders,
                    onContinueWithFolder = onContinueWithFolder,
                    onUseEntireDevice = onUseEntireDevice
                )
            }
        }
    }
}

@Composable
private fun MusicFolderSetupStep(
    selectedFolderName: String?,
    scanSubfolders: Boolean,
    onBackToTour: () -> Unit,
    onPickFolder: () -> Unit,
    onToggleScanSubfolders: (Boolean) -> Unit,
    onContinueWithFolder: () -> Unit,
    onUseEntireDevice: () -> Unit
) {
    val hasFolder = !selectedFolderName.isNullOrBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Subtle back-to-tour button at top-start
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBackToTour) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "App Tour")
            }
        }

        // Minimalist hero header + folder config
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            HummerBrandLogo(modifier = Modifier.size(76.dp))

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Add Your Music",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Choose the folder where your songs live. Hummer keeps your index cached and synced automatically.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(26.dp))

            // Folder & Subfolder Configuration Card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (hasFolder) Icons.Rounded.CheckCircle else Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (hasFolder) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Music Folder",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = selectedFolderName ?: "Not selected",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = onPickFolder,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(text = if (hasFolder) "Change" else "Choose")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SubdirectoryArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Scan subfolders",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Include nested artist and album directories",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Switch(
                            checked = scanSubfolders,
                            onCheckedChange = onToggleScanSubfolders
                        )
                    }
                }
            }
        }

        // Bottom primary and fallback actions
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = if (hasFolder) onContinueWithFolder else onPickFolder,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = if (hasFolder) "Start Listening" else "Choose Music Folder",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onUseEntireDevice,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Scan all device audio instead",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(name = "First Run Setup", showSystemUi = true)
@Composable
private fun FirstRunSetupPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        FirstRunSetupScreen(
            selectedFolderName = null,
            scanSubfolders = true,
            onPickFolder = {},
            onToggleScanSubfolders = {},
            onContinueWithFolder = {},
            onUseEntireDevice = {}
        )
    }
}
