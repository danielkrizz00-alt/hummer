package com.example.myapplication.data

import java.util.concurrent.ConcurrentHashMap

data class ParsedArtists(
    val primaryArtist: String,
    val allArtists: List<String>,
    val collaborators: List<String>,
    val isCollaboration: Boolean
)

/**
 * Splits multi-artist metadata strings (e.g., "Daft Punk feat. Pharrell Williams",
 * "Kendrick Lamar, SZA", "Calvin Harris & Dua Lipa", "A; B / C") into individual
 * canonical artist entries while protecting well-known duo/band names that contain
 * punctuation such as '&', ',', '+', or '/'.
 *
 * Pre-compiles all entity regexes once and memoizes parsed results for O(1) lookups
 * during Library scrolling and grouping.
 */
object ArtistParser {

    private const val MAX_CACHE_ENTRIES = 2048

    private val protectedEntities = listOf(
        "AC/DC",
        "Tyler, The Creator",
        "Earth, Wind & Fire",
        "Crosby, Stills & Nash",
        "Crosby, Stills, Nash & Young",
        "Emerson, Lake & Palmer",
        "Blood, Sweat & Tears",
        "Peter, Paul & Mary",
        "Simon & Garfunkel",
        "Hall & Oates",
        "Daryl Hall & John Oates",
        "Florence + The Machine",
        "Above & Beyond",
        "Mumford & Sons",
        "Brooks & Dunn",
        "Kool & The Gang",
        "Sly & The Family Stone",
        "Ike & Tina Turner",
        "Sonny & Cher",
        "Echo & The Bunnymen",
        "Belle & Sebastian",
        "She & Him",
        "Angus & Julia Stone",
        "Matt & Kim",
        "Chase & Status",
        "KC & The Sunshine Band",
        "Captain & Tennille",
        "Peaches & Herb",
        "Ashford & Simpson",
        "Sam & Dave",
        "Tears for Fears",
        "Guns N' Roses",
        "Portugal. The Man",
        "RÜFÜS DU SOL",
        "Dan + Shay",
        "blink-182",
        "A\$AP Rocky",
        "A\$AP Ferg"
    )

    private val protectedExactMap: Map<String, String> =
        protectedEntities.associateBy { it.lowercase() }

    private data class ProtectedPattern(
        val token: String,
        val entity: String,
        val regex: Regex
    )

    // Pre-compiled once instead of compiling 38 Regex objects on every extract() call
    private val protectedPatterns: List<ProtectedPattern> =
        protectedEntities.mapIndexed { idx, entity ->
            ProtectedPattern(
                token = "HUMMERENTITY${idx}TOKEN",
                entity = entity,
                regex = Regex("(?i)\\b${Regex.escape(entity)}\\b")
            )
        }

    // Matches explicit collaboration markers like feat., ft., featuring, with, vs., versus
    // Requires a word boundary + separator before the keyword so names like "Daft Punk" or "Swift" are never split.
    private val featPrefixRegex = Regex(
        """(?i)(?:\s*\(\s*|\s*\[\s*|\s+)(?:feat\.?|ft\.?|featuring|with|vs\.?|versus)\s+([^)\]]+)(?:\)|\])?"""
    )

    // Delimiters separating artists in standard tags (semicolon, slash, comma, ampersand, x/×, plus)
    private val delimiterRegex = Regex(
        """\s*(?:;|/|,\s*|\s+&\s+|\s+×\s+|\s+[xX]\s+|\s+\+\s+)\s*"""
    )

    // Heuristic for "<Name> & The <Band>" (e.g. "Tom Petty & The Heartbreakers")
    private val bandAndTheRegex = Regex(
        """(?i)^.+?\s+(?:&|\+|and)\s+the\s+.+$"""
    )

    private val multiSpaceRegex = Regex("\\s+")

    private val unknownArtistResult = ParsedArtists(
        primaryArtist = "Unknown Artist",
        allArtists = listOf("Unknown Artist"),
        collaborators = emptyList(),
        isCollaboration = false
    )

    private val parseCache = ConcurrentHashMap<String, ParsedArtists>(256)

    fun extract(rawArtist: String?): ParsedArtists {
        val cleaned = rawArtist?.trim().orEmpty()
        if (cleaned.isBlank() || cleaned.equals("Unknown Artist", ignoreCase = true)) {
            return unknownArtistResult
        }

        parseCache[cleaned]?.let { return it }

        val computed = computeExtract(cleaned)
        if (parseCache.size >= MAX_CACHE_ENTRIES) {
            parseCache.clear()
        }
        parseCache[cleaned] = computed
        return computed
    }

    private fun computeExtract(cleaned: String): ParsedArtists {
        // Fast path: whole string is a known protected band/duo or "<Name> & The <Band>"
        val exactProtected = protectedExactMap[cleaned.lowercase()]
        if (exactProtected != null) {
            return ParsedArtists(
                primaryArtist = exactProtected,
                allArtists = listOf(exactProtected),
                collaborators = emptyList(),
                isCollaboration = false
            )
        }

        // Fast path: plain single artist name with no collaboration markers or delimiters
        val mightHaveSpecialDelimiter = cleaned.indexOfAny(charArrayOf(',', ';', '/', '&', '+', '×', '(', '[')) >= 0 ||
            cleaned.contains("feat", ignoreCase = true) ||
            cleaned.contains("ft.", ignoreCase = true) ||
            cleaned.contains(" with ", ignoreCase = true) ||
            cleaned.contains(" vs", ignoreCase = true) ||
            cleaned.contains(" x ", ignoreCase = true)
        if (!mightHaveSpecialDelimiter) {
            return ParsedArtists(
                primaryArtist = cleaned,
                allArtists = listOf(cleaned),
                collaborators = emptyList(),
                isCollaboration = false
            )
        }

        if (!cleaned.contains("feat", ignoreCase = true) &&
            !cleaned.contains("ft.", ignoreCase = true) &&
            !cleaned.contains(";") &&
            bandAndTheRegex.matches(cleaned)
        ) {
            return ParsedArtists(
                primaryArtist = cleaned,
                allArtists = listOf(cleaned),
                collaborators = emptyList(),
                isCollaboration = false
            )
        }

        // Mask protected band/artist names with placeholders before splitting
        var working = cleaned
        val placeholderMap = linkedMapOf<String, String>()
        for (i in protectedPatterns.indices) {
            val p = protectedPatterns[i]
            if (working.contains(p.entity, ignoreCase = true) && p.regex.containsMatchIn(working)) {
                placeholderMap[p.token] = p.entity
                working = p.regex.replace(working, p.token)
            }
        }

        val collected = mutableListOf<String>()

        // 1. Extract explicit feat./ft./featuring/with/vs clauses
        val featuredSegments = mutableListOf<String>()
        val withoutFeat = featPrefixRegex.replace(working) { match ->
            val group = match.groupValues[1].trim()
            if (group.isNotEmpty()) featuredSegments.add(group)
            " ; "
        }

        fun splitAndCollect(segment: String) {
            val trimmed = segment.trim().trim('(', ')', '[', ']', ',', ';')
            if (trimmed.isBlank()) return

            // If this segment itself is "<Name> & The <Band>", keep intact
            if (!trimmed.contains(";") && !trimmed.contains(",") && bandAndTheRegex.matches(trimmed)) {
                collected.add(restorePlaceholders(trimmed, placeholderMap))
                return
            }

            delimiterRegex.split(trimmed).forEach { part ->
                val restored = restorePlaceholders(part.trim().trim('(', ')', '[', ']'), placeholderMap)
                    .replace(multiSpaceRegex, " ")
                    .trim()
                if (restored.isNotBlank()) {
                    collected.add(restored)
                }
            }
        }

        splitAndCollect(withoutFeat)
        for (i in featuredSegments.indices) {
            splitAndCollect(featuredSegments[i])
        }

        // Deduplicate case-insensitively while preserving first-seen casing & order
        val deduped = mutableListOf<String>()
        val seenLower = hashSetOf<String>()
        for (i in collected.indices) {
            val artist = collected[i]
            val key = artist.lowercase()
            if (seenLower.add(key)) {
                deduped.add(artist)
            }
        }

        if (deduped.isEmpty()) {
            return ParsedArtists(
                primaryArtist = cleaned,
                allArtists = listOf(cleaned),
                collaborators = emptyList(),
                isCollaboration = false
            )
        }

        val primary = deduped.first()
        val collaborators = deduped.drop(1)
        return ParsedArtists(
            primaryArtist = primary,
            allArtists = deduped,
            collaborators = collaborators,
            isCollaboration = deduped.size > 1
        )
    }

    fun isCollaboration(rawArtist: String?): Boolean = extract(rawArtist).isCollaboration

    private fun restorePlaceholders(text: String, map: Map<String, String>): String {
        if (map.isEmpty()) return text
        var result = text
        map.forEach { (token, original) ->
            result = result.replace(token, original)
        }
        return result
    }
}
