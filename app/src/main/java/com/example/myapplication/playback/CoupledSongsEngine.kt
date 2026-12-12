package com.example.myapplication.playback

import com.example.myapplication.data.AudioTrack
import kotlin.random.Random

sealed interface CouplingValidation {
    data object Valid : CouplingValidation
    data class Invalid(val reason: String) : CouplingValidation
}

/**
 * Pure, cycle-safe engine for Coupled Songs.
 *
 * A coupling `sourceTrackId -> nextTrackId` guarantees that whenever `sourceTrackId` plays
 * (in sequential mode, shuffle mode, or live Up Next updates), `nextTrackId` plays immediately
 * after it. Self-couplings and multi-hop cycles (e.g. A -> B -> A) are strictly prevented.
 */
object CoupledSongsEngine {

    /**
     * Validates whether adding/updating `sourceTrackId -> nextTrackId` is safe and loop-free.
     */
    fun validateCoupling(
        sourceTrackId: String,
        nextTrackId: String,
        existingCouplings: Map<String, String>
    ): CouplingValidation {
        if (sourceTrackId.isBlank() || nextTrackId.isBlank()) {
            return CouplingValidation.Invalid("Invalid song selection")
        }
        if (sourceTrackId == nextTrackId) {
            return CouplingValidation.Invalid("Cannot couple a song to itself")
        }
        // Check if following existing links starting at nextTrackId eventually reaches sourceTrackId.
        if (hasPath(fromId = nextTrackId, targetId = sourceTrackId, couplings = existingCouplings)) {
            return CouplingValidation.Invalid("This would create a loop between coupled songs")
        }
        return CouplingValidation.Valid
    }

    /**
     * Returns true if adding `sourceTrackId -> nextTrackId` would create a self-loop or cycle.
     */
    fun wouldCreateLoop(
        sourceTrackId: String,
        nextTrackId: String,
        existingCouplings: Map<String, String>
    ): Boolean = validateCoupling(sourceTrackId, nextTrackId, existingCouplings) is CouplingValidation.Invalid

    /**
     * Checks whether `targetId` is reachable by following directed coupling links from `fromId`.
     */
    fun hasPath(
        fromId: String,
        targetId: String,
        couplings: Map<String, String>
    ): Boolean {
        val visited = hashSetOf<String>()
        var cursor: String? = fromId
        while (cursor != null && visited.add(cursor)) {
            if (cursor == targetId) return true
            cursor = couplings[cursor]
        }
        return false
    }

    /**
     * Defensively removes any self-links or cycle-forming edges from a persisted coupling map.
     */
    fun sanitizeCouplings(couplings: Map<String, String>): Map<String, String> {
        val clean = linkedMapOf<String, String>()
        for ((sourceId, nextId) in couplings) {
            if (validateCoupling(sourceId, nextId, clean) is CouplingValidation.Valid) {
                clean[sourceId] = nextId
            }
        }
        return clean
    }

    /**
     * Resolves the full directed coupled suffix after [trackId] (excluding [trackId] itself).
     * For example, if A -> B -> C, calling with A returns [B, C].
     */
    fun resolveCoupledSuffix(
        trackId: String,
        couplings: Map<String, String>,
        allTracksById: Map<String, AudioTrack>
    ): List<AudioTrack> {
        val safeCouplings = sanitizeCouplings(couplings)
        val result = mutableListOf<AudioTrack>()
        val visited = hashSetOf(trackId)
        var nextId = safeCouplings[trackId]
        while (nextId != null && visited.add(nextId)) {
            val nextTrack = allTracksById[nextId] ?: break
            result.add(nextTrack)
            nextId = safeCouplings[nextId]
        }
        return result
    }

    /**
     * Builds an ordered or shuffled playback queue starting at [startTrack] while keeping
     * all coupled song chains intact and immediately consecutive.
     *
     * @return Pair of (finalQueue, startIndex)
     */
    fun buildQueue(
        sourceTracks: List<AudioTrack>,
        startTrack: AudioTrack,
        shuffle: Boolean,
        couplings: Map<String, String>,
        allTracksById: Map<String, AudioTrack>,
        random: Random = Random.Default
    ): Pair<List<AudioTrack>, Int> {
        val safeCouplings = sanitizeCouplings(couplings)
        val trackLookup = LinkedHashMap<String, AudioTrack>(allTracksById.size + sourceTracks.size + 1)
        trackLookup.putAll(allTracksById)
        for (t in sourceTracks) {
            trackLookup.putIfAbsent(t.id, t)
        }
        trackLookup.putIfAbsent(startTrack.id, startTrack)

        val baseList = if (sourceTracks.any { it.id == startTrack.id }) {
            sourceTracks
        } else {
            listOf(startTrack) + sourceTracks
        }

        if (shuffle) {
            val startSuffix = resolveCoupledSuffix(startTrack.id, safeCouplings, trackLookup)
            val startChain = listOf(startTrack) + startSuffix
            val startChainIds = startChain.mapTo(hashSetOf()) { it.id }
            val startSuffixIds = startSuffix.mapTo(hashSetOf()) { it.id }

            val remaining = baseList.filter { it.id !in startChainIds }
            val units = buildAtomicUnits(
                tracks = remaining,
                safeCouplings = safeCouplings,
                trackLookup = trackLookup,
                excludedIds = startSuffixIds
            )
            val shuffledUnits = units.shuffled(random)
            val finalQueue = buildList(startChain.size + remaining.size) {
                addAll(startChain)
                for (unit in shuffledUnits) {
                    addAll(unit)
                }
            }
            return finalQueue to 0
        }

        // Sequential mode: preserve natural order, moving coupled targets right behind their source.
        val presentIds = baseList.mapTo(hashSetOf()) { it.id }
        val pulledTargetIds = hashSetOf<String>()
        for (track in baseList) {
            var cursor: String? = safeCouplings[track.id]
            val visited = hashSetOf(track.id)
            while (cursor != null && visited.add(cursor)) {
                if (cursor in presentIds && cursor != startTrack.id) {
                    pulledTargetIds.add(cursor)
                }
                cursor = safeCouplings[cursor]
            }
        }

        val finalQueue = mutableListOf<AudioTrack>()
        val emittedIds = hashSetOf<String>()
        var startIndex = -1

        for (track in baseList) {
            // Skip tracks that will be emitted immediately after their coupled source,
            // unless the user explicitly tapped this track as the start track.
            if (track.id in pulledTargetIds && track.id != startTrack.id) continue
            if (track.id in emittedIds && track.id != startTrack.id) continue

            if (track.id == startTrack.id && startIndex == -1) {
                startIndex = finalQueue.size
            }
            finalQueue.add(track)
            emittedIds.add(track.id)

            val suffix = resolveCoupledSuffix(track.id, safeCouplings, trackLookup)
            for (coupledTrack in suffix) {
                // Don't drop a coupled follower just because it was already played earlier when startTrack was that follower
                if (coupledTrack.id !in emittedIds || coupledTrack.id == startTrack.id) {
                    finalQueue.add(coupledTrack)
                    emittedIds.add(coupledTrack.id)
                }
            }
        }

        if (startIndex == -1) {
            startIndex = finalQueue.indexOfFirst { it.id == startTrack.id }.coerceAtLeast(0)
        }
        return finalQueue to startIndex
    }

    /**
     * Reconciles the upcoming tail (indices after [currentIndex]) of an already-playing queue
     * so newly created, edited, or existing couplings take effect immediately in the current
     * Up Next queue without restarting or interrupting the currently playing song.
     */
    fun buildReconciledUpcoming(
        currentTrack: AudioTrack,
        upcomingTracks: List<AudioTrack>,
        couplings: Map<String, String>,
        allTracksById: Map<String, AudioTrack>
    ): List<AudioTrack> {
        val safeCouplings = sanitizeCouplings(couplings)
        val trackLookup = LinkedHashMap<String, AudioTrack>(allTracksById.size + upcomingTracks.size + 1)
        trackLookup.putAll(allTracksById)
        for (t in upcomingTracks) {
            trackLookup.putIfAbsent(t.id, t)
        }
        trackLookup.putIfAbsent(currentTrack.id, currentTrack)

        // 1. Place currentTrack's coupled suffix immediately at the front of Up Next
        val currentSuffix = resolveCoupledSuffix(currentTrack.id, safeCouplings, trackLookup)
        val suffixIds = currentSuffix.mapTo(hashSetOf()) { it.id }

        // 2. Remove duplicates of currentSuffix from the remaining upcoming list
        val remaining = upcomingTracks.filter { it.id !in suffixIds }

        // 3. Keep any remaining coupled pairs in Up Next consecutive too
        // Note: do NOT exclude currentTrack.id here so if a later upcoming song A couples to currentTrack B,
        // B will still play right after A when A comes up in this queue!
        val units = buildAtomicUnits(
            tracks = remaining,
            safeCouplings = safeCouplings,
            trackLookup = trackLookup,
            excludedIds = suffixIds
        )

        return buildList(currentSuffix.size + remaining.size) {
            addAll(currentSuffix)
            for (unit in units) {
                addAll(unit)
            }
        }
    }

    /**
     * Rebuilds upcoming tracks when toggling shuffle ON or OFF during active playback,
     * preserving [currentTrack] and its coupled suffix immediately next.
     */
    fun buildUpcomingForShuffleToggle(
        currentTrack: AudioTrack,
        unshuffledSource: List<AudioTrack>,
        shuffleEnabled: Boolean,
        couplings: Map<String, String>,
        allTracksById: Map<String, AudioTrack>,
        random: Random = Random.Default
    ): List<AudioTrack> {
        val safeCouplings = sanitizeCouplings(couplings)
        val trackLookup = LinkedHashMap<String, AudioTrack>(allTracksById.size + unshuffledSource.size + 1)
        trackLookup.putAll(allTracksById)
        for (t in unshuffledSource) {
            trackLookup.putIfAbsent(t.id, t)
        }
        trackLookup.putIfAbsent(currentTrack.id, currentTrack)

        val currentSuffix = resolveCoupledSuffix(currentTrack.id, safeCouplings, trackLookup)
        val suffixIds = currentSuffix.mapTo(hashSetOf()) { it.id }
        val poolExcludedIds = hashSetOf(currentTrack.id).apply { addAll(suffixIds) }

        if (shuffleEnabled) {
            val pool = unshuffledSource.filter { it.id !in poolExcludedIds }
            val units = buildAtomicUnits(
                tracks = pool,
                safeCouplings = safeCouplings,
                trackLookup = trackLookup,
                excludedIds = suffixIds
            )
            return buildList {
                addAll(currentSuffix)
                units.shuffled(random).forEach { addAll(it) }
            }
        } else {
            val idxInSource = unshuffledSource.indexOfFirst { it.id == currentTrack.id }
            val orderedAfter = if (idxInSource >= 0) {
                unshuffledSource.drop(idxInSource + 1)
            } else {
                unshuffledSource
            }.filter { it.id !in poolExcludedIds }

            val units = buildAtomicUnits(
                tracks = orderedAfter,
                safeCouplings = safeCouplings,
                trackLookup = trackLookup,
                excludedIds = suffixIds
            )
            return buildList {
                addAll(currentSuffix)
                units.forEach { addAll(it) }
            }
        }
    }

    private fun buildAtomicUnits(
        tracks: List<AudioTrack>,
        safeCouplings: Map<String, String>,
        trackLookup: Map<String, AudioTrack>,
        excludedIds: Set<String>
    ): List<List<AudioTrack>> {
        val trackIdsInScope = tracks.mapTo(hashSetOf()) { it.id }
        // Identify tracks that are coupled targets of another track inside this scope
        val hasPredecessorInScope = hashSetOf<String>()
        for (track in tracks) {
            val target = safeCouplings[track.id]
            if (target != null && target in trackIdsInScope) {
                hasPredecessorInScope.add(target)
            }
        }

        val consumed = hashSetOf<String>()
        consumed.addAll(excludedIds)
        val units = mutableListOf<List<AudioTrack>>()

        // First emit all chain heads (preserving original relative order) with their full coupled chains
        for (track in tracks) {
            if (track.id in consumed || track.id in hasPredecessorInScope) continue
            val unit = mutableListOf<AudioTrack>()
            var cursor: AudioTrack? = track
            while (cursor != null && consumed.add(cursor.id)) {
                unit.add(cursor)
                val nextId = safeCouplings[cursor.id]
                cursor = if (nextId != null && nextId !in consumed) trackLookup[nextId] else null
            }
            if (unit.isNotEmpty()) {
                units.add(unit)
            }
        }

        // Defensive fallback for any track not yet consumed (e.g., if a predecessor was outside scope)
        for (track in tracks) {
            if (track.id in consumed) continue
            val unit = mutableListOf<AudioTrack>()
            var cursor: AudioTrack? = track
            while (cursor != null && consumed.add(cursor.id)) {
                unit.add(cursor)
                val nextId = safeCouplings[cursor.id]
                cursor = if (nextId != null && nextId !in consumed) trackLookup[nextId] else null
            }
            if (unit.isNotEmpty()) {
                units.add(unit)
            }
        }

        return units
    }
}
