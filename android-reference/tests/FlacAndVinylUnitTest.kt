package com.example.myapplication

import com.example.myapplication.data.ArtistParser
import com.example.myapplication.data.AudioQualityTier
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.FlacMetadataParser
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.data.TrackSorting
import com.example.myapplication.haptics.BeatType
import com.example.myapplication.playback.AutoMixMath
import com.example.myapplication.playback.ThreeBandBeatToneAnalyzer
import com.example.myapplication.playback.TrackEdgeProfile
import com.example.myapplication.playback.VinylPitchMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.PI
import kotlin.math.sin

class FlacAndVinylUnitTest {

    @Test
    fun vinylPitchIsDirectlyCoupledToSpeed() {
        assertEquals(1.0f, VinylPitchMath.pitchForSpeed(1.0f), 0.0001f)
        assertEquals(1.25f, VinylPitchMath.pitchForSpeed(1.25f), 0.0001f)
        assertEquals(0.0f, VinylPitchMath.semitonesForSpeed(1.0f), 0.001f)
        assertEquals(-12.0f, VinylPitchMath.semitonesForSpeed(0.5f), 0.01f)
        assertEquals(12.0f, VinylPitchMath.semitonesForSpeed(2.0f), 0.01f)
        assertEquals(440f, VinylPitchMath.referenceHzForSpeed(1.0f), 0.01f)
    }

    @Test
    fun parsesFlacStreamInfoAndVorbisSyncedLyrics() {
        val flacBytes = buildSyntheticFlacHeader(
            sampleRateHz = 96_000,
            channels = 2,
            bitDepth = 24,
            totalSamples = 96_000L * 180L, // 3 minutes
            rawComments = listOf(
                "TITLE=Analog Echoes".toByteArray(StandardCharsets.UTF_8),
                "ARTIST=Studio Tape".toByteArray(StandardCharsets.UTF_8),
                "ALBUM=Wax Sessions".toByteArray(StandardCharsets.UTF_8),
                "LYRICS=[00:05.50]First line\n[00:12.25]Second line\n[00:20.00]Third line".toByteArray(StandardCharsets.UTF_8)
            )
        )

        val parsed = FlacMetadataParser.parseStream(ByteArrayInputStream(flacBytes))
        assertTrue(parsed.isFlacStream)
        assertEquals("Analog Echoes", parsed.title)
        assertEquals("Studio Tape", parsed.artist)
        assertEquals("Wax Sessions", parsed.album)

        val info = parsed.technicalInfo
        assertNotNull(info)
        assertEquals(96_000, info!!.sampleRateHz)
        assertEquals(24, info.bitDepth)
        assertEquals(2, info.channels)
        assertEquals(180_000L, info.durationMs)

        val lyrics = parsed.lyrics
        assertNotNull(lyrics)
        assertTrue(lyrics!!.isSynced)
        assertEquals("LYRICS", lyrics.sourceTag)
        assertEquals(3, lyrics.lines.size)
        assertEquals(5_500L, lyrics.lines[0].timestampMs)
        assertEquals("First line", lyrics.lines[0].text)
        assertEquals(12_250L, lyrics.lines[1].timestampMs)
        assertEquals("Second line", lyrics.lines[1].text)
    }

    @Test
    fun decodesUtf16AndStripsLeakedMetadataFromFlacLyrics() {
        val leakedLyrics = "eng||[ti:Leaked Title]\n[ar:Leaked Artist]\nREPLAYGAIN_TRACK_GAIN=-6.42 dB\n" +
            "ENCODER=Lavf60.3.100\n" +
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA\n" +
            "[00:04.20]<00:04.20>Clean <00:04.80>synced <i>line</i>\n" +
            "[00:10.00]Second clean line"

        val utf16WithBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            leakedLyrics.toByteArray(StandardCharsets.UTF_16LE)
        val rawComment = "UNSYNCEDLYRICS:ENG=".toByteArray(StandardCharsets.US_ASCII) + utf16WithBom

        val flacBytes = buildSyntheticFlacHeader(
            sampleRateHz = 44_100,
            channels = 2,
            bitDepth = 16,
            totalSamples = 44_100L * 120L,
            rawComments = listOf(rawComment)
        )

        val parsed = FlacMetadataParser.parseStream(ByteArrayInputStream(flacBytes))
        val lyrics = parsed.lyrics
        assertNotNull(lyrics)
        assertTrue(lyrics!!.isSynced)
        assertEquals(2, lyrics.lines.size)
        assertEquals("Clean synced line", lyrics.lines[0].text)
        assertEquals("Second clean line", lyrics.lines[1].text)
        assertFalse(lyrics.lines.any { it.text.contains("REPLAYGAIN") || it.text.contains("ENCODER") || it.text.contains("eng||") })
    }

    @Test
    fun decodesWindows1252AndStripsBinaryUsltPrefix() {
        val usltPayload = byteArrayOf(0x00, 'e'.code.toByte(), 'n'.code.toByte(), 'g'.code.toByte(), 0x00) +
            "Caf\u00E9 nights\nENCODER=FLAC 1.4.3\nWarm vinyl glow".toByteArray(charset("windows-1252"))

        val decoded = FlacMetadataParser.decodeTextSmart(usltPayload)
        val parsed = FlacMetadataParser.parseLyricsText(decoded, "UNSYNCEDLYRICS")
        assertFalse(parsed.isSynced)
        assertEquals(listOf("Café nights", "Warm vinyl glow"), parsed.lines.map { it.text })
    }

    @Test
    fun stripsVoiceAgentPrefixesLikeV1AndBgFromSyncedLyrics() {
        val raw = """
            [x-itunes-song-id: 123456]
            [re: AppleMusic-TTML]
            [00:05.00] v1: Lead vocal line
            [00:08.50] v2: Second singer harmony
            [00:11.00] v1: bg: [bg: ooh yeah]
            [00:14.20] [v1] Bracketed voice line (bg: softly)
            [00:16.00] v1:
            [00:18.00] agent1: Final clean line
        """.trimIndent()

        val parsed = FlacMetadataParser.parseLyricsText(raw, "SYNCEDLYRICS")
        assertTrue(parsed.isSynced)
        assertEquals(
            listOf(
                "Lead vocal line",
                "Second singer harmony",
                "ooh yeah",
                "Bracketed voice line (softly)",
                "Final clean line"
            ),
            parsed.lines.map { it.text }
        )
    }

    @Test
    fun threeBandAnalyzerDifferentiatesSubBassFromBrightTone() {
        val sampleRate = 44_100
        val analyzer = ThreeBandBeatToneAnalyzer()
        analyzer.configure(sampleRate)

        val frameCount = 2048
        val bassSamples = FloatArray(frameCount) { i ->
            (0.85 * sin(2.0 * PI * 65.0 * i / sampleRate)).toFloat()
        }
        val bassMetrics = analyzer.analyzeMonoSamples(bassSamples, frameCount)
        assertNotNull(bassMetrics)
        assertTrue("Expected strong bass energy", bassMetrics!!.bassEnergy > 0.35f)
        assertEquals(BeatType.SUB_BASS_DROP, bassMetrics.beatType)
        assertTrue("Expected darker tone brightness for 65 Hz sine", bassMetrics.toneBrightness < 0.35f)

        analyzer.reset()
        val highSamples = FloatArray(frameCount) { i ->
            (0.80 * sin(2.0 * PI * 6500.0 * i / sampleRate)).toFloat()
        }
        val highMetrics = analyzer.analyzeMonoSamples(highSamples, frameCount)
        assertNotNull(highMetrics)
        assertTrue("Expected bright tone for 6.5 kHz transient", highMetrics!!.toneBrightness > 0.65f)
        assertTrue("Expected high band to dominate bass", highMetrics.highEnergy > highMetrics.bassEnergy)
    }

    @Test
    fun sortsAndFiltersTracksAcrossParameters() {
        val tracks = listOf(
            AudioTrack("1", "content://test/1", "Zebra", "Beta", "Album B", 300_000L, "audio/mpeg", "z.mp3", false, dateAddedSec = 100L),
            AudioTrack("2", "content://test/2", "Alpha", "Gamma", "Album A", 120_000L, "audio/flac", "a.flac", true, 96_000, 24, 2, dateAddedSec = 300L),
            AudioTrack("3", "content://test/3", "Middle", "Alpha", "Album C", 210_000L, "audio/flac", "m.flac", true, 44_100, 16, 2, dateAddedSec = 200L)
        )

        val byTitleAsc = TrackSorting.sort(tracks, TrackSortOption.TITLE, ascending = true)
        assertEquals(listOf("2", "3", "1"), byTitleAsc.map { it.id })

        val byArtistAsc = TrackSorting.sort(tracks, TrackSortOption.ARTIST, ascending = true)
        assertEquals(listOf("3", "1", "2"), byArtistAsc.map { it.id })

        val byDurationDesc = TrackSorting.sort(tracks, TrackSortOption.DURATION, ascending = false)
        assertEquals(listOf("1", "3", "2"), byDurationDesc.map { it.id })

        val byRecent = TrackSorting.sort(tracks, TrackSortOption.DATE_ADDED, ascending = false)
        assertEquals(listOf("2", "3", "1"), byRecent.map { it.id })

        val byFormat = TrackSorting.sort(tracks, TrackSortOption.FORMAT, ascending = true)
        assertEquals(listOf("2", "3", "1"), byFormat.map { it.id })

        val searchResults = TrackSorting.filterByQuery(tracks, "24-bit")
        assertEquals(listOf("2"), searchResults.map { it.id })
    }

    @Test
    fun parsesEnhancedLrcWordTimingsAndPauseMarkers() {
        val enhancedLrc = """
            [00:10.00]<00:10.00>Spin <00:10.50>the <00:11.00>vinyl <00:11.80>slow
            [00:13.00]
            [00:22.00]<00:22.00>After <00:22.70>the <00:23.10>break
        """.trimIndent()

        val parsed = FlacMetadataParser.parseLyricsText(enhancedLrc, "LYRICS")
        assertTrue(parsed.isSynced)
        assertTrue(parsed.hasWordSync)
        assertEquals(2, parsed.lines.size)

        val firstLine = parsed.lines[0]
        assertEquals("Spin the vinyl slow", firstLine.text)
        assertEquals(13_000L, firstLine.endTimestampMs)
        assertEquals(4, firstLine.words.size)
        assertEquals("Spin", firstLine.words[0].text)
        assertEquals(10_000L, firstLine.words[0].startMs)
        assertEquals(10_500L, firstLine.words[0].endMs)
        assertEquals("slow", firstLine.words[3].text)
        assertEquals(11_800L, firstLine.words[3].startMs)
    }

    @Test
    fun parsesTtmlWordLevelSpans() {
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body>
                <div>
                  <p begin="00:00:05.000" end="00:00:08.500">
                    <span begin="00:00:05.000" end="00:00:06.000">Warm</span>
                    <span begin="00:00:06.100" end="00:00:07.200">analog</span>
                    <span begin="00:00:07.300" end="00:00:08.500">sound</span>
                  </p>
                </div>
              </body>
            </tt>
        """.trimIndent()

        val parsed = FlacMetadataParser.parseLyricsText(ttml, "LYRICS")
        assertTrue(parsed.isSynced)
        assertTrue(parsed.hasWordSync)
        assertEquals(1, parsed.lines.size)
        val line = parsed.lines[0]
        assertEquals(5_000L, line.timestampMs)
        assertEquals(8_500L, line.endTimestampMs)
        assertEquals(listOf("Warm", "analog", "sound"), line.words.map { it.text })
    }

    @Test
    fun splitsCollaborationsWhileProtectingBandsAndDuos() {
        val feat = ArtistParser.extract("Daft Punk feat. Pharrell Williams")
        assertTrue(feat.isCollaboration)
        assertEquals("Daft Punk", feat.primaryArtist)
        assertEquals(listOf("Daft Punk", "Pharrell Williams"), feat.allArtists)

        val multi = ArtistParser.extract("Kendrick Lamar, SZA & Baby Keem")
        assertTrue(multi.isCollaboration)
        assertEquals(listOf("Kendrick Lamar", "SZA", "Baby Keem"), multi.allArtists)

        val duo = ArtistParser.extract("Simon & Garfunkel")
        assertFalse(duo.isCollaboration)
        assertEquals(listOf("Simon & Garfunkel"), duo.allArtists)

        val bandWithThe = ArtistParser.extract("Tom Petty & The Heartbreakers")
        assertFalse(bandWithThe.isCollaboration)
        assertEquals(listOf("Tom Petty & The Heartbreakers"), bandWithThe.allArtists)

        val protectedCollab = ArtistParser.extract("Earth, Wind & Fire feat. The Emotions")
        assertTrue(protectedCollab.isCollaboration)
        assertEquals(listOf("Earth, Wind & Fire", "The Emotions"), protectedCollab.allArtists)

        val acdc = ArtistParser.extract("AC/DC")
        assertFalse(acdc.isCollaboration)
        assertEquals(listOf("AC/DC"), acdc.allArtists)
    }

    @Test
    fun classifiesAudioQualityTiersAndTechnicalBadges() {
        val lowMp3 = AudioTrack("1", "content://t/1", "Low", "A", "Al", 180_000L, "audio/mpeg", "low.mp3", false, bitrateKbps = 128)
        val medMp3 = AudioTrack("2", "content://t/2", "Med", "A", "Al", 180_000L, "audio/mpeg", "med.mp3", false, bitrateKbps = 192)
        val highMp3 = AudioTrack("3", "content://t/3", "High", "A", "Al", 180_000L, "audio/mpeg", "hi.mp3", false, bitrateKbps = 320)
        val lossless16 = AudioTrack("4", "content://t/4", "CD", "A", "Al", 180_000L, "audio/flac", "cd.flac", true, sampleRateHz = 44_100, bitDepth = 16, channels = 2, bitrateKbps = 980)
        val lossless24 = AudioTrack("5", "content://t/5", "24bit", "A", "Al", 180_000L, "audio/flac", "24.flac", true, sampleRateHz = 48_000, bitDepth = 24, channels = 2, bitrateKbps = 1620)
        val master24 = AudioTrack("6", "content://t/6", "Master", "A", "Al", 180_000L, "audio/flac", "m.flac", true, sampleRateHz = 96_000, bitDepth = 24, channels = 2, bitrateKbps = 2840)
        val masterEdge = AudioTrack("7", "content://t/7", "Edge", "A", "Al", 180_000L, "audio/flac", "e.flac", true, sampleRateHz = 48_000, bitDepth = 24, channels = 2, bitrateKbps = 1820)
        val masterNoBitrateHiSr = AudioTrack("8", "content://t/8", "NoBr", "A", "Al", 180_000L, "audio/flac", "nb.flac", true, sampleRateHz = 96_000, bitDepth = 24, channels = 2, bitrateKbps = null)

        assertEquals(AudioQualityTier.LOW, lowMp3.qualityTier)
        assertEquals("Low", lowMp3.displayQualityBadge(showTechnicalDetails = false))
        assertEquals("MP3 · 128 kbps", lowMp3.displayQualityBadge(showTechnicalDetails = true))

        assertEquals(AudioQualityTier.MEDIUM, medMp3.qualityTier)
        assertEquals("Medium", medMp3.displayQualityBadge(showTechnicalDetails = false))

        assertEquals(AudioQualityTier.HIGH, highMp3.qualityTier)
        assertEquals("High", highMp3.displayQualityBadge(showTechnicalDetails = false))
        assertEquals("MP3 · 320 kbps", highMp3.displayQualityBadge(showTechnicalDetails = true))

        assertEquals(AudioQualityTier.LOSSLESS, lossless16.qualityTier)
        assertEquals("Lossless", lossless16.displayQualityBadge(showTechnicalDetails = false))
        assertEquals("FLAC · 16-bit · 44.1 kHz · 980 kbps", lossless16.displayQualityBadge(showTechnicalDetails = true))

        assertEquals(AudioQualityTier.LOSSLESS_PLUS, lossless24.qualityTier)
        assertEquals("Lossless+", lossless24.displayQualityBadge(showTechnicalDetails = false))

        assertEquals(AudioQualityTier.STUDIO_MASTER, master24.qualityTier)
        assertEquals("Hi-Res Master", master24.displayQualityBadge(showTechnicalDetails = false))
        assertEquals("FLAC · 24-bit · 96 kHz · 2840 kbps", master24.displayQualityBadge(showTechnicalDetails = true))

        assertEquals(AudioQualityTier.STUDIO_MASTER, masterEdge.qualityTier)
        assertEquals(AudioQualityTier.STUDIO_MASTER, masterNoBitrateHiSr.qualityTier)

        val matchedByFriendlyTier = TrackSorting.filterByQuery(listOf(lowMp3, lossless16, master24), "Hi-Res Master")
        assertEquals(listOf("6"), matchedByFriendlyTier.map { it.id })
    }

    @Test
    fun computesFlacAudioBitrateExcludingMetadataHeader() {
        val sampleRate = 96_000
        val durationSec = 10L
        val totalSamples = sampleRate * durationSec
        val header = buildSyntheticFlacHeader(
            sampleRateHz = sampleRate,
            channels = 2,
            bitDepth = 24,
            totalSamples = totalSamples,
            rawComments = listOf("TITLE=Master Track".toByteArray(StandardCharsets.UTF_8))
        )
        // 10 seconds at 2400 kbps = 2400 * 1000 * 10 / 8 = 3,000,000 audio bytes
        val audioPayloadBytes = 3_000_000L
        val totalFileBytes = header.size.toLong() + audioPayloadBytes

        val result = FlacMetadataParser.parseStream(
            input = ByteArrayInputStream(header),
            includeArtwork = false,
            totalFileBytes = totalFileBytes
        )

        val info = result.technicalInfo
        assertNotNull(info)
        assertEquals(96_000, info!!.sampleRateHz)
        assertEquals(24, info.bitDepth)
        assertEquals(10_000L, info.durationMs)
        assertEquals(2400, info.bitrateKbps)
    }

    @Test
    fun parsesTrackAndDiscNumbersFromFlacVorbisCommentsAndHelpers() {
        assertEquals(3, TrackSorting.parseTrackOrDiscTag("03/12"))
        assertEquals(2, TrackSorting.parseTrackOrDiscTag("2 of 3"))
        assertNull(TrackSorting.parseTrackOrDiscTag("0"))
        assertNull(TrackSorting.parseTrackOrDiscTag(null))

        assertEquals(1 to 3, TrackSorting.decodeMediaStoreTrackField(1003))
        assertEquals(2 to 11, TrackSorting.decodeMediaStoreTrackField(2011))
        assertEquals(null to 7, TrackSorting.decodeMediaStoreTrackField(7))
        assertEquals(null to null, TrackSorting.decodeMediaStoreTrackField(0))

        assertEquals(2 to 4, TrackSorting.parseFilenameTrackOrder("2-04 - Finale.flac"))
        assertEquals(null to 9, TrackSorting.parseFilenameTrackOrder("09. Interlude.mp3"))
        assertEquals(null to null, TrackSorting.parseFilenameTrackOrder("Untitled.flac"))

        val flacBytes = buildSyntheticFlacHeader(
            sampleRateHz = 44_100,
            channels = 2,
            bitDepth = 16,
            totalSamples = 44_100L * 60L,
            rawComments = listOf(
                "TITLE=Track Three".toByteArray(StandardCharsets.UTF_8),
                "TRACKNUMBER=03/12".toByteArray(StandardCharsets.UTF_8),
                "DISCNUMBER=2/2".toByteArray(StandardCharsets.UTF_8)
            )
        )
        val parsed = FlacMetadataParser.parseStream(ByteArrayInputStream(flacBytes))
        assertEquals(3, parsed.trackNumber)
        assertEquals(2, parsed.discNumber)
    }

    @Test
    fun sortsAlbumTracksInOriginalDiscAndTrackOrderInsteadOfAlphabetically() {
        val tracks = listOf(
            AudioTrack("a", "content://a", "Aardvark", "Band", "LP", 200_000L, "audio/flac", "03 - Aardvark.flac", true, trackNumber = 3, discNumber = 1),
            AudioTrack("b", "content://b", "Zebra Intro", "Band", "LP", 180_000L, "audio/flac", "01 - Zebra Intro.flac", true, trackNumber = 1, discNumber = 1),
            AudioTrack("c", "content://c", "Bonus Track", "Band", "LP", 210_000L, "audio/flac", "Bonus Track.flac", true, trackNumber = null, discNumber = null),
            AudioTrack("d", "content://d", "Disc Two Opener", "Band", "LP", 190_000L, "audio/flac", "2-01 - Disc Two Opener.flac", true, trackNumber = 1, discNumber = 2),
            AudioTrack("e", "content://e", "Middle Song", "Band", "LP", 220_000L, "audio/flac", "02 - Middle Song.flac", true, trackNumber = null, discNumber = null)
        )

        // Expected original release order: D1T1 ("b") -> D1T2 via filename ("e") -> D1T3 ("a") -> D2T1 ("d") -> unnumbered ("c")
        val albumOrdered = TrackSorting.sortAlbumTracks(tracks)
        assertEquals(listOf("b", "e", "a", "d", "c"), albumOrdered.map { it.id })

        val viaSortOption = TrackSorting.sort(tracks, TrackSortOption.ALBUM, ascending = true)
        assertEquals(listOf("b", "e", "a", "d", "c"), viaSortOption.map { it.id })
    }

    @Test
    fun equalPowerCrossfadeMaintainsConstantPowerAndClampsShortTracks() {
        val (startOut, startIn) = AutoMixMath.equalPowerGains(0f)
        assertEquals(1f, startOut, 0.001f)
        assertEquals(0f, startIn, 0.001f)

        val (midOut, midIn) = AutoMixMath.equalPowerGains(0.5f)
        assertEquals(1f, midOut * midOut + midIn * midIn, 0.002f)
        assertEquals(midOut, midIn, 0.001f)

        val (endOut, endIn) = AutoMixMath.equalPowerGains(1f)
        assertEquals(0f, endOut, 0.001f)
        assertEquals(1f, endIn, 0.001f)

        // Normal 3-minute song with 6s crossfade
        val plan = AutoMixMath.computeStandardCrossfadePlan(outgoingDurationMs = 180_000L, crossfadeDurationSec = 6)
        assertNotNull(plan)
        assertEquals(6_000L, plan!!.overlapMs)
        assertEquals(174_000L, plan.triggerPositionMs)
        assertFalse(plan.useAutoMix)

        // Short 10s song requesting 12s crossfade -> safely clamped to 40% (4s)
        val clamped = AutoMixMath.computeStandardCrossfadePlan(outgoingDurationMs = 10_000L, crossfadeDurationSec = 12)
        assertNotNull(clamped)
        assertEquals(4_000L, clamped!!.overlapMs)
        assertEquals(6_000L, clamped.triggerPositionMs)

        // Disabled or very short song -> null
        assertNull(AutoMixMath.computeStandardCrossfadePlan(outgoingDurationMs = 180_000L, crossfadeDurationSec = 0))
        assertNull(AutoMixMath.computeStandardCrossfadePlan(outgoingDurationMs = 4_000L, crossfadeDurationSec = 5))
    }

    @Test
    fun autoMixComputesSilenceTrimmingBpmMatchingAndEnvelopeDetection() {
        // Synthetic 120 BPM pulse envelope at 50ms frame step -> beat every 10 frames (500ms)
        val frameMs = 50f
        val pulseEnvelope = FloatArray(160) { i ->
            when (i % 10) {
                0 -> 0.65f
                1 -> 0.30f
                else -> 0.06f
            }
        }
        val detectedBpm = AutoMixMath.estimateBpmFromEnergyEnvelope(pulseEnvelope, frameMs)
        assertNotNull(detectedBpm)
        assertEquals(120f, detectedBpm!!, 4f)

        // Intro silence detection: 40 silent frames (2000ms) followed by audible music -> ~1880ms (120ms pre-roll)
        val introFrames = FloatArray(80) { i -> if (i < 40) 0.001f else 0.25f }
        val introStart = AutoMixMath.detectIntroAudibleStartMs(introFrames, frameMs)
        assertEquals(1_880L, introStart)

        // Outro silence detection: audible through frame 59 (3000ms into window), silent afterwards
        val outroFrames = FloatArray(100) { i -> if (i < 60) 0.22f else 0.001f }
        val outroEnd = AutoMixMath.detectOutroAudibleEndMs(
            frameEnergies = outroFrames,
            frameDurationMs = frameMs,
            windowStartMs = 170_000L,
            totalDurationMs = 180_000L
        )
        assertEquals(173_350L, outroEnd)

        // AutoMix plan with compatible tempos (120 BPM -> 124 BPM, ratio ~0.9677) and trimmed edges
        val outProfile = TrackEdgeProfile(
            introStartMs = 0L,
            outroTrimMs = 175_000L,
            introRms = 0.16f,
            outroRms = 0.16f,
            introBpm = 120f,
            outroBpm = 120f
        )
        val inProfile = TrackEdgeProfile(
            introStartMs = 2_000L,
            outroTrimMs = 200_000L,
            introRms = 0.15f,
            outroRms = 0.15f,
            introBpm = 124f,
            outroBpm = 124f
        )
        val plan = AutoMixMath.computeAutoMixPlan(
            outgoingDurationMs = 180_000L,
            incomingDurationMs = 200_000L,
            outgoingProfile = outProfile,
            incomingProfile = inProfile,
            preferredCrossfadeSec = 0
        )
        assertNotNull(plan)
        assertTrue(plan!!.useAutoMix)
        assertEquals(2_000L, plan.incomingStartMs)
        assertTrue("Expected tempo ratio ~120/124", plan.initialIncomingTempoRatio in 0.96f..0.98f)
        assertTrue("Expected trigger before trimmed outro", plan.triggerPositionMs < 175_000L)
        assertTrue(plan.label.contains("120 BPM"))
    }

    private fun buildSyntheticFlacHeader(
        sampleRateHz: Int,
        channels: Int,
        bitDepth: Int,
        totalSamples: Long,
        rawComments: List<ByteArray>
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(StandardCharsets.US_ASCII))

        // Block 0: STREAMINFO (not last -> 0x00), length 34
        out.write(0x00)
        out.write(0x00)
        out.write(0x00)
        out.write(34)

        val streamInfo = ByteArray(34)
        val chBits = (channels - 1) and 0x07
        val bpsBits = (bitDepth - 1) and 0x1F
        streamInfo[10] = ((sampleRateHz ushr 12) and 0xFF).toByte()
        streamInfo[11] = ((sampleRateHz ushr 4) and 0xFF).toByte()
        streamInfo[12] = (((sampleRateHz and 0x0F) shl 4) or (chBits shl 1) or ((bpsBits ushr 4) and 0x01)).toByte()
        streamInfo[13] = (((bpsBits and 0x0F) shl 4) or ((totalSamples ushr 32).toInt() and 0x0F)).toByte()
        streamInfo[14] = ((totalSamples ushr 24) and 0xFF).toByte()
        streamInfo[15] = ((totalSamples ushr 16) and 0xFF).toByte()
        streamInfo[16] = ((totalSamples ushr 8) and 0xFF).toByte()
        streamInfo[17] = (totalSamples and 0xFF).toByte()
        out.write(streamInfo)

        // Block 4: VORBIS_COMMENT (isLast -> 0x84)
        val vorbisPayload = ByteArrayOutputStream()
        val vendor = "HummerTest".toByteArray(StandardCharsets.UTF_8)
        writeInt32LE(vorbisPayload, vendor.size)
        vorbisPayload.write(vendor)
        writeInt32LE(vorbisPayload, rawComments.size)
        for (bytes in rawComments) {
            writeInt32LE(vorbisPayload, bytes.size)
            vorbisPayload.write(bytes)
        }
        val payloadBytes = vorbisPayload.toByteArray()
        out.write(0x80 or 4)
        out.write((payloadBytes.size ushr 16) and 0xFF)
        out.write((payloadBytes.size ushr 8) and 0xFF)
        out.write(payloadBytes.size and 0xFF)
        out.write(payloadBytes)

        return out.toByteArray()
    }

    private fun writeInt32LE(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
        out.write((value ushr 16) and 0xFF)
        out.write((value ushr 24) and 0xFF)
    }
}
