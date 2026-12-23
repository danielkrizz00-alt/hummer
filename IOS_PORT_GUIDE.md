# Hummer iOS Port Guide

This guide maps every reference module copied from **Hummer Android v1.42** in `android-reference/` to its recommended native **iOS / iPadOS** (Swift 6, SwiftUI, AVFoundation, CoreHaptics) equivalent.

---

## 1. Pure Logic & Parsers (Direct 1:1 Swift Port)

These files have minimal or zero Android dependencies and can be ported almost verbatim to pure Swift with unit tests ported from `android-reference/tests/`:

| Android Reference File | Responsibility | iOS / Swift Target |
| :--- | :--- | :--- |
| `data/AudioTrack.kt` | Core track, album, artist, playlist, quality-tier models | `Codable`, `Identifiable`, `Sendable` Swift structs |
| `data/FlacMetadataParser.kt` | Native FLAC `STREAMINFO`, Vorbis comments, embedded artwork (`PICTURE`), LRC/Enhanced LRC/TTML lyrics | Pure Swift `Data` / `FileHandle` binary parser (plus `UIImage`/`CGImageSource` downsampling for thumbnails) |
| `data/ArtistParser.kt` | Protected group-name matching + collaboration splitting (`feat.`, `&`, `x`, `,`, `/`) with memoized cache | Pure Swift `NSRegularExpression` / Swift `Regex` + `NSCache` |
| `playback/VinylPitchMath.kt` | Speed/pitch-linked and pitch-locked turntable math | Pure Swift math helpers (verify with `FlacAndVinylUnitTest.kt`) |
| `playback/CoupledSongsEngine.kt` | Shuffle-safe song coupling with cycle & self-loop prevention | Pure Swift engine (verify with `CoupledSongsEngineTest.kt`) |
| `data/AppChangelog.kt` | Versioned "What's New" release notes | Swift struct registry |

---

## 2. Audio Engine, DSP, Equalizer & Background Playback

| Android Reference File | Android API Used | iOS Native Equivalent |
| :--- | :--- | :--- |
| `playback/PlaybackService.kt` & `PlaybackBridge.kt` | Media3 `ExoPlayer`, `MediaSessionService` | `AVAudioEngine` + `AVAudioPlayerNode` (dual decks) + `AVAudioSession` (`.playback` category, Background Modes: Audio) + `MPNowPlayingInfoCenter` & `MPRemoteCommandCenter` |
| `playback/MediaHapticAudioProcessor.kt` | Media3 `AudioProcessor` (PCM buffer tap) | `AVAudioNode.installTap(onBus:bufferSize:format:)` for real-time 3-band sub-bass / mid / high energy & beat pulse extraction |
| `playback/CrossfadeAutoMixEngine.kt` & `AutoMixAnalyzer.kt` | Dual `ExoPlayer` equal-power crossfade + offline intro/outro/BPM analysis | Dual `AVAudioPlayerNode` + `AVAudioUnitTimePitch` (for speed/pitch & subtle tempo matching) + `AVAudioMixerNode` volume ramps + `AVAudioFile` PCM offline scanner |
| `playback/AudioEqualizerController.kt` | `android.media.audiofx.Equalizer` & `BassBoost` | `AVAudioUnitEQ(numberOfBands:)` attached in the `AVAudioEngine` graph |

---

## 3. Adaptive Haptics (iPhone Taptic Engine)

| Android Reference File | Android API Used | iOS Native Equivalent |
| :--- | :--- | :--- |
| `haptics/HapticConfig.kt` | Intensity, sensitivity, 3-band weights, mode settings | Swift `Codable` config struct |
| `haptics/HapticEngine.kt` | `VibratorManager`, `VibrationEffect.Composition` / LRA primitives | `CoreHaptics` (`CHHapticEngine`, `CHHapticEvent` `.hapticTransient` & `.hapticContinuous` with `hapticIntensity` + `hapticSharpness`) — iPhone's Taptic Engine maps naturally to X-axis LRA primitives |
| `haptics/HapticPreAnalyzer.kt` | Offline beat/energy timeline cache | `AVAudioFile` background analyzer storing compact binary/JSON timelines in `Caches` |
| `data/DeviceCapabilityChecker.kt` | Hardware LRA/amplitude detection | `CHHapticEngine.capabilitiesForHardware().supportsHaptics` |

---

## 4. Library Storage, Caching & Preferences

| Android Reference File | Android API Used | iOS Native Equivalent |
| :--- | :--- | :--- |
| `data/LocalMediaRepository.kt` | Storage Access Framework (`DocumentFile`) & `MediaStore` | `UIDocumentPickerViewController` (folder picking with security-scoped bookmarks via `startAccessingSecurityScopedResource()`) + Files app local container + optional `MPMediaLibrary` |
| `data/LibraryIndexCache.kt` | JSON library index cache | `FileManager` cache file (`Codable` JSON / binary) in `Library/Caches` |
| `data/LibraryPreferences.kt` | `SharedPreferences` | `UserDefaults` / `@AppStorage` (persisting liked songs, coupled songs, playlists, EQ, crossfade, last played track/position) |

---

## 5. SwiftUI Screens & Custom Components

| Android Reference File | iOS / iPadOS SwiftUI Target |
| :--- | :--- |
| `MainActivity.kt` & `ui/PlayerViewModel.kt` & `ui/PlayerUiState.kt` | `@main App`, `@Observable` `PlayerViewModel`, hardware volume override (`MPVolumeView` hidden + `AVAudioSession.outputVolume` KVO) |
| `ui/PlayerScreen.kt` | iPhone Portrait Player (`ScrollView`, swipe gestures, interactive Lyrics card, Speed Deck) |
| `ui/TabletPlayerScreen.kt` | iPadOS 3-Zone Adaptive Workspace (`NavigationSplitView` / `horizontalSizeClass == .regular`) |
| `ui/LibraryScreen.kt` & `ui/components/LibrarySheet.kt` | `LazyVStack` / `LazyVGrid` tabs (Songs, Albums, Artists, Playlists) with bounded async thumbnail loader + `NSCache` + disk cache |
| `ui/components/VinylPlatter.kt` & `VinylSpeedDeck.kt` | SwiftUI `Canvas` + `TimelineView` + `DragGesture` (scrubbing, braking, inertia) |
| `ui/components/WalkmanLandscapePlayer.kt` | Landscape Stereo Cassette Deck (`Canvas` spools, LED VU meter, OLED timecode) |
| `ui/components/FlacLyricsView.kt` | Synchronized word-by-word lyrics, progressive 3-dot pause countdown, tap-to-seek, full-screen sheet |
| `ui/components/WavyPlaybackBar.kt` | `Canvas` animated waveform scrubber (pause `TimelineView` when not playing) |
| `ui/components/MinimalistVolumeOverlay.kt` | Floating top pill volume HUD |
| `ui/components/AlphabetFastScroller.kt` | Right-edge A–Z drag index with floating letter bubble |
| `ui/components/*Sheet.kt` & `AppTour.kt` & `FirstRunSetupScreen.kt` | `.sheet` presentations for Queue, Coupled Songs, Equalizer, Crossfade/AutoMix, Sleep Timer, Haptics, Labs, Changelog, Onboarding |
| `ui/theme/Color.kt`, `Theme.kt`, `Type.kt` & `assets/` | Dynamic artwork palette extraction + Hummer forest-green & mint brand palette & AppIcon |
