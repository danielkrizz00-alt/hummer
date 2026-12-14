package com.example.myapplication.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myapplication.R
import com.example.myapplication.data.AppChangelog
import com.example.myapplication.data.ArtistParser
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.LyricLine
import com.example.myapplication.data.TrackLyrics
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.playback.EqState
import com.example.myapplication.playback.TransitionStatus
import com.example.myapplication.ui.components.FlacLyricsView
import com.example.myapplication.ui.components.TrackArtworkCard
import com.example.myapplication.ui.components.VinylPlatter
import com.example.myapplication.ui.components.VinylSpeedDeck
import com.example.myapplication.ui.components.WavyPlaybackBar
import com.example.myapplication.ui.theme.MyApplicationTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private enum class TabletNavSection {
    NOW_PLAYING,
    SONGS,
    ALBUMS,
    ARTISTS,
    PLAYLISTS;

    fun toLibraryTab(): LibraryTab = when (this) {
        SONGS, NOW_PLAYING -> LibraryTab.SONGS
        ALBUMS -> LibraryTab.ALBUMS
        ARTISTS -> LibraryTab.ARTISTS
        PLAYLISTS -> LibraryTab.PLAYLISTS
    }
}

private fun LibraryTab.toTabletNavSection(): TabletNavSection = when (this) {
    LibraryTab.SONGS -> TabletNavSection.SONGS
    LibraryTab.ALBUMS -> TabletNavSection.ALBUMS
    LibraryTab.ARTISTS -> TabletNavSection.ARTISTS
    LibraryTab.PLAYLISTS -> TabletNavSection.PLAYLISTS
}

private enum class TabletStageMode(val label: String) {
    ARTWORK("Album Artwork"),
    VINYL("Vinyl Turntable"),
    CASSETTE("Cassette Deck")
}

/**
 * 3-zone Tablet layout mirroring Hummer PC (`HummerDesktopApp`):
 * 1. Persistent Left Navigation Sidebar (Now Playing, Library sections, Folder/Files, Labs/Haptics/Changelog)
 * 2. Center Workspace (Split Now Playing Stage + Live Lyrics OR embedded Library workspace)
 * 3. Persistent Bottom Transport & Deck Bar (Mini artwork, Transport + Wavy Scrubber, Quick Audio Tools)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabletPlayerScreen(
    uiState: PlayerUiState,
    audioPulse: Float,
    toneMetrics: AudioToneMetrics,
    eqState: EqState,
    transitionStatus: TransitionStatus,
    effectiveHapticMode: HapticMotorMode,
    sleepTimerBadge: String?,
    snackbarHostState: SnackbarHostState,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onQuartzLockSnapped: () -> Unit,
    onToggleMotorInertia: () -> Unit,
    onSetLyricsFullScreen: (Boolean) -> Unit,
    onToggleVinylPlatter: (Boolean) -> Unit,
    onPlatterScrubStart: () -> Unit,
    onPlatterScrubDelta: (Float) -> Unit,
    onPlatterScrubEnd: () -> Unit,
    onPlatterBrakeChanged: (Boolean) -> Unit,
    onSelectTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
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
    onToggleLikeTrack: (String) -> Unit = {},
    onOpenCoupledSongs: (AudioTrack?) -> Unit = {},
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAppTour: () -> Unit,
    modifier: Modifier = Modifier
) {
    var navSection by rememberSaveable { mutableStateOf(TabletNavSection.NOW_PLAYING) }
    var stageMode by rememberSaveable {
        mutableStateOf(
            if (uiState.showVinylPlatter) TabletStageMode.VINYL else TabletStageMode.ARTWORK
        )
    }
    var showLyricsSplit by rememberSaveable { mutableStateOf(true) }
    var libraryDestination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.Root) }
    var libraryResetKey by rememberSaveable { mutableIntStateOf(0) }
    var showSpeedSheet by rememberSaveable { mutableStateOf(false) }

    // Keep stage mode synced when vinyl platter preference changes externally (not overriding Cassette)
    LaunchedEffect(uiState.showVinylPlatter) {
        if (stageMode != TabletStageMode.CASSETTE) {
            stageMode = if (uiState.showVinylPlatter) TabletStageMode.VINYL else TabletStageMode.ARTWORK
        }
    }

    val openArtistInLibrary: (String) -> Unit = { artistName ->
        libraryDestination = LibraryDestination.Artist(artistName)
        navSection = TabletNavSection.ARTISTS
    }
    val openAlbumInLibrary: (String) -> Unit = { albumName ->
        libraryDestination = LibraryDestination.Album(albumName)
        navSection = TabletNavSection.ALBUMS
    }

    val versionName = remember { AppChangelog.releases.firstOrNull()?.versionName ?: "1.35" }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Main Content Area: Left Sidebar + Center Workspace
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            ) {
                TabletSidebar(
                    versionName = versionName,
                    navSection = navSection,
                    trackCount = uiState.tracks.size,
                    playlistCount = uiState.playlists.size,
                    coupledCount = uiState.coupledSongs.size,
                    autoMixEnabled = uiState.autoMixEnabled,
                    effectiveHapticMode = effectiveHapticMode,
                    onSelectNav = { section ->
                        if (section != TabletNavSection.NOW_PLAYING) {
                            libraryDestination = LibraryDestination.Root
                            libraryResetKey++
                        }
                        navSection = section
                    },
                    onOpenCoupledSongs = { onOpenCoupledSongs(null) },
                    onChangeMusicFolder = onChangeMusicFolder,
                    onOpenFilePicker = onOpenFilePicker,
                    onOpenLabs = onOpenLabs,
                    onOpenHaptics = onOpenHaptics,
                    onOpenChangelog = onOpenChangelog,
                    onOpenAppTour = onOpenAppTour
                )

                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    AnimatedContent(
                        targetState = navSection == TabletNavSection.NOW_PLAYING,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "tabletWorkspaceSwitch",
                        modifier = Modifier.fillMaxSize()
                    ) { isNowPlaying ->
                        if (isNowPlaying) {
                            NowPlayingTabletStage(
                                uiState = uiState,
                                stageMode = stageMode,
                                showLyricsSplit = showLyricsSplit,
                                audioPulse = audioPulse,
                                toneMetrics = toneMetrics,
                                effectiveHapticMode = effectiveHapticMode,
                                transitionStatus = transitionStatus,
                                sleepTimerBadge = sleepTimerBadge,
                                onSelectStageMode = { selected ->
                                    stageMode = selected
                                    if (selected == TabletStageMode.VINYL && !uiState.showVinylPlatter) {
                                        onToggleVinylPlatter(true)
                                    } else if (selected == TabletStageMode.ARTWORK && uiState.showVinylPlatter) {
                                        onToggleVinylPlatter(false)
                                    }
                                },
                                onNext = onNext,
                                onPrevious = onPrevious,
                                onSeekTo = onSeekTo,
                                onToggleLyricsSplit = { showLyricsSplit = !showLyricsSplit },
                                onOpenFullScreenLyrics = { onSetLyricsFullScreen(true) },
                                onPlatterScrubStart = onPlatterScrubStart,
                                onPlatterScrubDelta = onPlatterScrubDelta,
                                onPlatterScrubEnd = onPlatterScrubEnd,
                                onPlatterBrakeChanged = onPlatterBrakeChanged,
                                onOpenArtist = openArtistInLibrary,
                                onOpenAlbum = openAlbumInLibrary,
                                onOpenLibrary = { navSection = TabletNavSection.SONGS },
                                onOpenFilePicker = onOpenFilePicker,
                                onOpenCrossfade = onOpenCrossfade,
                                onOpenSleepTimer = onOpenSleepTimer,
                                onOpenHaptics = onOpenHaptics
                            )
                        } else {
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
                                onBack = { navSection = TabletNavSection.NOW_PLAYING },
                                onPlayPause = onPlayPause,
                                onSelectTrack = onSelectTrack,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onToggleLikeTrack = onToggleLikeTrack,
                                onOpenCoupledSongs = onOpenCoupledSongs,
                                onOpenQueue = onOpenQueue,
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
                                embeddedInTablet = true,
                                externalTab = navSection.toLibraryTab(),
                                externalTabResetKey = libraryResetKey,
                                onExternalTabChanged = { tab -> navSection = tab.toTabletNavSection() }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                            .widthIn(max = 420.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

            // Persistent Bottom Transport & Control Bar
            TabletTransportBar(
                uiState = uiState,
                audioPulse = audioPulse,
                eqState = eqState,
                effectiveHapticMode = effectiveHapticMode,
                sleepTimerBadge = sleepTimerBadge,
                showLyricsSplit = showLyricsSplit,
                onOpenNowPlaying = { navSection = TabletNavSection.NOW_PLAYING },
                onToggleShuffle = onToggleShuffle,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onSeekTo = onSeekTo,
                onToggleLyricsSplit = {
                    if (navSection != TabletNavSection.NOW_PLAYING) {
                        navSection = TabletNavSection.NOW_PLAYING
                        showLyricsSplit = true
                    } else {
                        showLyricsSplit = !showLyricsSplit
                    }
                },
                onOpenEqualizer = onOpenEqualizer,
                onOpenCrossfade = onOpenCrossfade,
                onOpenSpeedDeck = { showSpeedSheet = true },
                onToggleLikeTrack = onToggleLikeTrack,
                onOpenCoupledSongs = { onOpenCoupledSongs(uiState.currentTrack) },
                onOpenHaptics = onOpenHaptics,
                onOpenSleepTimer = onOpenSleepTimer,
                onOpenQueue = onOpenQueue
            )
        }
    }

    if (showSpeedSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSpeedSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Vinyl Speed & Pitch Deck",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))
                VinylSpeedDeck(
                    speed = uiState.speed,
                    motorInertiaEnabled = uiState.motorInertiaEnabled,
                    showTechnicalDetails = uiState.showTechnicalDetails,
                    onSpeedChanged = onSpeedChanged,
                    onQuartzLockSnapped = onQuartzLockSnapped,
                    onToggleMotorInertia = onToggleMotorInertia
                )
            }
        }
    }
}

@Composable
private fun TabletSidebar(
    versionName: String,
    navSection: TabletNavSection,
    trackCount: Int,
    playlistCount: Int,
    coupledCount: Int,
    autoMixEnabled: Boolean,
    effectiveHapticMode: HapticMotorMode,
    onSelectNav: (TabletNavSection) -> Unit,
    onOpenCoupledSongs: () -> Unit,
    onChangeMusicFolder: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAppTour: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .width(228.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Brand Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_background),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Image(
                            painter = painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "Hummer",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Hummer",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "v$versionName",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TabletSidebarNavItem(
                    label = "Now Playing",
                    icon = Icons.Rounded.GraphicEq,
                    selected = navSection == TabletNavSection.NOW_PLAYING,
                    onClick = { onSelectNav(TabletNavSection.NOW_PLAYING) }
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "LIBRARY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )

                TabletSidebarNavItem(
                    label = "Songs",
                    icon = Icons.Rounded.MusicNote,
                    selected = navSection == TabletNavSection.SONGS,
                    badge = trackCount.takeIf { it > 0 }?.toString(),
                    onClick = { onSelectNav(TabletNavSection.SONGS) }
                )
                TabletSidebarNavItem(
                    label = "Albums",
                    icon = Icons.Rounded.Album,
                    selected = navSection == TabletNavSection.ALBUMS,
                    onClick = { onSelectNav(TabletNavSection.ALBUMS) }
                )
                TabletSidebarNavItem(
                    label = "Artists",
                    icon = Icons.Rounded.Person,
                    selected = navSection == TabletNavSection.ARTISTS,
                    onClick = { onSelectNav(TabletNavSection.ARTISTS) }
                )
                TabletSidebarNavItem(
                    label = "Playlists",
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    selected = navSection == TabletNavSection.PLAYLISTS,
                    badge = playlistCount.takeIf { it > 0 }?.toString(),
                    onClick = { onSelectNav(TabletNavSection.PLAYLISTS) }
                )
                TabletSidebarNavItem(
                    label = "Coupled Songs",
                    icon = Icons.Rounded.Link,
                    selected = false,
                    badge = coupledCount.takeIf { it > 0 }?.toString(),
                    onClick = onOpenCoupledSongs
                )

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(8.dp))

                TabletSidebarNavItem(
                    label = "Music Folder",
                    icon = Icons.Rounded.CreateNewFolder,
                    selected = false,
                    onClick = onChangeMusicFolder
                )
                TabletSidebarNavItem(
                    label = "Open Audio Files",
                    icon = Icons.Rounded.FolderOpen,
                    selected = false,
                    onClick = onOpenFilePicker
                )
            }

            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                Spacer(modifier = Modifier.height(4.dp))
                TabletSidebarNavItem(
                    label = "Labs",
                    icon = Icons.Rounded.Science,
                    selected = false,
                    badge = if (autoMixEnabled) "MIX" else null,
                    onClick = onOpenLabs
                )
                TabletSidebarNavItem(
                    label = "Haptics",
                    icon = Icons.Rounded.Vibration,
                    selected = false,
                    badge = when (effectiveHapticMode) {
                        HapticMotorMode.LRA_HD -> "HD"
                        HapticMotorMode.OFF -> null
                        else -> "ON"
                    },
                    onClick = onOpenHaptics
                )
                TabletSidebarNavItem(
                    label = "What's New",
                    icon = Icons.Rounded.NewReleases,
                    selected = false,
                    onClick = onOpenChangelog
                )
                TabletSidebarNavItem(
                    label = "App Tour",
                    icon = Icons.Rounded.Explore,
                    selected = false,
                    onClick = onOpenAppTour
                )
            }
        }
    }
}

@Composable
private fun TabletSidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badge: String? = null
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NowPlayingTabletStage(
    uiState: PlayerUiState,
    stageMode: TabletStageMode,
    showLyricsSplit: Boolean,
    audioPulse: Float,
    toneMetrics: AudioToneMetrics,
    effectiveHapticMode: HapticMotorMode,
    transitionStatus: TransitionStatus,
    sleepTimerBadge: String?,
    onSelectStageMode: (TabletStageMode) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLyricsSplit: () -> Unit,
    onOpenFullScreenLyrics: () -> Unit,
    onPlatterScrubStart: () -> Unit,
    onPlatterScrubDelta: (Float) -> Unit,
    onPlatterScrubEnd: () -> Unit,
    onPlatterBrakeChanged: (Boolean) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenCrossfade: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit
) {
    val track = uiState.currentTrack

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        // Top Stage Switcher + Active Mixing / Haptic / Sleep Status Pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TabletStageMode.entries.forEach { mode ->
                    FilterChip(
                        selected = stageMode == mode,
                        onClick = { onSelectStageMode(mode) },
                        leadingIcon = {
                            Icon(
                                imageVector = when (mode) {
                                    TabletStageMode.ARTWORK -> Icons.Rounded.Album
                                    TabletStageMode.VINYL -> Icons.Rounded.GraphicEq
                                    TabletStageMode.CASSETTE -> Icons.Rounded.Radio
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(mode.label) }
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp)
            ) {
                if (transitionStatus.isMixing) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenCrossfade)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Waves,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = transitionStatus.label ?: "Mixing",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else if (effectiveHapticMode != HapticMotorMode.OFF) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenHaptics)
                    ) {
                        Text(
                            text = if (uiState.showTechnicalDetails) {
                                buildString {
                                    append(if (effectiveHapticMode == HapticMotorMode.LRA_HD) "LRA" else "ERM")
                                    if (uiState.isCurrentTrackPreAnalyzed) append(" · PRE")
                                }
                            } else {
                                if (effectiveHapticMode == HapticMotorMode.LRA_HD) "HD Feel" else "Feel"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                if (sleepTimerBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenSleepTimer)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = "Sleep timer active",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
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
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (track == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Album,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Select a song from your Library to start listening",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onOpenFilePicker,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (uiState.showTechnicalDetails) "Open FLAC" else "Open Files")
                        }
                        TextButton(
                            onClick = onOpenLibrary,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Browse Library")
                        }
                    }
                }
            }
            return
        }

        // Split Stage: Side-by-side on wide landscape tablets (matching Hummer PC),
        // stacked cleanly on narrower portrait tablets or split-screen windows.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val useSideBySide = maxWidth >= 620.dp

            val deckSection: @Composable (Modifier) -> Unit = { sectionModifier ->
                Column(
                    modifier = sectionModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        when (stageMode) {
                            TabletStageMode.ARTWORK -> {
                                TrackArtworkCard(
                                    trackId = track.id,
                                    trackChangeDirection = uiState.trackChangeDirection,
                                    betterVisualsEnabled = uiState.betterVisualsEnabled,
                                    artwork = uiState.artwork,
                                    title = track.title,
                                    isPlaying = uiState.isPlaying,
                                    audioPulse = audioPulse,
                                    onSwipeNext = onNext,
                                    onSwipePrevious = onPrevious,
                                    onSwipeToggleLyrics = { onToggleLyricsSplit() },
                                    modifier = Modifier
                                        .sizeIn(maxWidth = 360.dp, maxHeight = 360.dp)
                                        .fillMaxWidth(0.84f)
                                )
                            }

                            TabletStageMode.VINYL -> {
                                VinylPlatter(
                                    trackKey = track.id,
                                    trackChangeDirection = uiState.trackChangeDirection,
                                    betterVisualsEnabled = uiState.betterVisualsEnabled,
                                    isPlaying = uiState.isPlaying,
                                    speed = uiState.speed,
                                    audioPulse = audioPulse,
                                    artwork = uiState.artwork,
                                    hasTrack = true,
                                    onScrubStart = onPlatterScrubStart,
                                    onScrubDeltaDegrees = onPlatterScrubDelta,
                                    onScrubEnd = onPlatterScrubEnd,
                                    onBrakeChanged = onPlatterBrakeChanged,
                                    modifier = Modifier
                                        .sizeIn(maxWidth = 368.dp, maxHeight = 368.dp)
                                        .fillMaxWidth(0.86f)
                                )
                            }

                            TabletStageMode.CASSETTE -> {
                                TabletCassetteDeckCard(
                                    title = track.title,
                                    artist = track.artist,
                                    album = track.album,
                                    qualityBadge = track.displayQualityBadge(uiState.showTechnicalDetails),
                                    isPlaying = uiState.isPlaying,
                                    playbackSpeed = uiState.speed,
                                    positionMs = uiState.positionMs,
                                    durationMs = uiState.durationMs,
                                    toneMetrics = toneMetrics,
                                    onArtistClick = {
                                        onOpenArtist(ArtistParser.extract(track.artist).primaryArtist)
                                    },
                                    onAlbumClick = { onOpenAlbum(track.album) },
                                    modifier = Modifier.sizeIn(maxWidth = 540.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val parsedArtists = remember(track.artist) { ArtistParser.extract(track.artist) }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        parsedArtists.allArtists.forEachIndexed { idx, artistName ->
                            if (idx > 0) {
                                Text(",", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenArtist(artistName) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (track.album.isNotBlank()) {
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = track.album,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenAlbum(track.album) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Single Quality Tier / Technical Pill (never duplicated on artwork)
                    val isLosslessHighlight = track.isFlac || track.qualityTier.isLosslessTier
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isLosslessHighlight) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        Text(
                            text = track.displayQualityBadge(uiState.showTechnicalDetails),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isLosslessHighlight) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            val lyricsSection: @Composable (Modifier) -> Unit = { sectionModifier ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = sectionModifier
                ) {
                    FlacLyricsView(
                        lyrics = uiState.lyrics,
                        positionMs = uiState.positionMs,
                        isFlacTrack = track.isFlac,
                        onSeekToLine = onSeekTo,
                        showTechnicalDetails = uiState.showTechnicalDetails,
                        onToggleFullScreen = onOpenFullScreenLyrics,
                        onSwipeNext = onNext,
                        onSwipePrevious = onPrevious,
                        onSwipeToggleArtwork = { onToggleLyricsSplit() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                    )
                }
            }

            if (useSideBySide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    deckSection(Modifier.weight(1.05f).fillMaxHeight())
                    if (showLyricsSplit) {
                        lyricsSection(Modifier.weight(0.95f).fillMaxHeight())
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    deckSection(
                        Modifier
                            .weight(if (showLyricsSplit) 1.05f else 1f)
                            .fillMaxWidth()
                    )
                    if (showLyricsSplit) {
                        lyricsSection(
                            Modifier
                                .weight(0.95f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletTransportBar(
    uiState: PlayerUiState,
    audioPulse: Float,
    eqState: EqState,
    effectiveHapticMode: HapticMotorMode,
    sleepTimerBadge: String?,
    showLyricsSplit: Boolean,
    onOpenNowPlaying: () -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleLyricsSplit: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit,
    onOpenSpeedDeck: () -> Unit,
    onToggleLikeTrack: (String) -> Unit,
    onOpenCoupledSongs: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenQueue: () -> Unit
) {
    val track = uiState.currentTrack
    val artworkBitmap = remember(uiState.artwork) { uiState.artwork?.asImageBitmap() }
    val speedActive = abs(uiState.speed - 1.0f) >= 0.005f
    val crossfadeActive = uiState.crossfadeDurationSec > 0 || uiState.autoMixEnabled
    val isCurrentLiked = track != null && track.id in uiState.likedTrackIds
    val isCurrentCoupled = track != null && uiState.coupledSongs.containsKey(track.id)

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .height(106.dp)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Left: Current Track Mini Card (jumps back to Now Playing)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .widthIn(min = 190.dp, max = 256.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenNowPlaying)
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    if (artworkBitmap != null) {
                        Image(
                            bitmap = artworkBitmap,
                            contentDescription = track?.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Nothing Playing",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "Pick a folder or open files",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (track != null) {
                    IconButton(
                        onClick = { onToggleLikeTrack(track.id) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (isCurrentLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (isCurrentLiked) "Remove from Liked Songs" else "Like song",
                            tint = if (isCurrentLiked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Center: Playback Buttons + Wavy Scrubber
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        enabled = track != null,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (uiState.shuffleEnabled) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onPrevious,
                        enabled = track != null,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    FilledIconButton(
                        onClick = onPlayPause,
                        enabled = track != null,
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (uiState.isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    IconButton(
                        onClick = onNext,
                        enabled = track != null,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                WavyPlaybackBar(
                    positionMs = uiState.positionMs,
                    durationMs = uiState.durationMs,
                    isPlaying = uiState.isPlaying,
                    speed = uiState.speed,
                    audioPulse = audioPulse,
                    enabled = track != null && uiState.durationMs > 0L,
                    onSeekTo = onSeekTo,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Right: Audio Tools & Queue Dock (mirroring Hummer PC)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onToggleLyricsSplit) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = "Toggle Lyrics Panel",
                        tint = if (showLyricsSplit) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenEqualizer) {
                    Icon(
                        imageVector = Icons.Rounded.Equalizer,
                        contentDescription = "Equalizer",
                        tint = if (eqState.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenCrossfade) {
                    Icon(
                        imageVector = Icons.Rounded.Waves,
                        contentDescription = "Crossfade & AutoMix",
                        tint = if (crossfadeActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenCoupledSongs) {
                    Icon(
                        imageVector = Icons.Rounded.Link,
                        contentDescription = "Coupled Songs",
                        tint = if (isCurrentCoupled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenSpeedDeck) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "Vinyl Speed & Pitch Deck",
                        tint = if (speedActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenHaptics) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = "Haptics",
                        tint = if (effectiveHapticMode != HapticMotorMode.OFF) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenSleepTimer) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Sleep Timer",
                        tint = if (sleepTimerBadge != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(onClick = onOpenQueue) {
                    BadgedBox(
                        badge = {
                            if (uiState.queueTracks.isNotEmpty()) {
                                Badge {
                                    Text(uiState.queueTracks.size.coerceAtMost(99).toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Up Next Queue",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * HUMMER Stereo Cassette Deck card matching Hummer PC's `CassetteDeckView`.
 * Features twin animated tape reels whose spool sizes shift with track progress,
 * live 3-band LED VU meters driven by [AudioToneMetrics], and clickable Artist/Album cassette label.
 */
@Composable
private fun TabletCassetteDeckCard(
    title: String,
    artist: String,
    album: String,
    qualityBadge: String,
    isPlaying: Boolean,
    playbackSpeed: Float,
    positionMs: Long,
    durationMs: Long,
    toneMetrics: AudioToneMetrics,
    onArtistClick: () -> Unit,
    onAlbumClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var reelAngle by remember { mutableFloatStateOf(0f) }
    val latestPlaying by rememberUpdatedState(isPlaying)
    val latestSpeed by rememberUpdatedState(playbackSpeed)

    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L && latestPlaying) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    reelAngle = (reelAngle - dt * 135f * latestSpeed) % 360f
                }
                lastNanos = frameNanos
            }
        }
    }

    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val primary = MaterialTheme.colorScheme.primary

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF171C1A),
        modifier = modifier
            .fillMaxWidth()
            .height(310.dp)
            .border(1.5.dp, Color(0xFF313B36), RoundedCornerShape(26.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF202724), Color(0xFF141917), Color(0xFF0F1312))
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Cassette Shell Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "HUMMER",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 2.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "STEREO CASSETTE DECK · TYPE IV METAL",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = Color(0xFF9BA8A1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = primary.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = qualityBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Printed Cassette Label Strip (clickable Artist & Album)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEAE5D7),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF161A18),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = artist,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF2D4C3E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onArtistClick)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                        if (album.isNotBlank()) {
                            Text("·", color = Color(0xFF6B726E), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = album,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF454E49),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onAlbumClick)
                                    .padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Twin Tape Window + Reels
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0C0F0E))
                    .border(1.dp, Color(0xFF2B342F), RoundedCornerShape(16.dp))
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cy = size.height / 2f
                    val leftCx = size.width * 0.28f
                    val rightCx = size.width * 0.72f
                    val hubRadius = size.height * 0.21f
                    val maxTapeRadius = size.height * 0.43f

                    val leftTapeR = hubRadius + (maxTapeRadius - hubRadius) * (1f - progress * 0.78f)
                    val rightTapeR = hubRadius + (maxTapeRadius - hubRadius) * (0.22f + progress * 0.78f)

                    drawLine(
                        color = Color(0xFF3E2E23),
                        start = Offset(leftCx, cy + leftTapeR - 2f),
                        end = Offset(rightCx, cy + rightTapeR - 2f),
                        strokeWidth = 3f
                    )

                    fun drawReel(cx: Float, tapeR: Float) {
                        val c = Offset(cx, cy)
                        drawCircle(color = Color(0xFF32251C), radius = tapeR, center = c)
                        drawCircle(color = Color(0xFF4A3729), radius = tapeR, center = c, style = Stroke(2f))
                        drawCircle(color = Color(0xFF1A201D), radius = hubRadius, center = c)
                        drawCircle(color = Color(0xFFD4DDD8), radius = hubRadius, center = c, style = Stroke(2.5f))
                        rotate(reelAngle, pivot = c) {
                            for (tooth in 0 until 6) {
                                val rad = Math.toRadians(tooth * 60.0)
                                val sx = cx + (cos(rad) * hubRadius * 0.45f).toFloat()
                                val sy = cy + (sin(rad) * hubRadius * 0.45f).toFloat()
                                val ex = cx + (cos(rad) * hubRadius * 0.88f).toFloat()
                                val ey = cy + (sin(rad) * hubRadius * 0.88f).toFloat()
                                drawLine(
                                    color = primary,
                                    start = Offset(sx, sy),
                                    end = Offset(ex, ey),
                                    strokeWidth = 3f
                                )
                            }
                        }
                    }

                    drawReel(leftCx, leftTapeR)
                    drawReel(rightCx, rightTapeR)

                    val barW = size.width * 0.16f
                    val barX = (size.width - barW) / 2f
                    drawRoundRect(
                        color = Color(0xFF1B221F),
                        topLeft = Offset(barX, cy - 10f),
                        size = Size(barW, 20f),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = primary.copy(alpha = 0.78f),
                        topLeft = Offset(barX + 2f, cy - 8f),
                        size = Size((barW - 4f) * progress, 16f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                }
            }

            // Live 3-Band LED VU Meter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabletLedVuStrip("LOW", if (isPlaying) toneMetrics.bassEnergy else 0f, primary, Modifier.weight(1f))
                TabletLedVuStrip("MID", if (isPlaying) toneMetrics.midEnergy else 0f, primary, Modifier.weight(1f))
                TabletLedVuStrip("HI", if (isPlaying) toneMetrics.highEnergy else 0f, primary, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TabletLedVuStrip(
    label: String,
    level: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = Color(0xFF94A29A),
            modifier = Modifier.width(28.dp)
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
        ) {
            val segments = 12
            val gap = 3f
            val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
            val litCount = (level.coerceIn(0f, 1f) * segments).toInt()
            for (i in 0 until segments) {
                val color = when {
                    i >= litCount -> Color(0xFF252D29)
                    i >= 10 -> Color(0xFFE05A47)
                    i >= 8 -> Color(0xFFE5B54F)
                    else -> accent
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(2.5f, 2.5f)
                )
            }
        }
    }
}

@Preview(
    name = "Tablet Hummer UI",
    device = Devices.TABLET,
    showBackground = true
)
@Composable
private fun TabletPlayerScreenPreview() {
    val sampleTrack = AudioTrack(
        id = "preview-1",
        uriString = "content://preview/1",
        title = "Midnight Analog",
        artist = "Hummer Quartet",
        album = "Studio Tape Sessions",
        durationMs = 248_000L,
        mimeType = "audio/flac",
        displayName = "midnight_analog.flac",
        isFlac = true,
        sampleRateHz = 96_000,
        bitDepth = 24,
        channels = 2
    )
    val sampleLyrics = TrackLyrics(
        lines = listOf(
            LyricLine(0L, "Warm tape hiss in the quiet room"),
            LyricLine(42_000L, "Needle drops into the lossless groove"),
            LyricLine(88_000L, "Stereo needles dancing side by side")
        ),
        isSynced = true,
        sourceTag = "FLAC"
    )
    MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        TabletPlayerScreen(
            uiState = PlayerUiState(
                tracks = listOf(sampleTrack),
                currentTrack = sampleTrack,
                queueTracks = listOf(sampleTrack),
                currentQueueIndex = 0,
                isPlaying = true,
                positionMs = 54_000L,
                durationMs = 248_000L,
                lyrics = sampleLyrics,
                crossfadeDurationSec = 6,
                autoMixEnabled = true
            ),
            audioPulse = 0.52f,
            toneMetrics = AudioToneMetrics(
                bassEnergy = 0.72f,
                midEnergy = 0.56f,
                highEnergy = 0.44f
            ),
            eqState = EqState(enabled = true),
            transitionStatus = TransitionStatus(),
            effectiveHapticMode = HapticMotorMode.LRA_HD,
            sleepTimerBadge = null,
            snackbarHostState = remember { SnackbarHostState() },
            onPlayPause = {},
            onPrevious = {},
            onNext = {},
            onToggleShuffle = {},
            onSeekTo = {},
            onSpeedChanged = {},
            onQuartzLockSnapped = {},
            onToggleMotorInertia = {},
            onSetLyricsFullScreen = {},
            onToggleVinylPlatter = {},
            onPlatterScrubStart = {},
            onPlatterScrubDelta = {},
            onPlatterScrubEnd = {},
            onPlatterBrakeChanged = {},
            onSelectTrack = { _, _ -> },
            onPlayNext = {},
            onAddToQueue = {},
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
            onOpenQueue = {},
            onOpenEqualizer = {},
            onOpenCrossfade = {},
            onOpenSleepTimer = {},
            onOpenHaptics = {},
            onOpenLabs = {},
            onOpenChangelog = {},
            onOpenAppTour = {}
        )
    }
}
