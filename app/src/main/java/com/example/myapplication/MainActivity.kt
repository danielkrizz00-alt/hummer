package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.myapplication.ui.FirstRunSetupScreen
import com.example.myapplication.ui.PlayerScreen
import com.example.myapplication.ui.PlayerViewModel
import com.example.myapplication.ui.components.ChangelogDialog
import com.example.myapplication.ui.components.DeviceCompatibilityDialog
import com.example.myapplication.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                val backgroundColor = MaterialTheme.colorScheme.background
                SideEffect {
                    window.setBackgroundDrawable(ColorDrawable(backgroundColor.toArgb()))
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = backgroundColor
                ) {
                    val context = LocalContext.current
                    val lifecycleOwner = LocalLifecycleOwner.current
                    val viewModel: PlayerViewModel = viewModel()

                    DisposableEffect(lifecycleOwner, viewModel) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_RESUME -> viewModel.onAppForegrounded()
                                Lifecycle.Event.ON_PAUSE,
                                Lifecycle.Event.ON_STOP -> viewModel.savePlaybackSnapshot(commitImmediately = true)
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                        }
                    }

                    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                    val audioPulse by viewModel.audioPulse.collectAsStateWithLifecycle()
                    val toneMetrics by viewModel.toneMetrics.collectAsStateWithLifecycle()
                    val eqState by viewModel.eqState.collectAsStateWithLifecycle()
                    val transitionStatus by viewModel.transitionStatus.collectAsStateWithLifecycle()
                    val hapticSettings by viewModel.hapticSettings.collectAsStateWithLifecycle()

                    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_AUDIO
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val permissionLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) { results ->
                        val granted = results[audioPermission] == true ||
                            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                        viewModel.onPermissionStatusChanged(granted)
                    }

                    val folderPickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenDocumentTree()
                    ) { treeUri ->
                        if (treeUri != null) {
                            viewModel.onMusicFolderSelected(treeUri)
                        }
                    }

                    val filePickerLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.OpenMultipleDocuments()
                    ) { uris ->
                        if (uris.isNotEmpty()) {
                            viewModel.importPickedUris(uris)
                        }
                    }

                    // Sync current audio permission state on start & when setup completes
                    LaunchedEffect(uiState.hasCompletedSetup, uiState.musicFolderUri) {
                        val alreadyGranted = ContextCompat.checkSelfPermission(
                            context,
                            audioPermission
                        ) == PackageManager.PERMISSION_GRANTED
                        viewModel.onPermissionStatusChanged(alreadyGranted)

                        if (uiState.hasCompletedSetup) {
                            val permsToRequest = buildList {
                                if (uiState.musicFolderUri == null && !alreadyGranted) {
                                    add(audioPermission)
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val notifGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!notifGranted) {
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }
                            }
                            if (permsToRequest.isNotEmpty()) {
                                permissionLauncher.launch(permsToRequest.toTypedArray())
                            }
                        }
                    }

                    if (!uiState.hasCompletedSetup) {
                        FirstRunSetupScreen(
                            selectedFolderName = uiState.musicFolderName,
                            scanSubfolders = uiState.scanSubfolders,
                            onPickFolder = { folderPickerLauncher.launch(uiState.musicFolderUri) },
                            onToggleScanSubfolders = viewModel::setScanSubfolders,
                            onContinueWithFolder = viewModel::completeSetupWithFolder,
                            onUseEntireDevice = viewModel::completeSetupWithEntireDevice
                        )
                    } else {
                        PlayerScreen(
                            uiState = uiState,
                            audioPulse = audioPulse,
                            toneMetrics = toneMetrics,
                            eqState = eqState,
                            transitionStatus = transitionStatus,
                            hapticSettings = hapticSettings,
                            hapticCapabilities = viewModel.hapticCapabilities,
                            effectiveHapticMode = viewModel.hapticEngine.effectiveMode(hapticSettings),
                            onPlayPause = viewModel::togglePlayPause,
                            onPrevious = viewModel::skipPrevious,
                            onNext = viewModel::skipNext,
                            onToggleShuffle = viewModel::toggleShuffleMode,
                            onSeekTo = viewModel::seekTo,
                            onSpeedChanged = viewModel::setSpeed,
                            onQuartzLockSnapped = viewModel::onQuartzLockSnapped,
                            onToggleMotorInertia = viewModel::toggleMotorInertia,
                            onToggleLyrics = viewModel::toggleLyrics,
                            onSetLyricsFullScreen = viewModel::setLyricsFullScreen,
                            onToggleVinylPlatter = viewModel::setShowVinylPlatter,
                            onPlatterScrubStart = viewModel::onPlatterScrubStart,
                            onPlatterScrubDelta = viewModel::onPlatterScrubDelta,
                            onPlatterScrubEnd = viewModel::onPlatterScrubEnd,
                            onPlatterBrakeChanged = viewModel::onPlatterBrakeChanged,
                            onSelectTrack = { track, queue ->
                                viewModel.selectTrack(track, queue = queue, autoPlay = true)
                            },
                            onPlayNext = viewModel::playNextInQueue,
                            onAddToQueue = viewModel::addToQueueEnd,
                            onJumpToQueueIndex = viewModel::jumpToQueueIndex,
                            onRemoveFromQueueAt = viewModel::removeFromQueueAt,
                            onClearUpcomingQueue = viewModel::clearUpcomingQueue,
                            onShufflePlay = viewModel::shufflePlay,
                            onSearchQueryChanged = viewModel::setSearchQuery,
                            onSelectSortOption = viewModel::setSortOption,
                            onToggleSortDirection = viewModel::toggleSortDirection,
                            onChangeMusicFolder = { folderPickerLauncher.launch(uiState.musicFolderUri) },
                            onUseEntireDeviceLibrary = {
                                viewModel.useEntireDeviceLibrary()
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    audioPermission
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    permissionLauncher.launch(arrayOf(audioPermission))
                                }
                            },
                            onToggleScanSubfolders = viewModel::setScanSubfolders,
                            onOpenFilePicker = {
                                filePickerLauncher.launch(arrayOf("audio/flac", "audio/*"))
                            },
                            onRequestPermission = {
                                permissionLauncher.launch(arrayOf(audioPermission))
                            },
                            onRescanLibrary = { viewModel.scanLibrary(showProgress = true) },
                            onCreatePlaylist = viewModel::createPlaylist,
                            onRenamePlaylist = viewModel::renamePlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                            onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                            onToggleLikeTrack = viewModel::toggleLikeTrack,
                            onSetCoupledSong = { sourceId, nextId -> viewModel.setCoupledSong(sourceId, nextId) },
                            onRemoveCoupledSong = viewModel::removeCoupledSong,
                            onToggleEqEnabled = viewModel::setEqEnabled,
                            onSelectEqPreset = viewModel::selectEqPreset,
                            onEqBandLevelChanged = viewModel::setEqBandLevel,
                            onEqBassBoostChanged = viewModel::setEqBassBoost,
                            onResetEqFlat = viewModel::resetEqFlat,
                            onSetSleepTimerMinutes = viewModel::setSleepTimerMinutes,
                            onSetSleepTimerEndOfTrack = viewModel::setSleepTimerEndOfTrack,
                            onCancelSleepTimer = viewModel::cancelSleepTimer,
                            onSetCrossfadeDurationSec = viewModel::setCrossfadeDurationSec,
                            onToggleAutoMix = viewModel::setAutoMixEnabled,
                            onClearSnackbarMessage = viewModel::clearSnackbarMessage,
                            onSelectHapticMode = viewModel::setHapticMotorMode,
                            onToggleMediaHaptics = viewModel::setMediaHapticsEnabled,
                            onToggleToneAdaptiveHaptics = viewModel::setToneAdaptiveHapticsEnabled,
                            onTogglePlatterHaptics = viewModel::setPlatterHapticsEnabled,
                            onHapticIntensityChanged = viewModel::setHapticIntensity,
                            onHapticSensitivityChanged = viewModel::setHapticSensitivity,
                            onTestHapticPulse = viewModel::testHapticPulse,
                            onToggleBetterVisuals = viewModel::setBetterVisualsEnabled,
                            onToggleShowTechnicalDetails = viewModel::setShowTechnicalDetails,
                            onEnablePreAnalysis = viewModel::enablePreAnalysis,
                            onOptOutPreAnalysis = viewModel::optOutPreAnalysis,
                            onRunPreAnalysisNow = viewModel::runPreAnalysisForLibrary,
                            onCancelPreAnalysis = viewModel::cancelPreAnalysis,
                            onDeletePreAnalyzedData = viewModel::deletePreAnalyzedData,
                            onResetCompatibilityWarning = viewModel::resetCompatibilityWarning,
                            onOpenChangelog = viewModel::openChangelog
                        )
                    }

                    // Show version changelog once after every new version launch
                    val showChangelogNow = uiState.hasCompletedSetup && uiState.showChangelogDialog
                    if (showChangelogNow) {
                        ChangelogDialog(
                            release = viewModel.currentReleaseNotes,
                            onDismiss = viewModel::dismissChangelog
                        )
                    }

                    // First-launch hardware compatibility notice (can be hidden permanently)
                    val deviceReport = uiState.deviceReport
                    if (!showChangelogNow && uiState.showCompatibilityWarning && deviceReport != null && !deviceReport.meetsAllCriteria) {
                        DeviceCompatibilityDialog(
                            report = deviceReport,
                            onDismiss = { hidePermanently ->
                                viewModel.dismissCompatibilityWarning(hidePermanently)
                            }
                        )
                    }
                }
            }
        }
    }
}
