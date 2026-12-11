package com.example.myapplication.data

import androidx.compose.runtime.Immutable

@Immutable
data class ChangelogEntry(
    val title: String,
    val detail: String
)

@Immutable
data class AppReleaseNotes(
    val versionCode: Int,
    val versionName: String,
    val headline: String,
    val entries: List<ChangelogEntry>
)

/**
 * Central release-notes registry displayed automatically once after every app update.
 * Add a new [AppReleaseNotes] entry at the top whenever bumping versionCode/versionName.
 */
object AppChangelog {

    val releases: List<AppReleaseNotes> = listOf(
        AppReleaseNotes(
            versionCode = 5,
            versionName = "1.35",
            headline = "Experience Update",
            entries = listOf(
                ChangelogEntry(
                    title = "Crossfade & Experimental AutoMix",
                    detail = "Blend songs seamlessly with equal-power Crossfade (1–12s) or enable Experimental AutoMix for silence trimming, energy-aware dynamic overlaps, and subtle BPM tempo matching."
                ),
                ChangelogEntry(
                    title = "Original Album Track Order",
                    detail = "Albums now play and display in their original intended disc and tracklist order (with track numbers shown in album view) instead of sorting songs alphabetically."
                ),
                ChangelogEntry(
                    title = "Developer Options Is Now Labs",
                    detail = "Developer Settings has been renamed to Labs, bringing Experimental AutoMix, Crossfade tuning, Technical Details, Better Visuals, and Haptic Pre-Analysis into one clean home."
                )
            )
        ),
        AppReleaseNotes(
            versionCode = 4,
            versionName = "1.3.0",
            headline = "Intuition Update",
            entries = listOf(
                ChangelogEntry(
                    title = "Artwork View Default & 2D Swipe Gestures",
                    detail = "Album Artwork is now the default view (Vinyl Platter remains one tap away in the menu). Swipe left or right on Artwork or Lyrics to switch tracks, and swipe up or down to flip smoothly between Artwork and Lyrics."
                ),
                ChangelogEntry(
                    title = "Friendly Quality Tiers & Technical Details Toggle",
                    detail = "Clear everyday quality labels (Low, Medium, High, Lossless, Lossless+, Hi-Res Master) with a Show Technical Details toggle to inspect exact bit depth, sample rate, and bitrate."
                ),
                ChangelogEntry(
                    title = "Persistent Library Index & Reliable Resume",
                    detail = "Keeps your indexed library cached across restarts with automatic background syncing and reliably restores your last played track and position."
                ),
                ChangelogEntry(
                    title = "Guided App Tour & New Hummer Icon",
                    detail = "First-run setup opens with an interactive App Tour, paired with Hummer's refreshed forest-green & mint adaptive icon."
                )
            )
        ),
        AppReleaseNotes(
            versionCode = 3,
            versionName = "1.2.0",
            headline = "Immersion Update 1",
            entries = listOf(
                ChangelogEntry(
                    title = "Full-Screen Lyrics, Word-by-Word Glow & Pause Dots",
                    detail = "Expand lyrics to full screen, enjoy smooth zero-snap line transitions, enlarged word-by-word highlighting on supported FLAC files, and progressive 3-dot instrumental pause countdowns."
                ),
                ChangelogEntry(
                    title = "Equalizer, Bass Boost & Sleep Timer",
                    detail = "Tune your sound with a multi-band hardware Equalizer, presets, and Bass Boost, or drift off with a Sleep Timer supporting countdowns and pause-after-track."
                ),
                ChangelogEntry(
                    title = "Up Next Queue & Track Artwork Mode",
                    detail = "Use Play Next and Add to Queue from any song menu, manage upcoming tracks in the Up Next sheet, or swap the vinyl platter for full album artwork."
                ),
                ChangelogEntry(
                    title = "Smart Collaborations, Clickable Metadata & Inertia Default",
                    detail = "Tap any Artist or Album on the player to jump straight to it, browse Solo vs Collaboration tracks without duplicate collab artists, and enjoy Motor Inertia off by default."
                )
            )
        ),
        AppReleaseNotes(
            versionCode = 2,
            versionName = "1.1.0",
            headline = "Cleaner Lyrics, Faster Library & Full-Screen Deck",
            entries = listOf(
                ChangelogEntry(
                    title = "Cleaner FLAC Lyrics & Smooth Line Motion",
                    detail = "Strips leaked voice/agent tags like v1:, v2:, and bg: and smoothly animates scale, glow, and centered scrolling as each lyric line plays."
                ),
                ChangelogEntry(
                    title = "Library Artwork & Alphabetical Fast-Scroll Slider",
                    detail = "Displays embedded album & artist artwork across Songs, Albums, and Artists, plus a right-edge slider with a floating A–Z letter bubble."
                ),
                ChangelogEntry(
                    title = "Uncluttered Hamburger Menu & Full-Screen Landscape Deck",
                    detail = "Moved upper menu controls into a single hamburger menu, replaced the landscape header with HUMMER, and removed outer borders for edge-to-edge playback."
                ),
                ChangelogEntry(
                    title = "Dark Mode Flash Fix & Flagship LRA Support",
                    detail = "Eliminated white screen flashes during dark-mode page transitions and improved X-axis LRA haptic detection."
                )
            )
        ),
        AppReleaseNotes(
            versionCode = 1,
            versionName = "1.0",
            headline = "Initial Release",
            entries = listOf(
                ChangelogEntry(
                    title = "Lossless Vinyl Turntable & Adaptive Haptics",
                    detail = "Bit-accurate FLAC playback, beat- & tone-reactive haptics, wavy playback bar, and Developer Options."
                )
            )
        )
    )

    fun releaseFor(versionCode: Int, versionName: String): AppReleaseNotes {
        return releases.firstOrNull { it.versionCode == versionCode }
            ?: releases.first().copy(versionCode = versionCode, versionName = versionName)
    }
}
