package com.example.myapplication

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.myapplication.ui.components.MinimalistVolumeOverlay
import com.example.myapplication.ui.components.VolumeHudState
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val audioManager: AudioManager by lazy {
        getSystemService(AUDIO_SERVICE) as AudioManager
    }
    private val volumeHudState = mutableStateOf(VolumeHudState())
    private var volumeNonceCounter = 0L
    private var lastNonZeroVolume = 5

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        volumeControlStream = AudioManager.STREAM_MUSIC
        syncVolumeState(triggerHud = false)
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
                    Box(modifier = Modifier.fillMaxSize()) {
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
                            audioPulseFlow = viewModel.audioPulse,
                            toneMetricsFlow = viewModel.toneMetrics,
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

                    // Minimalist in-app volume HUD overriding Android's system volume panel
                    MinimalistVolumeOverlay(
                        state = volumeHudState.value,
                        onSetVolumeFraction = ::setMediaVolumeFraction,
                        onToggleMute = ::toggleMediaMute
                    )
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                handleHardwareVolumeKey(keyCode)
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE -> true
            else -> super.onKeyUp(keyCode, event)
        }
    }

    private fun handleHardwareVolumeKey(keyCode: Int) {
        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    0
                )
            }
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                audioManager.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    0
                )
            }
            KeyEvent.KEYCODE_VOLUME_MUTE -> {
                toggleMediaMute()
                return
            }
        }
        syncVolumeState(triggerHud = true)
    }

    private fun setMediaVolumeFraction(fraction: Float) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
        if (target > 0 && audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        }
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        syncVolumeState(triggerHud = true)
    }

    private fun toggleMediaMute() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val currentlyMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0
        if (currentlyMuted) {
            if (audioManager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            if (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    lastNonZeroVolume.coerceIn(1, maxVol),
                    0
                )
            }
        } else {
            lastNonZeroVolume = current.coerceIn(1, maxVol)
            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        }
        syncVolumeState(triggerHud = true)
    }

    private fun syncVolumeState(triggerHud: Boolean) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val muted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || current == 0
        if (current > 0) {
            lastNonZeroVolume = current
        }
        val nextNonce = if (triggerHud) ++volumeNonceCounter else volumeHudState.value.triggerNonce
        volumeHudState.value = VolumeHudState(
            currentVolume = current,
            maxVolume = maxVol,
            isMuted = muted,
            triggerNonce = nextNonce
        )
    }
}
