package com.example.myapplication

import com.example.myapplication.data.AudioTrack
import com.example.myapplication.playback.CoupledSongsEngine
import com.example.myapplication.playback.CouplingValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CoupledSongsEngineTest {

    private fun track(id: String): AudioTrack = AudioTrack(
        id = id,
        uriString = "content://test/$id",
        title = "Track $id",
        artist = "Artist",
        album = "Album",
        durationMs = 180_000L,
        mimeType = "audio/flac",
        displayName = "$id.flac",
        isFlac = true
    )

    @Test
    fun validateCoupling_rejectsSelfCoupling() {
        val result = CoupledSongsEngine.validateCoupling(
            sourceTrackId = "A",
            nextTrackId = "A",
            existingCouplings = emptyMap()
        )
        assertTrue(result is CouplingValidation.Invalid)
        assertTrue(CoupledSongsEngine.wouldCreateLoop("A", "A", emptyMap()))
    }

    @Test
    fun validateCoupling_rejectsDirectAndMultiHopCycles() {
        val existing = mapOf(
            "A" to "B",
            "B" to "C"
        )
        // Direct back-edge B -> A and C -> B
        assertTrue(CoupledSongsEngine.wouldCreateLoop("B", "A", existing))
        assertTrue(CoupledSongsEngine.wouldCreateLoop("C", "B", existing))
        // Multi-hop cycle C -> A
        assertTrue(CoupledSongsEngine.wouldCreateLoop("C", "A", existing))
        // Valid extensions and re-assignments remain allowed
        assertFalse(CoupledSongsEngine.wouldCreateLoop("C", "D", existing))
        assertFalse(CoupledSongsEngine.wouldCreateLoop("A", "D", existing))
    }

    @Test
    fun sanitizeCouplings_stripsSelfLoopsAndCycles() {
        val corrupted = linkedMapOf(
            "A" to "A",
            "B" to "C",
            "C" to "D",
            "D" to "B",
            "E" to "F"
        )
        val clean = CoupledSongsEngine.sanitizeCouplings(corrupted)
        assertEquals(mapOf("B" to "C", "C" to "D", "E" to "F"), clean)
    }

    @Test
    fun buildQueue_shuffleKeepsCoupledChainsConsecutiveAcrossSeeds() {
        val tracks = listOf("A", "B", "C", "D", "E", "F", "G", "H").map(::track)
        val byId = tracks.associateBy { it.id }
        val couplings = mapOf(
            "A" to "B",
            "B" to "C",
            "E" to "F"
        )

        for (seed in 1..50) {
            val (queue, startIndex) = CoupledSongsEngine.buildQueue(
                sourceTracks = tracks,
                startTrack = byId.getValue("D"),
                shuffle = true,
                couplings = couplings,
                allTracksById = byId,
                random = Random(seed)
            )
            val ids = queue.map { it.id }
            assertEquals(0, startIndex)
            assertEquals("D", ids.first())
            assertEquals(tracks.size, ids.size)
            assertEquals(tracks.size, ids.toSet().size)

            // Verify A -> B -> C is always consecutive
            val idxA = ids.indexOf("A")
            assertEquals("B", ids[idxA + 1])
            assertEquals("C", ids[idxA + 2])

            // Verify E -> F is always consecutive
            val idxE = ids.indexOf("E")
            assertEquals("F", ids[idxE + 1])
        }
    }

    @Test
    fun buildQueue_shuffleStartingOnCoupledSourcePlaysFollowUpImmediately() {
        val tracks = listOf("A", "B", "C", "D", "E").map(::track)
        val byId = tracks.associateBy { it.id }
        val couplings = mapOf("A" to "E")

        for (seed in 1..20) {
            val (queue, startIndex) = CoupledSongsEngine.buildQueue(
                sourceTracks = tracks,
                startTrack = byId.getValue("A"),
                shuffle = true,
                couplings = couplings,
                allTracksById = byId,
                random = Random(seed)
            )
            val ids = queue.map { it.id }
            assertEquals(0, startIndex)
            assertEquals(listOf("A", "E"), ids.take(2))
            assertEquals(tracks.size, ids.toSet().size)
        }
    }

    @Test
    fun buildQueue_sequentialPullsCoupledTargetRightAfterSource() {
        val tracks = listOf("A", "B", "C", "D", "E").map(::track)
        val byId = tracks.associateBy { it.id }
        val couplings = mapOf("B" to "E")

        val (queue, startIndex) = CoupledSongsEngine.buildQueue(
            sourceTracks = tracks,
            startTrack = byId.getValue("A"),
            shuffle = false,
            couplings = couplings,
            allTracksById = byId
        )
        assertEquals(0, startIndex)
        assertEquals(listOf("A", "B", "E", "C", "D"), queue.map { it.id })
    }

    @Test
    fun buildReconciledUpcoming_appliesLiveCouplingForCurrentTrackWithoutDuplicates() {
        val tracks = listOf("A", "B", "C", "D", "E").map(::track)
        val byId = tracks.associateBy { it.id }

        // Currently playing A; Up Next was [B, C, D, E]; user couples A -> D
        val upcoming = CoupledSongsEngine.buildReconciledUpcoming(
            currentTrack = byId.getValue("A"),
            upcomingTracks = listOf("B", "C", "D", "E").map(byId::getValue),
            couplings = mapOf("A" to "D"),
            allTracksById = byId
        )
        assertEquals(listOf("D", "B", "C", "E"), upcoming.map { it.id })
    }

    @Test
    fun buildReconciledUpcoming_preservesLaterCouplingTargetingCurrentTrack() {
        val tracks = listOf("A", "B", "C", "D").map(::track)
        val byId = tracks.associateBy { it.id }

        // Currently playing B; later in Up Next we have [C, A, D]; user coupled A -> B.
        // When A eventually plays in this queue, B must still follow A.
        val upcoming = CoupledSongsEngine.buildReconciledUpcoming(
            currentTrack = byId.getValue("B"),
            upcomingTracks = listOf("C", "A", "D").map(byId::getValue),
            couplings = mapOf("A" to "B"),
            allTracksById = byId
        )
        assertEquals(listOf("C", "A", "B", "D"), upcoming.map { it.id })
    }

    @Test
    fun buildUpcomingForShuffleToggle_keepsCurrentSuffixNextAndChainsIntact() {
        val tracks = listOf("A", "B", "C", "D", "E", "F").map(::track)
        val byId = tracks.associateBy { it.id }
        val couplings = mapOf("A" to "F", "C" to "D")

        // Toggle Shuffle ON while playing A
        for (seed in 1..20) {
            val shuffledUpcoming = CoupledSongsEngine.buildUpcomingForShuffleToggle(
                currentTrack = byId.getValue("A"),
                unshuffledSource = tracks,
                shuffleEnabled = true,
                couplings = couplings,
                allTracksById = byId,
                random = Random(seed)
            ).map { it.id }

            assertEquals("F", shuffledUpcoming.first())
            val idxC = shuffledUpcoming.indexOf("C")
            assertEquals("D", shuffledUpcoming[idxC + 1])
            assertEquals(5, shuffledUpcoming.size)
        }

        // Toggle Shuffle OFF while playing A
        val sequentialUpcoming = CoupledSongsEngine.buildUpcomingForShuffleToggle(
            currentTrack = byId.getValue("A"),
            unshuffledSource = tracks,
            shuffleEnabled = false,
            couplings = couplings,
            allTracksById = byId
        ).map { it.id }
        assertEquals(listOf("F", "B", "C", "D", "E"), sequentialUpcoming)
    }
}
