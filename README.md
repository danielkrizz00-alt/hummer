<div align="center">

# Hummer — iOS Port (`ios-port`)

**Lossless iOS Audio Player · Tactile Vinyl Turntable · CoreHaptics Audio Engine · Landscape Cassette Deck**

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

</div>

---

## About This Branch

This branch contains all reference source files, DSP/haptic algorithms, unit tests, and visual assets from **Hummer Android v1.42** needed to build the native **iOS / iPadOS** port in **Swift & SwiftUI**, with Android/Gradle build files stripped out.

## Directory Layout

- `android-reference/` — Complete Kotlin reference implementation (v1.42, including the open-sourced Adaptive Haptic Engine and AutoMix / Crossfade Engine):
  - `data/` — FLAC metadata & lyrics parser (`FlacMetadataParser.kt`), smart artist/collab parser (`ArtistParser.kt`), models (`AudioTrack.kt`), library cache & preferences, changelog.
  - `haptics/` — Real-time 3-band haptic engine (`HapticEngine.kt`, `HapticConfig.kt`, `HapticPreAnalyzer.kt`) ready to port to **CoreHaptics (`CHHapticEngine`)**.
  - `playback/` — Dual-deck Crossfade & AutoMix (`AutoMixAnalyzer.kt`, `CrossfadeAutoMixEngine.kt`), shuffle-safe Coupled Songs (`CoupledSongsEngine.kt`), real-time PCM tap (`MediaHapticAudioProcessor.kt`), vinyl pitch math (`VinylPitchMath.kt`), equalizer, and playback service.
  - `ui/` — Portrait Player, 3-Zone iPad/Tablet Player, Library (Songs/Albums/Artists/Playlists), Onboarding & App Tour, ViewModel & UI state, theme tokens, and all 21 custom UI components (Vinyl Platter, Landscape Cassette Deck, Synchronized Lyrics, Wavy Scrubber, Minimalist Volume Overlay, etc.).
  - `tests/` — Reference unit test suites (`FlacAndVinylUnitTest.kt`, `CoupledSongsEngineTest.kt`) to validate behavioral parity in `XCTest` / Swift Testing.
- `assets/` — Brand launcher icon vectors/PNGs (`icons/`) and theme color/string definitions (`values/`).
- `IOS_PORT_GUIDE.md` — Module-by-module mapping from every Android reference file to its native iOS framework equivalent.

## License

Licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE).
