package com.example.myapplication.ui

import android.content.Context
import android.content.res.Configuration
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.ArtistParser
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.LyricLine
import com.example.myapplication.data.TrackLyrics
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticHardwareCapabilities
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.haptics.HapticSettings
import com.example.myapplication.playback.EqPreset
import com.example.myapplication.playback.EqState
import com.example.myapplication.playback.TransitionStatus
import com.example.myapplication.ui.components.AppTourDialog
import com.example.myapplication.ui.components.CoupledSongsSheet
import com.example.myapplication.ui.components.CrossfadeSheet
import com.example.myapplication.ui.components.EqualizerSheet
import com.example.myapplication.ui.components.FlacLyricsView
import com.example.myapplication.ui.components.FullScreenLyricsOverlay
import com.example.myapplication.ui.components.HapticSettingsSheet
import com.example.myapplication.ui.components.LabsSheet
import com.example.myapplication.ui.components.PlayerHamburgerMenu
import com.example.myapplication.ui.components.QueueSheet
import com.example.myapplication.ui.components.SleepTimerSheet
import com.example.myapplication.ui.components.TrackArtworkCard
import com.example.myapplication.ui.components.VinylPlatter
import com.example.myapplication.ui.components.VinylSpeedDeck
import com.example.myapplication.ui.components.WalkmanLandscapePlayer
import com.example.myapplication.ui.components.WavyPlaybackBar
import com.example.myapplication.ui.components.formatSleepCountdown
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    audioPulse: Float,
    toneMetrics: AudioToneMetrics,
    eqState: EqState = EqState(),
    transitionStatus: TransitionStatus = TransitionStatus(),
    hapticSettings: HapticSettings,
    hapticCapabilities: HapticHardwareCapabilities,
    effectiveHapticMode: HapticMotorMode,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onQuartzLockSnapped: () -> Unit,
    onToggleMotorInertia: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSetLyricsFullScreen: (Boolean) -> Unit = {},
    onToggleVinylPlatter: (Boolean) -> Unit = {},
    onPlatterScrubStart: () -> Unit,
    onPlatterScrubDelta: (Float) -> Unit,
    onPlatterScrubEnd: () -> Unit,
    onPlatterBrakeChanged: (Boolean) -> Unit,
    onSelectTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayNext: (AudioTrack) -> Unit = {},
    onAddToQueue: (AudioTrack) -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit = {},
    onRemoveFromQueueAt: (Int) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectSortOption: (TrackSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onChangeMusicFolder: () -> Unit,
    onUseEntireDeviceLibrary: () -> Unit,
    onToggleScanSubfolders: (Boolean) -> Unit,
    onOpenFilePicker: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescanLibrary: () -> Unit,
    onCreatePlaylist: (name: String, initialTrackId: String?) -> Unit,
    onRenamePlaylist: (playlistId: String, newName: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit,
    onToggleLikeTrack: (trackId: String) -> Unit = {},
    onSetCoupledSong: (sourceTrackId: String, nextTrackId: String) -> Unit = { _, _ -> },
    onRemoveCoupledSong: (sourceTrackId: String) -> Unit = {},
    onToggleEqEnabled: (Boolean) -> Unit = {},
    onSelectEqPreset: (EqPreset) -> Unit = {},
    onEqBandLevelChanged: (Int, Int) -> Unit = { _, _ -> },
    onEqBassBoostChanged: (Int) -> Unit = {},
    onResetEqFlat: () -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSetCrossfadeDurationSec: (Int) -> Unit = {},
    onToggleAutoMix: (Boolean) -> Unit = {},
    onClearSnackbarMessage: () -> Unit = {},
    onSelectHapticMode: (HapticMotorMode) -> Unit,
    onToggleMediaHaptics: (Boolean) -> Unit,
    onToggleToneAdaptiveHaptics: (Boolean) -> Unit,
    onTogglePlatterHaptics: (Boolean) -> Unit,
    onHapticIntensityChanged: (Float) -> Unit,
    onHapticSensitivityChanged: (Float) -> Unit,
    onTestHapticPulse: () -> Unit,
    onToggleBetterVisuals: (Boolean) -> Unit,
    onToggleShowTechnicalDetails: (Boolean) -> Unit = {},
    onEnablePreAnalysis: () -> Unit,
    onOptOutPreAnalysis: () -> Unit,
    onRunPreAnalysisNow: () -> Unit,
    onCancelPreAnalysis: () -> Unit,
    onDeletePreAnalyzedData: () -> Unit,
    onResetCompatibilityWarning: () -> Unit,
    onOpenChangelog: () -> Unit = {}
) {
    var showLibraryScreen by rememberSaveable { mutableStateOf(false) }
    var libraryDestination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.Root) }
    var stageSwipeDirection by remember { mutableIntStateOf(1) } // +1 swiped up, -1 swiped down
    var showHapticSheet by remember { mutableStateOf(false) }
    var showLabsSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showCrossfadeSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showCoupledSongsSheet by remember { mutableStateOf(false) }
    var coupledSheetSourceTrackId by remember { mutableStateOf<String?>(null) }
    var showAppTourDialog by remember { mutableStateOf(false) }

    val openCoupledSheetFor: (AudioTrack?) -> Unit = { sourceTrack ->
        coupledSheetSourceTrackId = sourceTrack?.id
        showCoupledSongsSheet = true
    }

    val tracksById = remember(uiState.tracks, uiState.queueTracks, uiState.currentTrack) {
        buildMap {
            uiState.tracks.forEach { put(it.id, it) }
            uiState.queueTracks.forEach { putIfAbsent(it.id, it) }
            uiState.currentTrack?.let { putIfAbsent(it.id, it) }
        }
    }
    val likedSet = remember(uiState.likedTrackIds) { uiState.likedTrackIds.toSet() }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearSnackbarMessage()
    }

    val openArtistInLibrary: (String) -> Unit = { artistName ->
        libraryDestination = LibraryDestination.Artist(artistName)
        showLibraryScreen = true
    }
    val openAlbumInLibrary: (String) -> Unit = { albumName ->
        libraryDestination = LibraryDestination.Album(albumName)
        showLibraryScreen = true
    }

    val sleepTimerBadge = when {
        uiState.sleepTimerEndOfTrack -> "END"
        uiState.sleepTimerRemainingMs != null -> formatSleepCountdown(uiState.sleepTimerRemainingMs)
        else -> null
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Use the 3-zone Hummer PC UI on tablets and large unfolded screens, while keeping
        // the Walkman Cassette Deck for phones rotated into landscape (maxHeight < 500.dp).
        val isTabletLayout = maxWidth >= 780.dp && maxHeight >= 500.dp

        if (isTabletLayout) {
            TabletPlayerScreen(
                uiState = uiState,
                audioPulse = audioPulse,
                toneMetrics = toneMetrics,
                eqState = eqState,
                transitionStatus = transitionStatus,
                effectiveHapticMode = effectiveHapticMode,
                sleepTimerBadge = sleepTimerBadge,
                snackbarHostState = snackbarHostState,
                onPlayPause = onPlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onToggleShuffle = onToggleShuffle,
                onSeekTo = onSeekTo,
                onSpeedChanged = onSpeedChanged,
                onQuartzLockSnapped = onQuartzLockSnapped,
                onToggleMotorInertia = onToggleMotorInertia,
                onSetLyricsFullScreen = onSetLyricsFullScreen,
                onToggleVinylPlatter = onToggleVinylPlatter,
                onPlatterScrubStart = onPlatterScrubStart,
                onPlatterScrubDelta = onPlatterScrubDelta,
                onPlatterScrubEnd = onPlatterScrubEnd,
                onPlatterBrakeChanged = onPlatterBrakeChanged,
                onSelectTrack = onSelectTrack,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onShufflePlay = onShufflePlay,
                onSearchQueryChanged = onSearchQueryChanged,
                onSelectSortOption = onSelectSortOption,
                onToggleSortDirection = onToggleSortDirection,
                onChangeMusicFolder = onChangeMusicFolder,
                onUseEntireDeviceLibrary = onUseEntireDeviceLibrary,
                onToggleScanSubfolders = onToggleScanSubfolders,
                onOpenFilePicker = onOpenFilePicker,
                onRequestPermission = onRequestPermission,
                onRescanLibrary = onRescanLibrary,
                onCreatePlaylist = onCreatePlaylist,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onAddTrackToPlaylist = onAddTrackToPlaylist,
                onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                onToggleLikeTrack = onToggleLikeTrack,
                onOpenCoupledSongs = openCoupledSheetFor,
                onOpenQueue = { showQueueSheet = true },
                onOpenEqualizer = { showEqualizerSheet = true },
                onOpenCrossfade = { showCrossfadeSheet = true },
                onOpenSleepTimer = { showSleepTimerSheet = true },
                onOpenHaptics = { showHapticSheet = true },
                onOpenLabs = { showLabsSheet = true },
                onOpenChangelog = onOpenChangelog,
                onOpenAppTour = { showAppTourDialog = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AnimatedContent(
            targetState = showLibraryScreen,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetX = { it / 3 }
                    ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(200),
                        targetOffsetX = { -it / 5 }
                    ) + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetX = { -it / 4 }
                    ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(200),
                        targetOffsetX = { it / 3 }
                    ) + fadeOut(tween(180)))
                }
            },
            label = "playerLibraryNavigation"
        ) { libraryOpen ->
            if (libraryOpen) {
                LibraryScreen(
                    tracks = uiState.tracks,
                    playlists = uiState.playlists,
                    likedTrackIds = uiState.likedTrackIds,
                    coupledSongs = uiState.coupledSongs,
                    currentTrack = uiState.currentTrack,
                    isPlaying = uiState.isPlaying,
                    musicFolderName = uiState.musicFolderName,
                    scanSubfolders = uiState.scanSubfolders,
                    sortOption = uiState.sortOption,
                    sortAscending = uiState.sortAscending,
                    searchQuery = uiState.searchQuery,
                    hasAudioPermission = uiState.hasAudioPermission,
                    isScanning = uiState.isScanning,
                    initialDestination = libraryDestination,
                    onConsumedInitialDestination = { libraryDestination = LibraryDestination.Root },
                    onBack = { showLibraryScreen = false },
                    onPlayPause = onPlayPause,
                    onSelectTrack = onSelectTrack,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onOpenQueue = { showQueueSheet = true },
                    onShufflePlay = onShufflePlay,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onSelectSortOption = onSelectSortOption,
                    onToggleSortDirection = onToggleSortDirection,
                    onChangeMusicFolder = onChangeMusicFolder,
                    onUseEntireDeviceLibrary = onUseEntireDeviceLibrary,
                    onToggleScanSubfolders = onToggleScanSubfolders,
                    onRequestPermission = onRequestPermission,
                    onOpenFilePicker = onOpenFilePicker,
                    onRescan = onRescanLibrary,
                    onCreatePlaylist = onCreatePlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onAddTrackToPlaylist = onAddTrackToPlaylist,
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                    onToggleLikeTrack = onToggleLikeTrack,
                    onOpenCoupledSongs = openCoupledSheetFor
                )
            } else if (isLandscape) {
                WalkmanLandscapePlayer(
                    uiState = uiState,
                    audioPulse = audioPulse,
                    toneMetrics = toneMetrics,
                    eqState = eqState,
                    effectiveHapticMode = effectiveHapticMode,
                    sleepTimerBadge = sleepTimerBadge,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onSeekTo = onSeekTo,
                    onSpeedChanged = onSpeedChanged,
                    onQuartzLockSnapped = onQuartzLockSnapped,
                    onToggleLyrics = onToggleLyrics,
                    onOpenFullScreenLyrics = { onSetLyricsFullScreen(true) },
                    onToggleVinylPlatter = { onToggleVinylPlatter(!uiState.showVinylPlatter) },
                    onOpenLibrary = {
                        libraryDestination = LibraryDestination.Root
                        showLibraryScreen = true
                    },
                    onOpenArtist = openArtistInLibrary,
                    onOpenAlbum = openAlbumInLibrary,
                    onOpenQueue = { showQueueSheet = true },
                    onOpenCoupledSongs = { openCoupledSheetFor(uiState.currentTrack) },
                    onOpenEqualizer = { showEqualizerSheet = true },
                    onOpenCrossfade = { showCrossfadeSheet = true },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenHaptics = { showHapticSheet = true },
                    onOpenLabs = { showLabsSheet = true },
                    onOpenChangelog = onOpenChangelog,
                    onOpenAppTour = { showAppTourDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    val portraitScrollState = rememberScrollState()
                    val scrollScope = rememberCoroutineScope()
                    val audioOutput = rememberAudioOutputDevice()
                    val activeTrack = uiState.currentTrack
                    val coupledNextTrack = activeTrack?.let { t ->
                        uiState.coupledSongs[t.id]?.let { nextId -> tracksById[nextId] }
                    }
                    val activeLyricIndex = remember(uiState.lyrics, uiState.positionMs) {
                        resolveActiveLyricIndex(uiState.lyrics, uiState.positionMs)
                    }
                    val activeLyricText = remember(uiState.lyrics, activeLyricIndex) {
                        val lines = uiState.lyrics?.lines ?: return@remember null
                        if (lines.isEmpty()) null
                        else lines.getOrNull(activeLyricIndex.coerceAtLeast(0))?.text?.takeIf { it.isNotBlank() }
                    }

                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Reserve ~68dp at the bottom so the Lyrics card peeks up cleanly on the initial screen
                        val heroHeight = (maxHeight - 68.dp).coerceAtLeast(560.dp)

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(portraitScrollState)
                                .padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Above-the-fold Hero Player Section
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(heroHeight)
                                    .padding(top = 6.dp, bottom = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Clean top bar: left down chevron (Library), active status pills, right menu — no "Playing from" label
                                TopActionBar(
                                    showLyrics = uiState.showLyrics,
                                    hasLyrics = uiState.lyrics != null && uiState.lyrics.lines.isNotEmpty(),
                                    showVinylPlatter = uiState.showVinylPlatter,
                                    effectiveHapticMode = effectiveHapticMode,
                                    isCurrentTrackPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
                                    showTechnicalDetails = uiState.showTechnicalDetails,
                                    queueCount = uiState.queueTracks.size,
                                    coupledCount = uiState.coupledSongs.size,
                                    eqState = eqState,
                                    crossfadeDurationSec = uiState.crossfadeDurationSec,
                                    autoMixEnabled = uiState.autoMixEnabled,
                                    transitionStatus = transitionStatus,
                                    sleepTimerBadge = sleepTimerBadge,
                                    onOpenLibrary = {
                                        libraryDestination = LibraryDestination.Root
                                        showLibraryScreen = true
                                    },
                                    onOpenQueue = { showQueueSheet = true },
                                    onOpenCoupledSongs = { openCoupledSheetFor(activeTrack) },
                                    onToggleLyrics = onToggleLyrics,
                                    onToggleVinylPlatter = { onToggleVinylPlatter(!uiState.showVinylPlatter) },
                                    onOpenEqualizer = { showEqualizerSheet = true },
                                    onOpenCrossfade = { showCrossfadeSheet = true },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onOpenHaptics = { showHapticSheet = true },
                                    onOpenLabs = { showLabsSheet = true },
                                    onOpenChangelog = onOpenChangelog,
                                    onOpenAppTour = { showAppTourDialog = true }
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                // Prominent central Artwork / Vinyl / Lyrics stage (bounded square so it never clips)
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val squareStageSize = minOf(maxWidth * 0.94f, maxHeight * 0.96f, 340.dp)
                                    AnimatedContent(
                                        targetState = uiState.showLyrics to uiState.showVinylPlatter,
                                        transitionSpec = {
                                            val lyricsChanged = initialState.first != targetState.first
                                            if (lyricsChanged) {
                                                val dir = if (stageSwipeDirection >= 0) 1 else -1
                                                (slideInVertically(tween(260)) { h -> dir * (h / 5) } + fadeIn(tween(220))) togetherWith
                                                    (slideOutVertically(tween(210)) { h -> -dir * (h / 5) } + fadeOut(tween(170)))
                                            } else {
                                                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                                            }
                                        },
                                        label = "stageCrossfade"
                                    ) { (lyricsVisible, vinylEnabled) ->
                                        if (lyricsVisible) {
                                            FlacLyricsView(
                                                lyrics = uiState.lyrics,
                                                positionMs = uiState.positionMs,
                                                isFlacTrack = activeTrack?.isFlac == true,
                                                onSeekToLine = onSeekTo,
                                                showTechnicalDetails = uiState.showTechnicalDetails,
                                                onToggleFullScreen = { onSetLyricsFullScreen(true) },
                                                onSwipeNext = onNext,
                                                onSwipePrevious = onPrevious,
                                                onSwipeToggleArtwork = { dir ->
                                                    stageSwipeDirection = dir
                                                    onToggleLyrics()
                                                },
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else if (vinylEnabled) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                VinylPlatter(
                                                    trackKey = activeTrack?.id,
                                                    trackChangeDirection = uiState.trackChangeDirection,
                                                    betterVisualsEnabled = uiState.betterVisualsEnabled,
                                                    isPlaying = uiState.isPlaying,
                                                    speed = uiState.speed,
                                                    audioPulse = audioPulse,
                                                    artwork = uiState.artwork,
                                                    hasTrack = activeTrack != null,
                                                    onScrubStart = onPlatterScrubStart,
                                                    onScrubDeltaDegrees = onPlatterScrubDelta,
                                                    onScrubEnd = onPlatterScrubEnd,
                                                    onBrakeChanged = onPlatterBrakeChanged,
                                                    modifier = Modifier.size(squareStageSize)
                                                )
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                TrackArtworkCard(
                                                    trackId = activeTrack?.id,
                                                    trackChangeDirection = uiState.trackChangeDirection,
                                                    betterVisualsEnabled = uiState.betterVisualsEnabled,
                                                    artwork = uiState.artwork,
                                                    title = activeTrack?.title ?: "No Track Selected",
                                                    isPlaying = uiState.isPlaying,
                                                    audioPulse = audioPulse,
                                                    onSwipeNext = onNext,
                                                    onSwipePrevious = onPrevious,
                                                    onSwipeToggleLyrics = { dir ->
                                                        stageSwipeDirection = dir
                                                        onToggleLyrics()
                                                    },
                                                    modifier = Modifier.size(squareStageSize)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Live synced single-line lyric teaser directly under artwork
                                if (!uiState.showLyrics && activeLyricText != null) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    AnimatedContent(
                                        targetState = activeLyricText,
                                        transitionSpec = {
                                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 3 }) togetherWith
                                                (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 3 })
                                        },
                                        label = "inlineLyricPreview",
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSetLyricsFullScreen(true) }
                                            .padding(vertical = 4.dp)
                                    ) { lyricLine ->
                                        Text(
                                            text = lyricLine,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // Expressive contextual pills above title (Vinyl switch + Coupled Song)
                                if (activeTrack != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (uiState.showVinylPlatter) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onToggleVinylPlatter(!uiState.showVinylPlatter) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (uiState.showVinylPlatter) {
                                                        Icons.Rounded.Album
                                                    } else {
                                                        Icons.Rounded.GraphicEq
                                                    },
                                                    contentDescription = null,
                                                    tint = if (uiState.showVinylPlatter) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (uiState.showVinylPlatter) "Switch to artwork" else "Switch to vinyl",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = if (uiState.showVinylPlatter) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    }
                                                )
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (coupledNextTrack != null) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { openCoupledSheetFor(activeTrack) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Link,
                                                    contentDescription = "Coupled song",
                                                    tint = if (coupledNextTrack != null) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = coupledNextTrack?.let { "Next: ${it.title}" } ?: "Couple next",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = if (coupledNextTrack != null) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                }

                                // Title, Quality + clickable Artist/Album row, and single expressive Like button (no X button)
                                TrackMetadataBlock(
                                    track = activeTrack,
                                    isLiked = activeTrack != null && activeTrack.id in likedSet,
                                    showTechnicalDetails = uiState.showTechnicalDetails,
                                    showVinylPlatter = uiState.showVinylPlatter,
                                    onToggleLike = {
                                        activeTrack?.let { onToggleLikeTrack(it.id) }
                                    },
                                    onOpenLibrary = {
                                        libraryDestination = LibraryDestination.Root
                                        showLibraryScreen = true
                                    },
                                    onOpenFilePicker = onOpenFilePicker,
                                    onArtistClick = openArtistInLibrary,
                                    onAlbumClick = openAlbumInLibrary
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Expressive Material You wavy playback scrubber
                                WavyPlaybackBar(
                                    positionMs = uiState.positionMs,
                                    durationMs = uiState.durationMs,
                                    isPlaying = uiState.isPlaying,
                                    speed = uiState.speed,
                                    audioPulse = audioPulse,
                                    enabled = activeTrack != null && uiState.durationMs > 0L,
                                    onSeekTo = onSeekTo
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                // Centered 5-button Material 3 Expressive transport row
                                TransportControls(
                                    isPlaying = uiState.isPlaying,
                                    shuffleEnabled = uiState.shuffleEnabled,
                                    speedModified = abs(uiState.speed - 1.0f) >= 0.005f,
                                    enabled = activeTrack != null,
                                    onToggleShuffle = onToggleShuffle,
                                    onPrevious = onPrevious,
                                    onPlayPause = onPlayPause,
                                    onNext = onNext,
                                    onJumpToSpeedDeck = {
                                        scrollScope.launch {
                                            portraitScrollState.animateScrollTo(portraitScrollState.maxValue)
                                        }
                                    }
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // Bottom utility bar: Connected Audio Output (left) + Library & Queue (right)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { showEqualizerSheet = true }
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = audioOutput.icon,
                                            contentDescription = "Audio output",
                                            tint = if (audioOutput.isExternal) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = audioOutput.label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = if (audioOutput.isExternal) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        IconButton(
                                            onClick = {
                                                libraryDestination = LibraryDestination.Root
                                                showLibraryScreen = true
                                            },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LibraryMusic,
                                                contentDescription = "Library",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(21.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { showQueueSheet = true },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                                contentDescription = "Up Next Queue",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            // Peeking Material 3 Expressive Lyrics Card (scrolls smoothly to reveal lyrics & Speed Deck)
                            ExpressiveLyricsPeekCard(
                                lyrics = uiState.lyrics,
                                activeIndex = activeLyricIndex,
                                onExpandFullScreen = { onSetLyricsFullScreen(true) },
                                onSeekToLine = onSeekTo
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Vinyl Turntable Speed & Pitch Control Deck right below Lyrics card
                            VinylSpeedDeck(
                                speed = uiState.speed,
                                motorInertiaEnabled = uiState.motorInertiaEnabled,
                                showTechnicalDetails = uiState.showTechnicalDetails,
                                onSpeedChanged = onSpeedChanged,
                                onQuartzLockSnapped = onQuartzLockSnapped,
                                onToggleMotorInertia = onToggleMotorInertia
                            )

                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
        }

        // Full-Screen Immersive Lyrics Overlay
        AnimatedVisibility(
            visible = uiState.isLyricsFullScreen && (isTabletLayout || !showLibraryScreen),
            enter = slideInVertically(tween(260)) { it / 6 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(180))
        ) {
            FullScreenLyricsOverlay(
                track = uiState.currentTrack,
                lyrics = uiState.lyrics,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                isPlaying = uiState.isPlaying,
                speed = uiState.speed,
                audioPulse = audioPulse,
                showTechnicalDetails = uiState.showTechnicalDetails,
                onSeekTo = onSeekTo,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onExitFullScreen = { onSetLyricsFullScreen(false) }
            )
        }
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            eqState = eqState,
            onToggleEnabled = onToggleEqEnabled,
            onSelectPreset = onSelectEqPreset,
            onBandLevelChanged = onEqBandLevelChanged,
            onBassBoostChanged = onEqBassBoostChanged,
            onResetFlat = onResetEqFlat,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingMs = uiState.sleepTimerRemainingMs,
            stopAtEndOfTrack = uiState.sleepTimerEndOfTrack,
            onSetDurationMinutes = onSetSleepTimerMinutes,
            onSetEndOfTrack = onSetSleepTimerEndOfTrack,
            onCancelTimer = onCancelSleepTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queueTracks = uiState.queueTracks,
            currentIndex = uiState.currentQueueIndex,
            coupledSongs = uiState.coupledSongs,
            onJumpToIndex = onJumpToQueueIndex,
            onRemoveAtIndex = onRemoveFromQueueAt,
            onClearUpcoming = onClearUpcomingQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showCoupledSongsSheet) {
        CoupledSongsSheet(
            tracks = uiState.tracks,
            coupledSongs = uiState.coupledSongs,
            initialSourceTrack = coupledSheetSourceTrackId?.let { tracksById[it] } ?: uiState.currentTrack,
            onSetCoupledSong = onSetCoupledSong,
            onRemoveCoupledSong = onRemoveCoupledSong,
            onDismiss = { showCoupledSongsSheet = false }
        )
    }

    if (showHapticSheet) {
        HapticSettingsSheet(
            settings = hapticSettings,
            capabilities = hapticCapabilities,
            effectiveMode = effectiveHapticMode,
            isCurrentTrackPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
            showTechnicalDetails = uiState.showTechnicalDetails,
            onSelectMotorMode = onSelectHapticMode,
            onToggleMediaHaptics = onToggleMediaHaptics,
            onToggleToneAdaptiveHaptics = onToggleToneAdaptiveHaptics,
            onTogglePlatterHaptics = onTogglePlatterHaptics,
            onIntensityChanged = onHapticIntensityChanged,
            onSensitivityChanged = onHapticSensitivityChanged,
            onTestPulse = onTestHapticPulse,
            onOpenLabs = { showLabsSheet = true },
            onDismiss = { showHapticSheet = false }
        )
    }

    if (showCrossfadeSheet) {
        CrossfadeSheet(
            crossfadeDurationSec = uiState.crossfadeDurationSec,
            autoMixEnabled = uiState.autoMixEnabled,
            transitionStatus = transitionStatus,
            onCrossfadeDurationChanged = onSetCrossfadeDurationSec,
            onToggleAutoMix = onToggleAutoMix,
            onDismiss = { showCrossfadeSheet = false }
        )
    }

    if (showLabsSheet) {
        LabsSheet(
            crossfadeDurationSec = uiState.crossfadeDurationSec,
            autoMixEnabled = uiState.autoMixEnabled,
            betterVisualsEnabled = uiState.betterVisualsEnabled,
            showTechnicalDetails = uiState.showTechnicalDetails,
            preAnalyzeHapticsEnabled = uiState.preAnalyzeHapticsEnabled,
            preAnalysisStatus = uiState.preAnalysisStatus,
            deviceReport = uiState.deviceReport,
            hideCompatibilityWarningPermanently = uiState.hideCompatibilityWarningPermanently,
            onCrossfadeDurationChanged = onSetCrossfadeDurationSec,
            onToggleAutoMix = onToggleAutoMix,
            onToggleBetterVisuals = onToggleBetterVisuals,
            onToggleShowTechnicalDetails = onToggleShowTechnicalDetails,
            onEnablePreAnalysis = onEnablePreAnalysis,
            onOptOutPreAnalysis = onOptOutPreAnalysis,
            onRunPreAnalysisNow = onRunPreAnalysisNow,
            onCancelPreAnalysis = onCancelPreAnalysis,
            onDeletePreAnalyzedData = onDeletePreAnalyzedData,
            onResetCompatibilityWarning = onResetCompatibilityWarning,
            onDismiss = { showLabsSheet = false }
        )
    }

    if (showAppTourDialog) {
        AppTourDialog(
            onDismiss = { showAppTourDialog = false }
        )
    }
}

@Composable
private fun TopActionBar(
    showLyrics: Boolean,
    hasLyrics: Boolean,
    showVinylPlatter: Boolean,
    effectiveHapticMode: HapticMotorMode,
    isCurrentTrackPreAnalyzed: Boolean,
    showTechnicalDetails: Boolean,
    queueCount: Int,
    coupledCount: Int,
    eqState: EqState,
    crossfadeDurationSec: Int,
    autoMixEnabled: Boolean,
    transitionStatus: TransitionStatus,
    sleepTimerBadge: String?,
    onOpenLibrary: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCoupledSongs: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleVinylPlatter: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAppTour: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(
            onClick = onOpenLibrary,
            modifier = Modifier.size(40.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Open Library",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            if (transitionStatus.isMixing) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenCrossfade)
                ) {
                    Text(
                        text = transitionStatus.label ?: "Mixing",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (sleepTimerBadge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSleepTimer)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer active",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = sleepTimerBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        PlayerHamburgerMenu(
            showLyrics = showLyrics,
            hasLyrics = hasLyrics,
            showVinylPlatter = showVinylPlatter,
            isLandscapeDeck = false,
            effectiveHapticMode = effectiveHapticMode,
            isCurrentTrackPreAnalyzed = isCurrentTrackPreAnalyzed,
            showTechnicalDetails = showTechnicalDetails,
            queueCount = queueCount,
            coupledCount = coupledCount,
            eqEnabled = eqState.enabled,
            eqPresetName = eqState.presetName,
            crossfadeDurationSec = crossfadeDurationSec,
            autoMixEnabled = autoMixEnabled,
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

@Composable
private fun TrackMetadataBlock(
    track: AudioTrack?,
    isLiked: Boolean,
    showTechnicalDetails: Boolean,
    showVinylPlatter: Boolean,
    onToggleLike: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit
) {
    if (track == null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (showVinylPlatter) "No record on platter" else "No song selected",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onOpenFilePicker,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showTechnicalDetails) "Open FLAC" else "Open File")
                }
                TextButton(
                    onClick = onOpenLibrary,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browse Library")
                }
            }
        }
        return
    }

    val likeCorner by animateDpAsState(
        targetValue = if (isLiked) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "likeButtonMorph"
    )

    AnimatedContent(
        targetState = track,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "trackMetaCrossfade",
        modifier = Modifier.fillMaxWidth()
    ) { activeTrack ->
        val parsedArtists = remember(activeTrack.artist) { ArtistParser.extract(activeTrack.artist) }
        val isLosslessHighlight = activeTrack.isFlac || activeTrack.qualityTier.isLosslessTier

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = activeTrack.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Compact quality pill + clickable Artist(s) & Album subtitle row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isLosslessHighlight) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = activeTrack.displayQualityBadge(showTechnicalDetails),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isLosslessHighlight) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    parsedArtists.allArtists.forEachIndexed { idx, artistName ->
                        if (idx > 0) {
                            Text(
                                text = ",",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = artistName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onArtistClick(artistName) }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        )
                    }

                    if (activeTrack.album.isNotBlank()) {
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                        Text(
                            text = activeTrack.album,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onAlbumClick(activeTrack.album) }
                                .padding(horizontal = 2.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Single Material 3 Expressive circular/squircle Like toggle on the right (no X button)
            FilledTonalIconToggleButton(
                checked = isLiked,
                onCheckedChange = { onToggleLike() },
                shape = RoundedCornerShape(likeCorner),
                colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Remove from Liked Songs" else "Like song",
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun TransportControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    speedModified: Boolean,
    enabled: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onJumpToSpeedDeck: () -> Unit
) {
    val playCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else 36.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playButtonMorph"
    )
    val playWidth by animateDpAsState(
        targetValue = if (isPlaying) 78.dp else 68.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playButtonWidth"
    )
    val shuffleCorner by animateDpAsState(
        targetValue = if (shuffleEnabled) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shuffleCorner"
    )
    val speedCorner by animateDpAsState(
        targetValue = if (speedModified) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "speedCorner"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        FilledTonalIconToggleButton(
            checked = shuffleEnabled,
            onCheckedChange = { onToggleShuffle() },
            shape = RoundedCornerShape(shuffleCorner),
            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(
            onClick = onPrevious,
            enabled = enabled,
            modifier = Modifier.size(50.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                modifier = Modifier.size(34.dp)
            )
        }

        FilledIconButton(
            onClick = onPlayPause,
            enabled = enabled,
            shape = RoundedCornerShape(playCornerRadius),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .width(playWidth)
                .height(68.dp)
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                },
                label = "playPauseIcon"
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        IconButton(
            onClick = onNext,
            enabled = enabled,
            modifier = Modifier.size(50.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                modifier = Modifier.size(34.dp)
            )
        }

        FilledTonalIconToggleButton(
            checked = speedModified,
            onCheckedChange = { onJumpToSpeedDeck() },
            shape = RoundedCornerShape(speedCorner),
            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ),
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Speed,
                contentDescription = "Speed & Pitch Deck",
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ExpressiveLyricsPeekCard(
    lyrics: TrackLyrics?,
    activeIndex: Int,
    onExpandFullScreen: () -> Unit,
    onSeekToLine: (Long) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .clickable(onClick = onExpandFullScreen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Lyrics",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f),
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onExpandFullScreen)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand lyrics",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }

            val lines = lyrics?.lines.orEmpty()
            Spacer(modifier = Modifier.height(10.dp))
            if (lines.isEmpty()) {
                Text(
                    text = "No embedded or .lrc lyrics found for this track.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                )
            } else {
                val safeActive = activeIndex.coerceIn(0, lines.lastIndex)
                val startIdx = (safeActive - 1).coerceAtLeast(0)
                val endIdx = (startIdx + 5).coerceAtMost(lines.lastIndex)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (idx in startIdx..endIdx) {
                        val line = lines[idx]
                        val isCurrent = idx == safeActive && lyrics?.isSynced == true
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.58f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val ts = line.timestampMs
                                    if (ts != null) onSeekToLine(ts) else onExpandFullScreen()
                                }
                                .padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class AudioOutputDisplay(
    val label: String,
    val icon: ImageVector,
    val isExternal: Boolean
)

@Composable
private fun rememberAudioOutputDevice(): AudioOutputDisplay {
    val isInspection = LocalInspectionMode.current
    if (isInspection) {
        return AudioOutputDisplay(
            label = "Headphones",
            icon = Icons.Rounded.Headphones,
            isExternal = true
        )
    }

    val context = LocalContext.current
    var output by remember { mutableStateOf(resolveAudioOutputDevice(context)) }

    DisposableEffect(context) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (audioManager == null) {
            onDispose {}
        } else {
            val callback = object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                    output = resolveAudioOutputDevice(context)
                }

                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                    output = resolveAudioOutputDevice(context)
                }
            }
            audioManager.registerAudioDeviceCallback(callback, null)
            output = resolveAudioOutputDevice(context)
            onDispose {
                audioManager.unregisterAudioDeviceCallback(callback)
            }
        }
    }

    return output
}

private fun resolveAudioOutputDevice(context: Context): AudioOutputDisplay {
    val fallback = AudioOutputDisplay(
        label = "Phone Speaker",
        icon = Icons.Rounded.Speaker,
        isExternal = false
    )
    return try {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return fallback
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val btDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        if (btDevice != null) {
            val name = btDevice.productName?.toString()?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true) }
                ?: "Bluetooth Audio"
            return AudioOutputDisplay(
                label = name,
                icon = Icons.Rounded.BluetoothAudio,
                isExternal = true
            )
        }

        val wiredDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        }
        if (wiredDevice != null) {
            val name = wiredDevice.productName?.toString()?.trim()
                ?.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, ignoreCase = true) }
                ?: "Headphones"
            return AudioOutputDisplay(
                label = name,
                icon = Icons.Rounded.Headphones,
                isExternal = true
            )
        }

        fallback
    } catch (_: Throwable) {
        fallback
    }
}

private fun resolveActiveLyricIndex(lyrics: TrackLyrics?, positionMs: Long): Int {
    if (lyrics == null || lyrics.lines.isEmpty()) return -1
    if (!lyrics.isSynced) return 0
    var active = -1
    for (i in lyrics.lines.indices) {
        val ts = lyrics.lines[i].timestampMs ?: continue
        if (ts <= positionMs + 120L) {
            active = i
        } else {
            break
        }
    }
    return active.coerceAtLeast(0)
}

private val PreviewTrack = AudioTrack(
    id = "preview-1",
    uriString = "content://preview/1",
    title = "Midnight Analog Drift",
    artist = "K. Takahashi feat. M. Sato",
    album = "Late Pressings",
    durationMs = 248_000L,
    mimeType = "audio/flac",
    displayName = "midnight_analog_drift.flac",
    isFlac = true,
    sampleRateHz = 96_000,
    bitDepth = 24,
    channels = 2
)

private val PreviewCapabilities = HapticHardwareCapabilities(
    hasVibrator = true,
    hasAmplitudeControl = true,
    supportsLraPrimitives = true,
    supportsThudPrimitive = true,
    supportsRampPrimitives = true,
    recommendedMode = HapticMotorMode.LRA_HD,
    summaryLabel = "HD LRA Motor · Full Tone Primitives & Amplitude"
)

@Preview(name = "Hummer Light", showSystemUi = true)
@Composable
private fun PlayerScreenLightPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        PlayerScreen(
            uiState = PlayerUiState(
                hasCompletedSetup = true,
                tracks = listOf(PreviewTrack),
                currentTrack = PreviewTrack,
                likedTrackIds = listOf(PreviewTrack.id),
                lyrics = TrackLyrics(
                    lines = listOf(
                        LyricLine(60_000L, "Needle drops into the quiet room"),
                        LyricLine(80_000L, "Warm tape hiss beneath the glass"),
                        LyricLine(95_000L, "Midnight drift across the vinyl groove")
                    ),
                    isSynced = true,
                    sourceTag = "LYRICS"
                ),
                isPlaying = true,
                shuffleEnabled = true,
                positionMs = 84_000L,
                durationMs = 248_000L,
                speed = 1.06f,
                hasAudioPermission = true
            ),
            audioPulse = 0.42f,
            toneMetrics = AudioToneMetrics(bassEnergy = 0.55f, midEnergy = 0.42f, highEnergy = 0.25f),
            hapticSettings = HapticSettings(),
            hapticCapabilities = PreviewCapabilities,
            effectiveHapticMode = HapticMotorMode.LRA_HD,
            onPlayPause = {},
            onPrevious = {},
            onNext = {},
            onToggleShuffle = {},
            onSeekTo = {},
            onSpeedChanged = {},
            onQuartzLockSnapped = {},
            onToggleMotorInertia = {},
            onToggleLyrics = {},
            onPlatterScrubStart = {},
            onPlatterScrubDelta = {},
            onPlatterScrubEnd = {},
            onPlatterBrakeChanged = {},
            onSelectTrack = { _, _ -> },
            onShufflePlay = {},
            onSearchQueryChanged = {},
            onSelectSortOption = {},
            onToggleSortDirection = {},
            onChangeMusicFolder = {},
            onUseEntireDeviceLibrary = {},
            onToggleScanSubfolders = {},
            onOpenFilePicker = {},
            onRequestPermission = {},
            onRescanLibrary = {},
            onCreatePlaylist = { _, _ -> },
            onRenamePlaylist = { _, _ -> },
            onDeletePlaylist = {},
            onAddTrackToPlaylist = { _, _ -> },
            onRemoveTrackFromPlaylist = { _, _ -> },
            onSelectHapticMode = {},
            onToggleMediaHaptics = {},
            onToggleToneAdaptiveHaptics = {},
            onTogglePlatterHaptics = {},
            onHapticIntensityChanged = {},
            onHapticSensitivityChanged = {},
            onTestHapticPulse = {},
            onToggleBetterVisuals = {},
            onEnablePreAnalysis = {},
            onOptOutPreAnalysis = {},
            onRunPreAnalysisNow = {},
            onCancelPreAnalysis = {},
            onDeletePreAnalyzedData = {},
            onResetCompatibilityWarning = {}
        )
    }
}

@Preview(
    name = "Walkman Landscape",
    device = "spec:width=891dp,height=411dp,orientation=landscape",
    showSystemUi = true
)
@Composable
private fun PlayerScreenWalkmanPreview() {
    MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        PlayerScreen(
            uiState = PlayerUiState(
                hasCompletedSetup = true,
                tracks = listOf(PreviewTrack),
                currentTrack = PreviewTrack,
                lyrics = TrackLyrics(
                    lines = listOf(
                        LyricLine(12_000L, "Needle drops into the quiet room"),
                        LyricLine(24_000L, "Warm tape hiss beneath the glass")
                    ),
                    isSynced = true,
                    sourceTag = "LYRICS"
                ),
                isPlaying = true,
                positionMs = 92_000L,
                durationMs = 248_000L,
                speed = 1.00f,
                hasAudioPermission = true
            ),
            audioPulse = 0.55f,
            toneMetrics = AudioToneMetrics(bassEnergy = 0.72f, midEnergy = 0.58f, highEnergy = 0.35f),
            hapticSettings = HapticSettings(),
            hapticCapabilities = PreviewCapabilities,
            effectiveHapticMode = HapticMotorMode.LRA_HD,
            onPlayPause = {},
            onPrevious = {},
            onNext = {},
            onToggleShuffle = {},
            onSeekTo = {},
            onSpeedChanged = {},
            onQuartzLockSnapped = {},
            onToggleMotorInertia = {},
            onToggleLyrics = {},
            onPlatterScrubStart = {},
            onPlatterScrubDelta = {},
            onPlatterScrubEnd = {},
            onPlatterBrakeChanged = {},
            onSelectTrack = { _, _ -> },
            onShufflePlay = {},
            onSearchQueryChanged = {},
            onSelectSortOption = {},
            onToggleSortDirection = {},
            onChangeMusicFolder = {},
            onUseEntireDeviceLibrary = {},
            onToggleScanSubfolders = {},
            onOpenFilePicker = {},
            onRequestPermission = {},
            onRescanLibrary = {},
            onCreatePlaylist = { _, _ -> },
            onRenamePlaylist = { _, _ -> },
            onDeletePlaylist = {},
            onAddTrackToPlaylist = { _, _ -> },
            onRemoveTrackFromPlaylist = { _, _ -> },
            onSelectHapticMode = {},
            onToggleMediaHaptics = {},
            onToggleToneAdaptiveHaptics = {},
            onTogglePlatterHaptics = {},
            onHapticIntensityChanged = {},
            onHapticSensitivityChanged = {},
            onTestHapticPulse = {},
            onToggleBetterVisuals = {},
            onEnablePreAnalysis = {},
            onOptOutPreAnalysis = {},
            onRunPreAnalysisNow = {},
            onCancelPreAnalysis = {},
            onDeletePreAnalyzedData = {},
            onResetCompatibilityWarning = {}
        )
    }
}
