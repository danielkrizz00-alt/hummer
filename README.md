<div align="center">

# Hummer

**Lossless Android Audio Player · Tactile Vinyl Turntable · Adaptive Haptics · Landscape Cassette Deck**

[![Platform](https://img.shields.io/badge/Platform-Android%2012%2B%20(API%2031%2B)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![UI](https://img.shields.io/badge/UI-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white)](https://m3.material.io/)
[![Audio](https://img.shields.io/badge/Audio-Lossless%20FLAC%20%26%20Media3-FF6F00)](https://developer.android.com/media/media3)
[![Version](https://img.shields.io/badge/Version-1.42%20(Performance%20%26%20Polish%20Update)-6750A4)](#changelog)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

*Package ID: `cz.danielkr.hummer`*

</div>

---

## Table of Contents

1. [Overview](#overview)
2. [Key Features](#key-features)
   - [Lossless Playback & Analog Turntable Controls](#lossless-playback--analog-turntable-controls)
   - [Landscape Cassette Deck](#landscape-cassette-deck)
   - [FLAC Lyrics Engine](#flac-lyrics-engine)
   - [Adaptive Haptic Engine & Pre-Analysis](#adaptive-haptic-engine--pre-analysis)
   - [Sound Shaping & Listening Tools](#sound-shaping--listening-tools)
   - [Smart Music Library & Collaboration Parsing](#smart-music-library--collaboration-parsing)
   - [Labs & In-App Release Notes](#labs--in-app-release-notes)
3. [Installation](#installation)
4. [Requirements, Formats & Permissions](#requirements-formats--permissions)
5. [Changelog](#changelog)
6. [Credits & Acknowledgments](#credits--acknowledgments)
7. [License](#license)

---

## Overview

**Hummer** is a modern, offline-first Android music player engineered for audiophiles and tactile listening experiences. Built with **Jetpack Compose (Material 3 Expressive)** and **AndroidX Media3**, Hummer pairs bit-accurate lossless FLAC playback with an interactive vinyl turntable in portrait mode, an edge-to-edge stereo cassette deck in landscape mode, word-synchronized FLAC lyrics, a multi-band hardware equalizer, and a real-time 3-band haptic engine tuned for flagship LRA actuators.

> **Note:** This repository contains the Hummer Android app codebase. The proprietary **Adaptive Haptic Engine** and **AutoMix / Crossfade Engine** modules are intentionally excluded from the public repository; prebuilt APKs with full functionality are available on the [Releases](../../releases) page.

---

## Key Features

### Lossless Playback & Analog Turntable Controls
- **True FLAC StreamInfo Inspection**: Reads native FLAC `STREAMINFO` and Vorbis Comment metadata directly from local files to display exact sample rate, bit depth, channel layout, and lossless badges.
- **Interactive Vinyl Platter**:
  - Real-time rotation synced to playback state and speed multiplier.
  - Drag the platter to **scrub/scratch** through a track or apply finger **braking**.
  - **Vinyl Speed Deck** with analog speed/pitch-linked playback and independent pitch-lock controls.
  - **Optional Motor Inertia** *(off by default as of v1.2.0)*: simulates physical turntable spin-up and spin-down coasting.
- **Track Artwork Mode**: Swap the spinning vinyl platter for a crisp, full-bleed square album artwork card with subtle elevation and play-state scaling.
- **Wavy Playback Scrubber**: Material 3 Expressive animated waveform seek bar.
- **Persistent Session Resume**: Automatically remembers the last played track and exact playback position across app restarts.
- **Clean Task-Removal Lifecycle**: Swiping Hummer away from the Recent Apps menu immediately stops playback, saves the current track and position, and closes the background playback service cleanly.
- **Zero White-Flash Dark Mode**: Seamless dark and light Material You theme transitions without white flashes when switching pages.

### Landscape Cassette Deck
- Automatically switches to a full-screen, edge-to-edge **HUMMER Stereo Cassette Deck** when rotated to landscape.
- Features animated tape reels whose spool sizes shift proportionally with track progress, a live 3-band LED VU meter, tactile transport buttons, and clickable Artist/Album cassette labels.

### FLAC Lyrics Engine
- **Smart Multi-Encoding Support**: Automatically decodes embedded FLAC Vorbis comments (`LYRICS`, `SYNCEDLYRICS`, `UNSYNCEDLYRICS`) and sidecar `.lrc` / `.ttml` files across UTF-8, UTF-16, and Windows-1252.
- **Clean Display**: Strips leaked voice/agent tags (such as `v1:`, `v2:`, `bg:`, and timing artifacts) before rendering.
- **Word-by-Word Highlighting & Magnification**: Supports Enhanced LRC (`<mm:ss.xx>`) and TTML word timings, enlarging and illuminating each active word in real time.
- **Progressive 3-Dot Instrumental Pause Countdown**: Detects musical interludes between lyric lines and displays three dots that brighten sequentially (1 → 2 → 3) leading into the next vocal line.
- **Smooth Zero-Snap Scrolling**: Smoothly animates scale, glow, and centered scroll alignment without jolting or snapping back after a line finishes.
- **Full-Screen Lyrics Mode**: Expand the lyrics view to full screen with playback controls and tap-to-seek on any lyric line.

### Adaptive Haptic Engine & Pre-Analysis
- **Real-Time 3-Band Audio Analysis**: Measures sub-bass, mid-range, and high-frequency energy bursts directly from the audio stream in real time.
- **Adaptive Actuator Support**:
  - Automatically detects flagship X-axis Linear Resonant Actuators (LRA) — including Pixel, Samsung, and Xiaomi HyperOS devices — for crisp, frequency-sculpted HD haptics.
  - Graceful fallback to amplitude-modulated / ERM vibration profiles on devices without HD LRA primitives.
  - Fine-grained customization for intensity, frequency band emphasis, beat sensitivity, and mode.
- **Optional Offline Pre-Analysis**: Pre-computes beat/energy maps for smoother, lower-latency haptic response, with opt-out toggles and one-tap cache clearing in **Labs**.
- **First-Launch Compatibility Check**: Evaluates device vibration hardware on first launch and provides tailored haptic guidance.

### Sound Shaping & Listening Tools
- **Hardware Multi-Band Equalizer & Bass Boost**:
  - Connects directly to Android's native hardware Equalizer and Bass Boost audio effects.
  - Includes built-in presets (*Flat, Bass Boost, Vocal, Treble, Rock, Pop*) plus per-band dB sliders and a dedicated Bass Boost strength control.
  - All EQ settings persist automatically across sessions.
- **Sleep Timer**:
  - Countdown presets (5, 10, 15, 30, 45, 60 min), custom durations, and an **End of Current Track** option.
  - Displays live remaining time inside the player and pauses playback cleanly when the timer expires.
- **Up Next Queue**:
  - **Play Next** and **Add to Queue** actions available from any song's menu.
  - Interactive Up Next sheet to jump to queued tracks, remove individual songs, or clear the queue.
- **Crossfade & Experimental AutoMix**:
  - Smooth dual-deck equal-power **Crossfade** (`1–12s`) that overlaps outgoing tails with incoming tracks without volume dips.
  - **Experimental AutoMix** *(Labs)* analyzes track intros/outros to trim dead silence, adapt overlap duration to musical energy, and subtly match tempos when tracks share compatible BPMs.
- **Uncluttered Hamburger Menu**: Consolidates Equalizer, Crossfade / AutoMix, Sleep Timer, Queue, Haptic Settings, Track Artwork / Vinyl toggle, Motor Inertia, Library, Labs, and Release Notes into one clean menu.

### Smart Music Library & Collaboration Parsing
- **Flexible Storage Access**: Pick any music folder via Android's **Storage Access Framework** (with an optional *Include Subfolders* toggle) or scan your device library via **MediaStore** during first-run setup.
- **Four Icon-Driven Library Tabs**: **Songs**, **Albums**, **Artists**, and **Playlists**, complete with cached embedded album and artist artwork across every view.
- **A–Z Alphabet Fast Scroller**: Right-edge vertical drag slider with a floating letter indicator bubble for instant navigation across large libraries.
- **Smart Collaboration & Multi-Artist Parsing**:
  - Automatically distinguishes solo artists from collaborations (`feat.`, `ft.`, `&`, `x`, `,`, `;`, `/`) while preserving canonical group names (e.g., *Daft Punk*, *Simon & Garfunkel*, *Tyler, The Creator*).
  - Prevents collaboration credits from creating duplicate standalone artists.
  - Provides **All / Solo / Collabs** filters and grouped Solo vs. Collaboration sections inside each Artist's page.
- **Clickable Player Metadata**: Tap the **Artist** or **Album** name on either the portrait player or landscape cassette deck to jump straight to that Artist or Album in the Library.

- **Original Album Track Order**: Albums preserve their intended disc and track sequence (`discNumber` → `trackNumber`, with filename fallback) instead of sorting songs alphabetically.

### Labs & In-App Release Notes
- **Labs**: Enable **Experimental AutoMix**, adjust **Crossfade Length**, toggle *Show Technical Details* and *Better Visuals* animated track transitions, manage Haptic Pre-Analysis caching, and run Device Capability checks.
- **Automatic Version Changelog**: Automatically shows a "What's New" dialog once after every app update, and can be reopened anytime from the menu.

---

## Installation

1. Go to the **[Releases](../../releases)** page of this repository and download the latest `Hummer` `.apk` file.
2. Open the downloaded APK on your Android device *(enable **Install unknown apps** for your browser or file manager if prompted)*.
3. Launch **Hummer** and complete the quick first-run setup:
   - Choose a specific local music folder (recommended for organized FLAC libraries) or grant MediaStore audio access.
   - Allow notifications so lock-screen and notification shade playback controls work properly.
4. Enjoy your music!

---

## Requirements, Formats & Permissions

### System Requirements
- **OS**: Android 12 (API 31) or higher
- **Recommended Hardware**: Any Android phone with an X-axis Linear Resonant Actuator (LRA) for full HD audio-reactive haptics *(standard vibration motors are also supported via adaptive fallback)*
- **Offline-First**: Works 100% locally — no accounts, no cloud sync, no internet permission required

### Supported Formats
- **Audio**: FLAC (lossless with full `STREAMINFO` & Vorbis tag inspection), MP3, AAC/M4A, OGG/Opus, WAV, and other formats supported by Android Media3
- **Lyrics**: Embedded FLAC Vorbis comments (`LYRICS`, `SYNCEDLYRICS`, `UNSYNCEDLYRICS`), standard `.lrc`, Enhanced word-timed `.lrc`, and `.ttml`

### Android Permissions

| Permission | Purpose |
| :--- | :--- |
| `READ_MEDIA_AUDIO` *(Android 13+)* | Scan and play local audio files via MediaStore |
| `READ_EXTERNAL_STORAGE` *(Android 12)* | Local audio file access on Android 12 (API 31–32) |
| `VIBRATE` | Drive real-time audio-reactive LRA / ERM haptics |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep lossless audio playing reliably in the background |
| `POST_NOTIFICATIONS` | Display media playback notification controls on Android 13+ |

---

## Changelog

### `v1.42` (`versionCode = 8`) — *Performance & Polish Update*
- **Low-End Hardware & Library Speed Overhaul**: Re-engineered the Library pipeline for smooth scrolling on budget devices—bounded 2-worker thumbnail decode queue with in-flight deduplication and a persistent disk thumbnail cache, shared album-level thumbnail reuse, fast `RGB_565` artwork-only FLAC parsing, pre-compiled and memoized artist collaboration parsing, lazy per-tab album/artist grouping, flattened list cards with deferred track menus, Compose `contentType` slot reuse across every list and sheet, and a layout-phase zero-recomposition A–Z fast scroller.
- **Smoother Playback & Lower Background Overhead**: Isolated high-frequency (`40–80 Hz`) audio/haptic DSP flows strictly inside active player views so browsing the Library never recomposes during playback, stopped wavy scrubber & cassette reel frame loops when paused, reused native `Path` buffers, and switched release APKs to R8-optimized non-debuggable builds.
- **Minimalist In-App Volume Bar**: Overrides Android's default system volume panel while Hummer is active with a sleek floating top pill triggered by hardware volume keys, supporting tap/drag fine volume adjustments and tap-to-mute.

### `v1.41` (`versionCode = 7`) — *General Fixes and Improvements*
- **Full Interactive Lyrics Card on Scroll**: Replaced the compact scroll-down lyrics peek card with Hummer's full interactive `FlacLyricsView`—bringing live word-by-word glow, progressive 3-dot instrumental countdowns, tap-to-seek, and one-tap full-screen expansion directly below the main controls.
- **Redesigned Landscape Cassette Mode**: Rebuilt the landscape Walkman deck with an anodized obsidian-graphite chassis, corner-screwed cassette shell, dynamic left-to-right coiled tape packs, twin machined 6-tooth hubs, lower guide rollers, optical tape gauge, dual-channel L/R 18-segment LED VU meter, recessed OLED timecode display, quick Like & Lyrics buttons, and a 1-tap `1×` speed reset.
- **Cleaner Main Player Controls**: Removed the `Switch to vinyl` pill from the portrait player to keep the stage focused (Vinyl Platter remains accessible anytime from the hamburger menu).
- **General Fixes & Improvements**: Smoother nested scrolling, cleaner visual hierarchy, and refined landscape deck controls.

### `v1.4.0` (`versionCode = 6`) — *Expressive Flow Update*
- **Expressive Portrait Player Layout**: Refreshed portrait layout with a clean top bar (no redundant app/haptic header labels), prominent artwork with a live synced lyric teaser underneath, `Switch to vinyl` & `Couple next` pills, morphing Like toggle, live connected audio output indicator, and a peeking Material You **Lyrics** card that scrolls smoothly into the **Vinyl Speed & Pitch Deck**.
- **3-Zone Tablet UI**: Tablets and large unfolded displays automatically switch to Hummer's 3-zone desktop-inspired workspace with a persistent navigation sidebar, split Now Playing stage (Album Artwork, Vinyl Turntable, or Cassette Deck + Live Lyrics), and persistent bottom transport & audio tools bar.
- **Liked Songs**: Favorite tracks from the player or library, filter by **Liked** on the Songs tab, and jump into your pinned **Liked Songs** smart playlist in Playlists.
- **Coupled Songs (Shuffle-Safe & Loop-Free)**: Couple any song to always trigger a chosen next song immediately after it—even in Shuffle mode and live in your active Up Next queue—with automatic cycle and self-coupling prevention.

### `v1.35` (`versionCode = 5`) — *Experience Update*
- **Crossfade & Experimental AutoMix**: Smooth dual-deck equal-power **Crossfade** (`1–12s`) plus **Experimental AutoMix** in Labs for silence trimming, energy-aware dynamic overlaps, and subtle BPM tempo matching.
- **Original Album Track Order**: Albums now follow their intended disc and track sequence (reading FLAC Vorbis, MediaStore, and ID3 tags with filename fallback) and display track numbers in album view.
- **Developer Options → Labs**: Renamed Developer Options to **Labs**, consolidating Experimental AutoMix, Crossfade tuning, Technical Details, Better Visuals, and Haptic Pre-Analysis.

### `v1.3.0` (`versionCode = 4`) — *Intuition Update*
- **Artwork View Default & 2D Swipe Gestures**: Album Artwork is now the default stage view (Vinyl Platter remains toggleable from the menu). Swipe left/right on Artwork or Lyrics to skip tracks, and swipe up/down to flip seamlessly between Artwork and Lyrics.
- **Friendly Audio Quality Tiers & Technical Details Toggle**: Audio quality is shown as **Low**, **Medium**, **High**, **Lossless** (16-bit), **Lossless+** (24-bit), and **Hi-Res Master** (24-bit, 1820+ kbps), with a **Show Technical Details** toggle in Labs to inspect exact codec, bit depth, sample rate (kHz), bitrate (kbps), LRA/ERM, RPM/Hz, and FLAC Vorbis tags.
- **Persistent Library Index & Reliable Resume**: Keeps your indexed library cached across restarts with automatic background syncing and reliably restores your last played track and position.

### `v1.2.0` (`versionCode = 3`) — *Immersion Update 1*
- **Full-Screen Lyrics, Word-by-Word Glow & Pause Dots**: Expand lyrics to full screen, smooth zero-snap line transitions, enlarged word-by-word highlighting on supported FLAC files, and progressive 3-dot instrumental pause countdowns.
- **Equalizer, Bass Boost & Sleep Timer**: Multi-band hardware Equalizer with presets and Bass Boost, plus a Sleep Timer with countdown and pause-after-track modes.
- **Up Next Queue & Track Artwork Mode**: *Play Next* and *Add to Queue* song actions, interactive Up Next queue sheet, and toggleable full Track Artwork Mode in place of the vinyl platter.
- **Smart Collaborations, Clickable Metadata & Inertia Default**: Tap any Artist or Album on the player to navigate straight to it, filter Solo vs. Collaboration tracks without duplicate collab artists, and Motor Inertia off by default.
- **Session Persistence & Clean Shutdown**: Remembers last played track and position across app restarts; stops playback cleanly when swiped away from Recent Apps.
- **Custom Hummer Adaptive Icon**: Vector adaptive icon with Material You monochrome layer and multi-density launcher assets.

### `v1.1.0` (`versionCode = 2`) — *Cleaner Lyrics, Faster Library & Full-Screen Deck*
- Stripped leaked lyric tags (`v1:`, `v2:`, `bg:`) and added smooth scale/glow line animations.
- Fixed album & artist artwork in Library views and added the right-edge A–Z alphabetical fast-scroll slider.
- Moved upper player controls into a single hamburger menu, rebranded to **Hummer** (`cz.danielkr.hummer`), and made the landscape deck edge-to-edge.
- Fixed dark-mode white flashes on page transitions and improved flagship X-axis LRA haptic detection.
- Added automatic per-update in-app changelog dialog.

### `v1.0` (`versionCode = 1`) — *Initial Release*
- Bit-accurate FLAC playback, interactive vinyl turntable, beat- and tone-reactive haptics, wavy playback bar, and Developer Options.

---

## Credits & Acknowledgments

- **Creator & Lead Developer**: Daniel (`cz.danielkr.hummer`)
- **Official Tester**: **Alex Trần • Also Creator Of ShineOs** — Huge thank you for real-device testing, catching edge-case bugs, and providing invaluable feedback that helped shape Hummer and *Immersion Update 1*!
- **Built With**: [Jetpack Compose](https://developer.android.com/jetpack/compose), [Material 3](https://m3.material.io/), and [AndroidX Media3](https://developer.android.com/media/media3).

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see the [LICENSE](LICENSE) file for full details.
